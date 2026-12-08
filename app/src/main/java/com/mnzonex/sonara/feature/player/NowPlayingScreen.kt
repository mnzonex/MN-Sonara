package com.mnzonex.sonara.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mnzonex.sonara.core.player.PlaybackSnapshot
import com.mnzonex.sonara.domain.model.MusicPlaylist
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.source.youtube.YouTubeMusicCatalogProvider
import com.mnzonex.sonara.source.youtube.model.Song
import kotlinx.coroutines.CancellationException
import java.util.Locale

private enum class PlayerPanel(val label: String) {
    LYRICS("Lyrics"),
    UP_NEXT("Up Next")
}

@Composable
fun NowPlayingScreen(
    playback: PlaybackSnapshot,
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
    BackHandler(onBack = onDismiss)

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
    var nextSongs by remember(videoId) { mutableStateOf<List<Song>>(emptyList()) }
    var lyricsText by remember(videoId) { mutableStateOf<String?>(null) }
    var lyricsSource by remember(videoId) { mutableStateOf<String?>(null) }
    var queueLoading by remember(videoId) { mutableStateOf(false) }
    var lyricsLoading by remember(videoId) { mutableStateOf(false) }
    var queueError by remember(videoId) { mutableStateOf<String?>(null) }
    var lyricsError by remember(videoId) { mutableStateOf<String?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var playlistNameDraft by remember { mutableStateOf("") }

    LaunchedEffect(videoId, youtubeMusicProvider) {
        nextSongs = emptyList()
        lyricsText = null
        lyricsSource = null
        queueError = null
        lyricsError = null
        if (videoId == null) {
            queueLoading = false
            lyricsLoading = false
            return@LaunchedEffect
        }

        queueLoading = true
        val lyricsBrowseId = try {
            val nextPage = youtubeMusicProvider.next(videoId)
            nextSongs = nextPage.songs.filterNot { it.id == videoId }.distinctBy { it.id }
            nextPage.lyricsBrowseId
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            queueError = "Up Next couldn't be loaded. Check your connection and try again."
            null
        } finally {
            queueLoading = false
        }

        if (lyricsBrowseId != null) {
            lyricsLoading = true
            try {
                val lyrics = youtubeMusicProvider.lyrics(lyricsBrowseId)
                lyricsText = lyrics?.first
                lyricsSource = lyrics?.second
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                lyricsError = "Lyrics couldn't be loaded. Check your connection and try again."
            } finally {
                lyricsLoading = false
            }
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
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.size(44.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "NOW PLAYING",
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
                        TrackArtwork(
                            artworkUri = playback.artworkUri,
                            sourceUri = playback.sourceUri,
                            description = "Artwork for ${playback.title ?: "this song"}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 290.dp)
                                .aspectRatio(1f)
                                .padding(horizontal = 8.dp)
                                .clip(RoundedCornerShape(24.dp))
                        )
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
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlayerPanel.entries.forEach { panel ->
                            FilterChip(
                                selected = selectedPanel == panel,
                                onClick = { selectedPanel = panel },
                                label = { Text(panel.label) }
                            )
                        }
                    }

                    when (selectedPanel) {
                        PlayerPanel.LYRICS -> LyricsPanel(
                            isYouTubeMusic = videoId != null,
                            loading = lyricsLoading,
                            error = lyricsError,
                            lyrics = lyricsText,
                            source = lyricsSource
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
                    }
                    Spacer(Modifier.height(12.dp))
                }

                PlayerTransportControls(
                    playback = playback,
                    onTogglePlayback = onTogglePlayback,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onSeekTo = onSeekTo,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeatMode = onCycleRepeatMode
                )
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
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
private fun LyricsPanel(
    isYouTubeMusic: Boolean,
    loading: Boolean,
    error: String?,
    lyrics: String?,
    source: String?
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        when {
            !isYouTubeMusic -> Text(
                "Lyrics will appear here when they are available for this track.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                fontSize = 13.sp
            )
            loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                Text("  Loading lyrics…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            error != null -> Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            lyrics.isNullOrBlank() -> Text(
                "Lyrics aren't available for this song.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                fontSize = 13.sp
            )
            else -> {
                Text(
                    lyrics,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    lineHeight = 25.sp
                )
                source?.takeIf(String::isNotBlank)?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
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
                Text("  Loading what's next…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            error != null -> Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            songs.isEmpty() -> Text(
                "No next tracks are available right now.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                fontSize = 13.sp
            )
            else -> songs.take(30).forEachIndexed { index, song ->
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
                    Text("▶", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun PlayerTransportControls(
    playback: PlaybackSnapshot,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit
) {
    val duration = playback.durationMs.coerceAtLeast(0L)
    var sliderPosition by remember(playback.currentTrackId) {
        mutableFloatStateOf(playback.positionMs.toFloat())
    }
    var isSeeking by remember { mutableStateOf(false) }

    LaunchedEffect(playback.positionMs, isSeeking, playback.currentTrackId) {
        if (!isSeeking) sliderPosition = playback.positionMs.toFloat()
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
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
                formatTime(if (isSeeking) sliderPosition.toLong() else playback.positionMs),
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
                Text(
                    "⤨",
                    color = if (playback.shuffleEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.66f),
                    fontSize = 25.sp
                )
            }

            IconButton(
                onClick = onPrevious,
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Previous track" }
            ) { Text("|‹", color = MaterialTheme.colorScheme.onBackground, fontSize = 25.sp) }

            Surface(
                onClick = onTogglePlayback,
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .semantics {
                        contentDescription = if (playback.isPlaying || playback.isBuffering) "Pause" else "Play"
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
                    Text(
                        if (playback.isPlaying || playback.isBuffering) "\u275A\u275A" else "\u25B6",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            IconButton(
                onClick = onNext,
                enabled = playback.currentIndex >= 0 && playback.currentIndex < playback.queueSize - 1,
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Next track" }
            ) { Text("›|", color = MaterialTheme.colorScheme.onBackground, fontSize = 25.sp) }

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
                Text(
                    if (playback.repeatMode == 1) "↻¹" else "↻",
                    color = if (playback.repeatMode == 0) {
                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.66f)
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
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

private fun formatTime(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1_000L
    return String.format(
        Locale.ROOT,
        "%d:%02d",
        totalSeconds / 60L,
        totalSeconds % 60L
    )
}
