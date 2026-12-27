package com.mnzonex.sonara.feature.player.lyrics

/** Sources are user-selectable; Auto trusts exact-video YouTube Music lyrics before cross-catalog fallbacks. */
enum class LyricsSource(val label: String, val key: String) {
    Auto("Auto", "auto"),
    BetterLyrics("BetterLyrics", "betterlyrics"),
    LyricsPlus("LyricsPlus", "lyricsplus"),
    SimpMusic("SimpMusic", "simpmusic"),
    Lrclib("LRCLIB", "lrclib"),
    KuGou("KuGou", "kugou"),
    Unison("Unison", "unison"),
    YouTubeMusic("YouTube Music", "youtube");

    companion object {
        fun fromKey(value: String?): LyricsSource =
            entries.firstOrNull { it.key == value } ?: Auto
    }
}

/**
 * Auto should keep the lyrics attached to the exact YouTube video instead of
 * replacing them with a timed result found through a title/artist search.
 */
internal fun isPreferredLyricsSource(source: LyricsSource, preference: LyricsSource): Boolean =
    source == preference || (preference == LyricsSource.Auto && source == LyricsSource.YouTubeMusic)