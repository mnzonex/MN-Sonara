package com.mnzonex.sonara.feature.update

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {
    @Test fun comparesVersionsNumerically() {
        assertTrue(AppUpdateManager.compareVersions("0.1.10", "0.1.9") > 0)
        assertTrue(AppUpdateManager.compareVersions("v1.0.0", "0.9.99") > 0)
        assertEquals(0, AppUpdateManager.compareVersions("0.1.7", "0.1.7"))
        assertEquals(0, AppUpdateManager.compareVersions("0.1.7-perf", "0.1.7"))
    }

    @Test fun detectsOnlyNewerReleases() {
        val json = releaseJson("v0.1.8")
        val result = AppUpdateManager.parseLatestRelease(json, "0.1.7")
        assertTrue(result is UpdateCheckResult.Available)
        val available = result as UpdateCheckResult.Available
        assertEquals("0.1.8", available.update.versionName)
        assertEquals(
            "https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Android.apk",
            available.update.apkUrl
        )
        assertTrue(AppUpdateManager.parseLatestRelease(json, "0.1.8") is UpdateCheckResult.UpToDate)
    }

    @Test fun rejectsAnExternalDownloadUrl() {
        val body = releaseJson("v0.1.8").replace(
            "https://github.com/mnzonex/MN-Sonara/releases/download/v0.1.8/MN-Sonara-Android.apk",
            "https://example.com/MN-Sonara-Android.apk"
        )
        assertTrue(AppUpdateManager.parseLatestRelease(body, "0.1.7") is UpdateCheckResult.Failed)
    }

    @Test fun requiresAnApkAsset() {
        val body = JSONObject(releaseJson("v0.1.8")).put("assets", org.json.JSONArray()).toString()
        assertTrue(AppUpdateManager.parseLatestRelease(body, "0.1.7") is UpdateCheckResult.Failed)
    }

    private fun releaseJson(tag: String) = """
        {
          "tag_name": "$tag",
          "body": "Bug fixes and performance improvements.",
          "draft": false,
          "prerelease": false,
          "assets": [{
            "name": "MN-Sonara-Android.apk",
            "browser_download_url": "https://github.com/mnzonex/MN-Sonara/releases/download/$tag/MN-Sonara-Android.apk",
            "size": 1234567,
            "digest": "sha256:0123456789abcdef"
          }, {
            "name": "MN-Sonara-Windows-x64.exe",
            "browser_download_url": "https://github.com/mnzonex/MN-Sonara/releases/download/$tag/MN-Sonara-Windows-x64.exe",
            "size": 10485760,
            "digest": "sha256:abcdef0123456789"
          }]
        }
    """.trimIndent()
}
