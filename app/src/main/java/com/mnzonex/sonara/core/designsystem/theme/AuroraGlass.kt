package com.mnzonex.sonara.core.designsystem.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ------------------------------------------------------------------------------------------
 * Backdrop
 * ---------------------------------------------------------------------------------------- */

/**
 * Static aurora wash: three soft colour glows over the ink background. It is drawn once
 * (no animation, no blur) so it stays cheap on entry-level phones while still giving every
 * screen depth and colour behind the glass surfaces.
 */
@Composable
fun AuroraBackdrop(modifier: Modifier = Modifier) {
    val dark = LocalSonaraDark.current
    val base = MaterialTheme.colorScheme.background
    Box(
        modifier
            .fillMaxSize()
            .background(base)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val strong = if (dark) 0.34f else 0.20f
                val mid = if (dark) 0.20f else 0.14f
                val soft = if (dark) 0.15f else 0.12f
                val violet = Brush.radialGradient(
                    colors = listOf(SonaraPalette.Violet.copy(alpha = strong), Color.Transparent),
                    center = Offset(w * 0.05f, h * 0.0f),
                    radius = w * 1.15f
                )
                val fuchsia = Brush.radialGradient(
                    colors = listOf(SonaraPalette.Fuchsia.copy(alpha = mid), Color.Transparent),
                    center = Offset(w * 1.0f, h * 0.36f),
                    radius = w * 0.95f
                )
                val cyan = Brush.radialGradient(
                    colors = listOf(SonaraPalette.Cyan.copy(alpha = soft), Color.Transparent),
                    center = Offset(w * 0.0f, h * 1.0f),
                    radius = w * 1.0f
                )
                onDrawBehind {
                    drawRect(violet)
                    drawRect(fuchsia)
                    drawRect(cyan)
                }
            }
    )
}

/* ------------------------------------------------------------------------------------------
 * Glass surfaces
 * ---------------------------------------------------------------------------------------- */

@Composable
private fun glassFill(tint: Color): Color {
    if (tint != Color.Unspecified) return tint
    return if (LocalSonaraDark.current) Color.White.copy(alpha = 0.07f)
    else Color.White.copy(alpha = 0.74f)
}

@Composable
private fun rememberGlassSurfaceBrush(tint: Color): Brush {
    val dark = LocalSonaraDark.current
    val fill = glassFill(tint)
    return remember(dark, fill) {
        // Composite the translucent fill and diagonal white sheen into one brush.
        // This preserves the same layered glass colours with one background draw pass.
        val sheenStart = Color.White.copy(alpha = if (dark) 0.10f else 0.55f)
        val sheenEnd = Color.White.copy(alpha = if (dark) 0.015f else 0.05f)
        Brush.linearGradient(
            listOf(
                sheenStart.compositeOver(fill),
                sheenEnd.compositeOver(fill)
            )
        )
    }
}

@Composable
private fun rememberGlassEdge(borderColor: Color, borderAlpha: Float): Brush {
    val dark = LocalSonaraDark.current
    val outline = MaterialTheme.colorScheme.outline
    val multiplier = 0.6f + 0.4f * borderAlpha.coerceIn(0f, 1f)
    return remember(dark, borderColor, borderAlpha, outline) {
        if (borderColor != Color.Unspecified) {
            Brush.linearGradient(
                listOf(
                    borderColor.copy(alpha = borderColor.alpha * multiplier),
                    borderColor.copy(alpha = borderColor.alpha * multiplier * 0.35f)
                )
            )
        } else if (dark) {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.30f * multiplier),
                    Color.White.copy(alpha = 0.04f)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    outline.copy(alpha = 0.55f)
                )
            )
        }
    }
}

/**
 * Frosted-glass card. Translucent fill, a diagonal sheen and a gradient hairline edge.
 * `elevation` is accepted for source compatibility; the glass look is flat on purpose so it
 * never needs an expensive blur or shadow pass.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(SonaraDimens.CardRadius),
    tint: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
    borderAlpha: Float = 1f,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val surfaceBrush = rememberGlassSurfaceBrush(tint)
    val edge = rememberGlassEdge(borderColor, borderAlpha)
    Box(
        modifier = modifier
            .clip(shape)
            .background(surfaceBrush)
            .border(1.dp, edge, shape),
        content = content
    )
}

@Composable
fun Modifier.auroraGlass(
    shape: RoundedCornerShape = RoundedCornerShape(SonaraDimens.TileRadius),
    borderAlpha: Float = 1f
): Modifier {
    val surfaceBrush = rememberGlassSurfaceBrush(Color.Unspecified)
    val edge = rememberGlassEdge(Color.Unspecified, borderAlpha)
    return this
        .clip(shape)
        .background(surfaceBrush)
        .border(1.dp, edge, shape)
}

/* ------------------------------------------------------------------------------------------
 * Buttons, chips, titles, inputs
 * ---------------------------------------------------------------------------------------- */

