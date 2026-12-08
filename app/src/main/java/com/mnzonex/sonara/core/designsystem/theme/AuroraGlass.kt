package com.mnzonex.sonara.core.designsystem.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A low-cost glass surface. It uses layered translucent gradients and edge highlights
 * instead of real-time backdrop blur, keeping scroll and composition work predictable.
 */
@Composable
fun AuroraBackdrop(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .drawWithCache {
                // Cache the size-dependent brushes. Tab/player redraws no longer rebuild
                // three radial gradients every time an animated child invalidates the layer.
                val night = scheme.background.red < 0.2f
                val violet = (if (night) Color(0xFF8861E8) else Color(0xFF9C7BEA))
                    .copy(alpha = if (night) 0.19f else 0.12f)
                val pink = (if (night) Color(0xFFE05DAF) else Color(0xFFF29BCB))
                    .copy(alpha = if (night) 0.12f else 0.10f)
                val cyan = (if (night) Color(0xFF46C7D8) else Color(0xFF66C7D8))
                    .copy(alpha = if (night) 0.10f else 0.09f)
                val violetCenter = Offset(size.width * 0.08f, size.height * 0.06f)
                val violetRadius = size.maxDimension * 0.70f
                val pinkCenter = Offset(size.width * 0.98f, size.height * 0.40f)
                val pinkRadius = size.maxDimension * 0.54f
                val cyanCenter = Offset(size.width * 0.42f, size.height * 1.02f)
                val cyanRadius = size.maxDimension * 0.58f
                val baseBrush = Brush.linearGradient(
                    listOf(scheme.background, scheme.surface, scheme.background),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                val violetBrush = Brush.radialGradient(
                    listOf(violet, Color.Transparent), violetCenter, violetRadius
                )
                val pinkBrush = Brush.radialGradient(
                    listOf(pink, Color.Transparent), pinkCenter, pinkRadius
                )
                val cyanBrush = Brush.radialGradient(
                    listOf(cyan, Color.Transparent), cyanCenter, cyanRadius
                )
                onDrawBehind {
                    drawRect(baseBrush)
                    drawCircle(violetBrush, violetRadius, violetCenter)
                    drawCircle(pinkBrush, pinkRadius, pinkCenter)
                    drawCircle(cyanBrush, cyanRadius, cyanCenter)
                }
            }
    )
}
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    tint: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.primary,
    borderAlpha: Float = 0.18f,
    elevation: Dp = 10.dp,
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
                        scheme.surfaceVariant.copy(alpha = 0.66f),
                        tint.copy(alpha = 0.78f)
                    )
                )
            )
            .drawWithCache {
                val sheen = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.105f),
                    0.42f to Color.White.copy(alpha = 0.018f),
                    1f to Color.Transparent,
                    startY = 0f,
                    endY = size.height * 0.48f
                )
                onDrawWithContent {
                    drawContent()
                    drawRoundRect(
                        brush = sheen,
                        size = Size(size.width, size.height * 0.48f),
                        cornerRadius = CornerRadius(size.minDimension * 0.10f)
                    )
                }
            }
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.25f),
                        borderColor.copy(alpha = borderAlpha),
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
    size: Dp = 48.dp,
    iconSize: Dp = 22.dp
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        color = if (selected) scheme.primary.copy(alpha = 0.22f)
        else scheme.surface.copy(alpha = 0.54f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) scheme.primary.copy(alpha = 0.52f)
            else Color.White.copy(alpha = 0.15f)
        ),
        shadowElevation = 7.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) scheme.primary else scheme.onSurface.copy(alpha = 0.92f),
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
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (selected) scheme.primary.copy(alpha = 0.22f)
        else scheme.surface.copy(alpha = 0.42f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) scheme.primary.copy(alpha = 0.48f)
            else Color.White.copy(alpha = 0.10f)
        )
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = if (compact) 13.dp else 16.dp,
                vertical = if (compact) 8.dp else 10.dp
            ),
            color = if (selected) scheme.primary else scheme.onSurface.copy(alpha = 0.80f),
            fontSize = if (compact) 10.sp else 12.sp,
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
    androidx.compose.foundation.layout.Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.25).sp
            )
            subtitle?.takeIf(String::isNotBlank)?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.54f),
                    fontSize = 11.sp
                )
            }
        }
        trailing?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/** Kept as a small modifier for existing list rows that should share the glass language. */
@Composable
fun Modifier.auroraGlass(
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    borderAlpha: Float = 0.18f
): Modifier = this
    .clip(shape)
    .background(
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.045f),
                MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)
            )
        )
    )
    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = borderAlpha), shape)
