package com.mnzonex.sonara.desktop

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.material3.Icon
import androidx.compose.material3.SuggestionChip
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.EventQueue
import java.awt.Frame
import java.nio.file.Path
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.feature.player.lyrics.Lrc
import com.mnzonex.sonara.feature.player.lyrics.Lyrics
import java.net.URI
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Canvas = Color(0xFF07060E)
private val Panel = Color(0xFF13112A)
private val PanelRaised = Color(0xFF1E1B38)
private val Accent = Color(0xFF8B5CF6)
private val AccentBright = Color(0xFFB794FF)
private val Fuchsia = Color(0xFFEC4899)
private val Pink = Color(0xFFFF7EB6)
private val Cyan = Color(0xFF5EEAD4)
private val Muted = Color(0xFFABA6C8)
private val MainText = Color(0xFFF7F5FF)
private val BorderTone = Color(0xFF2B2750)

private object Typing { var on = false }

private enum class DesktopPlayerPanel(val label: String, val glyph: String) {
    UP_NEXT("Up Next", "queue"),
    LYRICS("Lyrics", "lyrics"),
    MIXER("Mixer", "sound")
}

fun main() {
    val localData = Path.of(
        System.getenv("LOCALAPPDATA").takeUnless { it.isNullOrBlank() } ?: System.getProperty("user.home"),
        "MN Sonara"
    )
    val instance = DesktopSingleInstance.acquire(localData) ?: return

    application {
        val model = remember { DesktopAppModel() }
        val windowState = rememberWindowState(width = 1480.dp, height = 920.dp, placement = WindowPlacement.Maximized)
        var windowVisible by remember { mutableStateOf(true) }

        val showWindow: () -> Unit = {
            EventQueue.invokeLater {
                windowVisible = true
                windowState.isMinimized = false
                Frame.getFrames()
                    .firstOrNull { it.title == "MN Sonara" }
                    ?.let { frame ->
                        frame.toFront()
                        frame.requestFocus()
                    }
            }
        }
        val tray = remember(model) {
            DesktopSystemTray(model, showWindow) {
                EventQueue.invokeLater {
                    model.close()
                    instance.close()
                    exitApplication()
                }
            }
        }

        LaunchedEffect(model) { listenForMediaKeys(model) }

        DisposableEffect(instance, tray) {
            instance.setActivationHandler(showWindow)
            onDispose {
                tray.close()
                model.close()
                instance.close()
            }
        }

        var miniOpen by remember { mutableStateOf(false) }
        if (miniOpen && !windowVisible) MiniPlayerWindow(model, onOpen = { miniOpen = false; windowVisible = true }, onHide = { miniOpen = false })
        Window(
            visible = windowVisible,
            onCloseRequest = {
                if (tray.install()) {
                    windowVisible = false
                    miniOpen = MiniPref.enabled
                } else {
                    // Do not hide the only window when Windows cannot create a tray icon.
                    EventQueue.invokeLater {
                        javax.swing.JOptionPane.showMessageDialog(
                            Frame.getFrames().firstOrNull { it.title == "MN Sonara" },
                            "Windows system tray is unavailable. MN Sonara will stay open.",
                            "MN Sonara",
                            javax.swing.JOptionPane.INFORMATION_MESSAGE
                        )
                    }
                }
            },
            title = "MN Sonara",
            icon = androidx.compose.ui.res.painterResource("branding/sonara.png"),
            state = windowState,
            resizable = true,
            onPreviewKeyEvent = { e ->
                if (Typing.on || e.type != KeyEventType.KeyDown) false else when (e.key) {
                    Key.Spacebar -> { model.togglePlayback(); true }
                    Key.DirectionRight -> { model.next(); true }
                    Key.DirectionLeft -> { model.previous(); true }
                    Key.DirectionUp -> { model.setVolume(model.state.value.volume + 0.05f); true }
                    Key.DirectionDown -> { model.setVolume(model.state.value.volume - 0.05f); true }
                    else -> false
                }
            }
        ) {
            if (windowVisible) SonaraDesktopApp(model)
        }
    }
}

@Composable
fun SonaraDesktopApp(model: DesktopAppModel) {
    val state by model.state.collectAsState()
    val mainScrollState = rememberScrollState()
    val mainListState = rememberLazyListState()
    val playerScrollState = rememberScrollState()
    val playerListState = rememberLazyListState()
    val scrollScope = rememberCoroutineScope()
    var showCreatePlaylist by rememberSaveable { mutableStateOf(false) }
    var newPlaylistName by rememberSaveable { mutableStateOf("") }
    var showSidebar by rememberSaveable { mutableStateOf(true) }
    var showPlayer by remember { mutableStateOf(false) }
    var showAdvancedMixer by rememberSaveable { mutableStateOf(false) }
    var returnToPlayerAfterMixer by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.openPlayerRequest) { if (state.openPlayerRequest > 0) showPlayer = true }

    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AccentBright,
            onPrimary = Color(0xFF1B0A36),
            secondary = Pink,
            onSecondary = Color(0xFF3A0E25),
            tertiary = Cyan,
            background = Canvas,
            surface = Panel,
            surfaceVariant = PanelRaised,
            onSurface = MainText,
            onBackground = MainText,
            outline = Color(0xFF433E6E),
            outlineVariant = BorderTone,
            error = Color(0xFFFF8B9B)
        )
    ) {
        Surface(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press && Typing.on) focus.clearFocus()
                }
            }
        }, color = Canvas) {
            if (showAdvancedMixer) {
                // Dedicated sound workspace: no page navigation or bottom player strip.
                AdvancedMixerWorkspace(
                    state = state,
                    model = model,
                    onBack = { showAdvancedMixer = false; if (returnToPlayerAfterMixer) showPlayer = true; returnToPlayerAfterMixer = false },
                    onDone = { showAdvancedMixer = false; if (returnToPlayerAfterMixer) showPlayer = true; returnToPlayerAfterMixer = false }
                )
            } else {
                Row(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF140D25), Canvas, Color(0xFF0B1A23))
                            )
                        )
                ) {
                    if (!showSidebar) IconButton(onClick = { showSidebar = true }) {
                        SonaraGlyph("menu", MainText, 18.dp)
                    }
                    if (showSidebar) Sidebar(
                        selected = state.page,
                        onSelect = model::navigate,
                        onHide = { showSidebar = false },
                        modifier = Modifier.width(236.dp).fillMaxHeight()
                    )

                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        TopBar(
                            page = state.page,
                            query = state.searchQuery,
                            onQueryChange = model::updateSearchQuery,
                            onSearch = { focus.clearFocus(); model.search() },
                            onOpenSearch = { model.navigate(DesktopPage.Search) },
                            onCreatePlaylist = { showCreatePlaylist = true }
                        )

                        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        // The side player shrinks with the window and slides away when there is no room.
                        val panelWidth = (maxWidth * 0.36f).coerceIn(280.dp, 620.dp)
                        val showPanel = maxWidth >= 780.dp
                        Row(
                            Modifier.fillMaxSize().padding(start = 20.dp, end = 18.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                MainContent(
                                    state = state,
                                    model = model,
                                    onCreatePlaylist = { showCreatePlaylist = true },
                                    scrollState = mainScrollState,
                                    listState = mainListState
                                )
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                showPanel,
                                enter = androidx.compose.animation.expandHorizontally() + androidx.compose.animation.fadeIn(),
                                exit = androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.fadeOut()
                            ) { NowPlayingPanel(
                                state = state,
                                model = model,
                                modifier = Modifier.width(panelWidth).fillMaxHeight(),
                                scrollState = playerScrollState,
                                listState = playerListState,
                                onOpenAdvancedMixer = { returnToPlayerAfterMixer = false; showAdvancedMixer = true }
                            ) }
                        }
                        }
                        Box(Modifier.clickable(enabled = state.currentTrack != null) { showPlayer = true }) {
                            PlayerBar(state = state, model = model)
                        }
                    }
                }
            }

            if (showPlayer) PlayerScreen(state, model, onAdvancedMixer = { returnToPlayerAfterMixer = true; showPlayer = false; showAdvancedMixer = true }) { showPlayer = false }

            NotificationHost(state, model)

        }

        if (showCreatePlaylist) {
            AlertDialog(
                onDismissRequest = { showCreatePlaylist = false },
                containerColor = PanelRaised,
                title = { Text("Create playlist", color = MainText) },
                text = {
                    DisposableEffect(Unit) { onDispose { Typing.on = false } }
                    OutlinedTextField(
                        modifier = Modifier.onFocusChanged { Typing.on = it.isFocused },
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        label = { Text("Playlist name") },
                        singleLine = true,
                        colors = inputColors(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (newPlaylistName.isNotBlank()) {
                                model.createPlaylist(newPlaylistName)
                                newPlaylistName = ""
                                showCreatePlaylist = false
                            }
                        })
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            model.createPlaylist(newPlaylistName)
                            newPlaylistName = ""
                            showCreatePlaylist = false
                        },
                        enabled = newPlaylistName.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
                    ) { Text("Create") }
                },
                dismissButton = {
                    TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel", color = Muted) }
                }
            )
        }
    }
}

