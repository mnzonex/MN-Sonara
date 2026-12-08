package com.mnzonex.sonara.feature.player.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcTest {
    @Test
    fun parsesLineTimestampsAndFindsTheActiveLine() {
        val source = """
            [00:01.00]First line
            [00:03.50]Second line
            [00:06.00]Third line
        """.trimIndent()

        val (lines, wordLevel) = Lrc.parse(source, 10_000L)

        assertFalse(wordLevel)
        assertEquals(3, lines.size)
        assertEquals("First line", lines[0].text)
        assertEquals("Second line", lines[1].text)
        assertEquals(-1, Lrc.activeLine(lines, 999L))
        assertEquals(0, Lrc.activeLine(lines, 1_000L))
        assertEquals(1, Lrc.activeLine(lines, 3_500L))
        assertEquals(2, Lrc.activeLine(lines, 6_000L))
    }

    @Test
    fun parsesWordTimedLrcAndPreservesWordBoundaries() {
        val source = "[00:01.00]<00:01.00>Hello <00:01.45>beautiful <00:02.10>world"

        val (lines, wordLevel) = Lrc.parse(source, 4_000L)

        assertTrue(wordLevel)
        assertEquals(1, lines.size)
        assertEquals("Hello beautiful world", lines.single().text)
        assertEquals(1_000L, lines.single().words[0].start)
        assertEquals(1_450L, lines.single().words[1].start)
        assertEquals(2_100L, lines.single().words[2].start)
        assertEquals(1_450L, lines.single().words[0].end)
    }

    @Test
    fun appliesLrcOffsetAndInterpolatesWordsForLineOnlyLyrics() {
        val source = """
            [offset:500]
            [00:02.00]Keep the music playing
            [00:04.00]Move into the light
        """.trimIndent()

        val (lines, wordLevel) = Lrc.parse(source, 8_000L)

        assertFalse(wordLevel)
        assertEquals(1_500L, lines.first().start)
        assertEquals(listOf("Keep", "the", "music", "playing"), lines.first().words.map { it.text })
        assertTrue(lines.first().words.first().end > lines.first().words.first().start)
    }

    @Test
    fun titleCleanerRemovesVideoDecorationsWithoutChangingTheSongName() {
        assertEquals("Example Song", Lrc.cleanTitle("Example Song (Official Video)"))
        assertEquals("Example Song", Lrc.cleanTitle("Example Song (feat. Artist)"))
        assertEquals("Example Song", Lrc.cleanTitle("Example Song - 2024 Remastered"))
    }

    @Test
    fun returnsNoActiveLineBeforeTheFirstTimestamp() {
        val (lines, _) = Lrc.parse("[00:05.00]Start here", 20_000L)
        assertEquals(-1, Lrc.activeLine(lines, 0L))
    }
}
