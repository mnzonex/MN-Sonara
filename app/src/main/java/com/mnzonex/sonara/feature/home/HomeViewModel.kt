package com.mnzonex.sonara.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mnzonex.sonara.core.player.PlaybackController
import com.mnzonex.sonara.core.player.PlaybackSnapshot
import com.mnzonex.sonara.core.player.TrackPlaybackState
import com.mnzonex.sonara.core.database.DownloadEntity
import com.mnzonex.sonara.data.download.TrackDownloads
import com.mnzonex.sonara.domain.model.ListeningTimeStats
import com.mnzonex.sonara.domain.model.MusicPlaylist
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.domain.repository.LocalLibraryRepository
import com.mnzonex.sonara.domain.repository.LocalMusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HomeUiState(
    val tracks: List<Track> = emptyList(),
    val hasAudioAccess: Boolean = false,
    val isScanning: Boolean = false,
    val message: String? = null
)

data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

/** Playback fields used by playlist surfaces; deliberately excludes the 500 ms progress ticker. */
data class PlaylistPlaybackUiState(
    val currentTrackId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val queueTrackIds: List<String> = emptyList(),
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0
)

class HomeViewModel(
    private val localMusicRepository: LocalMusicRepository,
    private val playbackController: PlaybackController,
    private val localLibraryRepository: LocalLibraryRepository? = null,
    private val downloadsRepository: TrackDownloads? = null,
    private val loadAutoplayTracks: suspend (String) -> List<Track> = { emptyList() }
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    val playbackState: StateFlow<PlaybackSnapshot> = playbackController.playbackState
    private val _activeQueueTracks = MutableStateFlow<List<Track>>(emptyList())
    val activeQueueTracks: StateFlow<List<Track>> = _activeQueueTracks.asStateFlow()

    // Keep the expensive player layout stable while the 500 ms playback clock advances.
    // Only the seek bar and synchronized-lyrics leaf collect playbackProgressState.
    val nowPlayingState: StateFlow<PlaybackSnapshot> = playbackState
        .map { it.copy(positionMs = 0L) }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            playbackState.value.copy(positionMs = 0L)
        )

    val playbackProgressState: StateFlow<PlaybackProgress> = playbackState
        .map { PlaybackProgress(it.positionMs, it.durationMs) }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            PlaybackProgress(playbackState.value.positionMs, playbackState.value.durationMs)
        )

    // Library rows only need transport state. Exclude position/duration updates (2x per second)
    // so a playing song never forces the full library list to recompose while scrolling.
    val trackPlaybackState: StateFlow<TrackPlaybackState> = playbackState
        .map { TrackPlaybackState(it.currentTrackId, it.isPlaying, it.isBuffering) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrackPlaybackState())

    // Playlist cards need queue membership and playback modes, but not the changing playhead.
    val playlistUiState: StateFlow<PlaylistPlaybackUiState> = playbackState
        .map {
            PlaylistPlaybackUiState(
                currentTrackId = it.currentTrackId,
                isPlaying = it.isPlaying,
                isBuffering = it.isBuffering,
                queueTrackIds = it.queueTrackIds,
                shuffleEnabled = it.shuffleEnabled,
                repeatMode = it.repeatMode
            )
        }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            PlaylistPlaybackUiState()
        )

    // The mini-player has no seek bar, so don't subscribe it to the 500 ms progress ticker either.
    val miniPlayerState: StateFlow<PlaybackSnapshot> = playbackState
        .map { it.copy(positionMs = 0L, durationMs = 0L) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaybackSnapshot())

    private val emptyTracks = MutableStateFlow(emptyList<Track>())
    val favoriteTracks: StateFlow<List<Track>> = localLibraryRepository
        ?.observeFavorites()
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
        ?: emptyTracks
    val recentlyPlayedTracks: StateFlow<List<Track>> = localLibraryRepository
        ?.observeRecentlyPlayed()
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
        ?: emptyTracks
    val mostPlayedTracks: StateFlow<List<Track>> = localLibraryRepository
        ?.observeMostPlayed()
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
        ?: emptyTracks
    val listeningTimeStats: StateFlow<ListeningTimeStats> = localLibraryRepository
        ?.observeListeningTimeStats()
        ?.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ListeningTimeStats()
        )
        ?: MutableStateFlow(ListeningTimeStats())
    val playlists: StateFlow<List<MusicPlaylist>> = combine(
        localLibraryRepository?.observePlaylists() ?: flowOf(emptyList()),
        favoriteTracks
    ) { saved, favorites ->
        val likedSongs = if (favorites.isNotEmpty()) {
            listOf(MusicPlaylist(LIKED_SONGS_PLAYLIST_ID, "Liked Songs", 0L, 0L))
        } else {
            emptyList()
        }
        likedSongs + saved.filterNot { it.id == LIKED_SONGS_PLAYLIST_ID }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val playlistMemberships: StateFlow<Map<String, Set<String>>> = playlists.flatMapLatest { available ->
        val repository = localLibraryRepository
        val regularPlaylists = available.filterNot { it.id == LIKED_SONGS_PLAYLIST_ID }
        if (repository == null || regularPlaylists.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(regularPlaylists.map { repository.observePlaylistTracks(it.id) }) { lists ->
                buildMap<String, MutableSet<String>> {
                    regularPlaylists.forEachIndexed { index, playlist ->
                        lists[index].forEach { track ->
                            getOrPut(track.id) { mutableSetOf() }.add(playlist.id)
                        }
                    }
                }.mapValues { (_, ids) -> ids.toSet() }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
    val downloadedTracks: StateFlow<List<Track>> = downloadsRepository
        ?.completedTracks
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
        ?: emptyTracks

    val downloadRecords: StateFlow<List<DownloadEntity>> = downloadsRepository
        ?.all
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
        ?: MutableStateFlow(emptyList())

    private var lastObservedPlaybackTrackId: String? = null
    private var lastRecordedPlayingTrackId: String? = null
    private var scanJob: Job? = null
    private var scanRequested = false
    private var mediaObserverJob: Job? = null
    private var lastRequestedQueue: List<Track> = emptyList()
    private var lastRequestedIndex: Int = 0
    private var autoQueueJob: Job? = null
    private var autoQueueGeneration = 0L
    private var autoQueueAnchorTrackId: String? = null

    init {
        viewModelScope.launch {
            localMusicRepository.observeLocalTracks().collect { tracks ->
                _uiState.update { current -> current.copy(tracks = tracks) }
                recordPlayingTrackIfReady(playbackController.playbackState.value)
            }
        }

        viewModelScope.launch {
            playbackController.playbackState.collect { snapshot ->
                recordPlayingTrackIfReady(snapshot)
                maybeAppendYouTubeAutoplay(snapshot)
            }
        }
    }

    /**
     * A notification/external playback event can arrive before MediaStore finishes loading.
     * Retry when either playback state or the local library changes, and count one play per
     * track transition (not once for every pause/resume state update).
     */
    private fun recordPlayingTrackIfReady(snapshot: PlaybackSnapshot) {
        val trackId = snapshot.currentTrackId
        if (trackId != lastObservedPlaybackTrackId) {
            lastObservedPlaybackTrackId = trackId
            lastRecordedPlayingTrackId = null
        }

        if (trackId == null || !snapshot.isPlaying || trackId == lastRecordedPlayingTrackId) {
            return
        }

        val track = _uiState.value.tracks.firstOrNull { it.id == trackId }
            ?: lastRequestedQueue.firstOrNull { it.id == trackId }
            ?: favoriteTracks.value.firstOrNull { it.id == trackId }
            ?: downloadedTracks.value.firstOrNull { it.id == trackId }
        val repository = localLibraryRepository ?: return
        track ?: return

        lastRecordedPlayingTrackId = trackId
        viewModelScope.launch {
            runCatching {
                if (track.isLocal) repository.recordLocalPlay(track.id)
                else if (track.sourceId == "youtube_music") repository.recordOnlinePlay(track)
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
    fun refreshLibrary() {
        if (_uiState.value.hasAudioAccess) {
            refreshLocalLibrary()
        } else {
            onAudioAccessDenied()
        }
    }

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

    private fun resetAutoQueueContinuation() {
        autoQueueGeneration += 1L
        autoQueueAnchorTrackId = null
        autoQueueJob?.cancel()
        autoQueueJob = null
    }

    /**
     * Ask YouTube Music for the next related tracks while the current song still plays.
     * The new tracks are appended to the existing Media3 timeline, not installed as a new queue.
     * If the current item ends while the request is in flight, appendToQueue resumes at the first
     * appended item automatically.
     */
    private suspend fun loadAutoplayTracksWithRetry(
        videoId: String,
        generation: Long
    ): List<Track> {
        var lastError: Exception? = null
        repeat(MAX_AUTOPLAY_REQUEST_ATTEMPTS) { attempt ->
            if (generation != autoQueueGeneration) return emptyList()
            try {
                val tracks = loadAutoplayTracks(videoId)
                if (tracks.isNotEmpty()) return tracks
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                lastError = error
            }

            if (attempt < MAX_AUTOPLAY_REQUEST_ATTEMPTS - 1) {
                delay(AUTOPLAY_RETRY_DELAY_MS)
            }
        }

        lastError?.let { error ->
            runCatching {
                android.util.Log.w(
                    "SonaraAutoplay",
                    "Could not load related tracks for $videoId after retry.",
                    error
                )
            }
        }
        return emptyList()
    }

    private fun maybeAppendYouTubeAutoplay(snapshot: PlaybackSnapshot) {
        if (snapshot.repeatMode != 0) return
        if (!snapshot.isPlaying && !snapshot.isBuffering && !snapshot.isEnded) return

        val currentTrackId = snapshot.currentTrackId ?: return
        val sourceUri = snapshot.sourceUri?.takeIf { it.startsWith("sonara://ytm/") } ?: return
        if (snapshot.currentIndex < 0) return

        val remaining = snapshot.queueSize - snapshot.currentIndex - 1
        if (remaining > 1) return
        // Let the selected track settle first; don't compete with its initial stream request.
        if (!snapshot.isEnded && snapshot.positionMs < AUTOPLAY_PRELOAD_AFTER_MS) return
        if (autoQueueAnchorTrackId == currentTrackId) return

        val videoId = sourceUri.substringAfterLast('/').takeIf(String::isNotBlank) ?: return
        autoQueueAnchorTrackId = currentTrackId
        autoQueueJob?.cancel()
        val generation = autoQueueGeneration

        autoQueueJob = viewModelScope.launch {
            try {
                val candidates = loadAutoplayTracksWithRetry(videoId, generation)
                if (generation != autoQueueGeneration || candidates.isEmpty()) return@launch

                val knownIds = snapshot.queueTrackIds.toHashSet()
                val additions = candidates.asSequence()
                    .filter { track ->
                        !track.isLocal &&
                            track.sourceId == "youtube_music" &&
                            track.playbackUri?.startsWith("sonara://ytm/") == true
                    }
                    .filterNot { track ->
                        track.id == currentTrackId ||
                            track.id in knownIds ||
                            track.playbackUri?.substringAfterLast('/') == videoId
                    }
                    .distinctBy(Track::id)
                    .take(MAX_AUTOPLAY_TRACKS)
                    .toList()

                if (additions.isEmpty() || generation != autoQueueGeneration) return@launch

                lastRequestedQueue = (lastRequestedQueue + additions).distinctBy(Track::id)
                playbackController.appendToQueue(additions) { error ->
                    _uiState.update {
                        it.copy(
                            message = error.message?.takeIf(String::isNotBlank)
                                ?: "The next songs could not be added. Your current music can continue."
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Autoplay is a convenience; a failed recommendation lookup must not stop playback.
            }
        }
    }

    fun renameLocalTrack(trackId: String, newTitle: String) {
        if (trackId.isBlank()) return
        viewModelScope.launch {
            runCatching { localMusicRepository.renameTrack(trackId, newTitle) }
                .onSuccess { refreshLocalLibrary() }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(message = error.message ?: "This song could not be renamed.")
                    }
                }
        }
    }

    fun play(track: Track) {
        resetAutoQueueContinuation()
        if (
            !track.isLocal &&
            track.sourceId == "youtube_music" &&
            track.playbackUri?.startsWith("sonara://ytm/") == true
        ) {
            _activeQueueTracks.value = listOf(track)
            playExternalQueue(listOf(track), 0)
            return
        }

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
        _activeQueueTracks.value = tracks
        lastRequestedQueue = tracks
        lastRequestedIndex = index
        playbackController.playQueue(tracks, index) { error ->
            val friendlyMessage = error.message?.takeIf(String::isNotBlank)
                ?: "This audio could not be played. Try another song."
            _uiState.update { it.copy(message = friendlyMessage) }
        }
    }

    /** Play a YouTube Music search result, album or playlist queue inside Sonara. */
    fun playExternalQueue(tracks: List<Track>, selectedIndex: Int = 0) {
        resetAutoQueueContinuation()
        if (
            tracks.isEmpty() ||
            selectedIndex !in tracks.indices ||
            tracks.any {
                it.sourceId != "youtube_music" ||
                    it.isLocal ||
                    it.playbackUri?.startsWith("sonara://ytm/") != true
            }
        ) {
            _uiState.update {
                it.copy(message = "These YouTube Music tracks could not be added to the player.")
            }
            return
        }

        _activeQueueTracks.value = tracks
        lastRequestedQueue = tracks
        lastRequestedIndex = selectedIndex
        _uiState.update { it.copy(message = null) }
        playbackController.playQueue(tracks, selectedIndex) { error ->
            val friendlyMessage = error.message?.takeIf(String::isNotBlank)
                ?: "This audio could not be played. Try again."
            _uiState.update { it.copy(message = friendlyMessage) }
        }
    }

    /** Apply playlist mode changes immediately when that playlist is the active player queue. */
    fun updatePlaylistPlaybackModes(shuffle: Boolean, repeatAll: Boolean) {
        playbackController.configurePlaybackModes(shuffle, if (repeatAll) 2 else 0)
    }
    /** Play a playlist as its own queue and apply the playlist's shuffle/repeat choices. */
    fun playPlaylistQueue(tracks: List<Track>, shuffle: Boolean, repeatAll: Boolean, selectedIndex: Int = 0) {
        if (tracks.isEmpty() || selectedIndex !in tracks.indices) return
        resetAutoQueueContinuation()
        val targetRepeatMode = if (repeatAll) 2 else 0
        playbackController.configurePlaybackModes(shuffle, targetRepeatMode)
        _activeQueueTracks.value = tracks
        lastRequestedQueue = tracks
        lastRequestedIndex = selectedIndex
        _uiState.update { it.copy(message = null) }
        playbackController.playQueue(tracks, selectedIndex) { error ->
            _uiState.update { state ->
                state.copy(message = error.message?.takeIf(String::isNotBlank)
                    ?: "This playlist could not be played.")
            }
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

    fun playQueueTracks(tracks: List<Track>, selectedIndex: Int) {
        if (tracks.isEmpty() || selectedIndex !in tracks.indices) return
        resetAutoQueueContinuation()
        _activeQueueTracks.value = tracks
        lastRequestedQueue = tracks
        lastRequestedIndex = selectedIndex
        playbackController.playQueue(tracks, selectedIndex) { error ->
            _uiState.update { it.copy(message = error.message ?: "This queue item could not be played.") }
        }
    }

    fun clearPlaybackQueue() {
        resetAutoQueueContinuation()
        _activeQueueTracks.value = emptyList()
        lastRequestedQueue = emptyList()
        lastRequestedIndex = 0
        playbackController.clearQueue()
    }

    fun toggleCurrentPlayback() {
        val current = playbackController.playbackState.value
        if (current.errorMessage != null) {
            val queuedIndex = lastRequestedQueue.indexOfFirst { it.id == current.currentTrackId }
            if (queuedIndex >= 0) {
                play(lastRequestedQueue[queuedIndex])
                return
            }
        }
        playbackController.togglePlayback()
    }

    fun observePlaylistTracks(playlistId: String): Flow<List<Track>> =
        if (playlistId == LIKED_SONGS_PLAYLIST_ID) favoriteTracks
        else localLibraryRepository?.observePlaylistTracks(playlistId) ?: flowOf(emptyList())

    fun observeDownload(trackId: String): Flow<DownloadEntity?> =
        downloadsRepository?.observe(trackId) ?: flowOf(null)

    fun downloadTrack(track: Track) {
        val repository = downloadsRepository ?: return
        viewModelScope.launch {
            runCatching { repository.enqueue(track) }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.message ?: "This song could not be downloaded.") }
                }
        }
    }

    fun downloadCurrentTrack() {
        currentTrack()?.let(::downloadTrack)
    }

    fun removeDownload(trackId: String) {
        val repository = downloadsRepository ?: return
        viewModelScope.launch {
            runCatching { repository.remove(trackId) }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.message ?: "The offline copy could not be removed.") }
                }
        }
    }

    fun toggleCurrentFavorite() {
        val track = currentTrack() ?: return
        val freshTrack = if (track.isLocal) {
            _uiState.value.tracks.firstOrNull { it.id == track.id } ?: track
        } else {
            track.copy(isFavorite = favoriteTracks.value.any { it.id == track.id })
        }
        toggleFavorite(freshTrack)
    }

    private fun currentTrack(): Track? {
        val id = playbackController.playbackState.value.currentTrackId ?: return null
        return lastRequestedQueue.firstOrNull { it.id == id }
            ?: _uiState.value.tracks.firstOrNull { it.id == id }
            ?: favoriteTracks.value.firstOrNull { it.id == id }
            ?: downloadedTracks.value.firstOrNull { it.id == id }
    }

    fun toggleFavorite(track: Track) {
        val repository = localLibraryRepository ?: return
        viewModelScope.launch {
            runCatching {
                if (track.isLocal) {
                    repository.setFavorite(track.id, !track.isFavorite)
                } else {
                    val isSaved = favoriteTracks.value.any { it.id == track.id }
                    if (isSaved) {
                        repository.removeSavedTrack(track.id)
                    } else {
                        repository.saveTrack(track)
                    }
                }
            }.onFailure {
                _uiState.update { state ->
                    state.copy(message = it.message ?: "This song could not be saved to your library.")
                }
            }
        }
    }

    fun createPlaylist(name: String, onCreated: (String) -> Unit = {}) {
        val repository = localLibraryRepository ?: return
        viewModelScope.launch {
            runCatching { repository.createPlaylist(name) }
                .onSuccess(onCreated)
                .onFailure {
                    _uiState.update { state ->
                        state.copy(message = it.message ?: "The playlist could not be created.")
                    }
                }
        }
    }

    fun renamePlaylist(playlistId: String, name: String) {
        if (playlistId == LIKED_SONGS_PLAYLIST_ID) return
        val repository = localLibraryRepository ?: return
        viewModelScope.launch {
            runCatching { repository.renamePlaylist(playlistId, name) }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(message = it.message ?: "The playlist could not be renamed.")
                    }
                }
        }
    }

    fun deletePlaylist(playlistId: String) {
        if (playlistId == LIKED_SONGS_PLAYLIST_ID) return
        val repository = localLibraryRepository ?: return
        viewModelScope.launch {
            runCatching { repository.deletePlaylist(playlistId) }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(message = it.message ?: "The playlist could not be deleted.")
                    }
                }
        }
    }

    fun addToPlaylist(playlistId: String, track: Track) {
        if (playlistId == LIKED_SONGS_PLAYLIST_ID) {
            if (!track.isFavorite) toggleFavorite(track)
            return
        }
        val repository = localLibraryRepository ?: return
        viewModelScope.launch {
            runCatching { repository.addTrackToPlaylist(playlistId, track) }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(message = it.message ?: "The song could not be added to this playlist.")
                    }
                }
        }
    }

    fun reorderPlaylistTracks(playlistId: String, orderedTrackIds: List<String>): Job? {
        if (playlistId == LIKED_SONGS_PLAYLIST_ID || orderedTrackIds.size < 2) return null
        val repository = localLibraryRepository ?: return null
        return viewModelScope.launch {
            runCatching { repository.reorderPlaylistTracks(playlistId, orderedTrackIds.distinct()) }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(message = error.message ?: "The playlist order could not be saved.")
                    }
                }
        }
    }

    fun removeFromPlaylist(playlistId: String, trackId: String) {
        if (playlistId == LIKED_SONGS_PLAYLIST_ID) {
            favoriteTracks.value.firstOrNull { it.id == trackId }?.let(::toggleFavorite)
            return
        }
        val repository = localLibraryRepository ?: return
        viewModelScope.launch {
            runCatching { repository.removeTrackFromPlaylist(playlistId, trackId) }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(message = it.message ?: "The song could not be removed from this playlist.")
                    }
                }
        }
    }

    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)

    fun toggleShuffle() = playbackController.toggleShuffle()

    fun cycleRepeatMode() = playbackController.cycleRepeatMode()

    fun skipToNext() = playbackController.skipToNext()

    fun skipToPrevious() = playbackController.skipToPrevious()

    override fun onCleared() {
        resetAutoQueueContinuation()
        onAppBackgrounded()
        playbackController.release()
        super.onCleared()
    }

    companion object {
        const val LIKED_SONGS_PLAYLIST_ID = "sonara-liked-songs"
        private const val MAX_AUTOPLAY_TRACKS = 25
        const val AUTOPLAY_PRELOAD_AFTER_MS = 8_000L
        const val MAX_AUTOPLAY_REQUEST_ATTEMPTS = 2
        const val AUTOPLAY_RETRY_DELAY_MS = 1_500L
    }
}
