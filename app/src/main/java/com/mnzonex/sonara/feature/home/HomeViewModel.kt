package com.mnzonex.sonara.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mnzonex.sonara.core.player.LocalPlaybackController
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.domain.repository.LocalMusicRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val tracks: List<Track> = emptyList(),
    val hasAudioAccess: Boolean = false,
    val isScanning: Boolean = false,
    val message: String? = null
)

class HomeViewModel(
    private val localMusicRepository: LocalMusicRepository,
    private val playbackController: LocalPlaybackController
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private var mediaObserverJob: Job? = null

    init {
        viewModelScope.launch {
            localMusicRepository.observeLocalTracks().collect { tracks ->
                _uiState.update { current -> current.copy(tracks = tracks) }
            }
        }
    }

    fun onAppForegroundedWithAudioAccess() {
        _uiState.update { it.copy(hasAudioAccess = true, message = null) }
        if (mediaObserverJob?.isActive != true) {
            mediaObserverJob = viewModelScope.launch {
                localMusicRepository.observeMediaChanges()
                    .debounce(650L)
                    .collect { refreshLocalLibrary() }
            }
        }
        refreshLocalLibrary()
    }

    fun onAppBackgrounded() {
        mediaObserverJob?.cancel()
        mediaObserverJob = null
    }

    fun onAudioAccessDenied() {
        _uiState.update {
            it.copy(
                tracks = emptyList(),
                hasAudioAccess = false,
                isScanning = false,
                message = "Sonara needs access to audio on this device to show your music. You can allow it when asked again."
            )
        }
    }

    private fun refreshLocalLibrary() {
        if (scanJob?.isActive == true) return

        scanJob = viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, message = null) }
            try {
                val count = localMusicRepository.scanAndReplace()
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        message = if (count == 0) {
                            "No music found yet. Add songs to your device and Sonara will find them automatically."
                        } else {
                            null
                        }
                    )
                }
            } catch (_: SecurityException) {
                _uiState.update {
                    it.copy(
                        tracks = emptyList(),
                        hasAudioAccess = false,
                        isScanning = false,
                        message = "Audio access is needed to show music from this device."
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        message = "Your music library could not be refreshed. Sonara will try again next time."
                    )
                }
            }
        }
    }

    fun play(track: Track) {
        val tracks = _uiState.value.tracks
        val index = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.playQueue(tracks, index) { error ->
            _uiState.update {
                it.copy(message = error.message ?: "Playback could not be started.")
            }
        }
    }

    override fun onCleared() {
        onAppBackgrounded()
        playbackController.release()
        super.onCleared()
    }
}