@Composable
private fun Sidebar(
    selected: DesktopPage,
    onSelect: (DesktopPage) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier,
        color = Color(0xD9110E22),
        shape = RoundedCornerShape(27.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone.copy(alpha = 0.78f))
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 3.dp)
            ) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.055f))
                        .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) { SonaraBrandmark(size = 36.dp) }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("MN SONARA", color = MainText, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    Text("MUSIC PLAYER", color = Muted, fontSize = 9.sp, letterSpacing = 1.35.sp)
                }
            }

            IconButton(onClick = onHide, modifier = Modifier.align(Alignment.End).size(30.dp)) { SonaraGlyph("menu", Muted, 16.dp) }
            Spacer(Modifier.height(8.dp))
            SidebarLabel("LISTEN")
            NavigationItem(DesktopPage.Home, "home", selected == DesktopPage.Home) { onSelect(DesktopPage.Home) }
            NavigationItem(DesktopPage.Search, "search", selected == DesktopPage.Search) { onSelect(DesktopPage.Search) }

            Spacer(Modifier.height(21.dp))
            SidebarLabel("YOUR LIBRARY")
            NavigationItem(DesktopPage.Library, "library", selected == DesktopPage.Library) { onSelect(DesktopPage.Library) }
            NavigationItem(DesktopPage.Favorites, "heart", selected == DesktopPage.Favorites) { onSelect(DesktopPage.Favorites) }
            NavigationItem(DesktopPage.Playlists, "playlist", selected == DesktopPage.Playlists) { onSelect(DesktopPage.Playlists) }
            NavigationItem(DesktopPage.Downloads, "download", selected == DesktopPage.Downloads) { onSelect(DesktopPage.Downloads) }

            Spacer(Modifier.weight(1f))
            HorizontalDivider(color = BorderTone.copy(alpha = 0.75f))
            Spacer(Modifier.height(13.dp))
            NavigationItem(DesktopPage.Settings, "settings", selected == DesktopPage.Settings) { onSelect(DesktopPage.Settings) }
            NavigationItem(DesktopPage.About, "info", selected == DesktopPage.About) { onSelect(DesktopPage.About) }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                    .background(Color.White.copy(alpha = 0.035f))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                SonaraBrandmark(size = 25.dp)
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("Developed by", color = Muted, fontSize = 9.sp)
                    Text("MN ZONEX Dev", color = AccentBright, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
@Composable
private fun NavigationItem(page: DesktopPage, glyph: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(15.dp))
            .then(
                if (selected) Modifier.background(
                    Brush.horizontalGradient(listOf(Color(0x665B3D9C), Color(0x332D355D)))
                ) else Modifier.background(Color.Transparent)
            )
            .border(
                if (selected) 1.dp else 0.dp,
                if (selected) AccentBright.copy(alpha = 0.24f) else Color.Transparent,
                RoundedCornerShape(15.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SonaraGlyph(glyph, if (selected) Color.White else Muted, 20.dp, filled = selected)
        Text(page.label, color = if (selected) MainText else Muted, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        if (selected) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(6.dp).clip(CircleShape).background(Cyan))
        }
    }
}

