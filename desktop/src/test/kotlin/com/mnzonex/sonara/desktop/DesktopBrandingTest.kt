package com.mnzonex.sonara.desktop

import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopBrandingTest {
    @Test
    fun sharedSonaraPngIsPresentAndDecodableForMainMiniAndTrayWindows() {
        val bytes = requireNotNull(javaClass.getResourceAsStream("/branding/sonara.png")).use { input ->
            ByteArrayOutputStream().use { output ->
                input.copyTo(output)
                output.toByteArray()
            }
        }
        val image = ImageIO.read(bytes.inputStream())
        assertEquals(256, image.width)
        assertEquals(256, image.height)
    }

    @Test
    fun windowsInstallerIconIsAValidMultiSizeIcoResource() {
        val bytes = requireNotNull(javaClass.getResourceAsStream("/branding/sonara.ico")).use { it.readBytes() }
        assertTrue(bytes.size > 1_024)
        assertEquals(0, bytes[0].toInt())
        assertEquals(0, bytes[1].toInt())
        assertEquals(1, bytes[2].toInt())
        assertEquals(0, bytes[3].toInt())
        assertTrue((bytes[4].toInt() and 0xff) >= 1)
    }
}
