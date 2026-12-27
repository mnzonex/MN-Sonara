package com.mnzonex.sonara.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopUpdateManagerTest {
    @Test
    fun comparesDesktopVersionsNumerically() {
        assertTrue(DesktopUpdateManager.compareVersions("0.10.0", "0.2.0") > 0)
        assertTrue(DesktopUpdateManager.compareVersions("v0.2.1", "0.2.0") > 0)
        assertEquals(0, DesktopUpdateManager.compareVersions("0.2.0", "v0.2.0"))
        assertTrue(DesktopUpdateManager.compareVersions("0.1.9", "0.2.0") < 0)
    }

    @Test
    fun ignoresOlderLatestRelease() {
        val result = DesktopUpdateManager.parseLatestRelease(
            """{"draft":false,"prerelease":false,"tag_name":"v0.1.8","assets":[]}""",
            "0.2.0"
        )
        assertEquals(DesktopUpdateResult.Current, result)
    }

    @Test
    fun acceptsOnlyExpectedWindowsInstallerAsset() {
        val result = DesktopUpdateManager.parseLatestRelease(
            releaseJson(
                "https://github.com/mnzonex/MN-Sonara/releases/download/v0.3.0/MN-Sonara-Windows-x64.exe",
                "MN-Sonara-Windows-x64.exe"
            ),
            "0.2.0"
        )
        assertTrue(result is DesktopUpdateResult.Available)
    }

    @Test
    fun rejectsWindowsInstallerFromUnexpectedHost() {
        val result = DesktopUpdateManager.parseLatestRelease(
            releaseJson(
                "https://example.com/MN-Sonara-Windows-x64.exe",
                "MN-Sonara-Windows-x64.exe"
            ),
            "0.2.0"
        )
        assertTrue(result is DesktopUpdateResult.Failed)
    }

    @Test
    fun reportsReleaseWithoutWindowsInstaller() {
        val result = DesktopUpdateManager.parseLatestRelease(
            releaseJson(
                "https://github.com/mnzonex/MN-Sonara/releases/download/v0.3.0/MN-Sonara-Android.apk",
                "MN-Sonara-Android.apk"
            ),
            "0.2.0"
        )
        assertTrue(result is DesktopUpdateResult.Failed)
    }

    private fun releaseJson(url: String, assetName: String): String = """
        {
          "draft": false,
          "prerelease": false,
          "tag_name": "v0.3.0",
          "body": "Desktop update",
          "assets": [
            {
              "name": "MN-Sonara-Android.apk",
              "browser_download_url": "https://github.com/mnzonex/MN-Sonara/releases/download/v0.3.0/MN-Sonara-Android.apk",
              "size": 1234567,
              "digest": "sha256:abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789"
            },
            {
              "name": "$assetName",
              "browser_download_url": "$url",
              "size": 10485760,
              "digest": "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
            }
          ]
        }
    """.trimIndent()
}
