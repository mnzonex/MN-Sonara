package com.mnzonex.sonara.feature.home

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mnzonex.sonara.R
import com.mnzonex.sonara.core.player.PlaybackSnapshot
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.feature.player.NowPlayingScreen
import com.mnzonex.sonara.feature.player.TrackArtwork
import com.mnzonex.sonara.feature.search.YouTubeMusicExplorer
import com.mnzonex.sonara.source.youtube.YouTubeMusicCatalogProvider
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    youtubeMusicProvider: YouTubeMusicCatalogProvider? = null
) {
    val state by viewModel.uiState.collectAsState()
    val playback by viewModel.playbackState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowPlayingOpen by remember { mutableStateOf(false) }
    var youtubeExplorerOpen by remember { mutableStateOf(false) }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    var requestAttemptedThisForeground by remember(lifecycleOwner) { mutableStateOf(false) }
    var foregroundAccessHandled by remember(lifecycleOwner) { mutableStateOf(false) }
    var permissionRequestInFlight by remember(lifecycleOwner) { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRequestInFlight = false
        if (granted) {
            if (!foregroundAccessHandled) {
                foregroundAccessHandled = true
                viewModel.onAppForegroundedWithAudioAccess()
            }
        } else {
            viewModel.onAudioAccessDenied()
        }
    }

    DisposableEffect(lifecycleOwner, audioPermission) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val hasPermission = context.checkSelfPermission(audioPermission) ==
                        PackageManager.PERMISSION_GRANTED

                    if (hasPermission) {
                        if (!foregroundAccessHandled && !permissionRequestInFlight) {
                            foregroundAccessHandled = true
                            viewModel.onAppForegroundedWithAudioAccess()
                        }
                    } else if (!requestAttemptedThisForeground && !permissionRequestInFlight) {
                        requestAttemptedThisForeground = true
                        permissionRequestInFlight = true
                        viewModel.onAudioAccessDenied()
                        permissionLauncher.launch(audioPermission)
                    }
                }

                Lifecycle.Event.ON_STOP -> {
                    requestAttemptedThisForeground = false
                    foregroundAccessHandled = false
                    permissionRequestInFlight = false
                    viewModel.onAppBackgrounded()
                }

                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onAppBackgrounded()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 22.dp, vertical = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_sonara_mark),
                    contentDescription = "Sonara",
                    modifier = Modifier.padding(5.dp)
                )
            }
            Text(
                text = "sonara",
                modifier = Modifier.padding(start = 11.dp),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.1.sp
            )
            Spacer(Modifier.weight(1f))
            if (youtubeMusicProvider != null) {
                TextButton(onClick = { youtubeExplorerOpen = true }) {
                    Text("Search music")
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = "Your music,\nyour quiet space.",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.8).sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "A simple home for the songs on your device.",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "YOUR LIBRARY",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "${if (state.hasAudioAccess) state.tracks.size else 0} tracks",
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                    fontSize = 13.sp
                )
            }

            if (state.isScanning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Updating",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val visibleTracks = if (state.hasAudioAccess) state.tracks else emptyList()

        if (visibleTracks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    state.isScanning -> {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Finding your music",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    state.message != null -> {
                        Text(
                            text = if (state.hasAudioAccess) {
                                "Your music is almost home"
                            } else {
                                "Allow music access"
                            },
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = state.message.orEmpty(),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                        if (!state.hasAudioAccess) {
                            TextButton(
                                onClick = {
                                    val settingsIntent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                                    ).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    context.startActivity(settingsIntent)
                                }
                            ) {
                                Text("Open app settings")
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "Your library is ready",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Sonara is looking for music on this device.",
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            state.message?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleTracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        playback = playback,
                        onOpen = {
                            viewModel.play(track)
                            nowPlayingOpen = true
                        },
                        onToggle = { viewModel.togglePlayback(track) }
                    )
                }
            }
        }

        if (playback.currentTrackId != null) {
            Spacer(Modifier.height(10.dp))
            MiniPlayer(
                playback = playback,
                onOpen = { nowPlayingOpen = true },
                onTogglePlayback = viewModel::toggleCurrentPlayback
            )
        }
    }

    if (nowPlayingOpen && playback.currentTrackId != null) {
        NowPlayingScreen(
            playback = playback,
            onDismiss = { nowPlayingOpen = false },
            onTogglePlayback = viewModel::toggleCurrentPlayback,
            onPrevious = viewModel::skipToPrevious,
            onNext = viewModel::skipToNext,
            onSeekTo = viewModel::seekTo
        )
    }

    if (youtubeExplorerOpen) {
        youtubeMusicProvider?.let { provider ->
            YouTubeMusicExplorer(
                provider = provider,
                onDismiss = { youtubeExplorerOpen = false }
            )
        }
    }
}

@Composable
private fun TrackRow(
    track: Track,
    playback: PlaybackSnapshot,
    onOpen: () -> Unit,
    onToggle: () -> Unit
) {
    val isCurrentTrack = playback.currentTrackId == track.id
    val isTrackPlaying = isCurrentTrack && playback.isPlaying
    val isTrackBuffering = isCurrentTrack && playback.isBuffering

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Keep the song-opening action separate from the transport button.
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    sourceUri = track.playbackUri,
                    description = "Artwork for ${track.title}",
                    modifier = Modifier.size(48.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp)
                ) {
                    Text(
                        text = track.title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = listOfNotNull(
                            track.artist.takeIf(String::isNotBlank),
                            track.album?.takeIf(String::isNotBlank)
                        ).joinToString(" · ").ifBlank { "Unknown artist" },
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggle,
                modifier = Modifier
                    .size(42.dp)
                    .semantics {
                        contentDescription = if (isTrackPlaying || isTrackBuffering) {
                            "Pause ${track.title}"
                        } else {
                            "Play ${track.title}"
                        }
                    }
            ) {
                if (isTrackBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = if (isTrackPlaying) "\u275A\u275A" else "\u25B6",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    playback: PlaybackSnapshot,
    onOpen: () -> Unit,
    onTogglePlayback: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArtwork(
                artworkUri = playback.artworkUri,
                sourceUri = playback.sourceUri,
                description = "Current song artwork",
                modifier = Modifier.size(44.dp)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                Text(
                    playback.title ?: "Unknown title",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    playback.artist?.takeIf(String::isNotBlank) ?: "Unknown artist",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onTogglePlayback,
                modifier = Modifier.semantics {
                    contentDescription = if (playback.isPlaying || playback.isBuffering) {
                        "Pause current song"
                    } else {
                        "Play current song"
                    }
                }
            ) {
                if (playback.isBuffering) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        if (playback.isPlaying) "\u275A\u275A" else "\u25B6",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 20.sp
                    )
                }
            }
        }
    }
}
