package com.mnzonex.sonara.feature.home

import com.mnzonex.sonara.core.player.PlaybackController
import com.mnzonex.sonara.core.player.PlaybackSnapshot
import com.mnzonex.sonara.domain.model.MusicPlaylist
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.domain.repository.LocalLibraryRepository
import com.mnzonex.sonara.domain.repository.LocalMusicRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun grantedAccessLoadsCachedLibraryAndRefreshes() = runTest(mainDispatcherRule.dispatcher) {
        val track = sampleTrack()
        val repository = FakeLocalMusicRepository(initialTracks = listOf(track))
        val playback = FakePlaybackController()
        val viewModel = HomeViewModel(repository, playback)
        runCurrent()

        viewModel.onAppForegroundedWithAudioAccess()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasAudioAccess)
        assertEquals(1, repository.scanCalls)
        assertEquals(listOf(track), viewModel.uiState.value.tracks)
        assertFalse(viewModel.uiState.value.isScanning)
        assertNull(viewModel.uiState.value.message)
        assertEquals(1, playback.connectCalls)
    }

    @Test
    fun failedRefreshKeepsLastCachedLibrary() = runTest(mainDispatcherRule.dispatcher) {
        val track = sampleTrack()
        val repository = FakeLocalMusicRepository(initialTracks = listOf(track))
        repository.scanBlock = { throw IllegalStateException("MediaStore unavailable") }
        val viewModel = HomeViewModel(repository, FakePlaybackController())
        runCurrent()

        viewModel.onAppForegroundedWithAudioAccess()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasAudioAccess)
        assertEquals(listOf(track), viewModel.uiState.value.tracks)
        assertTrue(viewModel.uiState.value.message.orEmpty().contains("saved library has been kept"))
        assertFalse(viewModel.uiState.value.isScanning)
    }

    @Test
    fun securityFailureHidesCachedTracksAndRevokesAccessState() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = FakeLocalMusicRepository(initialTracks = listOf(sampleTrack()))
            repository.scanBlock = { throw SecurityException("Permission revoked") }
            val viewModel = HomeViewModel(repository, FakePlaybackController())
            runCurrent()

            viewModel.onAppForegroundedWithAudioAccess()
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.hasAudioAccess)
            assertTrue(viewModel.uiState.value.tracks.isEmpty())
            assertFalse(viewModel.uiState.value.isScanning)
        }

    @Test
    fun mediaChangeDuringScanQueuesAnotherRefresh() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeLocalMusicRepository()
        val firstScanGate = CompletableDeferred<Unit>()
        repository.scanBlock = {
            if (scanCalls == 1) firstScanGate.await()
            tracks.value = listOf(sampleTrack())
            tracks.value.size
        }
        val viewModel = HomeViewModel(repository, FakePlaybackController())

        viewModel.onAppForegroundedWithAudioAccess()
        runCurrent()
        assertEquals(1, repository.scanCalls)

        repository.emitMediaChange()
        advanceTimeBy(700)
        runCurrent()
        assertEquals(1, repository.scanCalls)

        firstScanGate.complete(Unit)
        advanceUntilIdle()

        assertEquals(2, repository.scanCalls)
        assertEquals(listOf(sampleTrack()), viewModel.uiState.value.tracks)
        assertFalse(viewModel.uiState.value.isScanning)
    }

    @Test
    fun backgroundingStopsMediaChangeObserver() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeLocalMusicRepository()
        val viewModel = HomeViewModel(repository, FakePlaybackController())

        viewModel.onAppForegroundedWithAudioAccess()
        advanceUntilIdle()
        assertEquals(1, repository.scanCalls)

        viewModel.onAppBackgrounded()
        repository.emitMediaChange()
        advanceTimeBy(700)
        runCurrent()

        assertEquals(1, repository.scanCalls)
    }

    @Test
    fun deniedPermissionClearsCachedTracks() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeLocalMusicRepository(initialTracks = listOf(sampleTrack()))
        val viewModel = HomeViewModel(repository, FakePlaybackController())
        runCurrent()

        viewModel.onAudioAccessDenied()

        assertFalse(viewModel.uiState.value.hasAudioAccess)
        assertTrue(viewModel.uiState.value.tracks.isEmpty())
        assertEquals(0, repository.scanCalls)
    }

    @Test
    fun youtubeMusicTrackStartsSonaraQueueWithoutMediaStoreLookup() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = FakeLocalMusicRepository()
            val playback = FakePlaybackController()
            val viewModel = HomeViewModel(repository, playback)
            runCurrent()
            val onlineTrack = Track(
                id = "youtube_music:video123",
                title = "Online Song",
                artist = "Online Artist",
                sourceId = "youtube_music",
                isLocal = false,
                playbackUri = "sonara://ytm/video123"
            )

            viewModel.play(onlineTrack)

            assertEquals(1, playback.queueStartCalls)
            assertEquals(onlineTrack.id, playback.playbackState.value.currentTrackId)
            assertEquals(0, repository.scanCalls)
            assertTrue(playback.playbackState.value.isPlaying)
        }

    @Test
    fun externalQueueRejectsItemsWithoutSonaraPlaybackUris() =
        runTest(mainDispatcherRule.dispatcher) {
            val playback = FakePlaybackController()
            val viewModel = HomeViewModel(FakeLocalMusicRepository(), playback)
            runCurrent()
            val invalidTrack = Track(
                id = "youtube_music:invalid",
                title = "Invalid",
                artist = "Artist",
                sourceId = "youtube_music",
                isLocal = false,
                playbackUri = "https://music.youtube.com/watch?v=invalid"
            )

            viewModel.playExternalQueue(listOf(invalidTrack))

            assertEquals(0, playback.queueStartCalls)
            assertTrue(viewModel.uiState.value.message.orEmpty().contains("could not be added"))
        }

    @Test
    fun selectedTrackButtonTogglesPlaybackAndOtherTrackStartsNewQueue() =
        runTest(mainDispatcherRule.dispatcher) {
            val first = sampleTrack()
            val second = sampleTrack(id = "101", title = "Second Song")
            val repository = FakeLocalMusicRepository(initialTracks = listOf(first, second))
            val playback = FakePlaybackController()
            val viewModel = HomeViewModel(repository, playback)
            runCurrent()

            viewModel.onAppForegroundedWithAudioAccess()
            advanceUntilIdle()
            viewModel.play(first)

            assertEquals(1, playback.queueStartCalls)
            assertTrue(playback.playbackState.value.isPlaying)

            viewModel.togglePlayback(first)
            assertFalse(playback.playbackState.value.isPlaying)
            assertEquals(1, playback.queueStartCalls)

            viewModel.togglePlayback(first)
            assertTrue(playback.playbackState.value.isPlaying)
            assertEquals(1, playback.queueStartCalls)

            viewModel.togglePlayback(second)
            assertEquals(2, playback.queueStartCalls)
            assertEquals(second.id, playback.playbackState.value.currentTrackId)
            assertTrue(playback.playbackState.value.isPlaying)
        }

    @Test
    fun playbackStartedBeforeMediaStoreScanCompletesIsRecordedWhenTrackAppears() =
        runTest(mainDispatcherRule.dispatcher) {
            val track = sampleTrack()
            val nextTrack = sampleTrack(id = "101", title = "Second Song")
            val musicRepository = FakeLocalMusicRepository()
            val libraryRepository = FakeLocalLibraryRepository()
            val playback = FakePlaybackController()
            HomeViewModel(musicRepository, playback, libraryRepository)
            runCurrent()

            playback.emitState(
                PlaybackSnapshot(
                    currentTrackId = track.id,
                    title = track.title,
                    artist = track.artist,
                    isPlaying = true
                )
            )
            runCurrent()
            assertTrue(libraryRepository.recordedTrackIds.isEmpty())

            musicRepository.tracks.value = listOf(track)
            runCurrent()
            assertEquals(listOf(track.id), libraryRepository.recordedTrackIds)

            playback.emitState(playback.playbackState.value.copy(isPlaying = false))
            runCurrent()
            playback.emitState(playback.playbackState.value.copy(isPlaying = true))
            runCurrent()
            assertEquals("Pause/resume must not add a duplicate play", 1, libraryRepository.recordedTrackIds.size)

            musicRepository.tracks.value = listOf(track, nextTrack)
            playback.emitState(
                PlaybackSnapshot(
                    currentTrackId = nextTrack.id,
                    title = nextTrack.title,
                    artist = nextTrack.artist,
                    isPlaying = true
                )
            )
            runCurrent()
            assertEquals(listOf(track.id, nextTrack.id), libraryRepository.recordedTrackIds)
        }

    @Test
    fun playbackFailureShowsUsefulFallbackMessage() = runTest(mainDispatcherRule.dispatcher) {
        val track = sampleTrack()
        val playback = FakePlaybackController().apply {
            nextError = IllegalStateException("Unsupported audio encoding")
        }
        val viewModel = HomeViewModel(
            FakeLocalMusicRepository(initialTracks = listOf(track)),
            playback
        )
        runCurrent()

        viewModel.play(track)

        assertTrue(viewModel.uiState.value.message.orEmpty().contains("Unsupported audio encoding"))
        assertFalse(playback.playbackState.value.isPlaying)
        assertFalse(playback.playbackState.value.isBuffering)
    }

    @Test
    fun tappingFailedTrackAgainRetriesPlaybackInsteadOfTogglingDeadPlayer() =
        runTest(mainDispatcherRule.dispatcher) {
            val track = sampleTrack()
            val playback = FakePlaybackController().apply {
                nextError = IllegalStateException("Unsupported audio encoding")
            }
            val viewModel = HomeViewModel(
                FakeLocalMusicRepository(initialTracks = listOf(track)),
                playback
            )
            runCurrent()

            viewModel.play(track)
            assertEquals(1, playback.queueStartCalls)
            assertTrue(viewModel.uiState.value.message.orEmpty().contains("Unsupported audio encoding"))
            assertFalse(playback.playbackState.value.isPlaying)

            viewModel.togglePlayback(track)

            assertEquals(2, playback.queueStartCalls)
            assertTrue(playback.playbackState.value.isPlaying)
            assertNull(viewModel.uiState.value.message)
            assertNull(playback.playbackState.value.errorMessage)
        }

    @Test
    fun nowPlayingPlayActionRetriesCurrentFailedTrack() =
        runTest(mainDispatcherRule.dispatcher) {
            val track = sampleTrack()
            val playback = FakePlaybackController().apply {
                nextError = IllegalStateException("Decoder unavailable")
            }
            val viewModel = HomeViewModel(
                FakeLocalMusicRepository(initialTracks = listOf(track)),
                playback
            )
            runCurrent()

            viewModel.play(track)
            viewModel.toggleCurrentPlayback()

            assertEquals(2, playback.queueStartCalls)
            assertTrue(playback.playbackState.value.isPlaying)
            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun autoplayAppendsRelatedTracksOnceTheCurrentSongHasSettled() =
        runTest(mainDispatcherRule.dispatcher) {
            val current = youtubeTrack("current")
            val recommended = listOf(
                youtubeTrack("related-1"),
                youtubeTrack("related-2")
            )
            val playback = FakePlaybackController()
            var recommendationsRequested = 0
            val viewModel = HomeViewModel(
                localMusicRepository = FakeLocalMusicRepository(),
                playbackController = playback,
                loadAutoplayTracks = { videoId ->
                    assertEquals("current", videoId)
                    recommendationsRequested += 1
                    recommended
                }
            )
            runCurrent()

            viewModel.playExternalQueue(listOf(current))
            playback.emitState(
                playback.playbackState.value.copy(
                    positionMs = 8_500L,
                    isPlaying = true
                )
            )
            runCurrent()

            assertEquals(1, recommendationsRequested)
            assertEquals(recommended, playback.appendedTracks)
            assertEquals(
                listOf(current.id, "youtube_music:related-1", "youtube_music:related-2"),
                playback.playbackState.value.queueTrackIds
            )

            playback.emitState(playback.playbackState.value.copy(positionMs = 9_000L))
            runCurrent()
            assertEquals("Do not fetch the same song's recommendations repeatedly", 1, recommendationsRequested)
        }

    @Test
    fun autoplayRetriesOnceAfterATransientRecommendationFailure() =
        runTest(mainDispatcherRule.dispatcher) {
            val current = youtubeTrack("retry-current")
            val recommended = listOf(youtubeTrack("retry-related"))
            val playback = FakePlaybackController()
            var attempts = 0
            val viewModel = HomeViewModel(
                localMusicRepository = FakeLocalMusicRepository(),
                playbackController = playback,
                loadAutoplayTracks = { videoId ->
                    assertEquals("retry-current", videoId)
                    attempts += 1
                    if (attempts == 1) {
                        throw java.io.IOException("Temporary network interruption")
                    }
                    recommended
                }
            )
            runCurrent()

            viewModel.playExternalQueue(listOf(current))
            playback.emitState(
                playback.playbackState.value.copy(
                    positionMs = 8_500L,
                    isPlaying = true
                )
            )
            runCurrent()

            assertEquals(1, attempts)
            advanceTimeBy(1_500L)
            runCurrent()

            assertEquals(2, attempts)
            assertEquals(recommended, playback.appendedTracks)
            assertEquals(
                listOf(current.id, "youtube_music:retry-related"),
                playback.playbackState.value.queueTrackIds
            )
        }

    @Test
    fun repeatModeDisablesAutomaticQueueExtension() =
        runTest(mainDispatcherRule.dispatcher) {
            val current = youtubeTrack("repeat-current")
            val playback = FakePlaybackController().apply {
                initialRepeatMode = 2
            }
            var recommendationsRequested = 0
            val viewModel = HomeViewModel(
                localMusicRepository = FakeLocalMusicRepository(),
                playbackController = playback,
                loadAutoplayTracks = {
                    recommendationsRequested += 1
                    listOf(youtubeTrack("should-not-append"))
                }
            )
            runCurrent()

            viewModel.playExternalQueue(listOf(current))
            playback.emitState(
                playback.playbackState.value.copy(
                    positionMs = 10_000L,
                    isPlaying = true,
                    repeatMode = 2
                )
            )
            runCurrent()

            assertEquals(0, recommendationsRequested)
            assertTrue(playback.appendedTracks.isEmpty())
        }

    private fun youtubeTrack(videoId: String) = Track(
        id = "youtube_music:$videoId",
        title = "Song $videoId",
        artist = "Sonara Test",
        sourceId = "youtube_music",
        isLocal = false,
        playbackUri = "sonara://ytm/$videoId"
    )

    @Test
    fun playerTransportActionsAreForwardedToPlaybackController() =
        runTest(mainDispatcherRule.dispatcher) {
            val playback = FakePlaybackController()
            val viewModel = HomeViewModel(
                FakeLocalMusicRepository(initialTracks = listOf(sampleTrack())),
                playback
            )

            viewModel.seekTo(14_500L)
            viewModel.skipToPrevious()
            viewModel.skipToNext()

            assertEquals(14_500L, playback.lastSeekPosition)
            assertEquals(1, playback.previousCalls)
            assertEquals(1, playback.nextCalls)
        }

    private fun sampleTrack(
        id: String = "100",
        title: String = "Test Song"
    ) = Track(
        id = id,
        title = title,
        artist = "Test Artist",
        album = "Test Album",
        durationMs = 120_000L,
        sourceId = "local",
        isLocal = true,
        playbackUri = "content://media/external/audio/media/$id"
    )

    private class FakeLocalMusicRepository(
        initialTracks: List<Track> = emptyList()
    ) : LocalMusicRepository {
        val tracks = MutableStateFlow(initialTracks)
        private val mediaChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
        var scanCalls = 0
            private set
        var scanBlock: suspend FakeLocalMusicRepository.() -> Int = {
            tracks.value.size
        }

        override fun observeLocalTracks(): Flow<List<Track>> = tracks

        override suspend fun scanAndReplace(): Int {
            scanCalls += 1
            return scanBlock()
        }

        override fun observeMediaChanges(): Flow<Unit> = mediaChanges.asSharedFlow()

        fun emitMediaChange() {
            mediaChanges.tryEmit(Unit)
        }
    }

    private class FakeLocalLibraryRepository : LocalLibraryRepository {
        private val tracks = MutableStateFlow(emptyList<Track>())
        private val playlists = MutableStateFlow(emptyList<MusicPlaylist>())
        val recordedTrackIds = mutableListOf<String>()

        override fun observeFavorites(): Flow<List<Track>> = tracks
        override fun observeRecentlyPlayed(limit: Int): Flow<List<Track>> = tracks
        override fun observeMostPlayed(limit: Int): Flow<List<Track>> = tracks
        override fun observePlaylists(): Flow<List<MusicPlaylist>> = playlists
        override fun observePlaylistTracks(playlistId: String): Flow<List<Track>> = tracks
        override suspend fun setFavorite(trackId: String, favorite: Boolean) = Unit
        override suspend fun saveTrack(track: Track) { tracks.value = tracks.value + track.copy(isFavorite = true) }
        override suspend fun removeSavedTrack(trackId: String) { tracks.value = tracks.value.filterNot { it.id == trackId } }
        override suspend fun recordLocalPlay(trackId: String, listenedDurationMs: Long) {
            recordedTrackIds += trackId
        }
        override suspend fun recordOnlinePlay(track: Track) {
            recordedTrackIds += track.id
        }
        override suspend fun createPlaylist(name: String): String = "playlist"
        override suspend fun renamePlaylist(playlistId: String, name: String) = Unit
        override suspend fun deletePlaylist(playlistId: String) = Unit
        override suspend fun addTrackToPlaylist(playlistId: String, track: Track) = Unit
        override suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) = Unit
        override suspend fun reorderPlaylistTracks(playlistId: String, orderedTrackIds: List<String>) = Unit
    }

    private class FakePlaybackController : PlaybackController {
        private val mutablePlaybackState = MutableStateFlow(PlaybackSnapshot())
        override val playbackState = mutablePlaybackState.asStateFlow()
        var connectCalls = 0
            private set
        var queueStartCalls = 0
            private set
        var nextError: Throwable? = null
        var lastSeekPosition = -1L
            private set
        var nextCalls = 0
            private set
        var previousCalls = 0
            private set
        var appendedTracks = emptyList<Track>()
            private set
        var initialRepeatMode = 0

        override fun connect() {
            connectCalls += 1
        }

        fun emitState(snapshot: PlaybackSnapshot) {
            mutablePlaybackState.value = snapshot
        }

        override fun playQueue(
            tracks: List<Track>,
            selectedIndex: Int,
            onError: (Throwable) -> Unit
        ) {
            queueStartCalls += 1
            val error = nextError
            nextError = null
            if (error != null) {
                mutablePlaybackState.value = PlaybackSnapshot(
                    currentTrackId = tracks.getOrNull(selectedIndex)?.id,
                    errorMessage = error.message
                )
                onError(error)
                return
            }
            val selectedTrack = tracks.getOrNull(selectedIndex) ?: return
            mutablePlaybackState.value = PlaybackSnapshot(
                currentTrackId = selectedTrack.id,
                title = selectedTrack.title,
                artist = selectedTrack.artist,
                sourceUri = selectedTrack.playbackUri,
                isPlaying = true,
                currentIndex = selectedIndex,
                queueSize = tracks.size,
                queueTrackIds = tracks.map(Track::id),
                repeatMode = initialRepeatMode
            )
        }

        override fun appendToQueue(tracks: List<Track>, onError: (Throwable) -> Unit) {
            appendedTracks = appendedTracks + tracks
            mutablePlaybackState.update { snapshot ->
                snapshot.copy(
                    queueSize = snapshot.queueSize + tracks.size,
                    queueTrackIds = snapshot.queueTrackIds + tracks.map(Track::id)
                )
            }
        }

        override fun togglePlayback() {
            mutablePlaybackState.update {
                it.copy(isPlaying = !it.isPlaying, isBuffering = false)
            }
        }

        override fun seekTo(positionMs: Long) {
            lastSeekPosition = positionMs
        }

        override fun skipToNext() {
            nextCalls += 1
        }

        override fun skipToPrevious() {
            previousCalls += 1
        }

        override fun release() = Unit
    }
}
