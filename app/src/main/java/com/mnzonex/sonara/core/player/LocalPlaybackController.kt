package com.mnzonex.sonara.core.player

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.HttpDataSource
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.mnzonex.sonara.domain.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.Executor

/**
 * Connects UI actions to the single ExoPlayer owned by SonaraPlaybackService.
 * Queue preparation happens off the main thread; MediaController calls and
 * Player callbacks remain on the main thread.
 */
@SuppressLint("UnsafeOptInUsageError")
class LocalPlaybackController(context: Context) : PlaybackController {
    private val appContext = context.applicationContext
    private val isDebuggable =
        appContext.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
    private val workerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainExecutor = Executor { command ->
        Handler(Looper.getMainLooper()).post(command)
        Unit
    }

    private val _playbackState = MutableStateFlow(PlaybackSnapshot())
    override val playbackState = _playbackState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var attachedController: MediaController? = null
    private var playerListener: Player.Listener? = null
    private var progressJob: Job? = null
    private var cachedQueueTrackIds: List<String> = emptyList()
    private var cachedQueueSize = -1
    private var queueSnapshotInvalidated = true
    private var lastLoggedTrackId: String? = null
    @Volatile private var playbackErrorHandler: ((Throwable) -> Unit)? = null
    @Volatile private var requestGeneration = 0L
    @Volatile private var desiredPlayWhenReady = false
    @Volatile private var preferredShuffleEnabled: Boolean? = null
    @Volatile private var preferredRepeatMode: Int? = null

    override fun connect() {
        val future = getOrCreateControllerFuture()
        future.addListener({
            try {
                attachPlayerListener(future.get())
            } catch (_: Exception) {
                synchronized(this) {
                    if (controllerFuture === future) controllerFuture = null
                }
                // Reconnecting to restore notification/session state is best-effort.
            }
        }, mainExecutor)
    }

    override fun playQueue(
        tracks: List<Track>,
        selectedIndex: Int,
        onError: (Throwable) -> Unit
    ) {
        val selectedTrack = tracks.getOrNull(selectedIndex)
        if (selectedTrack == null || selectedTrack.playbackUri.isNullOrBlank()) {
            onError(IllegalStateException("This song is no longer available on the device."))
            return
        }

        val request = synchronized(this) {
            requestGeneration += 1
            requestGeneration
        }
        desiredPlayWhenReady = true
        playbackErrorHandler = onError
        _playbackState.value = PlaybackSnapshot(
            currentTrackId = selectedTrack.id,
            title = selectedTrack.title,
            artist = selectedTrack.artist,
            album = selectedTrack.album,
            artworkUri = selectedTrack.artworkUri,
            sourceUri = selectedTrack.playbackUri,
            isBuffering = true,
            durationMs = selectedTrack.durationMs?.coerceAtLeast(0L) ?: 0L
        )

        workerScope.launch {
            try {
                val (mediaItems, queueStartIndex) = buildQueue(tracks, selectedIndex)
                if (!isLatestRequest(request)) return@launch

                if (mediaItems.isEmpty() || queueStartIndex < 0) {
                    throw IllegalStateException("No playable local tracks are available.")
                }

                val future = getOrCreateControllerFuture()
                future.addListener({
                    if (!isLatestRequest(request)) return@addListener
                    try {
                        val controller = future.get()
                        attachPlayerListener(controller)
                        controller.setMediaItems(mediaItems, queueStartIndex, C.TIME_UNSET)
                        controller.prepare()
                        if (desiredPlayWhenReady) {
                            controller.play()
                        } else {
                            controller.pause()
                        }
                        syncPlaybackState(controller)
                    } catch (error: Exception) {
                        synchronized(this) {
                            if (controllerFuture === future) controllerFuture = null
                        }
                        reportPlaybackError(error.cause ?: error, request)
                    }
                }, mainExecutor)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportPlaybackError(error, request)
            }
        }
    }

    override fun appendToQueue(
        tracks: List<Track>,
        onError: (Throwable) -> Unit
    ) {
        if (tracks.isEmpty()) return

        workerScope.launch {
            try {
                val items = buildQueue(tracks, 0).first
                if (items.isEmpty()) return@launch

                val future = getOrCreateControllerFuture()
                future.addListener({
                    try {
                        val controller = future.get()
                        attachPlayerListener(controller)
                        val resumeFromEnd = controller.playbackState == Player.STATE_ENDED
                        val nextIndex = controller.mediaItemCount
                        controller.addMediaItems(items)
                        if (resumeFromEnd && controller.mediaItemCount > nextIndex) {
                            desiredPlayWhenReady = true
                            controller.seekTo(nextIndex, C.TIME_UNSET)
                            controller.play()
                        }
                        syncPlaybackState(controller)
                    } catch (error: Exception) {
                        onError(error.cause ?: error)
                    }
                }, mainExecutor)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onError(error)
            }
        }
    }

