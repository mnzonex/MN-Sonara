package com.mnzonex.sonara.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mnzonex.sonara.di.AppContainer

class HomeViewModelFactory(
    private val appContainer: AppContainer
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(HomeViewModel::class.java)) {
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
        return HomeViewModel(
            localMusicRepository = appContainer.localMusicRepository,
            playbackController = appContainer.createPlaybackController(),
            localLibraryRepository = appContainer.localLibraryRepository,
            downloadsRepository = appContainer.downloads,
            loadAutoplayTracks = { videoId ->
                appContainer.youtubeMusicCatalogProvider.toTracks(
                    appContainer.youtubeMusicCatalogProvider.next(videoId).songs
                )
            }
        ) as T
    }
}
