package com.mnzonex.sonara.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnzonex.sonara.R
import com.mnzonex.sonara.core.designsystem.theme.GlassChip
import com.mnzonex.sonara.core.designsystem.theme.GlassGlyphButton
import com.mnzonex.sonara.core.designsystem.theme.GlassPanel
import com.mnzonex.sonara.core.designsystem.theme.GlassSectionTitle
import com.mnzonex.sonara.core.designsystem.theme.GradientCircleButton
import com.mnzonex.sonara.core.designsystem.theme.SonaraGlyph
import com.mnzonex.sonara.core.designsystem.theme.SonaraGradients
import com.mnzonex.sonara.feature.player.TrackArtwork
import com.mnzonex.sonara.feature.player.prefetchRemoteArtwork
import com.mnzonex.sonara.source.youtube.model.AlbumItem
import com.mnzonex.sonara.source.youtube.model.ArtistItem
import com.mnzonex.sonara.source.youtube.model.Category
import com.mnzonex.sonara.source.youtube.model.MusicItem
import com.mnzonex.sonara.source.youtube.model.PlaylistItem
import com.mnzonex.sonara.source.youtube.model.Shelf
import com.mnzonex.sonara.source.youtube.model.Song
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.snapshotFlow

private val EdgePadding = 20.dp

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
    onRetry: () -> Unit,
    isLoadingMore: Boolean = false,
    hasMore: Boolean = false,
    onLoadMore: () -> Unit = {}
) {
    val listState = rememberLazyListState()
    LaunchedEffect(listState, hasMore, isLoadingMore, selectedCategory) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible to layout.totalItemsCount
        }
            .distinctUntilChanged()
            .filter { (last, total) -> hasMore && !isLoadingMore && total > 0 && last >= total - 3 }
            .collect { onLoadMore() }
    }

    val visibleShelves = remember(shelves) {
        shelves.filter { it.items.isNotEmpty() }
            .map { shelf -> shelf to shelf.items.distinctBy { it.id } }
    }
    val context = LocalContext.current
    val prefetchedArtworkUrls = remember { mutableSetOf<String>() }
    val greeting = remember { greetingForNow() }
    val heroItem = remember(visibleShelves) { visibleShelves.firstOrNull()?.second?.firstOrNull() }
    val artworkToPrefetch = remember(visibleShelves, heroItem?.id) {
        visibleShelves.take(3)
            .flatMap { (_, items) -> items.take(4) }
            .distinctBy { it.id }
            .filterNot { it.id == heroItem?.id }
            .mapNotNull { item ->
                item.thumbnail?.takeIf(String::isNotBlank)?.let { url -> url to 320 }
            }
            .distinctBy { it.first }
            .take(8)
    }
    LaunchedEffect(artworkToPrefetch) {
        // The hero loads at normal priority. Warm only upcoming covers in a paced batch
        // so speculative image work does not compete with playback or visible content.
        artworkToPrefetch.forEach { (url, maxDimension) ->
            if (prefetchedArtworkUrls.add(url)) {
                delay(140L)
                prefetchRemoteArtwork(context, url, maxDimension = maxDimension)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp)
    ) {
        item(key = "sonara-home-header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = EdgePadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        greeting,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    )
                    Text(
                        "What do you want\nto hear today?",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 29.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.9).sp
                    )
                }
                GlassPanel(
                    modifier = Modifier.size(52.dp),
                    shape = CircleShape
                ) {
                    Image(
                        painter = painterResource(R.drawable.sonara_brandmark),
                        contentDescription = "Sonara",
                        modifier = Modifier.align(Alignment.Center).size(32.dp)
                    )
                }
            }
        }

        item(key = "sonara-home-search") {
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = EdgePadding)
                    .clickable { onSearch("") },
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(54.dp).padding(start = 18.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SonaraGlyph("search", MaterialTheme.colorScheme.onSurfaceVariant, 21.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Search songs, artists, albums",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(SonaraGradients.Brand),
                        contentAlignment = Alignment.Center
                    ) {
                        SonaraGlyph("sound", Color.White, 19.dp)
                    }
                }
            }
        }

        if (selectedCategory != null) {
            item(key = "sonara-category-back") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = EdgePadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GlassGlyphButton(
                        onClick = onBackFromCategory,
                        glyph = "back",
                        size = 44.dp,
                        glyphSize = 20.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            "MOOD",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            selectedCategory.title,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else if (shortcuts.isNotEmpty()) {
            item(key = "sonara-moods") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassSectionTitle(
                        title = "Pick a mood",
                        subtitle = "Find a sound for this moment",
                        modifier = Modifier.padding(horizontal = EdgePadding)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = EdgePadding),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(shortcuts, key = { _, it -> it.browseId }) { index, category ->
                            GlassChip(
                                label = category.title,
                                selected = false,
                                onClick = { onOpenCategory(category) },
                                accent = SonaraGradients.Accents[index % SonaraGradients.Accents.size]
                            )
                        }
                    }
                }
            }
        }

        if (selectedCategory == null && heroItem != null) {
            item(key = "sonara-hero") {
                HeroCard(item = heroItem, onClick = { onOpenItem(heroItem) })
            }
        }

        if (isLoading && shelves.isEmpty() && error == null) {
            item(key = "sonara-home-loading") {
                Column(
                    modifier = Modifier.padding(horizontal = EdgePadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            "Tuning your music…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    }
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1.6f),
                        shape = RoundedCornerShape(30.dp)
                    ) {}
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        repeat(2) {
                            GlassPanel(
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                shape = RoundedCornerShape(22.dp)
                            ) {}
                        }
                    }
                }
            }
        }

        if (error != null && shelves.isEmpty()) {
            item(key = "sonara-home-error") {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = EdgePadding),
                    shape = RoundedCornerShape(26.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Online music unavailable",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            error,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SonaraGradients.Brand)
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 22.dp, vertical = 11.dp)
                        ) {
                            Text(
                                "Try again",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (error != null && shelves.isNotEmpty()) {
            item(key = "sonara-home-refresh-warning") {
                Text(
                    "Some sections couldn't refresh. Showing available music.",
                    modifier = Modifier.padding(horizontal = EdgePadding),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
        }

        itemsIndexed(
            items = visibleShelves,
            key = { _, pair -> pair.first.title + (pair.first.subtitle ?: "") }
        ) { shelfIndex, (shelf, shelfItems) ->
            val coverSize = if (shelfIndex == 0) 172.dp else 146.dp
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                GlassSectionTitle(
                    title = shelf.title,
                    subtitle = shelf.subtitle,
                    modifier = Modifier.padding(horizontal = EdgePadding)
                )
                val shelfListState = rememberLazyListState()
                LaunchedEffect(shelfListState, shelfItems) {
                    snapshotFlow {
                        shelfListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                    }
                        .distinctUntilChanged()
                        .filter { it >= 0 && it < shelfItems.lastIndex }
                        .collectLatest { lastVisibleIndex ->
                            // Wait for a horizontal scroll burst to settle, then warm the next
                            // few covers. The rolling window has no end-of-feed image cap.
                            delay(160L)
                            shelfItems.drop(lastVisibleIndex + 1).take(4).forEach { nextItem ->
                                val imageUrl = nextItem.thumbnail?.takeIf(String::isNotBlank)
                                if (imageUrl != null && prefetchedArtworkUrls.add(imageUrl)) {
                                    prefetchRemoteArtwork(context, imageUrl, maxDimension = 320)
                                    delay(100L)
                                }
                            }
                        }
                }
                LazyRow(
                    state = shelfListState,
                    contentPadding = PaddingValues(horizontal = EdgePadding),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(shelfItems, key = { _, it -> it.id }) { _, item ->
                        MusicCoverTile(
                            item = item,
                            coverSize = coverSize,
                            onClick = { onOpenItem(item) }
                        )
                    }
                }
            }
        }
        if (isLoadingMore) {
            item(key = "sonara-home-load-more") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }
        }
    }
}

