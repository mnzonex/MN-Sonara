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

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = SonaraDatabase.getInstance(appContext)

    val localMusicRepository: LocalMusicRepository = LocalMusicRepositoryImpl(
        dao = database.localTrackDao(),
        scanner = MediaStoreLocalAudioScanner(appContext)
    )

    val localLibraryRepository: LocalLibraryRepository = LocalLibraryRepositoryImpl(
        dao = database.localTrackDao()
    )

    val youtubeMusicModule = YouTubeMusicModule()

    /** YouTube Music catalogue API used by Search, Album, Artist and Lyrics screens. */
    val youtubeMusic = youtubeMusicModule.music

    /** Adapter for Sonara's shared catalogue-provider registry. */
    val youtubeMusicCatalogProvider = youtubeMusicModule.catalogProvider

    val lyricsRepository = LyricsRepository(
        http = youtubeMusicModule.httpClient,
        catalog = youtubeMusicCatalogProvider,
        cache = database.lyricsCacheDao()
    )

    fun createPlaybackController(): LocalPlaybackController =
        LocalPlaybackController(appContext)
}
