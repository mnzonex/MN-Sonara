package com.mnzonex.sonara.feature.search

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mnzonex.sonara.source.youtube.YouTubeMusicCatalogProvider
import com.mnzonex.sonara.source.youtube.model.AlbumItem
import com.mnzonex.sonara.source.youtube.model.AlbumPage
import com.mnzonex.sonara.source.youtube.model.ArtistItem
import com.mnzonex.sonara.source.youtube.model.ArtistPage
import com.mnzonex.sonara.source.youtube.model.MusicItem
import com.mnzonex.sonara.source.youtube.model.PlaylistItem
import com.mnzonex.sonara.source.youtube.model.PlaylistPage
import com.mnzonex.sonara.source.youtube.model.SearchFilter
import com.mnzonex.sonara.source.youtube.model.SearchPage
import com.mnzonex.sonara.source.youtube.model.Song
import com.mnzonex.sonara.source.youtube.model.Suggestions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val YOUTUBE_FILTERS = listOf(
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
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf(SearchFilter.All) }
    var searchPage by remember { mutableStateOf<SearchPage?>(null) }
    var suggestions by remember { mutableStateOf(Suggestions()) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var selectedItem by remember { mutableStateOf<MusicItem?>(null) }
    var albumPage by remember { mutableStateOf<AlbumPage?>(null) }
    var artistPage by remember { mutableStateOf<ArtistPage?>(null) }
    var playlistPage by remember { mutableStateOf<PlaylistPage?>(null) }
    var detailLoading by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf<String?>(null) }

    var lyricsText by remember { mutableStateOf<String?>(null) }
    var lyricsSource by remember { mutableStateOf<String?>(null) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyricsError by remember { mutableStateOf<String?>(null) }

    fun submitSearch(text: String, selectedFilter: SearchFilter = filter) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        activeQuery = cleaned
        searching = true
        searchError = null
        searchPage = null
        scope.launch {
            try {
                searchPage = provider.searchPage(cleaned, selectedFilter)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                searchError = "YouTube Music search is unavailable. Check your connection and try again."
            } finally {
                searching = false
            }
        }
    }

    fun resetDetail() {
        selectedItem = null
        albumPage = null
        artistPage = null
        playlistPage = null
        detailLoading = false
        detailError = null
        lyricsText = null
        lyricsSource = null
        lyricsLoading = false
        lyricsError = null
    }

    fun selectItem(item: MusicItem) {
        resetDetail()
        selectedItem = item
        when (item) {
            is Song -> Unit
            is AlbumItem, is ArtistItem, is PlaylistItem -> {
                detailLoading = true
                scope.launch {
                    try {
                        when (item) {
                            is AlbumItem -> albumPage = provider.album(item.id)
                            is ArtistItem -> artistPage = provider.artist(item.id)
                            is PlaylistItem -> playlistPage = provider.playlist(item.id)
                            is Song -> Unit
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        detailError = "This page could not be loaded. Please try again."
                    } finally {
                        detailLoading = false
                    }
                }
            }
        }
    }

    fun fetchLyrics(song: Song) {
        lyricsLoading = true
        lyricsError = null
        lyricsText = null
        lyricsSource = null
        scope.launch {
            try {
                val next = provider.next(song.id)
                val browseId = next.lyricsBrowseId
                    ?: throw IllegalStateException("Lyrics are not available for this track.")
                val result = provider.lyrics(browseId)
                    ?: throw IllegalStateException("No lyrics were returned.")
                lyricsText = result.first
                lyricsSource = result.second?.takeIf(String::isNotBlank) ?: "YouTube Music"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                lyricsError = "Lyrics are not available right now. Please try again later."
            } finally {
                lyricsLoading = false
            }
        }
    }

    fun openSongInYouTubeMusic(song: Song) {
        val uri = Uri.parse("https://music.youtube.com/watch").buildUpon()
            .appendQueryParameter("v", song.id)
            .build()
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        }.onFailure {
            searchError = "No app or browser is available to open YouTube Music."
        }
    }

    BackHandler(enabled = selectedItem != null) {
        resetDetail()
    }

    LaunchedEffect(query, selectedItem, activeQuery) {
        if (selectedItem != null || activeQuery != null || query.trim().length < 2) {
            suggestions = Suggestions()
            return@LaunchedEffect
        }
        delay(420L)
        suggestions = try {
            provider.suggestions(query.trim())
        } catch (_: Exception) {
            Suggestions()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedItem?.title ?: "Discover music",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(
                        onClick = {
                            if (selectedItem != null) resetDetail() else onDismiss()
                        }
                    ) {
                        Text(if (selectedItem != null) "Back" else "Close")
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (selectedItem == null) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            activeQuery = null
                            searchPage = null
                            searchError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Search songs, artists and albums") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitSearch(query) }),
                        trailingIcon = {
                            TextButton(
                                onClick = { submitSearch(query) },
                                enabled = query.isNotBlank()
                            ) {
                                Text("Search")
                            }
                        }
                    )

                    Spacer(Modifier.height(8.dp))

                    if (activeQuery != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            YOUTUBE_FILTERS.forEach { option ->
                                FilterChip(
                                    selected = filter == option,
                                    onClick = {
                                        filter = option
                                        submitSearch(activeQuery.orEmpty(), option)
                                    },
                                    label = { Text(option.label()) }
                                )
                            }
                        }
                    }

                    when {
                        searching -> CenterMessage("Searching YouTube Music…", loading = true)
                        searchError != null -> CenterMessage(
                            searchError.orEmpty(),
                            action = { submitSearch(activeQuery ?: query) }
                        )
                        activeQuery != null && searchPage != null -> {
                            val results = remember(searchPage) {
                                buildList {
                                    searchPage?.top?.let(::add)
                                    searchPage?.shelves?.forEach { shelf -> addAll(shelf.items) }
                                }.distinctBy { it.id }
                            }
                            if (results.isEmpty()) {
                                CenterMessage("No matching music was found.")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    items(results, key = { it.id }) { item ->
                                        YouTubeMusicItemRow(item) { selectItem(item) }
                                    }
                                }
                            }
                        }
                        query.trim().length >= 2 -> {
                            val suggestionItems = suggestions.items
                            if (suggestionItems.isEmpty() && suggestions.texts.isEmpty()) {
                                CenterMessage("Keep typing to find songs, artists and albums.")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    items(suggestionItems, key = { "suggest_" + it.id }) { item ->
                                        YouTubeMusicItemRow(item) { selectItem(item) }
                                    }
                                    items(suggestions.texts, key = { "text_" + it }) { suggestion ->
                                        TextButton(
                                            onClick = {
                                                query = suggestion
                                                submitSearch(suggestion)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                suggestion,
                                                modifier = Modifier.fillMaxWidth(),
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        else -> CenterMessage("Search YouTube Music for songs, albums, artists and playlists.")
                    }
                } else {
                    when {
                        detailLoading -> CenterMessage("Loading music details…", loading = true)
                        detailError != null -> CenterMessage(
                            detailError.orEmpty(),
                            action = { selectedItem?.let { selectItem(it) } }
                        )
                        selectedItem is Song -> {
                            YouTubeSongDetail(
                                song = selectedItem as Song,
                                lyricsText = lyricsText,
                                lyricsSource = lyricsSource,
                                lyricsLoading = lyricsLoading,
                                lyricsError = lyricsError,
                                onOpen = { openSongInYouTubeMusic(selectedItem as Song) },
                                onLoadLyrics = { fetchLyrics(selectedItem as Song) }
                            )
                        }
                        albumPage != null -> YouTubeAlbumDetail(
                            page = albumPage!!,
                            onSong = ::selectItem,
                            onArtist = { artist ->
                                artist.id?.takeIf(String::isNotBlank)?.let { id ->
                                    selectItem(ArtistItem(id, artist.name))
                                }
                            }
                        )
                        artistPage != null -> YouTubeArtistDetail(
                            page = artistPage!!,
                            onItem = ::selectItem
                        )
                        playlistPage != null -> YouTubePlaylistDetail(
                            page = playlistPage!!,
                            onSong = ::selectItem
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterMessage(
    message: String,
    loading: Boolean = false,
    action: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (loading) CircularProgressIndicator()
        Text(
            text = message,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.68f),
            fontSize = 14.sp
        )
        if (action != null) TextButton(onClick = action) { Text("Try again") }
    }
}

@Composable
private fun YouTubeMusicItemRow(
    item: MusicItem,
    onClick: () -> Unit
) {
    val artist = item is ArtistItem
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!item.thumbnail.isNullOrBlank()) {
            AsyncImage(
                model = item.thumbnail,
                contentDescription = item.title + " artwork",
                modifier = Modifier
                    .size(54.dp)
                    .clip(if (artist) CircleShape else RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(if (artist) CircleShape else RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text("♪", color = MaterialTheme.colorScheme.primary, fontSize = 25.sp)
            }
        }

        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                item.subtitleText(),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            item.typeLabel(),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun YouTubeSongDetail(
    song: Song,
    lyricsText: String?,
    lyricsSource: String?,
    lyricsLoading: Boolean,
    lyricsError: String?,
    onOpen: () -> Unit,
    onLoadLyrics: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!song.thumbnail.isNullOrBlank()) {
            AsyncImage(
                model = song.thumbnail,
                contentDescription = song.title + " artwork",
                modifier = Modifier
                    .size(176.dp)
                    .clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Crop
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            song.title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            song.artistLine.ifBlank { "Unknown artist" },
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
            fontSize = 14.sp
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = onOpen) { Text("Open in YouTube Music") }
        TextButton(onClick = onLoadLyrics, enabled = !lyricsLoading) {
            Text(if (lyricsLoading) "Finding lyrics…" else "Show lyrics")
        }
        when {
            lyricsLoading -> CircularProgressIndicator(Modifier.size(22.dp))
            lyricsError != null -> Text(
                lyricsError,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.64f),
                fontSize = 13.sp
            )
            lyricsText != null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 8.dp)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    "LYRICS · " + (lyricsSource ?: "YouTube Music"),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        Text(
                            lyricsText,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            lineHeight = 25.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YouTubeAlbumDetail(
    page: AlbumPage,
    onSong: (MusicItem) -> Unit,
    onArtist: (com.mnzonex.sonara.source.youtube.model.ArtistRef) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            page.album.thumbnail?.let { image ->
                AsyncImage(
                    model = image,
                    contentDescription = page.album.title + " artwork",
                    modifier = Modifier.size(108.dp).clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    page.album.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    listOfNotNull(page.album.artistLine.takeIf(String::isNotBlank), page.album.year)
                        .joinToString(" · "),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                    fontSize = 13.sp
                )
                page.album.artists.forEach { artist ->
                    TextButton(
                        onClick = { onArtist(artist) },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Open " + artist.name)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            page.songs.size.toString() + " tracks",
            color = MaterialTheme.colorScheme.primary,
            fontSize = 12.sp
        )
        LazyColumn(Modifier.fillMaxSize()) {
            items(page.songs, key = { it.id }) { song ->
                YouTubeMusicItemRow(song) { onSong(song) }
            }
        }
    }
}

@Composable
private fun YouTubeArtistDetail(
    page: ArtistPage,
    onItem: (MusicItem) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            page.artist.thumbnail?.let { image ->
                AsyncImage(
                    model = image,
                    contentDescription = page.artist.title + " image",
                    modifier = Modifier.size(108.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    page.artist.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                page.subscribers?.let {
                    Text(it, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f), fontSize = 12.sp)
                }
                page.description?.takeIf(String::isNotBlank)?.let {
                    Text(
                        it.take(180),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            page.shelves.forEach { shelf ->
                item(key = "section_" + shelf.title) {
                    Text(
                        shelf.title,
                        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(shelf.items, key = { it.id }) { item ->
                    YouTubeMusicItemRow(item) { onItem(item) }
                }
            }
        }
    }
}

@Composable
private fun YouTubePlaylistDetail(
    page: PlaylistPage,
    onSong: (MusicItem) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            page.playlist.thumbnail?.let { image ->
                AsyncImage(
                    model = image,
                    contentDescription = page.playlist.title + " artwork",
                    modifier = Modifier.size(108.dp).clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    page.playlist.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )
                page.author?.let {
                    Text(it, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f), fontSize = 12.sp)
                }
                page.count?.let {
                    Text(it, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f), fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(page.songs, key = { it.id }) { song ->
                YouTubeMusicItemRow(song) { onSong(song) }
            }
        }
    }
}

private fun MusicItem.subtitleText(): String = when (this) {
    is Song -> listOfNotNull(
        artistLine.ifBlank { null },
        durationMs?.let(::formatDuration)
    ).joinToString(" · ").ifBlank { if (isVideo) "Music video" else "Song" }
    is AlbumItem -> listOfNotNull(artistLine.ifBlank { null }, year).joinToString(" · ").ifBlank { "Album" }
    is ArtistItem -> subtitle?.ifBlank { null } ?: "Artist"
    is PlaylistItem -> subtitle?.ifBlank { null } ?: "Playlist"
}

private fun MusicItem.typeLabel(): String = when (this) {
    is Song -> if (isVideo) "VIDEO" else "SONG"
    is AlbumItem -> if (isSingle) "SINGLE" else "ALBUM"
    is ArtistItem -> "ARTIST"
    is PlaylistItem -> "PLAYLIST"
}

private fun SearchFilter.label(): String = when (this) {
    SearchFilter.All -> "All"
    SearchFilter.Songs -> "Songs"
    SearchFilter.Albums -> "Albums"
    SearchFilter.Artists -> "Artists"
    SearchFilter.Playlists -> "Playlists"
    SearchFilter.Videos -> "Videos"
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
