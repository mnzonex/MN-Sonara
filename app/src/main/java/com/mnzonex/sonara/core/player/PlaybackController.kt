package com.mnzonex.sonara.core.player

import com.mnzonex.sonara.domain.model.Track

/**
 * UI-facing playback contract. Keeping this small makes playback interactions testable
 * without constructing Android's MediaController in local unit tests.
 */
interface PlaybackController {
    fun playQueue(
        tracks: List<Track>,
        selectedIndex: Int,
        onError: (Throwable) -> Unit
    )

    fun release()
}