@Composable
private fun SidebarLabel(label: String) {
    Text(label, color = Muted.copy(alpha = 0.84f), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 10.dp, bottom = 8.dp))
}
@Composable
private fun TopBar(
    page: DesktopPage,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onOpenSearch: () -> Unit,
    onCreatePlaylist: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(86.dp).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(page.label.uppercase(), color = AccentBright, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.7.sp)
            Text(
                when (page) {
                    DesktopPage.Home -> "Your sound. Your space."
                    DesktopPage.Search -> "Find your next favourite."
                    DesktopPage.Library -> "Your music collection."
                    DesktopPage.Favorites -> "The songs you love."
                    DesktopPage.Playlists -> "Made for every mood."
                    DesktopPage.Downloads -> "Your music, offline."
                    DesktopPage.Settings -> "Make Sonara yours."
                    DesktopPage.About -> "The people and tools behind your music."
                },
                color = MainText,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        OutlinedTextField(

            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.width(350.dp).height(54.dp).onFocusChanged {
                Typing.on = it.isFocused
                if (it.isFocused) onOpenSearch()
            },
            singleLine = true,
            placeholder = { Text("Search songs, artists or albums", fontSize = 12.sp, color = Muted) },
            leadingIcon = { SonaraGlyph("search", Muted, 19.dp) },
            trailingIcon = {
                IconButton(onClick = onSearch, modifier = Modifier.size(34.dp)) {
                    SonaraGlyph("chevron_right", AccentBright, 18.dp)
                }
            },
            colors = inputColors(),
            shape = RoundedCornerShape(17.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() })
        )
        Button(
            onClick = onCreatePlaylist,
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentBright, contentColor = Color.White),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 15.dp, vertical = 12.dp)
        ) {
            SonaraGlyph("plus", Color(0xFF1B0A36), 17.dp)
            Spacer(Modifier.width(7.dp))
            Text("Playlist", color = Color(0xFF1B0A36), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
@Composable
private fun MainContent(
    state: DesktopUiState,
    model: DesktopAppModel,
    onCreatePlaylist: () -> Unit,
    scrollState: ScrollState,
    listState: LazyListState
) {
    // Each new page fades in instead of flashing into place.
    val fade = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(state.page) { fade.snapTo(0f); fade.animateTo(1f, androidx.compose.animation.core.tween(260)) }
    Box(Modifier.graphicsLayer { alpha = fade.value }) { when (state.page) {
        DesktopPage.Home -> HomeContent(state, model, listState)
        DesktopPage.Search -> SearchContent(state, model, listState)
        DesktopPage.Library -> TrackPage(
            title = "Your library",
            subtitle = state.libraryTracks.size.toString() + " tracks on this PC",
            tracks = state.libraryTracks,
            model = model,
            emptyTitle = "Your music starts here",
            emptySubtitle = "Add a folder from Settings to scan your local music.",
            listState = listState
        )
        DesktopPage.Favorites -> TrackPage(
            title = "Liked songs",
            subtitle = state.favoriteTracks.size.toString() + " saved favourites",
            tracks = state.favoriteTracks,
            model = model,
            emptyTitle = "No favourites yet",
            emptySubtitle = "Tap the heart on any song to keep it here.",
            listState = listState
        )
        DesktopPage.Downloads -> TrackPage(
            title = "Downloads",
            subtitle = "Offline music saved on this PC",
            tracks = state.downloads,
            model = model,
            emptyTitle = "No downloads yet",
            emptySubtitle = "Download tracks from search to keep them available offline.",
            listState = listState
        )
        DesktopPage.Playlists -> PlaylistsContent(state, model, onCreatePlaylist, listState)
        DesktopPage.Settings -> SettingsContent(state, model, scrollState)
        DesktopPage.About -> AboutContent(scrollState)
    } }
}

@Composable
private fun HomeContent(state: DesktopUiState, model: DesktopAppModel, listState: LazyListState) {
    LaunchedEffect(
        listState, state.homeShelves.size, state.homeContinuationToken,
        state.homeLoadingMore, state.homeLoadFailed
    ) {
        snapshotFlow {
            val layout = listState.layoutInfo
            layout.totalItemsCount > 0 &&
                (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 8
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) model.loadMoreHome()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(end = 7.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "featured") { FeaturedBanner(state, model) }
        item(key = "moods") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Sinhala hits", "Chill", "Workout", "Focus", "Party", "Romance", "Sleep", "New releases").forEach { mood ->
                    SuggestionChip(onClick = { model.updateSearchQuery(mood); model.search() }, label = { Text(mood) })
                }
            }
        }
        if (state.recentlyPlayed.isNotEmpty()) {
            item(key = "recently-played") {
                DiscoveryShelf(
                    title = "Recently played",
                    subtitle = "Pick up where you left off",
                    tracks = state.recentlyPlayed.take(24),
                    onPlay = { track -> model.play(track, state.recentlyPlayed) }
                )
            }
        }
        val personal = state.personalizedMix.ifEmpty { state.favoriteTracks.filterNot { it.isLocal } }
        if (personal.isNotEmpty()) {
            item(key = "best-mix-for-you") {
                DiscoveryShelf(
                    title = "Best mix for you",
                    subtitle = if (state.personalizedMix.isNotEmpty()) "Based on the music you listen to" else "A mix from your liked songs",
                    tracks = personal,
                    onPlay = { track -> model.play(track, personal) }
                )
            }
        } else if (state.personalizedMixLoading) {
            item(key = "personal-mix-loading") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    CircularProgressIndicator(Modifier.size(15.dp), color = AccentBright, strokeWidth = 2.dp)
                    Text("Building your mix…", color = Muted, fontSize = 11.sp)
                }
            }
        }
        if (state.loading && state.homeShelves.isEmpty()) {
            item(key = "home-loading") {
                Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentBright)
                }
            }
        } else if (state.homeShelves.isEmpty()) {
            item(key = "home-empty") {
                Column(Modifier.fillMaxWidth().height(220.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    Text("Could not load music", color = MainText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Check your internet connection and try again.", color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = model::loadHome) { Text("Try again") }
                }
            }
        } else {
            items(
                state.homeShelves,
                key = { shelf -> "home:${shelf.title}:${shelf.items.firstOrNull()?.id.orEmpty()}" }
            ) { shelf ->
                val tracks = remember(shelf) { model.tracksFromShelf(shelf) }
                if (tracks.isNotEmpty()) {
                    DiscoveryShelf(
                        title = shelf.title,
                        subtitle = shelf.subtitle ?: "Picked from YouTube Music",
                        tracks = tracks,
                        onPlay = { track -> model.play(track, tracks) }
                    )
                }
            }
        }
        if (state.homeLoadingMore) {
            item(key = "home-loading-more") {
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = AccentBright, strokeWidth = 2.dp)
                }
            }
        } else if (state.homeLoadFailed) {
            item(key = "home-load-failed") {
                TextButton(onClick = model::retryHomeLoadMore, modifier = Modifier.fillMaxWidth()) {
                    Text("Could not load more. Tap to retry.", color = AccentBright)
                }
            }
        }
    }
}

