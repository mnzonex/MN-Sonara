package com.mnzonex.sonara.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnzonex.sonara.R
import com.mnzonex.sonara.core.designsystem.theme.GlassChip
import com.mnzonex.sonara.core.designsystem.theme.GlassResourceIconButton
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
    val coverSize = 136.dp
    val visibleShelves = remember(shelves) {
        shelves.filter { it.items.isNotEmpty() }
            .map { shelf -> shelf to shelf.items.distinctBy { it.id } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "sonara-home-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.sonara_brandmark),
                    contentDescription = "Sonara",
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        "sonara",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp
                    )
                    Text(
                        "MUSIC FOR YOUR MOMENT",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.25.sp
                    )
                }
                GlassResourceIconButton(
                    onClick = { onSearch("") },
                    iconRes = R.drawable.ph_magnifying_glass,
                    contentDescription = "Search music",
                    size = 42.dp,
                    iconSize = 21.dp
                )
            }
        }

        val featuredItem = visibleShelves.firstOrNull()?.second?.firstOrNull()
        if (selectedCategory == null && featuredItem != null) {
            item(key = "sonara-featured-pick") {
                FeaturedMusicCard(item = featuredItem, onClick = { onOpenItem(featuredItem) })
            }
        }

        if (selectedCategory != null) {
            item(key = "sonara-category-back") {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onBackFromCategory)
                        .padding(vertical = 5.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    androidx.compose.material3.Icon(
                        painterResource(R.drawable.ph_caret_left),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        "Your music",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else if (shortcuts.isNotEmpty()) {
            item(key = "sonara-moods") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

        if (isLoading && shelves.isEmpty() && error == null) {
            item(key = "sonara-home-loading") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.fillMaxWidth().height(2.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        androidx.compose.material3.LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                            trackColor = Color.Transparent
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                        items(3) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    modifier = Modifier.size(coverSize),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {}
                                Surface(
                                    modifier = Modifier.width(96.dp).height(10.dp),
                                    shape = RoundedCornerShape(5.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {}
                            }
                        }
                    }
                }
            }
        }

        if (error != null && shelves.isEmpty()) {
            item(key = "sonara-home-error") {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        "Online music unavailable",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        "Try again",
                        modifier = Modifier.clickable(onClick = onRetry).padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (error != null && shelves.isNotEmpty()) {
            item(key = "sonara-home-refresh-warning") {
                Text(
                    "Some sections couldn't refresh. Showing available music.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }

        items(
            items = visibleShelves,
            key = { (shelf, _) -> shelf.title + (shelf.subtitle ?: "") }
        ) { (shelf, shelfItems) ->
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                GlassSectionTitle(
                    title = shelf.title,
                    subtitle = shelf.subtitle
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(shelfItems, key = { it.id }) { item ->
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
private fun FeaturedMusicCard(item: MusicItem, onClick: () -> Unit) {
    val subtitle = when (item) {
        is Song -> item.artistLine.ifBlank { "A Sonara pick" }
        is AlbumItem -> item.artistLine.ifBlank { item.year.orEmpty() }
        is ArtistItem -> item.subtitle.orEmpty()
        is PlaylistItem -> item.subtitle.orEmpty()
    }
    Box(
        modifier = Modifier.fillMaxWidth().height(214.dp)
            .clip(RoundedCornerShape(26.dp)).clickable(onClick = onClick)
    ) {
        TrackArtwork(
            artworkUri = item.thumbnail,
            sourceUri = null,
            description = "Featured artwork for ${item.title}",
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(26.dp)
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.06f),
                    0.38f to Color.Black.copy(alpha = 0.18f),
                    1f to Color.Black.copy(alpha = 0.82f)
                )
            )
        )
        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(0.78f)
                .padding(start = 18.dp, end = 8.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                "SONARA FEATURED",
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
            Text(
                item.title,
                color = Color.White,
                fontSize = 21.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle.ifBlank { "Picked for your next listen" },
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            onClick = onClick,
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).size(46.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 7.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ph_play),
                    contentDescription = "Play ${item.title}",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun MusicCoverTile(
    item: MusicItem,
    coverSize: Dp,
    onClick: () -> Unit
) {
    val isArtist = item is ArtistItem
    val shape = if (isArtist) CircleShape else RoundedCornerShape(18.dp)
    val subtitle = when (item) {
        is Song -> item.artistLine.ifBlank { if (item.isVideo) "Video" else "Song" }
        is AlbumItem -> item.artistLine.ifBlank { item.year.orEmpty() }
        is ArtistItem -> item.subtitle.orEmpty()
        is PlaylistItem -> item.subtitle.orEmpty()
    }

    Column(
        modifier = Modifier.width(coverSize).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            TrackArtwork(
                artworkUri = item.thumbnail,
                sourceUri = null,
                description = item.title,
                modifier = Modifier.fillMaxSize(),
                shape = shape
            )
            if (item is Song && item.isVideo) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Text(
                        "VIDEO",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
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
            lineHeight = 16.sp,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            subtitle.ifBlank { "YouTube Music" },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
