package com.mnzonex.sonara.core.player

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.mnzonex.sonara.R
import com.mnzonex.sonara.SonaraApplication
import com.mnzonex.sonara.domain.repository.LocalLibraryRepository
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.cancel

@UnstableApi
class SonaraPlaybackService : MediaSessionService() {
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    @Volatile private var audioCache: SimpleCache? = null
    private var audioManager: AudioManager? = null
    private var audioEffectsController: SonaraAudioEffectsController? = null
    private var spatialAudioProcessor: SonaraSpatialAudioProcessor? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null
    private val listeningScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var listeningJob: Job? = null

    private val fadeHandler = Handler(Looper.getMainLooper())
    private var fadeRunnable: Runnable? = null
    private var fadeProgress = 1f

    override fun onCreate() {
        super.onCreate()

        val container = (application as SonaraApplication).container
        val module = container.youtubeMusicModule

        val dataSourceFactory = SonaraMediaDataSourceFactory(
            context = this,
            httpClient = module.streamingHttpClient,
            cacheProvider = ::getOrCreateAudioCache,
            resolver = module.streamResolver,
            downloadedFileFor = container.downloads::fileFor
        )

        val audioLoadControl = DefaultLoadControl.Builder()
            // This is an audio-only player. A 4 MiB target comfortably covers the default
            // 50-second buffer window for common music bitrates without the larger generic
            // audio target on memory-constrained devices.
            .setTargetBufferBytes(TARGET_AUDIO_BUFFER_BYTES)
            .build()

        // The PCM processor is attached before AudioTrack so the headphone spatial
        // effect works even on devices without a usable Android Virtualizer implementation.
        val spatial = SonaraSpatialAudioProcessor(this)
        spatialAudioProcessor = spatial
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf(spatial))
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .build()
        }

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setLoadControl(audioLoadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                // Let Android manage focus and pause when headphones are unplugged.
                setAudioAttributes(AudioAttributes.DEFAULT, true)
                setHandleAudioBecomingNoisy(true)
            }

        // Effects must attach to this player's AudioTrack session, never the device-wide
        // output mix. The generated ID is retained by ExoPlayer for its lifetime.
        val manager = getSystemService(AUDIO_SERVICE) as AudioManager
        audioManager = manager
        val sessionId = manager.generateAudioSessionId()
        val headphoneRoute = isHeadphoneRouteConnected(manager)
        spatial.updateHeadphoneRoute(headphoneRoute)
        if (sessionId > 0) {
            runCatching { exoPlayer.setAudioSessionId(sessionId) }
                .onSuccess {
                    audioEffectsController = SonaraAudioEffectsController(this, sessionId).also { controller ->
                        controller.updateOutputRoute(headphoneRoute)
                    }
                }
        }
        registerAudioDeviceCallback(manager, spatial)

        installTrackFadeIn(exoPlayer)
        player = exoPlayer
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this).build().apply {
            setSmallIcon(R.drawable.ic_sonara_notification)
        }
        setMediaNotificationProvider(notificationProvider)
        mediaSession = MediaSession.Builder(this, exoPlayer).build()
        startListeningTimeTracking(exoPlayer, container.localLibraryRepository)
    }

    /**
     * The disk cache is initialized only for the first YouTube Music request. SimpleCache scans
     * its index on construction, so doing this from onCreate() would block service/UI startup
     * even for people who only play local files.
     */
    @Synchronized
    private fun getOrCreateAudioCache(): SimpleCache {
        return audioCache ?: SimpleCache(
            File(cacheDir, "sonara-audio"),
            LeastRecentlyUsedCacheEvictor(MAX_AUDIO_CACHE_BYTES),
            StandaloneDatabaseProvider(this)
        ).also { audioCache = it }
    }

    private fun registerAudioDeviceCallback(
        manager: AudioManager,
        spatial: SonaraSpatialAudioProcessor
    ) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                val connected = isHeadphoneRouteConnected(manager)
                spatial.updateHeadphoneRoute(connected)
                audioEffectsController?.updateOutputRoute(connected)
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                val connected = isHeadphoneRouteConnected(manager)
                spatial.updateHeadphoneRoute(connected)
                audioEffectsController?.updateOutputRoute(connected)
            }
        }
        audioDeviceCallback = callback
        manager.registerAudioDeviceCallback(callback, fadeHandler)
    }

    private fun isHeadphoneRouteConnected(manager: AudioManager): Boolean =
        manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { device ->
            val name = device.productName.toString().lowercase()
            when (device.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_HEARING_AID -> true
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO ->
                    !name.contains("speaker") && !name.contains("soundbar")
                else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    device.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
        }

    private fun installTrackFadeIn(exoPlayer: ExoPlayer) {
        exoPlayer.addListener(object : Player.Listener {
            override fun onMediaItemTransition(
                mediaItem: androidx.media3.common.MediaItem?,
                reason: Int
            ) {
                fadeRunnable?.let(fadeHandler::removeCallbacks)
                fadeRunnable = null
                fadeProgress = 0f
                exoPlayer.volume = 0f
                startFadeWhenReady(exoPlayer)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) startFadeWhenReady(exoPlayer)
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady) startFadeWhenReady(exoPlayer)
            }
        })
    }

    private fun startFadeWhenReady(exoPlayer: ExoPlayer) {
        if (fadeProgress >= 1f ||
            !exoPlayer.playWhenReady ||
            exoPlayer.playbackState != Player.STATE_READY ||
            fadeRunnable != null
        ) return

        val startedAt = SystemClock.elapsedRealtime() -
            (fadeProgress * TRACK_FADE_DURATION_MS).toLong()

        val step = object : Runnable {
            override fun run() {
                if (player !== exoPlayer) {
                    fadeRunnable = null
                    return
                }
                if (!exoPlayer.playWhenReady) {
                    fadeRunnable = null
                    return
                }

                fadeProgress = (
                    (SystemClock.elapsedRealtime() - startedAt).toFloat() /
                        TRACK_FADE_DURATION_MS
                    ).coerceIn(0f, 1f)
                exoPlayer.volume = fadeProgress

                if (fadeProgress < 1f) {
                    fadeHandler.postDelayed(this, FADE_FRAME_INTERVAL_MS)
                } else {
                    fadeRunnable = null
                }
            }
        }

        fadeRunnable = step
        fadeHandler.post(step)
    }

    private fun startListeningTimeTracking(
        exoPlayer: ExoPlayer,
        repository: LocalLibraryRepository
    ) {
        listeningJob?.cancel()
        listeningJob = listeningScope.launch {
            var trackedMediaId: String? = null
            var trackedSourceId: String? = null
            var segmentStartedAtEpochMs = 0L
            var accumulatedMs = 0L
            var lastTickElapsedMs = SystemClock.elapsedRealtime()

            suspend fun flushSegment() {
                val mediaId = trackedMediaId
                val sourceId = trackedSourceId
                val duration = accumulatedMs
                if (!mediaId.isNullOrBlank() && !sourceId.isNullOrBlank() && duration > 0L) {
                    runCatching {
                        repository.recordListeningDuration(
                            trackId = mediaId,
                            sourceId = sourceId,
                            playedAtEpochMs = segmentStartedAtEpochMs,
                            listenedDurationMs = duration
                        )
                    }.onFailure { error ->
                        android.util.Log.w("SonaraListening", "Could not save listening time.", error)
                    }
                }
                accumulatedMs = 0L
                segmentStartedAtEpochMs = System.currentTimeMillis()
            }

            try {
                while (isActive) {
                    delay(LISTENING_SAMPLE_INTERVAL_MS)
                    val nowElapsed = SystemClock.elapsedRealtime()
                    val delta = (nowElapsed - lastTickElapsedMs).coerceIn(0L, MAX_LISTENING_SAMPLE_DELTA_MS)
                    lastTickElapsedMs = nowElapsed

                    // Media3 player access is confined to the player application looper.
                    // The database and duration aggregation remain on the IO dispatcher.
                    val (mediaId, uri, isPlaying) = withContext(Dispatchers.Main.immediate) {
                        val item = exoPlayer.currentMediaItem
                        Triple(
                            item?.mediaId?.takeIf(String::isNotBlank),
                            item?.localConfiguration?.uri?.toString().orEmpty(),
                            exoPlayer.isPlaying
                        )
                    }
                    val sourceId = when {
                        uri.startsWith("sonara://ytm/", ignoreCase = true) -> "youtube_music"
                        uri.startsWith("content://", ignoreCase = true) ||
                            uri.startsWith("file://", ignoreCase = true) -> "local"
                        else -> null
                    }

                    if (!isPlaying || mediaId == null || sourceId == null) {
                        flushSegment()
                        trackedMediaId = null
                        trackedSourceId = null
                        continue
                    }

                    if (trackedMediaId != mediaId || trackedSourceId != sourceId) {
                        flushSegment()
                        trackedMediaId = mediaId
                        trackedSourceId = sourceId
                        segmentStartedAtEpochMs = (System.currentTimeMillis() - delta).coerceAtLeast(0L)
                        accumulatedMs = delta
                    } else {
                        accumulatedMs += delta
                    }

                    if (accumulatedMs >= LISTENING_FLUSH_INTERVAL_MS) {
                        flushSegment()
                    }
                }
            } finally {
                withContext(NonCancellable) { flushSegment() }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        listeningJob?.cancel()
        listeningJob = null
        listeningScope.cancel()
        fadeRunnable?.let(fadeHandler::removeCallbacks)
        fadeRunnable = null

        audioDeviceCallback?.let { callback ->
            audioManager?.unregisterAudioDeviceCallback(callback)
        }
        audioDeviceCallback = null
        audioEffectsController?.close()
        audioEffectsController = null
        spatialAudioProcessor?.close()
        spatialAudioProcessor = null
        audioManager = null

        mediaSession?.release()
        mediaSession = null

        player?.release()
        player = null

        audioCache?.release()
        audioCache = null

        super.onDestroy()
    }

    private companion object {
        const val MAX_AUDIO_CACHE_BYTES = 128L * 1024L * 1024L
        const val TARGET_AUDIO_BUFFER_BYTES = 4 * 1024 * 1024
        const val TRACK_FADE_DURATION_MS = 650L
        const val FADE_FRAME_INTERVAL_MS = 16L
        const val LISTENING_SAMPLE_INTERVAL_MS = 5_000L
        const val MAX_LISTENING_SAMPLE_DELTA_MS = 7_500L
        const val LISTENING_FLUSH_INTERVAL_MS = 10_000L
    }
}
