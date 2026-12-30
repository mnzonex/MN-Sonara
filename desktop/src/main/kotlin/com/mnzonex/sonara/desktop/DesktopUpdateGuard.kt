package com.mnzonex.sonara.desktop

import java.nio.file.Files
import java.nio.file.Path

internal object DesktopUpdateGuard {
    private const val STALE_AFTER_MS = 30 * 60 * 1000L

    fun markerPath(): Path {
        val root = System.getenv("APPDATA").takeUnless { it.isNullOrBlank() }
            ?: System.getProperty("user.home")
        return Path.of(root, "MN ZONEX Dev", "MN Sonara", "update-in-progress.marker")
    }

    fun isUpdateInProgress(marker: Path = markerPath(), nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!Files.isRegularFile(marker)) return false
        val modified = runCatching { Files.getLastModifiedTime(marker).toMillis() }.getOrDefault(nowMs)
        if (nowMs - modified > STALE_AFTER_MS) {
            Files.deleteIfExists(marker)
            return false
        }
        return true
    }
}
