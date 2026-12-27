package com.mnzonex.sonara.feature.home

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.IconButton
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mnzonex.sonara.R
import com.mnzonex.sonara.core.player.PlaybackSnapshot
import com.mnzonex.sonara.core.database.DownloadEntity
import com.mnzonex.sonara.domain.model.MusicPlaylist
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.feature.player.PlayerGlyph
import com.mnzonex.sonara.core.designsystem.theme.GlassChip
import com.mnzonex.sonara.core.designsystem.theme.GlassPanel
import com.mnzonex.sonara.core.designsystem.theme.GlassSectionTitle
import com.mnzonex.sonara.core.designsystem.theme.GlassGlyphButton
import com.mnzonex.sonara.core.designsystem.theme.GradientCircleButton
import com.mnzonex.sonara.core.designsystem.theme.SonaraGlyph
import com.mnzonex.sonara.core.designsystem.theme.SonaraSearchField
import com.mnzonex.sonara.feature.player.TrackArtwork
import kotlinx.coroutines.flow.flowOf

private enum class LibrarySection(val label: String) {
    SONGS("Songs"),
    FAVORITES("Favorites"),
    DOWNLOADED("Downloads"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    FOLDERS("Folders"),
    GENRES("Genres"),
    RECENT("Recently played"),
    MOST_PLAYED("Most played"),
    RECENTLY_ADDED("Recently added"),
    DUPLICATES("Duplicates"),
    PLAYLISTS("Playlists")
}

private enum class LibrarySort(val label: String) {
    TITLE_AZ("Title A-Z"),
    TITLE_ZA("Title Z-A"),
    ARTIST("Artist"),
    RECENTLY_PLAYED("Recently played"),
    RECENTLY_ADDED("Recently added"),
    DURATION("Duration"),
    MOST_PLAYED("Most played")
}

private data class LibraryCollection(
    val title: String,
    val subtitle: String,
    val tracks: List<Track>
)

@Composable
fun LibraryScreen(
    viewModel: HomeViewModel,
    onOpenNowPlaying: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var selectedSection by remember { mutableStateOf(LibrarySection.SONGS) }
    var selectedCollection by remember { mutableStateOf<LibraryCollection?>(null) }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var localSearchQuery by remember { mutableStateOf("") }
    var showLibrarySearch by remember { mutableStateOf(false) }
    var librarySort by remember { mutableStateOf(LibrarySort.TITLE_AZ) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var playlistNameDraft by remember { mutableStateOf("") }
    var editingPlaylist by remember { mutableStateOf<MusicPlaylist?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var pendingLocalRename by remember { mutableStateOf<Track?>(null) }
    var localRenameDraft by remember { mutableStateOf("") }
    var renameApprovalTrack by remember { mutableStateOf<Track?>(null) }
    var renameApprovalDraft by remember { mutableStateOf("") }
    var browseMenuExpanded by remember { mutableStateOf(false) }
    var pendingDownloadRemoval by remember { mutableStateOf<DownloadEntity?>(null) }

    val localRenameApprovalLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val track = renameApprovalTrack
        renameApprovalTrack = null
        if (result.resultCode == Activity.RESULT_OK && track != null) {
            viewModel.renameLocalTrack(track.id, renameApprovalDraft)
        }
    }

    val favoriteTracks by viewModel.favoriteTracks.collectAsStateWithLifecycle()
    val downloadedTracks by viewModel.downloadedTracks.collectAsStateWithLifecycle()
    val downloadRecords by viewModel.downloadRecords.collectAsStateWithLifecycle()
    val activeDownloadRecords = remember(downloadRecords) {
        downloadRecords.filter { it.state != DownloadEntity.COMPLETE }
    }
    val recentlyPlayedTracks by viewModel.recentlyPlayedTracks.collectAsStateWithLifecycle()
    val mostPlayedTracks by viewModel.mostPlayedTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistMemberships by viewModel.playlistMemberships.collectAsStateWithLifecycle()
    val playlistTracksFlow = remember(selectedPlaylistId) {
        selectedPlaylistId?.let(viewModel::observePlaylistTracks) ?: flowOf(emptyList())
    }
    val selectedPlaylistTracks by playlistTracksFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val visibleTracks = if (state.hasAudioAccess) state.tracks else emptyList()
    val visibleFavoriteTracks = remember(favoriteTracks, state.hasAudioAccess) {
        favoriteTracks.filter { !it.isLocal || state.hasAudioAccess }
    }
    val favoriteTrackIds = remember(visibleFavoriteTracks) {
        visibleFavoriteTracks.mapTo(HashSet(visibleFavoriteTracks.size)) { it.id }
    }
    // Online favorites belong to Sonara's own Library and do not depend on MediaStore access.
    val savedOnlineTracks = remember(visibleFavoriteTracks) {
        visibleFavoriteTracks.filterNot(Track::isLocal)
    }
    val hasLibraryContent = visibleTracks.isNotEmpty() ||
        savedOnlineTracks.isNotEmpty() || downloadedTracks.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Your library",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.85).sp
                )
                Text(
                    "YOUR MUSIC, ALWAYS",
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.84f),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
            }
            Spacer(Modifier.weight(1f))
            GlassGlyphButton(
                onClick = { showLibrarySearch = !showLibrarySearch },
                glyph = if (showLibrarySearch) "close" else "search",
                size = 44.dp,
                glyphSize = 20.dp
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "ON THIS DEVICE",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = when {
                        state.hasAudioAccess && savedOnlineTracks.isNotEmpty() ->
                            "${state.tracks.size} on device | ${savedOnlineTracks.size} saved"
                        state.hasAudioAccess -> "${state.tracks.size} tracks"
                        savedOnlineTracks.isNotEmpty() -> "${savedOnlineTracks.size} saved online"
                        else -> "0 tracks"
                    },
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                    fontSize = 13.sp
                )
            }

            if (state.isScanning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Updating",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (showLibrarySearch || localSearchQuery.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SonaraSearchField(
                    value = localSearchQuery,
                    onValueChange = { localSearchQuery = it },
                    placeholder = "Find songs, artists or albums",
                    modifier = Modifier.weight(1f)
                )
                Box {
                    GlassGlyphButton(
                        onClick = { browseMenuExpanded = true },
                        glyph = "library",
                        size = 50.dp,
                        glyphSize = 21.dp
                    )
                    DropdownMenu(
                        expanded = browseMenuExpanded,
                        onDismissRequest = { browseMenuExpanded = false }
                    ) {
                        LibrarySection.entries
                            .filterNot { it == LibrarySection.SONGS || it == LibrarySection.DOWNLOADED }
                            .forEach { section ->
                                DropdownMenuItem(
                                    text = { Text(section.label) },
                                    onClick = {
                                        selectedSection = section
                                        librarySort = when (section) {
                                            LibrarySection.RECENT -> LibrarySort.RECENTLY_PLAYED
                                            LibrarySection.MOST_PLAYED -> LibrarySort.MOST_PLAYED
                                            LibrarySection.RECENTLY_ADDED -> LibrarySort.RECENTLY_ADDED
                                            else -> LibrarySort.TITLE_AZ
                                        }
                                        browseMenuExpanded = false
                                    }
                                )
                            }
                    }
                }
            }
        }
        Spacer(Modifier.height(11.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibrarySourceOption(
                "On device",
                R.drawable.ph_music_note,
                selectedSection == LibrarySection.SONGS,
                Modifier.weight(1f)
            ) { selectedSection = LibrarySection.SONGS }
            LibrarySourceOption(
                "Downloads",
                R.drawable.ph_download_simple,
                selectedSection == LibrarySection.DOWNLOADED,
                Modifier.weight(1f)
            ) { selectedSection = LibrarySection.DOWNLOADED }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("SORT BY", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
            Spacer(Modifier.weight(1f))
            Box {
                TextButton(onClick = { sortMenuExpanded = true }) { Text(librarySort.label) }
                DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                    LibrarySort.entries.forEach { option ->
                        DropdownMenuItem(text = { Text(option.label) }, onClick = { librarySort = option; sortMenuExpanded = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))

        val normalizedQuery = localSearchQuery.trim()
        val searchedPlaylists = remember(playlists, normalizedQuery) {
            playlists.filter { playlist ->
                normalizedQuery.isBlank() || playlist.name.contains(normalizedQuery, ignoreCase = true)
            }
        }
        val searchedTracks = remember(visibleTracks, normalizedQuery, librarySort) {
            visibleTracks.filter { track ->
                normalizedQuery.isBlank() ||
                    track.title.contains(normalizedQuery, ignoreCase = true) ||
                    track.artist.contains(normalizedQuery, ignoreCase = true) ||
                    track.album.orEmpty().contains(normalizedQuery, ignoreCase = true) ||
                    track.folderName.orEmpty().contains(normalizedQuery, ignoreCase = true) ||
                    track.fileName.orEmpty().contains(normalizedQuery, ignoreCase = true) ||
                    track.genre.orEmpty().contains(normalizedQuery, ignoreCase = true)
            }.sortedForLibrary(librarySort)
        }

        if (!hasLibraryContent) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    state.isScanning -> {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Finding your music",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    state.message != null -> {
                        Text(
                            text = if (state.hasAudioAccess) {
                                "Your music is almost home"
                            } else {
                                "Allow music access"
                            },
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = state.message.orEmpty(),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                        if (!state.hasAudioAccess) {
                            TextButton(
                                onClick = {
                                    val settingsIntent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                                    ).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    context.startActivity(settingsIntent)
                                }
                            ) {
                                Text("Open app settings")
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "Your library is ready",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Sonara is looking for music on this device.",
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            if (state.hasAudioAccess || savedOnlineTracks.isEmpty()) {
                state.message?.let { message ->
                    Text(
                    text = message,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
            }

            when (selectedSection) {
                LibrarySection.ARTISTS,
                LibrarySection.ALBUMS,
                LibrarySection.FOLDERS,
                LibrarySection.GENRES,
                LibrarySection.DUPLICATES -> {
                    val collections = remember(searchedTracks, selectedSection) {
                        buildLibraryCollections(searchedTracks, selectedSection)
                    }
                    if (collections.isEmpty()) {
                        LibraryEmptyMessage(
                            when (selectedSection) {
                                LibrarySection.GENRES -> "No genre tags were found in this music library."
                                LibrarySection.DUPLICATES -> "No duplicate songs were detected."
                                LibrarySection.ALBUMS -> "Album information is not available yet."
                                LibrarySection.FOLDERS -> "No folders were found."
                                else -> "No artists were found."
                            }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(collections, key = { it.title + it.subtitle }) { collection ->
                                LibraryCollectionRow(collection) {
                                    selectedCollection = collection
                                }
                            }
                        }
                    }
                }

                LibrarySection.PLAYLISTS -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(onClick = {
                                playlistNameDraft = ""
                                showCreatePlaylist = true
                            }) {
                                Text("New playlist")
                            }
                        }
                        when {
                            playlists.isEmpty() -> {
                                LibraryEmptyMessage("Create a playlist to collect the songs you love.")
                            }
                            searchedPlaylists.isEmpty() -> {
                                LibraryEmptyMessage("No playlists match your search.")
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(searchedPlaylists, key = { it.id }) { playlist ->
                                        PlaylistRow(
                                            playlist = playlist,
                                            onOpen = { selectedPlaylistId = playlist.id },
                                            onRename = {
                                                editingPlaylist = playlist
                                                renameDraft = playlist.name
                                            },
                                            onDelete = { viewModel.deletePlaylist(playlist.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    val sectionTracks = remember(
                        selectedSection,
                        searchedTracks,
                        visibleFavoriteTracks,
                        downloadedTracks,
                        recentlyPlayedTracks,
                        mostPlayedTracks,
                        visibleTracks,
                        normalizedQuery,
                        librarySort,
                        favoriteTrackIds
                    ) {
                        val sourceTracks = when (selectedSection) {
                            LibrarySection.FAVORITES -> visibleFavoriteTracks
                            LibrarySection.DOWNLOADED -> downloadedTracks
                            LibrarySection.RECENT -> recentlyPlayedTracks
                            LibrarySection.MOST_PLAYED -> mostPlayedTracks
                            LibrarySection.RECENTLY_ADDED -> visibleTracks
                                .sortedByDescending { it.dateAddedSeconds }
                            // searchedTracks is already filtered and sorted above.
                            else -> searchedTracks
                        }
                        val filteredAndSorted = if (selectedSection == LibrarySection.SONGS) {
                            searchedTracks
                        } else {
                            sourceTracks.filter { track ->
                                normalizedQuery.isBlank() ||
                                    track.title.contains(normalizedQuery, ignoreCase = true) ||
                                    track.artist.contains(normalizedQuery, ignoreCase = true) ||
                                    track.album.orEmpty().contains(normalizedQuery, ignoreCase = true) ||
                                    track.folderName.orEmpty().contains(normalizedQuery, ignoreCase = true) ||
                                    track.fileName.orEmpty().contains(normalizedQuery, ignoreCase = true) ||
                                    track.genre.orEmpty().contains(normalizedQuery, ignoreCase = true)
                            }.sortedForLibrary(librarySort)
                        }
                        filteredAndSorted.map { track ->
                            if (track.isLocal) track
                            else track.copy(isFavorite = track.id in favoriteTrackIds)
                        }
                    }
                    val visibleActiveDownloads = if (selectedSection == LibrarySection.DOWNLOADED) {
                        activeDownloadRecords
                    } else {
                        emptyList()
                    }
                    if (sectionTracks.isEmpty() && visibleActiveDownloads.isEmpty()) {
                        LibraryEmptyMessage(
                            when (selectedSection) {
                                LibrarySection.FAVORITES -> "Songs you mark as favorites will appear here."
                                LibrarySection.DOWNLOADED -> "Your offline songs will appear here after a download finishes."
                                LibrarySection.RECENT -> "Songs you play will appear here."
                                LibrarySection.MOST_PLAYED -> "Your most played songs will appear here."
                                LibrarySection.RECENTLY_ADDED -> "Newly added songs will appear here."
                                else -> "No songs found."
                            }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            if (visibleActiveDownloads.isNotEmpty()) {
                                item {
                                    Text("DOWNLOAD ACTIVITY", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, modifier = Modifier.padding(start = 5.dp, top = 5.dp, bottom = 2.dp))
                                }
                                items(visibleActiveDownloads, key = { "active-${it.trackId}" }) { entry ->
                                    DownloadProgressRow(entry = entry, onRemove = { pendingDownloadRemoval = entry })
                                }
                            }
                            if (sectionTracks.isNotEmpty() && selectedSection == LibrarySection.DOWNLOADED) {
                                item {
                                    Text("SAVED OFFLINE", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, modifier = Modifier.padding(start = 5.dp, top = 7.dp, bottom = 2.dp))
                                }
                            }
                            items(sectionTracks, key = { it.id }) { track ->
                                TrackRow(
                                    track = track,
                                    playlists = playlists,
                                    playlistMemberships = playlistMemberships[track.id].orEmpty(),
                                    onRemoveFromAnyPlaylist = { viewModel.removeFromPlaylist(it, track.id) },
                                    onFavorite = { viewModel.toggleFavorite(track) },
                                    onAddToPlaylist = { playlistId -> viewModel.addToPlaylist(playlistId, track) },
                                    downloaded = selectedSection == LibrarySection.DOWNLOADED,
                                    onRemoveDownload = {
                                        pendingDownloadRemoval = downloadRecords.firstOrNull { it.trackId == track.id }
                                    },
                                    onRename = {
                                        pendingLocalRename = track
                                        localRenameDraft = track.title
                                    },
                                    onOpen = {
                                        viewModel.play(track)
                                        onOpenNowPlaying()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

    }

    selectedCollection?.let { collection ->
        Dialog(
            onDismissRequest = { selectedCollection = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                collection.title,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                collection.subtitle,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                                fontSize = 12.sp
                            )
                        }
                        TextButton(onClick = { selectedCollection = null }) { Text("Done") }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        items(collection.tracks, key = { it.id }) { track ->
                            TrackRow(
                                track = track,
                                playlists = playlists,
                                playlistMemberships = playlistMemberships[track.id].orEmpty(),
                                onRemoveFromAnyPlaylist = { viewModel.removeFromPlaylist(it, track.id) },
                                onFavorite = { viewModel.toggleFavorite(track) },
                                onAddToPlaylist = { viewModel.addToPlaylist(it, track) },
                                onRename = {
                                    pendingLocalRename = track
                                    localRenameDraft = track.title
                                },
                                onOpen = {
                                    selectedCollection = null
                                    viewModel.play(track)
                                    onOpenNowPlaying()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    selectedPlaylistId?.let { playlistId ->
        val playlist = playlists.firstOrNull { it.id == playlistId }
        Dialog(
            onDismissRequest = { selectedPlaylistId = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                playlist?.name ?: "Playlist",
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                selectedPlaylistTracks.size.toString() + " songs",
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                                fontSize = 12.sp
                            )
                        }
                        TextButton(onClick = { selectedPlaylistId = null }) { Text("Done") }
                    }
                    if (selectedPlaylistTracks.isEmpty()) {
                        LibraryEmptyMessage("Add songs to this playlist from your library.")
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            items(selectedPlaylistTracks, key = { it.id }) { track ->
                                TrackRow(
                                    track = track,
                                    playlists = playlists,
                                    playlistMemberships = playlistMemberships[track.id].orEmpty(),
                                    onRemoveFromAnyPlaylist = { viewModel.removeFromPlaylist(it, track.id) },
                                    removeFromPlaylistId = playlistId,
                                    onFavorite = { viewModel.toggleFavorite(track) },
                                    onAddToPlaylist = { viewModel.addToPlaylist(it, track) },
                                    onRemoveFromPlaylist = {
                                        viewModel.removeFromPlaylist(playlistId, track.id)
                                    },
                                    onRename = {
                                        pendingLocalRename = track
                                        localRenameDraft = track.title
                                    },
                                    onOpen = {
                                        val index = selectedPlaylistTracks.indexOfFirst { it.id == track.id }
                                        if (index >= 0) viewModel.playQueueTracks(selectedPlaylistTracks, index)
                                        selectedPlaylistId = null
                                        onOpenNowPlaying()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(
                    value = playlistNameDraft,
                    onValueChange = { playlistNameDraft = it.take(80) },
                    singleLine = true,
                    label = { Text("Playlist name") }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = playlistNameDraft.isNotBlank(),
                    onClick = {
                        viewModel.createPlaylist(playlistNameDraft) {
                            showCreatePlaylist = false
                            playlistNameDraft = ""
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") }
            }
        )
    }

    editingPlaylist?.let { playlist ->
        AlertDialog(
            onDismissRequest = { editingPlaylist = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            title = { Text("Rename playlist") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(80) },
                    singleLine = true,
                    label = { Text("Playlist name") }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameDraft.isNotBlank(),
                    onClick = {
                        viewModel.renamePlaylist(playlist.id, renameDraft)
                        editingPlaylist = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingPlaylist = null }) { Text("Cancel") }
            }
        )
    }

    pendingLocalRename?.let { track ->
        AlertDialog(
            onDismissRequest = { pendingLocalRename = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Rename local song") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(
                        value = localRenameDraft,
                        onValueChange = { localRenameDraft = it.take(120) },
                        singleLine = true,
                        label = { Text("Song name") }
                    )
                    Text(
                        "Sonara will rename the song in your phone's music library. Android may ask you to approve the change.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = localRenameDraft.isNotBlank(),
                    onClick = {
                        val mediaUri = runCatching { Uri.parse(track.playbackUri) }.getOrNull()
                        if (mediaUri == null) {
                            pendingLocalRename = null
                            viewModel.renameLocalTrack(track.id, localRenameDraft)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            runCatching {
                                val permissionRequest = MediaStore.createWriteRequest(
                                    context.contentResolver,
                                    listOf(mediaUri)
                                )
                                renameApprovalTrack = track
                                renameApprovalDraft = localRenameDraft
                                localRenameApprovalLauncher.launch(
                                    IntentSenderRequest.Builder(permissionRequest.intentSender).build()
                                )
                                pendingLocalRename = null
                            }.onFailure {
                                pendingLocalRename = null
                                viewModel.renameLocalTrack(track.id, localRenameDraft)
                            }
                        } else {
                            pendingLocalRename = null
                            viewModel.renameLocalTrack(track.id, localRenameDraft)
                        }
                    }
                ) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { pendingLocalRename = null }) { Text("Cancel") }
            }
        )
    }

    pendingDownloadRemoval?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDownloadRemoval = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Remove offline song?") },
            text = { Text("Permanently delete the downloaded copy of ${entry.title} from this device? This removes the actual offline audio file and its cover from Sonara storage. Any original music file elsewhere is not affected.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removeDownload(entry.trackId)
                    pendingDownloadRemoval = null
                }) { Text("Delete permanently", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDownloadRemoval = null }) { Text("Cancel") } }
        )
    }

}

@Composable
internal fun TrackRow(
    track: Track,
    playlists: List<MusicPlaylist>,
    playlistMemberships: Set<String> = emptySet(),
    onRemoveFromAnyPlaylist: (String) -> Unit = {},
    onFavorite: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    removeFromPlaylistId: String? = null,
    onRemoveFromPlaylist: () -> Unit = {},
    downloaded: Boolean = false,
    onRemoveDownload: () -> Unit = {},
    onRename: () -> Unit = {},
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var actionsExpanded by remember(track.id, removeFromPlaylistId, downloaded) { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The row opens the full player; transport controls live in the player itself.
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpen)
                    .semantics { contentDescription = "Open track ${track.title}" },
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    sourceUri = track.playbackUri,
                    description = "Artwork for ${track.title}",
                    modifier = Modifier.size(46.dp),
                    localMaxDimension = 256
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp)
                ) {
                    Text(
                        text = track.title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = listOfNotNull(
                            track.artist.takeIf(String::isNotBlank),
                            track.album?.takeIf(String::isNotBlank)
                        ).joinToString(" | ").ifBlank { "Unknown artist" },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onFavorite,
                modifier = Modifier.size(36.dp)
                    .semantics { contentDescription = "Toggle like" }
            ) {
                SonaraGlyph(
                    kind = "heart",
                    tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 20.dp,
                    filled = track.isFavorite
                )
            }
            if (downloaded) {
                SonaraGlyph("check", MaterialTheme.colorScheme.primary, 18.dp)
            }

            Box {
                IconButton(
                    onClick = { actionsExpanded = true },
                    modifier = Modifier.size(34.dp)
                        .semantics { contentDescription = "Actions for " + track.title }
                ) {
                    SonaraGlyph("more", MaterialTheme.colorScheme.onSurfaceVariant, 20.dp)
                }
                DropdownMenu(
                    expanded = actionsExpanded,
                    onDismissRequest = { actionsExpanded = false }
                ) {
                    if (track.isLocal || track.sourceId == "youtube_music") {
                        DropdownMenuItem(
                            text = { Text(if (track.isFavorite) "Remove from favorites" else "Add to favorites") },
                            onClick = {
                                actionsExpanded = false
                                onFavorite()
                            }
                        )
                    }
                    if (removeFromPlaylistId != null) {
                        DropdownMenuItem(
                            text = { Text("Remove from " + (playlists.firstOrNull { it.id == removeFromPlaylistId }?.name ?: "this playlist")) },
                            onClick = {
                                actionsExpanded = false
                                onRemoveFromPlaylist()
                            }
                        )
                    }
                    if (downloaded) {
                        DropdownMenuItem(
                            text = { Text("Remove offline download") },
                            onClick = {
                                actionsExpanded = false
                                onRemoveDownload()
                            }
                        )
                    }
                    if (track.isLocal) {
                        DropdownMenuItem(
                            text = { Text("Rename song") },
                            onClick = {
                                actionsExpanded = false
                                onRename()
                            }
                        )
                    }
                    if (playlists.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Create a playlist first") },
                            enabled = false,
                            onClick = {}
                        )
                    } else {
                        playlists.filterNot { it.id == removeFromPlaylistId || it.id == HomeViewModel.LIKED_SONGS_PLAYLIST_ID }.forEach { playlist ->
                            DropdownMenuItem(
                                text = { Text((if (playlist.id in playlistMemberships) "Remove from " else "Add to ") + playlist.name) },
                                onClick = {
                                    actionsExpanded = false
                                    if (playlist.id in playlistMemberships) {
                                        onRemoveFromAnyPlaylist(playlist.id)
                                    } else {
                                        onAddToPlaylist(playlist.id)
                                    }
                                }
                            )
                        }
                    }
                }
            }

        }
        Box(
            Modifier.fillMaxWidth()
                .padding(start = 72.dp)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}

@Composable
private fun LibrarySourceOption(
    label: String,
    icon: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            else MaterialTheme.colorScheme.surface.copy(alpha = 0.70f),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(icon), null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(label, modifier = Modifier.padding(start = 6.dp), color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun DownloadProgressRow(entry: DownloadEntity, onRemove: () -> Unit) {
    val fraction = if (entry.totalBytes > 0L) (entry.bytesDownloaded.toFloat() / entry.totalBytes.toFloat()).coerceIn(0.02f, 1f) else 0.18f
    val status = when (entry.state) {
        DownloadEntity.QUEUED -> "Waiting to download"
        DownloadEntity.FAILED -> "Download failed"
        else -> if (entry.totalBytes > 0L) "Downloading Â· ${(fraction * 100).toInt()}%" else "Preparing downloadâ€¦"
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TrackArtwork(
                artworkUri = entry.artworkUri,
                sourceUri = entry.playbackUri,
                description = "Artwork for ${entry.title}",
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(11.dp),
                localMaxDimension = 256
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.title, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(status, color = if (entry.state == DownloadEntity.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(38.dp)) {
                Icon(painterResource(R.drawable.ph_trash), "Remove download", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
            }
        }
        Box(Modifier.fillMaxWidth().padding(start = 58.dp).height(3.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(fraction).background(
                    if (entry.state == DownloadEntity.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}


@Composable
private fun LibraryCollectionRow(
    collection: LibraryCollection,
    onClick: () -> Unit
) {
    val sample = collection.tracks.firstOrNull()
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArtwork(
                artworkUri = sample?.artworkUri,
                sourceUri = sample?.playbackUri,
                description = collection.title + " artwork",
                modifier = Modifier.size(52.dp),
                localMaxDimension = 288
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                Text(
                    collection.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    collection.subtitle,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                collection.tracks.size.toString(),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Box(
            Modifier.fillMaxWidth()
                .padding(start = 72.dp)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}

@Composable
private fun PlaylistRow(
    playlist: MusicPlaylist,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember(playlist.id) { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.76f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("\u266B", color = MaterialTheme.colorScheme.primary, fontSize = 22.sp)
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpen)
                    .padding(start = 12.dp)
            ) {
                Text(
                    playlist.name,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Your playlist",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
            }
            TextButton(onClick = onOpen) { Text("Open") }
            if (playlist.id != HomeViewModel.LIKED_SONGS_PLAYLIST_ID) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            painterResource(R.drawable.ph_dots_three_vertical),
                            contentDescription = "More actions",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            } else {
                Text("â™¥", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 12.dp))
            }
        }
        Box(
            Modifier.fillMaxWidth()
                .padding(start = 60.dp)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}

@Composable
private fun LibraryEmptyMessage(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            message,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
    }
}

private fun buildLibraryCollections(
    tracks: List<Track>,
    section: LibrarySection
): List<LibraryCollection> {
    val collections = when (section) {
        LibrarySection.ARTISTS -> tracks
            .groupBy { it.artist.ifBlank { "Unknown artist" } }
            .map { (artist, songs) ->
                LibraryCollection(
                    title = artist,
                    subtitle = songs.size.toString() + " songs",
                    tracks = songs
                )
            }

        LibrarySection.ALBUMS -> tracks
            .filter { !it.album.isNullOrBlank() }
            .groupBy { it.album.orEmpty() + "\u0000" + it.artist }
            .values
            .map { songs ->
                val first = songs.first()
                LibraryCollection(
                    title = first.album.orEmpty(),
                    subtitle = first.artist,
                    tracks = songs
                )
            }

        LibrarySection.FOLDERS -> tracks
            .groupBy { it.folderName?.takeIf(String::isNotBlank) ?: "Unknown folder" }
            .map { (folder, songs) ->
                LibraryCollection(
                    title = folder,
                    subtitle = songs.firstOrNull()?.relativePath ?: "Device folder",
                    tracks = songs
                )
            }

        LibrarySection.GENRES -> tracks
            .filter { !it.genre.isNullOrBlank() }
            .groupBy { it.genre.orEmpty() }
            .map { (genre, songs) ->
                LibraryCollection(
                    title = genre,
                    subtitle = songs.size.toString() + " songs",
                    tracks = songs
                )
            }

        LibrarySection.DUPLICATES -> tracks
            .groupBy { (it.title.trim().lowercase() + "\u0000" + it.artist.trim().lowercase()) }
            .filterValues { songs -> songs.size > 1 }
            .values
            .map { songs ->
                val first = songs.first()
                LibraryCollection(
                    title = first.title,
                    subtitle = songs.size.toString() + " matching files | " + first.artist,
                    tracks = songs.sortedByDescending { it.dateAddedSeconds }
                )
            }

        else -> emptyList()
    }
    return collections.sortedBy { it.title.lowercase() }
}

private fun List<Track>.sortedForLibrary(sort: LibrarySort): List<Track> = when (sort) {
    LibrarySort.TITLE_AZ -> sortedBy { it.title.lowercase() }
    LibrarySort.TITLE_ZA -> sortedByDescending { it.title.lowercase() }
    LibrarySort.ARTIST -> sortedWith(
        compareBy<Track> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
    )
    LibrarySort.RECENTLY_PLAYED -> sortedByDescending { it.lastPlayedAtEpochMs ?: 0L }
    LibrarySort.RECENTLY_ADDED -> sortedByDescending { it.dateAddedSeconds }
    LibrarySort.DURATION -> sortedByDescending { it.durationMs ?: 0L }
    LibrarySort.MOST_PLAYED -> sortedWith(
        compareByDescending<Track> { it.playCount }
            .thenByDescending { it.lastPlayedAtEpochMs ?: 0L }
            .thenBy { it.title.lowercase() }
    )
}

@Composable
internal fun MiniPlayer(
    playback: PlaybackSnapshot,
    onOpen: () -> Unit,
    onTogglePlayback: () -> Unit,
    onDismiss: () -> Unit
) {
    val expandDragThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    val dismissDragThresholdPx = with(LocalDensity.current) { 88.dp.toPx() }
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        borderAlpha = 0.22f,
        elevation = 8.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .pointerInput(onOpen, onDismiss, expandDragThresholdPx, dismissDragThresholdPx) {
                    var verticalDrag = 0f
                    var horizontalDrag = 0f
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            if (kotlin.math.abs(dragAmount.x) > kotlin.math.abs(dragAmount.y)) {
                                horizontalDrag += dragAmount.x
                                change.consume()
                            } else {
                                verticalDrag += dragAmount.y
                                change.consume()
                            }
                        },
                        onDragEnd = {
                            when {
                                horizontalDrag >= dismissDragThresholdPx -> onDismiss()
                                verticalDrag <= -expandDragThresholdPx -> onOpen()
                            }
                            verticalDrag = 0f
                            horizontalDrag = 0f
                        },
                        onDragCancel = { verticalDrag = 0f; horizontalDrag = 0f }
                    )
                }
                .clickable(onClick = onOpen)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArtwork(
                artworkUri = playback.artworkUri,
                sourceUri = playback.sourceUri,
                description = "Current song artwork",
                modifier = Modifier.size(44.dp),
                localMaxDimension = 256
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                Text(
                    playback.title ?: "Unknown title",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    playback.artist?.takeIf(String::isNotBlank) ?: "Unknown artist",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            GradientCircleButton(
                onClick = onTogglePlayback,
                size = 42.dp,
                modifier = Modifier.semantics {
                    contentDescription = if (playback.isPlaying || playback.isBuffering) {
                        "Pause current song"
                    } else {
                        "Play current song"
                    }
                }
            ) {
                if (playback.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(30.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    SonaraGlyph(
                        if (playback.isPlaying) "pause" else "play",
                        MaterialTheme.colorScheme.onPrimary,
                        22.dp
                    )
                }
            }
        }
    }
}