@Composable
private fun DiscoveryShelf(
    title: String,
    subtitle: String,
    tracks: List<Track>,
    onPlay: (Track) -> Unit
) {
    if (tracks.isEmpty()) return
    val rowState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val visibleEnd = rowState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
    val shelfItems = tracks.take(36)
    val canMoveBack = rowState.firstVisibleItemIndex > 0
    val canMoveForward = visibleEnd < shelfItems.lastIndex
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = MainText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(subtitle, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(30.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0x2EC8A7FF), Color(0x1E1ECCD4), Color(0x14FFFFFF))))
                        .border(1.dp, Color.White.copy(alpha = if (canMoveBack) 0.16f else 0.055f), CircleShape)
                        .clickable(enabled = canMoveBack) {
                            scope.launch { rowState.animateScrollToItem((rowState.firstVisibleItemIndex - 4).coerceAtLeast(0)) }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        androidx.compose.ui.res.painterResource("ph_caret_left.xml"),
                        "Scroll ${title} left",
                        Modifier.size(15.dp),
                        if (canMoveBack) Color(0xFFE8DFFF) else Muted.copy(alpha = 0.32f)
                    )
                }
                Box(
                    modifier = Modifier.size(30.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0x2EC8A7FF), Color(0x1E1ECCD4), Color(0x14FFFFFF))))
                        .border(1.dp, Color.White.copy(alpha = if (canMoveForward) 0.16f else 0.055f), CircleShape)
                        .clickable(enabled = canMoveForward) {
                            scope.launch { rowState.animateScrollToItem((rowState.firstVisibleItemIndex + 4).coerceAtMost(shelfItems.lastIndex)) }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        androidx.compose.ui.res.painterResource("ph_caret_right.xml"),
                        "Scroll ${title} right",
                        Modifier.size(15.dp),
                        if (canMoveForward) Color(0xFFE8DFFF) else Muted.copy(alpha = 0.32f)
                    )
                }
            }
        }
        // Four cards always fill the row, whatever the window size.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cardWidth = ((maxWidth - 30.dp) / 4).coerceAtLeast(110.dp)
            LazyRow(state = rowState, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(shelfItems, key = { it.id }) { track ->
                    ShelfTrackCard(track, cardWidth, onClick = { onPlay(track) })
                }
            }
        }
    }
}
@Composable
private fun ShelfTrackCard(track: Track, cardWidth: Dp = 184.dp, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Column(
        Modifier.width(cardWidth).clip(RoundedCornerShape(18.dp))
            .background(if (hovered) PanelRaised else Color.Transparent)
            .hoverable(interaction)
            .clickable(onClick = onClick).padding(8.dp)
    ) {
        Box {
            Box(Modifier.clip(RoundedCornerShape(14.dp)).shine()) { Artwork(track.artworkUri, cardWidth - 16.dp, 14.dp, track.title) }
            if (hovered) Box(
                Modifier.align(Alignment.BottomEnd).padding(8.dp).size(42.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape).background(AccentBright),
                contentAlignment = Alignment.Center
            ) {
                Icon(androidx.compose.ui.res.painterResource("ph_play.xml"), "Play", Modifier.size(20.dp), Color(0xFF1B0A36))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(track.title, color = MainText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track.artist, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SearchContent(state: DesktopUiState, model: DesktopAppModel, listState: LazyListState) {
    val requester = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { requester.requestFocus() }

    if (state.searchSubmitted) {
        TrackPage(
            title = "Search results",
            subtitle = if (state.searchQuery.isBlank()) "Find your next favourite." else "Results for: " + state.searchQuery,
            tracks = state.searchResults,
            loading = state.loading,
            model = model,
            emptyTitle = "No songs found",
            emptySubtitle = "Try another song title or artist.",
            listState = listState,
            showHero = false,
            topContent = {
                SearchField(
                    query = state.searchQuery,
                    onQueryChange = model::updateSearchQuery,
                    onSearch = model::search,
                    requester = requester
                )
            }
        )
    } else {
        Column(Modifier.fillMaxSize().padding(end = 8.dp)) {
            SearchField(
                query = state.searchQuery,
                onQueryChange = model::updateSearchQuery,
                onSearch = model::search,
                requester = requester
            )

            when {
                state.searchQuery.isBlank() -> EmptyState(
                    "Search for a song",
                    "Start typing to see live song and search suggestions."
                )
                state.searchSuggestionsLoading &&
                    state.searchSuggestionTracks.isEmpty() &&
                    state.searchSuggestionTexts.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(22.dp), color = AccentBright, strokeWidth = 2.dp)
                            Text("Finding suggestions…", color = Muted, fontSize = 11.sp)
                        }
                    }
                }
                state.searchSuggestionTracks.isEmpty() && state.searchSuggestionTexts.isEmpty() ->
                    EmptyState("No suggestions yet", "Try a different title, artist or a shorter search.")
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 18.dp)
                ) {
                    if (state.searchSuggestionTracks.isNotEmpty()) {
                        item(key = "live-song-suggestions-title") {
                            Text(
                                "SONG SUGGESTIONS",
                                color = AccentBright,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp,
                                modifier = Modifier.padding(start = 4.dp, top = 7.dp, bottom = 3.dp)
                            )
                        }
                        items(state.searchSuggestionTracks, key = { "suggested-song:" + it.id }) { track ->
                            TrackRow(
                                model = model,
                                track = track,
                                isCurrent = state.currentTrack?.id == track.id,
                                isFavorite = state.favoriteTracks.any { it.id == track.id },
                                isDownloading = state.downloadingTrackId == track.id,
                                isDownloaded = state.downloadedCopy(track) != null,
                                onPlay = { model.play(track, state.searchSuggestionTracks) },
                                onFavorite = { model.toggleFavorite(track) },
                                onDownload = { model.download(track) },
                                playlists = model.playlistNames(),
                                onAddToPlaylist = { name -> model.addToPlaylist(track, name) }
                            )
                        }
                    }
                    if (state.searchSuggestionTexts.isNotEmpty()) {
                        item(key = "live-query-suggestions-title") {
                            Text(
                                "SEARCH SUGGESTIONS",
                                color = AccentBright,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp,
                                modifier = Modifier.padding(start = 4.dp, top = 9.dp, bottom = 3.dp)
                            )
                        }
                        items(state.searchSuggestionTexts.distinct(), key = { "suggested-query:" + it }) { suggestion ->
                            SearchSuggestionRow(
                                text = suggestion,
                                onClick = {
                                    model.updateSearchQuery(suggestion)
                                    model.search()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    requester: androidx.compose.ui.focus.FocusRequester
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().height(58.dp).padding(bottom = 5.dp)
            .focusRequester(requester).onFocusChanged { Typing.on = it.isFocused },
        singleLine = true,
        placeholder = { Text("Search songs, artists or albums", fontSize = 13.sp, color = Muted) },
        leadingIcon = { SonaraGlyph("search", AccentBright, 20.dp) },
        trailingIcon = {
            if (query.isNotBlank()) IconButton(onClick = { onQueryChange("") }) {
                SonaraGlyph("close", Muted, 18.dp)
            }
        },
        colors = inputColors(),
        shape = RoundedCornerShape(17.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() })
    )
}

@Composable
private fun SearchSuggestionRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.035f))
            .border(1.dp, BorderTone.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Text("⌕", color = AccentBright, fontSize = 19.sp)
        Text(
            text,
            modifier = Modifier.weight(1f),
            color = MainText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text("↗", color = Muted, fontSize = 13.sp)
    }
}
@Composable
private fun TrackPage(
    title: String,
    subtitle: String,
    tracks: List<Track>,
    model: DesktopAppModel,
    emptyTitle: String,
    emptySubtitle: String,
    loading: Boolean = false,
    listState: LazyListState,
    showHero: Boolean = true,
    topContent: @Composable () -> Unit = {}
) {
    val ui by model.state.collectAsState()
    LaunchedEffect(ui.page, tracks.size, ui.searchLoadingMore, ui.searchLoadFailed, listState) {
        if (ui.page == DesktopPage.Search) {
            snapshotFlow {
                val layout = listState.layoutInfo
                layout.totalItemsCount > 0 &&
                    (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 8
            }.distinctUntilChanged().collect { nearEnd ->
                if (nearEnd) model.loadMoreSearchResults()
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(end = 8.dp)) {
        ui.downloadingTrack?.takeIf { ui.page == DesktopPage.Downloads }?.let { active ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val part = if (ui.downloadTotalBytes > 0) ui.downloadBytes.toFloat() / ui.downloadTotalBytes else 0f
                    Text("Downloading ${active.title}  ${(part * 100).toInt()}%", color = MainText, fontSize = 12.sp, maxLines = 1)
                    androidx.compose.material3.LinearProgressIndicator(progress = { part }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                }
                TextButton(onClick = model::cancelDownload) { Text("Cancel") }
            }
        }
        if (ui.page == DesktopPage.Downloads) ui.downloadQueue.forEach { queued ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Waiting: ${queued.title}", color = Muted, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(1f))
                TextButton(onClick = { model.cancelQueued(queued.id) }) { Text("Cancel") }
            }
        }
        topContent()
        val gridPage = ui.page == DesktopPage.Library || ui.page == DesktopPage.Favorites || ui.page == DesktopPage.Downloads
        if (gridPage) Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            ViewToggle(LibraryView.grid) { LibraryView.toggle() }
            Spacer(Modifier.width(4.dp))
            Text("${tracks.size} songs", color = Muted, fontSize = 12.sp)
        } else if (showHero) {
            PageHero(title, subtitle + if (tracks.isEmpty()) "" else "  •  ${tracks.size} songs") {
                if (tracks.isNotEmpty()) {
                    Button(onClick = { model.play(tracks.first(), tracks) }) { Text("Play all") }
                    Button(onClick = { tracks.shuffled().let { model.play(it.first(), it) } }, colors = ButtonDefaults.buttonColors(containerColor = PanelRaised, contentColor = Color.White)) { Text("Shuffle") }
                }
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = MainText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Muted, fontSize = 10.sp)
            }
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            tracks.isEmpty() -> EmptyState(emptyTitle, emptySubtitle)
            gridPage && LibraryView.grid -> androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(4) /* four per row, like Home */,
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(tracks.size, key = { tracks[it].id }) { index ->
                    val track = tracks[index]
                    androidx.compose.foundation.layout.BoxWithConstraints { ShelfTrackCard(track, maxWidth) { model.play(track, tracks) } }
                }
            }
            else -> LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tracks, key = { it.id }) { track ->
                    TrackRow(
                        model = model,
                        track = track,
                        isCurrent = ui.currentTrack?.id == track.id,
                        isFavorite = ui.favoriteTracks.any { it.id == track.id },
                        isDownloading = ui.downloadingTrackId == track.id,
                        isDownloaded = ui.downloadedCopy(track) != null,
                        onPlay = { model.play(track, tracks) },
                        onFavorite = { model.toggleFavorite(track) },
                        onDownload = { model.download(track) },
                        playlists = model.playlistNames(),
                        onAddToPlaylist = { name -> model.addToPlaylist(track, name) }
                    )
                }
                if (ui.page == DesktopPage.Search && ui.searchLoadingMore) {
                    item(key = "search-loading-more") {
                        Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = AccentBright, strokeWidth = 2.dp)
                        }
                    }
                } else if (ui.page == DesktopPage.Search && ui.searchLoadFailed) {
                    item(key = "search-load-failed") {
                        TextButton(onClick = model::retrySearchLoadMore, modifier = Modifier.fillMaxWidth()) {
                            Text("Could not load more songs. Tap to retry.", color = AccentBright)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageHero(title: String, subtitle: String, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 16.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2B1B55), Color(0xFF241A40), Color(0xFF122F3B))))
            .padding(22.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MainText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        actions()
    }
}

