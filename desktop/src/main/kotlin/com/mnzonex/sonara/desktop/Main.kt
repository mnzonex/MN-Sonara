package com.mnzonex.sonara.desktop

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.feature.player.lyrics.Lrc
import com.mnzonex.sonara.feature.player.lyrics.Lyrics
import java.net.URI
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Canvas = Color(0xFF0B0D16)
private val Panel = Color(0xFF131725)
private val PanelRaised = Color(0xFF1A2031)
private val Accent = Color(0xFF8E73FF)
private val AccentBright = Color(0xFFB3A4FF)
private val Cyan = Color(0xFF65D8E8)
private val Muted = Color(0xFF929BB0)
private val MainText = Color(0xFFF3F3FA)
private val BorderTone = Color(0x24FFFFFF)

fun main() = application {
    val model = remember { DesktopAppModel() }
    val windowState = rememberWindowState(width = 1480.dp, height = 920.dp)
    Window(
        onCloseRequest = {
            model.close()
            exitApplication()
        },
        title = "MN Sonara",
        state = windowState,
        resizable = true
    ) {
        SonaraDesktopApp(model)
    }
}

@Composable
fun SonaraDesktopApp(model: DesktopAppModel) {
    val state by model.state.collectAsState()
    var showCreatePlaylist by rememberSaveable { mutableStateOf(false) }
    var newPlaylistName by rememberSaveable { mutableStateOf("") }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AccentBright,
            onPrimary = Color(0xFF171324),
            secondary = Cyan,
            background = Canvas,
            surface = Panel,
            onSurface = MainText,
            onBackground = MainText,
            error = Color(0xFFFF7188)
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Canvas) {
            Row(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF101322), Canvas, Color(0xFF101827))
                        )
                    )
            ) {
                Sidebar(
                    selected = state.page,
                    onSelect = model::navigate,
                    modifier = Modifier.width(218.dp).fillMaxHeight()
                )

                Column(Modifier.weight(1f).fillMaxHeight()) {
                    TopBar(
                        query = state.searchQuery,
                        onQueryChange = model::updateSearchQuery,
                        onSearch = model::search,
                        onCreatePlaylist = { showCreatePlaylist = true }
                    )

                    Row(
                        Modifier.weight(1f).fillMaxWidth().padding(start = 20.dp, end = 18.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            MainContent(
                                state = state,
                                model = model,
                                onCreatePlaylist = { showCreatePlaylist = true }
                            )
                        }
                        NowPlayingPanel(
                            state = state,
                            modifier = Modifier.width(320.dp).fillMaxHeight()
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
                    color = if (state.errorMessage != null) Color(0xFF4B2535) else Color(0xFF202A40),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone),
                    shadowElevation = 12.dp
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(if (state.errorMessage != null) "!" else "✓", color = if (state.errorMessage != null) Color(0xFFFF8FA2) else Cyan, fontWeight = FontWeight.Bold)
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
    Column(
        modifier
            .background(Color(0xD90D111E))
            .border(width = 1.dp, color = BorderTone)
            .padding(horizontal = 14.dp, vertical = 22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Accent, Color(0xFF4EC9E4)))),
                contentAlignment = Alignment.Center
            ) {
                Text("S", color = Color.White, fontWeight = FontWeight.Black, fontSize = 24.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("SONARA", color = MainText, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Text("MUSIC PLAYER", color = Muted, fontSize = 9.sp, letterSpacing = 1.4.sp)
            }
        }

        Spacer(Modifier.height(38.dp))
        Text("YOUR SPACE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 10.dp, bottom = 12.dp))

        val navItems = listOf(
            DesktopPage.Home to "⌂",
            DesktopPage.Search to "⌕",
            DesktopPage.Library to "♫",
            DesktopPage.Favorites to "♡",
            DesktopPage.Playlists to "▤",
            DesktopPage.Downloads to "↓"
        )
        navItems.forEach { (page, symbol) ->
            NavigationItem(
                page = page,
                symbol = symbol,
                selected = selected == page,
                onClick = { onSelect(page) }
            )
        }

        Spacer(Modifier.weight(1f))
        HorizontalDivider(color = BorderTone)
        Spacer(Modifier.height(14.dp))
        NavigationItem(
            page = DesktopPage.Settings,
            symbol = "⚙",
            selected = selected == DesktopPage.Settings,
            onClick = { onSelect(DesktopPage.Settings) }
        )
        Spacer(Modifier.height(18.dp))
        Text("Developed by", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(start = 10.dp))
        Text("MN ZONEX Dev.", color = AccentBright, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp, top = 3.dp))
    }
}

