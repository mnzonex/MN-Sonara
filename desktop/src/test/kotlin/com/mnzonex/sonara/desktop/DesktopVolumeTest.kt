package com.mnzonex.sonara.desktop

import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopVolumeTest {
    @Test
    fun masterOutputIsClampedToTwoHundredPercent() {
        assertEquals(2f, clampMasterVolume(4f), 0.0001f)
        assertEquals(2f, clampMasterVolume(2.5f), 0.0001f)
        assertEquals(1f, clampMasterVolume(1f), 0.0001f)
        assertEquals(0f, clampMasterVolume(-0.5f), 0.0001f)
    }

    @Test
    fun nonFiniteVolumeCannotReachTheAudioEngine() {
        assertEquals(0f, clampMasterVolume(Float.NaN), 0.0001f)
        assertEquals(0f, clampMasterVolume(Float.POSITIVE_INFINITY), 0.0001f)
    }
}
