package com.mnzonex.sonara.desktop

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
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

        DisposableEffect(instance, tray) {
            instance.setActivationHandler(showWindow)
            onDispose {
                tray.close()
                model.close()
                instance.close()
            }
        }

        Window(
            visible = windowVisible,
            onCloseRequest = {
                windowVisible = false
                tray.install()
            },
            title = "MN Sonara",
            state = windowState,
            resizable = true
        ) {
            SonaraDesktopApp(model)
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
        Surface(Modifier.fillMaxSize(), color = Canvas) {
            Row(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF140D25), Canvas, Color(0xFF0B1A23))
                        )
                    )
            ) {
                Sidebar(
                    selected = state.page,
                    onSelect = model::navigate,
                    modifier = Modifier.width(236.dp).fillMaxHeight()
                )

                Column(Modifier.weight(1f).fillMaxHeight()) {
                    TopBar(
                        page = state.page,
                        query = state.searchQuery,
                        onQueryChange = model::updateSearchQuery,
                        onSearch = model::search,
                        onCreatePlaylist = { showCreatePlaylist = true }
                    )

                    Row(
                        Modifier.weight(1f).fillMaxWidth().padding(start = 20.dp, end = 18.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Box(Modifier.weight(0.62f).fillMaxHeight()) {
                            MainContent(
                                state = state,
                                model = model,
                                onCreatePlaylist = { showCreatePlaylist = true },
                                scrollState = mainScrollState,
                                listState = mainListState
                            )
                            PaneScrollControls(
                                modifier = Modifier.align(Alignment.BottomEnd).padding(9.dp),
                                onUp = {
                                    scrollScope.launch {
                                        if (state.page == DesktopPage.Home || state.page == DesktopPage.Settings) {
                                            mainScrollState.animateScrollTo(0)
                                        } else if (mainListState.layoutInfo.totalItemsCount > 0) {
                                            mainListState.animateScrollToItem(0)
                                        }
                                    }
                                },
                                onDown = {
                                    scrollScope.launch {
                                        if (state.page == DesktopPage.Home || state.page == DesktopPage.Settings) {
                                            mainScrollState.animateScrollTo(mainScrollState.maxValue)
                                        } else {
                                            val last = mainListState.layoutInfo.totalItemsCount - 1
                                            if (last >= 0) mainListState.animateScrollToItem(last)
                                        }
                                    }
                                }
                            )
                        }
                        NowPlayingPanel(
                            state = state,
                            model = model,
                            modifier = Modifier.weight(0.38f).fillMaxHeight(),
                            scrollState = playerScrollState,
                            listState = playerListState
                        )
                    }

                    PlayerBar(state = state, model = model)
                }

                state.errorMessage?.let { message ->
                    LaunchedEffect(message) {
                        kotlinx.coroutines.delay(6500)
                        model.dismissMessage()
                    }
                }
            }

            if (state.statusMessage != null || state.errorMessage != null) {
                val message = state.errorMessage ?: state.statusMessage.orEmpty()
                Surface(
                    modifier = Modifier.padding(18.dp),
                    color = if (state.errorMessage != null) Color(0xFF3A1E32) else Color(0xFF1D1B39),
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone),
                    shadowElevation = 12.dp
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { SonaraGlyph(if (state.errorMessage != null) "close" else "check", if (state.errorMessage != null) Color(0xFFFF8B9B) else Cyan, 16.dp) }
                        Text(message, color = MainText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = model::dismissMessage) { Text("Dismiss", color = AccentBright) }
                    }
                }
            }
        }

        if (showCreatePlaylist) {
            AlertDialog(
                onDismissRequest = { showCreatePlaylist = false },
                containerColor = PanelRaised,
                title = { Text("Create playlist", color = MainText) },
                text = {
                    OutlinedTextField(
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
                        colors = ButtonDefaults.buttonColors(containerColor = Accent)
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

            Spacer(Modifier.height(34.dp))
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
                },
                color = MainText,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.width(350.dp).height(54.dp),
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
            colors = ButtonDefaults.buttonColors(containerColor = AccentBright),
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
    when (state.page) {
        DesktopPage.Home -> HomeContent(state, model, scrollState)
        DesktopPage.Search -> TrackPage(
            title = "Search results",
            subtitle = if (state.searchQuery.isBlank()) "Find something to listen to." else "Results for: " + state.searchQuery,
            tracks = state.searchResults,
            loading = state.loading,
            model = model,
            emptyTitle = "Search for a song",
            emptySubtitle = "Use the search box above to explore the music catalogue.",
            listState = listState
        )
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
    }
}

@Composable
private fun HomeContent(state: DesktopUiState, model: DesktopAppModel, scrollState: ScrollState) {
    Column(
        Modifier.fillMaxSize().verticalScroll(scrollState).padding(end = 7.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(184.dp),
            color = PanelRaised,
            shape = RoundedCornerShape(28.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
        ) {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.linearGradient(listOf(Color(0xFF241747), Color(0xFF27204C), Color(0xFF123744))))
                    .padding(horizontal = 26.dp, vertical = 22.dp)
            ) {
                Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.72f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("YOUR SOUND. YOUR SPACE.", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                    Text("Find your next\nfavourite.", color = MainText, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                    Text("Discover music, build playlists and keep your favourites close.", color = MainText.copy(alpha = 0.75f), fontSize = 11.sp, maxLines = 2)
                }
                SonaraBrandmark(modifier = Modifier.align(Alignment.CenterEnd), size = 122.dp)
            }
        }
        if (state.recentlyPlayed.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Recently played", color = MainText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Pick up where you left off", color = Muted, fontSize = 10.sp)
                    }
                    Text(state.recentlyPlayed.size.toString() + " tracks", color = Muted, fontSize = 9.sp)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    state.recentlyPlayed.take(12).forEach { track -> ShelfTrackCard(track, onClick = { model.play(track, state.recentlyPlayed) }) }
                }
            }
        }
        if (state.loading && state.homeShelves.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = AccentBright) }
        } else if (state.homeShelves.isEmpty()) {
            EmptyState("Your listening space is ready", "Connect to the internet to load the music catalogue.")
        } else {
            state.homeShelves.forEach { shelf ->
                val tracks = remember(shelf) { model.tracksFromShelf(shelf) }
                if (tracks.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(shelf.title, color = MainText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                shelf.subtitle?.takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 10.sp) }
                            }
                            Text(tracks.size.toString() + " tracks", color = Muted, fontSize = 9.sp)
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            tracks.forEach { track -> ShelfTrackCard(track, onClick = { model.play(track, tracks) }) }
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun ShelfTrackCard(track: Track, onClick: () -> Unit) {
    Column(
        Modifier.width(148.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(5.dp)
    ) {
        Artwork(track.artworkUri, 138.dp, 14.dp)
        Spacer(Modifier.height(8.dp))
        Text(track.title, color = MainText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track.artist, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    listState: LazyListState
) {
    Column(Modifier.fillMaxSize().padding(end = 8.dp)) {
        Column(Modifier.padding(bottom = 18.dp)) {
            Text(title, color = MainText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            tracks.isEmpty() -> EmptyState(emptyTitle, emptySubtitle)
            else -> LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = model.state.value.currentTrack?.id == track.id,
                        isFavorite = model.state.value.favoriteTracks.any { it.id == track.id },
                        isDownloading = model.state.value.downloadingTrackId == track.id,
                        onPlay = { model.play(track, tracks) },
                        onFavorite = { model.toggleFavorite(track) },
                        onDownload = { model.download(track) },
                        playlists = model.playlistNames(),
                        onAddToPlaylist = { name -> model.addToPlaylist(track, name) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistsContent(state: DesktopUiState, model: DesktopAppModel, onCreatePlaylist: () -> Unit, listState: LazyListState) {
    val selected = state.selectedPlaylist
    Column(Modifier.fillMaxSize().padding(end = 7.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(selected ?: "Your playlists", color = MainText, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(if (selected == null) "Collections made by you." else "Your saved tracks in this playlist.", color = Muted, fontSize = 11.sp)
            }
            if (selected == null) {
                Button(onClick = onCreatePlaylist, colors = ButtonDefaults.buttonColors(containerColor = AccentBright), shape = RoundedCornerShape(14.dp)) {
                    SonaraGlyph("plus", Color(0xFF1B0A36), 16.dp)
                    Spacer(Modifier.width(7.dp))
                    Text("New playlist", color = Color(0xFF1B0A36), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            } else {
                Button(onClick = model::showPlaylists, colors = ButtonDefaults.buttonColors(containerColor = PanelRaised), shape = RoundedCornerShape(13.dp)) {
                    SonaraGlyph("back", MainText, 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("All playlists", color = MainText, fontSize = 11.sp)
                }
            }
        }
        if (selected != null) {
            val tracks = model.playlistTracks(selected)
            if (tracks.isEmpty()) EmptyState("This playlist is empty", "Add songs from your library or search results.")
            else LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(tracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = state.currentTrack?.id == track.id,
                        isFavorite = state.favoriteTracks.any { it.id == track.id },
                        isDownloading = state.downloadingTrackId == track.id,
                        onPlay = { model.play(track, tracks) },
                        onFavorite = { model.toggleFavorite(track) },
                        onDownload = { model.download(track) },
                        playlists = model.playlistNames(),
                        onAddToPlaylist = { name -> model.addToPlaylist(track, name) }
                    )
                }
            }
        } else if (state.playlists.isEmpty()) {
            EmptyState("Create your first playlist", "Collect the songs you want to come back to.")
        } else {
            LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.playlists.keys.toList(), key = { it }) { name ->
                    var menuExpanded by remember(name) { mutableStateOf(false) }
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { model.openPlaylist(name) },
                        color = Color(0xC916122B),
                        shape = RoundedCornerShape(18.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone.copy(alpha = 0.8f))
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(52.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(Accent, Fuchsia))), contentAlignment = Alignment.Center) {
                                SonaraGlyph("playlist", Color.White, 25.dp)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(name, color = MainText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text((state.playlists[name]?.size ?: 0).toString() + " tracks", color = Muted, fontSize = 10.sp)
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) { SonaraGlyph("more", Muted, 19.dp) }
                                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Delete playlist") },
                                        leadingIcon = { SonaraGlyph("close", Color(0xFFFF8B9B), 16.dp) },
                                        onClick = { model.deletePlaylist(name); menuExpanded = false }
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
private fun SettingsContent(state: DesktopUiState, model: DesktopAppModel, scrollState: ScrollState) {
    Column(Modifier.fillMaxSize().verticalScroll(scrollState).padding(end = 7.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Settings", color = MainText, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Set up Sonara for this PC.", color = Muted, fontSize = 11.sp)
        }
        SettingsCard("Music library", "Folders Sonara scans for local music files.") {
            if (state.musicFolders.isEmpty()) Text("No music folders have been added yet.", color = Muted, fontSize = 11.sp)
            state.musicFolders.forEach { folder ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    SonaraGlyph("library", Cyan, 18.dp)
                    Text(folder, color = MainText, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { model.removeMusicFolder(folder) }, modifier = Modifier.size(30.dp)) { SonaraGlyph("close", Muted, 15.dp) }
                }
            }
            Button(onClick = model::addMusicFolder, colors = ButtonDefaults.buttonColors(containerColor = AccentBright), shape = RoundedCornerShape(13.dp)) {
                SonaraGlyph("plus", Color(0xFF1B0A36), 16.dp)
                Spacer(Modifier.width(7.dp))
                Text("Add music folder", color = Color(0xFF1B0A36), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        SettingsCard("Downloads", "Downloaded audio is saved on this PC.") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SonaraGlyph("download", AccentBright, 19.dp)
                Text(System.getProperty("user.home") + "\\Music\\MN Sonara\\Downloads", color = Muted, fontSize = 11.sp)
            }
        }

        SettingsCard("App updates", "Installer integrity is checked against official MN Sonara GitHub release metadata.") {
            Text(state.updateStatusMessage ?: "Automatic checks run at most once every 24 hours.", color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Button(
                    onClick = { model.checkForUpdates(force = true) },
                    enabled = !state.updateChecking && !state.updateDownloading,
                    colors = ButtonDefaults.buttonColors(containerColor = PanelRaised),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    if (state.updateChecking) CircularProgressIndicator(Modifier.size(15.dp), color = AccentBright, strokeWidth = 2.dp)
                    else SonaraGlyph("check", AccentBright, 16.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(if (state.updateChecking) "Checking" else "Check for updates", fontSize = 11.sp)
                }
                when {
                    state.updateDownloading -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentBright)
                    state.downloadedInstaller != null -> Button(onClick = model::installUpdate, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF236657))) { Text("Install update", fontSize = 11.sp) }
                    state.availableUpdate != null -> Button(onClick = model::downloadUpdate, colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("Download " + state.availableUpdate.version, fontSize = 11.sp) }
                }
            }
        }

        SettingsCard("Playback and mixer", "Tune the sound to match your headphones and taste.") {
            Text("Output volume · " + (state.volume * 100).toInt() + "%", color = Muted, fontSize = 11.sp)
            Slider(value = state.volume, onValueChange = model::setVolume)
            Spacer(Modifier.height(4.dp))
            Text("Equalizer preset", color = MainText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DesktopEqPreset.entries.forEach { preset ->
                    Button(
                        onClick = { model.setAudioEffects(preset = preset) },
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 11.dp, vertical = 7.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (state.equalizerPreset == preset) Accent else PanelRaised, contentColor = MainText)
                    ) { Text(preset.label, fontSize = 10.sp) }
                }
            }
            Spacer(Modifier.height(7.dp))
            Text("Bass boost · " + (state.bassBoost * 100).toInt() + "%", color = Muted, fontSize = 10.sp)
            Slider(value = state.bassBoost, onValueChange = { model.setAudioEffects(bassBoost = it) })
            Text("Volume lift · " + (state.volumeLift * 100).toInt() + "%", color = Muted, fontSize = 10.sp)
            Slider(value = state.volumeLift, onValueChange = { model.setAudioEffects(volumeLift = it) })
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Spatializer", color = MainText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("VLC spatial audio filter for newly started tracks.", color = Muted, fontSize = 10.sp)
                }
                Button(onClick = { model.setAudioEffects(spatializer = !state.spatializerEnabled) }, shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = if (state.spatializerEnabled) Color(0xFF236657) else PanelRaised)) {
                    Text(if (state.spatializerEnabled) "On" else "Off", fontSize = 10.sp)
                }
            }
        }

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
}
@Composable
private fun SettingsCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        color = Color(0xC916122B),
        shape = RoundedCornerShape(21.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone.copy(alpha = 0.82f))
    ) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = MainText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 10.sp)
            Spacer(Modifier.height(9.dp))
            content()
        }
    }
}
@Composable
private fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isFavorite: Boolean,
    isDownloading: Boolean,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onDownload: () -> Unit,
    playlists: List<String> = emptyList(),
    onAddToPlaylist: (String) -> Unit = {}
) {
    var playlistMenuExpanded by remember(track.id) { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).clickable(onClick = onPlay),
        color = if (isCurrent) Color(0x7A39266D) else Color(0xA813112A),
        shape = RoundedCornerShape(17.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isCurrent) AccentBright.copy(alpha = 0.38f) else BorderTone.copy(alpha = 0.75f))
    ) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Artwork(track.artworkUri, 48.dp, 11.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(track.title, color = if (isCurrent) AccentBright else MainText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist + (track.album?.let { " · " + it } ?: ""), color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(
                color = if (track.isLocal) Color(0x2234D399) else Color(0x228B5CF6),
                shape = RoundedCornerShape(50),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (track.isLocal) Color(0x5548D9A5) else Color(0x558B5CF6))
            ) {
                Text(if (track.isLocal) "ON DEVICE" else "YOUTUBE MUSIC", color = if (track.isLocal) Cyan else AccentBright, fontSize = 8.sp, letterSpacing = 0.45.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
            }
            Text(formatTime(track.durationMs ?: 0L), color = Muted, fontSize = 10.sp, modifier = Modifier.width(40.dp))
            IconButton(onClick = onFavorite, modifier = Modifier.size(32.dp)) {
                SonaraGlyph("heart", if (isFavorite) Pink else Muted, 18.dp, filled = isFavorite)
            }
            Box {
                IconButton(onClick = { playlistMenuExpanded = true }, modifier = Modifier.size(32.dp)) { SonaraGlyph("plus", AccentBright, 18.dp) }
                DropdownMenu(expanded = playlistMenuExpanded, onDismissRequest = { playlistMenuExpanded = false }) {
                    if (playlists.isEmpty()) DropdownMenuItem(text = { Text("Create a playlist first") }, onClick = { playlistMenuExpanded = false }, enabled = false)
                    else playlists.forEach { name -> DropdownMenuItem(text = { Text(name) }, onClick = { onAddToPlaylist(name); playlistMenuExpanded = false }) }
                }
            }
            if (!track.isLocal) {
                IconButton(onClick = onDownload, enabled = !isDownloading, modifier = Modifier.size(32.dp)) {
                    if (isDownloading) CircularProgressIndicator(Modifier.size(16.dp), color = AccentBright, strokeWidth = 2.dp)
                    else SonaraGlyph("download", AccentBright, 18.dp)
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
    listState: LazyListState
) {
    val panelScrollScope = rememberCoroutineScope()
    var selectedPanel by rememberSaveable { mutableStateOf(DesktopPlayerPanel.UP_NEXT) }
    val current = state.currentTrack
    Surface(
        modifier,
        color = Color(0xD9131027),
        shape = RoundedCornerShape(27.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone.copy(alpha = 0.9f))
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                SonaraBrandmark(size = 25.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("NOW PLAYING", color = AccentBright, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("Your music, in full flow.", color = Muted, fontSize = 9.sp)
                IconButton(
                    onClick = {
                        panelScrollScope.launch {
                            if (selectedPanel == DesktopPlayerPanel.UP_NEXT) {
                                if (listState.layoutInfo.totalItemsCount > 0) listState.animateScrollToItem(0)
                            } else scrollState.animateScrollTo(0)
                        }
                    },
                    modifier = Modifier.size(28.dp)
                ) { Text("↑", color = Muted, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                IconButton(
                    onClick = {
                        panelScrollScope.launch {
                            if (selectedPanel == DesktopPlayerPanel.UP_NEXT) {
                                val last = listState.layoutInfo.totalItemsCount - 1
                                if (last >= 0) listState.animateScrollToItem(last)
                            } else scrollState.animateScrollTo(scrollState.maxValue)
                        }
                    },
                    modifier = Modifier.size(28.dp)
                ) { Text("↓", color = Muted, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                }
                if (current != null) {
                    IconButton(onClick = { model.toggleFavorite(current) }, modifier = Modifier.size(34.dp)) {
                        SonaraGlyph("heart", if (state.favoriteTracks.any { it.id == current.id }) Pink else Muted, 19.dp, filled = state.favoriteTracks.any { it.id == current.id })
                    }
                    if (!current.isLocal) {
                        IconButton(onClick = { model.download(current) }, enabled = state.downloadingTrackId != current.id, modifier = Modifier.size(34.dp)) {
                            if (state.downloadingTrackId == current.id) CircularProgressIndicator(Modifier.size(17.dp), color = AccentBright, strokeWidth = 2.dp)
                            else SonaraGlyph("download", AccentBright, 19.dp)
                        }
                    }
                }
            }

            if (current == null) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    EmptyState("Nothing playing yet", "Choose a track from Home, Search or your Library.")
                }
            } else {
                Box(Modifier.fillMaxWidth().weight(0.72f), contentAlignment = Alignment.Center) {
                    Artwork(current.artworkUri, 218.dp, 23.dp)
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(current.title, color = MainText, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(current.artist, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Slider(
                    value = if (state.durationMs > 0L) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f,
                    onValueChange = model::seek,
                    enabled = state.durationMs > 0L,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = AccentBright,
                        activeTrackColor = Accent,
                        inactiveTrackColor = Color(0xFF34304D)
                    )
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(state.positionMs), color = Muted, fontSize = 9.sp)
                    Text(formatTime(state.durationMs), color = Muted, fontSize = 9.sp)
                }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = model::toggleShuffle, modifier = Modifier.size(34.dp)) {
                        SonaraGlyph("shuffle", if (state.shuffleEnabled) AccentBright else Muted, 18.dp)
                    }
                    IconButton(onClick = model::previous, modifier = Modifier.size(38.dp)) {
                        SonaraGlyph("previous", MainText, 22.dp)
                    }
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Accent, Fuchsia)))
                            .clickable { model.togglePlayback() },
                        contentAlignment = Alignment.Center
                    ) { SonaraGlyph(if (state.isPlaying) "pause" else "play", Color.White, 25.dp) }
                    IconButton(
                        onClick = model::next,
                        enabled = state.queueIndex < state.queue.lastIndex || state.repeatMode == 2 || state.shuffleEnabled,
                        modifier = Modifier.size(38.dp)
                    ) { SonaraGlyph("next", MainText, 22.dp) }
                    IconButton(onClick = model::cycleRepeatMode, modifier = Modifier.size(34.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            SonaraGlyph("repeat", if (state.repeatMode == 0) Muted else AccentBright, 20.dp)
                            if (state.repeatMode == 1) Text("1", color = AccentBright, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd))
                        }
                    }
                }

                HorizontalDivider(color = BorderTone.copy(alpha = 0.8f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DesktopPlayerPanel.entries.forEach { panel ->
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                                .then(if (selectedPanel == panel) Modifier.background(Color(0x553C2D72)) else Modifier.background(Color.White.copy(alpha = 0.025f)))
                                .border(1.dp, if (selectedPanel == panel) Accent.copy(alpha = 0.35f) else Color.Transparent, RoundedCornerShape(13.dp))
                                .clickable { selectedPanel = panel }
                                .padding(horizontal = 5.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            SonaraGlyph(panel.glyph, if (selectedPanel == panel) AccentBright else Muted, 16.dp)
                            Spacer(Modifier.width(5.dp))
                            Text(panel.label, color = if (selectedPanel == panel) MainText else Muted, fontSize = 9.sp, fontWeight = if (selectedPanel == panel) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                        }
                    }
                }

                Box(Modifier.fillMaxWidth().weight(0.76f)) {
                    when (selectedPanel) {
                        DesktopPlayerPanel.UP_NEXT -> {
                            Column(Modifier.fillMaxSize()) {
                                Text("Playing next", color = MainText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(state.queue.size.toString() + " tracks in this queue", color = Muted, fontSize = 9.sp)
                                Spacer(Modifier.height(7.dp))
                                if (state.queue.isEmpty()) {
                                    Text("Your queue is empty.", color = Muted, fontSize = 10.sp)
                                } else {
                                    LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        items(state.queue, key = { it.id }) { track ->
                                            val isCurrent = track.id == current.id
                                            Row(
                                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                                    .background(if (isCurrent) Color(0x443F2B75) else Color.White.copy(alpha = 0.025f))
                                                    .clickable { model.play(track, state.queue) }
                                                    .padding(horizontal = 7.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Artwork(track.artworkUri, 36.dp, 8.dp)
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                    Text(track.title, color = if (isCurrent) AccentBright else MainText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(track.artist, color = Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                if (isCurrent) SonaraGlyph("sound", Cyan, 15.dp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        DesktopPlayerPanel.LYRICS -> {
                            Column(Modifier.fillMaxSize()) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Lyrics", color = MainText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    if (state.lyricsLoading) CircularProgressIndicator(Modifier.size(15.dp), color = AccentBright, strokeWidth = 2.dp)
                                }
                                Spacer(Modifier.height(6.dp))
                                when (val lyrics = state.lyrics) {
                                    is Lyrics.Synced -> {
                                        val active = Lrc.activeLine(lyrics.lines, state.positionMs)
                                        Column(Modifier.fillMaxSize().verticalScroll(scrollState), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            lyrics.lines.forEachIndexed { index, line ->
                                                Text(line.text, color = if (index == active) MainText else Muted.copy(alpha = 0.62f), fontSize = if (index == active) 14.sp else 11.sp, lineHeight = if (index == active) 20.sp else 17.sp, fontWeight = if (index == active) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).then(if (index == active) Modifier.background(Color(0x333B2B70)) else Modifier).padding(horizontal = 8.dp, vertical = 5.dp))
                                            }
                                        }
                                    }
                                    is Lyrics.Plain -> Text(lyrics.text, color = MainText.copy(alpha = 0.88f), fontSize = 11.sp, lineHeight = 18.sp, modifier = Modifier.fillMaxSize().verticalScroll(scrollState))
                                    is Lyrics.None -> Text(if (state.lyricsLoading) "Finding lyrics for this track…" else "Lyrics will appear here when available.", color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
                                }
                            }
                        }
                        DesktopPlayerPanel.MIXER -> {
                            Column(Modifier.fillMaxSize().verticalScroll(scrollState), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text("Sound", color = MainText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("Equalizer preset", color = Muted, fontSize = 10.sp)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    DesktopEqPreset.entries.forEach { preset ->
                                        Button(onClick = { model.setAudioEffects(preset = preset) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 9.dp, vertical = 5.dp), shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = if (state.equalizerPreset == preset) Accent else PanelRaised)) {
                                            Text(preset.label, fontSize = 9.sp, color = MainText)
                                        }
                                    }
                                }
                                Text("Bass boost · " + (state.bassBoost * 100).toInt() + "%", color = Muted, fontSize = 10.sp)
                                Slider(value = state.bassBoost, onValueChange = { model.setAudioEffects(bassBoost = it) })
                                Text("Volume lift · " + (state.volumeLift * 100).toInt() + "%", color = Muted, fontSize = 10.sp)
                                Slider(value = state.volumeLift, onValueChange = { model.setAudioEffects(volumeLift = it) })
                                Text("Output volume · " + (state.volume * 100).toInt() + "%", color = Muted, fontSize = 10.sp)
                                Slider(value = state.volume, onValueChange = model::setVolume)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Spatializer", color = MainText, fontSize = 11.sp)
                                    Button(onClick = { model.setAudioEffects(spatializer = !state.spatializerEnabled) }, shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = if (state.spatializerEnabled) Color(0xFF236657) else PanelRaised)) {
                                        Text(if (state.spatializerEnabled) "On" else "Off", fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun PaneScrollControls(modifier: Modifier = Modifier, onUp: () -> Unit, onDown: () -> Unit) {
    Surface(
        modifier,
        color = PanelRaised.copy(alpha = 0.96f),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Accent.copy(alpha = 0.28f)),
        shadowElevation = 10.dp
    ) {
        Column(
            Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            IconButton(onClick = onUp, modifier = Modifier.size(34.dp)) {
                Text("↑", color = AccentBright, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = BorderTone)
            IconButton(onClick = onDown, modifier = Modifier.size(34.dp)) {
                Text("↓", color = AccentBright, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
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
            Artwork(state.currentTrack?.artworkUri, 48.dp, 12.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(state.currentTrack?.title ?: "Your music is waiting", color = MainText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.currentTrack?.artist ?: "Choose a track to begin", color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier.size(43.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Accent, Fuchsia)))
                    .clickable(enabled = state.currentTrack != null || state.libraryTracks.isNotEmpty() || state.searchResults.isNotEmpty()) { model.togglePlayback() },
                contentAlignment = Alignment.Center
            ) {
                SonaraGlyph(if (state.isPlaying) "pause" else "play", Color.White, 20.dp)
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
private fun Artwork(url: String?, size: Dp, radius: Dp) {
    var image by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        image = if (url.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                val connection = URI(url).toURL().openConnection().apply {
                    connectTimeout = 6500
                    readTimeout = 6500
                }
                connection.getInputStream().use { ImageIO.read(it)?.toComposeImageBitmap() }
            }.getOrNull()
        }
    }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(listOf(Color(0xFF34265E), Color(0xFF233D57), Color(0xFF24334A))))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center
    ) {
        if (image != null) Image(image!!, contentDescription = "Album artwork", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else SonaraBrandmark(size = (size.value * 0.40f).dp)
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
