package com.mnzonex.sonara.desktop

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ArtworkDecodeTest {
    @Test
    fun largePngIsSubsampledToThe384PixelArtworkLimit() {
        val source = BufferedImage(2048, 1024, BufferedImage.TYPE_INT_RGB)
        val bytes = ByteArrayOutputStream().use { output ->
            ImageIO.write(source, "png", output)
            output.toByteArray()
        }

        val decoded = decodeArtwork(bytes)

        assertNotNull(decoded)
        assertEquals(342, decoded!!.width)
        assertEquals(171, decoded.height)
        source.flush()
    }
}

