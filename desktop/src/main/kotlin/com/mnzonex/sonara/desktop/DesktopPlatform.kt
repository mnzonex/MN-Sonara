package com.mnzonex.sonara.desktop

import kotlinx.coroutines.flow.update
import kotlinx.coroutines.ensureActive
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.source.youtube.stream.ResolvedStream
import java.io.File
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Base64
import java.util.Properties
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter

private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma", "aiff", "ape", "webm")

/** Keep the persisted, visible and actual VLC master level in the same safe 0..200% range. */
internal fun clampMasterVolume(value: Float): Float =
    (if (value.isFinite()) value else 0f).coerceIn(0f, 2f)

enum class DesktopEqPreset(val label: String) {
    ORIGINAL("Original"),
    WARM("Warm"),
    VOCAL("Vocal"),
    BASS("Bass"),
    BRIGHT("Bright")
}

class DesktopStorage {
    private val preferences = Store()
    private val lock = Any()

    fun musicFolders(): List<Path> {
        val stored = decodeList(preferences.get("musicFolders", "")!!)
        if (stored.isNotEmpty()) return stored.mapNotNull { runCatching { Path.of(it) }.getOrNull() }
        val default = Path.of(System.getProperty("user.home"), "Music")
        return listOf(default).filter { Files.isDirectory(it) }
    }

    fun saveMusicFolders(folders: List<Path>) {
        preferences.put("musicFolders", encodeList(folders.map { it.toAbsolutePath().normalize().toString() }))
    }

    fun favoriteTracks(): List<Track> =
        decodeList(preferences.get("favoriteTracks", "")!!).mapNotNull(::loadTrack)

    fun recentlyPlayed(limit: Int = 30): List<Track> =
        decodeList(preferences.get("recentTracks", "")!!).take(limit).mapNotNull(::loadTrack)

    fun recordPlayed(track: Track): List<Track> {
        val previous = loadTrack(track.id)
        val updated = track.copy(
            isFavorite = previous?.isFavorite ?: track.isFavorite,
            playCount = (previous?.playCount ?: track.playCount) + 1,
            lastPlayedAtEpochMs = System.currentTimeMillis()
        )
        saveTrack(updated)
        val ids = (listOf(track.id) + decodeList(preferences.get("recentTracks", "")!!))
            .distinct()
            .take(100)
        preferences.put("recentTracks", encodeList(ids))
        return recentlyPlayed()
    }

    fun saveFavoriteTracks(tracks: List<Track>) {
        val unique = tracks.distinctBy { it.id }
        unique.forEach(::saveTrack)
        preferences.put("favoriteTracks", encodeList(unique.map { it.id }))
    }

    fun playlistTracks(name: String): List<Track> =
        decodeList(preferences.get(playlistKey(name), "")!!).mapNotNull(::loadTrack)

    fun playlists(): Map<String, List<String>> {
        val result = linkedMapOf<String, List<String>>()
        preferences.keys().filter { it.startsWith("playlist.") }.forEach { key ->
            val name = runCatching {
                String(Base64.getUrlDecoder().decode(key.removePrefix("playlist.")), Charsets.UTF_8)
            }.getOrNull() ?: return@forEach
            result[name] = decodeList(preferences.get(key, "")!!)
        }
        return result
    }

    fun createPlaylist(name: String) {
        val clean = name.trim().take(64)
        require(clean.isNotBlank()) { "Playlist name cannot be empty." }
        val key = playlistKey(clean)
        if (preferences.get(key, null) != null) throw IllegalArgumentException("A playlist with that name already exists.")
        preferences.put(key, "")
    }

    fun addToPlaylist(name: String, track: Track) {
        saveTrack(track)
        val key = playlistKey(name)
        val ids = decodeList(preferences.get(key, "")!!)
        if (track.id !in ids) preferences.put(key, encodeList(ids + track.id))
    }

    fun removeFromPlaylist(name: String, trackId: String) {
        val key = playlistKey(name)
        preferences.put(key, encodeList(decodeList(preferences.get(key, "")!!).filterNot { it == trackId }))
    }

    fun setPlaylistOrder(name: String, ids: List<String>) =
        preferences.put(playlistKey(name), encodeList(ids))