@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    size: Dp = 46.dp,
    iconSize: Dp = 22.dp
) {
    val fill = glassFill(Color.Unspecified)
    val edge = rememberGlassEdge(Color.Unspecified, 1f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(if (selected) Modifier.background(SonaraGradients.Brand) else Modifier.background(fill))
            .border(1.dp, edge, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** Same glass circle as [GlassIconButton] but with Sonara's own drawn glyph set. */
@Composable
fun GlassGlyphButton(
    onClick: () -> Unit,
    glyph: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    size: Dp = 46.dp,
    glyphSize: Dp = 22.dp,
    tint: Color = Color.Unspecified,
    filled: Boolean = false
) {
    val fill = glassFill(Color.Unspecified)
    val edge = rememberGlassEdge(Color.Unspecified, 1f)
    val resolvedTint = when {
        selected -> Color.White
        tint != Color.Unspecified -> tint
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(if (selected) Modifier.background(SonaraGradients.Brand) else Modifier.background(fill))
            .border(1.dp, edge, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        SonaraGlyph(kind = glyph, tint = resolvedTint, size = glyphSize, filled = filled)
    }
}

/** Solid brand-gradient circle used for play / pause everywhere. */
@Composable
fun GradientCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    brush: Brush = SonaraGradients.Brand,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(brush)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    accent: Brush? = null
) {
    val shape = RoundedCornerShape(50)
    val fill = glassFill(Color.Unspecified)
    val edge = rememberGlassEdge(Color.Unspecified, 1f)
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (selected) Modifier.background(accent ?: SonaraGradients.Brand)
                else Modifier.background(fill).border(1.dp, edge, shape)
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (compact) 14.dp else 18.dp,
                vertical = if (compact) 8.dp else 11.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!selected && accent != null) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = label,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                fontSize = if (compact) 12.sp else 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun GlassSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                maxLines = 1
            )
            subtitle?.takeIf(String::isNotBlank)?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
        trailing?.let {
            Text(
                it,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .then(if (onTrailingClick != null) Modifier.clickable(onClick = onTrailingClick) else Modifier)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Rounded glass search input used by Home, Library and Search. */
@Composable
fun SonaraSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val colors = MaterialTheme.colorScheme
    GlassPanel(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            textStyle = TextStyle(
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            ),
            cursorBrush = SolidColor(colors.primary),
            modifier = fieldModifier.fillMaxWidth(),
            decorationBox = { inner ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SonaraGlyph("search", colors.onSurfaceVariant, 20.dp)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                placeholder,
                                color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                                fontSize = 15.sp,
                                maxLines = 1
                            )
                        }
                        inner()
                    }
                    if (value.isNotEmpty()) {
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable { onValueChange("") },
                            contentAlignment = Alignment.Center
                        ) {
                            SonaraGlyph("close", colors.onSurfaceVariant, 16.dp)
                        }
                    }
                }
            }
        )
    }
}

/* ------------------------------------------------------------------------------------------
 * Icon set (drawn, so the app does not depend on the extended Material icon pack)
 * ---------------------------------------------------------------------------------------- */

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
            "check" -> {
                val tick = Path().apply { mv(s, 5f, 12.8f); ln(s, 10f, 17.6f); ln(s, 19f, 7.6f) }
                drawPath(tick, tint, style = stroke)
            }
            "more" -> {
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


// Compatibility wrapper used by existing feature screens while the reference glyph set is
// adopted. The button shares the same glass surface and selected gradient as the new controls.
@Composable
fun GlassResourceIconButton(
    onClick: () -> Unit,
    iconRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    size: Dp = 46.dp,
    iconSize: Dp = 21.dp
) {
    val fill = glassFill(Color.Unspecified)
    val edge = rememberGlassEdge(Color.Unspecified, 1f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(if (selected) Modifier.background(SonaraGradients.Brand) else Modifier.background(fill))
            .border(1.dp, edge, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize)
        )
    }
}
