package com.mnzonex.sonara.feature.navigation

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.Manifest
import android.app.Activity
import android.os.SystemClock
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Build
import java.net.SocketTimeoutException
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.mnzonex.sonara.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mnzonex.sonara.core.designsystem.theme.AuroraBackdrop
import com.mnzonex.sonara.core.designsystem.theme.SonaraGlyph
import com.mnzonex.sonara.core.designsystem.theme.SonaraGradients
import com.mnzonex.sonara.feature.home.HomeViewModel
import com.mnzonex.sonara.feature.home.LibraryScreen
import com.mnzonex.sonara.feature.home.MiniPlayer
import com.mnzonex.sonara.feature.home.YouTubeMusicHomeTab
import com.mnzonex.sonara.feature.player.NowPlayingScreen
import com.mnzonex.sonara.feature.player.lyrics.LyricsRepository
import com.mnzonex.sonara.feature.playlists.PlaylistsTab
import com.mnzonex.sonara.feature.search.YouTubeMusicExplorer
import com.mnzonex.sonara.feature.settings.SettingsTab
import com.mnzonex.sonara.source.youtube.YouTubeMusicCatalogProvider
import com.mnzonex.sonara.source.youtube.model.Category
import com.mnzonex.sonara.source.youtube.model.ExplorePage
import com.mnzonex.sonara.source.youtube.model.MusicItem
import com.mnzonex.sonara.source.youtube.model.Song
import com.mnzonex.sonara.source.youtube.model.ArtistRef
import com.mnzonex.sonara.source.youtube.model.Shelf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay

private enum class SonaraTab(
    val label: String,
    val icon: Int
) {
    HOME("Home", R.drawable.ph_house_simple),
    LIBRARY("Library", R.drawable.ph_music_note),
    PLAYLISTS("Playlists", R.drawable.ph_playlist),
    SETTINGS("Settings", R.drawable.ph_gear_six)
}

