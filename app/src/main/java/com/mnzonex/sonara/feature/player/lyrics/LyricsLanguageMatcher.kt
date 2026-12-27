package com.mnzonex.sonara.feature.player.lyrics

/**
 * Rejects lyrics that are very likely to belong to a different writing system.
 *
 * This deliberately prefers "lyrics unavailable" over confidently showing another
 * language. Latin-only metadata is common for transliterated Sinhala songs, so
 * Sinhala lyrics remain valid for Latin queries; strongly CJK-script results do not.
 */
internal object LyricsLanguageMatcher {
    private const val MIN_QUERY_SCRIPT_LETTERS = 2
    private const val MIN_QUERY_SCRIPT_PERCENT = 12
    private const val MIN_LYRICS_SCRIPT_LETTERS = 3
    private const val MIN_LYRICS_SCRIPT_PERCENT = 8
    private const val MIN_CJK_LYRICS_LETTERS = 8
    private const val MIN_CJK_LYRICS_PERCENT_FOR_LATIN_QUERY = 25

    fun hasMismatch(query: LyricsQuery, lyrics: String): Boolean {
        val metadata = listOfNotNull(query.title, query.artist, query.album)
            .joinToString(" ")
        val metadataLetters = countLetters(metadata)
        if (metadataLetters == 0) return false

        val metadataScripts = scriptCounts(metadata)
        val lyricScripts = scriptCounts(lyrics.take(20_000))
        val lyricLetters = lyricScripts.values.sum()
        if (lyricLetters == 0) return true

        val expectedScript = metadataScripts
            .asSequence()
            .filter { (script, count) ->
                script != "LATIN" &&
                    count >= MIN_QUERY_SCRIPT_LETTERS &&
                    count * 100 >= metadataLetters * MIN_QUERY_SCRIPT_PERCENT
            }
            .maxByOrNull { it.value }
            ?.key

        if (expectedScript != null) {
            val matchingLetters = lyricScripts[expectedScript] ?: 0
            return matchingLetters < MIN_LYRICS_SCRIPT_LETTERS ||
                matchingLetters * 100 < lyricLetters * MIN_LYRICS_SCRIPT_PERCENT
        }

        // Many Sinhala tracks have romanized titles/artists. Do not reject Sinhala
        // lyrics for those, but reject clearly Chinese/Japanese results when the
        // searchable metadata contains no CJK characters.
        val metadataHasCjk = (metadataScripts["CJK"] ?: 0) >= MIN_QUERY_SCRIPT_LETTERS
        val cjkLyrics = lyricScripts["CJK"] ?: 0
        return !metadataHasCjk &&
            cjkLyrics >= MIN_CJK_LYRICS_LETTERS &&
            cjkLyrics * 100 >= lyricLetters * MIN_CJK_LYRICS_PERCENT_FOR_LATIN_QUERY
    }

    private fun countLetters(text: String): Int =
        text.codePoints().toArray().count(Character::isLetter)

    private fun scriptCounts(text: String): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        text.codePoints().forEach { codePoint ->
            if (!Character.isLetter(codePoint)) return@forEach
            val script = Character.UnicodeScript.of(codePoint)
            if (script == Character.UnicodeScript.COMMON ||
                script == Character.UnicodeScript.INHERITED ||
                script == Character.UnicodeScript.UNKNOWN
            ) return@forEach

            val family = when (script) {
                Character.UnicodeScript.HAN,
                Character.UnicodeScript.HIRAGANA,
                Character.UnicodeScript.KATAKANA -> "CJK"
                else -> script.name
            }
            counts[family] = (counts[family] ?: 0) + 1
        }
        return counts
    }
}