@Composable
private fun PlaylistsContent(state: DesktopUiState, model: DesktopAppModel, onCreatePlaylist: () -> Unit, listState: LazyListState) {
    val selected = state.selectedPlaylist
    Column(Modifier.fillMaxSize().padding(end = 7.dp)) {
        if (selected == null) Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${state.playlists.size} playlists", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = onCreatePlaylist) { Text("+ New playlist", color = AccentBright) }
        } else PlaylistHeader(selected, model)
        if (selected != null) {
            val tracks = model.playlistTracks(selected)
            if (tracks.isEmpty()) EmptyState("This playlist is empty", "Add songs from your library or search results.")
            else ReorderList(
                tracks, { it.id },
                { from, to -> model.reorderPlaylist(selected, tracks.map { it.id }.toMutableList().apply { add(to, removeAt(from)) }) },
                state = listState
            ) { track ->
                    TrackRow(
                        model = model,
                        track = track,
                        isCurrent = state.currentTrack?.id == track.id,
                        isFavorite = state.favoriteTracks.any { it.id == track.id },
                        isDownloading = state.downloadingTrackId == track.id,
                        isDownloaded = state.downloadedCopy(track) != null,
                        onPlay = { model.play(track, tracks) },
                        onFavorite = { model.toggleFavorite(track) },
                        onDownload = { model.download(track) },
                        playlists = model.playlistNames(),
                        onAddToPlaylist = { name -> model.addToPlaylist(track, name) }
                    )
                }
        } else if (state.playlists.isEmpty()) {
            EmptyState("Create your first playlist", "Collect the songs you want to come back to.")
        } else {
            LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.playlists.keys.toList(), key = { it }) { name ->
                    var menuExpanded by remember(name) { mutableStateOf(false) }
                    var dialog by remember(name) { mutableStateOf("") }
                    var renamed by remember(name) { mutableStateOf(name) }
                    if (dialog.isNotEmpty()) AlertDialog(
                        onDismissRequest = { dialog = "" },
                        title = { Text(if (dialog == "rename") "Rename playlist" else "Delete $name?") },
                        text = {
                            DisposableEffect(Unit) { onDispose { Typing.on = false } }
                            if (dialog == "rename") OutlinedTextField(renamed, { renamed = it }, singleLine = true, modifier = Modifier.onFocusChanged { Typing.on = it.isFocused })
                            else Text("The songs stay on this PC.")
                        },
                        confirmButton = {
                            TextButton(enabled = renamed.isNotBlank(), onClick = {
                                if (dialog == "rename") model.renamePlaylist(name, renamed) else model.deletePlaylist(name)
                                dialog = ""
                            }) { Text(if (dialog == "rename") "Rename" else "Delete") }
                        },
                        dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } }
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { model.openPlaylist(name) },
                        color = Color(0xC916122B),
                        shape = RoundedCornerShape(18.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone.copy(alpha = 0.8f))
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PlaylistCover(name, model, 56.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(name, color = MainText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text((state.playlists[name]?.size ?: 0).toString() + " tracks", color = Muted, fontSize = 10.sp)
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) { SonaraGlyph("more", Muted, 19.dp) }
                                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                    DropdownMenuItem(text = { Text("Rename") }, onClick = { dialog = "rename"; menuExpanded = false })
                                    DropdownMenuItem(
                                        text = { Text("Delete playlist") },
                                        leadingIcon = { SonaraGlyph("close", Color(0xFFFF8B9B), 16.dp) },
                                        onClick = { dialog = "delete"; menuExpanded = false }
                                    )
                                }
                            }
                            SonaraGlyph("chevron_right", Muted, 17.dp)
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun AboutContent(scrollState: ScrollState) {
    var linkError by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(scrollState).padding(end = 7.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = Color.Transparent,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66B794FF))
        ) {
            Row(
                Modifier.background(Brush.linearGradient(listOf(Color(0xFF38265F), Color(0xFF211B42), Color(0xFF143541))))
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    Modifier.size(78.dp).clip(RoundedCornerShape(23.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(23.dp)),
                    contentAlignment = Alignment.Center
                ) { SonaraBrandmark(size = 65.dp) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("ABOUT THE APP", color = Color(0xFF7CE7DC), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.7.sp)
                    Text("MN Sonara", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Your sound. Your space.", color = Color(0xFFD5C8F4), fontSize = 11.sp)
                    Surface(color = Color.White.copy(alpha = 0.11f), shape = RoundedCornerShape(20.dp)) {
                        Text("WINDOWS DESKTOP  •  v${DesktopBuildInfo.version}", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
        }

        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= 620.dp
            if (twoColumns) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        AboutDeveloperCard()
                        AboutAppDetailsCard()
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        AboutSupportCard(onOpen = { linkError = if (openAboutExternalUrl(SonaraAboutInfo.whatsappUrl)) null else "Couldn't open WhatsApp. Please try again or save the number manually." })
                        AboutWebsiteCard(onOpen = { linkError = if (openAboutExternalUrl(SonaraAboutInfo.websiteUrl)) null else "Couldn't open your browser. Visit mnzonex.vercel.app manually." })
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    AboutDeveloperCard()
                    AboutSupportCard(onOpen = { linkError = if (openAboutExternalUrl(SonaraAboutInfo.whatsappUrl)) null else "Couldn't open WhatsApp. Please try again or save the number manually." })
                    AboutAppDetailsCard()
                    AboutWebsiteCard(onOpen = { linkError = if (openAboutExternalUrl(SonaraAboutInfo.websiteUrl)) null else "Couldn't open your browser. Visit mnzonex.vercel.app manually." })
                }
            }
        }

        if (linkError != null) {
            Surface(color = Color(0xFF492B39), shape = RoundedCornerShape(13.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FF9CBA))) {
                Text(linkError.orEmpty(), color = Color(0xFFFFD8E2), fontSize = 10.sp, modifier = Modifier.padding(12.dp))
            }
        }

        SettingsCard("Music source & attribution", "A note about music discovery and playback.") {
            Text(
                "MN Sonara uses an unofficial YouTube Music integration for music discovery and streaming. It is an independent project and is not affiliated with, endorsed by, or sponsored by YouTube or Google. Availability of music and streams depends on the source service.",
                color = Muted, fontSize = 10.sp, lineHeight = 16.sp
            )
            Spacer(Modifier.height(6.dp))
            Text("Developed by MN ZONEX Dev.", color = AccentBright, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Text("Thank you for listening with MN Sonara.", color = Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 3.dp))
    }
}

