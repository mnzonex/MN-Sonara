package com.mnzonex.sonara.feature.player

import androidx.activity.compose.BackHandler
import androidx.core.content.edit
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import android.os.SystemClock
import com.mnzonex.sonara.R
import com.mnzonex.sonara.core.designsystem.theme.AuroraBackdrop
import com.mnzonex.sonara.core.designsystem.theme.GlassChip
import com.mnzonex.sonara.core.designsystem.theme.GlassPanel
import com.mnzonex.sonara.core.player.PlaybackSnapshot
import com.mnzonex.sonara.feature.home.PlaybackProgress
import com.mnzonex.sonara.feature.player.lyrics.Lrc
import com.mnzonex.sonara.feature.player.lyrics.Lyrics
import com.mnzonex.sonara.feature.player.lyrics.LyricsRepository
import com.mnzonex.sonara.feature.player.lyrics.LyricsSource
import com.mnzonex.sonara.domain.model.MusicPlaylist
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.source.youtube.YouTubeMusicCatalogProvider
import com.mnzonex.sonara.source.youtube.model.Song
import kotlinx.coroutines.CancellationException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale

private enum class PlayerPanel(val label: String) {
    UP_NEXT("Up Next"),
    LYRICS("Lyrics"),
    RELATED("Related")
}