    fun deletePlaylist(name: String) {
        preferences.remove(playlistKey(name))
    }

    // Older builds stored a 0..4 value while VLC output itself was capped at 200%.
    // Clamp legacy values on read so the UI and actual output always share the same range.
    fun volume(): Float {
        // Moves earlier installs to the new 100% default once; later changes are kept.
        if (preferences.text("volumeDefault100") != "yes") {
            preferences.put("volume", "1.0")
            preferences.put("volumeDefault100", "yes")
        }
        return clampMasterVolume(preferences.text("volume").toFloatOrNull() ?: 1f)
    }
    fun saveVolume(value: Float) = preferences.put("volume", clampMasterVolume(value).toString())

    fun equalizerPreset(): DesktopEqPreset =
        runCatching { DesktopEqPreset.valueOf(preferences.get("eqPreset", "ORIGINAL")!!) }
            .getOrDefault(DesktopEqPreset.ORIGINAL)

    fun bassBoost(): Float = (preferences.text("bassBoost").toFloatOrNull() ?: 0f).coerceIn(0f, 1f)
    fun volumeLift(): Float = (preferences.text("volumeLift").toFloatOrNull() ?: 0f).coerceIn(0f, 1f)
    fun spatializerEnabled(): Boolean = preferences.text("spatializer").toBoolean()

    fun saveAudioEffects(preset: DesktopEqPreset, bass: Float, lift: Float, spatial: Boolean) {
        preferences.put("eqPreset", preset.name)
        preferences.put("bassBoost", (bass.coerceIn(0f, 1f)).toString())
        preferences.put("volumeLift", (lift.coerceIn(0f, 1f)).toString())
        preferences.put("spatializer", (spatial).toString())
    }

    fun bands(): List<Float> = preferences.text("bands").split(',').mapNotNull { it.toFloatOrNull() }
    fun saveBands(values: FloatArray) = preferences.put("bands", values.joinToString(","))

    fun addListened(seconds: Long) {
        val key = "listen." + java.time.LocalDate.now()
        preferences.put(key, ((preferences.text(key).toLongOrNull() ?: 0L) + seconds).toString())
    }

    /** Seconds listened on the days that match. */
    fun listened(match: (java.time.LocalDate) -> Boolean): Long = preferences.keys()
        .filter { it.startsWith("listen.") && match(java.time.LocalDate.parse(it.removePrefix("listen."))) }
        .sumOf { preferences.text(it).toLongOrNull() ?: 0L }

    fun forgetRecent(id: String) =
        preferences.put("recentTracks", encodeList(decodeList(preferences.text("recentTracks")) - id))

    fun renamePlaylist(old: String, new: String) {
        val clean = new.trim().take(64)
        if (clean == old) return
        createPlaylist(clean)
        preferences.put(playlistKey(clean), preferences.text(playlistKey(old)))
        deletePlaylist(old)
    }

    fun downloadDirectory(): Path {
        val dir = Path.of(System.getProperty("user.home"), "Music", "MN Sonara", "Downloads")
        Files.createDirectories(dir)
        return dir
    }

    private fun playlistKey(name: String) =
        "playlist." + Base64.getUrlEncoder().withoutPadding().encodeToString(name.toByteArray(Charsets.UTF_8))

    private fun trackKey(id: String) =
        "track." + Base64.getUrlEncoder().withoutPadding().encodeToString(id.toByteArray(Charsets.UTF_8))

    private fun saveTrack(track: Track) {
        preferences.put(trackKey(track.id), encodeTrack(track))
    }

    private fun loadTrack(id: String): Track? =
        decodeTrack(preferences.get(trackKey(id), "")!!)

    private fun encodeList(items: List<String>): String =
        Base64.getEncoder().encodeToString(items.joinToString("\n").toByteArray(Charsets.UTF_8))

