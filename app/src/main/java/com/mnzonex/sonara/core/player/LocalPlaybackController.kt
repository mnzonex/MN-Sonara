package com.mnzonex.sonara.core.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.mnzonex.sonara.domain.model.Track
import java.util.concurrent.Executor

/**
 * Connects UI actions to the single ExoPlayer owned by SonaraPlaybackService.
 * Compose screens never create or own a player instance.
 */
class LocalPlaybackController(context: Context) {
    private val appContext = context.applicationContext
    private val mainExecutor = Executor { command ->
        Handler(Looper.getMainLooper()).post(command)
        Unit
    }
    private var controllerFuture: ListenableFuture<MediaController>? = null

    fun playQueue(
        tracks: List<Track>,
        selectedIndex: Int,
        onError: (Throwable) -> Unit
    ) {
        val mediaItems = mutableListOf<MediaItem>()
        var queueStartIndex = -1

        tracks.forEachIndexed { index, track ->
            val playbackUri = track.playbackUri ?: return@forEachIndexed
            if (index == selectedIndex) queueStartIndex = mediaItems.size

            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .setArtworkUri(track.artworkUri?.let(Uri::parse))
                .build()

            mediaItems += MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(Uri.parse(playbackUri))
                .setMediaMetadata(metadata)
                .build()
        }

        if (mediaItems.isEmpty()) {
            onError(IllegalStateException("No playable local tracks are available."))
            return
        }

        val startIndex = queueStartIndex.takeIf { it >= 0 } ?: 0
        val future = getOrCreateControllerFuture()
        future.addListener({
            try {
                val controller = future.get()
                controller.setMediaItems(mediaItems, startIndex, C.TIME_UNSET)
                controller.prepare()
                controller.play()
            } catch (error: Exception) {
                onError(error.cause ?: error)
            }
        }, mainExecutor)
    }

    @Synchronized
    private fun getOrCreateControllerFuture(): ListenableFuture<MediaController> {
        controllerFuture?.let { existing ->
            if (!existing.isCancelled) return existing
        }
        val token = SessionToken(
            appContext,
            ComponentName(appContext, SonaraPlaybackService::class.java)
        )
        return MediaController.Builder(appContext, token)
            .buildAsync()
            .also { controllerFuture = it }
    }

    @Synchronized
    fun release() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
    }
}
