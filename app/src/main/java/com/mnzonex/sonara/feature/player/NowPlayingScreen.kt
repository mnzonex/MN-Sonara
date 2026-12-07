package com.mnzonex.sonara.feature.player

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mnzonex.sonara.core.player.PlaybackSnapshot
import java.util.Locale

@Composable
fun NowPlayingScreen(
    playback: PlaybackSnapshot,
    onDismiss: () -> Unit,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    BackHandler(onBack = onDismiss)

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
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.semantics {
                            contentDescription = "Close now playing"
                        }
                    ) {
                        Text(
                            "\u2304",
                            modifier = Modifier.semantics {
                                contentDescription = "Close now playing"
                            },
                            fontSize = 28.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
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
                            playback.album ?: "From your library",
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.size(48.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TrackArtwork(
                        artworkUri = playback.artworkUri,
                        sourceUri = playback.sourceUri,
                        description = "Artwork for ${playback.title ?: "this song"}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .aspectRatio(1f)
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    Spacer(Modifier.height(28.dp))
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

                PlayerTransportControls(
                    playback = playback,
                    onTogglePlayback = onTogglePlayback,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onSeekTo = onSeekTo
                )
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
    onSeekTo: (Long) -> Unit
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp)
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
            modifier = Modifier.semantics {
                contentDescription = "Seek position"
            }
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

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .size(54.dp)
                    .semantics { contentDescription = "Previous track" }
            ) {
                Text("|<", color = MaterialTheme.colorScheme.onBackground, fontSize = 26.sp)
            }

            Surface(
                onClick = onTogglePlayback,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .size(72.dp)
                    .clip(CircleShape)
                    .semantics {
                        contentDescription = if (playback.isPlaying || playback.isBuffering) {
                            "Pause"
                        } else {
                            "Play"
                        }
                    },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (playback.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            if (playback.isPlaying) "\u275A\u275A" else "\u25B6",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            IconButton(
                onClick = onNext,
                enabled = playback.currentIndex >= 0 && playback.currentIndex < playback.queueSize - 1,
                modifier = Modifier
                    .size(54.dp)
                    .semantics { contentDescription = "Next track" }
            ) {
                Text(">|", color = MaterialTheme.colorScheme.onBackground, fontSize = 26.sp)
            }
        }

        playback.errorMessage?.let { message ->
            Spacer(Modifier.height(12.dp))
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