    private fun decodeList(value: String): List<String> = runCatching {
        if (value.isBlank()) emptyList()
        else String(Base64.getDecoder().decode(value), Charsets.UTF_8).split('\n').filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

    private fun encodeTrack(track: Track): String = listOf(
        track.id, track.title, track.artist, track.album.orEmpty(), track.artworkUri.orEmpty(),
        track.durationMs?.toString().orEmpty(), track.sourceId, track.isLocal.toString(),
        track.playbackUri.orEmpty(), track.folderName.orEmpty(), track.relativePath.orEmpty(),
        track.fileName.orEmpty(), track.mimeType.orEmpty(), track.sizeBytes.toString(),
        track.genre.orEmpty(), track.isFavorite.toString(), track.playCount.toString(),
        track.lastPlayedAtEpochMs?.toString().orEmpty()
    ).joinToString("\t") { Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8)) }

    private fun decodeTrack(row: String): Track? = runCatching {
        val f = row.split('\t').map { String(Base64.getDecoder().decode(it), Charsets.UTF_8) }
        if (f.size < 15) return null
        Track(
            id = f[0], title = f[1], artist = f[2], album = f[3].ifBlank { null },
            artworkUri = f[4].ifBlank { null }, durationMs = f[5].toLongOrNull(),
            sourceId = f[6], isLocal = f[7].toBoolean(), playbackUri = f[8].ifBlank { null },
            folderName = f[9].ifBlank { null }, relativePath = f[10].ifBlank { null },
            fileName = f[11].ifBlank { null }, mimeType = f[12].ifBlank { null },
            sizeBytes = f[13].toLongOrNull() ?: 0L, genre = f[14].ifBlank { null },
            isFavorite = f.getOrNull(15)?.toBoolean() ?: false,
            playCount = f.getOrNull(16)?.toIntOrNull() ?: 0,
            lastPlayedAtEpochMs = f.getOrNull(17)?.toLongOrNull()
        )
    }.getOrNull()
}

class DesktopLibraryService {
    suspend fun scan(folders: List<Path>): List<Track> = withContext(Dispatchers.IO) {
        val tracks = linkedMapOf<String, Track>()
        folders.filter { Files.isDirectory(it) }.forEach { root ->
            runCatching {
                Files.walk(root, 12).use { paths ->
                    paths.filter { Files.isRegularFile(it) && it.fileName.toString().substringAfterLast('.', "").lowercase() in AUDIO_EXTENSIONS }
                        .forEach { path -> runCatching { cached(path) }.getOrNull()?.let { tracks[it.id] = it } }
                }
            }
        }
        tracks.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }

    private val seen = java.util.concurrent.ConcurrentHashMap<Path, Pair<Long, Track>>()

    private fun cached(path: Path): Track {
        val modified = path.toFile().lastModified()
        seen[path]?.takeIf { it.first == modified }?.let { return it.second }
        return readTrack(path).also { seen[path] = modified to it }
    }

