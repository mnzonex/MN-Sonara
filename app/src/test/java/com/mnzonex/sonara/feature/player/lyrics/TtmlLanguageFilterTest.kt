package com.mnzonex.sonara.feature.player.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class TtmlLanguageFilterTest {
    @Test
    fun omitsTranslationParagraphsInsteadOfMixingTheirScriptIntoTheLyrics() {
        val ttml = """
            <tt><body><div>
                <p begin="0s">මගේ ආදරේ</p>
                <p begin="1s" role="x-translation">我愛你直到永遠</p>
            </div></body></tt>
        """.trimIndent()

        val lines = Ttml.parse(ttml)

        assertEquals(1, lines.size)
        assertEquals("මගේ ආදරේ", lines.single().text)
    }
}
