package com.mnzonex.sonara.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

private data class Notice(val id: Long, val text: String, val error: Boolean)

/** Turns technical failures into something the listener can act on. */
private fun friendly(raw: String): String {
    val text = raw.lowercase()
    return when {
        "resolve host" in text || "timeout" in text || "timed out" in text || "failed to connect" in text ->
            "No connection. Check your internet and try again."
        "decode" in text -> "This song could not be played. Check your connection and try again."
        "vlc" in text -> "The audio engine could not start. Check that VLC is installed. ($raw)"
        "space" in text -> "Not enough disk space."
        else -> raw
    }
}

@Composable
internal fun NotificationHost(state: DesktopUiState, model: DesktopAppModel) {
    val notices = remember { mutableStateListOf<Notice>() }
    var nextId by remember { mutableStateOf(0L) }
    LaunchedEffect(state.statusMessage, state.errorMessage) {
        val error = state.errorMessage
        val text = error?.let(::friendly) ?: state.statusMessage ?: return@LaunchedEffect
        if (error != null || (text != "Now playing" && !text.startsWith("Loading "))) {
            notices.removeAll { it.text == text }
            notices.add(Notice(nextId++, text, error != null))
            while (notices.size > 3) notices.removeAt(0)
        }
        model.dismissMessage()
    }
    Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.TopEnd) {
        Column(Modifier.width(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.downloadingTrackId != null) NoticeCard(Color(0xFFB794FF)) {
                Text("Downloading song", color = Color.White)
                if (state.downloadTotalBytes > 0) LinearProgressIndicator(
                    progress = { (state.downloadBytes.toFloat() / state.downloadTotalBytes).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                ) else LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            notices.toList().forEach { notice ->
                key(notice.id) {
                    LaunchedEffect(Unit) {
                        delay(if (notice.error) 8000L else 3000L)
                        notices.remove(notice)
                    }
                    NoticeCard(if (notice.error) Color(0xFFFF8B9B) else Color(0xFF5EEAD4)) {
                        Text(notice.text, color = Color.White, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        Row(Modifier.align(Alignment.End)) {
                            val track = state.currentTrack
                            if (notice.error && track != null) TextButton(onClick = {
                                notices.remove(notice)
                                model.play(track, state.queue, openPlayer = false)
                            }) { Text("Retry song") }
                            TextButton(onClick = { notices.remove(notice) }) { Text("Dismiss") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeCard(accent: Color, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().background(Color(0xF21D1836), shape).border(1.dp, accent.copy(alpha = 0.55f), shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}
