package com.mnzonex.sonara.feature.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mnzonex.sonara.core.designsystem.theme.AuroraBackdrop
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
import com.mnzonex.sonara.source.youtube.model.Shelf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

private enum class SonaraTab(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    HOME("Home", Icons.Outlined.Home),
    LIBRARY("Library", Icons.Outlined.FavoriteBorder),
    PLAYLISTS("Playlists", Icons.Outlined.Menu),
    SETTINGS("Settings", Icons.Outlined.Settings)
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
    val savedTrackIds = remember(favoriteTracks) { favoriteTracks.mapTo(mutableSetOf()) { it.id } }

    var homeShelves by remember { mutableStateOf<List<Shelf>>(emptyList()) }
    var explorePage by remember { mutableStateOf<ExplorePage?>(null) }
    var homeLoading by remember { mutableStateOf(true) }
    var homeError by remember { mutableStateOf<String?>(null) }
    var refreshHome by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var categoryShelves by remember { mutableStateOf<List<Shelf>>(emptyList()) }
    var categoryLoading by remember { mutableStateOf(false) }
    var categoryError by remember { mutableStateOf<String?>(null) }
    var refreshCategory by remember { mutableIntStateOf(0) }

    LaunchedEffect(youtubeMusicProvider, refreshHome) {
        homeLoading = true
        homeError = null
        val (homeResult, exploreResult) = coroutineScope {
            val home = async {
                try {
                    // Publish each successful response immediately. The Home feed can render
                    // as soon as either endpoint returns instead of waiting for the slower one.
                    val shelves = youtubeMusicProvider.home(pages = 1)
                    if (shelves.isNotEmpty()) {
                        homeShelves = shelves
                        homeLoading = false
                    }
                    Result.success(shelves)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Result.failure(error)
                }
            }
            val explore = async {
                try {
                    val page = youtubeMusicProvider.explore()
                    explorePage = page
                    if (homeShelves.isEmpty() && page.shelves.isNotEmpty()) homeLoading = false
                    Result.success(page)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Result.failure(error)
                }
            }
            home.await() to explore.await()
        }

        // Keep the last successful sections when a later network refresh fails.

        val hasAnyHomeContent = homeShelves.isNotEmpty() || explorePage?.shelves.orEmpty().isNotEmpty()
        homeError = when {
            !hasAnyHomeContent -> "Check your internet connection and try again."
            homeResult.isFailure || exploreResult.isFailure -> "Some sections couldn't refresh. Showing your last loaded music."
            else -> null
        }
        homeLoading = false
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
            categoryShelves = youtubeMusicProvider.categoryPage(category)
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
            AnimatedVisibility(
                visible = !imeVisible,
                enter = fadeIn(tween(140)) + slideInVertically(tween(180)) { it / 3 },
                exit = fadeOut(tween(100)) + slideOutVertically(tween(120)) { it / 4 }
            ) {
            Column(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                PlaybackMiniPlayerHost(
                    viewModel = viewModel,
                    onOpen = { nowPlayingOpen = true },
                    onTogglePlayback = viewModel::toggleCurrentPlayback
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    shadowElevation = 7.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(5.dp),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SonaraTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val tint = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)
                            Row(
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        selectedTab = tab
                                        youtubeExplorerOpen = false
                                    }
                                    .animateContentSize()
                                    .height(48.dp)
                                    .padding(horizontal = 15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(21.dp),
                                    tint = tint
                                )
                                AnimatedVisibility(
                                    visible = selected,
                                    enter = fadeIn(tween(130)),
                                    exit = fadeOut(tween(90))
                                ) {
                                    Text(
                                        tab.label,
                                        modifier = Modifier.padding(start = 7.dp),
                                        color = tint,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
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
                        youtubeExplorerOpen = false
                        explorerInitialQuery = ""
                        explorerInitialItem = null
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
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        (fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 18 }) togetherWith
                            fadeOut(tween(100))
                    },
                    label = "sonara-tab-transition"
                ) { tab ->
                    tabStateHolder.SaveableStateProvider(tab.name) {
                        when (tab) {
                            SonaraTab.HOME -> YouTubeMusicHomeTab(
                                shelves = if (selectedCategory == null) {
                                    (homeShelves + explorePage?.shelves.orEmpty()).distinctBy { it.title }
                                } else categoryShelves,
                                shortcuts = explorePage?.shortcuts.orEmpty(),
                                isLoading = if (selectedCategory == null) homeLoading else categoryLoading,
                                error = if (selectedCategory == null) homeError else categoryError,
                                selectedCategory = selectedCategory,
                                onSearch = { query ->
                                    explorerInitialItem = null
                                    explorerInitialQuery = query
                                    youtubeExplorerOpen = true
                                },
                                onOpenItem = { item ->
                                    explorerInitialQuery = ""
                                    explorerInitialItem = item
                                    youtubeExplorerOpen = true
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
    }

    AnimatedVisibility(
        visible = nowPlayingOpen,
        enter = fadeIn(tween(220)) +
            slideInVertically(tween(340)) { it / 7 } +
            scaleIn(
                initialScale = 0.94f,
                animationSpec = tween(340),
                transformOrigin = TransformOrigin(0.5f, 0.94f)
            ),
        exit = fadeOut(tween(130)) +
            slideOutVertically(tween(190)) { it / 6 } +
            scaleOut(
                targetScale = 0.97f,
                animationSpec = tween(190),
                transformOrigin = TransformOrigin(0.5f, 0.94f)
            )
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
            onPlayYouTubeQueue = onPlayYouTubeQueue
        )
    }
}
