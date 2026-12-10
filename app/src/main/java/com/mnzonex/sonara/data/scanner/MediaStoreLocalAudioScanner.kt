package com.mnzonex.sonara.data.scanner

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.net.toUri
import com.mnzonex.sonara.core.database.LocalTrackEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

/**
 * Reads the device's indexed audio library from MediaStore.
 * Audio files stay on the device; Sonara stores metadata and content URIs only.
 */
class MediaStoreLocalAudioScanner(context: Context) {
    private val resolver = context.applicationContext.contentResolver

    private val volumeName: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.VOLUME_EXTERNAL
        } else {
            "external"
        }

    private val audioCollection: Uri
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(volumeName)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

    suspend fun scan(): List<LocalTrackEntity> = withContext(Dispatchers.IO) {
        val hasRelativePath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(
                if (hasRelativePath) {
                    MediaStore.Audio.Media.RELATIVE_PATH
                } else {
                    MediaStore.Audio.Media.DATA
                }
            )
        }
        // MediaStore's IS_MUSIC flag is missing on audio copied by some file managers.
        // Use the indexed audio collection and valid duration/title so those songs appear too.
        val selection = "${MediaStore.Audio.Media.DURATION} > 0 AND " +
            "${MediaStore.Audio.Media.TITLE} IS NOT NULL"

        val genreByAudioId = loadGenreMap()
        // Room is the app's ordering authority. Avoid sorting the complete MediaStore result
        // here and then sorting it again in LocalTrackDao.observeAll().
        val cursor = resolver.query(
            audioCollection,
            projection.toTypedArray(),
            selection,
            null,
            null
        ) ?: throw IllegalStateException("MediaStore returned no cursor for the audio library.")

        cursor.use { result ->
            val idColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val modifiedColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val displayNameColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val mimeTypeColumn = result.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val sizeColumn = result.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val addedColumn = result.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val locationColumn = result.getColumnIndex(
                if (hasRelativePath) MediaStore.Audio.Media.RELATIVE_PATH
                else MediaStore.Audio.Media.DATA
            )

            buildList {
                while (result.moveToNext()) {
                    val mediaId = result.getLong(idColumn)
                    val title = result.getString(titleColumn)?.cleanMetadata() ?: "Unknown title"
                    val artist = result.getString(artistColumn)?.cleanMetadata() ?: "Unknown artist"
                    val album = result.getString(albumColumn)?.cleanMetadata().orEmpty()
                    val albumId = result.getLong(albumIdColumn)
                    val mediaUri = ContentUris.withAppendedId(audioCollection, mediaId)
                    val artworkUri = albumId.takeIf { it > 0L }?.let {
                        "content://media/external/audio/albumart/$it".toUri().toString()
                    }
                    val location = locationColumn.takeIf { it >= 0 }
                        ?.let { result.getString(it)?.cleanMetadata() }
                    val relativePath = location.takeIf { hasRelativePath }
                        ?.trim('/')
                        ?.takeIf(String::isNotBlank)
                    val folderName = if (hasRelativePath) {
                        relativePath?.substringAfterLast('/')
                    } else {
                        location?.let { runCatching { File(it).parentFile?.name }.getOrNull() }
                    }

                    add(
                        LocalTrackEntity(
                            mediaStoreId = mediaId.toString(),
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = result.getLong(durationColumn),
                            artworkUri = artworkUri,
                            playbackUri = mediaUri.toString(),
                            dateModifiedSeconds = result.getLong(modifiedColumn),
                            relativePath = relativePath,
                            folderName = folderName?.cleanMetadata(),
                            displayName = displayNameColumn
                                .takeIf { it >= 0 }
                                ?.let { result.getString(it)?.cleanMetadata() }
                                ?: title,
                            mimeType = mimeTypeColumn
                                .takeIf { it >= 0 }
                                ?.let { result.getString(it)?.cleanMetadata() },
                            sizeBytes = sizeColumn.takeIf { it >= 0 }?.let(result::getLong) ?: 0L,
                            dateAddedSeconds = addedColumn.takeIf { it >= 0 }?.let(result::getLong) ?: 0L,
                            genre = genreByAudioId[mediaId]
                        )
                    )
                }
            }
        }
    }

    /**
     * Rename a MediaStore audio item after Android has granted write access with
     * MediaStore.createWriteRequest. The extension is preserved and the item URI stays stable.
     */
    suspend fun renameTrack(trackId: String, newTitle: String) = withContext(Dispatchers.IO) {
        val id = trackId.toLongOrNull()
            ?: throw IllegalArgumentException("This local song has an invalid MediaStore ID.")
        val title = newTitle.trim().take(120)
        require(title.isNotBlank()) { "Song name cannot be blank." }
        require(title.none { it in charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|') }) {
            "Please remove file-name characters such as / or :."
        }

        val uri = ContentUris.withAppendedId(audioCollection, id)
        val currentName = resolver.query(
            uri,
            arrayOf(MediaStore.Audio.Media.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: throw IllegalStateException("This local song is no longer available.")

        val extension = currentName.substringAfterLast('.', "")
            .takeIf { currentName.contains('.') && it.isNotBlank() }
            ?.let { ".$it" }.orEmpty()
        val baseName = title.removeSuffix(extension).trim().ifBlank { title }
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.TITLE, baseName)
            put(MediaStore.Audio.Media.DISPLAY_NAME, baseName + extension)
        }
        val updated = resolver.update(uri, values, null, null)
        if (updated <= 0) throw IllegalStateException("Android could not rename this song.")
    }

    /**
     * Genres are read from Android's indexed genre/member tables. Some libraries do not
     * provide genre tags, so a failed or empty genre query never blocks the main scan.
     */
    private fun loadGenreMap(): Map<Long, String> = runCatching {
        val genresUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Genres.getContentUri(volumeName)
        } else {
            MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI
        }
        val result = mutableMapOf<Long, String>()
        resolver.query(
            genresUri,
            arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
            null,
            null,
            MediaStore.Audio.Genres.NAME
        )?.use { genres ->
            val idColumn = genres.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
            val nameColumn = genres.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
            while (genres.moveToNext()) {
                val genreId = genres.getLong(idColumn)
                val name = genres.getString(nameColumn)?.cleanMetadata() ?: continue
                val membersUri = MediaStore.Audio.Genres.Members.getContentUri(volumeName, genreId)
                resolver.query(
                    membersUri,
                    arrayOf(MediaStore.Audio.Media._ID),
                    null,
                    null,
                    null
                )?.use { members ->
                    val audioIdColumn = members.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    while (members.moveToNext()) {
                        result.putIfAbsent(members.getLong(audioIdColumn), name)
                    }
                }
            }
        }
        result
    }.getOrDefault(emptyMap())

    /**
     * Emits a coalesced signal whenever Android's indexed audio library changes.
     * This observer is active only while the app is in the foreground.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }

        resolver.registerContentObserver(audioCollection, true, observer)

        awaitClose {
            resolver.unregisterContentObserver(observer)
        }
    }.buffer(Channel.CONFLATED)

    private fun String.cleanMetadata(): String? =
        trim().takeIf { it.isNotEmpty() && !it.equals("<unknown>", ignoreCase = true) }
}
