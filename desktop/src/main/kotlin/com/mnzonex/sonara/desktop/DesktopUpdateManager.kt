package com.mnzonex.sonara.desktop

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.prefs.Preferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

data class DesktopUpdateInfo(
    val version: String,
    val notes: String,
    val downloadUrl: String,
    val expectedSize: Long,
    val sha256: String?
)

sealed interface DesktopUpdateResult {
    data class Available(val update: DesktopUpdateInfo) : DesktopUpdateResult
    data class Current(val latestVersion: String) : DesktopUpdateResult
    data object CheckedRecently : DesktopUpdateResult
    data class Failed(val message: String) : DesktopUpdateResult
}

class DesktopUpdateManager(
    private val appData: Path,
    private val currentVersion: String,
    private val client: OkHttpClient
) {
    private val preferences = Preferences.userRoot().node("com/mnzonex/sonara/desktop/updates")

    suspend fun check(force: Boolean): DesktopUpdateResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val last = preferences.getLong("lastSuccessfulCheckEpochMs", 0L)
        if (!force && now - last in 0 until CHECK_INTERVAL_MS) {
            return@withContext DesktopUpdateResult.CheckedRecently
        }
        val request = Request.Builder()
            .url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "MN-Sonara-Desktop")
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext DesktopUpdateResult.Failed(
                        "GitHub update check failed (HTTP ${response.code})."
                    )
                }
                val json = response.body?.string()
                    ?: return@withContext DesktopUpdateResult.Failed("GitHub returned an empty response.")
                val result = parseLatestRelease(json, currentVersion)
                if (result !is DesktopUpdateResult.Failed) preferences.putLong("lastSuccessfulCheckEpochMs", now)
                result
            }
        } catch (_: Exception) {
            DesktopUpdateResult.Failed("Could not reach GitHub. Check your internet connection.")
        }
    }

    suspend fun download(update: DesktopUpdateInfo, onProgress: (Float) -> Unit = {}): Path = withContext(Dispatchers.IO) {
        val directory = appData.resolve("updates")
        Files.createDirectories(directory)
        val target = directory.resolve("MN-Sonara-${update.version}-Setup.exe")
        val partial = directory.resolve(target.fileName.toString() + ".part")
        Files.deleteIfExists(partial)
        val request = Request.Builder()
            .url(update.downloadUrl)
            .header("User-Agent", "MN-Sonara-Desktop")
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Update download failed (HTTP ${response.code}).")
                val body = response.body ?: throw IOException("GitHub returned an empty installer.")
                val contentLength = body.contentLength()
                if (contentLength > MAX_INSTALLER_BYTES ||
                    (update.expectedSize > 0L && contentLength > 0L && contentLength != update.expectedSize)
                ) throw IOException("The Windows installer size does not match the release metadata.")
                body.byteStream().use { input ->
                    Files.newOutputStream(partial).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            total += read
                            if (total > MAX_INSTALLER_BYTES) throw IOException("The Windows installer is too large.")
                            output.write(buffer, 0, read)
                            onProgress(total.toFloat() / update.expectedSize)
                        }
                    }
                }
            }
            val size = Files.size(partial)
            if (size < MIN_INSTALLER_BYTES || (update.expectedSize > 0L && size != update.expectedSize)) {
                throw IOException("The downloaded installer is incomplete.")
            }
            val isWindowsExecutable = Files.newInputStream(partial).use { input ->
                input.read() == 0x4D && input.read() == 0x5A
            }
            if (!isWindowsExecutable) throw IOException("The downloaded file is not a Windows executable.")
            val expectedDigest = update.sha256
                ?: throw IOException("The release did not provide a SHA-256 digest for this installer.")
            if (!sha256(partial).equals(expectedDigest, ignoreCase = true)) {
                throw IOException("The Windows installer failed SHA-256 verification.")
            }
            Files.deleteIfExists(target)
            try {
                Files.move(partial, target, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(partial, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
            target
        } catch (error: Throwable) {
            Files.deleteIfExists(partial)
            throw error
        }
    }

    /** Installs silently after shutdown and blocks a second launch until the installer exits. */
    fun installSilently(installer: Path): Boolean {
        if (!Files.isRegularFile(installer) || !System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return false
        val path = installer.toAbsolutePath().toString().replace("'", "''")
        val marker = DesktopUpdateGuard.markerPath()
        return runCatching {
            Files.createDirectories(marker.parent)
            Files.writeString(marker, "MN Sonara update in progress")
            val markerPath = marker.toAbsolutePath().toString().replace("'", "''")
            try {
                ProcessBuilder(
                    "powershell.exe", "-NoProfile", "-WindowStyle", "Hidden", "-Command",
                    "Start-Sleep -Seconds 4; try { " +
                        "\$installer = Start-Process -FilePath '$path' -ArgumentList '/quiet','/norestart' -PassThru -Wait; " +
                        "\$global:LASTEXITCODE = \$installer.ExitCode " +
                    "} finally { Remove-Item -LiteralPath '$markerPath' -Force -ErrorAction SilentlyContinue }"
                ).start()
                true
            } catch (error: Throwable) {
                Files.deleteIfExists(marker)
                throw error
            }
        }.getOrDefault(false)
    }

    fun launchInstaller(installer: Path): Boolean {
        if (!Files.isRegularFile(installer) || Files.size(installer) < MIN_INSTALLER_BYTES) return false
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return false
        return runCatching {
            ProcessBuilder(installer.toAbsolutePath().toString())
                .directory(installer.parent.toFile())
                .start()
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/mnzonex/MN-Sonara/releases/latest"
        private const val WINDOWS_ASSET = "MN-Sonara-Windows-x64.exe"
        private const val MIN_INSTALLER_BYTES = 5L * 1024L * 1024L
        private const val MAX_INSTALLER_BYTES = 500L * 1024L * 1024L
        private const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

        internal fun parseLatestRelease(body: String, currentVersion: String): DesktopUpdateResult {
            return try {
                val release = Json.parseToJsonElement(body).jsonObject
                val isDraft = release["draft"]?.jsonPrimitive?.booleanOrNull == true
                val isPrerelease = release["prerelease"]?.jsonPrimitive?.booleanOrNull == true
                if (isDraft || isPrerelease) {
                    return DesktopUpdateResult.Failed("GitHub did not return a stable release.")
                }
                val rawTag = release["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val version = rawTag.removePrefix("v").removePrefix("V")
                if (version.isBlank()) return DesktopUpdateResult.Failed("The latest release has no valid version tag.")
                if (compareVersions(version, currentVersion) <= 0) return DesktopUpdateResult.Current(version)

                val assets = release["assets"]?.jsonArray.orEmpty()
                val asset = assets.firstNotNullOfOrNull { item ->
                    val candidate = item.jsonObject
                    if (candidate["name"]?.jsonPrimitive?.contentOrNull == WINDOWS_ASSET) candidate else null
                } ?: return DesktopUpdateResult.Failed(
                    "Version $version is available, but its Windows installer has not been attached yet."
                )
                val url = asset["browser_download_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val expectedPath = "/mnzonex/MN-Sonara/releases/download/$rawTag/$WINDOWS_ASSET"
                val uri = runCatching { java.net.URI(url) }.getOrNull()
                    ?: return DesktopUpdateResult.Failed("The Windows installer link is invalid.")
                if (uri.scheme != "https" || uri.host != "github.com" || uri.port != -1 ||
                    uri.userInfo != null || uri.query != null || uri.fragment != null || uri.path != expectedPath
                ) {
                    return DesktopUpdateResult.Failed("The Windows installer is not the expected Sonara release asset.")
                }
                val size = asset["size"]?.jsonPrimitive?.longOrNull ?: -1L
                if (size !in MIN_INSTALLER_BYTES..MAX_INSTALLER_BYTES) {
                    return DesktopUpdateResult.Failed("The Windows installer has an invalid file size.")
                }
                val digest = asset["digest"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.startsWith("sha256:") }
                    ?.removePrefix("sha256:")
                    ?.takeIf { it.matches(Regex("^[0-9a-fA-F]{64}$")) }
                    ?: return DesktopUpdateResult.Failed("GitHub did not provide a valid SHA-256 digest for the installer.")
                DesktopUpdateResult.Available(
                    DesktopUpdateInfo(
                        version = version,
                        notes = release["body"]?.jsonPrimitive?.contentOrNull.orEmpty().take(1600),
                        downloadUrl = url,
                        expectedSize = size,
                        sha256 = digest
                    )
                )
            } catch (_: Exception) {
                DesktopUpdateResult.Failed("GitHub returned release information Sonara could not read.")
            }
        }

        internal fun compareVersions(left: String, right: String): Int {
            fun parts(value: String): List<Int> {
                val version = Regex("^[vV]?(\\d+(?:\\.\\d+){0,3})(?:[-+].*)?$")
                    .matchEntire(value.trim()) ?: return emptyList()
                return version.groupValues[1].split('.').map { it.toIntOrNull() ?: return emptyList() }
            }
            val a = parts(left)
            val b = parts(right)
            if (a.isEmpty() || b.isEmpty()) return 0
            for (index in 0 until maxOf(a.size, b.size)) {
                val difference = (a.getOrNull(index) ?: 0).compareTo(b.getOrNull(index) ?: 0)
                if (difference != 0) return difference
            }
            return 0
        }

        private fun sha256(path: Path): String {
            val digest = MessageDigest.getInstance("SHA-256")
            Files.newInputStream(path).buffered().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        }
    }
}
