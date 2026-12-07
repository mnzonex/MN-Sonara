package com.mnzonex.sonara.di

import android.content.Context
import com.mnzonex.sonara.core.database.SonaraDatabase
import com.mnzonex.sonara.core.player.LocalPlaybackController
import com.mnzonex.sonara.data.repository.LocalMusicRepositoryImpl
import com.mnzonex.sonara.data.scanner.MediaStoreLocalAudioScanner
import com.mnzonex.sonara.domain.repository.LocalMusicRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = SonaraDatabase.getInstance(appContext)

    val localMusicRepository: LocalMusicRepository = LocalMusicRepositoryImpl(
        dao = database.localTrackDao(),
        scanner = MediaStoreLocalAudioScanner(appContext)
    )

    fun createPlaybackController(): LocalPlaybackController =
        LocalPlaybackController(appContext)
}