    fun readTrack(path: Path): Track {
        var art: ByteArray? = null
        val file = path.toFile()
        var title = file.nameWithoutExtension
        var artist = "Unknown artist"
        var album: String? = null
        var genre: String? = null
        var durationMs: Long? = null

        runCatching {
            val audio = AudioFileIO.read(file)
            val tag = audio.tag
            art = tag?.firstArtwork?.binaryData
            tag?.getFirst(FieldKey.TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
            tag?.getFirst(FieldKey.ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
            tag?.getFirst(FieldKey.ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
            tag?.getFirst(FieldKey.GENRE)?.takeIf { it.isNotBlank() }?.let { genre = it }
            audio.audioHeader?.trackLength?.takeIf { it > 0 }?.let { durationMs = it * 1000L }
        }

        if (artist == "Unknown artist") {
            val split = title.split(" - ", limit = 2)
            if (split.size == 2) {
                artist = split[0].trim().ifBlank { artist }
                title = split[1].trim().ifBlank { title }
            }
        }
        title = title.replace(Regex("^\\d{1,3}[. _-]+"), "").trim().ifBlank { file.nameWithoutExtension }
        val ext = file.extension.lowercase()
        val hash = MessageDigest.getInstance("SHA-1")
            .digest(file.absolutePath.lowercase().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        val cover = art?.let { bytes ->
            runCatching {
                val target = Files.createDirectories(sonaraData().resolve("art")).resolve(hash)
                Files.write(target, bytes)
                target.toUri().toString()
            }.getOrNull()
        }
        return Track(
            artworkUri = cover,
            id = "local:$hash",
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            sourceId = "local",
            isLocal = true,
            playbackUri = file.toURI().toString(),
            folderName = file.parentFile?.name,
            relativePath = file.parent,
            fileName = file.name,
            mimeType = mimeFor(ext),
            sizeBytes = file.length(),
            dateAddedSeconds = file.lastModified() / 1000,
            genre = genre,
        )
    }

    private fun mimeFor(ext: String): String = when (ext) {
        "mp3" -> "audio/mpeg"
        "m4a", "aac" -> "audio/mp4"
        "flac" -> "audio/flac"
        "ogg", "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        "wma" -> "audio/x-ms-wma"
        else -> "audio/*"
    }
}

data class DesktopEngineState(
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null,
    val completionCount: Int = 0,
)

class DesktopAudioEngine {
    private val lock = Any()
    private var factory: MediaPlayerFactory? = null
    private var player: MediaPlayer? = null
    private val _state = kotlinx.coroutines.flow.MutableStateFlow(DesktopEngineState())
    val state: kotlinx.coroutines.flow.StateFlow<DesktopEngineState> = _state

    @Volatile private var volume = 100
    @Volatile private var preset = DesktopEqPreset.ORIGINAL
    @Volatile private var bassBoost = 0f
    @Volatile private var volumeLift = 0f
    @Volatile private var spatializerEnabled = false
    private var equalizer: uk.co.caprica.vlcj.player.base.Equalizer? = null
    private var eightD: EightDOutput? = null
    private var equalizerBands: List<Float> = emptyList()

    fun setEffects(preset: DesktopEqPreset, bassBoost: Float, volumeLift: Float, spatializer: Boolean) {
        this.preset = preset
        this.bassBoost = bassBoost.coerceIn(0f, 1f)
        this.volumeLift = volumeLift.coerceIn(0f, 1f)
        val changed = this.spatializerEnabled != spatializer
        this.spatializerEnabled = spatializer
        if (changed && player != null) {
            // 8D uses its own audio output, so the player is rebuilt and resumed where it was.
            val at = _state.value.positionMs
            val wasPlaying = _state.value.isPlaying
            val source = lastSource
            val options = lastOptions
            close()
            equalizer = null
            if (source != null) {
                play(source, options + ":start-time=${at / 1000}" + if (wasPlaying) emptyList() else listOf(":start-paused"))
                lastOptions = options
                if (!wasPlaying) _state.update { it.copy(isPlaying = false) }
            }
        }
        applyEqualizer()
    }

    fun play(source: String, options: List<String> = emptyList()) {
        val active = ensurePlayer()
        val previousCompletionCount = _state.value.completionCount
        runCatching { active.controls().stop() }
        _state.value = DesktopEngineState(completionCount = previousCompletionCount)
        val playbackOptions = buildList {
            addAll(options)
        }.distinct()
        val result = active.media().play(source, *playbackOptions.toTypedArray())
        if (!result) {
            runCatching { active.controls().stop() }
            _state.value = DesktopEngineState(
                error = "The audio engine could not open this track.",
                completionCount = previousCompletionCount
            )
            throw IllegalStateException("The audio engine could not open this track.")
        }
        lastSource = source
        lastOptions = options
        active.audio().setVolume(volume)
        _state.update { it.copy(isPlaying = true, error = null) }
    }
    fun pause() {
        player?.controls()?.setPause(true) // pause() toggles in VLC
        _state.update { it.copy(isPlaying = false) }
    }

    fun resume() {
        val active = player ?: return
        active.controls().play()
        _state.update { it.copy(isPlaying = true) }
    }

    fun stop() {
        player?.controls()?.stop()
        _state.value = DesktopEngineState(completionCount = _state.value.completionCount)
    }

    fun seek(positionMs: Long) {
        player?.controls()?.setTime(positionMs.coerceAtLeast(0))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0)) }
    }

    private var lastSource: String? = null
    val current: Pair<String, List<String>>? get() = lastSource?.let { it to lastOptions }
    private var lastOptions: List<String> = emptyList()
    var level = -1f
        private set
    val bands = FloatArray(10)

    /** Master output is deliberately capped at VLC's 200% maximum. */
    fun setLevel(value: Float) {
        level = clampMasterVolume(value)
        setVolume(level)
        applyEqualizer()
    }

    fun setBand(index: Int, gain: Float) {
        bands[index] = gain.coerceIn(-12f, 12f)
        applyEqualizer()
    }

    fun clearError() = _state.update { it.copy(error = null) }

    fun setVolume(value: Float) {
        volume = (value.coerceIn(0f, 1f) * 100).toInt()
        player?.audio()?.setVolume(volume)
    }

    fun markError(message: String) {
        _state.update { it.copy(isPlaying = false, error = message) }
    }

    fun close() {
        synchronized(lock) {
            runCatching { player?.controls()?.stop() }
            runCatching { player?.release() }
            runCatching { factory?.release() }
            eightD?.close()
            eightD = null
            player = null
            factory = null
        }
    }

    private fun ensurePlayer(): MediaPlayer = synchronized(lock) {
        player?.let { return@synchronized it }
        val vlcDir = findVlcDirectory()
            ?: throw IllegalStateException("VLC audio runtime was not found. Install VLC or use the bundled Sonara runtime.")
        System.setProperty("jna.library.path", vlcDir.absolutePath)
        System.setProperty("jna.boot.library.path", vlcDir.absolutePath)

        val discovered = NativeDiscovery().discover()
        if (!discovered) throw IllegalStateException("VLC native libraries could not be loaded from ${vlcDir.absolutePath}.")
        val options = mutableListOf("--no-video", "--quiet")
        val createdFactory = MediaPlayerFactory(*options.toTypedArray())
        val createdPlayer = createdFactory.mediaPlayers().newMediaPlayer()
        createdPlayer.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
            override fun playing(mediaPlayer: MediaPlayer) {
                // Without this the icon stayed on "play" after resuming.
                _state.update { it.copy(isPlaying = true, error = null) }
            }

            override fun paused(mediaPlayer: MediaPlayer) {
                _state.update { it.copy(isPlaying = false) }
            }

            override fun stopped(mediaPlayer: MediaPlayer) {
                _state.update { it.copy(isPlaying = false, positionMs = 0L) }
            }

            override fun finished(mediaPlayer: MediaPlayer) {
                _state.update { it.copy(
                    isPlaying = false,
                    positionMs = it.durationMs,
                    completionCount = it.completionCount + 1
                ) }
            }

            override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                _state.update { it.copy(positionMs = newTime.coerceAtLeast(0)) }
            }

            override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                _state.update { it.copy(durationMs = newLength.coerceAtLeast(0)) }
            }