    override fun togglePlayback() {
        val controller = attachedController
        if (controller == null) {
            // This also handles a tap during the short MediaController connection window.
            desiredPlayWhenReady = !(playbackState.value.isPlaying || playbackState.value.isBuffering)
            connect()
            return
        }

        val playbackIsActive = controller.isPlaying ||
            (controller.playWhenReady && controller.playbackState != Player.STATE_ENDED)
        desiredPlayWhenReady = !playbackIsActive
        if (desiredPlayWhenReady) {
            when (controller.playbackState) {
                Player.STATE_ENDED -> controller.seekToDefaultPosition()
                // ExoPlayer returns to IDLE after a load/source error. A Play tap must prepare
                // the current MediaItem again; play() alone does not restart a failed source.
                Player.STATE_IDLE -> if (controller.currentMediaItem != null) {
                    _playbackState.update { it.copy(isBuffering = true, errorMessage = null) }
                    controller.prepare()
                }
            }
            controller.play()
        } else {
            controller.pause()
        }
        syncPlaybackState(controller)
    }

    override fun configurePlaybackModes(shuffleEnabled: Boolean, repeatMode: Int) {
        preferredShuffleEnabled = shuffleEnabled
        preferredRepeatMode = repeatMode.takeIf { it in Player.REPEAT_MODE_OFF..Player.REPEAT_MODE_ONE || it == Player.REPEAT_MODE_ALL } ?: Player.REPEAT_MODE_OFF
        val controller = attachedController
        if (controller == null) {
            connect()
            return
        }
        controller.shuffleModeEnabled = shuffleEnabled
        controller.repeatMode = preferredRepeatMode ?: Player.REPEAT_MODE_OFF
        syncPlaybackState(controller)
    }
    override fun toggleShuffle() {
        val controller = attachedController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        preferredShuffleEnabled = controller.shuffleModeEnabled
        syncPlaybackState(controller)
    }

    override fun cycleRepeatMode() {
        val controller = attachedController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        preferredRepeatMode = controller.repeatMode
        syncPlaybackState(controller)
    }

    override fun seekTo(positionMs: Long) {
        val controller = attachedController ?: return
        val requested = positionMs.coerceAtLeast(0L)
        val duration = controller.duration
        val bounded = if (duration != C.TIME_UNSET && duration > 0L) {
            requested.coerceAtMost(duration)
        } else {
            requested
        }
        runCatching { controller.seekTo(bounded) }
            .onFailure { reportControlError(it) }
        syncPlaybackState(controller)
    }

    override fun clearQueue() {
        val controller = attachedController ?: return
        controller.clearMediaItems()
        cachedQueueTrackIds = emptyList()
        cachedQueueSize = 0
        queueSnapshotInvalidated = true
        desiredPlayWhenReady = false
        syncPlaybackState(controller)
    }

    override fun skipToNext() {
        val controller = attachedController ?: return
        runCatching {
            if (controller.hasNextMediaItem()) controller.seekToNextMediaItem()
        }.onFailure { reportControlError(it) }
    }

    override fun skipToPrevious() {
        val controller = attachedController ?: return
        runCatching {
            if (controller.currentPosition > 3_000L || !controller.hasPreviousMediaItem()) {
                controller.seekTo(0L)
            } else {
                controller.seekToPreviousMediaItem()
            }
        }.onFailure { reportControlError(it) }
    }

    private fun buildQueue(
        tracks: List<Track>,
        selectedIndex: Int
    ): Pair<List<MediaItem>, Int> {
        val mediaItems = ArrayList<MediaItem>(tracks.size)
        var queueStartIndex = -1

        tracks.forEachIndexed { index, track ->
            val playbackUri = track.playbackUri ?: return@forEachIndexed
            val uri = runCatching { playbackUri.toUri() }.getOrNull()
                ?: return@forEachIndexed
            if (uri.scheme.isNullOrBlank()) return@forEachIndexed
            if (index == selectedIndex) queueStartIndex = mediaItems.size

            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .setArtworkUri(track.artworkUri?.let { runCatching { it.toUri() }.getOrNull() })
                .build()

            mediaItems += MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(uri)
                .setMediaMetadata(metadata)
                .build().also {
                    if (isDebuggable) {
                        android.util.Log.d(
                            "SonaraArtwork",
                            "queue track=${track.id} title=${track.title} artwork=${track.artworkUri}"
                        )
                    }
                }
        }

        return mediaItems to queueStartIndex
    }

