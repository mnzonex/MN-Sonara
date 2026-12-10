package com.mnzonex.sonara.feature.navigation

import android.Manifest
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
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
    val tabStateHolder = rememberSaveableStateHolder()
    val playlists by viewModel.playlists.collectAsState()
    val favoriteTracks by viewModel.favoriteTracks.collectAsState()
    val mostPlayedTracks by viewModel.mostPlayedTracks.collectAsState()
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
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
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

    val topOnlineTrack = remember(mostPlayedTracks) {
        mostPlayedTracks.firstOrNull { !it.isLocal && it.sourceId == YouTubeMusicCatalogProvider.PROVIDER_ID }
    }
    LaunchedEffect(topOnlineTrack?.id, youtubeMusicProvider) {
        val videoId = topOnlineTrack?.playbackUri?.substringAfterLast('/')?.takeIf(String::isNotBlank)
        if (videoId == null) {
            personalRelatedShelf = null
            return@LaunchedEffect
        }
        personalRelatedShelf = null
        try {
            val next = youtubeMusicProvider.next(videoId)
            val relatedId = next.relatedBrowseId
            val relatedSongs = if (relatedId != null) {
                youtubeMusicProvider.related(relatedId)
                    .flatMap { it.items }
                    .filterIsInstance<Song>()
            } else emptyList()
            val songs = (relatedSongs + next.songs)
                .filterNot { it.id == videoId }
                .distinctBy { it.id }
                .take(12)
            if (songs.isNotEmpty()) {
                personalRelatedShelf = Shelf(
                    "Because you listen to ${topOnlineTrack.artist}",
                    songs,
                    "Picked from your listening history"
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Listening-history items remain visible when online recommendations are unavailable.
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
    val context = androidx.compose.ui.platform.LocalContext.current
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
                    } else if (!requestAttemptedThisForeground && !permissionRequestInFlight) {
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
                        onTogglePlayback = viewModel::toggleCurrentPlayback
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
                                        .clickable {
                                            selectedTab = tab
                                            youtubeExplorerOpen = false
                                        }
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
                                    val localSong = item as? Song
                                    if (localSong?.isLocalFile == true) {
                                        val localId = localSong.id.removePrefix(Song.LOCAL_PREFIX)
                                        viewModel.uiState.value.tracks.firstOrNull { it.id == localId }?.let { track ->
                                            viewModel.play(track)
                                            nowPlayingOpen = true
                                        }
                                    } else {
                                        explorerInitialQuery = ""
                                        explorerInitialItem = item
                                        youtubeExplorerOpen = true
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
                                onGoToLibrary = { selectedTab = SonaraTab.LIBRARY }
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
    onTogglePlayback: () -> Unit
) {
    val playback by viewModel.miniPlayerState.collectAsState()
    if (playback.currentTrackId != null) {
        MiniPlayer(
            playback = playback,
            onOpen = onOpen,
            onTogglePlayback = onTogglePlayback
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
    val playback by viewModel.nowPlayingState.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val favoriteTracks by viewModel.favoriteTracks.collectAsState()
    val downloadFlow = remember(playback.currentTrackId) {
        viewModel.observeDownload(playback.currentTrackId.orEmpty())
    }
    val downloadState by downloadFlow.collectAsState(initial = null)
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
            isFavorite = favoriteTracks.any { it.id == playback.currentTrackId },
            downloadState = downloadState,
            onToggleFavorite = viewModel::toggleCurrentFavorite,
            onDownload = viewModel::downloadCurrentTrack,
            onRemoveDownload = { playback.currentTrackId?.let(viewModel::removeDownload) }
        )
    }
}