            override fun error(mediaPlayer: MediaPlayer) {
                _state.update { it.copy(isPlaying = false, error = "VLC could not decode this audio stream.") }
            }
        })
        if (spatializerEnabled) {
            val output = EightDOutput { level.coerceIn(0f, 1f) }
            eightD = output
            createdPlayer.audio().callback("S16N", 48_000, 2, output)
        }
        createdPlayer.audio().setVolume(volume)
        factory = createdFactory
        player = createdPlayer
        runCatching {
            equalizerBands = createdFactory.equalizer().bands()
            equalizer = createdFactory.equalizer().newEqualizer()
            equalizer?.let(createdPlayer.audio()::setEqualizer)
            applyEqualizer()
        }
        createdPlayer
    }

    private fun applyEqualizer() {
        val eq = equalizer ?: return
        runCatching {
            equalizerBands.forEachIndexed { index, centerFrequency ->
                val frequency = centerFrequency.toInt()
                val presetGain = when (preset) {
                    DesktopEqPreset.ORIGINAL -> 0f
                    DesktopEqPreset.WARM -> when {
                        frequency < 150 -> 1.5f
                        frequency < 500 -> 0.8f
                        frequency >= 8_000 -> -0.5f
                        else -> 0f
                    }
                    DesktopEqPreset.VOCAL -> when {
                        frequency < 150 -> -1f
                        frequency in 500..4_000 -> 1.5f
                        frequency >= 8_000 -> 0.3f
                        else -> 0f
                    }
                    DesktopEqPreset.BASS -> when {
                        frequency < 150 -> 2.5f
                        frequency < 500 -> 1.3f
                        frequency >= 8_000 -> -0.4f
                        else -> 0f
                    }
                    DesktopEqPreset.BRIGHT -> when {
                        frequency < 150 -> -0.5f
                        frequency in 1_000..8_000 -> 1.4f
                        frequency > 8_000 -> 0.7f
                        else -> 0f
                    }
                }
                val bassGain = when {
                    frequency < 100 -> bassBoost * 12f
                    frequency < 250 -> bassBoost * 10f
                    frequency < 500 -> bassBoost * 5f
                    else -> 0f
                }
                eq.setAmp(index, (presetGain + bassGain + bands.getOrElse(index) { 0f }).coerceIn(-12f, 12f))
            }
            // Above 100% the gain comes from the preamp, because Windows output can cap VLC volume at 100%.
            eq.setPreamp((volumeLift * 6f + (level - 1f).coerceAtLeast(0f) * 10f - bassBoost * 2f).coerceIn(-12f, 20f))
            player?.audio()?.setEqualizer(eq)
        }
    }

    private fun findVlcDirectory(): File? {
        val packagedResources = System.getProperty("compose.application.resources.dir")
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
        val candidates = listOfNotNull(
            System.getenv("SONARA_VLC_PATH")?.let(::File),
            packagedResources?.let { File(it, "windows-x64/vlc") },
            packagedResources?.let { File(it, "vlc") },
            File(System.getProperty("user.dir"), "vlc"),
            File(System.getProperty("user.dir"), "resources/vlc"),
            File(System.getenv("ProgramFiles").orEmpty(), "VideoLAN/VLC"),
            File("C:/Program Files/VideoLAN/VLC"),
            File("C:/Program Files (x86)/VideoLAN/VLC"),
        )
        return candidates.firstOrNull { File(it, "libvlc.dll").isFile && File(it, "plugins").isDirectory }
    }
}

