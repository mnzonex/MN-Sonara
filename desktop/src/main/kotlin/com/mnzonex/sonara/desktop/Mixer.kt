package com.mnzonex.sonara.desktop

import androidx.compose.ui.draw.clip
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.*

private val Lilac = Color(0xFFB794FF)

/** Slowly moving colour blobs; also the artwork for songs that have no cover. */
@Composable
internal fun LiquidArt(modifier: Modifier, showNote: Boolean = true) {
    val phase by rememberInfiniteTransition().animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(7000, easing = LinearEasing)))
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            listOf(Color(0xFF8B5CF6), Color(0xFFEC4899), Color(0xFF22D3EE)).forEachIndexed { i, color ->
                val angle = phase + i * 2.1f
                val centre = center + Offset(cos(angle) * size.width * 0.22f, sin(angle) * size.height * 0.22f)
                val radius = size.minDimension * (0.42f + 0.06f * sin(phase * 2 + i))
                drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.65f), Color.Transparent), centre, radius), radius, centre)
            }
        }
        if (showNote) Text("♫", color = Color.White, fontSize = 28.sp)
    }
}

@Composable
internal fun MiniNowPlaying(state: DesktopUiState, model: DesktopAppModel, modifier: Modifier = Modifier) {
    val track = state.currentTrack
    Column(modifier.fillMaxSize().padding(18.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        if (track == null) Text("Nothing playing yet", color = Color.Gray) else {
            BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp)).shine()) { Artwork(track.artworkUri, minOf(this@BoxWithConstraints.maxWidth, this@BoxWithConstraints.maxHeight), 22.dp, track.title, highRes = true) }
            }
            Text(track.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = 14.dp))
            SeekBar(state, model::seek, Modifier.fillMaxWidth().padding(vertical = 8.dp))
            TransportButtons(state, model)
        }
    }
}

@Composable
internal fun SeekBar(state: DesktopUiState, onSeek: (Float) -> Unit, modifier: Modifier) {
    val seek by rememberUpdatedState(onSeek)
    val part = if (state.durationMs > 0) {
        (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
    } else 0f
    val animatedPart by animateFloatAsState(
        targetValue = part,
        animationSpec = tween(durationMillis = 180, easing = LinearEasing),
        label = "seek-progress"
    )

    Canvas(
        modifier.height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures {
                    if (size.width > 0) seek((it.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, _ ->
                        if (size.width > 0) seek((change.position.x / size.width).coerceIn(0f, 1f))
                    }
                )
            }
    ) {
        val trackHeight = 4.dp.toPx()
        val knobRadius = 5.dp.toPx()
        val y = center.y
        val fillWidth = (size.width * animatedPart).coerceIn(0f, size.width)

        drawRoundRect(
            color = Color.White.copy(alpha = 0.17f),
            topLeft = Offset(0f, y - trackHeight / 2f),
            size = Size(size.width, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2f)
        )
        if (fillWidth > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF8B5CF6), Color(0xFFB794FF), Color(0xFFFF7EB6)),
                    startX = 0f,
                    endX = size.width
                ),
                topLeft = Offset(0f, y - trackHeight / 2f),
                size = Size(fillWidth, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f)
            )
            val knobX = fillWidth.coerceIn(knobRadius, (size.width - knobRadius).coerceAtLeast(knobRadius))
            drawCircle(Color(0xFFB794FF).copy(alpha = 0.20f), knobRadius * 2.1f, Offset(knobX, y))
            drawCircle(Color(0xFFF9F6FF), knobRadius, Offset(knobX, y))
            drawCircle(Color(0xFF8B5CF6), knobRadius - 1.3.dp.toPx(), Offset(knobX, y))
        }
    }
}

/** A different, stable cover for every song that has none. */
@Composable
internal fun DefaultCover(seed: String, modifier: Modifier) {
    val hue = Math.floorMod(seed.hashCode(), 360).toFloat()
    Canvas(modifier) {
        drawRect(Brush.linearGradient(listOf(Color.hsv(hue, 0.62f, 0.62f), Color.hsv((hue + 70f) % 360f, 0.72f, 0.24f))))
        val disc = Offset(size.width * 0.62f, size.height * 0.62f)
        for (ring in 1..6) drawCircle(Color.White.copy(alpha = 0.13f), size.minDimension * ring * 0.09f, disc, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.9f), size.minDimension * 0.07f, disc)
    }
}

@Composable
internal fun VolumeControl(model: DesktopAppModel) {
    val ui by model.state.collectAsState()
    val level = ui.volume
    Text("Master output  ${(level * 100).roundToInt()}%", color = Color.White)
    Slider(level.coerceIn(0f, 2f), model::setVolume, valueRange = 0f..2f)
    if (level > 1.25f) Text("High levels can distort and may damage speakers or hearing.", color = Color(0xFFFFB4A8), fontSize = 11.sp)
}



