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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.setProgress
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import android.os.SystemClock
import android.graphics.Paint as AndroidPaint
import com.mnzonex.sonara.R
import com.mnzonex.sonara.core.designsystem.theme.AuroraBackdrop
import com.mnzonex.sonara.core.designsystem.theme.GlassChip
import com.mnzonex.sonara.core.designsystem.theme.GlassPanel
import com.mnzonex.sonara.core.player.PlaybackSnapshot
import com.mnzonex.sonara.core.database.DownloadEntity
import com.mnzonex.sonara.core.player.SonaraAudioEffectsController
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
    RELATED("Related"),
    SOUND("Sound")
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
    onPlayYouTubeQueue: (List<Song>, Int) -> Unit,
    isFavorite: Boolean = false,
    downloadState: DownloadEntity? = null,
    onToggleFavorite: () -> Unit = {},
    onDownload: () -> Unit = {},
    onRemoveDownload: () -> Unit = {}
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
    var lyrics by remember(playback.currentTrackId) { mutableStateOf<Lyrics>(Lyrics.None()) }
    var lyricsLoading by remember(playback.currentTrackId) { mutableStateOf(false) }
    var lyricsError by remember(playback.currentTrackId) { mutableStateOf<String?>(null) }
    var lyricsRefreshToken by remember(playback.currentTrackId) { androidx.compose.runtime.mutableIntStateOf(0) }
    var lyricsRefreshRequested by remember(playback.currentTrackId) { mutableStateOf(false) }
    val canOpenLyrics = lyricsLoading || lyrics !is Lyrics.None

    // Load lyrics as the selected song starts. The Room cache makes reopening the player instant;
    // the network lookup never blocks artwork, metadata, or audio preparation.
    LaunchedEffect(
        currentTrack.id,
        currentTrack.title,
        currentTrack.artist,
        currentTrack.album,
        currentTrack.playbackUri,
        lyricsRefreshToken
    ) {
        val forceRefresh = lyricsRefreshRequested
        lyricsRefreshRequested = false
        lyricsLoading = true
        lyricsError = null
        try {
            val result = lyricsRepository.get(
                currentTrack,
                preference = LyricsSource.Auto,
                refresh = forceRefresh
            )
            lyrics = result.lyrics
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
            // Reuse the same cached cover artwork as a soft ambient layer behind the player.
            // The image is blurred and toned down so text and controls remain readable.
            TrackArtwork(
                artworkUri = playback.artworkUri,
                sourceUri = playback.sourceUri,
                description = "Ambient album artwork",
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer {
                        alpha = 0.30f
                        scaleX = 1.24f
                        scaleY = 1.24f
                    }
                    .blur(38.dp),
                shape = RoundedCornerShape(0.dp),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.62f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
                        )
                    )
                )
            )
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
                            modifier = Modifier.size(24.dp)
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
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(40.dp).semantics {
                            contentDescription = if (isFavorite) "Unlike current song" else "Like current song"
                        }
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isFavorite) R.drawable.ph_heart_fill else R.drawable.ph_heart
                            ),
                            contentDescription = null,
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (videoId != null) {
                        IconButton(
                            onClick = onDownload,
                            enabled = downloadState?.state != DownloadEntity.COMPLETE &&
                                downloadState?.state != DownloadEntity.RUNNING &&
                                downloadState?.state != DownloadEntity.QUEUED,
                            modifier = Modifier.size(40.dp).semantics {
                                contentDescription = when (downloadState?.state) {
                                    DownloadEntity.COMPLETE -> "Downloaded for offline listening"
                                    DownloadEntity.RUNNING -> "Download in progress"
                                    DownloadEntity.QUEUED -> "Download waiting"
                                    else -> "Download song for offline listening"
                                }
                            }
                        ) {
                            when (downloadState?.state) {
                                DownloadEntity.COMPLETE -> Icon(
                                    painterResource(R.drawable.ph_check_circle),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                DownloadEntity.RUNNING, DownloadEntity.QUEUED -> CircularProgressIndicator(
                                    modifier = Modifier.size(19.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp
                                )
                                else -> Icon(
                                    painterResource(R.drawable.ph_download_simple),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier
                            .size(40.dp)
                            .semantics { contentDescription = "Save song to a playlist" }
                    ) {
                        Icon(
                            painterResource(R.drawable.ph_list_plus),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                val lyricsExpanded = panelExpanded && selectedPanel == PlayerPanel.LYRICS
                Column(
                    modifier = Modifier
                        .weight(if (lyricsExpanded) 0.18f else 1f)
                        .fillMaxWidth()
                        .then(if (lyricsExpanded) Modifier else Modifier.verticalScroll(rememberScrollState())),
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
                        if (panelExpanded && selectedPanel == PlayerPanel.LYRICS) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TrackArtwork(
                                    artworkUri = playback.artworkUri,
                                    sourceUri = playback.sourceUri,
                                    description = "Artwork for ${playback.title ?: "this song"}",
                                    modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentScale = ContentScale.Crop
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        playback.title ?: "Unknown title",
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        playback.artist?.takeIf(String::isNotBlank) ?: "Unknown artist",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("LYRICS", color = MaterialTheme.colorScheme.primary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                        val artworkShape = RoundedCornerShape(20.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                                .aspectRatio(1f)
                                .padding(horizontal = 7.dp)
                                .clip(artworkShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, artworkShape),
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
                            offsetMs = 0L,
                            isPlaying = playback.isPlaying,
                            onOpen = {
                                selectedPanel = PlayerPanel.LYRICS
                                panelExpanded = true
                            }
                        )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }

                if (!lyricsExpanded) {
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
                }

                if (panelExpanded) {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth().then(
                            if (lyricsExpanded) Modifier.weight(0.82f).fillMaxHeight()
                            else Modifier.heightIn(max = 230.dp)
                        ),
                        shape = RoundedCornerShape(28.dp),
                        borderAlpha = 0.28f,
                        elevation = 11.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (selectedPanel == PlayerPanel.LYRICS) Modifier else Modifier.verticalScroll(rememberScrollState()))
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
                                    progressState = progressState,
                                    isPlaying = playback.isPlaying,
                                    onRefresh = {
                                        lyricsRefreshRequested = true
                                        lyricsRefreshToken++
                                    },
                                    onSeekTo = onSeekTo
                                )
                                PlayerPanel.UP_NEXT -> UpNextPanel(
                                    isYouTubeMusic = videoId != null,
                                    loading = queueLoading,
                                    error = queueError,
                                    songs = nextSongs,
                                    onPlay = { index ->
                                        if (nextSongs.isNotEmpty()) onPlayYouTubeQueue(nextSongs, index)
                                    },
                                    onShowRelated = {
                                        selectedPanel = PlayerPanel.RELATED
                                        panelExpanded = true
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
                                PlayerPanel.SOUND -> PlayerSoundControls()
                            }
                        }
                    }
                }

                if (!lyricsExpanded) Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PlayerPanelAction(
                        label = "Up Next",
                        icon = R.drawable.ph_queue,
                        selected = panelExpanded && selectedPanel in setOf(PlayerPanel.UP_NEXT, PlayerPanel.RELATED),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (selectedPanel == PlayerPanel.UP_NEXT && panelExpanded) panelExpanded = false
                            else {
                                selectedPanel = PlayerPanel.UP_NEXT
                                panelExpanded = true
                            }
                        }
                    )
                    PlayerPanelAction(
                        label = "Lyrics",
                        icon = R.drawable.ph_waveform,
                        selected = panelExpanded && selectedPanel == PlayerPanel.LYRICS,
                        enabled = canOpenLyrics,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (selectedPanel == PlayerPanel.LYRICS && panelExpanded) panelExpanded = false
                            else {
                                selectedPanel = PlayerPanel.LYRICS
                                panelExpanded = true
                            }
                        }
                    )
                    PlayerPanelAction(
                        label = "Mixer",
                        icon = R.drawable.ph_equalizer,
                        selected = panelExpanded && selectedPanel == PlayerPanel.SOUND,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (selectedPanel == PlayerPanel.SOUND && panelExpanded) panelExpanded = false
                            else {
                                selectedPanel = PlayerPanel.SOUND
                                panelExpanded = true
                            }
                        }
                    )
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
private fun PlayerPanelAction(
    label: String,
    icon: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(68.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            else MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
        ),
        shadowElevation = if (selected) 3.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = if (!enabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    else if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                label,
                color = if (!enabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    else if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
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
                    Icon(painterResource(R.drawable.ph_play), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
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
    onPlay: (Int) -> Unit,
    onShowRelated: () -> Unit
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
                    Icon(
                        painterResource(R.drawable.ph_play),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
        if (isYouTubeMusic && songs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onShowRelated)
                    .padding(horizontal = 10.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(R.drawable.ph_waveform),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    "Explore related tracks",
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    painterResource(R.drawable.ph_caret_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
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
private fun PlayerSoundControls() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences(
            SonaraAudioEffectsController.PREFERENCES_NAME,
            android.content.Context.MODE_PRIVATE
        )
    }
    var spatial by remember(preferences) {
        mutableStateOf(preferences.getBoolean(SonaraAudioEffectsController.KEY_SPATIAL, false))
    }
    var speakerClarity by remember(preferences) {
        mutableStateOf(preferences.getBoolean(SonaraAudioEffectsController.KEY_SPEAKER_CLARITY, false))
    }
    var bass by remember(preferences) {
        mutableFloatStateOf(preferences.getInt(SonaraAudioEffectsController.KEY_BASS, 0).toFloat())
    }
    var volumeLift by remember(preferences) {
        mutableFloatStateOf(preferences.getInt(SonaraAudioEffectsController.KEY_LOUDNESS, 0) / 100f)
    }
    var preset by remember(preferences) {
        mutableStateOf(
            preferences.getString(
                SonaraAudioEffectsController.KEY_PRESET,
                SonaraAudioEffectsController.PRESET_ORIGINAL
            ) ?: SonaraAudioEffectsController.PRESET_ORIGINAL
        )
    }
    val presets = listOf(
        SonaraAudioEffectsController.PRESET_ORIGINAL to "Original",
        SonaraAudioEffectsController.PRESET_WARM to "Warm",
        SonaraAudioEffectsController.PRESET_VOCAL to "Vocal",
        SonaraAudioEffectsController.PRESET_BASS to "Bass",
        SonaraAudioEffectsController.PRESET_BRIGHT to "Bright"
    )
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("SOUND EXPERIENCE", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Text("Shape the sound while you listen.", color = colors.onSurfaceVariant, fontSize = 12.sp)
        }

        SoundControlToggle(
            title = "8D headphone spatial",
            description = "Wider stereo image and gentle movement. Active only on headphones.",
            checked = spatial,
            onCheckedChange = {
                spatial = it
                preferences.edit().putBoolean(SonaraAudioEffectsController.KEY_SPATIAL, it).apply()
            }
        )
        SoundControlDivider()
        SoundControlToggle(
            title = "Speaker clarity",
            description = "A light presence tune for the phone speaker. Automatically suspended on headphones.",
            checked = speakerClarity,
            onCheckedChange = {
                speakerClarity = it
                preferences.edit().putBoolean(SonaraAudioEffectsController.KEY_SPEAKER_CLARITY, it).apply()
            }
        )
        SoundControlDivider()

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bass boost", modifier = Modifier.weight(1f), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("${bass.toInt()}%", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Slider(
                value = bass,
                onValueChange = { bass = it },
                onValueChangeFinished = {
                    preferences.edit().putInt(SonaraAudioEffectsController.KEY_BASS, bass.toInt().coerceIn(0, 100)).apply()
                },
                valueRange = 0f..100f
            )
            Text("Keep at 0% for the original bass response.", color = colors.onSurfaceVariant, fontSize = 11.sp)
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Volume lift", modifier = Modifier.weight(1f), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(String.format(Locale.ROOT, "+%.1f dB", volumeLift), color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Slider(
                value = volumeLift,
                onValueChange = { volumeLift = it },
                onValueChangeFinished = {
                    preferences.edit().putInt(
                        SonaraAudioEffectsController.KEY_LOUDNESS,
                        (volumeLift * 100f).toInt().coerceIn(0, 400)
                    ).apply()
                },
                valueRange = 0f..4f,
                steps = 7
            )
            Text("A small lift helps quieter recordings. Higher gain can compress peaks.", color = colors.onSurfaceVariant, fontSize = 11.sp, lineHeight = 16.sp)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Equalizer", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                presets.forEach { (key, label) ->
                    FilterChip(
                        selected = preset == key,
                        onClick = {
                            preset = key
                            preferences.edit().putString(SonaraAudioEffectsController.KEY_PRESET, key).apply()
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
        Text(
            "All controls start neutral. Your phone's audio hardware may affect the result.",
            color = colors.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun SoundControlToggle(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SoundControlDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

@Composable
private fun PlayerSeekBar(
    trackId: String?,
    durationMs: Long,
    progressState: StateFlow<PlaybackProgress>,
    onSeekTo: (Long) -> Unit
) {
    // Read the clock only inside Canvas drawing. Playback ticks invalidate drawing, not
    // composition or measurement of the surrounding transport controls.
    val elapsedSecondFlow = remember(progressState) {
        progressState
            .map { it.positionMs / 1_000L }
            .distinctUntilChanged()
    }
    val elapsedSecond = elapsedSecondFlow.collectAsState(initial = 0L)
    val sliderPosition = remember(trackId) { mutableFloatStateOf(0f) }
    val isSeeking = remember(trackId) { mutableStateOf(false) }
    val duration = durationMs.coerceAtLeast(0L)
    val maxPosition = duration.coerceAtLeast(1L).toFloat()
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val horizontalPaddingPx = with(density) { 9.dp.toPx() }
    val trackHeightPx = with(density) { 4.dp.toPx() }
    val thumbRadiusPx = with(density) { 5.5.dp.toPx() }
    val labelBaselinePx = with(density) { 60.dp.toPx() }
    val labelFontSizePx = with(density) { 12.sp.toPx() }
    val durationLabel = remember(duration) { formatTime(duration) }
    val labelPaint = remember(density) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            textSize = labelFontSizePx
            typeface = android.graphics.Typeface.create(
                "sans-serif",
                android.graphics.Typeface.NORMAL
            )
        }
    }
    val labelColor = colors.onBackground.copy(alpha = 0.58f).toArgb()
    val primaryColor = colors.primary
    val trackColor = colors.surfaceVariant

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .then(
                if (duration > 0L) {
                    Modifier.pointerInput(trackId, duration) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = horizontalPaddingPx
                            val endX = (size.width - horizontalPaddingPx)
                                .coerceAtLeast(startX + 1f)
                            val usableWidth = (endX - startX).coerceAtLeast(1f)
                            fun valueAt(x: Float): Float {
                                val fraction = ((x - startX) / usableWidth).coerceIn(0f, 1f)
                                return fraction * maxPosition
                            }

                            isSeeking.value = true
                            sliderPosition.floatValue = valueAt(down.position.x)
                            down.consume()
                            var released = false
                            try {
                                while (!released) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: break
                                    sliderPosition.floatValue = valueAt(change.position.x)
                                    change.consume()
                                    released = !change.pressed
                                }
                                if (released) onSeekTo(sliderPosition.floatValue.toLong())
                            } finally {
                                isSeeking.value = false
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .semantics {
                contentDescription = "Seek position"
                setProgress { target ->
                    val value = target.coerceIn(0f, maxPosition)
                    sliderPosition.floatValue = value
                    onSeekTo(value.toLong())
                    true
                }
            }
    ) {
        val startX = horizontalPaddingPx
        val endX = (size.width - horizontalPaddingPx).coerceAtLeast(startX + 1f)
        val centerY = with(density) { 21.dp.toPx() }
        val currentPositionMs = if (isSeeking.value) {
            sliderPosition.floatValue.toLong()
        } else {
            elapsedSecond.value * 1_000L
        }
        val fraction = (currentPositionMs.toFloat() / maxPosition).coerceIn(0f, 1f)
        val thumbX = startX + (endX - startX) * fraction
        val trackStart = Offset(startX, centerY)
        val trackEnd = Offset(endX, centerY)

        drawLine(
            color = trackColor,
            start = trackStart,
            end = trackEnd,
            strokeWidth = trackHeightPx,
            cap = StrokeCap.Round
        )
        drawLine(
            color = primaryColor.copy(alpha = 0.42f),
            start = trackStart,
            end = Offset(thumbX, centerY),
            strokeWidth = trackHeightPx,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = primaryColor,
            radius = thumbRadiusPx,
            center = Offset(thumbX, centerY)
        )

        labelPaint.color = labelColor
        labelPaint.textSize = labelFontSizePx
        labelPaint.textAlign = AndroidPaint.Align.LEFT
        val nativeCanvas = drawContext.canvas.nativeCanvas
        nativeCanvas.drawText(
            formatTime(currentPositionMs),
            0f,
            labelBaselinePx,
            labelPaint
        )
        labelPaint.textAlign = AndroidPaint.Align.RIGHT
        nativeCanvas.drawText(
            durationLabel,
            size.width,
            labelBaselinePx,
            labelPaint
        )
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

    GlassPanel(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        shape = RoundedCornerShape(28.dp),
        borderAlpha = 0.20f,
        elevation = 8.dp
    ) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        PlayerSeekBar(
            trackId = playback.currentTrackId,
            durationMs = duration,
            progressState = progressState,
            onSeekTo = onSeekTo
        )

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
            delay(100L)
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
    progressState: StateFlow<PlaybackProgress>,
    isPlaying: Boolean,
    onRefresh: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val sourceLabel = when (lyrics.source) {
        "youtube" -> "YouTube Music"
        "betterlyrics" -> "BetterLyrics"
        "lyricsplus" -> "LyricsPlus"
        "lrclib" -> "LRCLIB"
        "kugou" -> "KuGou"
        "unison" -> "Unison"
        "simpmusic" -> "SimpMusic"
        else -> "Automatic search"
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = when (lyrics) {
                        is Lyrics.Synced -> if (lyrics.wordLevel) "WORD-SYNCED LYRICS" else "SYNCED LYRICS"
                        is Lyrics.Plain -> "LYRICS"
                        is Lyrics.None -> "SONG LYRICS"
                    },
                    color = colors.primary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.15.sp
                )
                Text(
                    text = if (loading && lyrics is Lyrics.None) "Searching YouTube Music first · checking alternatives"
                    else if (lyrics is Lyrics.None) "YouTube Music · automatic fallback"
                    else "$sourceLabel · ${if (lyrics is Lyrics.Synced) "matched to playback" else "not time-synced"}",
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onRefresh, enabled = !loading) {
                Text(if (loading) "Searching…" else "Refresh")
            }
        }

        when (lyrics) {
            is Lyrics.Synced -> SyncedLyricsList(
                trackId = trackId,
                lyrics = lyrics,
                progressState = progressState,
                offsetMs = 0L,
                isPlaying = isPlaying,
                onSeekTo = onSeekTo
            )
            is Lyrics.Plain -> {
                val lines = remember(lyrics.text) { lyrics.text.replace("\r", "").lines() }
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(420.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 18.dp)
                ) {
                    items(lines) { line ->
                        if (line.isNotBlank()) {
                            Text(
                                line,
                                color = colors.onSurface,
                                fontSize = 18.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
            is Lyrics.None -> {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.height(10.dp))
                        Text("Finding the best match for this song…", color = colors.onSurfaceVariant, fontSize = 12.sp)
                    } else {
                        Text(
                            error ?: "No lyrics found for this song.",
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            fontSize = 14.sp
                        )
                        TextButton(onClick = onRefresh) { Text("Search again") }
                    }
                }
            }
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
    val centerOffsetPx = with(LocalDensity.current) { 190.dp.roundToPx() }
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var pauseAutoFollow by remember(trackId) { mutableStateOf(false) }

    LaunchedEffect(isDragged) {
        if (isDragged) {
            pauseAutoFollow = true
        } else if (pauseAutoFollow) {
            delay(3_500L)
            pauseAutoFollow = false
        }
    }

    LaunchedEffect(trackId, activeIndex, centerOffsetPx, pauseAutoFollow) {
        if (activeIndex >= 0 && !pauseAutoFollow) {
            listState.animateScrollToItem(activeIndex, scrollOffset = -centerOffsetPx)
        }
    }

    androidx.compose.foundation.lazy.LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().height(420.dp),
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