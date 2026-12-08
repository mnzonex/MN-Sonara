package com.mnzonex.sonara.core.player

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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.mnzonex.sonara.SonaraApplication
import java.io.File

@UnstableApi
class SonaraPlaybackService : MediaSessionService() {
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    @Volatile private var audioCache: SimpleCache? = null

    private val fadeHandler = Handler(Looper.getMainLooper())
    private var fadeRunnable: Runnable? = null
    private var fadeProgress = 1f

    override fun onCreate() {
        super.onCreate()

        val module = (application as SonaraApplication).container.youtubeMusicModule

        val dataSourceFactory = SonaraMediaDataSourceFactory(
            context = this,
            httpClient = module.streamingHttpClient,
            cacheProvider = ::getOrCreateAudioCache,
            resolver = module.streamResolver
        )

        val audioLoadControl = DefaultLoadControl.Builder()
            // This is an audio-only player. A 4 MiB target comfortably covers the default
            // 50-second buffer window for common music bitrates without the larger generic
            // audio target on memory-constrained devices.
            .setTargetBufferBytes(TARGET_AUDIO_BUFFER_BYTES)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setLoadControl(audioLoadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                // Let Android manage focus and pause when headphones are unplugged.
                setAudioAttributes(AudioAttributes.DEFAULT, true)
                setHandleAudioBecomingNoisy(true)
            }

        installTrackFadeIn(exoPlayer)
        player = exoPlayer
        mediaSession = MediaSession.Builder(this, exoPlayer).build()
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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        fadeRunnable?.let(fadeHandler::removeCallbacks)
        fadeRunnable = null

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
    }
}
