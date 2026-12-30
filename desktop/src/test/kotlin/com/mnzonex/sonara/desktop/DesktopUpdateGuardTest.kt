package com.mnzonex.sonara.desktop

import java.nio.file.Files
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopUpdateGuardTest {
    @Test
    fun blocksLaunchWhileInstallerMarkerExists() {
        val directory = Files.createTempDirectory("sonara-update-guard")
        val marker = directory.resolve("update-in-progress.marker")
        Files.writeString(marker, "updating")
        assertTrue(DesktopUpdateGuard.isUpdateInProgress(marker))
    }

    @Test
    fun allowsLaunchAndClearsStaleMarker() {
        val directory = Files.createTempDirectory("sonara-update-guard-stale")
        val marker = directory.resolve("update-in-progress.marker")
        Files.writeString(marker, "updating")
        assertFalse(DesktopUpdateGuard.isUpdateInProgress(marker, System.currentTimeMillis() + 31 * 60 * 1000L))
        assertFalse(Files.exists(marker))
    }
}