    private fun attachPlayerListener(controller: MediaController) {
        if (attachedController === controller) {
            syncPlaybackState(controller)
            return
        }

        attachedController?.let { oldController ->
            playerListener?.let(oldController::removeListener)
        }

        queueSnapshotInvalidated = true
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                syncPlaybackState(player, events)
            }

            override fun onPlayerError(error: PlaybackException) {
                desiredPlayWhenReady = false
                runCatching { controller.pause() }
                progressJob?.cancel()
                progressJob = null

                val message = friendlyPlaybackMessage(error)
                runCatching {
                    android.util.Log.e(
                        "SonaraPlayback",
                        "Media3 failed code=${error.errorCodeName} message=${error.message}",
                        error
                    )
                }
                _playbackState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = message
                    )
                }
                playbackErrorHandler?.invoke(IllegalStateException(message, error))
            }
        }

        attachedController = controller
        playerListener = listener
        preferredShuffleEnabled?.let { controller.shuffleModeEnabled = it }
        preferredRepeatMode?.let { controller.repeatMode = it }
        controller.addListener(listener)
        syncPlaybackState(controller)
    }

    private fun syncPlaybackState(player: Player, events: Player.Events? = null) {
        val queueChanged = queueSnapshotInvalidated ||
            cachedQueueSize != player.mediaItemCount ||
            events?.contains(Player.EVENT_TIMELINE_CHANGED) == true
        if (queueChanged) {
            cachedQueueTrackIds = (0 until player.mediaItemCount).map { index ->
                player.getMediaItemAt(index).mediaId
            }
            cachedQueueSize = player.mediaItemCount
            queueSnapshotInvalidated = false
        }

        val mediaItem = player.currentMediaItem
        // Session metadata may briefly retain the previous item's artwork during a transition.
        // The current MediaItem is the authoritative source for title/artist/album/cover.
        val metadata = mediaItem?.mediaMetadata ?: player.mediaMetadata
        val newTrackId = mediaItem?.mediaId?.takeIf(String::isNotBlank)
        if (isDebuggable && newTrackId != lastLoggedTrackId) {
            android.util.Log.d(
                "SonaraArtwork",
                "current id=$newTrackId itemArt=${mediaItem?.mediaMetadata?.artworkUri} playerArt=${player.mediaMetadata.artworkUri} title=${mediaItem?.mediaMetadata?.title}"
            )
            lastLoggedTrackId = newTrackId
        }
        val duration = player.duration
            .takeIf { it != C.TIME_UNSET && it >= 0L }
            ?: 0L

        _playbackState.update { current ->
            PlaybackSnapshot(
                currentTrackId = newTrackId,
                title = metadata.title?.toString()?.takeIf(String::isNotBlank),
                artist = metadata.artist?.toString()?.takeIf(String::isNotBlank),
                album = metadata.albumTitle?.toString()?.takeIf(String::isNotBlank),
                artworkUri = metadata.artworkUri?.toString(),
                sourceUri = mediaItem?.localConfiguration?.uri?.toString(),
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                isEnded = player.playbackState == Player.STATE_ENDED,
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = player.repeatMode,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                currentIndex = player.currentMediaItemIndex,
                queueSize = player.mediaItemCount,
                queueTrackIds = cachedQueueTrackIds,
                queuePlaybackOrderIds = queuePlaybackOrderIds(player),
                errorMessage = if (player.isPlaying || player.playbackState == Player.STATE_BUFFERING) {
                    null
                } else {
                    current.errorMessage.takeIf { current.currentTrackId == newTrackId }
                }
            )
        }
        updateProgressLoop(player)
    }

    /** Current track followed by the real Media3 next-item order (including shuffle and repeat). */
    private fun queuePlaybackOrderIds(player: Player): List<String> {
        val timeline = player.currentTimeline
        val count = player.mediaItemCount
        if (count <= 0 || timeline.isEmpty) return emptyList()
        var index = player.currentMediaItemIndex.takeIf { it in 0 until count } ?: 0
        val seen = BooleanArray(count)
        val result = ArrayList<String>(count)
        for (step in 0 until count) {
            if (index !in 0 until count || seen[index]) break
            seen[index] = true
            result += player.getMediaItemAt(index).mediaId
            val next = timeline.getNextWindowIndex(index, player.repeatMode, player.shuffleModeEnabled)
            if (next == index || next !in 0 until count) break
            index = next
        }
        return result
    }
    private fun updateProgressLoop(player: Player) {
        if (player.isPlaying) {
            if (progressJob?.isActive != true) {
                progressJob = uiScope.launch {
                    while (isActive && attachedController === player) {
                        delay(500L)
                        if (attachedController !== player) break
                        val duration = player.duration
                            .takeIf { it != C.TIME_UNSET && it >= 0L }
                            ?: 0L
                        _playbackState.update {
                            it.copy(
                                positionMs = player.currentPosition.coerceAtLeast(0L),
                                durationMs = duration
                            )
                        }
                    }
                }
            }
        } else {
            progressJob?.cancel()
            progressJob = null
        }
    }

    private fun friendlyPlaybackMessage(error: Throwable): String {
        val causes = generateSequence(error) { it.cause }.take(12).toList()
        val mediaError = causes.filterIsInstance<PlaybackException>().firstOrNull()
        val errorCode = mediaError?.errorCodeName.orEmpty().uppercase()
        val responseCode = causes
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull()
            ?.responseCode

        if (causes.any { it is UnknownHostException || it is NoRouteToHostException }) {
            return "No internet connection. Connect Wi-Fi or mobile data to stream this song."
        }
        val socketMessage = causes.filterIsInstance<SocketException>()
            .firstOrNull()?.message.orEmpty().lowercase()
        if (socketMessage.contains("network is unreachable") ||
            socketMessage.contains("no route to host")
        ) {
            return "No internet connection. Connect Wi-Fi or mobile data to stream this song."
        }
        if (causes.any { it is SocketTimeoutException } ||
            errorCode.contains("NETWORK_CONNECTION_TIMEOUT")
        ) {
            return "Your connection is too slow right now. Check the signal and tap Play to retry."
        }
        if (responseCode == 403 || responseCode == 429) {
            return "YouTube temporarily rejected this stream. Try again in a moment or choose another song."
        }
        if (responseCode == 404 || responseCode == 410) {
            return "This stream link has expired. Tap Play to request a fresh link."
        }
        if (errorCode.contains("NETWORK_CONNECTION_FAILED")) {
            return "The internet connection dropped. Reconnect and tap Play to continue."
        }
        if (errorCode.contains("DECODING_FORMAT_UNSUPPORTED") ||
            errorCode.contains("PARSING_CONTAINER_MALFORMED")
        ) {
            return "This song's audio format could not be decoded. Try another version of the song."
        }
        return "This song couldn't be played. Check your connection or try another song."
    }

    private fun reportPlaybackError(error: Throwable, request: Long) {
        if (!isLatestRequest(request)) return
        val message = friendlyPlaybackMessage(error)
        runCatching {
            android.util.Log.e("SonaraPlayback", "Could not start playback: ${error.message}", error)
        }
        progressJob?.cancel()
        progressJob = null
        _playbackState.update {
            it.copy(isPlaying = false, isBuffering = false, errorMessage = message)
        }
        playbackErrorHandler?.invoke(IllegalStateException(message, error))
    }

    private fun reportControlError(error: Throwable) {
        val message = error.message?.takeIf(String::isNotBlank)
            ?: "That playback control is temporarily unavailable."
        _playbackState.update { it.copy(errorMessage = message) }
    }

    @Synchronized
    private fun isLatestRequest(request: Long): Boolean =
        requestGeneration == request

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
        requestGeneration += 1
        desiredPlayWhenReady = false
        progressJob?.cancel()
        progressJob = null
        workerScope.cancel()
        uiScope.cancel()

        attachedController?.let { controller ->
            playerListener?.let(controller::removeListener)
        }
        attachedController = null
        playerListener = null
        cachedQueueTrackIds = emptyList()
        cachedQueueSize = -1
        queueSnapshotInvalidated = true
        lastLoggedTrackId = null
        playbackErrorHandler = null
        preferredShuffleEnabled = null
        preferredRepeatMode = null

        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        _playbackState.value = PlaybackSnapshot()
    }
}
