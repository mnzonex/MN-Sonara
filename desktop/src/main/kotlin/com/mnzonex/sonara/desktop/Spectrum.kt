package com.mnzonex.sonara.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Segmented colour bars driven by the Windows output peak level (not a per-frequency analysis). */
@Composable
internal fun SpectrumBars(
    state: DesktopUiState,
    model: DesktopAppModel,
    modifier: Modifier
) {
    val meter = model.audioPeakMeter
    val levels = remember { mutableStateListOf<Float>().apply { repeat(32) { add(0f) } } }

    DisposableEffect(meter, state.isPlaying) {
        if (state.isPlaying) meter.acquire()
        onDispose { if (state.isPlaying) meter.release() }
    }
    LaunchedEffect(state.isPlaying, meter) {
        var t = 0f
        // A short, smooth frame loop gives the player and mini-player the same output-driven wave.
        while (isActive && (state.isPlaying || levels.any { it > 0.01f })) {
            val peak = sqrt(meter.peak.value.coerceIn(0f, 1f))
            t += 0.22f
            for (i in levels.indices) {
                val wave = 0.30f + 0.70f * kotlin.math.abs(sin(t * (0.72f + (i % 7) * 0.11f) + i * 0.62f))
                val target = if (state.isPlaying) {
                    // Retain a visible animated floor at low output levels; the real Windows peak
                    // still raises the bars, while each bar has its own phase for a fluid wave.
                    (0.16f + 0.84f * peak.coerceIn(0f, 1f)).coerceIn(0f, 1f) * wave
                } else 0f
                levels[i] += (target - levels[i]) * if (target > levels[i]) 0.62f else 0.14f
            }
            delay(28L)
        }
    }

    Canvas(modifier) {
        val horizontalPad = 2.dp.toPx()
        val verticalPad = 2.dp.toPx()
        val count = ((size.width - horizontalPad * 2) / 8.5.dp.toPx()).toInt().coerceIn(4, levels.size)
        val slot = (size.width - horizontalPad * 2) / count
        val barWidth = (slot * 0.48f).coerceAtLeast(1.5.dp.toPx())
        val availableHeight = (size.height - verticalPad * 2).coerceAtLeast(1.dp.toPx())
        val palette = listOf(
            Color(0xFF5EEAD4),
            Color(0xFF55C9E8),
            Color(0xFF8AB4FF),
            Color(0xFFB794FF),
            Color(0xFFFF7EB6)
        )
        for (i in 0 until count) {
            val level = levels[i].coerceIn(0f, 1f)
            if (level <= 0.015f) continue
            val height = (availableHeight * level * 0.96f).coerceIn(2.dp.toPx(), availableHeight)
            val x = horizontalPad + i * slot + (slot - barWidth) / 2f
            val y = size.height - verticalPad - height
            val color = palette[i * palette.size / count.coerceAtLeast(1)]
            drawRoundRect(
                color = color.copy(alpha = 0.13f),
                topLeft = Offset(x - 1.dp.toPx(), y - 1.dp.toPx()),
                size = Size(barWidth + 2.dp.toPx(), height + 2.dp.toPx()),
                cornerRadius = CornerRadius(barWidth)
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(palette[(i + 3) % palette.size], color, Color(0xFF5EEAD4)),
                    startY = y,
                    endY = y + height
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
        }
    }
}


