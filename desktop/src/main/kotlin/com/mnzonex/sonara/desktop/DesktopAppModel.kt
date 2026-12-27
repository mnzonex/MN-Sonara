package com.mnzonex.sonara.desktop

import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.feature.player.lyrics.BetterLyrics
import com.mnzonex.sonara.feature.player.lyrics.Found
import com.mnzonex.sonara.feature.player.lyrics.KuGou
import com.mnzonex.sonara.feature.player.lyrics.Lrc
import com.mnzonex.sonara.feature.player.lyrics.Lyrics
import com.mnzonex.sonara.feature.player.lyrics.LyricsHttp
import com.mnzonex.sonara.feature.player.lyrics.LyricsLanguageMatcher
import com.mnzonex.sonara.feature.player.lyrics.LyricsPlus
import com.mnzonex.sonara.feature.player.lyrics.LyricsQuery
import com.mnzonex.sonara.feature.player.lyrics.SimpMusic
import com.mnzonex.sonara.feature.player.lyrics.Unison
import com.mnzonex.sonara.source.youtube.stream.NewPipeDownloader
import com.mnzonex.sonara.source.youtube.YouTubeMusicModule
import com.mnzonex.sonara.source.youtube.model.SearchFilter
import com.mnzonex.sonara.source.youtube.model.Shelf
import com.mnzonex.sonara.source.youtube.model.Song
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient

enum class DesktopPage(val label: String) {
    Home("Home"),
    Search("Search"),
    Library("Library"),
    Favorites("Favorites"),
    Playlists("Playlists"),
    Downloads("Downloads"),
    Settings("Settings"),
}

data class DesktopUiState(
    val page: DesktopPage = DesktopPage.Home,
    val searchQuery: String = "",
    val homeShelves: List<Shelf> = emptyList(),
    val searchResults: List<Track> = emptyList(),
    val libraryTracks: List<Track> = emptyList(),
    val favoriteTracks: List<Track> = emptyList(),
    val recentlyPlayed: List<Track> = emptyList(),
    val downloads: List<Track> = emptyList(),
    val musicFolders: List<String> = emptyList(),
    val playlists: Map<String, List<String>> = emptyMap(),
    val selectedPlaylist: String? = null,
    val queue: List<Track> = emptyList(),
    val queueIndex: Int = -1,
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.78f,
    val equalizerPreset: DesktopEqPreset = DesktopEqPreset.ORIGINAL,
    val bassBoost: Float = 0f,
    val volumeLift: Float = 0f,
    val spatializerEnabled: Boolean = false,
    val lyrics: Lyrics = Lyrics.None(),
    val lyricsLoading: Boolean = false,
    val loading: Boolean = false,
    val downloadingTrackId: String? = null,
    val downloadBytes: Long = 0L,
    val downloadTotalBytes: Long = 0L,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val updateChecking: Boolean = false,
    val updateDownloading: Boolean = false,
    val updateStatusMessage: String? = null,
    val availableUpdate: DesktopUpdateInfo? = null,
    val downloadedInstaller: String? = null,
)

class DesktopAppModel {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val storage = DesktopStorage()
    private val libraryService = DesktopLibraryService()
    private val audioEngine = DesktopAudioEngine()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    private val downloadService = DesktopDownloadService(httpClient, storage)
    private val appData = Path.of(
        System.getenv("APPDATA").takeUnless { it.isNullOrBlank() } ?: System.getProperty("user.home"),
        "MN ZONEX Dev",
        "MN Sonara"
    )
    private val updateManager = DesktopUpdateManager(appData, DesktopBuildInfo.version, httpClient)
    private val ytm: YouTubeMusicModule

    private val _state = MutableStateFlow(
        DesktopUiState(
            favoriteTracks = storage.favoriteTracks(),
            recentlyPlayed = storage.recentlyPlayed(),
            playlists = storage.playlists(),
            musicFolders = storage.musicFolders().map { it.toString() },
            volume = storage.volume(),
            equalizerPreset = storage.equalizerPreset(),
            bassBoost = storage.bassBoost(),
            volumeLift = storage.volumeLift(),
            spatializerEnabled = storage.spatializerEnabled()
        )
    )
    val state: StateFlow<DesktopUiState> = _state.asStateFlow()

