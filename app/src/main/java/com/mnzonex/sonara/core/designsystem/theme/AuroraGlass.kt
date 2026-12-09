package com.mnzonex.sonara.core.designsystem.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A restrained aurora background and lightweight frosted surfaces.
 * No live backdrop blur is used on list rows, keeping scrolling inexpensive.
 */
@Composable
fun AuroraBackdrop(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .drawWithCache {
                val violet = scheme.primary.copy(alpha = 0.13f)
                val rose = scheme.secondary.copy(alpha = 0.085f)
                val cyan = scheme.tertiary.copy(alpha = 0.065f)
                val backgroundBrush = Brush.linearGradient(
                    listOf(scheme.background, scheme.surface.copy(alpha = 0.36f), scheme.background),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                val violetRadius = size.maxDimension * 0.72f
                val violetCenter = Offset(size.width * 0.10f, size.height * 0.08f)
                val violetBrush = Brush.radialGradient(
                    listOf(violet, Color.Transparent),
                    center = violetCenter,
                    radius = violetRadius
                )
                val roseRadius = size.maxDimension * 0.58f
                val roseCenter = Offset(size.width * 0.96f, size.height * 0.43f)
                val roseBrush = Brush.radialGradient(
                    listOf(rose, Color.Transparent),
                    center = roseCenter,
                    radius = roseRadius
                )
                val cyanRadius = size.maxDimension * 0.55f
                val cyanCenter = Offset(size.width * 0.42f, size.height * 1.02f)
                val cyanBrush = Brush.radialGradient(
                    listOf(cyan, Color.Transparent),
                    center = cyanCenter,
                    radius = cyanRadius
                )

                onDrawWithContent {
                    drawContent()
                    drawRect(backgroundBrush)
                    drawCircle(violetBrush, radius = violetRadius, center = violetCenter)
                    drawCircle(roseBrush, radius = roseRadius, center = roseCenter)
                    drawCircle(cyanBrush, radius = cyanRadius, center = cyanCenter)
                }
            }
    )
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tint: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.primary,
    borderAlpha: Float = 0.20f,
    elevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = borderColor.copy(alpha = 0.12f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        tint.copy(alpha = 0.88f),
                        scheme.surfaceVariant.copy(alpha = 0.72f),
                        tint.copy(alpha = 0.82f)
                    )
                )
            )
            .drawWithCache {
                val sheenEndY = size.height * 0.58f
                val sheenBrush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.105f),
                    0.46f to Color.White.copy(alpha = 0.025f),
                    1f to Color.Transparent,
                    startY = 0f,
                    endY = sheenEndY
                )
                val sheenSize = Size(size.width, sheenEndY)
                val sheenCornerRadius = CornerRadius(size.minDimension * 0.09f)

                onDrawWithContent {
                    drawContent()
                    drawRoundRect(
                        brush = sheenBrush,
                        size = sheenSize,
                        cornerRadius = sheenCornerRadius
                    )
                }
            }
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.23f),
                        borderColor.copy(alpha = borderAlpha.coerceIn(0f, 1f)),
                        Color.White.copy(alpha = 0.055f)
                    )
                ),
                shape
            ),
        content = content
    )
}

@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    size: Dp = 46.dp,
    iconSize: Dp = 21.dp
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.19f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.70f),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f)
        ),
        shadowElevation = if (selected) 3.dp else 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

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
    Surface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.19f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.70f),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f)
        ),
        shadowElevation = if (selected) 3.dp else 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painterResource(iconRes),
                contentDescription = contentDescription,
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)
        ),
        shadowElevation = 0.dp
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 15.dp,
                vertical = if (compact) 7.dp else 9.dp
            ),
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = if (compact) 11.sp else 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun GlassSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: String? = null
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.35).sp
            )
            subtitle?.takeIf(String::isNotBlank)?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }
        trailing?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun Modifier.auroraGlass(
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    borderAlpha: Float = 0.22f
): Modifier = this
    .clip(shape)
    .background(
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.76f)
            )
        )
    )
    .border(
        1.dp,
        MaterialTheme.colorScheme.primary.copy(alpha = borderAlpha.coerceIn(0f, 1f)),
        shape
    )
