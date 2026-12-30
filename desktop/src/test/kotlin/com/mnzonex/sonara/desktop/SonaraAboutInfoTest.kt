package com.mnzonex.sonara.desktop

import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SonaraAboutInfoTest {
    @Test
    fun aboutPageUsesTheConfirmedDeveloperAndSupportDetails() {
        assertEquals("H M MADHUSHA NIMSARA", SonaraAboutInfo.realName)
        assertEquals("MN ZONEX Dev", SonaraAboutInfo.developerName)
        assertEquals("0776941749", SonaraAboutInfo.supportNumber)
    }

    @Test
    fun whatsappRedirectUsesInternationalSriLankanNumberAndPrefilledMessage() {
        val uri = URI(SonaraAboutInfo.whatsappUrl)
        assertEquals("https", uri.scheme)
        assertEquals("wa.me", uri.host)
        assertEquals("/94776941749", uri.path)
        assertTrue(uri.rawQuery.contains("MN%20ZONEX%20Dev"))
    }

    @Test
    fun developerWebsiteIsHttpsAndUsesTheExpectedHost() {
        val uri = URI(SonaraAboutInfo.websiteUrl)
        assertEquals("https", uri.scheme)
        assertEquals("mnzonex.vercel.app", uri.host)
    }

    @Test
    fun externalLinkHelperRejectsNonHttpsLinks() {
        assertFalse(openAboutExternalUrl("http://mnzonex.vercel.app"))
        assertFalse(openAboutExternalUrl("javascript:alert(1)"))
        assertFalse(openAboutExternalUrl("not a url"))
    }
}
