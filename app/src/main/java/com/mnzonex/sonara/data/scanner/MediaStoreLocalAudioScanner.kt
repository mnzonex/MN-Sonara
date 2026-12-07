package com.mnzonex.sonara.data.scanner

import android.content.ContentUris
import androidx.core.net.toUri
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.mnzonex.sonara.core.database.LocalTrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

/**
 * Reads the device's indexed audio library from MediaStore.
 *
 * MediaStore is the Android system media index. Sonara stores metadata and content URIs only;
 * audio files are never copied into the app or uploaded to a server.
 */
class MediaStoreLocalAudioScanner(context: Context) {
    private val resolver = context.applicationContext.contentResolver

    private val audioCollection: Uri
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

    suspend fun scan(): List<LocalTrackEntity> = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATE_MODIFIED
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND " +
            "${MediaStore.Audio.Media.DURATION} > 0 AND " +
            "${MediaStore.Audio.Media.TITLE} IS NOT NULL"

        val cursor = resolver.query(
            audioCollection,
            projection,
            selection,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        ) ?: throw IllegalStateException("MediaStore returned no cursor for the audio library.")

        cursor.use { result ->
            val idColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val modifiedColumn = result.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)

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

                    add(
                        LocalTrackEntity(
                            mediaStoreId = mediaId.toString(),
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = result.getLong(durationColumn),
                            artworkUri = artworkUri,
                            playbackUri = mediaUri.toString(),
                            dateModifiedSeconds = result.getLong(modifiedColumn)
                        )
                    )
                }
            }
        }
    }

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
