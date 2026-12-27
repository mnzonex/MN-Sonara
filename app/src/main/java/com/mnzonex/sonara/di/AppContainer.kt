package com.mnzonex.sonara.di

import android.content.Context
import com.mnzonex.sonara.core.database.SonaraDatabase
import com.mnzonex.sonara.core.player.LocalPlaybackController
import com.mnzonex.sonara.data.repository.LocalMusicRepositoryImpl
import com.mnzonex.sonara.data.repository.LocalLibraryRepositoryImpl
import com.mnzonex.sonara.data.scanner.MediaStoreLocalAudioScanner
import com.mnzonex.sonara.domain.repository.LocalMusicRepository
import com.mnzonex.sonara.domain.repository.LocalLibraryRepository
import com.mnzonex.sonara.source.youtube.YouTubeMusicModule
import com.mnzonex.sonara.feature.player.lyrics.LyricsRepository
import com.mnzonex.sonara.data.download.TrackDownloads

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = SonaraDatabase.getInstance(appContext)
    val youtubeMusicModule = YouTubeMusicModule()
    val downloads = TrackDownloads(
        context = appContext,
        dao = database.downloadDao(),
        resolver = youtubeMusicModule.streamResolver,
        http = youtubeMusicModule.streamingHttpClient
    )

    val localMusicRepository: LocalMusicRepository = LocalMusicRepositoryImpl(
        dao = database.localTrackDao(),
        scanner = MediaStoreLocalAudioScanner(appContext)
    )

    val localLibraryRepository: LocalLibraryRepository = LocalLibraryRepositoryImpl(
        dao = database.localTrackDao()
    )

    /** YouTube Music catalogue API used by Search, Album, Artist and Lyrics screens. */
    val youtubeMusic = youtubeMusicModule.music

    /** Adapter for Sonara's shared catalogue-provider registry. */
    val youtubeMusicCatalogProvider = youtubeMusicModule.catalogProvider

    val lyricsRepository = LyricsRepository(
        http = youtubeMusicModule.httpClient,
        catalog = youtubeMusicCatalogProvider,
        cache = database.lyricsCacheDao(),
        cachePolicyPreferences = appContext.getSharedPreferences("sonara_lyrics_state", Context.MODE_PRIVATE)
    )

    fun createPlaybackController(): LocalPlaybackController =
        LocalPlaybackController(appContext)
}
