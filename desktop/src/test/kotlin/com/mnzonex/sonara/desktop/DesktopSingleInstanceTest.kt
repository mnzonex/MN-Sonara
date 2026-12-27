package com.mnzonex.sonara.desktop

import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopSingleInstanceTest {
    @Test
    fun secondLaunchActivatesThePrimaryInsteadOfCreatingAnotherInstance() {
        val directory = Files.createTempDirectory("sonara-single-instance")
        val activated = CountDownLatch(1)
        val primary = DesktopSingleInstance.acquire(directory)
        assertNotNull(primary)
        primary!!.setActivationHandler { activated.countDown() }

        val secondary = DesktopSingleInstance.acquire(directory)

        assertNull(secondary)
        assertTrue("The first instance should receive the activation request", activated.await(3, TimeUnit.SECONDS))

        primary.close()
        assertNotNull("A new instance can start after the previous instance exits", DesktopSingleInstance.acquire(directory)?.also { it.close() })
    }
}
