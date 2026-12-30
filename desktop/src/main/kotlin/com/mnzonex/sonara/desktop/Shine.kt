package com.mnzonex.sonara.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** A band of light sweeps diagonally across the content when the mouse moves over it. */
internal fun Modifier.shine(): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val onHover by animateFloatAsState(if (hovered) 1f else 0f, tween(if (hovered) 750 else 0))
    // Without the mouse, every card glints once, then rests for 2 seconds.
    val idle by rememberInfiniteTransition().animateFloat(
        0f, 1f,
        infiniteRepeatable(keyframes {
            durationMillis = 2750
            0f at 0
            1f at 750
            1f at 2750
        })
    )
    hoverable(source).clipToBounds().drawWithContent {
        drawContent()
        val sweep = if (hovered) onHover else idle
        if (sweep > 0f && sweep < 1f) {
            val x = -size.width + sweep * size.width * 3
            drawRect(Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.38f), Color.Transparent),
                start = Offset(x, 0f), end = Offset(x + size.width * 0.6f, size.height * 0.6f)
            ))
        }
    }
}
