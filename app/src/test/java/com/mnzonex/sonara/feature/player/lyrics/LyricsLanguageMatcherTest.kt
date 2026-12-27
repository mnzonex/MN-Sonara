package com.mnzonex.sonara.feature.player.lyrics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsLanguageMatcherTest {
    @Test
    fun acceptsSinhalaLyricsForSinhalaMetadata() {
        val query = LyricsQuery("ඔබ මගේමයි", "අමල් පෙරේරා", null, 180_000, null)
        val lyrics = "ඔබ මගේමයි හදවතේ රැඳීලා\nආදරයෙන් මා ළඟ ඉන්න"

        assertFalse(LyricsLanguageMatcher.hasMismatch(query, lyrics))
    }

    @Test
    fun rejectsEnglishLyricsForSinhalaMetadata() {
        val query = LyricsQuery("සඳ තරු මැද", "ගායකයා", null, 180_000, null)

        assertTrue(LyricsLanguageMatcher.hasMismatch(query, "I will always love you tonight"))
    }

    @Test
    fun rejectsChineseLyricsForSinhalaMetadata() {
        val query = LyricsQuery("මගේ ආදරේ", "සිංහල ගායකයා", null, 180_000, null)

        assertTrue(LyricsLanguageMatcher.hasMismatch(query, "我愛你直到永遠今天晚上"))
    }

    @Test
    fun rejectsJapaneseLyricsForRomanizedSinhalaMetadata() {
        val query = LyricsQuery("Mage Adare", "Sinhala Artist", null, 180_000, null)

        assertTrue(LyricsLanguageMatcher.hasMismatch(query, "君のことが好きだよ\n夜空に願いを"))
    }

    @Test
    fun acceptsSinhalaLyricsForRomanizedSinhalaMetadata() {
        val query = LyricsQuery("Mage Adare", "Sinhala Artist", null, 180_000, null)

        assertFalse(
            LyricsLanguageMatcher.hasMismatch(
                query,
                "මගේ ආදරේ ඔබමයි හදවතේ\nඔබ නැතිදා තනිවෙයි මා"
            )
        )
    }

    @Test
    fun acceptsJapaneseLyricsWhenMetadataIsJapanese() {
        val query = LyricsQuery("夜に駆ける", "YOASOBI", null, 240_000, null)

        assertFalse(LyricsLanguageMatcher.hasMismatch(query, "沈むように溶けてゆくように"))
    }

    @Test
    fun acceptsEnglishLyricsForLatinMetadata() {
        val query = LyricsQuery("Yellow", "Coldplay", "Parachutes", 266_000, null)

        assertFalse(LyricsLanguageMatcher.hasMismatch(query, "Look at the stars, look how they shine for you"))
    }

    @Test
    fun ignoresShortForeignPhraseInsideOtherwiseMatchingLyrics() {
        val query = LyricsQuery("මගේ ආදරේ", "සිංහල ගායකයා", null, 180_000, null)
        val lyrics = "මගේ ආදරේ ඔබමයි හදවතේ\n我愛你\nඔබ නැතිදා තනිවෙයි මා"

        assertFalse(LyricsLanguageMatcher.hasMismatch(query, lyrics))
    }

    @Test
    fun acceptsSinhalaLyricsForKhalifaWithRomanizedMetadata() {
        val query = LyricsQuery("Khalifa", "DOPE BOY SHANUKA", null, 178_000, null)

        assertFalse(
            LyricsLanguageMatcher.hasMismatch(
                query,
                "ඔබ මගේමයි හදවතේ රැඳීලා ආදරයෙන් මා ළඟ ඉන්න"
            )
        )
    }}
