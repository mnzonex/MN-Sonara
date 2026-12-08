package com.mnzonex.sonara.feature.player.lyrics

/** Sources are user-selectable; Auto prefers word-timed lyrics before line-timed or plain text. */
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
