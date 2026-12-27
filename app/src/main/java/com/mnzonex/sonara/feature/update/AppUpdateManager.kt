package com.mnzonex.sonara.feature.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.mnzonex.sonara.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal data class AppUpdateInfo(
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val expectedSize: Long,
    val sha256: String?
)

internal sealed interface UpdateCheckResult {
    data class Available(val update: AppUpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Failed(val reason: String) : UpdateCheckResult
}

internal enum class InstallerResult { STARTED, PERMISSION_REQUIRED, FAILED }

internal class AppUpdateManager(context: Context) {
    private val app = context.applicationContext
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(2, TimeUnit.MINUTES)
        .build()

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(LATEST_API)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "MN-Sonara-Android").get().build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val reason = when (response.code) {
                        404 -> "No public GitHub release has been published yet."
                        403 -> "GitHub temporarily limited update checks. Try again later."
                        else -> "GitHub update check failed (HTTP " + response.code + ")."
                    }
                    return@withContext UpdateCheckResult.Failed(reason)
                }
                val body = response.body?.string()
                    ?: return@withContext UpdateCheckResult.Failed("GitHub returned an empty response.")
                parseLatestRelease(body, BuildConfig.VERSION_NAME)
            }
        } catch (_: Exception) {
            UpdateCheckResult.Failed("Could not reach GitHub. Check your internet connection.")
        }
    }

    suspend fun downloadApk(update: AppUpdateInfo): File = withContext(Dispatchers.IO) {
        val url = update.apkUrl.toHttpUrlOrNull()
            ?: throw IOException("The release APK link is invalid.")
        if (url.scheme != "https" || url.host != "github.com" ||
            url.encodedPath != LATEST_APK_PATH
        ) throw IOException("The APK is not hosted at Sonara's stable latest-release URL.")
        if (update.expectedSize > MAX_APK_BYTES) throw IOException("The release APK is too large.")

        val request = Request.Builder().url(url)
            .header("User-Agent", "MN-Sonara-Android").get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("APK download failed (HTTP " + response.code + ").")
            val body = response.body ?: throw IOException("GitHub returned an empty APK.")
            val directory = File(app.cacheDir, "updates").apply { mkdirs() }
            val partial = File(directory, "sonara-update.apk.part").apply { delete() }
            body.byteStream().use { input ->
                partial.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            if (partial.length() < MIN_APK_BYTES ||
                (update.expectedSize > 0 && partial.length() != update.expectedSize)
            ) {
                partial.delete()
                throw IOException("The downloaded APK is incomplete.")
            }
            val isZip = partial.inputStream().use { input ->
                val h = ByteArray(4)
                input.read(h) == 4 && h[0] == 0x50.toByte() &&
                    h[1] == 0x4B.toByte() && h[2] == 0x03.toByte() && h[3] == 0x04.toByte()
            }
            if (!isZip) {
                partial.delete()
                throw IOException("The downloaded file is not a valid APK archive.")
            }
            update.sha256?.let { expected ->
                if (!sha256(partial).equals(expected, true)) {
                    partial.delete()
                    throw IOException("The APK failed its SHA-256 verification.")
                }
            }
            val name = "MN-Sonara-" + update.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".apk"
            val result = File(directory, name)
            result.delete()
            if (!partial.renameTo(result)) {
                partial.copyTo(result, overwrite = true)
                partial.delete()
            }
            result
        }
    }

    fun launchInstaller(apk: File): InstallerResult {
        if (!apk.isFile || apk.length() < MIN_APK_BYTES) return InstallerResult.FAILED
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !app.packageManager.canRequestPackageInstalls()
            ) {
                app.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + BuildConfig.APPLICATION_ID)
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return InstallerResult.PERMISSION_REQUIRED
            }
            val uri = FileProvider.getUriForFile(
                app, BuildConfig.APPLICATION_ID + ".fileprovider", apk
            )
            app.startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            InstallerResult.STARTED
        } catch (_: Exception) {
            InstallerResult.FAILED
        }
    }

    companion object {
        private const val LATEST_API = "https://api.github.com/repos/mnzonex/MN-Sonara/releases/latest"
        private const val LATEST_APK_URL = "https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Android.apk"
        private const val LATEST_APK_PATH = "/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Android.apk"
        private const val APK_ASSET_NAME = "MN-Sonara-Android.apk"
        private const val MIN_APK_BYTES = 512_000L
        private const val MAX_APK_BYTES = 50L * 1024L * 1024L

        internal fun parseLatestRelease(body: String, currentVersion: String): UpdateCheckResult {
            return try {
                val release = JSONObject(body)
                if (release.optBoolean("draft") || release.optBoolean("prerelease")) {
                    UpdateCheckResult.Failed("GitHub did not return a stable release.")
                } else {
                    val rawTag = release.optString("tag_name")
                    val tag = rawTag.removePrefix("v").removePrefix("V")
                    if (compareVersions(tag, currentVersion) <= 0) {
                        UpdateCheckResult.UpToDate
                    } else {
                        val assets = release.optJSONArray("assets")
                        var asset: JSONObject? = null
                        for (i in 0 until (assets?.length() ?: 0)) {
                            val candidate = assets?.optJSONObject(i) ?: continue
                            if (candidate.optString("name").equals(APK_ASSET_NAME, ignoreCase = true)) {
                                asset = candidate
                                break
                            }
                        }
                        val apk = asset
                        if (apk == null) {
                            UpdateCheckResult.Failed("The latest GitHub release does not include an APK.")
                        } else {
                            val assetUrl = apk.optString("browser_download_url")
                            val parsed = assetUrl.toHttpUrlOrNull()
                            val expectedAssetPath = "/mnzonex/MN-Sonara/releases/download/$rawTag/$APK_ASSET_NAME"
                            if (parsed == null || parsed.scheme != "https" ||
                                parsed.host != "github.com" || parsed.encodedPath != expectedAssetPath
                            ) {
                                UpdateCheckResult.Failed("The APK asset is not the expected Sonara release file.")
                            } else {
                                UpdateCheckResult.Available(
                                    AppUpdateInfo(
                                        versionName = tag,
                                        notes = release.optString("body").take(1200),
                                        apkUrl = LATEST_APK_URL,
                                        expectedSize = apk.optLong("size", -1L),
                                        sha256 = apk.optString("digest").takeIf { it.startsWith("sha256:") }
                                            ?.removePrefix("sha256:")
                                    )
                                )
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                UpdateCheckResult.Failed("GitHub returned release information Sonara could not read.")
            }
        }

        internal fun compareVersions(left: String, right: String): Int {
            fun parts(raw: String): List<Int> {
                val match = Regex("^[vV]?(\\d+(?:\\.\\d+){0,3})(?:[-+].*)?$")
                    .matchEntire(raw.trim()) ?: return emptyList()
                return match.groupValues[1].split('.').map {
                    it.toIntOrNull() ?: return emptyList()
                }
            }
            val a = parts(left)
            val b = parts(right)
            if (a.isEmpty() || b.isEmpty()) return 0
            for (i in 0 until maxOf(a.size, b.size)) {
                val difference = (a.getOrNull(i) ?: 0).compareTo(b.getOrNull(i) ?: 0)
                if (difference != 0) return difference
            }
            return 0
        }

        private fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        }
    }
}