@Composable
private fun AboutDeveloperCard() {
    SettingsCard("Developer", "The person behind MN Sonara.") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(50.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFFEC4899)))), contentAlignment = Alignment.Center) {
                Text("MN", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(SonaraAboutInfo.realName, color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(SonaraAboutInfo.developerName, color = AccentBright, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(5.dp))
        Text("Independent software developer creating music and desktop experiences under the MN ZONEX Dev brand.", color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun AboutSupportCard(onOpen: () -> Unit) {
    SettingsCard("Support & contact", "Need help with MN Sonara? Get in touch.") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(color = Color(0xFF174F43), shape = RoundedCornerShape(12.dp)) {
                Text("WA", color = Color(0xFF9AF0C8), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("WhatsApp support", color = MainText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(SonaraAboutInfo.supportNumber, color = Muted, fontSize = 11.sp)
            }
        }
        Button(
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth().height(44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28A875), contentColor = Color(0xFF09251C)),
            shape = RoundedCornerShape(13.dp)
        ) {
            Text("Chat on WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            SonaraGlyph("chevron_right", Color(0xFF09251C), 17.dp)
        }
    }
}

@Composable
private fun AboutAppDetailsCard() {
    SettingsCard("App information", "Build and platform details.") {
        AboutDetailRow("Application", "MN Sonara")
        AboutDetailRow("Edition", "Windows desktop")
        AboutDetailRow("Version", DesktopBuildInfo.version)
        AboutDetailRow("Developer", SonaraAboutInfo.developerName)
    }
}

@Composable
private fun AboutDetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 10.sp)
        Spacer(Modifier.width(10.dp))
        Text(value, color = MainText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AboutWebsiteCard(onOpen: () -> Unit) {
    SettingsCard("Official developer website", "More projects, updates and information.") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            SonaraGlyph("related", AccentBright, 21.dp)
            Text("mnzonex.vercel.app", color = MainText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth().height(44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentBright, contentColor = Color(0xFF1B0A36)),
            shape = RoundedCornerShape(13.dp)
        ) {
            Text("Visit website", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            SonaraGlyph("chevron_right", Color(0xFF1B0A36), 17.dp)
        }
    }
}

@Composable
private fun SettingsContent(state: DesktopUiState, model: DesktopAppModel, scrollState: ScrollState) {
    Column(
        Modifier.fillMaxSize().verticalScroll(scrollState).padding(end = 7.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsCard("Your listening", "Time spent playing music on this PC.") { ListeningStats(model) }
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 850.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        MusicLibrarySettingsCard(state, model)
                        DownloadsSettingsCard()
                        SoundSettingsCard(model)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        MiniPlayerSettingsCard()
                        UpdateSettingsCard(state, model)
                        AboutSettingsCard()
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    MusicLibrarySettingsCard(state, model)
                    DownloadsSettingsCard()
                    MiniPlayerSettingsCard()
                    UpdateSettingsCard(state, model)
                    SoundSettingsCard(model)
                    AboutSettingsCard()
                }
            }
        }
    }
}

@Composable
private fun MusicLibrarySettingsCard(state: DesktopUiState, model: DesktopAppModel) {
    SettingsCard("Music library", "Folders Sonara scans for local music files.") {
        if (state.musicFolders.isEmpty()) Text("No music folders have been added yet.", color = Muted, fontSize = 11.sp)
        state.musicFolders.forEach { folder ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                SonaraGlyph("library", Cyan, 18.dp)
                Text(folder, color = MainText, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { model.removeMusicFolder(folder) }, modifier = Modifier.size(30.dp)) {
                    SonaraGlyph("close", Muted, 15.dp)
                }
            }
        }
        Button(
            onClick = model::addMusicFolder,
            colors = ButtonDefaults.buttonColors(containerColor = AccentBright, contentColor = Color.White),
            shape = RoundedCornerShape(13.dp)
        ) {
            SonaraGlyph("plus", Color(0xFF1B0A36), 16.dp)
            Spacer(Modifier.width(7.dp))
            Text("Add music folder", color = Color(0xFF1B0A36), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DownloadsSettingsCard() {
    SettingsCard("Downloads", "Downloaded audio is saved on this PC.") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SonaraGlyph("download", AccentBright, 19.dp)
            Text(System.getProperty("user.home") + "\\Music\\MN Sonara\\Downloads", color = Muted, fontSize = 11.sp, maxLines = 2)
        }
    }
}

@Composable
private fun MiniPlayerSettingsCard() {
    SettingsCard("Mini player", "Show a small floating player when you close the window.") {
        var on by remember { mutableStateOf(MiniPref.enabled) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (on) "Enabled" else "Disabled", color = Muted, fontSize = 11.sp)
            androidx.compose.material3.Switch(on, { on = it; MiniPref.enabled = it })
        }
    }
}

@Composable
private fun UpdateSettingsCard(state: DesktopUiState, model: DesktopAppModel) {
    SettingsCard("App updates", "Connected to the official MN ZONEX Dev GitHub releases.") {
        Text(
            state.updateStatusMessage ?: "Check GitHub for the latest Windows version.",
            color = if (state.updateStatusMessage?.contains("latest", ignoreCase = true) == true) Cyan else Muted,
            fontSize = 11.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { model.checkForUpdates(force = true) },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            enabled = !state.updateChecking && !state.updateDownloading,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFB794FF),
                contentColor = Color(0xFF170D2D),
                disabledContainerColor = Color(0xFF55466F),
                disabledContentColor = Color.White.copy(alpha = 0.72f)
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
            shape = RoundedCornerShape(14.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (state.updateChecking) CircularProgressIndicator(Modifier.size(16.dp), color = Color(0xFF170D2D), strokeWidth = 2.dp)
            else SonaraGlyph("check", Color(0xFF170D2D), 17.dp)
            Spacer(Modifier.width(8.dp))
            Text(if (state.updateChecking) "Checking…" else "Check for updates", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF170D2D), maxLines = 1)
        }
        when {
            state.updateDownloading -> {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp, color = AccentBright)
                    Text("Downloading and verifying…", color = Muted, fontSize = 10.sp)
                }
            }
            state.downloadedInstaller != null -> Button(
                onClick = model::installUpdate,
                modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF236657), contentColor = Color.White)
            ) { Text("Install update", fontSize = 11.sp) }
            state.availableUpdate != null -> Button(
                onClick = model::downloadUpdate,
                modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
            ) { Text("Download ${state.availableUpdate.version}", fontSize = 11.sp) }
        }
    }
}

