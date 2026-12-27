package com.mnzonex.sonara.desktop

import java.util.Properties

object DesktopBuildInfo {
    val version: String by lazy {
        val properties = Properties()
        DesktopBuildInfo::class.java.getResourceAsStream("/desktop-version.properties")?.use(properties::load)
        properties.getProperty("version")?.takeIf { it.matches(Regex("^\\d+\\.\\d+\\.\\d+(?:[-+][A-Za-z0-9.-]+)?$")) }
            ?: "0.0.0-unknown"
    }
}
