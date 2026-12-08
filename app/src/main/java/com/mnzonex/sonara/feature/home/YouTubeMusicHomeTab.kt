package com.mnzonex.sonara.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.mnzonex.sonara.R
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.mnzonex.sonara.source.youtube.model.AlbumItem
import com.mnzonex.sonara.source.youtube.model.ArtistItem
import com.mnzonex.sonara.source.youtube.model.Category
import com.mnzonex.sonara.source.youtube.model.MusicItem
import com.mnzonex.sonara.source.youtube.model.PlaylistItem
import com.mnzonex.sonara.source.youtube.model.Shelf
import com.mnzonex.sonara.source.youtube.model.Song
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.feature.player.TrackArtwork

@Composable
fun YouTubeMusicHomeTab(
    shelves: List<Shelf>,
    shortcuts: List<Category>,
    isLoading: Boolean,
    error: String?,
    selectedCategory: Category?,
    recentlyPlayed: List<Track>,
    mostPlayed: List<Track>,
    onPlayLocalTrack: (Track) -> Unit,
    onSearch: (String) -> Unit,
    onOpenItem: (MusicItem) -> Unit,
    onOpenCategory: (Category) -> Unit,
    onBackFromCategory: () -> Unit,
    onRetry: () -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "sonara",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    )
                    Text(
                        text = "MUSIC FOR YOUR MOMENT",
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.8.sp
                    )
                }
                Image(
                    painter = painterResource(R.drawable.sonara_glass_icon),
                    contentDescription = "MN Sonara",
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (selectedCategory == null) "Discover" else selectedCategory.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 22.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.45).sp
                )
                Surface(
                    onClick = { onSearch("") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(25.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 17.dp, vertical = 17.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("⌕", color = MaterialTheme.colorScheme.primary, fontSize = 25.sp)
                        Text(
                            "Songs, artists, albums and more",
                            modifier = Modifier.weight(1f).padding(start = 10.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                            fontSize = 14.sp
                        )
                        Text(
                            "SEARCH",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
            }
        }

        if (selectedCategory == null && recentlyPlayed.isNotEmpty()) {
            item {
                LocalTrackShelf(
                    title = "Recently played",
                    tracks = recentlyPlayed.take(12),
                    onPlay = onPlayLocalTrack
                )
            }
        }

        if (selectedCategory == null && mostPlayed.isNotEmpty()) {
            item {
                LocalTrackShelf(
                    title = "Your rotation",
                    tracks = mostPlayed.take(12),
                    onPlay = onPlayLocalTrack
                )
            }
        }

        if (selectedCategory != null) {
            item {
                Text(
                    text = "‹  Back to your music",
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onBackFromCategory)
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else if (shortcuts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeading("Explore")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        items(shortcuts, key = { it.browseId }) { category ->
                            Surface(
                                onClick = { onOpenCategory(category) },
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    category.title,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isLoading && shelves.isEmpty() && recentlyPlayed.isEmpty() && mostPlayed.isEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            "  Loading your music…",
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                            fontSize = 13.sp
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(3) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    Modifier.size(148.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {}
                                Surface(
                                    Modifier.width(112.dp).height(12.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {}
                                Surface(
                                    Modifier.width(76.dp).height(9.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                ) {}
                            }
                        }
                    }
                }
            }
        }

        if (error != null && shelves.isEmpty() && recentlyPlayed.isEmpty() && mostPlayed.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Text("Couldn’t load YouTube Music", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(error, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 12.sp)
                        Text(
                            "TRY AGAIN",
                            Modifier.clickable(onClick = onRetry).padding(vertical = 5.dp),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        if (error != null && shelves.isNotEmpty()) {
            item {
                Text(
                    "Some music sections couldn’t refresh. Showing the sections that loaded.",
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f),
                    fontSize = 11.sp
                )
            }
        }

        items(shelves.filter { it.items.isNotEmpty() }, key = { it.title + (it.subtitle ?: "") }) { shelf ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(Modifier.weight(1f)) {
                        SectionHeading(shelf.title)
                        shelf.subtitle?.takeIf(String::isNotBlank)?.let {
                            Text(
                                it,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    items(shelf.items.distinctBy { it.id }, key = { it.id }) { item ->
                        MusicCoverTile(
                            item = item,
                            onClick = { onOpenItem(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalTrackShelf(
    title: String,
    tracks: List<Track>,
    onPlay: (Track) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        SectionHeading(title)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            items(tracks.distinctBy(Track::id), key = Track::id) { track ->
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .clickable { onPlay(track) },
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    TrackArtwork(
                        artworkUri = track.artworkUri,
                        sourceUri = track.playbackUri,
                        description = "Artwork for ${track.title}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(17.dp))
                    )
                    Text(
                        track.title,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        track.artist,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        title,
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp
    )
}

@Composable
private fun MusicCoverTile(
    item: MusicItem,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val artist = item is ArtistItem
    val coverShape = if (artist) CircleShape else RoundedCornerShape(18.dp)
    val subtitle = when (item) {
        is Song -> item.artistLine.ifBlank { if (item.isVideo) "Video" else "Song" }
        is AlbumItem -> item.artistLine.ifBlank { item.year.orEmpty() }
        is ArtistItem -> item.subtitle.orEmpty()
        is PlaylistItem -> item.subtitle.orEmpty()
    }

    Column(
        modifier = Modifier
            .width(148.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(coverShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val imageRequest = remember(item.thumbnail) {
                ImageRequest.Builder(context)
                    .data(item.thumbnail)
                    .crossfade(180)
                    .build()
            }
            if (!item.thumbnail.isNullOrBlank()) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text("♫", color = MaterialTheme.colorScheme.primary, fontSize = 36.sp)
            }
            if (item is Song) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.82f)
                ) {
                    Text(
                        if (item.isVideo) "VIDEO" else "SONG",
                        Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    )
                }
            }
        }
        Text(
            item.title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            subtitle.ifBlank { "YouTube Music" },
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
