package com.mnzonex.sonara.feature.player.lyrics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsSourcePriorityTest {
    @Test
    fun autoPrefersExactVideoYoutubeLyricsEvenWhenTheyArePlainText() {
        assertTrue(isPreferredLyricsSource(LyricsSource.YouTubeMusic, LyricsSource.Auto))
    }

    @Test
    fun autoDoesNotLetSearchBasedSyncedProvidersOverrideExactVideoLyrics() {
        assertFalse(isPreferredLyricsSource(LyricsSource.BetterLyrics, LyricsSource.Auto))
        assertFalse(isPreferredLyricsSource(LyricsSource.LyricsPlus, LyricsSource.Auto))
        assertFalse(isPreferredLyricsSource(LyricsSource.Lrclib, LyricsSource.Auto))
    }

    @Test
    fun explicitProviderPreferenceStillWins() {
        assertTrue(isPreferredLyricsSource(LyricsSource.LyricsPlus, LyricsSource.LyricsPlus))
        assertFalse(isPreferredLyricsSource(LyricsSource.YouTubeMusic, LyricsSource.LyricsPlus))
    }
}