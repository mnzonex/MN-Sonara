package com.mnzonex.sonara.feature.search

import android.content.Context
import androidx.core.content.edit
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.mnzonex.sonara.core.designsystem.theme.GlassChip
import com.mnzonex.sonara.core.designsystem.theme.GlassPanel
import com.mnzonex.sonara.domain.model.MusicPlaylist
import com.mnzonex.sonara.feature.player.PlayerGlyph
import com.mnzonex.sonara.source.youtube.YouTubeMusicCatalogProvider
import com.mnzonex.sonara.source.youtube.model.AlbumItem
import com.mnzonex.sonara.source.youtube.model.AlbumPage
import com.mnzonex.sonara.source.youtube.model.ArtistItem
import com.mnzonex.sonara.source.youtube.model.ArtistPage
import com.mnzonex.sonara.source.youtube.model.Category
import com.mnzonex.sonara.source.youtube.model.MusicItem
import com.mnzonex.sonara.source.youtube.model.PlaylistItem
import com.mnzonex.sonara.source.youtube.model.PlaylistPage
import com.mnzonex.sonara.source.youtube.model.SearchFilter
import com.mnzonex.sonara.source.youtube.model.SearchPage
import com.mnzonex.sonara.source.youtube.model.Song
import com.mnzonex.sonara.source.youtube.model.Suggestions

private const val RECENT_SEPARATOR = "\u001F"
private val SEARCH_FILTERS = listOf(
    SearchFilter.All,
    SearchFilter.Songs,
    SearchFilter.Albums,
    SearchFilter.Artists,
    SearchFilter.Playlists,
    SearchFilter.Videos
)

