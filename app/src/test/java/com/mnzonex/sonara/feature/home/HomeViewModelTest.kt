package com.mnzonex.sonara.feature.home

import com.mnzonex.sonara.core.player.PlaybackController
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.domain.repository.LocalMusicRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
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
        val viewModel = HomeViewModel(repository, FakePlaybackController())
        runCurrent()

        viewModel.onAppForegroundedWithAudioAccess()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasAudioAccess)
        assertEquals(1, repository.scanCalls)
        assertEquals(listOf(track), viewModel.uiState.value.tracks)
        assertFalse(viewModel.uiState.value.isScanning)
        assertNull(viewModel.uiState.value.message)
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

    private fun sampleTrack() = Track(
        id = "100",
        title = "Test Song",
        artist = "Test Artist",
        album = "Test Album",
        durationMs = 120_000L,
        sourceId = "local",
        isLocal = true,
        playbackUri = "content://media/external/audio/media/100"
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

    private class FakePlaybackController : PlaybackController {
        override fun playQueue(
            tracks: List<Track>,
            selectedIndex: Int,
            onError: (Throwable) -> Unit
        ) = Unit

        override fun release() = Unit
    }
}
