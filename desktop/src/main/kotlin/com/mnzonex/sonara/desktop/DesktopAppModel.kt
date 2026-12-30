package com.mnzonex.sonara.desktop

import kotlinx.coroutines.ensureActive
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
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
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
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

enum class DesktopPage(val label: String) {
    Home("Home"),
    Search("Search"),
    Library("Library"),
    Favorites("Favorites"),
    Playlists("Playlists"),
    Downloads("Downloads"),
    Settings("Settings"),
    About("About"),
}

data class DesktopUiState(
    val openPlayerRequest: Int = 0,
    val page: DesktopPage = DesktopPage.Home,
    val searchQuery: String = "",
    val homeShelves: List<Shelf> = emptyList(),
    val homeContinuationToken: String? = null,
    val homeLoadingMore: Boolean = false,
    val homeLoadFailed: Boolean = false,
    val personalizedMix: List<Track> = emptyList(),
    val personalizedMixLoading: Boolean = false,
    val searchResults: List<Track> = emptyList(),
    val searchSuggestionTracks: List<Track> = emptyList(),
    val searchSuggestionTexts: List<String> = emptyList(),
    val searchSuggestionsLoading: Boolean = false,
    val searchSubmitted: Boolean = false,
    val searchContinuationToken: String? = null,
    val searchLoadingMore: Boolean = false,
    val searchLoadFailed: Boolean = false,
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
    val isPlaybackLoading: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updateProgress: Float = 0f,
    val volume: Float = 1f,
    val equalizerPreset: DesktopEqPreset = DesktopEqPreset.ORIGINAL,
    val bassBoost: Float = 0f,
    val volumeLift: Float = 0f,
    val spatializerEnabled: Boolean = false,
    val lyrics: Lyrics = Lyrics.None(),
    val lyricsLoading: Boolean = false,
    val loading: Boolean = false,
    val downloadingTrackId: String? = null,
    val downloadingTrack: Track? = null,
    val downloadQueue: List<Track> = emptyList(),
    val sleepMinutes: Int = 0,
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

private data class LyricsLookup(
    val text: String,
    val source: String,
    val synced: Boolean
)
class DesktopAppModel {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val storage = DesktopStorage()
    private val libraryService = DesktopLibraryService()
    internal val audioEngine = DesktopAudioEngine()
    private val audioPeakMeterLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) { WindowsAudioPeakMeter() }
    internal val audioPeakMeter: WindowsAudioPeakMeter get() = audioPeakMeterLazy.value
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
    private val ytm: YouTubeMusicModule by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val playerJs = appData.resolve("cache/player-js")
        Files.createDirectories(playerJs)
        NewPipeDownloader.playerDir = playerJs.toFile()
        YouTubeMusicModule(Locale.forLanguageTag("en-US"))
    }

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

    private var homeJob: Job? = null
    private var searchJob: Job? = null
    private var suggestionJob: Job? = null
    private var searchGeneration = 0L
    private var suggestionGeneration = 0L
    private var homeGeneration = 0L
    private var mixGeneration = 0L
    private companion object {
        const val SEARCH_DEBOUNCE_MS = 380L
        const val SEARCH_SUGGESTION_DEBOUNCE_MS = 120L
        const val SEARCH_PREFETCH_DELAY_MS = 380L
    }

    init {
        storage.bands().take(10).forEachIndexed { i, gain -> audioEngine.setBand(i, gain) }
        audioEngine.setLevel(storage.volume())
        scope.launch {
            while (isActive) {
                delay(10_000)
                flushListened()
            }
        }
        scope.launch {
            while (isActive) {
                delay(1_000)
                if (audioEngine.state.value.isPlaying) unsaved.incrementAndGet()
            }
        }
        audioEngine.setEffects(
            preset = storage.equalizerPreset(),
            bassBoost = storage.bassBoost(),
            volumeLift = storage.volumeLift(),
            spatializer = storage.spatializerEnabled()
        )
        scope.launch {
            var lastCompletionCount = 0
            audioEngine.state.collectLatest { engine ->
                if (engine.isPlaying && engine.positionMs > 3_000L) streamRetries = 0
                if (engine.error != null && retryStream()) return@collectLatest
                val trackFinished = engine.completionCount > lastCompletionCount
                lastCompletionCount = engine.completionCount
                _state.update {
                    it.copy(
                        isPlaying = engine.isPlaying,
                        isPlaybackLoading = if (engine.isPlaying || engine.error != null) false else it.isPlaybackLoading,
                        positionMs = engine.positionMs,
                        durationMs = engine.durationMs,
                        errorMessage = engine.error ?: it.errorMessage,
                        statusMessage = when {
                            engine.error != null -> null
                            engine.isPlaying -> "Now playing"
                            else -> it.statusMessage
                        }
                    )
                }
                if (trackFinished) skip(auto = true)
            }
        }
        // VLC timeChanged/playing/paused events already feed the StateFlow above.
        // Avoid an extra 350 ms polling loop and its needless UI state updates.
        refreshLibrary()
        loadHome()
        _state.value.recentlyPlayed.firstOrNull { !it.isLocal }?.let(::refreshPersonalizedMix)
        autoUpdate()
        // Prime the lightweight visitor token only after the initial UI/catalogue work has started.
        // This runs off the UI thread and avoids downloading player JavaScript on metered links.
        scope.launch(Dispatchers.IO) {
            delay(8_000L)
            ytm.streamResolver.warmUp(unmetered = false)
        }
    }

    fun navigate(page: DesktopPage) {
        _state.update { it.copy(page = page, errorMessage = null) }
        when (page) {
            DesktopPage.Home -> if (_state.value.homeShelves.isEmpty()) loadHome()
            DesktopPage.Library, DesktopPage.Favorites, DesktopPage.Downloads -> refreshLibrary()
            DesktopPage.Search -> {
                val current = _state.value
                if (current.searchQuery.isNotBlank() && current.searchResults.isEmpty() &&
                    !current.searchSubmitted && !current.searchSuggestionsLoading) {
                    requestSearchSuggestions(current.searchQuery)
                }
            }
            else -> Unit
        }
    }

    /** Update the field immediately and show YouTube Music autocomplete suggestions while typing. */
    fun updateSearchQuery(value: String) {
        val searching = _state.value.page == DesktopPage.Search
        _state.update { it.copy(searchQuery = value) }
        if (searching) requestSearchSuggestions(value)
    }

    private fun requestSearchSuggestions(value: String) {
        searchJob?.cancel()
        searchGeneration++
        suggestionJob?.cancel()
        val generation = ++suggestionGeneration
        val query = value.trim()

        if (query.isBlank()) {
            _state.update {
                it.copy(
                    loading = false,
                    searchSubmitted = false,
                    searchResults = emptyList(),
                    searchSuggestionTracks = emptyList(),
                    searchSuggestionTexts = emptyList(),
                    searchSuggestionsLoading = false,
                    searchContinuationToken = null,
                    searchLoadingMore = false,
                    searchLoadFailed = false,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            return
        }

        _state.update {
            it.copy(
                loading = false,
                searchSubmitted = false,
                searchResults = emptyList(),
                searchSuggestionTracks = emptyList(),
                searchSuggestionTexts = emptyList(),
                searchSuggestionsLoading = true,
                searchContinuationToken = null,
                searchLoadingMore = false,
                searchLoadFailed = false,
                errorMessage = null,
                statusMessage = null
            )
        }

        suggestionJob = scope.launch {
            delay(SEARCH_SUGGESTION_DEBOUNCE_MS)
            try {
                val suggestions = ytm.catalogProvider.suggestions(query)
                val songTracks = suggestions.items
                    .filterIsInstance<Song>()
                    .map(ytm.catalogProvider::mapSong)
                    .distinctBy { it.id }

                if (generation == suggestionGeneration) {
                    _state.update { current ->
                        if (current.page == DesktopPage.Search && current.searchQuery.trim() == query) {
                            current.copy(
                                searchSuggestionTracks = songTracks,
                                searchSuggestionTexts = suggestions.texts.distinct(),
                                searchSuggestionsLoading = false
                            )
                        } else current
                    }
                }

                // Warm the exact songs result page after autocomplete has had time to appear.
                // The UI still stays in suggestion mode until the user submits a search.
                delay(SEARCH_PREFETCH_DELAY_MS)
                if (generation == suggestionGeneration &&
                    _state.value.page == DesktopPage.Search &&
                    _state.value.searchQuery.trim() == query) {
                    ytm.catalogProvider.prefetch(query, SearchFilter.Songs)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                if (generation == suggestionGeneration) {
                    _state.update { current ->
                        if (current.page == DesktopPage.Search && current.searchQuery.trim() == query) {
                            current.copy(searchSuggestionsLoading = false)
                        } else current
                    }
                }
            }
        }
    }

    private fun tracksFromSearchPage(page: com.mnzonex.sonara.source.youtube.model.SearchPage): List<Track> =
        buildList {
            (page.top as? Song)?.let { add(ytm.catalogProvider.mapSong(it)) }
            page.shelves.flatMap { it.items }.filterIsInstance<Song>()
                .mapTo(this) { ytm.catalogProvider.mapSong(it) }
        }.distinctBy { it.id }

    fun search() {
        val query = _state.value.searchQuery.trim()
        if (query.isBlank()) return
        searchJob?.cancel()
        suggestionJob?.cancel()
        suggestionGeneration++
        val generation = ++searchGeneration
        _state.update {
            it.copy(
                page = DesktopPage.Search,
                loading = true,
                searchSubmitted = true,
                searchResults = emptyList(),
                searchSuggestionTracks = emptyList(),
                searchSuggestionTexts = emptyList(),
                searchSuggestionsLoading = false,
                searchContinuationToken = null,
                searchLoadingMore = false,
                searchLoadFailed = false,
                errorMessage = null,
                statusMessage = null
            )
        }
        searchJob = scope.launch { performSearch(query, generation) }
    }

    private suspend fun performSearch(query: String, generation: Long) {
        try {
            val page = ytm.catalogProvider.searchPage(query, SearchFilter.Songs)
            val tracks = tracksFromSearchPage(page)
            if (generation == searchGeneration) _state.update {
                it.copy(
                    searchResults = tracks,
                    searchContinuationToken = page.continuationToken,
                    loading = false,
                    searchLoadingMore = false,
                    searchLoadFailed = false,
                    statusMessage = "${tracks.size} tracks found."
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (generation == searchGeneration) _state.update {
                it.copy(loading = false, searchLoadingMore = false, errorMessage = error.message ?: "Search failed.")
            }
        }
    }

    fun loadMoreSearchResults() {
        val snapshot = _state.value
        val token = snapshot.searchContinuationToken ?: return
        val query = snapshot.searchQuery.trim()
        if (snapshot.page != DesktopPage.Search || query.isBlank() || snapshot.loading ||
            snapshot.searchLoadingMore || snapshot.searchLoadFailed) return
        val generation = searchGeneration
        _state.update { it.copy(searchLoadingMore = true) }
        scope.launch {
            try {
                val page = ytm.catalogProvider.searchPage(query, SearchFilter.Songs, token)
                val more = tracksFromSearchPage(page)
                if (generation == searchGeneration) _state.update { current ->
                    current.copy(
                        searchResults = (current.searchResults + more).distinctBy { it.id },
                        searchContinuationToken = page.continuationToken?.takeUnless { it == token },
                        searchLoadingMore = false,
                        searchLoadFailed = false
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (generation == searchGeneration) _state.update {
                    it.copy(searchLoadingMore = false, searchLoadFailed = true,
                        errorMessage = error.message ?: "Could not load more songs.")
                }
            }
        }
    }

    fun retrySearchLoadMore() {
        _state.update { it.copy(searchLoadFailed = false) }
        loadMoreSearchResults()
    }

    fun loadHome() {
        homeJob?.cancel()
        val generation = ++homeGeneration
        _state.update {
            it.copy(loading = true, homeLoadingMore = false, homeLoadFailed = false, errorMessage = null)
        }
        homeJob = scope.launch {
            try {
                val page = ytm.catalogProvider.homePage()
                if (generation == homeGeneration) _state.update {
                    it.copy(
                        homeShelves = page.shelves,
                        homeContinuationToken = page.continuationToken,
                        loading = false,
                        homeLoadingMore = false,
                        homeLoadFailed = false
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (generation == homeGeneration) _state.update {
                    it.copy(loading = false, errorMessage = error.message ?: "Could not load the home feed.")
                }
            }
        }
    }

    /** Keeps discovery going with searched shelves once the YouTube feed runs out. */
    private fun loadExtraShelf() {
        val snapshot = _state.value
        if (snapshot.loading || snapshot.homeLoadingMore || snapshot.homeLoadFailed || snapshot.homeShelves.isEmpty()) return
        val used = snapshot.homeShelves.map { it.title }.toSet()
        val query = listOf("New Sinhala songs", "Trending songs", "Sinhala classics", "Tamil hits", "Hindi hits",
            "English pop hits", "Lofi chill", "Acoustic covers", "Road trip songs", "Party remixes").firstOrNull { it !in used } ?: return
        val generation = homeGeneration
        _state.update { it.copy(homeLoadingMore = true) }
        scope.launch {
            try {
                val page = ytm.catalogProvider.searchPage(query, SearchFilter.Songs)
                val songs = page.shelves.flatMap { it.items }.filterIsInstance<Song>()
                if (generation == homeGeneration) _state.update {
                    it.copy(
                        homeShelves = it.homeShelves + com.mnzonex.sonara.source.youtube.model.Shelf(query, songs),
                        homeLoadingMore = false
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (generation == homeGeneration) _state.update {
                    it.copy(homeLoadingMore = false, homeLoadFailed = true, errorMessage = error.message ?: "Could not load more songs.")
                }
            }
        }
    }

    fun loadMoreHome() {
        val snapshot = _state.value
        val token = snapshot.homeContinuationToken ?: return loadExtraShelf()
        if (snapshot.loading || snapshot.homeLoadingMore || snapshot.homeLoadFailed) return
        val generation = homeGeneration
        _state.update { it.copy(homeLoadingMore = true) }
        scope.launch {
            try {
                val page = ytm.catalogProvider.homePage(token)
                if (generation == homeGeneration) _state.update { current ->
                    current.copy(
                        homeShelves = (current.homeShelves + page.shelves)
                            .distinctBy { shelf -> shelf.title to shelf.items.firstOrNull()?.id },
                        homeContinuationToken = page.continuationToken?.takeUnless { it == token },
                        homeLoadingMore = false,
                        homeLoadFailed = false
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (generation == homeGeneration) _state.update {
                    it.copy(homeLoadingMore = false, homeLoadFailed = true,
                        errorMessage = error.message ?: "Could not load more discovery.")
                }
            }
        }
    }

    fun retryHomeLoadMore() {
        _state.update { it.copy(homeLoadFailed = false) }
        loadMoreHome()
    }

    fun refreshPersonalizedMix(seed: Track? = _state.value.recentlyPlayed.firstOrNull { !it.isLocal }) {
        val source = seed?.takeIf { it.sourceId == "youtube_music" } ?: return
        val generation = ++mixGeneration
        _state.update { it.copy(personalizedMixLoading = true) }
        scope.launch {
            try {
                val page = ytm.catalogProvider.next(source.id.substringAfter(':', source.id))
                val excluded = _state.value.recentlyPlayed.take(8).mapTo(hashSetOf()) { it.id }
                val mix = page.songs.asSequence()
                    .filter { it.id != source.id && "youtube_music:${it.id}" !in excluded }
                    .map { ytm.catalogProvider.mapSong(it) }
                    .distinctBy { it.id }
                    .take(36)
                    .toList()
                if (generation == mixGeneration) _state.update {
                    it.copy(personalizedMix = mix, personalizedMixLoading = false)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                if (generation == mixGeneration) _state.update { it.copy(personalizedMixLoading = false) }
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
            val localTracks = tracks.map { row ->
                val cover = row.playbackUri?.let { uri ->
                    runCatching { Path.of(URI(uri)).let { it.resolveSibling("${it.fileName}.cover") } }.getOrNull()
                }?.takeIf { Files.isRegularFile(it) }
                row.copy(isFavorite = row.id in favoriteIds, artworkUri = cover?.toUri()?.toString() ?: row.artworkUri)
            }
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

    fun play(track: Track, queue: List<Track> = listOf(track), openPlayer: Boolean = true) {
        val downloaded = _state.value.downloadedCopy(track)
        val playable = if (!track.isLocal && downloaded?.playbackUri != null) {
            track.copy(
                isLocal = true,
                playbackUri = downloaded.playbackUri,
                artworkUri = track.artworkUri ?: downloaded.artworkUri,
                fileName = downloaded.fileName,
                mimeType = downloaded.mimeType,
                sizeBytes = downloaded.sizeBytes,
                folderName = downloaded.folderName,
                relativePath = downloaded.relativePath
            )
        } else track

        val cleanQueue = queue.ifEmpty { listOf(track) }
        val selectedIndex = cleanQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val current = _state.value
        if (openPlayer && current.currentTrack?.id == playable.id &&
            current.errorMessage == null &&
            (current.isPlaying || current.positionMs in 1 until (current.durationMs - 1000).coerceAtLeast(1))) {
            _state.update { it.copy(openPlayerRequest = it.openPlayerRequest + 1) }
            return
        }

        playJob?.cancel()
        lyricsJob?.cancel()
        audioEngine.stop()
        val generation = ++playbackGeneration
        val selectedQueue = cleanQueue.map { item -> if (item.id == playable.id) playable else item }
        _state.update {
            it.copy(
                currentTrack = playable,
                openPlayerRequest = it.openPlayerRequest + if (openPlayer) 1 else 0,
                queue = selectedQueue,
                queueIndex = selectedIndex,
                positionMs = 0L,
                durationMs = playable.durationMs ?: 0L,
                isPlaying = false,
                isPlaybackLoading = true,
                lyrics = Lyrics.None(),
                lyricsLoading = true,
                errorMessage = null,
                statusMessage = "Loading " + playable.title + "…"
            )
        }

        playJob = scope.launch {
            var activeTrack = playable
            try {
                // If the async library scan has not completed yet, locate an exact filename match
                // in the download folder on IO before attempting an internet stream.
                if (!activeTrack.isLocal) {
                    val savedFile = withContext(Dispatchers.IO) {
                        val directory = storage.downloadDirectory()
                        if (!Files.isDirectory(directory)) {
                            null
                        } else {
                            val namePattern = Regex(
                                Regex.escape(downloadName(track)) + "( \\(\\d+\\))?\\.\\w+",
                                RegexOption.IGNORE_CASE
                            )
                            Files.list(directory).use { files ->
                                files.filter { path ->
                                    Files.isRegularFile(path) && namePattern.matches(path.fileName.toString())
                                }.findFirst().orElse(null)
                            }?.let { libraryService.readTrack(it) }
                        }
                    }
                    if (savedFile?.playbackUri != null) {
                        val savedPath = Path.of(URI(savedFile.playbackUri!!))
                        val savedCover = savedPath.resolveSibling(savedPath.fileName.toString() + ".cover")
                            .takeIf { Files.isRegularFile(it) }
                        activeTrack = activeTrack.copy(
                            isLocal = true,
                            playbackUri = savedFile.playbackUri,
                            artworkUri = savedCover?.toUri()?.toString() ?: savedFile.artworkUri ?: activeTrack.artworkUri,
                            fileName = savedFile.fileName,
                            mimeType = savedFile.mimeType,
                            sizeBytes = savedFile.sizeBytes,
                            folderName = savedFile.folderName,
                            relativePath = savedFile.relativePath
                        )
                        _state.update {
                            if (generation != playbackGeneration) it else it.copy(
                                currentTrack = activeTrack,
                                queue = it.queue.map { queued -> if (queued.id == activeTrack.id) activeTrack else queued }
                            )
                        }
                    }
                }

                if (activeTrack.isLocal) {
                    val source = activeTrack.playbackUri?.let { URI(it) }?.let { Path.of(it).toString() }
                        ?: throw IllegalStateException("This local file has no usable path.")
                    ensureActive()
                    audioEngine.play(source, listOf("--no-video"))
                } else {
                    val videoId = activeTrack.id.substringAfter(':', activeTrack.id)
                    val stream = ytm.streamResolver.resolve(videoId)
                    ensureActive()
                    val options = buildList {
                        add("--no-video")
                        add("--network-caching=1300")
                        stream.headers["User-Agent"]?.let { add("--http-user-agent=" + it) }
                        stream.headers["Referer"]?.let { add("--http-referrer=" + it) }
                    }
                    playingVia = videoId to stream.via
                    audioEngine.play(stream.url, options)
                    ytm.streamResolver.playing(videoId)
                }
                if (generation != playbackGeneration) return@launch

                val recent = storage.recordPlayed(activeTrack)
                val updatedTrack = recent.firstOrNull { it.id == activeTrack.id } ?: activeTrack
                val engineState = audioEngine.state.value
                _state.update {
                    if (generation != playbackGeneration) it else it.copy(
                        currentTrack = updatedTrack,
                        queue = it.queue.map { queued -> if (queued.id == updatedTrack.id) updatedTrack else queued },
                        recentlyPlayed = recent,
                        isPlaying = engineState.isPlaying,
                        isPlaybackLoading = !engineState.isPlaying && engineState.error == null,
                        errorMessage = engineState.error,
                        statusMessage = if (engineState.isPlaying) "Now playing" else "Starting playback"
                    )
                }
                if (updatedTrack.sourceId == "youtube_music") refreshPersonalizedMix(updatedTrack)
                lyricsJob?.cancel()
                lyricsJob = scope.launch { loadLyrics(updatedTrack) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (generation == playbackGeneration) {
                    audioEngine.stop()
                    val message = error.message?.takeIf { it.isNotBlank() } ?: "Playback failed. Please try again."
                    audioEngine.markError(message)
                    _state.update {
                        if (generation != playbackGeneration) it else it.copy(
                            currentTrack = activeTrack,
                            isPlaying = false,
                            isPlaybackLoading = false,
                            positionMs = 0L,
                            durationMs = activeTrack.durationMs ?: 0L,
                            lyrics = Lyrics.None("unavailable"),
                            lyricsLoading = false,
                            statusMessage = null,
                            errorMessage = message
                        )
                    }
                }
            }
        }
    }
    fun togglePlayback() {
        val state = _state.value
        if (state.currentTrack == null) {
            val first = state.libraryTracks.firstOrNull() ?: state.searchResults.firstOrNull() ?: return
            play(first, state.libraryTracks.ifEmpty { state.searchResults })
        } else if (audioEngine.state.value.isPlaying) {
            audioEngine.pause()
        } else if (!state.errorMessage.isNullOrBlank()) {
            play(state.currentTrack, state.queue, openPlayer = false)
        } else {
            audioEngine.resume()
        }
    }
    fun toggleShuffle() {
                val engineState = audioEngine.state.value
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update { it.copy(repeatMode = (it.repeatMode + 1) % 3) }
    }

    fun next() = skip(auto = false)

    private fun skip(auto: Boolean) {
        val state = _state.value
        val current = state.queueIndex
        if (auto && state.repeatMode == 1 && state.currentTrack != null) {
            play(state.currentTrack, state.queue, openPlayer = false)
            return
        }
        val target = when {
            state.queue.isEmpty() -> -1
            state.shuffleEnabled && state.queue.size > 1 -> state.queue.indices.filter { it != current }.randomOrNull() ?: -1
            current + 1 in state.queue.indices -> current + 1
            state.repeatMode == 2 -> 0
            else -> -1
        }
        if (target in state.queue.indices) play(state.queue[target], state.queue, openPlayer = false)
    }

    fun previous() {
        val state = _state.value
        if (state.positionMs > 3_500L) {
            audioEngine.seek(0)
            return
        }
        val index = state.queueIndex - 1
        if (index in state.queue.indices) play(state.queue[index], state.queue, openPlayer = false)
    }

    /** Radio and related songs for the full player. A short queue is topped up so playback continues. */
    suspend fun radio(track: Track): Pair<List<Track>, List<Track>> {
        if (track.isLocal) return emptyList<Track>() to emptyList()
        return try {
            val page = ytm.catalogProvider.next(track.id.substringAfter(':', track.id))
            val radio = page.songs.map { ytm.catalogProvider.mapSong(it) }.filter { it.id != track.id }
            _state.update {
                if (it.currentTrack?.id == track.id && it.queueIndex >= it.queue.size - 2)
                    it.copy(queue = (it.queue + radio).distinctBy { queued -> queued.id })
                else it
            }
            val related = page.relatedBrowseId?.let { ytm.catalogProvider.related(it) }.orEmpty()
                .flatMap { it.items }.filterIsInstance<Song>().map { ytm.catalogProvider.mapSong(it) }
            radio to related.distinctBy { it.id }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            emptyList<Track>() to emptyList()
        }
    }

    fun seek(value: Float) {
        val duration = _state.value.durationMs
        if (duration > 0) audioEngine.seek((duration * value.coerceIn(0f, 1f)).toLong())
    }

    fun setVolume(value: Float) {
        val safe = clampMasterVolume(value)
        storage.saveVolume(safe)
        audioEngine.setLevel(safe)
        _state.update { it.copy(volume = safe) }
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

    fun reorderPlaylist(name: String, ids: List<String>) {
        storage.setPlaylistOrder(name, ids)
        _state.update { it.copy(playlists = storage.playlists()) }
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
        shelf.items.filterIsInstance<Song>().distinctBy { it.id }.map { ytm.catalogProvider.mapSong(it) }

    private var downloadJob: kotlinx.coroutines.Job? = null

    fun cancelDownload() {
        downloadJob?.cancel()
        _state.update { it.copy(downloadingTrack = null, downloadingTrackId = null, downloadBytes = 0, downloadTotalBytes = 0, statusMessage = "Download cancelled.") }
    }

    fun removeFromPlaylist(track: Track, playlist: String) {
        storage.removeFromPlaylist(playlist, track.id)
        _state.update { it.copy(playlists = storage.playlists(), statusMessage = "Removed from $playlist.") }
    }

    /** Moves the file on this PC to the Recycle Bin. */
    fun deleteSong(track: Track) {
        val file = track.playbackUri?.let { runCatching { Path.of(URI(it)) }.getOrNull() } ?: return
        if (_state.value.currentTrack?.id == track.id) {
            audioEngine.stop()
            _state.update { it.copy(currentTrack = null) }
        }
        val moved = runCatching { java.awt.Desktop.getDesktop().moveToTrash(file.toFile()) }.getOrDefault(false)
        if (!moved) {
            _state.update { it.copy(errorMessage = "Could not delete the file.") }
            return
        }
        storage.playlists().keys.forEach { storage.removeFromPlaylist(it, track.id) }
        storage.saveFavoriteTracks(storage.favoriteTracks().filterNot { it.id == track.id })
        _state.update { it.copy(playlists = storage.playlists(), statusMessage = "Moved to Recycle Bin.") }
        refreshLibrary()
        storage.forgetRecent(track.id)
        runCatching {
            Files.deleteIfExists(file.resolveSibling("${file.fileName}.cover"))
            Files.deleteIfExists(file.resolveSibling(file.fileName.toString().substringBeforeLast('.') + ".lrc"))
        }
        _state.update {
            val queue = it.queue.filterNot { q -> q.id == track.id }
            it.copy(recentlyPlayed = storage.recentlyPlayed(), queue = queue, queueIndex = queue.indexOfFirst { q -> q.id == it.currentTrack?.id })
        }
    }

    fun download(track: Track) {
        if (track.isLocal) {
            _state.update { it.copy(statusMessage = "This track is already stored on this PC.") }
            return
        }
        if (_state.value.downloadedCopy(track) != null) {
            _state.update { it.copy(statusMessage = "Already downloaded.") }
            return
        }
        if (_state.value.downloadingTrackId != null || downloadJob?.isCompleted == false) {
            if (_state.value.downloadingTrackId != track.id) {
                _state.update {
                    it.copy(
                        downloadQueue = (it.downloadQueue + track).distinctBy { queued -> queued.id },
                        statusMessage = "Added to download queue."
                    )
                }
            }
            return
        }

        _state.update {
            it.copy(
                downloadingTrack = track,
                downloadingTrackId = track.id,
                downloadBytes = 0L,
                downloadTotalBytes = 0L,
                errorMessage = null,
                statusMessage = "Downloading " + track.title + "…"
            )
        }
        downloadJob = scope.launch {
            val lyricTask = scope.async {
                withTimeoutOrNull(14_000L) { findLyricsForTrack(track) }
            }
            try {
                val videoId = track.id.substringAfter(':', track.id)
                val stream = ytm.streamResolver.resolveForDownload(videoId)
                val target = downloadService.download(track, stream) { received, total ->
                    _state.update {
                        if (it.downloadingTrackId == track.id) {
                            it.copy(downloadBytes = received, downloadTotalBytes = total)
                        } else it
                    }
                }

                withContext(Dispatchers.IO) {
                    runCatching {
                        track.artworkUri?.let { art ->
                            val coverPath = target.resolveSibling(target.fileName.toString() + ".cover")
                            URI(art).toURL().openStream().use { input ->
                                Files.copy(input, coverPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                            }
                        }
                    }
                }

                val foundLyrics = runCatching { lyricTask.await() }.getOrNull()
                if (!foundLyrics?.text.isNullOrBlank()) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            Files.write(
                                lyricsSidecarForAudio(target),
                                foundLyrics!!.text.toByteArray(StandardCharsets.UTF_8)
                            )
                        }
                    }
                }

                _state.update {
                    it.copy(
                        downloadingTrackId = null,
                        downloadingTrack = null,
                        statusMessage = if (foundLyrics != null) {
                            "Song and lyrics saved offline."
                        } else {
                            "Song saved offline. No lyrics were found yet."
                        },
                        downloadBytes = 0L,
                        downloadTotalBytes = 0L
                    )
                }
                refreshLibrary()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        downloadingTrackId = null,
                        downloadingTrack = null,
                        downloadBytes = 0L,
                        downloadTotalBytes = 0L,
                        errorMessage = error.message?.takeIf { message -> message.isNotBlank() } ?: "Download failed. Please try again."
                    )
                }
            } finally {
                if (!lyricTask.isCompleted) lyricTask.cancel()
            }
        }
        downloadJob?.invokeOnCompletion {
            val next = _state.value.downloadQueue.firstOrNull() ?: return@invokeOnCompletion
            _state.update { it.copy(downloadQueue = it.downloadQueue.drop(1)) }
            scope.launch { download(next) }
        }
    }

    private fun lyricsSidecarForAudio(audioPath: Path): Path {
        val fileName = audioPath.fileName.toString()
        val baseName = fileName.substringBeforeLast('.', fileName)
        return audioPath.resolveSibling(baseName + ".lrc")
    }
    @Volatile private var pendingInstaller: Path? = null

    /**
     * Checks on every start and daily after that, and downloads quietly. Without a connection it
     * shows no error and tries again, at most two minutes apart. Installation happens on exit.
     */
    private fun autoUpdate() {
        scope.launch {
            var wait = 15_000L
            while (isActive && pendingInstaller == null) {
                val result = updateManager.check(force = true)
                var done = result is DesktopUpdateResult.Current
                if (result is DesktopUpdateResult.Available) {
                    done = fetchUpdate(result.update)
                }
                delay(if (done) 24L * 60 * 60 * 1000 else wait)
                wait = if (done) 15_000L else (wait * 2).coerceAtMost(120_000L)
            }
        }
    }

    private val updateLock = java.util.concurrent.atomic.AtomicBoolean()

    /** Downloads and verifies an update, reporting progress. It is installed when the app closes. */
    private suspend fun fetchUpdate(update: DesktopUpdateInfo): Boolean {
        if (!updateLock.compareAndSet(false, true)) return false
        var shown = -1
        _state.update {
            it.copy(updateDownloading = true, updateProgress = 0f, updateStatusMessage = "Downloading MN Sonara ${update.version}…")
        }
        return try {
            val path = updateManager.download(update) { fraction ->
                val percent = (fraction * 100).toInt()
                if (percent != shown) {
                    shown = percent
                    _state.update { it.copy(updateProgress = fraction.coerceIn(0f, 1f)) }
                }
            }
            pendingInstaller = path
            _state.update {
                it.copy(
                    updateDownloading = false,
                    downloadedInstaller = path.toString(),
                    updateStatusMessage = "MN Sonara ${update.version} is ready. It installs when you close the app."
                )
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.update {
                it.copy(updateDownloading = false, updateStatusMessage = "Download paused. It will try again automatically.")
            }
            false
        } finally {
            updateLock.set(false)
        }
    }

    val updateReady: Boolean get() = pendingInstaller != null

    fun checkForUpdates(force: Boolean = true) {
        if (pendingInstaller != null || _state.value.updateDownloading) return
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
                is DesktopUpdateResult.Available -> {
                    _state.update { it.copy(updateChecking = false, availableUpdate = result.update) }
                    fetchUpdate(result.update)
                }
                is DesktopUpdateResult.Current -> _state.update {
                    val localVersion = DesktopBuildInfo.version
                    val message = if (DesktopUpdateManager.compareVersions(localVersion, result.latestVersion) > 0) {
                        "Local build " + localVersion + " is newer than GitHub's latest stable release " + result.latestVersion + "."
                    } else {
                        "Latest stable desktop version: " + result.latestVersion + "."
                    }
                    it.copy(updateChecking = false, updateStatusMessage = message)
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
            pendingInstaller = null
            _state.update { it.copy(updateStatusMessage = "Windows installer opened. Follow the setup prompts to update Sonara.") }
        } else {
            _state.update { it.copy(updateStatusMessage = "Could not open the downloaded Windows installer.") }
        }
    }

    fun dismissMessage() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private var playingVia: Pair<String, String>? = null
    private var streamRetries = 0

    /** A rejected stream URL is dropped and the song is fetched again from another source. */
    private fun retryStream(): Boolean {
        val track = _state.value.currentTrack ?: return false
        val (videoId, via) = playingVia ?: return false
        if (track.isLocal || !track.id.endsWith(videoId) || streamRetries >= 3) return false
        streamRetries++
        playingVia = null
        ytm.streamResolver.forget(videoId, via)
        audioEngine.clearError()
        play(track, _state.value.queue, openPlayer = false)
        return true
    }

    private var playJob: kotlinx.coroutines.Job? = null
    private var lyricsJob: kotlinx.coroutines.Job? = null
    private var playbackGeneration = 0L
    private var sleepJob: kotlinx.coroutines.Job? = null
    private val unsaved = java.util.concurrent.atomic.AtomicLong()

    private fun updateFor(track: Track, change: (DesktopUiState) -> DesktopUiState) =
        _state.update { if (it.currentTrack?.id == track.id) change(it) else it }

    private fun flushListened() {
        val seconds = unsaved.getAndSet(0)
        if (seconds > 0) storage.addListened(seconds)
    }

    fun listened(match: (java.time.LocalDate) -> Boolean): Long = storage.listened(match)

    fun setBand(index: Int, gain: Float) {
        audioEngine.setBand(index, gain)
        storage.saveBands(audioEngine.bands)
    }

    fun cancelQueued(id: String) = _state.update { it.copy(downloadQueue = it.downloadQueue.filterNot { q -> q.id == id }) }

    fun renamePlaylist(old: String, new: String) {
        runCatching { storage.renamePlaylist(old, new) }
            .onSuccess { _state.update { it.copy(playlists = storage.playlists()) } }
            .onFailure { e -> _state.update { it.copy(errorMessage = e.message) } }
    }

    fun moveInQueue(from: Int, by: Int) = _state.update {
        val to = from + by
        if (from !in it.queue.indices || to !in it.queue.indices) it else {
            val queue = it.queue.toMutableList()
            java.util.Collections.swap(queue, from, to)
            it.copy(queue = queue, queueIndex = queue.indexOfFirst { q -> q.id == it.currentTrack?.id })
        }
    }

    fun cycleSleepTimer() {
        val minutes = when (_state.value.sleepMinutes) { 0 -> 15; 15 -> 30; 30 -> 60; else -> 0 }
        sleepJob?.cancel()
        _state.update { it.copy(sleepMinutes = minutes) }
        if (minutes > 0) sleepJob = scope.launch {
            delay(minutes * 60_000L)
            audioEngine.pause()
            _state.update { it.copy(sleepMinutes = 0) }
        }
    }

    fun close() {
        pendingInstaller?.let { pendingInstaller = null; updateManager.installSilently(it) }
        flushListened()
        lyricsJob?.cancel()
        playJob?.cancel()
        downloadJob?.cancel()
        if (audioPeakMeterLazy.isInitialized()) audioPeakMeterLazy.value.close()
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

    fun ensureLyricsLoaded() {
        val snapshot = _state.value
        val track = snapshot.currentTrack ?: return
        if (snapshot.lyrics !is Lyrics.None || snapshot.lyricsLoading) return
        lyricsJob?.cancel()
        _state.update { it.copy(lyrics = Lyrics.None(), lyricsLoading = true) }
        lyricsJob = scope.launch { loadLyrics(track) }
    }
    fun retryLyrics() {
        val track = _state.value.currentTrack ?: return
        lyricsJob?.cancel()
        _state.update { it.copy(lyrics = Lyrics.None(), lyricsLoading = true, errorMessage = null) }
        lyricsJob = scope.launch { loadLyrics(track) }
    }

    private suspend fun findLrclib(query: LyricsQuery): Found? = withContext(Dispatchers.IO) {
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        fun request(url: String): String? = runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "MN Sonara/${DesktopBuildInfo.version} (Windows)")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        }.getOrNull()
        fun parse(body: String?): Found? {
            if (body.isNullOrBlank()) return null
            val obj = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
            if (obj["instrumental"]?.jsonPrimitive?.booleanOrNull == true) return null
            val synced = (obj["syncedLyrics"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            if (synced != null) return Found(synced, true)
            val plain = (obj["plainLyrics"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            return plain?.let { Found(it, false) }
        }

        val seconds = query.durationMs?.div(1000)?.takeIf { it > 0 }
        val exact = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", query.title)
            .addQueryParameter("artist_name", query.artist)
            .apply {
                query.album?.takeIf { it.isNotBlank() }?.let { addQueryParameter("album_name", it) }
                seconds?.let { addQueryParameter("duration", it.toString()) }
            }
            .build()
        parse(request(exact.toString()))?.let { return@withContext it }

        val search = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", query.title)
            .addQueryParameter("artist_name", query.artist)
            .build()
        val rows = request(search.toString())?.let {
            runCatching { json.parseToJsonElement(it) as? JsonArray }.getOrNull()
        } ?: return@withContext null
        val candidates = rows.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val duration = (obj["duration"] as? JsonPrimitive)?.doubleOrNull
            if (seconds != null && duration != null && kotlin.math.abs(duration - seconds.toDouble()) > 5.0) {
                null
            } else {
                val synced = (obj["syncedLyrics"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val plain = (obj["plainLyrics"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                if (synced.isBlank() && plain.isBlank()) null else obj to (if (synced.isNotBlank()) 1 else 0)
            }
        }.sortedByDescending { it.second }
        candidates.firstNotNullOfOrNull { (obj, _) -> parse(obj.toString()) }
    }
    private suspend fun findLyricsForTrack(track: Track): LyricsLookup? {
        val videoId = track.id.substringAfter(':', track.id)
            .takeIf { track.sourceId == "youtube_music" && it.isNotBlank() }
        val query = LyricsQuery(track.title, track.artist, track.album, track.durationMs, videoId)
        var youtubeMusicFallback: LyricsLookup? = null

        // Prefer track-linked YouTube Music timing, but don't let plain text stop synced lookup.
        if (videoId != null) {
            val ytmLyrics = withTimeoutOrNull(7_000L) {
                runCatching {
                    val next = ytm.catalogProvider.next(videoId)
                    val browseId = next.lyricsBrowseId ?: return@runCatching null
                    ytm.music.lyrics(browseId)?.first
                }.getOrNull()
            }
            if (!ytmLyrics.isNullOrBlank() && !LyricsLanguageMatcher.hasMismatch(query, ytmLyrics)) {
                val candidate = LyricsLookup(ytmLyrics, "YouTube Music", ytmLyrics.contains('['))
                if (candidate.synced) return candidate
                youtubeMusicFallback = candidate
            }
        }

        // Local/downloaded tracks can still be matched by title and artist.
        // Run every available fallback source together, then prefer synced/word-timed answers.
        val lyricHttp = LyricsHttp(httpClient, "MN Sonara/${DesktopBuildInfo.version} (Windows)")
        val providers: List<Pair<String, suspend () -> Found?>> = listOf(
            "BetterLyrics" to { BetterLyrics(lyricHttp).find(query) },
            "LRCLIB" to { findLrclib(query) },
            "LyricsPlus" to { LyricsPlus(lyricHttp).find(query) },
            "SimpMusic" to { SimpMusic(lyricHttp).find(query) },
            "KuGou" to { KuGou(lyricHttp).find(query) },
            "Unison" to { Unison(lyricHttp).find(query) }
        )
        val results = kotlinx.coroutines.coroutineScope {
            providers.map { (source, provider) ->
                async(Dispatchers.IO) {
                    val found = withTimeoutOrNull(7_500L) { runCatching { provider() }.getOrNull() }
                    if (found == null || found.text.isBlank() || LyricsLanguageMatcher.hasMismatch(query, found.text)) null
                    else LyricsLookup(found.text, source, found.synced)
                }
            }.mapNotNull { it.await() }
        }
        val bestProvider = results.maxWithOrNull(
            compareBy<LyricsLookup> { it.synced }
                .thenBy { Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""").containsMatchIn(it.text) }
                .thenBy { it.text.length }
        )
        return when {
            bestProvider?.synced == true -> bestProvider
            youtubeMusicFallback != null -> youtubeMusicFallback
            else -> bestProvider
        }
    }
    private suspend fun loadLyrics(track: Track) {
        updateFor(track) { it.copy(lyricsLoading = true) }
        try {
            val sidecar = track.playbackUri?.let { uri ->
                runCatching { lyricsSidecarForAudio(Path.of(URI(uri))) }.getOrNull()
            }
            if (track.isLocal && sidecar != null && Files.isRegularFile(sidecar)) {
                val text = withContext(Dispatchers.IO) { Files.readString(sidecar, StandardCharsets.UTF_8) }
                if (text.isNotBlank()) {
                    updateFor(track) {
                        it.copy(lyrics = parseLyrics(text, "Downloaded lyrics", track.durationMs), lyricsLoading = false)
                    }
                    return
                }
            }

            val found = findLyricsForTrack(track)
            if (found != null) {
                val lyrics = if (found.synced) parseLyrics(found.text, found.source, track.durationMs)
                else Lyrics.Plain(found.text, found.source)

                updateFor(track) { it.copy(lyrics = lyrics, lyricsLoading = false) }

                // Keep the exact matching text beside downloaded audio for later offline playback.
                val localAudio = if (track.isLocal) {
                    track.playbackUri?.let { runCatching { Path.of(URI(it)) }.getOrNull() }
                } else {
                    _state.value.downloadedCopy(track)?.playbackUri?.let {
                        runCatching { Path.of(URI(it)) }.getOrNull()
                    }
                }
                if (localAudio != null) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            Files.write(lyricsSidecarForAudio(localAudio), found.text.toByteArray(StandardCharsets.UTF_8))
                        }
                    }
                }
            } else {
                updateFor(track) { it.copy(lyrics = Lyrics.None("not found"), lyricsLoading = false) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            updateFor(track) {
                it.copy(
                    lyrics = Lyrics.None("unavailable"),
                    lyricsLoading = false,
                    statusMessage = it.statusMessage ?: error.message
                )
            }
        }
    }
    private fun parseLyrics(raw: String, source: String, durationMs: Long?): Lyrics {
        if (!raw.contains('[')) return Lyrics.Plain(raw, source)
        val (lines, wordLevel) = Lrc.parse(raw, durationMs)
        return if (lines.isEmpty()) Lyrics.Plain(raw, source)
        else Lyrics.Synced(lines, wordLevel, source, raw)
    }

}