@Composable
fun YouTubeMusicExplorer(
    provider: YouTubeMusicCatalogProvider,
    onDismiss: () -> Unit,
    onPlayTracks: (List<Song>, Int) -> Unit,
    initialQuery: String = "",
    initialItem: MusicItem? = null,
    playlists: List<MusicPlaylist>,
    savedTrackIds: Set<String>,
    onToggleSaved: (Song) -> Unit,
    onAddToPlaylist: (Song, String) -> Unit,
    onCreatePlaylist: (String, Song) -> Unit,
    currentTrackId: String?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onToggleSong: (Song) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    val preferences = remember(context) {
        context.getSharedPreferences("sonara_search_history", Context.MODE_PRIVATE)
    }

    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var submittedQuery by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf(SearchFilter.All) }
    var suggestions by remember { mutableStateOf(Suggestions()) }
    var suggestionsLoading by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<SearchPage?>(null) }
    var resultsLoading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var searchGeneration by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var recent by remember {
        mutableStateOf(
            preferences.getString("recent", "").orEmpty()
                .split(RECENT_SEPARATOR)
                .filter(String::isNotBlank)
                .distinct()
                .take(10)
        )
    }

    var selectedItem by remember(initialItem) { mutableStateOf<MusicItem?>(initialItem) }
    var albumPage by remember { mutableStateOf<AlbumPage?>(null) }
    var artistPage by remember { mutableStateOf<ArtistPage?>(null) }
    var playlistPage by remember { mutableStateOf<PlaylistPage?>(null) }
    var detailLoading by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf(false) }
    var playError by remember { mutableStateOf<String?>(null) }
    var createPlaylistSong by remember { mutableStateOf<Song?>(null) }
    var playlistNameDraft by remember { mutableStateOf("") }

    fun hideKeyboard() {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    fun saveRecent(value: String) {
        val clean = value.trim()
        if (clean.isBlank()) return
        recent = (listOf(clean) + recent.filterNot { it.equals(clean, true) }).take(10)
        preferences.edit { putString("recent", recent.joinToString(RECENT_SEPARATOR)) }
    }

    fun forgetRecent(value: String) {
        recent = recent.filterNot { it == value }
        preferences.edit { putString("recent", recent.joinToString(RECENT_SEPARATOR)) }
    }

    fun clearDetail() {
        selectedItem = null
        albumPage = null
        artistPage = null
        playlistPage = null
        detailLoading = false
        detailError = false
        playError = null
    }

    fun playSongs(songs: List<Song>, selectedIndex: Int = 0) {
        if (songs.isEmpty()) {
            playError = "There are no playable songs in this section."
            return
        }
        hideKeyboard()
        saveRecent(query)
        onPlayTracks(songs, selectedIndex.coerceIn(songs.indices))
        onDismiss()
    }

    fun submitSearch(value: String, selectedFilter: SearchFilter = filter) {
        val clean = value.trim()
        if (clean.isBlank()) return
        query = clean
        filter = selectedFilter
        submittedQuery = clean
        searchError = false
        results = null
        searchGeneration += 1
        val generation = searchGeneration
        searchJob?.cancel()
        hideKeyboard()
        saveRecent(clean)
        searchJob = scope.launch {
            resultsLoading = true
            try {
                val page = provider.searchPage(clean, selectedFilter)
                if (searchGeneration == generation) {
                    results = page
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (searchGeneration == generation) {
                    searchError = true
                }
            } finally {
                if (searchGeneration == generation) {
                    resultsLoading = false
                }
            }
        }
    }

    fun selectItem(item: MusicItem) {
        when (item) {
            is Song -> playSongs(listOf(item))
            is AlbumItem -> {
                selectedItem = item
                albumPage = null
                artistPage = null
                playlistPage = null
                detailError = false
                detailLoading = true
                scope.launch {
                    try {
                        albumPage = provider.album(item.id)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        detailError = true
                    } finally {
                        detailLoading = false
                    }
                }
            }
            is ArtistItem -> {
                selectedItem = item
                albumPage = null
                artistPage = null
                playlistPage = null
                detailError = false
                detailLoading = true
                scope.launch {
                    try {
                        artistPage = provider.artist(item.id)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        detailError = true
                    } finally {
                        detailLoading = false
                    }
                }
            }
            is PlaylistItem -> {
                selectedItem = item
                albumPage = null
                artistPage = null
                playlistPage = null
                detailError = false
                detailLoading = true
                scope.launch {
                    try {
                        playlistPage = provider.playlist(item.id)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        detailError = true
                    } finally {
                        detailLoading = false
                    }
                }
            }
        }
    }

    LaunchedEffect(query, selectedItem, submittedQuery, filter) {
        if (selectedItem != null || submittedQuery != null || query.isBlank()) {
            suggestions = Suggestions()
            suggestionsLoading = false
            return@LaunchedEffect
        }

        delay(120L)
        suggestionsLoading = true
        try {
            suggestions = provider.suggestions(query.trim())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            suggestions = Suggestions()
        } finally {
            suggestionsLoading = false
        }

        delay(380L)
        provider.prefetch(query.trim(), filter)
    }

    LaunchedEffect(initialItem) {
        initialItem?.let(::selectItem)
    }

    LaunchedEffect(Unit) {
        if (initialItem == null) {
            delay(90L)
            runCatching {
                searchFocusRequester.requestFocus()
                keyboard?.show()
            }
        }
    }

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) submitSearch(initialQuery)
    }

    BackHandler(enabled = true) {
        if (selectedItem != null) {
            clearDetail()
        } else {
            onDismiss()
        }
    }

    GlassPanel(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(28.dp),
        tint = MaterialTheme.colorScheme.surface.copy(alpha = 0.56f),
        borderAlpha = 0.22f,
        elevation = 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = selectedItem?.title ?: "Search",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            selectedItem != null -> "MUSIC DETAILS"
                            submittedQuery != null -> "SEARCH RESULTS"
                            else -> "FIND SOMETHING TO PLAY"
                        },
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.35.sp
                    )
                }
                TextButton(
                    onClick = {
                        if (selectedItem != null) clearDetail() else onDismiss()
                    }
                ) {
                    Text(if (selectedItem != null) "Back" else "Close")
                }
            }

            Spacer(Modifier.height(13.dp))

            if (selectedItem == null) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        submittedQuery = null
                        searchJob?.cancel()
                        resultsLoading = false
                        results = null
                        searchError = false
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(searchFocusRequester),
                    shape = RoundedCornerShape(25.dp),
                    singleLine = true,
                    placeholder = { Text("Songs, artists, albums and more") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitSearch(query) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    ),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (query.isNotBlank()) {
                                TextButton(onClick = {
                                    query = ""
                                    submittedQuery = null
                                    results = null
                                }) { Text("\u00D7") }
                            }
                            TextButton(
                                onClick = { submitSearch(query) },
                                enabled = query.isNotBlank()
                            ) {
                                Text("SEARCH", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                )

                Spacer(Modifier.height(8.dp))

                if (submittedQuery != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        SEARCH_FILTERS.forEach { option ->
                            GlassChip(
                                label = option.searchLabel(),
                                selected = filter == option,
                                onClick = { submitSearch(submittedQuery.orEmpty(), option) },
                                compact = true
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                when {
                    resultsLoading -> SearchSkeletonRows()
                    searchError -> CenterMessage(
                        "Search is temporarily unavailable. Check your connection.",
                        actionLabel = "Try again",
                        action = { submitSearch(submittedQuery ?: query) }
                    )
                    submittedQuery != null -> {
                        val page = results
                        val rows = remember(page) {
                            buildList {
                                page?.top?.let(::add)
                                page?.shelves?.forEach { addAll(it.items) }
                            }.distinctBy { it.id }
                        }
                        if (rows.isEmpty()) {
                            CenterMessage("No matching music was found.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                items(rows, key = { it.id }) { item ->
                                    YouTubeMusicItemRow(
                                        item = item,
                                        onClick = { selectItem(item) },
                                        showSongMenu = item is Song,
                                        isSaved = (item as? Song)?.let { provider.mapSong(it).id in savedTrackIds } == true,
                                        playlists = playlists,
                                        onToggleSaved = { song -> onToggleSaved(song) },
                                        onAddToPlaylist = { song, playlistId -> onAddToPlaylist(song, playlistId) },
                                        onCreatePlaylist = { song ->
                                            playlistNameDraft = ""
                                            createPlaylistSong = song
                                        },
                                        currentTrackId = currentTrackId,
                                        isPlaying = isPlaying,
                                        isBuffering = isBuffering,
                                        onToggleSong = onToggleSong
                                    )
                                }
                            }
                        }
                    }
                    query.isNotBlank() -> {
                        val matchingRecent = recent.filter {
                            it.contains(query.trim(), ignoreCase = true)
                        }.take(3)
                        val suggestionItems = suggestions.items
                        if (suggestionsLoading && suggestionItems.isEmpty() && suggestions.texts.isEmpty()) {
                            SearchSkeletonRows(rows = 4)
                        } else if (
                            matchingRecent.isEmpty() &&
                            suggestionItems.isEmpty() &&
                            suggestions.texts.isEmpty()
                        ) {
                            CenterMessage("No suggestions yet. Try another search.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                items(matchingRecent, key = { "recent:$it" }) { recentQuery ->
                                    RecentSearchRow(
                                        query = recentQuery,
                                        onOpen = { submitSearch(recentQuery) },
                                        onForget = { forgetRecent(recentQuery) }
                                    )
                                }
                                items(suggestionItems, key = { "item:${it.id}" }) { item ->
                                    YouTubeMusicItemRow(
                                        item = item,
                                        onClick = { selectItem(item) },
                                        showSongMenu = item is Song,
                                        isSaved = (item as? Song)?.let { provider.mapSong(it).id in savedTrackIds } == true,
                                        playlists = playlists,
                                        onToggleSaved = { song -> onToggleSaved(song) },
                                        onAddToPlaylist = { song, playlistId -> onAddToPlaylist(song, playlistId) },
                                        onCreatePlaylist = { song ->
                                            playlistNameDraft = ""
                                            createPlaylistSong = song
                                        },
                                        currentTrackId = currentTrackId,
                                        isPlaying = isPlaying,
                                        isBuffering = isBuffering,
                                        onToggleSong = onToggleSong
                                    )
                                }
                                items(suggestions.texts.distinct(), key = { "text:$it" }) { text ->
                                    TextButton(
                                        onClick = { submitSearch(text) },
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("\u2315", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 20.sp)
                                            Text(
                                                text,
                                                modifier = Modifier.weight(1f).padding(start = 12.dp),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text("\u2197", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    recent.isNotEmpty() -> {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "RECENT SEARCHES",
                                    modifier = Modifier.weight(1f),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.3.sp
                                )
                                TextButton(onClick = {
                                    recent = emptyList()
                                    preferences.edit { remove("recent") }
                                }) { Text("Clear") }
                            }
                            LazyColumn(Modifier.fillMaxSize()) {
                                items(recent, key = { "history:$it" }) { recentQuery ->
                                    RecentSearchRow(
                                        query = recentQuery,
                                        onOpen = { submitSearch(recentQuery) },
                                        onForget = { forgetRecent(recentQuery) }
                                    )
                                }
                            }
                        }
                    }
                    else -> CenterMessage("Start typing to find songs, artists and albums.")
                }
            } else {
                when {
                    detailLoading -> SearchSkeletonRows(rows = 4)
                    detailError -> CenterMessage(
                        "This page could not be loaded. Check your connection.",
                        actionLabel = "Retry",
                        action = { selectedItem?.let(::selectItem) }
                    )
                    albumPage != null -> AlbumDetail(
                        page = albumPage!!,
                        onPlayAll = { playSongs(albumPage!!.songs) },
                        onSong = { song -> playSongs(albumPage!!.songs, albumPage!!.songs.indexOf(song).coerceAtLeast(0)) }
                    )
                    artistPage != null -> ArtistDetail(
                        page = artistPage!!,
                        onItem = ::selectItem,
                        onPlay = { songs -> playSongs(songs) }
                    )
                    playlistPage != null -> PlaylistDetail(
                        page = playlistPage!!,
                        onPlayAll = { playSongs(playlistPage!!.songs) },
                        onSong = { song -> playSongs(playlistPage!!.songs, playlistPage!!.songs.indexOf(song).coerceAtLeast(0)) }
                    )
                    else -> CenterMessage("No details are available for this item.")
                }
            }
        }
    }

    createPlaylistSong?.let { song ->
        AlertDialog(
            onDismissRequest = { createPlaylistSong = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            title = { Text("Create playlist") },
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
                        onCreatePlaylist(playlistNameDraft.trim(), song)
                        createPlaylistSong = null
                        playlistNameDraft = ""
                    }
                ) { Text("Create and add") }
            },
            dismissButton = {
                TextButton(onClick = { createPlaylistSong = null }) { Text("Cancel") }
            }
        )
    }

    playError?.let { error ->
        AlertDialog(
            onDismissRequest = { playError = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            title = { Text("Could not play this music") },
            text = { Text(error) },
            confirmButton = {
                TextButton(onClick = { playError = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun SearchSkeletonRows(rows: Int = 7) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {}
                Column(
                    modifier = Modifier.weight(1f).padding(start = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(0.66f).height(12.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {}
                    Surface(
                        modifier = Modifier.fillMaxWidth(0.4f).height(9.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {}
                }
            }
        }
    }
}

@Composable
private fun CenterMessage(
    message: String,
    actionLabel: String? = null,
    action: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(
            message,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.66f),
            fontSize = 13.sp
        )
        if (action != null) {
            TextButton(onClick = action) { Text(actionLabel ?: "Try again") }
        }
    }
}

@Composable
private fun RecentSearchRow(
    query: String,
    onOpen: () -> Unit,
    onForget: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(49.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "\u23F2",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 20.sp,
            modifier = Modifier.padding(start = 8.dp, end = 13.dp)
        )
        Text(
            query,
            modifier = Modifier.weight(1f).clickable(onClick = onOpen),
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        TextButton(onClick = onForget) {
            Text("\u00D7", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 20.sp)
        }
    }
}

@Composable
private fun YouTubeMusicItemRow(
    item: MusicItem,
    onClick: () -> Unit,
    showSongMenu: Boolean = false,
    isSaved: Boolean = false,
    playlists: List<MusicPlaylist> = emptyList(),
    onToggleSaved: (Song) -> Unit = {},
    onAddToPlaylist: (Song, String) -> Unit = { _, _ -> },
    onCreatePlaylist: (Song) -> Unit = {},
    currentTrackId: String? = null,
    isPlaying: Boolean = false,
    isBuffering: Boolean = false,
    onToggleSong: (Song) -> Unit = {}
) {
    val isArtist = item is ArtistItem
    val song = item as? Song
    var menuExpanded by remember(item.id) { mutableStateOf(false) }
    val isCurrentSong = song?.let { "youtube_music:" + it.id == currentTrackId } == true

    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        borderAlpha = 0.12f,
        elevation = 3.dp
    ) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(56.dp)
                .clip(if (isArtist) CircleShape else RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!item.thumbnail.isNullOrBlank()) {
                AsyncImage(
                    model = item.thumbnail,
                    contentDescription = item.title + " artwork",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text("\u266B", color = MaterialTheme.colorScheme.primary, fontSize = 25.sp)
            }
        }
        Column(
            modifier = Modifier.weight(1f).padding(start = 13.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                item.title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                item.subtitleLine(),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (song != null) {
            IconButton(
                onClick = { onToggleSong(song) },
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isCurrentSong && isBuffering) {
                        CircularProgressIndicator(Modifier.size(27.dp), strokeWidth = 2.dp)
                    } else if (isCurrentSong && isPlaying) {
                        PlayerGlyph(kind = "pause", tint = MaterialTheme.colorScheme.primary, size = 20.dp)
                    } else {
                        PlayerGlyph(kind = "play", tint = MaterialTheme.colorScheme.primary, size = 20.dp)
                    }
                }
            }
            if (showSongMenu) {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Song actions",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isSaved) "Remove from Library" else "Add to Library") },
                            onClick = {
                                menuExpanded = false
                                onToggleSaved(song)
                            }
                        )
                        if (playlists.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text("ADD TO PLAYLIST", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                enabled = false,
                                onClick = {}
                            )
                            playlists.forEach { playlist ->
                                DropdownMenuItem(
                                    text = { Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = {
                                        menuExpanded = false
                                        onAddToPlaylist(song, playlist.id)
                                    }
                                )
                            }
                        }
                        DropdownMenuItem(
                            text = { Text("Create playlist...") },
                            onClick = {
                                menuExpanded = false
                                onCreatePlaylist(song)
                            }
                        )
                    }
                }
            }
        } else {
            Text(
                "\u203A",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
    }
}

@Composable
private fun AlbumDetail(
    page: AlbumPage,
    onPlayAll: () -> Unit,
    onSong: (Song) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Artwork(page.album.thumbnail, Modifier.size(112.dp), rounded = true)
            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    page.album.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOfNotNull(page.album.artistLine.takeIf(String::isNotBlank), page.album.year)
                        .joinToString(" | "),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                    fontSize = 12.sp
                )
                Text("${page.songs.size} tracks", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onPlayAll, enabled = page.songs.isNotEmpty(), shape = RoundedCornerShape(22.dp)) {
            Text("\u25B6  Play album")
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 30.dp)
        ) {
            items(page.songs, key = { it.id }) { song ->
                YouTubeMusicItemRow(song, onClick = { onSong(song) })
            }
        }
    }
}