@Composable
fun SonaraAppShell(
    viewModel: HomeViewModel,
    youtubeMusicProvider: YouTubeMusicCatalogProvider,
    lyricsRepository: LyricsRepository,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    var selectedTab by remember { mutableStateOf(SonaraTab.HOME) }
    var nowPlayingOpen by remember { mutableStateOf(false) }
    var youtubeExplorerOpen by remember { mutableStateOf(false) }
    var explorerInitialQuery by remember { mutableStateOf("") }
    var explorerInitialItem by remember { mutableStateOf<MusicItem?>(null) }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    val tabBackStack = remember {
        mutableStateListOf<Pair<SonaraTab, Category?>>(SonaraTab.HOME to null)
    }
    var lastRootBackPressedAt by remember { mutableStateOf(0L) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? Activity
    val tabStateHolder = rememberSaveableStateHolder()

    fun openTab(tab: SonaraTab) {
        if (selectedTab != tab || selectedCategory != null) {
            tabBackStack.add(selectedTab to selectedCategory)
            selectedTab = tab
        }
        selectedCategory = null
        youtubeExplorerOpen = false
        lastRootBackPressedAt = 0L
    }

    BackHandler(enabled = !nowPlayingOpen && !youtubeExplorerOpen) {
        when {
            selectedCategory != null -> selectedCategory = null
            tabBackStack.size > 1 -> {
                val previous = tabBackStack.removeAt(tabBackStack.lastIndex)
                selectedTab = previous.first
                selectedCategory = previous.second
                lastRootBackPressedAt = 0L
            }
            else -> {
                val now = SystemClock.elapsedRealtime()
                if (lastRootBackPressedAt != 0L && now - lastRootBackPressedAt <= 2_000L) {
                    activity?.finish()
                } else {
                    lastRootBackPressedAt = now
                    Toast.makeText(context, "Back again to exit", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(lastRootBackPressedAt) {
        val pressedAt = lastRootBackPressedAt
        if (pressedAt != 0L) {
            delay(2_000L)
            if (lastRootBackPressedAt == pressedAt) lastRootBackPressedAt = 0L
        }
    }
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val favoriteTracks by viewModel.favoriteTracks.collectAsStateWithLifecycle()
    val mostPlayedTracks by viewModel.mostPlayedTracks.collectAsStateWithLifecycle()
    val savedTrackIds = remember(favoriteTracks) { favoriteTracks.mapTo(mutableSetOf()) { it.id } }

    var homeShelves by remember { mutableStateOf<List<Shelf>>(emptyList()) }
    var homeContinuationToken by remember { mutableStateOf<String?>(null) }
    var homeLoading by remember { mutableStateOf(true) }
    var homeLoadingMore by remember { mutableStateOf(false) }
    var requestMoreHome by remember { mutableIntStateOf(0) }
    var homeError by remember { mutableStateOf<String?>(null) }
    var refreshHome by remember { mutableIntStateOf(0) }
    var explorePage by remember { mutableStateOf<ExplorePage?>(null) }
    var personalRelatedShelf by remember { mutableStateOf<Shelf?>(null) }
    var categoryShelves by remember { mutableStateOf<List<Shelf>>(emptyList()) }
    var categoryLoading by remember { mutableStateOf(false) }
    var categoryError by remember { mutableStateOf<String?>(null) }
    var refreshCategory by remember { mutableIntStateOf(0) }

    val heavyRotationShelf = remember(mostPlayedTracks) {
        val songs = mostPlayedTracks.take(12).map { track ->
            val videoId = track.playbackUri?.substringAfterLast('/')?.takeIf(String::isNotBlank)
            Song(
                id = if (track.isLocal) Song.LOCAL_PREFIX + track.id else videoId ?: track.id,
                title = track.title,
                artists = track.artist.takeIf(String::isNotBlank)?.let { listOf(ArtistRef(it)) }.orEmpty(),
                durationMs = track.durationMs,
                thumbnail = track.artworkUri,
                localUri = track.playbackUri.takeIf { track.isLocal }
            )
        }
        songs.takeIf { it.isNotEmpty() }?.let {
            Shelf("Your heavy rotation", it, "Based on what you listen to")
        }
    }

    val dominantListeningGenre = remember(mostPlayedTracks) {
        val weightedGenres = mostPlayedTracks.mapNotNull { track ->
            track.genre
                ?.substringBefore(';')
                ?.substringBefore(',')
                ?.trim()
                ?.takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                ?.let { genre -> genre to track.playCount.coerceAtLeast(1) }
        }
        weightedGenres
            .groupBy { (genre, _) -> genre.lowercase() }
            .maxByOrNull { (_, entries) -> entries.sumOf { it.second } }
            ?.value
            ?.firstOrNull()
            ?.first
            ?.replaceFirstChar { it.uppercase() }
    }
    val topOnlineTrack = remember(mostPlayedTracks) {
        mostPlayedTracks.firstOrNull { !it.isLocal && it.sourceId == YouTubeMusicCatalogProvider.PROVIDER_ID }
    }
    val mostPlayedArtist = remember(mostPlayedTracks) {
        mostPlayedTracks.firstOrNull {
            it.artist.isNotBlank() && !it.artist.equals("Unknown artist", ignoreCase = true)
        }?.artist?.substringBefore(',')?.trim()
    }
    LaunchedEffect(dominantListeningGenre, topOnlineTrack?.id, mostPlayedArtist, youtubeMusicProvider) {
        personalRelatedShelf = null
        if (mostPlayedTracks.isEmpty()) return@LaunchedEffect

        try {
            val alreadyHeardVideoIds = mostPlayedTracks
                .asSequence()
                .filterNot { it.isLocal }
                .mapNotNull { it.playbackUri?.substringAfterLast('/')?.takeIf(String::isNotBlank) }
                .toSet()
            val alreadyHeardTitles = mostPlayedTracks
                .mapTo(mutableSetOf()) { it.title.trim().lowercase() }

            fun freshRecommendations(candidates: List<Song>): List<Song> = candidates
                .filterNot { it.id in alreadyHeardVideoIds || it.title.trim().lowercase() in alreadyHeardTitles }
                .distinctBy { it.id }
                .take(12)

            var recommendationTitle: String? = null
            var recommendationSubtitle = "Picked from your listening history"
            var recommendationSongs = emptyList<Song>()

            // Prefer the genre with the highest total play count. This also works when
            // the most-played tracks are local files without a YouTube Music video ID.
            val genre = dominantListeningGenre
            if (!genre.isNullOrBlank()) {
                val page = withTimeoutOrNull(12_000L) {
                    youtubeMusicProvider.searchPage(
                        "$genre music",
                        com.mnzonex.sonara.source.youtube.model.SearchFilter.Songs
                    )
                }
                val candidates = page?.let { search ->
                    buildList {
                        (search.top as? Song)?.let(::add)
                        search.shelves.forEach { shelf -> shelf.items.filterIsInstanceTo(this) }
                    }
                }.orEmpty()
                recommendationSongs = freshRecommendations(candidates)
                if (recommendationSongs.isNotEmpty()) {
                    recommendationTitle = "More $genre for you"
                    recommendationSubtitle = "Similar sounds based on what you play most"
                }
            }

            // If genre tags are missing, use YouTube Music's radio/related results for
            // the most-played online song, then fall back to the artist in local history.
            if (recommendationSongs.isEmpty() && topOnlineTrack != null) {
                val videoId = topOnlineTrack.playbackUri
                    ?.substringAfterLast('/')
                    ?.takeIf(String::isNotBlank)
                if (videoId != null) {
                    val next = withTimeoutOrNull(12_000L) { youtubeMusicProvider.next(videoId) }
                    val relatedId = next?.relatedBrowseId
                    val relatedSongs = if (relatedId != null) {
                        withTimeoutOrNull(12_000L) {
                            youtubeMusicProvider.related(relatedId)
                                .flatMap { it.items }
                                .filterIsInstance<Song>()
                        }.orEmpty()
                    } else emptyList()
                    recommendationSongs = freshRecommendations(relatedSongs + next?.songs.orEmpty())
                    if (recommendationSongs.isNotEmpty()) {
                        recommendationTitle = "Because you listen to " + topOnlineTrack.artist
                    }
                }
            }

            if (recommendationSongs.isEmpty() && !mostPlayedArtist.isNullOrBlank()) {
                val page = withTimeoutOrNull(12_000L) {
                    youtubeMusicProvider.searchPage(
                        "$mostPlayedArtist songs",
                        com.mnzonex.sonara.source.youtube.model.SearchFilter.Songs
                    )
                }
                val candidates = page?.let { search ->
                    buildList {
                        (search.top as? Song)?.let(::add)
                        search.shelves.forEach { shelf -> shelf.items.filterIsInstanceTo(this) }
                    }
                }.orEmpty()
                recommendationSongs = freshRecommendations(candidates)
                if (recommendationSongs.isNotEmpty()) {
                    recommendationTitle = "More from " + mostPlayedArtist
                    recommendationSubtitle = "Based on your most-played artists"
                }
            }

            if (recommendationSongs.isNotEmpty() && recommendationTitle != null) {
                personalRelatedShelf = Shelf(
                    recommendationTitle,
                    recommendationSongs,
                    recommendationSubtitle
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // The most-played shelf remains available when online recommendations are unavailable.
        }
    }

    LaunchedEffect(youtubeMusicProvider, refreshHome) {
        homeLoading = true
        homeError = null
        val (homeResult, exploreResult) = coroutineScope {
            val home = async {
                try {
                    // Publish each successful response immediately. The Home feed can render
                    // as soon as either endpoint returns instead of waiting for the slower one.
                    val page = withTimeoutOrNull(8_000L) {
                        youtubeMusicProvider.homePage()
                    } ?: throw SocketTimeoutException("Home request timed out")
                    homeShelves = page.shelves
                    homeContinuationToken = page.continuationToken
                    android.util.Log.d(
                        "SonaraHome",
                        "Home page loaded: shelves=${page.shelves.size}, continuation=${!page.continuationToken.isNullOrBlank()}"
                    )
                    if (page.shelves.isNotEmpty()) homeLoading = false
                    Result.success(page.shelves)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    android.util.Log.w(
                        "SonaraHome",
                        "Home page request failed: ${error.javaClass.simpleName}: ${error.message}",
                        error
                    )
                    Result.failure(error)
                }
            }
            val explore = async {
                try {
                    val page = withTimeoutOrNull(8_000L) {
                        youtubeMusicProvider.explore()
                    } ?: throw SocketTimeoutException("Explore request timed out")
                    explorePage = page
                    android.util.Log.d(
                        "SonaraHome",
                        "Explore page loaded: shelves=${page.shelves.size}, shortcuts=${page.shortcuts.size}"
                    )
                    if (homeShelves.isEmpty() && page.shelves.isNotEmpty()) homeLoading = false
                    Result.success(page)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    android.util.Log.w(
                        "SonaraHome",
                        "Explore request failed: ${error.javaClass.simpleName}: ${error.message}",
                        error
                    )
                    Result.failure(error)
                }
            }
            home.await() to explore.await()
        }

        // Keep the last successful sections when a later network refresh fails.

        val hasAnyHomeContent = homeShelves.isNotEmpty() || explorePage?.shelves.orEmpty().isNotEmpty()
        android.util.Log.d(
            "SonaraHome",
            "Home refresh complete: homeSuccess=${homeResult.isSuccess}, exploreSuccess=${exploreResult.isSuccess}, totalShelves=${homeShelves.size + explorePage?.shelves.orEmpty().size}, continuation=${!homeContinuationToken.isNullOrBlank()}"
        )
        homeError = if (hasAnyHomeContent) {
            // Partial online failure is non-blocking: keep usable shelves visible without a
            // warning banner above the music. Show an actionable error only when nothing loaded.
            null
        } else {
            "Online music could not load. Check your connection, or listen to music already on your device from Library."
        }
        homeLoading = false
    }

    LaunchedEffect(youtubeMusicProvider, requestMoreHome) {
        if (requestMoreHome == 0) return@LaunchedEffect
        val token = homeContinuationToken ?: return@LaunchedEffect
        if (homeLoadingMore) return@LaunchedEffect
        homeLoadingMore = true
        try {
            val page = withTimeoutOrNull(8_000L) {
                youtubeMusicProvider.homePage(token)
            } ?: throw SocketTimeoutException("More music timed out")
            android.util.Log.d(
                "SonaraHome",
                "Continuation loaded: shelves=${page.shelves.size}, continuation=${!page.continuationToken.isNullOrBlank()}"
            )
            homeShelves = (homeShelves + page.shelves)
                .distinctBy { it.title + (it.subtitle ?: "") }
            homeContinuationToken = page.continuationToken
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.w(
                "SonaraHome",
                "Home continuation failed: ${error.javaClass.simpleName}: ${error.message}",
                error
            )
            homeError = "More music couldn't load. Scroll again to retry."
        } finally {
            homeLoadingMore = false
        }
    }

    LaunchedEffect(selectedCategory, youtubeMusicProvider, refreshCategory) {
        val category = selectedCategory
        if (category == null) {
            categoryShelves = emptyList()
            categoryError = null
            categoryLoading = false
            return@LaunchedEffect
        }
        categoryLoading = true
        categoryError = null
        categoryShelves = emptyList()
        try {
            categoryShelves = withTimeoutOrNull(10_000L) {
                youtubeMusicProvider.categoryPage(category)
            } ?: throw SocketTimeoutException("Category request timed out")
            if (categoryShelves.isEmpty()) categoryError = "Nothing is available in this section right now."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            categoryError = "This section could not be opened. Check your connection and try again."
        } finally {
            categoryLoading = false
        }
    }

    // Audio permission and MediaStore observation live at app level, not inside Library.
    // This keeps the local library updating while the user is on Home, Playlists or Settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    var requestAttemptedThisForeground by remember { mutableStateOf(false) }
    var foregroundAccessHandled by remember { mutableStateOf(false) }
    var permissionRequestInFlight by remember { mutableStateOf(false) }
    val initialPermissionPromptHandled = remember(context) {
        context.getSharedPreferences("sonara_onboarding", android.content.Context.MODE_PRIVATE)
            .getBoolean("permissions_prompted", false)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRequestInFlight = false
        if (granted) {
            if (!foregroundAccessHandled) {
                foregroundAccessHandled = true
                viewModel.onAppForegroundedWithAudioAccess()
            }
        } else {
            viewModel.onAudioAccessDenied()
        }
    }

    DisposableEffect(lifecycleOwner, audioPermission) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val hasPermission = context.checkSelfPermission(audioPermission) ==
                        PackageManager.PERMISSION_GRANTED
                    if (hasPermission) {
                        if (!foregroundAccessHandled && !permissionRequestInFlight) {
                            foregroundAccessHandled = true
                            viewModel.onAppForegroundedWithAudioAccess()
                        }
                    } else if (
                        !initialPermissionPromptHandled &&
                        !requestAttemptedThisForeground &&
                        !permissionRequestInFlight
                    ) {
                        requestAttemptedThisForeground = true
                        permissionRequestInFlight = true
                        viewModel.onAudioAccessDenied()
                        permissionLauncher.launch(audioPermission)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    requestAttemptedThisForeground = false
                    foregroundAccessHandled = false
                    permissionRequestInFlight = false
                    viewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onAppBackgrounded()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackdrop()
        Scaffold(
        modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding(),
        containerColor = Color.Transparent,
        bottomBar = {
            val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            if (!imeVisible) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(7.dp)
                ) {
                    PlaybackMiniPlayerHost(
                        viewModel = viewModel,
                        onOpen = { nowPlayingOpen = true },
                        onTogglePlayback = viewModel::toggleCurrentPlayback,
                        onDismiss = viewModel::clearPlaybackQueue
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.88f)),
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 5.dp),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SonaraTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                val tint = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { openTab(tab) }
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(32.dp)
                                            .clip(CircleShape)
                                            .then(if (selected) Modifier.background(SonaraGradients.Brand) else Modifier.background(Color.Transparent)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SonaraGlyph(
                                            kind = when (tab) {
                                                SonaraTab.HOME -> "home"
                                                SonaraTab.LIBRARY -> "library"
                                                SonaraTab.PLAYLISTS -> "playlist"
                                                SonaraTab.SETTINGS -> "settings"
                                            },
                                            tint = if (selected) Color.White else tint,
                                            size = 20.dp,
                                            filled = selected
                                        )
                                    }
                                    Text(
                                        tab.label,
                                        color = tint,
                                        fontSize = 9.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopStart
        ) {
            if (youtubeExplorerOpen) {
                YouTubeMusicExplorer(
                    provider = youtubeMusicProvider,
                    onDismiss = {
                        youtubeExplorerOpen = false
                        explorerInitialQuery = ""
                        explorerInitialItem = null
                    },
                    onPlayTracks = { songs, selectedIndex ->
                        viewModel.playExternalQueue(
                            youtubeMusicProvider.toTracks(songs),
                            selectedIndex
                        )
                        nowPlayingOpen = true
                    },
                    initialQuery = explorerInitialQuery,
                    initialItem = explorerInitialItem,
                    playlists = playlists,
                    savedTrackIds = savedTrackIds,
                    onToggleSaved = { song ->
                        viewModel.toggleFavorite(youtubeMusicProvider.mapSong(song))
                    },
                    onAddToPlaylist = { song, playlistId ->
                        viewModel.addToPlaylist(playlistId, youtubeMusicProvider.mapSong(song))
                    },
                    onCreatePlaylist = { name, song ->
                        viewModel.createPlaylist(name) { playlistId ->
                            viewModel.addToPlaylist(playlistId, youtubeMusicProvider.mapSong(song))
                        }
                    },
                )
            } else {
                tabStateHolder.SaveableStateProvider(selectedTab.name) {
                    when (selectedTab) {
                            SonaraTab.HOME -> YouTubeMusicHomeTab(
                                shelves = if (selectedCategory == null) {
                                    (listOfNotNull(heavyRotationShelf, personalRelatedShelf) +
                                        homeShelves + explorePage?.shelves.orEmpty())
                                        .distinctBy { it.title }
                                } else categoryShelves,
                                shortcuts = explorePage?.shortcuts.orEmpty(),
                                isLoading = if (selectedCategory == null) homeLoading else categoryLoading,
                                isLoadingMore = homeLoadingMore,
                                hasMore = selectedCategory == null && !homeContinuationToken.isNullOrBlank(),
                                onLoadMore = {
                                    if (!homeLoadingMore && !homeContinuationToken.isNullOrBlank()) requestMoreHome++
                                },
                                error = if (selectedCategory == null) homeError else categoryError,
                                selectedCategory = selectedCategory,
                                onSearch = { query ->
                                    explorerInitialItem = null
                                    explorerInitialQuery = query
                                    youtubeExplorerOpen = true
                                },
                                onOpenItem = { item ->
                                    when (item) {
                                        is Song -> {
                                            if (item.isLocalFile) {
                                                val localId = item.id.removePrefix(Song.LOCAL_PREFIX)
                                                viewModel.uiState.value.tracks.firstOrNull { it.id == localId }?.let { track ->
                                                    viewModel.play(track)
                                                    nowPlayingOpen = true
                                                }
                                            } else {
                                                // Song cards should start playback directly; only albums,
                                                // artists and playlists open catalogue detail pages.
                                                viewModel.playExternalQueue(
                                                    youtubeMusicProvider.toTracks(listOf(item)),
                                                    0
                                                )
                                                nowPlayingOpen = true
                                            }
                                        }
                                        else -> {
                                            explorerInitialQuery = ""
                                            explorerInitialItem = item
                                            youtubeExplorerOpen = true
                                        }
                                    }
                                },
                                onOpenCategory = { selectedCategory = it },
                                onBackFromCategory = { selectedCategory = null },
                                onRetry = {
                                    if (selectedCategory == null) refreshHome++ else refreshCategory++
                                }
                            )

                            SonaraTab.LIBRARY -> LibraryScreen(
                                viewModel = viewModel,
                                onOpenNowPlaying = { nowPlayingOpen = true }
                            )

                            SonaraTab.PLAYLISTS -> PlaylistsTab(
                                viewModel = viewModel,
                                onOpenNowPlaying = { nowPlayingOpen = true },
                                onGoToLibrary = { openTab(SonaraTab.LIBRARY) }
                            )

                            SonaraTab.SETTINGS -> SettingsTab(
                                viewModel = viewModel,
                                darkTheme = darkTheme,
                                onDarkThemeChange = onDarkThemeChange
                            )
                        }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = nowPlayingOpen,
        enter = slideInVertically(
            animationSpec = tween(260),
            initialOffsetY = { fullHeight -> fullHeight }
        ) + fadeIn(tween(220)),
        exit = slideOutVertically(
            animationSpec = tween(220),
            targetOffsetY = { fullHeight -> fullHeight }
        ) + fadeOut(tween(180))
    ) {
        NowPlayingHost(
            viewModel = viewModel,
            youtubeMusicProvider = youtubeMusicProvider,
            lyricsRepository = lyricsRepository,
            onDismiss = { nowPlayingOpen = false },
            onPlayYouTubeQueue = { songs, index ->
                viewModel.playExternalQueue(youtubeMusicProvider.toTracks(songs), index)
            }
        )
    }
    }

}

@Composable
private fun PlaybackMiniPlayerHost(
    viewModel: HomeViewModel,
    onOpen: () -> Unit,
    onTogglePlayback: () -> Unit,
    onDismiss: () -> Unit
) {
    val playback by viewModel.miniPlayerState.collectAsStateWithLifecycle()
    if (playback.currentTrackId != null) {
        MiniPlayer(
            playback = playback,
            onOpen = onOpen,
            onTogglePlayback = onTogglePlayback,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun NowPlayingHost(
    viewModel: HomeViewModel,
    youtubeMusicProvider: YouTubeMusicCatalogProvider,
    lyricsRepository: LyricsRepository,
    onDismiss: () -> Unit,
    onPlayYouTubeQueue: (songs: List<com.mnzonex.sonara.source.youtube.model.Song>, index: Int) -> Unit
) {
    val playback by viewModel.nowPlayingState.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val favoriteTracks by viewModel.favoriteTracks.collectAsStateWithLifecycle()
    val favoriteTrackIds = remember(favoriteTracks) {
        favoriteTracks.mapTo(HashSet(favoriteTracks.size)) { it.id }
    }
    val queueTracks by viewModel.activeQueueTracks.collectAsStateWithLifecycle()
    val downloadFlow = remember(playback.currentTrackId) {
        viewModel.observeDownload(playback.currentTrackId.orEmpty())
    }
    val downloadState by downloadFlow.collectAsStateWithLifecycle(initialValue = null)
    if (playback.currentTrackId != null) {
        NowPlayingScreen(
            playback = playback,
            progressState = viewModel.playbackProgressState,
            lyricsRepository = lyricsRepository,
            onDismiss = onDismiss,
            onTogglePlayback = viewModel::toggleCurrentPlayback,
            onPrevious = viewModel::skipToPrevious,
            onNext = viewModel::skipToNext,
            onSeekTo = viewModel::seekTo,
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeatMode = viewModel::cycleRepeatMode,
            youtubeMusicProvider = youtubeMusicProvider,
            playlists = playlists,
            onSaveToPlaylist = { playlistId, track ->
                viewModel.addToPlaylist(playlistId, track)
            },
            onCreatePlaylist = { name, track ->
                viewModel.createPlaylist(name) { id ->
                    viewModel.addToPlaylist(id, track)
                }
            },
            onPlayYouTubeQueue = onPlayYouTubeQueue,
            queueTracks = queueTracks,
            onPlayQueueTracks = viewModel::playQueueTracks,
            isFavorite = playback.currentTrackId in favoriteTrackIds,
            downloadState = downloadState,
            onToggleFavorite = viewModel::toggleCurrentFavorite,
            onDownload = viewModel::downloadCurrentTrack,
            onRemoveDownload = { playback.currentTrackId?.let(viewModel::removeDownload) }
        )
    }
}
