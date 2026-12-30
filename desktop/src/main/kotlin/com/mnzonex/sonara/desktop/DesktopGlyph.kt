package com.mnzonex.sonara.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
private fun Path.mv(s: Float, x: Float, y: Float) = moveTo(x * s, y * s)
private fun Path.ln(s: Float, x: Float, y: Float) = lineTo(x * s, y * s)
private fun Path.cb(s: Float, a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) =
    cubicTo(a * s, b * s, c * s, d * s, e * s, f * s)

/**
 * Sonara's icon glyphs on a 24 unit grid. `filled` fills the shape where that makes sense
 * (active tab, liked heart, bookmarked, etc.).
 */
@Composable
fun SonaraGlyph(
    kind: String,
    tint: Color,
    size: Dp = 24.dp,
    filled: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val sw = (this.size.minDimension * 0.085f).coerceAtLeast(1.3f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val softEdge = Stroke(width = sw * 1.15f, join = StrokeJoin.Round)

        fun o(x: Float, y: Float) = Offset(x * s, y * s)
        fun seg(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, o(x1, y1), o(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
        fun solid(path: Path) {
            drawPath(path, tint, style = Fill)
            drawPath(path, tint, style = softEdge)
        }

        when (kind) {
            "home" -> {
                val body = Path().apply {
                    mv(s, 4.5f, 10.5f); ln(s, 12f, 4f); ln(s, 19.5f, 10.5f); ln(s, 19.5f, 19.5f)
                    ln(s, 14.5f, 19.5f); ln(s, 14.5f, 14f); ln(s, 9.5f, 14f); ln(s, 9.5f, 19.5f)
                    ln(s, 4.5f, 19.5f); close()
                }
                if (filled) solid(body) else drawPath(body, tint, style = stroke)
            }
            "search" -> {
                drawCircle(tint, radius = 6.2f * s, center = o(10.5f, 10.5f), style = stroke)
                seg(15.2f, 15.2f, 20f, 20f)
            }
            "library" -> {
                val style = if (filled) Fill else stroke
                drawRoundRect(tint, o(4f, 4.5f), Size(3.8f * s, 15f * s), CornerRadius(1.3f * s), style)
                drawRoundRect(tint, o(9.8f, 4.5f), Size(3.8f * s, 15f * s), CornerRadius(1.3f * s), style)
                seg(16.4f, 6.2f, 20.2f, 18.6f)
            }
            "playlist" -> {
                seg(4f, 7f, 15f, 7f)
                seg(4f, 12f, 15f, 12f)
                seg(4f, 17f, 10f, 17f)
                drawCircle(tint, radius = 2.3f * s, center = o(16.8f, 17f), style = Fill)
                seg(19.1f, 17f, 19.1f, 8f)
            }
            "settings" -> {
                val knobStyle = if (filled) Fill else stroke
                fun knob(y: Float, cx: Float) {
                    seg(4f, y, cx - 3f, y)
                    seg(cx + 3f, y, 20f, y)
                    drawCircle(tint, radius = 2.3f * s, center = o(cx, y), style = knobStyle)
                }
                knob(6.5f, 15f)
                knob(12f, 8.5f)
                knob(17.5f, 14f)
            }
            "heart" -> {
                val path = Path().apply {
                    mv(s, 12f, 20.2f)
                    cb(s, 5f, 15.2f, 3f, 11.6f, 3f, 8.8f)
                    cb(s, 3f, 6.2f, 5f, 4.4f, 7.4f, 4.4f)
                    cb(s, 9.2f, 4.4f, 10.9f, 5.3f, 12f, 7f)
                    cb(s, 13.1f, 5.3f, 14.8f, 4.4f, 16.6f, 4.4f)
                    cb(s, 19f, 4.4f, 21f, 6.2f, 21f, 8.8f)
                    cb(s, 21f, 11.6f, 19f, 15.2f, 12f, 20.2f)
                    close()
                }
                if (filled) drawPath(path, tint, style = Fill) else drawPath(path, tint, style = stroke)
            }
            "download" -> {
                seg(12f, 4f, 12f, 15f)
                val arrow = Path().apply { mv(s, 7.5f, 10.8f); ln(s, 12f, 15.3f); ln(s, 16.5f, 10.8f) }
                drawPath(arrow, tint, style = stroke)
                seg(5f, 19.5f, 19f, 19.5f)
            }
            "info" -> {
                drawCircle(tint, radius = 9f * s, center = o(12f, 12f), style = stroke)
                drawCircle(tint, radius = 1.05f * s, center = o(12f, 7.1f), style = Fill)
                seg(12f, 10.2f, 12f, 17.1f)
            }
            "check" -> {
                val tick = Path().apply { mv(s, 5f, 12.8f); ln(s, 10f, 17.6f); ln(s, 19f, 7.6f) }
                drawPath(tick, tint, style = stroke)
            }
            "menu" -> {
                seg(4f, 6.5f, 20f, 6.5f)
                seg(4f, 12f, 20f, 12f)
                seg(4f, 17.5f, 20f, 17.5f)
            }            "more" -> {
                drawCircle(tint, 1.8f * s, o(12f, 5.5f))
                drawCircle(tint, 1.8f * s, o(12f, 12f))
                drawCircle(tint, 1.8f * s, o(12f, 18.5f))
            }
            "bookmark" -> {
                val path = Path().apply {
                    mv(s, 7f, 3.5f); ln(s, 17f, 3.5f); ln(s, 17f, 20.5f); ln(s, 12f, 16.8f)
                    ln(s, 7f, 20.5f); close()
                }
                if (filled) solid(path) else drawPath(path, tint, style = stroke)
            }
            "queue" -> {
                seg(4f, 7f, 14f, 7f)
                seg(4f, 12f, 14f, 12f)
                seg(4f, 17f, 10f, 17f)
                solid(Path().apply { mv(s, 16.8f, 12.4f); ln(s, 20.6f, 15.2f); ln(s, 16.8f, 18f); close() })
            }
            "lyrics" -> {
                drawRoundRect(tint, o(3.5f, 4.5f), Size(17f * s, 12f * s), CornerRadius(3.5f * s), stroke)
                val tail = Path().apply { mv(s, 8.5f, 16.5f); ln(s, 8.5f, 20.5f); ln(s, 12.8f, 16.5f) }
                drawPath(tail, tint, style = stroke)
                seg(7.5f, 9f, 16.5f, 9f)
                seg(7.5f, 12.2f, 13f, 12.2f)
            }
            "sound" -> {
                seg(5.5f, 9f, 5.5f, 15f)
                seg(10f, 4.5f, 10f, 19.5f)
                seg(14.5f, 7.5f, 14.5f, 16.5f)
                seg(19f, 10f, 19f, 14f)
            }
            "related" -> {
                val star = Path().apply {
                    mv(s, 12f, 3f); ln(s, 14.2f, 9.8f); ln(s, 21f, 12f); ln(s, 14.2f, 14.2f)
                    ln(s, 12f, 21f); ln(s, 9.8f, 14.2f); ln(s, 3f, 12f); ln(s, 9.8f, 9.8f); close()
                }
                if (filled) solid(star) else drawPath(star, tint, style = stroke)
            }
            "close" -> {
                seg(6f, 6f, 18f, 18f)
                seg(18f, 6f, 6f, 18f)
            }
            "back" -> {
                drawPath(Path().apply { mv(s, 14.5f, 5.5f); ln(s, 8f, 12f); ln(s, 14.5f, 18.5f) }, tint, style = stroke)
            }
            "chevron_right" -> {
                drawPath(Path().apply { mv(s, 9.5f, 5.5f); ln(s, 16f, 12f); ln(s, 9.5f, 18.5f) }, tint, style = stroke)
            }
            "chevron_down" -> {
                drawPath(Path().apply { mv(s, 5.5f, 9f); ln(s, 12f, 15.5f); ln(s, 18.5f, 9f) }, tint, style = stroke)
            }
            "plus" -> {
                seg(12f, 5f, 12f, 19f)
                seg(5f, 12f, 19f, 12f)
            }
            "music" -> {
                drawCircle(tint, 3f * s, o(8f, 17.5f))
                seg(11f, 17.5f, 11f, 5.5f)
                solid(Path().apply { mv(s, 11f, 5.5f); ln(s, 19f, 8f); ln(s, 19f, 11.5f); ln(s, 11f, 9f); close() })
            }
            "play" -> {
                solid(Path().apply { mv(s, 8f, 4.8f); ln(s, 19.2f, 12f); ln(s, 8f, 19.2f); close() })
            }
            "pause" -> {
                drawRoundRect(tint, o(6.5f, 5f), Size(3.8f * s, 14f * s), CornerRadius(1.4f * s))
                drawRoundRect(tint, o(13.7f, 5f), Size(3.8f * s, 14f * s), CornerRadius(1.4f * s))
            }
            "previous" -> {
                drawRoundRect(tint, o(5f, 5.5f), Size(2.4f * s, 13f * s), CornerRadius(1.2f * s))
                solid(Path().apply { mv(s, 19f, 5.5f); ln(s, 9.5f, 12f); ln(s, 19f, 18.5f); close() })
            }
            "next" -> {
                drawRoundRect(tint, o(16.6f, 5.5f), Size(2.4f * s, 13f * s), CornerRadius(1.2f * s))
                solid(Path().apply { mv(s, 5f, 5.5f); ln(s, 14.5f, 12f); ln(s, 5f, 18.5f); close() })
            }
            "shuffle" -> {
                drawPath(Path().apply {
                    mv(s, 3f, 6.5f); ln(s, 7.5f, 6.5f); ln(s, 15.5f, 17.5f); ln(s, 19.5f, 17.5f)
                    mv(s, 3f, 17.5f); ln(s, 7.5f, 17.5f); ln(s, 15.5f, 6.5f); ln(s, 19.5f, 6.5f)
                    mv(s, 17f, 3.9f); ln(s, 19.8f, 6.5f); ln(s, 17f, 9.1f)
                    mv(s, 17f, 14.9f); ln(s, 19.8f, 17.5f); ln(s, 17f, 20.1f)
                }, tint, style = stroke)
            }
            "repeat" -> {
                drawPath(Path().apply {
                    mv(s, 3f, 8.5f); ln(s, 18.5f, 8.5f)
                    mv(s, 15.2f, 5.2f); ln(s, 18.8f, 8.5f); ln(s, 15.2f, 11.8f)
                    mv(s, 21f, 15.5f); ln(s, 5.5f, 15.5f)
                    mv(s, 8.8f, 12.2f); ln(s, 5.2f, 15.5f); ln(s, 8.8f, 18.8f)
                }, tint, style = stroke)
            }
        }
    }
}
