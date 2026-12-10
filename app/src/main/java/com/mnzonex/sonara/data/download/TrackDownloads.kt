package com.mnzonex.sonara.data.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mnzonex.sonara.SonaraApplication
import com.mnzonex.sonara.core.database.DownloadDao
import com.mnzonex.sonara.core.database.DownloadEntity
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.source.youtube.stream.StreamResolver
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Persistent offline audio for YouTube Music tracks. Completed files stay in app-private
 * storage and are preferred by playback before Sonara's stream cache or live resolver.
 * Expiring source URLs are resolved again for every new download attempt.
 */
class TrackDownloads(
    private val context: Context,
    private val dao: DownloadDao,
    private val resolver: StreamResolver,
    private val http: OkHttpClient
) {
    val all: Flow<List<DownloadEntity>> = dao.observeAll()

    val completedTracks: Flow<List<Track>> = dao.observeCompleted().map { entries ->
        entries.map { entry ->
            Track(
                id = entry.trackId,
                title = entry.title,
                artist = entry.artist,
                album = entry.album,
                artworkUri = entry.artworkUri,
                durationMs = entry.durationMs,
                sourceId = entry.sourceId,
                isLocal = false,
                playbackUri = entry.playbackUri,
                isFavorite = false
            )
        }
    }

    fun observe(trackId: String): Flow<DownloadEntity?> = dao.observe(trackId)
    suspend fun get(trackId: String): DownloadEntity? = dao.get(trackId)

    suspend fun enqueue(track: Track) {
        require(!track.isLocal && track.sourceId == "youtube_music" &&
            track.playbackUri?.startsWith(SONARA_YTM_PREFIX) == true) {
            "Only YouTube Music tracks can be downloaded for offline playback."
        }

        val existing = dao.get(track.id)
        if (existing?.state == DownloadEntity.COMPLETE && fileFor(track.id) != null) return
        if (existing?.state == DownloadEntity.RUNNING || existing?.state == DownloadEntity.QUEUED) return

        dao.put(
            DownloadEntity(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                artworkUri = track.artworkUri,
                durationMs = track.durationMs,
                sourceId = track.sourceId,
                playbackUri = track.playbackUri.orEmpty(),
                state = DownloadEntity.QUEUED,
                filePath = null,
                bytesDownloaded = 0L,
                totalBytes = 0L,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )

        val request = OneTimeWorkRequestBuilder<SonaraDownloadWorker>()
            .setInputData(workDataOf(KEY_TRACK_ID to track.id))
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 20, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName(track.id),
            androidx.work.ExistingWorkPolicy.KEEP,
            request
        )
    }

    suspend fun remove(trackId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(trackId))
        val entry = dao.get(trackId)
        val videoId = entry?.playbackUri?.substringAfterLast('/')?.takeIf(String::isNotBlank)
            ?: trackId
        val fileId = safeFileId(videoId)
        val folder = folder(context)
        folder.resolve("$fileId.m4a").delete()
        folder.resolve("$fileId.webm").delete()
        folder.resolve("$fileId.m4a.part").delete()
        folder.resolve("$fileId.webm.part").delete()
        folder.resolve("$fileId.artwork").delete()
        folder.resolve("$fileId.artwork.part").delete()
        dao.delete(trackId)
    }

    suspend fun performDownload(trackId: String, onProgress: suspend (Long, Long) -> Unit) =
        withContext(Dispatchers.IO) {
            val entry = dao.get(trackId) ?: throw IllegalStateException("Download record was removed.")
            val videoId = entry.playbackUri.substringAfterLast('/').takeIf(String::isNotBlank)
                ?: throw IllegalStateException("This song has no YouTube Music video ID.")

            val fileId = safeFileId(videoId)
            var stream = resolver.resolveForDownload(videoId)
            var extension = if (stream.mimeType.contains("mp4", ignoreCase = true)) "m4a" else "webm"
            var part = folder(context).resolve("$fileId.$extension.part")
            var target = folder(context).resolve("$fileId.$extension")
            var position = if (part.isFile) part.length() else 0L
            var total = 0L
            var refreshedExpiredUrl = false

            dao.put(entry.copy(
                state = DownloadEntity.RUNNING,
                filePath = null,
                bytesDownloaded = position,
                totalBytes = 0L,
                updatedAtEpochMs = System.currentTimeMillis(),
                error = null
            ))

            while (true) {
                val end = position + CHUNK_BYTES - 1L
                val request = Request.Builder()
                    .url(stream.url)
                    .header("Range", "bytes=$position-$end")
                    .apply { stream.headers.forEach { (name, value) -> header(name, value) } }
                    .build()

                var shouldResolveAgain = false
                val byteCount = http.newCall(request).execute().use { response ->
                    if (response.code in EXPIRED_CODES && !refreshedExpiredUrl) {
                        refreshedExpiredUrl = true
                        part.delete()
                        position = 0L
                        shouldResolveAgain = true
                        0L
                    } else {
                        if (!response.isSuccessful) {
                            throw IOException("The audio server returned HTTP \${response.code}.")
                        }

                        val range = response.header("Content-Range")
                        val serverTotal = range?.substringAfterLast('/')?.toLongOrNull()
                        val body = response.body ?: throw IOException("The audio server returned an empty response.")

                        // Some hosts ignore Range. Their 200 response starts at byte zero.
                        if (response.code == 200 && position > 0L) {
                            position = 0L
                            RandomAccessFile(part, "rw").use { file -> file.setLength(0L) }
                        }
                        total = serverTotal ?: if (response.code == 200) body.contentLength()
                        else if (body.contentLength() > 0L) position + body.contentLength() else total

                        var written = 0L
                        body.byteStream().use { input ->
                            RandomAccessFile(part, "rw").use { file ->
                                if (position == 0L) file.setLength(0L)
                                file.seek(position)
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    if (count == 0) continue
                                    file.write(buffer, 0, count)
                                    written += count
                                }
                            }
                        }
                        written
                    }
                }

                if (shouldResolveAgain) {
                    stream = resolver.resolveForDownload(videoId)
                    extension = if (stream.mimeType.contains("mp4", ignoreCase = true)) "m4a" else "webm"
                    part = folder(context).resolve("$fileId.$extension.part")
                    target = folder(context).resolve("$fileId.$extension")
                    continue
                }
                if (byteCount <= 0L) break
                position += byteCount
                dao.put(entry.copy(
                    state = DownloadEntity.RUNNING,
                    filePath = null,
                    bytesDownloaded = position,
                    totalBytes = total,
                    updatedAtEpochMs = System.currentTimeMillis(),
                    error = null
                ))
                onProgress(position, total)

                if (position >= total && total > 0L) break
                if (byteCount < CHUNK_BYTES) break
            }

            if (!part.isFile || part.length() <= 0L) {
                throw IOException("The downloaded audio file was empty.")
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            val offlineArtwork = saveArtwork(videoId, entry.artworkUri) ?: entry.artworkUri
            dao.put(entry.copy(
                state = DownloadEntity.COMPLETE,
                filePath = target.absolutePath,
                artworkUri = offlineArtwork,
                bytesDownloaded = target.length(),
                totalBytes = target.length(),
                updatedAtEpochMs = System.currentTimeMillis(),
                error = null
            ))
        }

    /** Download cover art into app-private storage so the Downloads list works offline too. */
    private fun saveArtwork(videoId: String, artworkUri: String?): String? {
        val url = artworkUri?.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        } ?: return null
        val fileId = safeFileId(videoId)
        val target = folder(context).resolve("$fileId.artwork")
        val part = folder(context).resolve("$fileId.artwork.part")
        return try {
            val saved = http.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
                if (!response.isSuccessful) return@use false
                val body = response.body ?: return@use false
                if (body.contentLength() > MAX_ARTWORK_BYTES) return@use false
                var copied = 0L
                var tooLarge = false
                body.byteStream().use { input ->
                    FileOutputStream(part).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            copied += count
                            if (copied > MAX_ARTWORK_BYTES) {
                                tooLarge = true
                                break
                            }
                            output.write(buffer, 0, count)
                        }
                    }
                }
                if (tooLarge || copied <= 0L) {
                    part.delete()
                    false
                } else {
                    if (target.exists()) target.delete()
                    if (!part.renameTo(target)) {
                        part.copyTo(target, overwrite = true)
                        part.delete()
                    }
                    target.isFile && target.length() > 0L
                }
            }
            if (saved) Uri.fromFile(target).toString() else null
        } catch (_: Exception) {
            part.delete()
            null
        }
    }

    /** DataSource calls this synchronously with the raw YouTube video ID. */
    fun fileFor(videoId: String): File? {
        val safeId = safeFileId(videoId)
        return sequenceOf("m4a", "webm")
            .map { extension -> folder(context).resolve("$safeId.$extension") }
            .firstOrNull { it.isFile && it.length() > 0L }
    }

    fun notification(title: String, percent: Int, id: Int): ForegroundInfo {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(DOWNLOAD_CHANNEL, "Music downloads", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(if (percent > 0) "Downloading · $percent%" else "Preparing download…")
            .setProgress(100, percent.coerceIn(0, 100), percent <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    suspend fun fail(trackId: String, message: String) {
        dao.get(trackId)?.let { current ->
            dao.put(current.copy(
                state = DownloadEntity.FAILED,
                filePath = null,
                updatedAtEpochMs = System.currentTimeMillis(),
                error = message.take(180)
            ))
        }
    }

    companion object {
        const val KEY_TRACK_ID = "track_id"
        const val DOWNLOAD_CHANNEL = "sonara_downloads"
        private const val CHUNK_BYTES = 4L * 1024L * 1024L
        private const val MAX_ARTWORK_BYTES = 8L * 1024L * 1024L
        private val EXPIRED_CODES = setOf(401, 403, 410)
        private const val SONARA_YTM_PREFIX = "sonara://ytm/"

        fun folder(context: Context) = File(context.filesDir, "sonara-music").apply { mkdirs() }
        fun uniqueWorkName(trackId: String) = "sonara-download-$trackId"
        private fun safeFileId(trackId: String) = trackId.replace(Regex("[^A-Za-z0-9_-]"), "_")
    }
}

class SonaraDownloadWorker(
    context: Context,
    parameters: WorkerParameters
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val trackId = inputData.getString(TrackDownloads.KEY_TRACK_ID)
            ?: return Result.failure()
        val downloads = (applicationContext as SonaraApplication).container.downloads
        val entry = downloads.get(trackId) ?: return Result.failure()
        val notificationId = 4_000 + (trackId.hashCode() and 0x0fff)

        return try {
            setForeground(downloads.notification(entry.title, 0, notificationId))
            downloads.performDownload(trackId) { done, total ->
                val percent = if (total > 0L) (done * 100L / total).toInt().coerceIn(0, 100) else 0
                setProgress(workDataOf("downloaded" to done, "total" to total))
                setForeground(downloads.notification(entry.title, percent, notificationId))
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            downloads.fail(trackId, error.message ?: "Download failed.")
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}
