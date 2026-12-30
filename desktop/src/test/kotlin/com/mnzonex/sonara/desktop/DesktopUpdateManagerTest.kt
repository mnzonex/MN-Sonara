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
        assertEquals(DesktopUpdateResult.Current("0.1.8"), result)
    }

    @Test
    fun newerDesktopVersionStaysCurrentWhenGitHubReleaseIsOlder() {
        val result = DesktopUpdateManager.parseLatestRelease(
            """{"draft":false,"prerelease":false,"tag_name":"v0.2.0","assets":[]}""",
            "0.3.1"
        )
        assertEquals(DesktopUpdateResult.Current("0.2.0"), result)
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
    @Test
    fun failedHttpResponseDoesNotOverwriteLastSuccessfulCheckTimestamp() = kotlinx.coroutines.runBlocking {
        val preferences = java.util.prefs.Preferences.userRoot().node("com/mnzonex/sonara/desktop/updates")
        val legacyValue = preferences.get("lastCheckEpochMs", null)
        val successfulValue = preferences.getLong("lastSuccessfulCheckEpochMs", Long.MIN_VALUE)
        try {
            preferences.putLong("lastCheckEpochMs", System.currentTimeMillis())
            preferences.putLong("lastSuccessfulCheckEpochMs", 1L)
            val client = okhttp3.OkHttpClient.Builder()
                .addInterceptor { chain ->
                    okhttp3.Response.Builder()
                        .request(chain.request())
                        .protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(503)
                        .message("Service Unavailable")
                        .build()
                }
                .build()
            val result = DesktopUpdateManager(
                java.nio.file.Files.createTempDirectory("sonara-update-test"),
                "0.3.7",
                client
            ).check(force = false)

            assertTrue(result is DesktopUpdateResult.Failed)
            assertEquals(1L, preferences.getLong("lastSuccessfulCheckEpochMs", 0L))
        } finally {
            if (legacyValue == null) preferences.remove("lastCheckEpochMs")
            else preferences.put("lastCheckEpochMs", legacyValue)
            if (successfulValue == Long.MIN_VALUE) preferences.remove("lastSuccessfulCheckEpochMs")
            else preferences.putLong("lastSuccessfulCheckEpochMs", successfulValue)
        }
    }
}