@Composable
private fun SoundSettingsCard(model: DesktopAppModel) {
    SettingsCard("Sound", "Master output is limited to 200%.") { VolumeControl(model) }
}

@Composable
private fun AboutSettingsCard() {
    SettingsCard("About MN Sonara", "Desktop edition | " + DesktopBuildInfo.version) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SonaraBrandmark(size = 46.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("MN Sonara", color = MainText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Developed by MN ZONEX Dev.", color = AccentBright, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Music discovery and streaming use an unofficial YouTube Music integration. Sonara is not affiliated with or endorsed by YouTube.", color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun ListeningStats(model: DesktopAppModel) {
    var period by remember { mutableStateOf("Today") }
    var open by remember { mutableStateOf(false) }
    val seconds by androidx.compose.runtime.produceState(0L, period) {
        while (true) {
            val now = java.time.LocalDate.now()
            val month = java.time.YearMonth.from(now)
            value = model.listened { day ->
                when (period) {
                    "Today" -> day == now
                    "This month" -> java.time.YearMonth.from(day) == month
                    "Last month" -> java.time.YearMonth.from(day) == month.minusMonths(1)
                    "This year" -> day.year == now.year
                    else -> true
                }
            }
            kotlinx.coroutines.delay(5_000)
        }
    }
    Box {
        TextButton(onClick = { open = true }) { Text("$period") }
        DropdownMenu(open, { open = false }) {
            listOf("Today", "This month", "Last month", "This year", "Lifetime").forEach { name ->
                DropdownMenuItem({ Text(name) }, { period = name; open = false })
            }
        }
    }
    Text("${seconds / 3600} h ${seconds / 60 % 60} min", color = MainText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun SettingsCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        color = Color(0xE01C1640),
        shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0x88B794FF), Color(0x225EEAD4))))
    ) {
        Column(Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x22B794FF), Color.Transparent))).padding(20.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = MainText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 10.sp)
            Spacer(Modifier.height(9.dp))
            content()
        }
    }
}
@Composable
private fun TrackRow(
    model: DesktopAppModel,
    track: Track,
    isCurrent: Boolean,
    isFavorite: Boolean,
    isDownloading: Boolean,
    isDownloaded: Boolean = false,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onDownload: () -> Unit,
    playlists: List<String> = emptyList(),
    onAddToPlaylist: (String) -> Unit = {}
) {
    var playlistMenuExpanded by remember(track.id) { mutableStateOf(false) }
    var confirmDelete by remember(track.id) { mutableStateOf<Track?>(null) }
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).clickable(onClick = onPlay),
        color = if (isCurrent) Color(0x7A39266D) else Color(0xA813112A),
        shape = RoundedCornerShape(17.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isCurrent) AccentBright.copy(alpha = 0.38f) else BorderTone.copy(alpha = 0.75f))
    ) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Artwork(track.artworkUri, 48.dp, 11.dp, track.title)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(track.title, color = if (isCurrent) AccentBright else MainText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist + (track.album?.let { " • " + it } ?: ""), color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(formatTime(track.durationMs ?: 0L), color = Muted, fontSize = 10.sp, modifier = Modifier.width(40.dp))
            IconButton(onClick = onFavorite, modifier = Modifier.size(32.dp)) {
                SonaraGlyph("heart", if (isFavorite) Pink else Muted, 18.dp, filled = isFavorite)
            }
            Box {
                IconButton(onClick = { playlistMenuExpanded = true }, modifier = Modifier.size(32.dp)) { SonaraGlyph("more", AccentBright, 18.dp) }
                DropdownMenu(expanded = playlistMenuExpanded, onDismissRequest = { playlistMenuExpanded = false }) {
                    val ui = model.state.value
                    fun item(label: String, action: () -> Unit) = @Composable {
                        DropdownMenuItem(text = { Text(label) }, onClick = { playlistMenuExpanded = false; action() })
                    }
                    if (playlists.isEmpty()) DropdownMenuItem(text = { Text("Create a playlist first") }, onClick = {}, enabled = false)
                    playlists.forEach { name ->
                        if (track.id in ui.playlists[name].orEmpty()) item("Remove from $name") { model.removeFromPlaylist(track, name) }()
                        else item("Add to $name") { onAddToPlaylist(name) }()
                    }
                    val file = if (track.isLocal) track else ui.downloadedCopy(track)
                    if (file != null) item("Delete song") { confirmDelete = file }()
                }
                confirmDelete?.let { file ->
                    AlertDialog(
                        onDismissRequest = { confirmDelete = null },
                        title = { Text("Delete song?") },
                        text = { Text("${file.title} will be moved to the Recycle Bin.") },
                        confirmButton = { TextButton(onClick = { confirmDelete = null; model.deleteSong(file) }) { Text("Delete") } },
                        dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } }
                    )
                }
            }
        }
    }
}
@Composable
private fun NowPlayingPanel(
    state: DesktopUiState,
    model: DesktopAppModel,
    modifier: Modifier = Modifier,
    scrollState: ScrollState,
    listState: LazyListState,
    onOpenAdvancedMixer: () -> Unit
) {
    var mixerOpen by rememberSaveable { mutableStateOf(false) }
    Surface(modifier, color = Color(0xD9131027), shape = RoundedCornerShape(27.dp)) {
        Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (mixerOpen) "SOUND MIXER" else "NOW PLAYING",
                    color = AccentBright,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.35.sp,
                    modifier = Modifier.weight(1f)
                )
                if (mixerOpen) {
                    TextButton(onClick = onOpenAdvancedMixer) {
                        Text("Advanced mixer", color = AccentBright, fontSize = 10.sp)
                    }
                }
                TextButton(onClick = { mixerOpen = !mixerOpen }) {
                    SonaraGlyph(if (mixerOpen) "music" else "sound", AccentBright, 15.dp)
                    Spacer(Modifier.width(4.dp))
                    Text(if (mixerOpen) "Player" else "Mixer", color = AccentBright, fontSize = 10.sp)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (mixerOpen) {
                    BasicMixerControls(
                        state = state,
                        model = model,
                        onOpenAdvancedMixer = onOpenAdvancedMixer,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    MiniNowPlaying(state, model, Modifier.fillMaxSize())
                }
            }
        }
    }
}
@Composable
private fun PaneScrollControls(modifier: Modifier = Modifier, onUp: () -> Unit, onDown: () -> Unit) = Unit