@Composable
private fun NavigationItem(page: DesktopPage, symbol: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) Brush.horizontalGradient(listOf(Color(0x553F3772), Color(0x223B4B70))) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(symbol, color = if (selected) AccentBright else Muted, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        Text(page.label, color = if (selected) MainText else Color(0xFFB5BDCE), fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        if (selected) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(5.dp).clip(CircleShape).background(Cyan))
        }
    }
}

@Composable
private fun TopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onCreatePlaylist: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(82.dp).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text("Your sound. Your space.", color = MainText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("Listen to what moves you.", color = Muted, fontSize = 11.sp)
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.width(360.dp).height(54.dp),
            singleLine = true,
            placeholder = { Text("Search songs, artists…", fontSize = 12.sp, color = Muted) },
            leadingIcon = { Text("⌕", color = Muted, fontSize = 21.sp) },
            colors = inputColors(),
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() })
        )
        Button(
            onClick = onSearch,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent),
            modifier = Modifier.height(48.dp)
        ) { Text("Search", color = Color.White, fontSize = 12.sp) }
        TextButton(onClick = onCreatePlaylist) {
            Text("+ Playlist", color = AccentBright, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MainContent(
    state: DesktopUiState,
    model: DesktopAppModel,
    onCreatePlaylist: () -> Unit
) {
    when (state.page) {
        DesktopPage.Home -> HomeContent(state, model)
        DesktopPage.Search -> TrackPage(
            title = "Search results",
            subtitle = if (state.searchQuery.isBlank()) "Find something to listen to." else "Results for “" + state.searchQuery + "”",
            tracks = state.searchResults,
            loading = state.loading,
            model = model,
            emptyTitle = "Search for a song",
            emptySubtitle = "Use the search box above to explore the music catalogue."
        )
        DesktopPage.Library -> TrackPage(
            title = "Your library",
            subtitle = state.libraryTracks.size.toString() + " tracks on this PC",
            tracks = state.libraryTracks,
            model = model,
            emptyTitle = "Your music starts here",
            emptySubtitle = "Add a folder from Settings to scan your local music."
        )
        DesktopPage.Favorites -> TrackPage(
            title = "Liked songs",
            subtitle = state.favoriteTracks.size.toString() + " saved favourites",
            tracks = state.favoriteTracks,
            model = model,
            emptyTitle = "No favourites yet",
            emptySubtitle = "Tap the heart on any song to keep it here."
        )
        DesktopPage.Downloads -> TrackPage(
            title = "Downloads",
            subtitle = "Offline music saved on this PC",
            tracks = state.downloads,
            model = model,
            emptyTitle = "No downloads yet",
            emptySubtitle = "Download tracks from search to keep them available offline."
        )
        DesktopPage.Playlists -> PlaylistsContent(state, model, onCreatePlaylist)
        DesktopPage.Settings -> SettingsContent(state, model)
    }
}

@Composable
private fun HomeContent(state: DesktopUiState, model: DesktopAppModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(end = 8.dp, bottom = 18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Discover", color = MainText, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("A little inspiration for your next listening session.", color = Muted, fontSize = 12.sp)
            }
            TextButton(onClick = model::loadHome) { Text("↻ Refresh", color = AccentBright) }
        }
        Spacer(Modifier.height(20.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().height(150.dp),
            shape = RoundedCornerShape(20.dp),
            color = PanelRaised,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone)
        ) {
            Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFF28204C), Color(0xFF182F43), Color(0xFF172031)))).padding(24.dp)) {
                Column(Modifier.align(Alignment.CenterStart)) {
                    Text("YOUR MUSIC, IN FLOW", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Find your next favourite.", color = MainText, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Search, play and build your own soundtrack.", color = Color(0xFFCFD4E5), fontSize = 12.sp)
                }
                Text("♫", modifier = Modifier.align(Alignment.CenterEnd).padding(end = 28.dp), color = Color(0x558F7AFF), fontSize = 86.sp)
            }
        }

        if (state.recentlyPlayed.isNotEmpty()) {
            Column(Modifier.padding(top = 22.dp, bottom = 22.dp)) {
                Text("Recently played", color = MainText, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    state.recentlyPlayed.take(12).forEach { track ->
                        ShelfTrackCard(track, onClick = { model.play(track, state.recentlyPlayed) })
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        if (state.loading && state.homeShelves.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
        } else if (state.homeShelves.isEmpty()) {
            EmptyState("Your listening space is ready", "Connect to the internet to load the music catalogue.")
        } else {
            state.homeShelves.forEach { shelf ->
                val tracks = remember(shelf) { model.tracksFromShelf(shelf) }
                if (tracks.isNotEmpty()) {
                    Column(Modifier.padding(bottom = 24.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(shelf.title, color = MainText, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                                shelf.subtitle?.takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 11.sp) }
                            }
                            Text(tracks.size.toString() + " tracks", color = Muted, fontSize = 10.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            tracks.forEach { track ->
                                ShelfTrackCard(track, onClick = { model.play(track, tracks) })
                            }
                        }
                    }
                }
            }
        }

        Text("Made for your listening flow", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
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
    loading: Boolean = false
) {
    Column(Modifier.fillMaxSize().padding(end = 8.dp)) {
        Column(Modifier.padding(bottom = 18.dp)) {
            Text(title, color = MainText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            tracks.isEmpty() -> EmptyState(emptyTitle, emptySubtitle)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
private fun PlaylistsContent(state: DesktopUiState, model: DesktopAppModel, onCreatePlaylist: () -> Unit) {
    val selected = state.selectedPlaylist
    Column(Modifier.fillMaxSize().padding(end = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(selected ?: "Your playlists", color = MainText, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text(if (selected == null) "Collections made by you." else "Your saved tracks in this playlist.", color = Muted, fontSize = 12.sp)
            }
            if (selected == null) {
                Button(onClick = onCreatePlaylist, colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("+ New playlist") }
            } else {
                TextButton(onClick = model::showPlaylists) { Text("← All playlists", color = AccentBright) }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (selected != null) {
            val tracks = model.playlistTracks(selected)
            if (tracks.isEmpty()) EmptyState("This playlist is empty", "Add songs from your library or search results.")
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.playlists.keys.toList()) { name ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { model.openPlaylist(name) },
                        color = Panel,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone)
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Accent, Color(0xFF346B85)))), contentAlignment = Alignment.Center) {
                                Text("♫", color = Color.White, fontSize = 23.sp)
                            }
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(name, color = MainText, fontWeight = FontWeight.SemiBold)
                                Text((state.playlists[name]?.size ?: 0).toString() + " tracks", color = Muted, fontSize = 11.sp)
                            }
                            TextButton(onClick = { model.deletePlaylist(name) }) { Text("Delete", color = Color(0xFFE88A9A)) }
                            Text("›", color = Muted, fontSize = 24.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsContent(state: DesktopUiState, model: DesktopAppModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(end = 8.dp)) {
        Text("Settings", color = MainText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Set up Sonara for this PC.", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(20.dp))
        SettingsCard(title = "Music library", subtitle = "Folders Sonara scans for audio files.") {
            state.musicFolders.forEach { folder ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("▱", color = Cyan, fontSize = 18.sp)
                    Text(folder, color = MainText, fontSize = 11.sp, modifier = Modifier.weight(1f).padding(horizontal = 10.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { model.removeMusicFolder(folder) }) { Text("Remove", color = Color(0xFFE88A9A), fontSize = 11.sp) }
                }
            }
            Button(onClick = model::addMusicFolder, colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("+ Add folder") }
        }
        Spacer(Modifier.height(14.dp))
        SettingsCard(title = "Downloads", subtitle = "Downloaded audio is saved on this PC.") {
            Text(System.getProperty("user.home") + "\\Music\\MN Sonara\\Downloads", color = Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(14.dp))
        SettingsCard(title = "App updates", subtitle = "Installer integrity is checked against official MN Sonara GitHub release metadata.") {
            Text(
                state.updateStatusMessage ?: "Automatic checks run at most once every 24 hours.",
                color = Muted,
                fontSize = 11.sp,
                lineHeight = 17.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { model.checkForUpdates(force = true) },
                    enabled = !state.updateChecking && !state.updateDownloading,
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) {
                    Text(if (state.updateChecking) "Checking…" else "Check for updates")
                }
                when {
                    state.updateDownloading -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = AccentBright
                    )
                    state.downloadedInstaller != null -> Button(
                        onClick = model::installUpdate,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF246B62))
                    ) { Text("Install update") }
                    state.availableUpdate != null -> Button(
                        onClick = model::downloadUpdate,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF246B62))
                    ) { Text("Download ${state.availableUpdate.version}") }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        SettingsCard(title = "Playback and mixer", subtitle = "Desktop audio controls. Mixer settings are saved on this PC.") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Volume", color = Muted, fontSize = 12.sp)
                Slider(value = state.volume, onValueChange = model::setVolume, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                Text((state.volume * 100).toInt().toString() + "%", color = MainText, fontSize = 11.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text("Equalizer preset", color = MainText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DesktopEqPreset.entries.forEach { preset ->
                    Button(
                        onClick = { model.setAudioEffects(preset = preset) },
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.equalizerPreset == preset) Accent else PanelRaised,
                            contentColor = MainText
                        )
                    ) { Text(preset.label, fontSize = 10.sp) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bass boost", color = Muted, fontSize = 11.sp)
                Slider(
                    value = state.bassBoost,
                    onValueChange = { model.setAudioEffects(bassBoost = it) },
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                )
                Text((state.bassBoost * 100).toInt().toString() + "%", color = MainText, fontSize = 10.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Volume lift", color = Muted, fontSize = 11.sp)
                Slider(
                    value = state.volumeLift,
                    onValueChange = { model.setAudioEffects(volumeLift = it) },
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                )
                Text((state.volumeLift * 100).toInt().toString() + "%", color = MainText, fontSize = 10.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Spatializer", color = MainText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("VLC spatial audio filter · applies to newly started tracks.", color = Muted, fontSize = 10.sp)
                }
                Button(
                    onClick = { model.setAudioEffects(spatializer = !state.spatializerEnabled) },
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.spatializerEnabled) Color(0xFF246B62) else PanelRaised
                    )
                ) { Text(if (state.spatializerEnabled) "On" else "Off", fontSize = 11.sp) }
            }
        }
        Spacer(Modifier.height(14.dp))
        SettingsCard(title = "About MN Sonara", subtitle = "Desktop edition · ${DesktopBuildInfo.version}") {
            Text("Music discovery and streaming use an unofficial YouTube Music integration. Sonara is not affiliated with or endorsed by YouTube.", color = Muted, fontSize = 11.sp)
            Text("Developed by MN ZONEX Dev.", color = AccentBright, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SettingsCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        color = Panel,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(title, color = MainText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(14.dp))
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
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onPlay),
        color = if (isCurrent) Color(0xFF22213A) else Panel,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isCurrent) Color(0x665F55A0) else BorderTone)
    ) {
        Row(
            Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Artwork(track.artworkUri, 48.dp, 9.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(track.title, color = if (isCurrent) AccentBright else MainText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist + (track.album?.let { " · $it" } ?: ""), color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(if (track.isLocal) "LOCAL" else "YOUTUBE MUSIC", color = if (track.isLocal) Cyan else Muted, fontSize = 8.sp, letterSpacing = 0.7.sp)
            Text(formatTime(track.durationMs ?: 0), color = Muted, fontSize = 10.sp, modifier = Modifier.width(42.dp))
            TextButton(onClick = onFavorite) { Text(if (isFavorite) "♥" else "♡", color = if (isFavorite) Color(0xFFFF86A6) else Muted, fontSize = 18.sp) }
            Box {
                TextButton(onClick = { playlistMenuExpanded = true }) {
                    Text("+", color = AccentBright, fontSize = 17.sp)
                }
                DropdownMenu(
                    expanded = playlistMenuExpanded,
                    onDismissRequest = { playlistMenuExpanded = false }
                ) {
                    if (playlists.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Create a playlist first") },
                            onClick = { playlistMenuExpanded = false },
                            enabled = false
                        )
                    } else {
                        playlists.forEach { name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    onAddToPlaylist(name)
                                    playlistMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
            if (!track.isLocal) {
                TextButton(onClick = onDownload, enabled = !isDownloading) {
                    Text(if (isDownloading) "…" else "↓", color = AccentBright, fontSize = 16.sp)
                }
            }
            Text(if (isCurrent) "●" else "▶", color = if (isCurrent) Cyan else Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun NowPlayingPanel(state: DesktopUiState, modifier: Modifier = Modifier) {
    Surface(
        modifier,
        color = Color(0xCC141A29),
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone)
    ) {
        Column(Modifier.fillMaxSize().padding(17.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("NOW PLAYING", color = Muted, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.5.sp)
                Text("♫", color = AccentBright, fontSize = 18.sp)
            }
            Spacer(Modifier.height(26.dp))
            Artwork(state.currentTrack?.artworkUri, 222.dp, 19.dp)
            Spacer(Modifier.height(20.dp))
            Text(state.currentTrack?.title ?: "Nothing playing", color = MainText, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(state.currentTrack?.artist ?: "Choose a track to begin", color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(24.dp))
            HorizontalDivider(color = BorderTone)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("LYRICS", color = Muted, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.5.sp)
                Text(if (state.lyricsLoading) "Loading…" else when (state.lyrics) {
                    is Lyrics.Synced -> "SYNCED"
                    is Lyrics.Plain -> "PLAIN"
                    is Lyrics.None -> ""
                }, color = Cyan, fontSize = 9.sp)
            }
            Spacer(Modifier.height(12.dp))
            when (val lyrics = state.lyrics) {
                is Lyrics.Synced -> {
                    val active = Lrc.activeLine(lyrics.lines, state.positionMs)
                    val start = (active - 2).coerceAtLeast(0)
                    val end = (active + 5).coerceAtMost(lyrics.lines.size)
                    lyrics.lines.subList(start, end).forEachIndexed { index, line ->
                        val actual = start + index
                        Text(
                            line.text,
                            color = if (actual == active) AccentBright else Muted,
                            fontSize = if (actual == active) 14.sp else 11.sp,
                            fontWeight = if (actual == active) FontWeight.SemiBold else FontWeight.Normal,
                            lineHeight = 19.sp,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                        )
                    }
                    if (lyrics.lines.isEmpty()) Text("Lyrics not available.", color = Muted, fontSize = 11.sp)
                }
                is Lyrics.Plain -> {
                    Text(lyrics.text, color = Color(0xFFCFD4E3), fontSize = 11.sp, lineHeight = 18.sp, modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()))
                }
                is Lyrics.None -> {
                    Text(
                        if (state.lyricsLoading) "Finding lyrics for this track…" else "Lyrics will appear here when available.",
                        color = Muted, fontSize = 11.sp, lineHeight = 18.sp, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            state.currentTrack?.let {
                Text(it.sourceId.replace('_', ' ').uppercase(), color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
private fun PlayerBar(state: DesktopUiState, model: DesktopAppModel) {
    Surface(
        Modifier.fillMaxWidth().height(104.dp),
        color = Color(0xF20E1320),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderTone)
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Artwork(state.currentTrack?.artworkUri, 54.dp, 10.dp)
                Column(Modifier.weight(1f)) {
                    Text(state.currentTrack?.title ?: "Select a track", color = MainText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(state.currentTrack?.artist ?: "Your music is waiting", color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Column(Modifier.weight(1.65f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    PlayerControl("|◀", onClick = model::previous)
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(Accent).clickable { model.togglePlayback() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (state.isPlaying) "Ⅱ" else "▶", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                    PlayerControl("▶|", onClick = model::next)
                }
                Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(formatTime(state.positionMs), color = Muted, fontSize = 9.sp)
                    Slider(
                        value = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f,
                        onValueChange = model::seek,
                        enabled = state.durationMs > 0,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        colors = androidx.compose.material3.SliderDefaults.colors(
                            thumbColor = AccentBright,
                            activeTrackColor = Accent,
                            inactiveTrackColor = Color(0xFF343B50)
                        )
                    )
                    Text(formatTime(state.durationMs), color = Muted, fontSize = 9.sp)
                }
            }

            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                Text("◖))", color = Muted, fontSize = 15.sp)
                Slider(
                    value = state.volume,
                    onValueChange = model::setVolume,
                    modifier = Modifier.width(110.dp).padding(horizontal = 8.dp),
                    colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = AccentBright, activeTrackColor = Accent, inactiveTrackColor = Color(0xFF343B50))
                )
                Text((state.volume * 100).toInt().toString() + "%", color = Muted, fontSize = 10.sp, modifier = Modifier.width(30.dp))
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
                URI(url).toURL().openStream().use { stream -> ImageIO.read(stream)?.toComposeImageBitmap() }
            }.getOrNull()
        }
    }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(listOf(Color(0xFF342A61), Color(0xFF174456), Color(0xFF27334F))))
            .border(1.dp, BorderTone, RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center
    ) {
        if (image != null) {
            Image(image!!, contentDescription = "Album artwork", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text("♫", color = Color(0xFFB3A5FF), fontSize = (size.value * 0.34f).sp, fontWeight = FontWeight.Light)
        }
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF252543)), contentAlignment = Alignment.Center) {
                Text("♫", color = AccentBright, fontSize = 31.sp)
            }
            Spacer(Modifier.height(15.dp))
            Text(title, color = MainText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(5.dp))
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
