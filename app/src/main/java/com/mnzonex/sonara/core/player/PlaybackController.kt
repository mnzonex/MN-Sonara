package com.mnzonex.sonara.core.player

import com.mnzonex.sonara.domain.model.Track
import kotlinx.coroutines.flow.StateFlow

/**
 * Immutable UI snapshot of the active Media3 session.
 * Position is refreshed while playing and immediately on player events.
 */
data class PlaybackSnapshot(
    val currentTrackId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val artworkUri: String? = null,
    val sourceUri: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isEnded: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val currentIndex: Int = -1,
    val queueSize: Int = 0,
    val queueTrackIds: List<String> = emptyList(),
    val queuePlaybackOrderIds: List<String> = emptyList(),
    val errorMessage: String? = null
)

/** Playback fields needed by list rows; intentionally excludes the 500 ms progress ticker. */
data class TrackPlaybackState(
    val currentTrackId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false
)

/**
 * UI-facing playback contract. Keeping Media3 behind this interface makes
 * ViewModel behavior testable without constructing Android media services.
 */
interface PlaybackController {
    val playbackState: StateFlow<PlaybackSnapshot>

    /** Connects to an existing session so notification playback stays in sync. */
    fun connect()

    fun playQueue(
        tracks: List<Track>,
        selectedIndex: Int,
        onError: (Throwable) -> Unit
    )

    /** Appends without interrupting the song that is currently playing. */
    fun appendToQueue(
        tracks: List<Track>,
        onError: (Throwable) -> Unit = {}
    ) = Unit

    fun configurePlaybackModes(shuffleEnabled: Boolean, repeatMode: Int) = Unit
    fun clearQueue() = Unit
    fun togglePlayback()
    fun toggleShuffle() = Unit
    fun cycleRepeatMode() = Unit
    fun seekTo(positionMs: Long)
    fun skipToNext()
    fun skipToPrevious()
    fun release()
}