@Composable
private fun ArtistDetail(
    page: ArtistPage,
    onItem: (MusicItem) -> Unit,
    onPlay: (List<Song>) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Artwork(page.artist.thumbnail, Modifier.size(112.dp), rounded = false)
            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    page.artist.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                page.subscribers?.let {
                    Text(it, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f), fontSize = 11.sp)
                }
                page.description?.takeIf(String::isNotBlank)?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                        fontSize = 11.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            page.shelves.forEach { shelf ->
                item(key = "heading:${shelf.title}") {
                    Text(
                        shelf.title,
                        modifier = Modifier.padding(top = 14.dp, bottom = 7.dp),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (shelf.items.all { it is Song }) {
                    val songs = shelf.items.filterIsInstance<Song>()
                    item(key = "play:${shelf.title}") {
                        TextButton(
                            onClick = { onPlay(songs) },
                            enabled = songs.isNotEmpty()
                        ) { Text("\u25B6  Play songs") }
                    }
                }
                items(shelf.items, key = { it.id }) { item ->
                    YouTubeMusicItemRow(item, onClick = { onItem(item) })
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetail(
    page: PlaylistPage,
    onPlayAll: () -> Unit,
    onSong: (Song) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Artwork(page.playlist.thumbnail, Modifier.size(112.dp), rounded = true)
            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    page.playlist.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                page.author?.let {
                    Text(it, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f), fontSize = 12.sp)
                }
                page.count?.let {
                    Text(it, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onPlayAll, enabled = page.songs.isNotEmpty(), shape = RoundedCornerShape(22.dp)) {
            Text("\u25B6  Play playlist")
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 30.dp)
        ) {
            items(page.songs, key = { it.id }) { song ->
                YouTubeMusicItemRow(song, onClick = { onSong(song) })
            }
        }
    }
}

@Composable
private fun Artwork(
    url: String?,
    modifier: Modifier,
    rounded: Boolean
) {
    Box(
        modifier = modifier.clip(
            if (rounded) RoundedCornerShape(17.dp) else CircleShape
        ).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text("\u266B", color = MaterialTheme.colorScheme.primary, fontSize = 35.sp)
        }
    }
}

private fun MusicItem.subtitleLine(): String = when (this) {
    is Song -> listOfNotNull(
        artistLine.ifBlank { null },
        durationMs?.let { duration ->
            val seconds = (duration / 1000).coerceAtLeast(0L)
            "%d:%02d".format(seconds / 60, seconds % 60)
        }
    ).joinToString(" | ").ifBlank { "Song" }
    is AlbumItem -> listOfNotNull(artistLine.takeIf(String::isNotBlank), year).joinToString(" | ").ifBlank { "Album" }
    is ArtistItem -> subtitle?.ifBlank { null } ?: "Artist"
    is PlaylistItem -> subtitle?.ifBlank { null } ?: "Playlist"
}

private fun SearchFilter.searchLabel(): String = when (this) {
    SearchFilter.All -> "All"
    SearchFilter.Songs -> "Songs"
    SearchFilter.Albums -> "Albums"
    SearchFilter.Artists -> "Artists"
    SearchFilter.Playlists -> "Playlists"
    SearchFilter.Videos -> "Videos"
}
