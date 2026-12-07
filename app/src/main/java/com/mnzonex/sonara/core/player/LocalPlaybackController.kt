package com.mnzonex.sonara.core.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.mnzonex.sonara.domain.model.Track
import java.util.concurrent.Executor

/**
 * Connects UI actions to the single ExoPlayer owned by SonaraPlaybackService.
 * Compose screens never create or own a player instance.
 */
class LocalPlaybackController(context: Context) : PlaybackController {
    private val appContext = context.applicationContext
    private val mainExecutor = Executor { command ->
        Handler(Looper.getMainLooper()).post(command)
        Unit
    }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var attachedController: MediaController? = null
    private var playerListener: Player.Listener? = null
    @Volatile private var playbackErrorHandler: ((Throwable) -> Unit)? = null

    override fun playQueue(
        tracks: List<Track>,
        selectedIndex: Int,
        onError: (Throwable) -> Unit
    ) {
        playbackErrorHandler = onError

        val selectedTrack = tracks.getOrNull(selectedIndex)
        if (selectedTrack?.playbackUri.isNullOrBlank()) {
            onError(IllegalStateException("This song is no longer available on the device."))
            return
        }

        val mediaItems = mutableListOf<MediaItem>()
        var queueStartIndex = -1

        tracks.forEachIndexed { index, track ->
            val playbackUri = track.playbackUri ?: return@forEachIndexed
            val uri = Uri.parse(playbackUri)
            if (uri.scheme.isNullOrBlank()) return@forEachIndexed
            if (index == selectedIndex) queueStartIndex = mediaItems.size

            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .setArtworkUri(track.artworkUri?.let(Uri::parse))
                .build()

            mediaItems += MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(uri)
                .setMediaMetadata(metadata)
                .build()
        }

        if (mediaItems.isEmpty() || queueStartIndex < 0) {
            onError(IllegalStateException("No playable local tracks are available."))
            return
        }

        val future = getOrCreateControllerFuture()
        future.addListener({
            try {
                val controller = future.get()
                attachPlayerErrorListener(controller)
                controller.setMediaItems(mediaItems, queueStartIndex, C.TIME_UNSET)
                controller.prepare()
                controller.play()
            } catch (error: Exception) {
                synchronized(this) {
                    if (controllerFuture === future) controllerFuture = null
                }
                onError(error.cause ?: error)
            }
        }, mainExecutor)
    }

    private fun attachPlayerErrorListener(controller: MediaController) {
        if (attachedController === controller) return

        attachedController?.let { oldController ->
            playerListener?.let(oldController::removeListener)
        }

        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackErrorHandler?.invoke(error)
            }
        }

        attachedController = controller
        playerListener = listener
        controller.addListener(listener)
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
    override fun release() {
        attachedController?.let { controller ->
            playerListener?.let(controller::removeListener)
        }
        attachedController = null
        playerListener = null
        playbackErrorHandler = null

        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
    }
}
