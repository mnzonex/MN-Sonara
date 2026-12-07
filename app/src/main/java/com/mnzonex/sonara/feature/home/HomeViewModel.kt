package com.mnzonex.sonara.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mnzonex.sonara.core.player.PlaybackController
import com.mnzonex.sonara.core.player.PlaybackSnapshot
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.domain.repository.LocalMusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HomeUiState(
    val tracks: List<Track> = emptyList(),
    val hasAudioAccess: Boolean = false,
    val isScanning: Boolean = false,
    val message: String? = null
)

class HomeViewModel(
    private val localMusicRepository: LocalMusicRepository,
    private val playbackController: PlaybackController
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    val playbackState: StateFlow<PlaybackSnapshot> = playbackController.playbackState

    private var scanJob: Job? = null
    private var scanRequested = false
    private var mediaObserverJob: Job? = null

    init {
        viewModelScope.launch {
            localMusicRepository.observeLocalTracks().collect { tracks ->
                _uiState.update { current -> current.copy(tracks = tracks) }
            }
        }
    }

    @OptIn(FlowPreview::class)
    fun onAppForegroundedWithAudioAccess() {
        _uiState.update { it.copy(hasAudioAccess = true, message = null) }
        playbackController.connect()

        if (mediaObserverJob?.isActive != true) {
            mediaObserverJob = viewModelScope.launch {
                localMusicRepository.observeMediaChanges()
                    .debounce(650L)
                    .catch { error ->
                        if (error is SecurityException) {
                            markAudioAccessRevoked()
                        } else {
                            _uiState.update {
                                it.copy(
                                    message = "Automatic library updates are temporarily unavailable. Sonara will refresh again when you reopen it."
                                )
                            }
                        }
                    }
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
        scanRequested = false
        scanJob?.cancel()
        scanJob = null
        onAppBackgrounded()
        _uiState.update {
            it.copy(
                tracks = emptyList(),
                hasAudioAccess = false,
                isScanning = false,
                message = "Sonara needs access to audio on this device to show your music."
            )
        }
    }

    private fun markAudioAccessRevoked() {
        scanRequested = false
        onAppBackgrounded()
        _uiState.update {
            it.copy(
                tracks = emptyList(),
                hasAudioAccess = false,
                isScanning = false,
                message = "Audio access is needed to show music from this device."
            )
        }
    }

    /**
     * Coalesces refresh requests. If MediaStore changes while a scan is in progress,
     * one more scan is queued instead of silently dropping the change notification.
     */
    private fun refreshLocalLibrary() {
        scanRequested = true
        if (scanJob?.isActive == true) return

        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val thisJob = currentCoroutineContext()[Job]
            try {
                while (scanRequested && currentCoroutineContext().isActive) {
                    scanRequested = false
                    _uiState.update { it.copy(isScanning = true, message = null) }

                    try {
                        val count = localMusicRepository.scanAndReplace()
                        _uiState.update {
                            it.copy(
                                message = if (count == 0) {
                                    "No music found yet. Add songs to your device and Sonara will find them automatically."
                                } else {
                                    null
                                }
                            )
                        }
                    } catch (error: SecurityException) {
                        scanRequested = false
                        markAudioAccessRevoked()
                        break
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        _uiState.update {
                            it.copy(
                                message = "Your music library could not be refreshed. Your saved library has been kept; Sonara will try again next time."
                            )
                        }
                        if (!scanRequested) break
                    }
                }
            } finally {
                if (scanJob === thisJob) {
                    _uiState.update { it.copy(isScanning = false) }
                }
            }
        }

        scanJob = job
        job.invokeOnCompletion {
            if (scanJob === job) scanJob = null
        }
        job.start()
    }

    fun play(track: Track) {
        val tracks = _uiState.value.tracks
        val index = tracks.indexOfFirst { it.id == track.id }
        if (index < 0) {
            _uiState.update {
                it.copy(message = "This song is no longer available. Sonara is refreshing your library.")
            }
            refreshLocalLibrary()
            return
        }

        _uiState.update { it.copy(message = null) }
        playbackController.playQueue(tracks, index) { error ->
            val friendlyMessage = error.message?.takeIf(String::isNotBlank)
                ?: "This audio could not be played. Try another song."
            _uiState.update { it.copy(message = friendlyMessage) }
        }
    }

    /** The row's action button toggles the selected item instead of restarting it. */
    fun togglePlayback(track: Track) {
        val current = playbackController.playbackState.value
        if (current.currentTrackId == track.id && current.errorMessage == null) {
            playbackController.togglePlayback()
        } else {
            // A failed item is rebuilt as a fresh queue rather than toggling a dead player.
            play(track)
        }
    }

    fun toggleCurrentPlayback() {
        val current = playbackController.playbackState.value
        val track = _uiState.value.tracks.firstOrNull { it.id == current.currentTrackId }
        if (track != null && current.errorMessage != null) {
            play(track)
        } else {
            playbackController.togglePlayback()
        }
    }

    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)

    fun skipToNext() = playbackController.skipToNext()

    fun skipToPrevious() = playbackController.skipToPrevious()

    override fun onCleared() {
        onAppBackgrounded()
        playbackController.release()
        super.onCleared()
    }
}
