package com.mnzonex.sonara.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.filled.PlayArrow
import com.mnzonex.sonara.core.designsystem.theme.GlassChip
import com.mnzonex.sonara.core.designsystem.theme.GlassIconButton
import com.mnzonex.sonara.core.designsystem.theme.GlassPanel
import com.mnzonex.sonara.R
import com.mnzonex.sonara.core.designsystem.theme.GlassSectionTitle
import com.mnzonex.sonara.feature.player.TrackArtwork
import com.mnzonex.sonara.source.youtube.model.AlbumItem
import com.mnzonex.sonara.source.youtube.model.ArtistItem
import com.mnzonex.sonara.source.youtube.model.Category
import com.mnzonex.sonara.source.youtube.model.MusicItem
import com.mnzonex.sonara.source.youtube.model.PlaylistItem
import com.mnzonex.sonara.source.youtube.model.Shelf
import com.mnzonex.sonara.source.youtube.model.Song

@Composable
fun YouTubeMusicHomeTab(
    shelves: List<Shelf>,
    shortcuts: List<Category>,
    isLoading: Boolean,
    error: String?,
    selectedCategory: Category?,
    onSearch: (String) -> Unit,
    onOpenItem: (MusicItem) -> Unit,
    onOpenCategory: (Category) -> Unit,
    onBackFromCategory: () -> Unit,
    onRetry: () -> Unit
) {
    val coverSize = (LocalConfiguration.current.screenWidthDp.dp * 0.36f).coerceIn(118.dp, 146.dp)
    val visibleShelves = remember(shelves) {
        shelves.filter { it.items.isNotEmpty() }
            .map { shelf -> shelf to shelf.items.distinctBy { it.id } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.sonara_brandmark),
                        contentDescription = "Sonara",
                        modifier = Modifier.size(38.dp)
                    )
                    Column {
                        Text(
                            text = "sonara",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.9).sp
                        )
                        Text(
                            text = "YOUR WORLD. YOUR SOUND.",
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.65.sp
                        )
                    }
                }
                GlassIconButton(
                    onClick = { onSearch("") },
                    icon = Icons.Outlined.Search,
                    contentDescription = "Search music",
                    size = 50.dp,
                    iconSize = 23.dp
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
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    borderAlpha = 0.13f,
                    elevation = 3.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassSectionTitle(
                            title = "Browse by mood",
                            subtitle = "Find a sound for this moment"
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(shortcuts, key = { it.browseId }) { category ->
                                GlassChip(
                                    label = category.title,
                                    selected = false,
                                    onClick = { onOpenCategory(category) },
                                    compact = true
                                )
                            }
                        }
                    }
                }
            }
        }

        val featuredItem = visibleShelves.firstOrNull()?.second?.firstOrNull()
        if (featuredItem != null && selectedCategory == null) {
            item(key = "sonara-featured-\u0024{featuredItem.id}") {
                FeaturedMusicCard(item = featuredItem, onClick = { onOpenItem(featuredItem) })
            }
        }

        if (isLoading && shelves.isEmpty()) {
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

        if (error != null && shelves.isEmpty()) {
            item {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(25.dp),
                    borderAlpha = 0.24f
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Text("Couldn’t load YouTube Music", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(error, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), fontSize = 12.sp)
                        Text(
                            "TRY AGAIN  ↗",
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

        items(visibleShelves, key = { it.first.title + (it.first.subtitle ?: "") }) { (shelf, shelfItems) ->
            val itemsForShelf = if (shelfItems.firstOrNull()?.id == featuredItem?.id) {
                shelfItems.drop(1)
            } else {
                shelfItems
            }
            if (itemsForShelf.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    GlassSectionTitle(
                        title = shelf.title,
                        subtitle = shelf.subtitle
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(itemsForShelf, key = { it.id }) { item ->
                        MusicCoverTile(
                            item = item,
                            coverSize = coverSize,
                            onClick = { onOpenItem(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String) {
    GlassSectionTitle(title = title)
}

@Composable
private fun FeaturedMusicCard(
    item: MusicItem,
    onClick: () -> Unit
) {
    val subtitle = when (item) {
        is Song -> item.artistLine.ifBlank { "SONARA PICK" }
        is AlbumItem -> item.artistLine.ifBlank { "ALBUM" }
        is ArtistItem -> item.subtitle.orEmpty().ifBlank { "ARTIST" }
        is PlaylistItem -> item.subtitle.orEmpty().ifBlank { "PLAYLIST" }
    }
    GlassPanel(
        modifier = Modifier.fillMaxWidth().height(198.dp),
        shape = RoundedCornerShape(29.dp),
        borderAlpha = 0.34f,
        elevation = 15.dp
    ) {
        Box(Modifier.fillMaxSize()) {
            TrackArtwork(
                artworkUri = item.thumbnail,
                sourceUri = null,
                description = "Featured ${item.title}",
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(29.dp)
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.06f),
                        0.38f to Color.Black.copy(alpha = 0.22f),
                        1f to Color.Black.copy(alpha = 0.86f)
                    )
                )
            )
            Surface(
                modifier = Modifier.align(Alignment.TopStart).padding(15.dp),
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.30f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
            ) {
                Text(
                    "MADE FOR THIS MOMENT",
                    Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.15.sp
                )
            }
            Column(
                modifier = Modifier.align(Alignment.BottomStart)
                    .fillMaxWidth(0.76f)
                    .padding(start = 18.dp, end = 8.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    item.title,
                    color = Color.White,
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            GlassIconButton(
                onClick = onClick,
                icon = Icons.Filled.PlayArrow,
                contentDescription = "Open ${item.title}",
                modifier = Modifier.align(Alignment.BottomEnd).padding(17.dp),
                selected = true,
                size = 52.dp,
                iconSize = 29.dp
            )
        }
    }
}

@Composable
private fun MusicCoverTile(
    item: MusicItem,
    coverSize: Dp,
    onClick: () -> Unit
) {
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
            .width(coverSize)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(coverShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.28f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    ),
                    coverShape
                ),
            contentAlignment = Alignment.Center
        ) {
            TrackArtwork(
                artworkUri = item.thumbnail,
                sourceUri = null,
                description = item.title,
                modifier = Modifier.fillMaxSize(),
                shape = coverShape
            )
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