    init {
        Files.createDirectories(appData.resolve("cache/player-js"))
        NewPipeDownloader.playerDir = appData.resolve("cache/player-js").toFile()
        ytm = YouTubeMusicModule(Locale.forLanguageTag("en-US"))
        audioEngine.setVolume(storage.volume())
        audioEngine.setEffects(
            preset = storage.equalizerPreset(),
            bassBoost = storage.bassBoost(),
            volumeLift = storage.volumeLift(),
            spatializer = storage.spatializerEnabled()
        )
        scope.launch {
            var lastCompletionCount = 0
            audioEngine.state.collectLatest { engine ->
                val trackFinished = engine.completionCount > lastCompletionCount
                lastCompletionCount = engine.completionCount
                _state.update {
                    it.copy(
                        isPlaying = engine.isPlaying,
                        positionMs = engine.positionMs,
                        durationMs = engine.durationMs,
                        errorMessage = engine.error ?: it.errorMessage
                    )
                }
                if (trackFinished) next()
            }
        }
        scope.launch {
            while (isActive) {
                delay(350)
                val current = audioEngine.state.value
                _state.update {
                    if (it.positionMs == current.positionMs && it.isPlaying == current.isPlaying) it
                    else it.copy(positionMs = current.positionMs, isPlaying = current.isPlaying)
                }
            }
        }
        refreshLibrary()
        loadHome()
        checkForUpdates(force = false)
    }

    fun navigate(page: DesktopPage) {
        _state.update { it.copy(page = page, errorMessage = null) }
        when (page) {
            DesktopPage.Home -> if (_state.value.homeShelves.isEmpty()) loadHome()
            DesktopPage.Library, DesktopPage.Favorites, DesktopPage.Downloads -> refreshLibrary()
            else -> Unit
        }
    }

    fun updateSearchQuery(value: String) {
        _state.update { it.copy(searchQuery = value) }
    }

