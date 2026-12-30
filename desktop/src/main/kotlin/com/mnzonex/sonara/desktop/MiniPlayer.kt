package com.mnzonex.sonara.desktop

import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.delay

internal object MiniPref {
    private val prefs = java.util.prefs.Preferences.userRoot().node("com/mnzonex/sonara")
    var enabled: Boolean
        get() = prefs.getBoolean("miniPlayer", true)
        set(value) = prefs.putBoolean("miniPlayer", value)
}

@Composable
internal fun MiniPlayerWindow(model: DesktopAppModel, onOpen: () -> Unit, onHide: () -> Unit) {
    val state by model.state.collectAsState()
    // Build a native utility window before its peer is shown, so Windows does not add
    // a second MN Sonara button to the taskbar.
    val area = remember { java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
    var expanded by remember { mutableStateOf(false) }
    var tall by remember { mutableStateOf(false) }
    // AWT bounds are already logical pixels: multiplying by density made the window oversized.
    val height = if (tall) 172 else 84
    Window(
        visible = true,
        create = {
            ComposeWindow().apply {
                setType(java.awt.Window.Type.UTILITY)
                setTitle("MN Sonara mini player")
                setUndecorated(true)
                setAlwaysOnTop(true)
                // Per-pixel see-through, so only the rounded card is visible, with smooth edges.
                isTransparent = true
                defaultCloseOperation = javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE
                addWindowListener(object : java.awt.event.WindowAdapter() {
                    override fun windowClosing(event: java.awt.event.WindowEvent) { onHide() }
                })
                setBounds(area.x + (area.width - 420) / 2, area.y + 6, 420, height)
            }
        },
        dispose = { window -> window.dispose() },
        update = { window -> window.setSize(420, height) }
    ) {
        val hover = remember { MutableInteractionSource() }
        val hovered by hover.collectIsHoveredAsState()
        var lastVolume by remember { mutableFloatStateOf(1f) }
        // The window is resized only at the start and end; the card does the animating, so nothing flickers.
        LaunchedEffect(hovered) {
            if (hovered) {
                tall = true
                expanded = true
            } else {
                delay(350)
                expanded = false
                delay(450)
                tall = false
            }
        }
        val width by animateDpAsState(if (expanded) 396.dp else 320.dp, spring(0.8f, 380f))
        val shown = remember { MutableTransitionState(false).apply { targetState = true } }
        Box(Modifier.fillMaxSize().background(Color.Transparent), contentAlignment = Alignment.TopCenter) {
            AnimatedVisibility(shown, enter = fadeIn() + scaleIn(initialScale = 0.85f) + slideInVertically { -it }) {
                val shape = RoundedCornerShape(30.dp)
                WindowDraggableArea {
                    Column(
                        Modifier.padding(8.dp).width(width).hoverable(hover).clip(shape)
                            .background(Brush.linearGradient(listOf(Color(0xB81A1631), Color(0xA82B2450), Color(0xB8143038))))
                            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)))
                            .border(1.dp, Color.White.copy(alpha = 0.40f), shape).padding(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Artwork(state.currentTrack?.artworkUri, 46.dp, 14.dp, state.currentTrack?.title.orEmpty())
                            Column(Modifier.weight(1f)) {
                                Text(state.currentTrack?.title ?: "Nothing playing", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(state.currentTrack?.artist ?: "Choose a song", color = Color.White.copy(0.7f), fontSize = 11.sp, maxLines = 1)
                            }
                            PlayingDots(state.isPlaying)
                        }
                        AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                            Column {
                                SeekBar(state, model::seek, Modifier.fillMaxWidth().padding(top = 6.dp))
                                Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Control("ph_skip_back.xml", "Previous", model::previous)
                                    Control(if (state.isPlaying) "ph_pause.xml" else "ph_play.xml", "Play or pause", model::togglePlayback, loading = state.isPlaybackLoading)
                                    Control("ph_skip_forward.xml", "Next", model::next)
                                    Canvas(Modifier.size(30.dp).clip(RoundedCornerShape(15.dp)).clickable {
                                        if (state.volume > 0f) { lastVolume = state.volume; model.setVolume(0f) }
                                        else model.setVolume(lastVolume)
                                    }.padding(7.dp)) {
                                        val u = size.width / 16f
                                        drawRect(Color.White, Offset(u, 5 * u), Size(3 * u, 6 * u))
                                        drawPath(androidx.compose.ui.graphics.Path().apply {
                                            moveTo(4 * u, 5 * u); lineTo(9 * u, u); lineTo(9 * u, 15 * u); lineTo(4 * u, 11 * u); close()
                                        }, Color.White)
                                        if (state.volume > 0f) drawArc(Color.White, -50f, 100f, false, Offset(6 * u, 3 * u), Size(9 * u, 10 * u), style = Stroke(1.6f * u))
                                        else drawLine(Color.White, Offset(11 * u, 5 * u), Offset(16 * u, 11 * u), 1.6f * u)
                                    }
                                    ThinSlider((state.volume / 2f).coerceIn(0f, 1f), { model.setVolume(it * 2f) }, Modifier.weight(1f).padding(horizontal = 8.dp))
                                    Control("ph_list_bullets.xml", "Open MN Sonara", onOpen)
                                    Control("ph_x.xml", "Close mini player", onHide)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Control(icon: String, label: String, onClick: () -> Unit, loading: Boolean = false) {
    IconButton(onClick = onClick, enabled = !loading, modifier = Modifier.size(32.dp)) {
        if (loading) CircularProgressIndicator(Modifier.size(16.dp), color = Color(0xFFB794FF), strokeWidth = 2.dp)
        else Icon(painterResource(icon), label, Modifier.size(17.dp), Color.White)
    }
}

/** Four dots that stretch into bouncing bars while music plays. */
@Composable
private fun PlayingDots(playing: Boolean) {
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        while (playing) withFrameNanos { time = it / 1_000_000_000f }
    }
    val strength by androidx.compose.animation.core.animateFloatAsState(if (playing) 1f else 0f)
    Canvas(Modifier.size(34.dp, 28.dp)) {
        val bar = 4.dp.toPx()
        val gap = (size.width - bar * 4) / 3
        for (i in 0 until 4) {
            val wave = kotlin.math.abs(kotlin.math.sin(time * (4.2f + i * 1.3f) + i * 1.7f))
            val h = bar + (size.height - bar) * wave * strength
            drawRoundRect(
                if (i % 2 == 0) Color(0xFF5EEAD4) else Color(0xFFB794FF),
                Offset(i * (bar + gap), (size.height - h) / 2), Size(bar, h),
                androidx.compose.ui.geometry.CornerRadius(bar / 2)
            )
        }
    }
}

/** A slim volume line with a small round thumb. Click or drag anywhere on it. */
@Composable
private fun ThinSlider(value: Float, onChange: (Float) -> Unit, modifier: Modifier) {
    val change by androidx.compose.runtime.rememberUpdatedState(onChange)
    Canvas(
        modifier.height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { change((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectDragGestures { c, _ -> c.consume(); change((c.position.x / size.width).coerceIn(0f, 1f)) }
            }
    ) {
        val y = size.height / 2
        val x = size.width * value
        val w = 4.dp.toPx()
        val round = androidx.compose.ui.graphics.StrokeCap.Round
        drawLine(Color.White.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), w, round)
        drawLine(Color(0xFFB794FF), Offset(0f, y), Offset(x, y), w, round)
        drawCircle(Color.White, 6.dp.toPx(), Offset(x, y))
    }
}