@Composable
private fun PlayerBar(state: DesktopUiState, model: DesktopAppModel) {
    Surface(
        Modifier.fillMaxWidth().height(78.dp).padding(horizontal = 14.dp, vertical = 5.dp),
        color = Color(0xE916122B),
        shape = RoundedCornerShape(23.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone.copy(alpha = 0.9f))
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Artwork(state.currentTrack?.artworkUri, 48.dp, 12.dp, state.currentTrack?.title.orEmpty())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(state.currentTrack?.title ?: "Your music is waiting", color = MainText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.currentTrack?.artist ?: "Choose a track to begin", color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier.size(43.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Accent, Fuchsia)))
                    .clickable(enabled = !state.isPlaybackLoading && (state.currentTrack != null || state.libraryTracks.isNotEmpty() || state.searchResults.isNotEmpty())) { model.togglePlayback() },
                contentAlignment = Alignment.Center
            ) {
                if (state.isPlaybackLoading) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.2.dp)
                else SonaraGlyph(if (state.isPlaying) "pause" else "play", Color.White, 20.dp)
            }
        }
    }
}
@Composable
private fun PlayerControl(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = Color(0xFFCCD2E2),
        fontSize = 17.sp,
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick).padding(7.dp)
    )
}

@Composable
internal fun Artwork(url: String?, size: Dp, radius: Dp, seed: String = "", highRes: Boolean = false) {
    // The small cover shows at once and is swapped for the sharp one when it arrives.
    val preview = rememberArtwork(url)
    val sharp = if (highRes) rememberArtwork(url, true) else null
    val image = sharp ?: preview
    Box(
        Modifier.size(size).clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(listOf(Color(0xFF34265E), Color(0xFF233D57), Color(0xFF24334A))))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center
    ) {
        if (image != null) Image(image!!, contentDescription = "Album artwork", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
        else DefaultCover(url ?: seed, Modifier.fillMaxSize())
    }
}
@Composable
private fun EmptyState(title: String, subtitle: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(Modifier.size(70.dp), color = Color.White.copy(alpha = 0.045f), shape = RoundedCornerShape(23.dp), border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone)) {
                Box(contentAlignment = Alignment.Center) { SonaraBrandmark(size = 48.dp) }
            }
            Text(title, color = MainText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
        }
    }
}
@Composable
private fun inputColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MainText,
    unfocusedTextColor = MainText,
    focusedBorderColor = Accent,
    unfocusedBorderColor = BorderTone,
    cursorColor = AccentBright,
    focusedContainerColor = Panel,
    unfocusedContainerColor = Panel
)

private fun formatTime(milliseconds: Long): String {
    if (milliseconds <= 0) return "0:00"
    val totalSeconds = milliseconds / 1000
    return (totalSeconds / 60).toString() + ":" + (totalSeconds % 60).toString().padStart(2, '0')
}
