package com.mnzonex.sonara.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

/** Spins while the song is downloading or waiting in the queue. */
@Composable
internal fun DownloadButton(model: DesktopAppModel, track: com.mnzonex.sonara.domain.model.Track) {
    if (track.isLocal) return
    val ui by model.state.collectAsState()
    val busy = ui.downloadingTrackId == track.id || ui.downloadQueue.any { it.id == track.id }
    val saved = ui.downloadedCopy(track) != null
    IconButton(onClick = { model.download(track) }, enabled = !busy && !saved, modifier = Modifier.size(32.dp)) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color(0xFFB794FF), strokeWidth = 2.dp)
        else Icon(painterResource(if (saved) "ph_check_circle.xml" else "ph_download_simple.xml"), "Download", Modifier.size(19.dp), Color(0xFFB794FF))
    }
}

@Composable
internal fun PlaylistCover(name: String, model: DesktopAppModel, size: Dp) {
    val first = model.playlistTracks(name).firstOrNull()
    Artwork(first?.artworkUri, size, 14.dp, first?.title ?: name)
}

@Composable
private fun RoundButton(
    icon: String,
    label: String,
    main: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val highlighted = main || selected
    Box(
        Modifier.size(if (main) 58.dp else 42.dp).clip(CircleShape)
            .background(if (highlighted) Color(0xFFB794FF) else Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource("$icon.xml"),
            label,
            Modifier.size(if (main) 26.dp else 19.dp),
            if (highlighted) Color(0xFF1B0A36) else Color.White
        )
    }
}

@Composable
internal fun PlaylistHeader(name: String, model: DesktopAppModel) {
    val ui by model.state.collectAsState()
    val tracks = remember(name, ui.playlists[name], ui.libraryTracks, ui.searchResults, ui.downloads) {
        model.playlistTracks(name)
    }
    val currentIsInPlaylist = ui.currentTrack?.let { current -> tracks.any { it.id == current.id } } == true
    val repeatLabel = when (ui.repeatMode) {
        1 -> "Repeat one"
        2 -> "Repeat playlist"
        else -> "Repeat off"
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            RoundButton("ph_caret_left", "Back to playlists") { model.showPlaylists() }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            PlaylistCover(name, model, 160.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${tracks.size} songs", color = Color(0xFFABA6C8), fontSize = 12.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RoundButton("ph_repeat", repeatLabel, selected = ui.repeatMode != 0) { model.cycleRepeatMode() }
                    RoundButton(
                        if (currentIsInPlaylist && ui.isPlaying) "ph_pause" else "ph_play",
                        if (currentIsInPlaylist && ui.isPlaying) "Pause playlist" else "Play playlist",
                        main = true
                    ) {
                        if (tracks.isNotEmpty()) {
                            if (currentIsInPlaylist && ui.isPlaying) model.togglePlayback()
                            else if (currentIsInPlaylist && ui.positionMs < ui.durationMs - 1_000L) model.togglePlayback()
                            else model.play(tracks.firstOrNull { it.id == ui.currentTrack?.id } ?: tracks.first(), tracks)
                        }
                    }
                    RoundButton("ph_shuffle", "Shuffle playlist", selected = ui.shuffleEnabled) {
                        if (tracks.isNotEmpty()) {
                            if (!ui.shuffleEnabled) model.toggleShuffle()
                            val shuffled = tracks.shuffled()
                            model.play(shuffled.first(), shuffled)
                        }
                    }
                }
            }
        }
    }
}

/** Home hero: the first song of the first shelf, large, with its cover. */
@Composable
internal fun FeaturedBanner(state: DesktopUiState, model: DesktopAppModel) {
    val shelf = state.homeShelves.firstOrNull() ?: return
    val tracks = remember(shelf) { model.tracksFromShelf(shelf) }
    val first = tracks.firstOrNull() ?: return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF3A1F6E), Color(0xFF15102B))))
            .clickable { model.play(first, tracks) }.padding(22.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Artwork(first.artworkUri, 170.dp, 18.dp, first.title)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(first.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(first.artist, color = Color(0xFFABA6C8), fontSize = 13.sp, maxLines = 1)
        }
        RoundButton("ph_play", "Play", main = true) { model.play(first, tracks) }
    }
}
