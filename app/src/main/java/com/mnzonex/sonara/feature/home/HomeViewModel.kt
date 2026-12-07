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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val tracks: List<Track> = emptyList(),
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

    init {
        viewModelScope.launch {
            localMusicRepository.observeLocalTracks().collect { tracks ->
                _uiState.update { current -> current.copy(tracks = tracks) }
            }
        }
    }

    fun scanLocalMusic() {
        if (scanJob?.isActive == true) return
        scanJob = viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, message = null) }
            try {
                val count = localMusicRepository.scanAndReplace()
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        message = if (count == 0) {
                            "No music files were found on this device."
                        } else {
                            "Found $count tracks on this device."
                        }
                    )
                }
            } catch (_: SecurityException) {
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        message = "Allow audio access to scan music on this device."
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        message = "The music library could not be scanned. Please try again."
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
        playbackController.release()
        super.onCleared()
    }
}