private fun greetingForNow(): String {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        hour < 5 -> "LATE NIGHT VIBES"
        hour < 12 -> "GOOD MORNING"
        hour < 17 -> "GOOD AFTERNOON"
        hour < 22 -> "GOOD EVENING"
        else -> "LATE NIGHT VIBES"
    }
}

private fun MusicItem.homeSubtitle(): String = when (this) {
    is Song -> artistLine.ifBlank { if (isVideo) "Video" else "Song" }
    is AlbumItem -> artistLine.ifBlank { year.orEmpty() }
    is ArtistItem -> subtitle.orEmpty()
    is PlaylistItem -> subtitle.orEmpty()
}

@Composable
private fun HeroCard(
    item: MusicItem,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EdgePadding)
            .aspectRatio(1.38f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        TrackArtwork(
            artworkUri = item.thumbnail,
            sourceUri = null,
            description = item.title,
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            remoteMaxDimension = 512,
            localMaxDimension = 768
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.10f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.86f)
                    )
                )
            )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.38f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                "FEATURED",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, bottom = 18.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    item.title,
                    color = Color.White,
                    fontSize = 22.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.homeSubtitle().ifBlank { "YouTube Music" },
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(12.dp))
            GradientCircleButton(onClick = onClick, size = 56.dp) {
                SonaraGlyph("play", Color.White, 26.dp)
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
    val shape = if (isArtist) CircleShape else RoundedCornerShape(24.dp)

    Column(
        modifier = Modifier.width(coverSize).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            TrackArtwork(
                artworkUri = item.thumbnail,
                sourceUri = null,
                description = item.title,
                modifier = Modifier.fillMaxSize(),
                shape = shape,
                remoteMaxDimension = 320,
                localMaxDimension = 384
            )
            if (!isArtist) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(9.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.46f)),
                    contentAlignment = Alignment.Center
                ) {
                    SonaraGlyph("play", Color.White, 17.dp)
                }
            }
            if (item is Song && item.isVideo) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(9.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        "VIDEO",
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = if (isArtist) 0.dp else 2.dp),
            horizontalAlignment = if (isArtist) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                item.title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                minLines = 2,
                lineHeight = 17.sp,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                item.homeSubtitle().ifBlank { "YouTube Music" },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