class DesktopDownloadService(
    private val client: OkHttpClient,
    private val storage: DesktopStorage,
) {
    suspend fun download(
        track: Track,
        stream: ResolvedStream,
        onProgress: (Long, Long) -> Unit,
    ): Path = withContext(Dispatchers.IO) {
        val extension = when {
            stream.mimeType.contains("mp4", ignoreCase = true) -> "m4a"
            stream.mimeType.contains("webm", ignoreCase = true) -> "webm"
            stream.mimeType.contains("ogg", ignoreCase = true) -> "ogg"
            else -> "m4a"
        }
        val directory = storage.downloadDirectory()
        val baseName = downloadName(track)
        var target = directory.resolve("$baseName.$extension")
        var count = 2
        while (Files.exists(target)) {
            target = directory.resolve("$baseName ($count).$extension")
            count++
        }
        val temporary = target.resolveSibling(target.fileName.toString() + ".part")
        val request = Request.Builder()
            .url(stream.url)
            .get()
            .apply { stream.headers.forEach { (key, value) -> header(key, value) } }
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("Download failed (HTTP ${response.code}).")
                val body = response.body ?: throw IllegalStateException("The stream returned an empty response.")
                val total = body.contentLength().coerceAtLeast(0L)
                body.byteStream().use { input ->
                    Files.newOutputStream(temporary).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var received = 0L
                        while (true) {
                            ensureActive()
                            val countRead = input.read(buffer)
                            if (countRead < 0) break
                            output.write(buffer, 0, countRead)
                            received += countRead
                            onProgress(received, total)
                        }
                    }
                }
            }
            Files.move(temporary, target)
            target
        } catch (error: Throwable) {
            Files.deleteIfExists(temporary)
            throw error
        }
    }

}

internal fun downloadName(track: Track): String = "${track.artist} - ${track.title}"
    .replace(Regex("[<>:\"/\\\\|?*\\p{Cntrl}]"), "")
    .replace(Regex("\\s+"), " ").trim().take(120).ifBlank { "Sonara download" }

/** The saved file for this song, if it is already downloaded. */
internal fun DesktopUiState.downloadedCopy(track: Track): Track? {
    val name = Regex(Regex.escape(downloadName(track)) + "( \\(\\d+\\))?\\.\\w+", RegexOption.IGNORE_CASE)
    return downloads.firstOrNull { saved ->
        saved.id == track.id || saved.playbackUri?.let { runCatching { name.matches(Path.of(java.net.URI(it)).fileName.toString()) }.getOrDefault(false) } == true
    }
}
