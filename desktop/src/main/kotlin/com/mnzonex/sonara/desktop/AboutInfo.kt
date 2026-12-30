package com.mnzonex.sonara.desktop

import java.awt.Desktop
import java.net.URI

internal object SonaraAboutInfo {
    const val realName = "H M MADHUSHA NIMSARA"
    const val developerName = "MN ZONEX Dev"
    const val supportNumber = "0776941749"
    const val whatsappUrl = "https://wa.me/94776941749?text=Hi%20MN%20ZONEX%20Dev%2C%20I%20need%20support%20with%20MN%20Sonara."
    const val websiteUrl = "https://mnzonex.vercel.app"
}

/** Open trusted HTTPS links with the user's default browser; never execute URL text as a command. */
internal fun openAboutExternalUrl(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) return false

    return runCatching {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(uri)
        } else if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            ProcessBuilder("rundll32.exe", "url.dll,FileProtocolHandler", uri.toASCIIString()).start()
        } else {
            throw UnsupportedOperationException("No default browser integration is available")
        }
    }.isSuccess
}
