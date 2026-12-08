package com.mnzonex.sonara.core.player

import androidx.media3.common.AudioAttributes
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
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
    private var audioCache: SimpleCache? = null

    override fun onCreate() {
        super.onCreate()

        val module = (application as SonaraApplication).container.youtubeMusicModule
        val cache = SimpleCache(
            File(cacheDir, "sonara-audio"),
            LeastRecentlyUsedCacheEvictor(MAX_AUDIO_CACHE_BYTES),
            StandaloneDatabaseProvider(this)
        )
        audioCache = cache

        val dataSourceFactory = SonaraMediaDataSourceFactory(
            context = this,
            httpClient = module.streamingHttpClient,
            cache = cache,
            resolver = module.streamResolver
        )

        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                // Let Android manage focus and pause when headphones are unplugged.
                setAudioAttributes(AudioAttributes.DEFAULT, true)
                setHandleAudioBecomingNoisy(true)
            }

        player = exoPlayer
        mediaSession = MediaSession.Builder(this, exoPlayer).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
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
    }
}
