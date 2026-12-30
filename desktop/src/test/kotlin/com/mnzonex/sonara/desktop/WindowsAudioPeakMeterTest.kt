package com.mnzonex.sonara.desktop

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class WindowsAudioPeakMeterTest {
    @Test
    fun packagedCloseIconResourceIsPresent() {
        assertNotNull(
            "The mini-player close icon must be packaged with the desktop resources.",
            WindowsAudioPeakMeterTest::class.java.getResource("/ph_x.xml")
        )
    }

    @Test
    fun windowsDefaultOutputPeakMeterInitializesAndReturnsFiniteLevel() = runBlocking {
        assumeTrue(System.getProperty("os.name").startsWith("Windows", ignoreCase = true))
        val meter = WindowsAudioPeakMeter()
        try {
            val ready = withTimeoutOrNull(4_000) { meter.available.first { it } } == true
            assumeTrue("No Windows default render endpoint peak meter was available.", ready)
            meter.setEnabled(true)
            delay(160)
            val peak = meter.peak.value
            assertTrue("Peak level must be finite.", peak.isFinite())
            assertTrue("Peak level must stay in the normalized 0..1 range.", peak in 0f..1f)
        } finally {
            meter.close()
        }
    }
}