    fun search() {
        val query = _state.value.searchQuery.trim()
        if (query.isBlank()) return
        _state.update { it.copy(page = DesktopPage.Search, loading = true, errorMessage = null) }
        scope.launch {
            runCatching { ytm.catalogProvider.searchPage(query, SearchFilter.Songs) }
                .onSuccess { page ->
                    val tracks = buildList {
                        (page.top as? Song)?.let { add(ytm.catalogProvider.mapSong(it)) }
                        page.shelves.flatMap { it.items }.filterIsInstance<Song>()
                            .mapTo(this) { ytm.catalogProvider.mapSong(it) }
                    }.distinctBy { it.id }
                    _state.update { it.copy(searchResults = tracks, loading = false, statusMessage = "${tracks.size} tracks found.") }
                }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, errorMessage = error.message ?: "Search failed.") }
                }
        }
    }

    fun loadHome() {
        _state.update { it.copy(loading = true, errorMessage = null) }
        scope.launch {
            runCatching { ytm.catalogProvider.home(3) }
                .onSuccess { shelves ->
                    _state.update { it.copy(homeShelves = shelves, loading = false) }
                }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, errorMessage = error.message ?: "Could not load the home feed.") }
                }
        }
    }

    fun refreshLibrary() {
        scope.launch {
            val folders = storage.musicFolders().toMutableList()
            val downloadDir = storage.downloadDirectory()
            if (downloadDir !in folders) folders.add(downloadDir)
            val tracks = libraryService.scan(folders)
            val favoriteIds = storage.favoriteTracks().mapTo(hashSetOf()) { it.id }
            val localTracks = tracks.map { it.copy(isFavorite = it.id in favoriteIds) }
            val favorites = (storage.favoriteTracks() + localTracks.filter { it.id in favoriteIds })
                .distinctBy { it.id }
            val downloads = localTracks.filter {
                it.relativePath?.startsWith(downloadDir.toString(), ignoreCase = true) == true
            }
            _state.update {
                it.copy(
                    libraryTracks = localTracks,
                    favoriteTracks = favorites,
                    recentlyPlayed = storage.recentlyPlayed(),
                    downloads = downloads,
                    musicFolders = storage.musicFolders().map(Path::toString)
                )
            }
        }
    }

    fun addMusicFolder() {
        scope.launch {
            val selected = withContext(Dispatchers.IO) {
                val chooser = javax.swing.JFileChooser().apply {
                    dialogTitle = "Choose a music folder"
                    fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
                    isAcceptAllFileFilterUsed = false
                }
                if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) chooser.selectedFile.toPath() else null
            } ?: return@launch
            val folders = storage.musicFolders().toMutableList()
            if (selected !in folders) folders.add(selected)
            storage.saveMusicFolders(folders)
            _state.update { it.copy(musicFolders = folders.map(Path::toString), statusMessage = "Music folder added.") }
            refreshLibrary()
        }
    }

    fun removeMusicFolder(folder: String) {
        val folders = storage.musicFolders().filterNot { it.toString() == folder }
        storage.saveMusicFolders(folders)
        _state.update { it.copy(musicFolders = folders.map(Path::toString)) }
        refreshLibrary()
    }

    fun play(track: Track, queue: List<Track> = listOf(track)) {
        val cleanQueue = queue.ifEmpty { listOf(track) }
        val index = cleanQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        _state.update {
            it.copy(
                currentTrack = track,
                queue = cleanQueue,
                queueIndex = index,
                lyrics = Lyrics.None(),
                lyricsLoading = true,
                errorMessage = null,
                statusMessage = "Loading ${track.title}…"
            )
        }
        scope.launch {
            try {
                if (track.isLocal) {
                    val source = track.playbackUri?.let { URI(it) }?.let { Path.of(it).toString() }
                        ?: throw IllegalStateException("This local file has no usable path.")
                    audioEngine.play(source, listOf("--no-video"))
                } else {
                    val videoId = track.id.substringAfter(':', track.id)
                    val stream = ytm.streamResolver.resolve(videoId)
                    val options = buildList {
                        add("--no-video")
                        add("--network-caching=1300")
                        stream.headers["User-Agent"]?.let { add("--http-user-agent=$it") }
                        stream.headers["Referer"]?.let { add("--http-referrer=$it") }
                    }
                    audioEngine.play(stream.url, options)
                }
                val recent = storage.recordPlayed(track)
                val updatedTrack = recent.firstOrNull { it.id == track.id } ?: track
                _state.update {
                    it.copy(
                        currentTrack = updatedTrack,
                        queue = it.queue.map { queued -> if (queued.id == track.id) updatedTrack else queued },
                        recentlyPlayed = recent,
                        statusMessage = "Now playing"
                    )
                }
                loadLyrics(updatedTrack)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                audioEngine.markError(error.message ?: "Playback failed.")
                _state.update { it.copy(statusMessage = null, errorMessage = error.message ?: "Playback failed.") }
            }
        }
    }

    fun togglePlayback() {
        val state = _state.value
        if (state.currentTrack == null) {
            val first = state.libraryTracks.firstOrNull() ?: state.searchResults.firstOrNull() ?: return
            play(first, state.libraryTracks.ifEmpty { state.searchResults })
        } else if (state.isPlaying) {
            audioEngine.pause()
        } else {
            audioEngine.resume()
        }
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update { it.copy(repeatMode = (it.repeatMode + 1) % 3) }
    }

    fun next() {
        val state = _state.value
        val current = state.queueIndex
        if (state.repeatMode == 1 && state.currentTrack != null) {
            play(state.currentTrack, state.queue)
            return
        }
        val target = when {
            state.queue.isEmpty() -> -1
            state.shuffleEnabled && state.queue.size > 1 -> state.queue.indices.filter { it != current }.randomOrNull() ?: -1
            current + 1 in state.queue.indices -> current + 1
            state.repeatMode == 2 -> 0
            else -> -1
        }
        if (target in state.queue.indices) play(state.queue[target], state.queue)
    }

    fun previous() {
        val state = _state.value
        if (state.positionMs > 3_500L) {
            audioEngine.seek(0)
            return
        }
        val index = state.queueIndex - 1
        if (index in state.queue.indices) play(state.queue[index], state.queue)
    }

    fun seek(value: Float) {
        val duration = _state.value.durationMs
        if (duration > 0) audioEngine.seek((duration * value.coerceIn(0f, 1f)).toLong())
    }

    fun setVolume(value: Float) {
        storage.saveVolume(value)
        audioEngine.setVolume(value)
        _state.update { it.copy(volume = value.coerceIn(0f, 1f)) }
    }

    fun setAudioEffects(
        preset: DesktopEqPreset = _state.value.equalizerPreset,
        bassBoost: Float = _state.value.bassBoost,
        volumeLift: Float = _state.value.volumeLift,
        spatializer: Boolean = _state.value.spatializerEnabled
    ) {
        val bass = bassBoost.coerceIn(0f, 1f)
        val lift = volumeLift.coerceIn(0f, 1f)
        storage.saveAudioEffects(preset, bass, lift, spatializer)
        audioEngine.setEffects(preset, bass, lift, spatializer)
        _state.update {
            it.copy(
                equalizerPreset = preset,
                bassBoost = bass,
                volumeLift = lift,
                spatializerEnabled = spatializer
            )
        }
    }

    fun toggleFavorite(track: Track) {
        val favorites = _state.value.favoriteTracks.toMutableList()
        if (favorites.any { it.id == track.id }) favorites.removeAll { it.id == track.id }
        else favorites += track.copy(isFavorite = true)
        storage.saveFavoriteTracks(favorites)
        _state.update {
            it.copy(
                favoriteTracks = favorites,
                libraryTracks = it.libraryTracks.map { row -> row.copy(isFavorite = favorites.any { fav -> fav.id == row.id }) },
                searchResults = it.searchResults.map { row -> row.copy(isFavorite = favorites.any { fav -> fav.id == row.id }) }
            )
        }
    }

    fun createPlaylist(name: String) {
        runCatching { storage.createPlaylist(name) }
            .onSuccess { _state.update { it.copy(playlists = storage.playlists(), statusMessage = "Playlist created.") } }
            .onFailure { error -> _state.update { it.copy(errorMessage = error.message ?: "Could not create playlist.") } }
    }

    fun addToPlaylist(track: Track, playlist: String) {
        runCatching { storage.addToPlaylist(playlist, track) }
            .onSuccess { _state.update { it.copy(playlists = storage.playlists(), statusMessage = "Added to $playlist.") } }
            .onFailure { error -> _state.update { it.copy(errorMessage = error.message ?: "Could not update playlist.") } }
    }

    fun deletePlaylist(name: String) {
        storage.deletePlaylist(name)
        _state.update {
            it.copy(
                playlists = storage.playlists(),
                selectedPlaylist = if (it.selectedPlaylist == name) null else it.selectedPlaylist
            )
        }
    }

    fun openPlaylist(name: String) {
        _state.update { it.copy(selectedPlaylist = name, page = DesktopPage.Playlists) }
    }

    fun showPlaylists() {
        _state.update { it.copy(selectedPlaylist = null, page = DesktopPage.Playlists) }
    }

    fun playlistNames(): List<String> = storage.playlists().keys.sorted()

    fun playlistTracks(name: String): List<Track> {
        val ids = _state.value.playlists[name].orEmpty().toSet()
        val saved = storage.playlistTracks(name)
        val savedIds = saved.mapTo(hashSetOf()) { it.id }
        val available = allKnownTracks().filter { it.id in ids && it.id !in savedIds }
        return (saved + available).distinctBy { it.id }
    }

    fun tracksFromShelf(shelf: Shelf): List<Track> =
        shelf.items.filterIsInstance<Song>().map { ytm.catalogProvider.mapSong(it) }

    fun download(track: Track) {
        if (track.isLocal) {
            _state.update { it.copy(statusMessage = "This track is already stored on this PC.") }
            return
        }
        if (_state.value.downloadingTrackId != null) return
        _state.update { it.copy(downloadingTrackId = track.id, downloadBytes = 0, downloadTotalBytes = 0, errorMessage = null) }
        scope.launch {
            try {
                val videoId = track.id.substringAfter(':', track.id)
                val stream = ytm.streamResolver.resolveForDownload(videoId)
                val target = downloadService.download(track, stream) { received, total ->
                    _state.update { it.copy(downloadBytes = received, downloadTotalBytes = total) }
                }
                _state.update {
                    it.copy(
                        downloadingTrackId = null,
                        statusMessage = "Saved to ${target.fileName}",
                        downloadBytes = 0,
                        downloadTotalBytes = 0
                    )
                }
                refreshLibrary()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        downloadingTrackId = null,
                        downloadBytes = 0,
                        downloadTotalBytes = 0,
                        errorMessage = error.message ?: "Download failed."
                    )
                }
            }
        }
    }

    fun checkForUpdates(force: Boolean = true) {
        if (_state.value.updateChecking) return
        _state.update {
            it.copy(
                updateChecking = true,
                updateStatusMessage = "Checking GitHub for updates…",
                availableUpdate = null,
                downloadedInstaller = null
            )
        }
        scope.launch {
            when (val result = updateManager.check(force)) {
                is DesktopUpdateResult.Available -> _state.update {
                    it.copy(
                        updateChecking = false,
                        availableUpdate = result.update,
                        updateStatusMessage = "MN Sonara ${result.update.version} is available."
                    )
                }
                DesktopUpdateResult.Current -> _state.update {
                    it.copy(updateChecking = false, updateStatusMessage = "You're using the latest desktop version.")
                }
                DesktopUpdateResult.CheckedRecently -> _state.update {
                    it.copy(updateChecking = false, updateStatusMessage = "Automatic update check was completed recently.")
                }
                is DesktopUpdateResult.Failed -> _state.update {
                    it.copy(updateChecking = false, updateStatusMessage = result.message)
                }
            }
        }
    }

    fun downloadUpdate() {
        val update = _state.value.availableUpdate ?: return
        if (_state.value.updateDownloading) return
        _state.update {
            it.copy(updateDownloading = true, updateStatusMessage = "Downloading and verifying the Windows update…")
        }
        scope.launch {
            runCatching { updateManager.download(update) }
                .onSuccess { path ->
                    _state.update {
                        it.copy(
                            updateDownloading = false,
                            downloadedInstaller = path.toString(),
                            updateStatusMessage = "Update downloaded and verified. Ready to install."
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            updateDownloading = false,
                            updateStatusMessage = error.message ?: "The update download failed."
                        )
                    }
                }
        }
    }

    fun installUpdate() {
        val path = _state.value.downloadedInstaller?.let { Path.of(it) } ?: return
        if (updateManager.launchInstaller(path)) {
            _state.update { it.copy(updateStatusMessage = "Windows installer opened. Follow the setup prompts to update Sonara.") }
        } else {
            _state.update { it.copy(updateStatusMessage = "Could not open the downloaded Windows installer.") }
        }
    }

    fun dismissMessage() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun close() {
        audioEngine.close()
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        runCatching { httpClient.dispatcher.executorService.shutdown() }
        runCatching { httpClient.connectionPool.evictAll() }
    }

    private fun allKnownTracks(): List<Track> {
        val state = _state.value
        val shelfTracks = state.homeShelves.flatMap { tracksFromShelf(it) }
        return (state.libraryTracks + state.favoriteTracks + state.searchResults + state.queue + shelfTracks + listOfNotNull(state.currentTrack))
            .distinctBy { it.id }
    }

    private suspend fun loadLyrics(track: Track) {
        _state.update { it.copy(lyricsLoading = true) }
        try {
            val videoId = if (track.sourceId == "youtube_music") track.id.substringAfter(':', "") else ""
            val query = LyricsQuery(track.title, track.artist, track.album, track.durationMs, videoId.ifBlank { null })
            if (track.isLocal) {
                val filePath = track.playbackUri?.let { runCatching { Path.of(URI(it)) }.getOrNull() }
                val sidecar = filePath?.resolveSibling(filePath.fileName.toString().substringBeforeLast('.') + ".lrc")
                val text = sidecar?.takeIf { Files.isRegularFile(it) }?.let { Files.readString(it) }
                _state.update {
                    it.copy(
                        lyrics = text?.let { content -> parseLyrics(content, "Local LRC", track.durationMs) } ?: Lyrics.None("not found"),
                        lyricsLoading = false
                    )
                }
                return
            }

            val ytmLyrics = withTimeoutOrNull(7_000) {
                runCatching {
                    val next = ytm.catalogProvider.next(videoId)
                    val browseId = next.lyricsBrowseId ?: return@runCatching null
                    ytm.music.lyrics(browseId)?.first
                }.getOrNull()
            }
            if (!ytmLyrics.isNullOrBlank() && !LyricsLanguageMatcher.hasMismatch(query, ytmLyrics)) {
                _state.update { it.copy(lyrics = parseLyrics(ytmLyrics, "YouTube Music", track.durationMs), lyricsLoading = false) }
                return
            }

            val lyricHttp = LyricsHttp(httpClient, "MN Sonara/0.2.0 (Windows)")
            val providers: List<suspend () -> Found?> = listOf(
                { BetterLyrics(lyricHttp).find(query) },
                { LyricsPlus(lyricHttp).find(query) },
                { SimpMusic(lyricHttp).find(query) },
                { KuGou(lyricHttp).find(query) },
                { Unison(lyricHttp).find(query) }
            )
            for (provider in providers) {
                val found = withTimeoutOrNull(9_000) { runCatching { provider() }.getOrNull() } ?: continue
                if (LyricsLanguageMatcher.hasMismatch(query, found.text)) continue
                _state.update {
                    it.copy(
                        lyrics = if (found.synced) parseLyrics(found.text, "Lyrics provider", track.durationMs)
                        else Lyrics.Plain(found.text, "Lyrics provider"),
                        lyricsLoading = false
                    )
                }
                return
            }
            _state.update { it.copy(lyrics = Lyrics.None("not found"), lyricsLoading = false) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            _state.update { it.copy(lyrics = Lyrics.None("unavailable"), lyricsLoading = false) }
        }
    }

    private fun parseLyrics(raw: String, source: String, durationMs: Long?): Lyrics {
        if (!raw.contains('[')) return Lyrics.Plain(raw, source)
        val (lines, wordLevel) = Lrc.parse(raw, durationMs)
        return if (lines.isEmpty()) Lyrics.Plain(raw, source)
        else Lyrics.Synced(lines, wordLevel, source, raw)
    }

}
