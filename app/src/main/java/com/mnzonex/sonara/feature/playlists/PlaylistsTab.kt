package com.mnzonex.sonara.feature.playlists

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mnzonex.sonara.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import com.mnzonex.sonara.core.designsystem.theme.GlassChip
import com.mnzonex.sonara.core.designsystem.theme.GlassResourceIconButton
import com.mnzonex.sonara.core.designsystem.theme.GlassPanel
import com.mnzonex.sonara.core.designsystem.theme.GradientCircleButton
import com.mnzonex.sonara.core.designsystem.theme.SonaraGlyph
import com.mnzonex.sonara.core.designsystem.theme.SonaraSearchField
import com.mnzonex.sonara.domain.model.MusicPlaylist
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.feature.home.HomeViewModel
import com.mnzonex.sonara.feature.home.TrackRow
import com.mnzonex.sonara.feature.player.TrackArtwork
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

@Composable
fun PlaylistsTab(
    viewModel: HomeViewModel,
    onOpenNowPlaying: () -> Unit,
    onGoToLibrary: () -> Unit
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playback by viewModel.playlistUiState.collectAsStateWithLifecycle()
    val playlistMemberships by viewModel.playlistMemberships.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }
    var editingPlaylist by remember { mutableStateOf<MusicPlaylist?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<MusicPlaylist?>(null) }

    val tracksFlow = remember(selectedPlaylistId) {
        selectedPlaylistId?.let(viewModel::observePlaylistTracks) ?: flowOf(emptyList())
    }
    val selectedTracks by tracksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var orderedTracks by remember(selectedPlaylistId) { mutableStateOf(emptyList<Track>()) }
    var draggingTrackId by remember(selectedPlaylistId) { mutableStateOf<String?>(null) }
    var savingOrder by remember(selectedPlaylistId) { mutableStateOf(false) }
    var playlistShuffle by remember(selectedPlaylistId) { mutableStateOf(false) }
    var playlistRepeat by remember(selectedPlaylistId) { mutableStateOf(true) }
    val playlistTrackIds = remember(orderedTracks) { orderedTracks.map(Track::id).toSet() }
    val playlistIsActive = playlistTrackIds.isNotEmpty() &&
        playback.currentTrackId?.let { it in playlistTrackIds } == true &&
        (playback.queueTrackIds.isEmpty() || playback.queueTrackIds.toSet().containsAll(playlistTrackIds))
    val playlistIsPlaying = playlistIsActive && (playback.isPlaying || playback.isBuffering)

    LaunchedEffect(selectedPlaylistId, playlistIsActive, playback.shuffleEnabled, playback.repeatMode) {
        if (playlistIsActive) {
            playlistShuffle = playback.shuffleEnabled
            playlistRepeat = playback.repeatMode != 0
        }
    }
    val latestOrderedTracks = rememberUpdatedState(orderedTracks)
    val coroutineScope = rememberCoroutineScope()
    val reorderStepPx = with(LocalDensity.current) { 68.dp.toPx() }

    LaunchedEffect(selectedPlaylistId, selectedTracks, draggingTrackId, savingOrder) {
        if (draggingTrackId == null && !savingOrder) orderedTracks = selectedTracks
    }

    BackHandler(enabled = selectedPlaylistId != null) {
        selectedPlaylistId = null
    }

    val visiblePlaylists = remember(playlists, query) {
        playlists.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (selectedPlaylistId == null) "COLLECTIONS" else "PLAYLIST",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.55.sp
                )
                Text(
                    if (selectedPlaylistId == null) "Playlists" else playlists.firstOrNull { it.id == selectedPlaylistId }?.name ?: "Playlist",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.0).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (selectedPlaylistId == null) "${playlists.size} collections" else "${selectedTracks.size} songs",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
            if (selectedPlaylistId != null) {
                TextButton(onClick = { selectedPlaylistId = null }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            painterResource(R.drawable.ph_caret_left),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Playlists")
                    }
                }
            } else {
                GradientCircleButton(
                    onClick = {
                        nameDraft = ""
                        showCreateDialog = true
                    },
                    size = 52.dp,
                    modifier = Modifier.semantics { contentDescription = "Create playlist" }
                ) {
                    SonaraGlyph("plus", Color.White, 24.dp)
                }
            }
        }

        if (selectedPlaylistId == null) {
            SonaraSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Find a playlist"
            )
            if (visiblePlaylists.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(66.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("\u266B", color = MaterialTheme.colorScheme.primary, fontSize = 30.sp)
                            }
                        }
                        Text(
                            if (playlists.isEmpty()) "Your playlists start here" else "No matching playlists",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (playlists.isEmpty()) "Create a playlist, then add songs from your library." else "Try another playlist name.",
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                            fontSize = 12.sp
                        )
                        if (playlists.isEmpty()) {
                            TextButton(onClick = onGoToLibrary) { Text("Browse your library") }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(visiblePlaylists, key = { it.id }) { playlist ->
                        PlaylistGridCard(
                            playlist = playlist,
                            viewModel = viewModel,
                            onOpen = { selectedPlaylistId = playlist.id },
                            onRename = {
                                editingPlaylist = playlist
                                renameDraft = playlist.name
                            },
                            onDelete = { deleteCandidate = playlist }
                        )
                    }
                }
            }
        } else {
            val playlist = playlists.firstOrNull { it.id == selectedPlaylistId }
            if (selectedTracks.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No songs in this playlist", color = MaterialTheme.colorScheme.onBackground)
                        TextButton(onClick = onGoToLibrary) { Text("Add songs from Library") }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            orderedTracks.firstOrNull()?.let { first ->
                                TrackArtwork(
                                    artworkUri = first.artworkUri,
                                    sourceUri = first.playbackUri,
                                    description = "Cover art for ${playlist?.name ?: "playlist"}",
                                    modifier = Modifier.fillMaxWidth(0.68f).aspectRatio(1f),
                                    shape = RoundedCornerShape(22.dp),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            }
                            Text(
                                playlist?.name.orEmpty(),
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${orderedTracks.size} songs",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                            if (selectedTracks.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Surface(
                                            onClick = {
                                                val nextShuffle = !playlistShuffle
                                                playlistShuffle = nextShuffle
                                                if (playlistIsActive) viewModel.updatePlaylistPlaybackModes(nextShuffle, playlistRepeat)
                                            },
                                            modifier = Modifier.size(46.dp).semantics { contentDescription = if (playlistShuffle) "Shuffle on" else "Shuffle off" },
                                            shape = CircleShape,
                                            color = if (playlistShuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(1.dp, if (playlistShuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(painterResource(R.drawable.ph_shuffle), null, tint = if (playlistShuffle) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        Text(if (playlistShuffle) "SHUFFLE ON" else "SHUFFLE", color = if (playlistShuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.45.sp)
                                    }
                                    Surface(
                                        onClick = {
                                            if (playlistIsActive) {
                                                viewModel.toggleCurrentPlayback()
                                            } else {
                                                viewModel.playPlaylistQueue(orderedTracks, playlistShuffle, playlistRepeat)
                                                onOpenNowPlaying()
                                            }
                                        },
                                        modifier = Modifier.size(56.dp).semantics { contentDescription = if (playlistIsPlaying) "Pause playlist" else "Play playlist" },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        shadowElevation = 5.dp,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f))
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                painterResource(if (playlistIsPlaying) R.drawable.ph_pause else R.drawable.ph_play),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(if (playlistIsPlaying) 24.dp else 27.dp)
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Surface(
                                            onClick = {
                                                val nextRepeat = !playlistRepeat
                                                playlistRepeat = nextRepeat
                                                if (playlistIsActive) viewModel.updatePlaylistPlaybackModes(playlistShuffle, nextRepeat)
                                            },
                                            modifier = Modifier.size(46.dp).semantics { contentDescription = if (playlistRepeat) "Repeat on" else "Repeat off" },
                                            shape = CircleShape,
                                            color = if (playlistRepeat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(1.dp, if (playlistRepeat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(painterResource(R.drawable.ph_repeat), null, tint = if (playlistRepeat) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        Text(if (playlistRepeat) "REPEAT ON" else "REPEAT", color = if (playlistRepeat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.45.sp)
                                    }
                                }
                            }
                        }
                    }
                    items(orderedTracks, key = { it.id }) { track ->
                        Row(modifier = Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                            TrackRow(
                                modifier = Modifier.weight(1f),
                                track = track,
                                playlists = playlists,
                                playlistMemberships = playlistMemberships[track.id].orEmpty(),
                                onRemoveFromAnyPlaylist = { viewModel.removeFromPlaylist(it, track.id) },
                                removeFromPlaylistId = selectedPlaylistId,
                                onFavorite = { viewModel.toggleFavorite(track) },
                                onAddToPlaylist = { viewModel.addToPlaylist(it, track) },
                                onRemoveFromPlaylist = {
                                    selectedPlaylistId?.let { id ->
                                        viewModel.removeFromPlaylist(id, track.id)
                                    }
                                },
                                onOpen = {
                                    val index = orderedTracks.indexOfFirst { it.id == track.id }
                                    if (index >= 0) viewModel.playPlaylistQueue(orderedTracks, playlistShuffle, playlistRepeat, index)
                                    onOpenNowPlaying()
                                }
                            )
                            if (selectedPlaylistId != HomeViewModel.LIKED_SONGS_PLAYLIST_ID) {
                                IconButton(
                                    onClick = {},
                                    modifier = Modifier
                                        .size(42.dp)
                                        .semantics { contentDescription = "Reorder ${track.title}" }
                                        .pointerInput(track.id, reorderStepPx) {
                                            var dragDistance = 0f
                                            var dragOrder = emptyList<Track>()
                                            detectDragGestures(
                                                onDragStart = {
                                                    dragDistance = 0f
                                                    dragOrder = latestOrderedTracks.value
                                                    draggingTrackId = track.id
                                                },
                                                onDragEnd = {
                                                    val playlistId = selectedPlaylistId
                                                    val changedOrder = dragOrder.map { it.id }
                                                    draggingTrackId = null
                                                    if (playlistId != null && changedOrder.size > 1) {
                                                        savingOrder = true
                                                        coroutineScope.launch {
                                                            viewModel.reorderPlaylistTracks(playlistId, changedOrder)?.join()
                                                            val persisted = viewModel.observePlaylistTracks(playlistId).first()
                                                            orderedTracks = persisted
                                                            savingOrder = false
                                                        }
                                                    }
                                                },
                                                onDragCancel = {
                                                    draggingTrackId = null
                                                    dragOrder = latestOrderedTracks.value
                                                    orderedTracks = dragOrder
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    if (dragOrder.isEmpty()) return@detectDragGestures
                                                    dragDistance += dragAmount.y
                                                    while (dragDistance >= reorderStepPx) {
                                                        val from = dragOrder.indexOfFirst { it.id == track.id }
                                                        if (from >= 0 && from < dragOrder.lastIndex) {
                                                            dragOrder = dragOrder.toMutableList().apply {
                                                                add(from + 1, removeAt(from))
                                                            }
                                                            orderedTracks = dragOrder
                                                        }
                                                        dragDistance -= reorderStepPx
                                                    }
                                                    while (dragDistance <= -reorderStepPx) {
                                                        val from = dragOrder.indexOfFirst { it.id == track.id }
                                                        if (from > 0) {
                                                            dragOrder = dragOrder.toMutableList().apply {
                                                                add(from - 1, removeAt(from))
                                                            }
                                                            orderedTracks = dragOrder
                                                        }
                                                        dragDistance += reorderStepPx
                                                    }
                                                }
                                            )
                                        }
                                ) {
                                    Icon(
                                        painterResource(R.drawable.ic_drag_handle),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            title = { Text("Create playlist") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(80) },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    label = { Text("Playlist name") }
                )
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.semantics {
                        contentDescription = "Confirm create playlist"
                    },
                    enabled = nameDraft.isNotBlank(),
                    onClick = {
                        viewModel.createPlaylist(nameDraft) {
                            showCreateDialog = false
                            nameDraft = ""
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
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
                    shape = RoundedCornerShape(20.dp),
                    label = { Text("Playlist name") }
                )
            },
            confirmButton = {
                TextButton(enabled = renameDraft.isNotBlank(), onClick = {
                    viewModel.renamePlaylist(playlist.id, renameDraft)
                    editingPlaylist = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingPlaylist = null }) { Text("Cancel") } }
        )
    }

    deleteCandidate?.let { playlist ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            title = { Text("Delete playlist?") },
            text = { Text("\"${playlist.name}\" will be removed. Your music files will not be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePlaylist(playlist.id)
                    deleteCandidate = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PlaylistCover(
    playlist: MusicPlaylist,
    viewModel: HomeViewModel,
    modifier: Modifier = Modifier
) {
    val trackFlow = remember(playlist.id) { viewModel.observePlaylistTracks(playlist.id) }
    val tracks by trackFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    PlaylistCover(playlist, tracks.firstOrNull(), modifier)
}

@Composable
private fun PlaylistCover(
    playlist: MusicPlaylist,
    firstTrack: Track?,
    modifier: Modifier = Modifier
) {
    TrackArtwork(
        artworkUri = firstTrack?.artworkUri,
        sourceUri = firstTrack?.playbackUri,
        description = "Cover art for ${playlist.name}",
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        localMaxDimension = 512
    )
}

@Composable
private fun PlaylistGridCard(
    playlist: MusicPlaylist,
    viewModel: HomeViewModel,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember(playlist.id) { mutableStateOf(false) }
    val playlistTracksFlow = remember(playlist.id) { viewModel.observePlaylistTracks(playlist.id) }
    val playlistTracks by playlistTracksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val playback by viewModel.playlistUiState.collectAsStateWithLifecycle()
    val playlistTrackIds = remember(playlistTracks) { playlistTracks.map(Track::id).toSet() }
    val playlistIsActive = playlistTrackIds.isNotEmpty() &&
        playback.currentTrackId?.let { it in playlistTrackIds } == true &&
        (playback.queueTrackIds.isEmpty() || playback.queueTrackIds.toSet().containsAll(playlistTrackIds))
    val playlistIsPlaying = playlistIsActive && (playback.isPlaying || playback.isBuffering)
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(21.dp))
        ) {
            PlaylistCover(
                playlist = playlist,
                firstTrack = playlistTracks.firstOrNull(),
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier.fillMaxSize().background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.38f))
                    )
                )
            )
            GradientCircleButton(
                onClick = {
                    when {
                        playlistTracks.isEmpty() -> onOpen()
                        playlistIsActive -> viewModel.toggleCurrentPlayback()
                        else -> viewModel.playPlaylistQueue(playlistTracks, shuffle = false, repeatAll = true)
                    }
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                    .semantics { contentDescription = if (playlistIsPlaying) "Pause ${playlist.name}" else "Play ${playlist.name}" },
                size = 42.dp
            ) {
                Icon(
                    painterResource(if (playlistIsPlaying) R.drawable.ph_pause else R.drawable.ph_play),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
            if (playlist.id != HomeViewModel.LIKED_SONGS_PLAYLIST_ID) {
                Box(Modifier.align(Alignment.TopEnd).padding(5.dp)) {
                    IconButton(onClick = { expanded = true }, modifier = Modifier.size(34.dp)) {
                        SonaraGlyph("more", Color.White, 20.dp)
                    }
                    androidx.compose.material3.DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Rename") },
                            onClick = { expanded = false; onRename() }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = { expanded = false; onDelete() }
                        )
                    }
                }
            } else {
                Box(Modifier.align(Alignment.TopStart).padding(12.dp)) {
                    SonaraGlyph("heart", Color.White, 22.dp, filled = true)
                }
            }
        }
        Text(
            playlist.name,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            when {
                playlistIsPlaying -> "Now playing"
                playlistIsActive -> "Paused"
                playlist.id == HomeViewModel.LIKED_SONGS_PLAYLIST_ID -> "Your saved favourites"
                else -> "Personal playlist"
            },
            color = if (playlistIsActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun PlaylistLine(
    playlist: MusicPlaylist,
    viewModel: HomeViewModel,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember(playlist.id) { mutableStateOf(false) }
Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlaylistCover(
                playlist = playlist,
                viewModel = viewModel,
                modifier = Modifier.size(60.dp)
            )
            Column(
                modifier = Modifier.weight(1f).clickable(onClick = onOpen).padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    playlist.name,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (playlist.id == HomeViewModel.LIKED_SONGS_PLAYLIST_ID) "Songs you heart appear here"
                    else "Personal playlist",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    fontSize = 11.sp
                )
            }
            TextButton(onClick = onOpen) { Text("Open") }
            if (playlist.id != HomeViewModel.LIKED_SONGS_PLAYLIST_ID) {
                Box {
                    IconButton(onClick = { expanded = true }) {
                        Icon(
                            painterResource(R.drawable.ph_dots_three_vertical),
                            contentDescription = "Playlist actions",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    androidx.compose.material3.DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Rename") },
                            onClick = { expanded = false; onRename() }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = { expanded = false; onDelete() }
                        )
                    }
                }
            } else {
                Text("ÃƒÂ¢Ã¢â€žÂ¢Ã‚Â¥", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 12.dp))
            }
        }
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth()
                .padding(start = 66.dp)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}