@Composable
fun NowPlayingScreen(
    playback: PlaybackSnapshot,
    progressState: StateFlow<PlaybackProgress>,
    lyricsRepository: LyricsRepository,
    onDismiss: () -> Unit,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    youtubeMusicProvider: YouTubeMusicCatalogProvider,
    playlists: List<MusicPlaylist>,
    onSaveToPlaylist: (String, Track) -> Unit,
    onCreatePlaylist: (String, Track) -> Unit,
    onPlayYouTubeQueue: (List<Song>, Int) -> Unit
) {

    val videoId = remember(playback.sourceUri) {
        playback.sourceUri
            ?.takeIf { it.startsWith("sonara://ytm/") }
            ?.substringAfterLast('/')
            ?.takeIf(String::isNotBlank)
    }
    val currentTrack = remember(
        playback.currentTrackId,
        playback.title,
        playback.artist,
        playback.album,
        playback.artworkUri,
        playback.durationMs,
        playback.sourceUri
    ) {
        Track(
            id = playback.currentTrackId.orEmpty(),
            title = playback.title ?: "Unknown title",
            artist = playback.artist.orEmpty(),
            album = playback.album,
            artworkUri = playback.artworkUri,
            durationMs = playback.durationMs.takeIf { it > 0L },
            sourceId = if (videoId != null) "youtube_music" else "local",
            isLocal = videoId == null,
            playbackUri = playback.sourceUri
        )
    }

    var selectedPanel by remember(playback.currentTrackId) {
        mutableStateOf(PlayerPanel.UP_NEXT)
    }
    var panelExpanded by remember(playback.currentTrackId) { mutableStateOf(false) }
    BackHandler(onBack = { if (panelExpanded) panelExpanded = false else onDismiss() })
    var nextSongs by remember(videoId) { mutableStateOf<List<Song>>(emptyList()) }
    var nextPageLoaded by remember(videoId) { mutableStateOf(false) }
    var relatedLoaded by remember(videoId) { mutableStateOf(false) }
    var relatedBrowseId by remember(videoId) { mutableStateOf<String?>(null) }
    var relatedSongs by remember(videoId) { mutableStateOf<List<Song>>(emptyList()) }
    var queueLoading by remember(videoId) { mutableStateOf(false) }
    var relatedLoading by remember(videoId) { mutableStateOf(false) }
    var queueError by remember(videoId) { mutableStateOf<String?>(null) }
    var relatedError by remember(videoId) { mutableStateOf<String?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var playlistNameDraft by remember { mutableStateOf("") }

    val context = androidx.compose.ui.platform.LocalContext.current
    val lyricsScope = rememberCoroutineScope()
    val lyricPreferences = remember(context) {
        context.getSharedPreferences("sonara_lyrics", android.content.Context.MODE_PRIVATE)
    }
    var lyricsSourceSelection by remember(lyricPreferences) {
        mutableStateOf(LyricsSource.fromKey(lyricPreferences.getString("source", "auto")))
    }
    var lyrics by remember(playback.currentTrackId) { mutableStateOf<Lyrics>(Lyrics.None()) }
    var lyricsLoading by remember(playback.currentTrackId) { mutableStateOf(false) }
    var lyricsError by remember(playback.currentTrackId) { mutableStateOf<String?>(null) }
    var lyricsOffsetMs by remember(playback.currentTrackId) { mutableLongStateOf(0L) }
    var lyricsRefreshToken by remember(playback.currentTrackId) { androidx.compose.runtime.mutableIntStateOf(0) }

    LaunchedEffect(lyricsSourceSelection) {
        lyricPreferences.edit { putString("source", lyricsSourceSelection.key) }
    }

    // Load lyrics as the selected song starts. The Room cache makes reopening the player instant;
    // the network lookup never blocks artwork, metadata, or audio preparation.
    LaunchedEffect(
        currentTrack.id,
        currentTrack.title,
        currentTrack.artist,
        currentTrack.album,
        currentTrack.playbackUri,
        lyricsSourceSelection,
        lyricsRefreshToken
    ) {
        lyricsLoading = true
        lyricsError = null
        try {
            val result = lyricsRepository.get(
                currentTrack,
                preference = lyricsSourceSelection,
                refresh = lyricsRefreshToken > 0
            )
            lyrics = result.lyrics
            lyricsOffsetMs = result.offsetMs
            if (result.lyrics is Lyrics.None) {
                lyricsError = "No lyrics were found for this track. Try another source."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            lyricsError = "Lyrics are temporarily unavailable. Try another source."
        } finally {
            lyricsLoading = false
        }
    }

    LaunchedEffect(videoId, youtubeMusicProvider, panelExpanded) {
        if (videoId == null || !panelExpanded || nextPageLoaded) {
            queueLoading = false
            return@LaunchedEffect
        }
        nextSongs = emptyList()
        relatedSongs = emptyList()
        relatedBrowseId = null
        queueError = null
        relatedError = null

        queueLoading = true
        try {
            val nextPage = youtubeMusicProvider.next(videoId)
            nextPageLoaded = true
            nextSongs = nextPage.songs
                .filterNot { it.id == videoId }
                .distinctBy { it.id }
            relatedBrowseId = nextPage.relatedBrowseId
            if (nextSongs.isEmpty()) {
                queueError = "No next tracks are available for this song."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            queueError = playerPanelError(error, "Up Next")
            relatedError = playerPanelError(error, "Related")
        } finally {
            queueLoading = false
        }
    }

    LaunchedEffect(videoId, relatedBrowseId, youtubeMusicProvider, selectedPanel, panelExpanded) {
        val browseId = relatedBrowseId
        if (videoId == null || browseId == null || relatedLoaded ||
            selectedPanel != PlayerPanel.RELATED || !panelExpanded
        ) {
            relatedLoading = false
            return@LaunchedEffect
        }
        relatedLoading = true
        relatedError = null
        try {
            val related = youtubeMusicProvider.related(browseId)
            relatedLoaded = true
            relatedSongs = related
                .flatMap { it.items }
                .filterIsInstance<Song>()
                .filterNot { it.id == videoId }
                .distinctBy { it.id }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            relatedError = playerPanelError(error, "Related")
        } finally {
            relatedLoading = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
            AuroraBackdrop()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.sonara_brandmark),
                            contentDescription = "Sonara",
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (selectedPanel == PlayerPanel.LYRICS) "LYRICS" else "NOW PLAYING",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.7.sp
                        )
                        Text(
                            playback.title ?: "Unknown title",
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier
                            .size(44.dp)
                            .semantics { contentDescription = "Save song to a playlist" }
                    ) {
                        val bookmarkColor = MaterialTheme.colorScheme.primary
                        Canvas(Modifier.size(22.dp)) {
                            val sx = size.width / 24f
                            val sy = size.height / 24f
                            val outline = Path().apply {
                                moveTo(7f * sx, 3f * sy)
                                lineTo(17f * sx, 3f * sy)
                                lineTo(17f * sx, 21f * sy)
                                lineTo(12f * sx, 17f * sy)
                                lineTo(7f * sx, 21f * sy)
                                close()
                            }
                            drawPath(
                                path = outline,
                                color = bookmarkColor,
                                style = Stroke(width = 1.8.dp.toPx())
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(playback.currentTrackId) {
                                var totalX = 0f
                                var totalY = 0f
                                detectDragGestures(
                                    onDragEnd = {
                                        if (totalY > 105f || totalX > 125f) onDismiss()
                                        totalX = 0f
                                        totalY = 0f
                                    },
                                    onDragCancel = {
                                        totalX = 0f
                                        totalY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        totalX += dragAmount.x
                                        totalY += dragAmount.y
                                        change.consume()
                                    }
                                )
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val artworkShape = RoundedCornerShape(28.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                                .aspectRatio(1f)
                                .padding(horizontal = 7.dp)
                                .clip(artworkShape),
                            contentAlignment = Alignment.Center
                        ) {
                            TrackArtwork(
                                artworkUri = playback.artworkUri,
                                sourceUri = playback.sourceUri,
                                description = "Artwork for ${playback.title ?: "this song"}",
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(0.dp),
                                contentScale = ContentScale.Fit
                            )
                            // One frame, drawn above the artwork. The full image stays centered underneath it.
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .border(1.dp, Color.White.copy(alpha = 0.24f), artworkShape)
                            )
                        }
                        Spacer(Modifier.height(22.dp))
                        Text(
                            playback.title ?: "Unknown title",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            playback.artist?.takeIf(String::isNotBlank) ?: "Unknown artist",
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SyncedLyricStrip(
                            trackId = playback.currentTrackId.orEmpty(),
                            lyrics = lyrics,
                            progressState = progressState,
                            offsetMs = lyricsOffsetMs,
                            isPlaying = playback.isPlaying,
                            onOpen = {
                                selectedPanel = PlayerPanel.LYRICS
                                panelExpanded = true
                            }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                }

                PlayerTransportControls(
                    playback = playback,
                    progressState = progressState,
                    onTogglePlayback = onTogglePlayback,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onSeekTo = onSeekTo,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeatMode = onCycleRepeatMode
                )

                AnimatedVisibility(
                    visible = panelExpanded,
                    enter = slideInVertically(
                        animationSpec = tween(220),
                        initialOffsetY = { height -> height / 2 }
                    ) + fadeIn(animationSpec = tween(160)),
                    exit = slideOutVertically(
                        animationSpec = tween(180),
                        targetOffsetY = { height -> height / 2 }
                    ) + fadeOut(animationSpec = tween(120))
                ) {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth().heightIn(
                            max = if (selectedPanel == PlayerPanel.LYRICS) 360.dp else 230.dp
                        ),
                        shape = RoundedCornerShape(28.dp),
                        borderAlpha = 0.28f,
                        elevation = 11.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                selectedPanel.label.uppercase(),
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            when (selectedPanel) {
                                PlayerPanel.LYRICS -> SynchronizedLyricsPanel(
                                    trackId = playback.currentTrackId.orEmpty(),
                                    lyrics = lyrics,
                                    loading = lyricsLoading,
                                    error = lyricsError,
                                    selectedSource = lyricsSourceSelection,
                                    progressState = progressState,
                                    offsetMs = lyricsOffsetMs,
                                    isPlaying = playback.isPlaying,
                                    onSourceSelected = { lyricsSourceSelection = it },
                                    onOffsetChanged = { newOffset ->
                                        lyricsOffsetMs = newOffset
                                        lyricsScope.launch {
                                            lyricsRepository.setOffset(currentTrack.id, newOffset)
                                        }
                                    },
                                    onRefresh = { lyricsRefreshToken++ },
                                    onSeekTo = onSeekTo
                                )
                                PlayerPanel.UP_NEXT -> UpNextPanel(
                                    isYouTubeMusic = videoId != null,
                                    loading = queueLoading,
                                    error = queueError,
                                    songs = nextSongs,
                                    onPlay = { index ->
                                        if (nextSongs.isNotEmpty()) onPlayYouTubeQueue(nextSongs, index)
                                    }
                                )
                                PlayerPanel.RELATED -> RelatedPanel(
                                    isYouTubeMusic = videoId != null,
                                    loading = relatedLoading,
                                    error = relatedError,
                                    songs = relatedSongs,
                                    onPlay = { index ->
                                        relatedSongs.getOrNull(index)?.let {
                                            onPlayYouTubeQueue(listOf(it), 0)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayerPanel.entries.forEach { panel ->
                        GlassPlayerChip(
                            label = panel.label,
                            selected = selectedPanel == panel && panelExpanded,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (selectedPanel == panel && panelExpanded) {
                                    panelExpanded = false
                                } else {
                                    selectedPanel = panel
                                    panelExpanded = true
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            title = { Text("Save to playlist") },
            text = {
                if (playlists.isEmpty()) {
                    Text("Create a playlist for this song. Your saved playlists stay on this device.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        playlists.forEach { playlist ->
                            TextButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    onSaveToPlaylist(playlist.id, currentTrack)
                                    showSaveDialog = false
                                }
                            ) {
                                Text(
                                    playlist.name,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    playlistNameDraft = ""
                    showSaveDialog = false
                    showCreatePlaylist = true
                }) { Text("New playlist") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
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
                        onCreatePlaylist(playlistNameDraft, currentTrack)
                        showCreatePlaylist = false
                    }
                ) { Text("Create & save") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GlassPlayerChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassChip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun LyricsPanel(
    isYouTubeMusic: Boolean,
    loading: Boolean,
    error: String?,
    lyrics: String?,
    source: String?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 22.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Text(
            "SING ALONG",
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.8.sp
        )
        when {
            !isYouTubeMusic -> Text(
                "Lyrics will appear here when they are available for this track.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    "  Loading lyrics...",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
            error != null -> Text(
                error,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            lyrics.isNullOrBlank() -> Text(
                "Lyrics aren't available for this song.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            else -> {
                lyrics.replace("\r", "").lines().forEach { line ->
                    if (line.isBlank()) {
                        Spacer(Modifier.height(7.dp))
                    } else {
                        Text(
                            line.trim(),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 17.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                        )
                    }
                }
                source?.takeIf(String::isNotBlank)?.let {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun RelatedPanel(
    isYouTubeMusic: Boolean,
    loading: Boolean,
    error: String?,
    songs: List<Song>,
    onPlay: (Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        when {
            !isYouTubeMusic -> Text(
                "Related songs are available for YouTube Music tracks.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                fontSize = 13.sp
            )
            loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                Text(
                    "  Finding similar music...",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            error != null -> Text(
                error,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp
            )
            songs.isEmpty() -> Text(
                "No related tracks are available right now.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                fontSize = 13.sp
            )
            else -> songs.take(8).forEachIndexed { index, song ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .clickable { onPlay(index) }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(
                        artworkUri = song.thumbnail,
                        sourceUri = null,
                        description = "Artwork for ${song.title}",
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(11.dp))
                    )
                    Spacer(Modifier.size(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            song.artistLine.ifBlank { "YouTube Music" },
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("\u25B6", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun UpNextPanel(
    isYouTubeMusic: Boolean,
    loading: Boolean,
    error: String?,
    songs: List<Song>,
    onPlay: (Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        when {
            !isYouTubeMusic -> Text(
                "Your local playback queue is ready in the player controls.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                fontSize = 13.sp
            )
            loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                Text("  Loading what is next...", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            error != null -> Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            songs.isEmpty() -> Text(
                "No next tracks are available right now.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                fontSize = 13.sp
            )
            else -> songs.take(8).forEachIndexed { index, song ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPlay(index) }
                        .padding(horizontal = 6.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(
                        artworkUri = song.thumbnail,
                        sourceUri = null,
                        description = "Artwork for ${song.title}",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            song.artistLine.ifBlank { "YouTube Music" },
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("\u25B6", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
internal fun PlayerGlyph(
    kind: String,
    tint: Color,
    size: Dp = 23.dp
) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = this.size.minDimension * 0.09f
        when (kind) {
            "play" -> {
                val path = Path().apply {
                    moveTo(w * 0.28f, h * 0.16f)
                    lineTo(w * 0.82f, h * 0.5f)
                    lineTo(w * 0.28f, h * 0.84f)
                    close()
                }
                drawPath(path, tint)
            }
            "pause" -> {
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(w * 0.23f, h * 0.18f),
                    size = androidx.compose.ui.geometry.Size(w * 0.19f, h * 0.64f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(stroke))
                drawRoundRect(tint, topLeft = androidx.compose.ui.geometry.Offset(w * 0.58f, h * 0.18f),
                    size = androidx.compose.ui.geometry.Size(w * 0.19f, h * 0.64f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(stroke))
            }
            "previous", "next" -> {
                val previous = kind == "previous"
                val barX = if (previous) 0.19f else 0.73f
                drawRoundRect(
                    tint,
                    topLeft = androidx.compose.ui.geometry.Offset(w * barX, h * 0.20f),
                    size = androidx.compose.ui.geometry.Size(w * 0.09f, h * 0.60f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(stroke)
                )
                val path = Path().apply {
                    if (previous) {
                        moveTo(w * 0.78f, h * 0.18f)
                        lineTo(w * 0.32f, h * 0.5f)
                        lineTo(w * 0.78f, h * 0.82f)
                    } else {
                        moveTo(w * 0.22f, h * 0.18f)
                        lineTo(w * 0.68f, h * 0.5f)
                        lineTo(w * 0.22f, h * 0.82f)
                    }
                    close()
                }
                drawPath(path, tint)
            }
            "shuffle" -> {
                val first = Path().apply {
                    moveTo(w * 0.12f, h * 0.25f)
                    lineTo(w * 0.34f, h * 0.25f)
                    lineTo(w * 0.66f, h * 0.72f)
                    lineTo(w * 0.86f, h * 0.72f)
                }
                val second = Path().apply {
                    moveTo(w * 0.12f, h * 0.75f)
                    lineTo(w * 0.34f, h * 0.75f)
                    lineTo(w * 0.66f, h * 0.28f)
                    lineTo(w * 0.86f, h * 0.28f)
                }
                drawPath(first, tint, style = Stroke(width = stroke))
                drawPath(second, tint, style = Stroke(width = stroke))
                drawLine(tint, androidx.compose.ui.geometry.Offset(w * 0.69f, h * 0.15f), androidx.compose.ui.geometry.Offset(w * 0.87f, h * 0.28f), strokeWidth = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(w * 0.69f, h * 0.41f), androidx.compose.ui.geometry.Offset(w * 0.87f, h * 0.28f), strokeWidth = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(w * 0.69f, h * 0.59f), androidx.compose.ui.geometry.Offset(w * 0.87f, h * 0.72f), strokeWidth = stroke)
                drawLine(tint, androidx.compose.ui.geometry.Offset(w * 0.69f, h * 0.85f), androidx.compose.ui.geometry.Offset(w * 0.87f, h * 0.72f), strokeWidth = stroke)
            }
            "repeat" -> {
                // Two opposing horizontal arrows are the conventional music repeat symbol,
                // not a circular refresh/retry glyph.
                val upper = Path().apply {
                    moveTo(w * 0.12f, h * 0.34f)
                    lineTo(w * 0.78f, h * 0.34f)
                    moveTo(w * 0.64f, h * 0.20f)
                    lineTo(w * 0.80f, h * 0.34f)
                    lineTo(w * 0.64f, h * 0.48f)
                }
                val lower = Path().apply {
                    moveTo(w * 0.88f, h * 0.66f)
                    lineTo(w * 0.22f, h * 0.66f)
                    moveTo(w * 0.36f, h * 0.52f)
                    lineTo(w * 0.20f, h * 0.66f)
                    lineTo(w * 0.36f, h * 0.80f)
                }
                drawPath(
                    upper,
                    tint,
                    style = Stroke(
                        width = stroke,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    )
                )
                drawPath(
                    lower,
                    tint,
                    style = Stroke(
                        width = stroke,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
private fun PlayerTransportControls(
    playback: PlaybackSnapshot,
    progressState: StateFlow<PlaybackProgress>,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit
) {
    val duration = playback.durationMs.coerceAtLeast(0L)
    val progress by progressState.collectAsState()
    var sliderPosition by remember(playback.currentTrackId) {
        mutableFloatStateOf(progress.positionMs.toFloat())
    }
    var isSeeking by remember { mutableStateOf(false) }

    LaunchedEffect(progress.positionMs, isSeeking, playback.currentTrackId) {
        if (!isSeeking) sliderPosition = progress.positionMs.toFloat()
    }

    GlassPanel(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        shape = RoundedCornerShape(28.dp),
        borderAlpha = 0.20f,
        elevation = 8.dp
    ) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Slider(
            value = sliderPosition.coerceIn(0f, duration.coerceAtLeast(1L).toFloat()),
            onValueChange = {
                isSeeking = true
                sliderPosition = it
            },
            onValueChangeFinished = {
                onSeekTo(sliderPosition.toLong())
                isSeeking = false
            },
            enabled = duration > 0L,
            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
            modifier = Modifier.semantics { contentDescription = "Seek position" }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                formatTime(if (isSeeking) sliderPosition.toLong() else progress.positionMs),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                fontSize = 12.sp
            )
            Text(
                formatTime(duration),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(13.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier.size(42.dp).semantics { contentDescription = "Shuffle" }
            ) {
                PlayerGlyph(
                    kind = "shuffle",
                    tint = if (playback.shuffleEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.66f)
                )
            }

            IconButton(
                onClick = onPrevious,
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Previous track" }
            ) {
                PlayerGlyph(kind = "previous", tint = MaterialTheme.colorScheme.onBackground, size = 27.dp)
            }

            Surface(
                onClick = onTogglePlayback,
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .semantics {
                        contentDescription = if (playback.isPlaying || playback.isBuffering) "Pause song" else "Play song"
                    },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (playback.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(56.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    }
                    if (playback.isPlaying || playback.isBuffering) {
                        PlayerGlyph(kind = "pause", tint = MaterialTheme.colorScheme.onPrimary, size = 29.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(37.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onNext,
                enabled = playback.currentIndex >= 0 && playback.currentIndex < playback.queueSize - 1,
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Next track" }
            ) {
                PlayerGlyph(kind = "next", tint = MaterialTheme.colorScheme.onBackground, size = 27.dp)
            }

            IconButton(
                onClick = onCycleRepeatMode,
                modifier = Modifier.size(42.dp).semantics {
                    contentDescription = when (playback.repeatMode) {
                        1 -> "Repeat one"
                        2 -> "Repeat all"
                        else -> "Repeat off"
                    }
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val repeatTint = if (playback.repeatMode == 0) {
                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.66f)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    PlayerGlyph(kind = "repeat", tint = repeatTint, size = 23.dp)
                    if (playback.repeatMode == 1) {
                        Text(
                            "1",
                            modifier = Modifier.align(Alignment.BottomEnd),
                            color = repeatTint,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        playback.errorMessage?.let { message ->
            Spacer(Modifier.height(10.dp))
            Text(
                message,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
    }
}

private fun playerPanelError(error: Throwable, panel: String): String {
    val causes = generateSequence(error) { it.cause }.take(12).toList()
    if (causes.any { it is UnknownHostException || it is NoRouteToHostException }) {
        return "No internet connection. Connect Wi-Fi or mobile data to load $panel."
    }
    val socketMessage = causes.filterIsInstance<SocketException>()
        .firstOrNull()?.message.orEmpty().lowercase()
    if (socketMessage.contains("network is unreachable") ||
        socketMessage.contains("no route to host")
    ) {
        return "No internet connection. Connect Wi-Fi or mobile data to load $panel."
    }
    if (causes.any { it is SocketTimeoutException }) {
        return "The connection is too slow to load $panel. Check the signal and try again."
    }
    return "$panel couldn't be loaded. Check your connection and try again."
}

private fun formatTime(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1_000L
    return String.format(
        Locale.ROOT,
        "%d:%02d",
        totalSeconds / 60L,
        totalSeconds % 60L
    )
}

/**
 * An interpolated playback clock for lyrics only. The Media3 state flow is sampled at 500 ms
 * for transport reliability; this short local clock gives word highlighting smooth motion
 * without making the artwork, background, or whole player subscribe to every tick.
 */
@Composable
private fun rememberLiveLyricPosition(
    trackId: String,
    progressState: StateFlow<PlaybackProgress>,
    offsetMs: Long,
    isPlaying: Boolean
): Long {
    val progress by progressState.collectAsState()
    var positionMs by remember(trackId) {
        mutableLongStateOf(progress.positionMs + offsetMs)
    }

    LaunchedEffect(trackId, progress.positionMs, isPlaying, offsetMs) {
        val anchorPosition = (progress.positionMs + offsetMs).coerceAtLeast(0L)
        positionMs = anchorPosition
        if (!isPlaying) return@LaunchedEffect

        val anchorTime = SystemClock.elapsedRealtime()
        while (isActive) {
            delay(60L)
            positionMs = (anchorPosition + SystemClock.elapsedRealtime() - anchorTime)
                .coerceAtLeast(0L)
        }
    }
    return positionMs
}

@Composable
private fun SyncedLyricStrip(
    trackId: String,
    lyrics: Lyrics,
    progressState: StateFlow<PlaybackProgress>,
    offsetMs: Long,
    isPlaying: Boolean,
    onOpen: () -> Unit
) {
    val synced = lyrics as? Lyrics.Synced ?: return
    val position = rememberLiveLyricPosition(trackId, progressState, offsetMs, isPlaying)
    val activeIndex = remember(synced.lines, position) {
        Lrc.activeLine(synced.lines, position)
    }
    val line = synced.lines.getOrNull(activeIndex) ?: return
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 2.dp, vertical = 5.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = lyricLineText(
                line = line,
                positionMs = position,
                activeLine = true,
                activeColor = colors.primary,
                inactiveColor = colors.onBackground.copy(alpha = 0.62f)
            ),
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** One line becomes a word-timed karaoke line when the source supplies timestamps. */
private fun lyricLineText(
    line: com.mnzonex.sonara.feature.player.lyrics.LyricLine,
    positionMs: Long,
    activeLine: Boolean,
    activeColor: Color,
    inactiveColor: Color
) = buildAnnotatedString {
    line.words.forEachIndexed { index, word ->
        val wordIsActive = activeLine && positionMs >= word.start && positionMs < word.end
        withStyle(
            SpanStyle(
                color = if (wordIsActive) activeColor else inactiveColor,
                fontWeight = if (wordIsActive) FontWeight.Bold else FontWeight.Medium
            )
        ) {
            append(word.text)
            if (index < line.words.lastIndex) append(" ")
        }
    }
}

@Composable
private fun SynchronizedLyricsPanel(
    trackId: String,
    lyrics: Lyrics,
    loading: Boolean,
    error: String?,
    selectedSource: LyricsSource,
    progressState: StateFlow<PlaybackProgress>,
    offsetMs: Long,
    isPlaying: Boolean,
    onSourceSelected: (LyricsSource) -> Unit,
    onOffsetChanged: (Long) -> Unit,
    onRefresh: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            LyricsSource.entries.forEach { source ->
                GlassChip(
                    label = source.label,
                    selected = selectedSource == source,
                    onClick = { onSourceSelected(source) },
                    compact = true
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = when (lyrics) {
                        is Lyrics.Synced -> if (lyrics.wordLevel) "WORD-SYNCED LYRICS" else "LINE-SYNCED LYRICS"
                        is Lyrics.Plain -> "PLAIN LYRICS"
                        is Lyrics.None -> "SING ALONG"
                    },
                    color = colors.primary.copy(alpha = 0.92f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = lyrics.source.takeIf { it.isNotBlank() && it != "none" }
                        ?.replaceFirstChar { it.uppercase() }
                        ?: "Automatic source selection",
                    color = colors.onSurfaceVariant.copy(alpha = 0.70f),
                    fontSize = 10.sp
                )
            }
            TextButton(onClick = onRefresh, enabled = !loading) {
                Text(if (loading) "Loading…" else "Refresh")
            }
        }

        when (lyrics) {
            is Lyrics.Synced -> SyncedLyricsList(
                trackId = trackId,
                lyrics = lyrics,
                progressState = progressState,
                offsetMs = offsetMs,
                isPlaying = isPlaying,
                onSeekTo = onSeekTo
            )
            is Lyrics.Plain -> {
                val lines = remember(lyrics.text) { lyrics.text.replace("\r", "").lines() }
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(250.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
                ) {
                    items(lines) { line ->
                        if (line.isNotBlank()) {
                            Text(
                                line,
                                color = colors.onSurface,
                                fontSize = 17.sp,
                                lineHeight = 25.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
                Text(
                    "These lyrics are not time-synced.",
                    color = colors.onSurfaceVariant.copy(alpha = 0.62f),
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            is Lyrics.None -> {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 135.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.height(9.dp))
                        Text("Searching lyrics sources…", color = colors.onSurfaceVariant, fontSize = 12.sp)
                    } else {
                        Text(
                            error ?: "No lyrics found for this track.",
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            fontSize = 13.sp
                        )
                        TextButton(onClick = onRefresh) { Text("Try again") }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            Text("SYNC", color = colors.onSurfaceVariant.copy(alpha = 0.65f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.size(8.dp))
            TextButton(
                onClick = { onOffsetChanged(offsetMs - 250L) },
                enabled = offsetMs > -15_000L
            ) { Text("−0.25s") }
            Text(
                String.format(Locale.ROOT, "%+.2fs", offsetMs / 1000.0),
                color = colors.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = { onOffsetChanged(offsetMs + 250L) },
                enabled = offsetMs < 15_000L
            ) { Text("+0.25s") }
        }
    }
}

/** Isolates the high-frequency lyrics clock from source chips, controls and the rest of the player panel. */
@Composable
private fun SyncedLyricsList(
    trackId: String,
    lyrics: Lyrics.Synced,
    progressState: StateFlow<PlaybackProgress>,
    offsetMs: Long,
    isPlaying: Boolean,
    onSeekTo: (Long) -> Unit
) {
    val position = rememberLiveLyricPosition(trackId, progressState, offsetMs, isPlaying)
    val activeIndex = remember(lyrics.lines, position) {
        Lrc.activeLine(lyrics.lines, position)
    }
    val colors = MaterialTheme.colorScheme
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(trackId, activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    androidx.compose.foundation.lazy.LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().height(250.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 20.dp)
    ) {
        itemsIndexed(
            items = lyrics.lines,
            key = { index, line -> index.toString() + "-" + line.start + "-" + line.text.hashCode() }
        ) { index, line ->
            val active = index == activeIndex
            Text(
                text = lyricLineText(
                    line = line,
                    positionMs = position,
                    activeLine = active,
                    activeColor = colors.primary,
                    inactiveColor = colors.onSurface.copy(alpha = 0.50f)
                ),
                fontSize = if (active) 22.sp else 17.sp,
                lineHeight = if (active) 29.sp else 24.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSeekTo((line.start - offsetMs).coerceAtLeast(0L)) }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            )
        }
    }
}