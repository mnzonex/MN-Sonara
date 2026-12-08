package com.mnzonex.sonara.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SonaraDarkColors = darkColorScheme(
    primary = Color(0xFFD3B4FF),
    onPrimary = Color(0xFF1C1230),
    primaryContainer = Color(0xFF382455),
    onPrimaryContainer = Color(0xFFF0E4FF),
    secondary = Color(0xFFFFA9D7),
    onSecondary = Color(0xFF321329),
    secondaryContainer = Color(0xFF512744),
    onSecondaryContainer = Color(0xFFFFE0F1),
    tertiary = Color(0xFF83E2F4),
    onTertiary = Color(0xFF08232B),
    tertiaryContainer = Color(0xFF173B48),
    onTertiaryContainer = Color(0xFFD5F7FF),
    background = Color(0xFF080B1B),
    surface = Color(0xE611162B),
    surfaceVariant = Color(0xD91B2340),
    onBackground = Color(0xFFF5F2FF),
    onSurface = Color(0xFFF5F2FF),
    onSurfaceVariant = Color(0xFFC0BED8),
    outline = Color(0xFF4B4A6C),
    outlineVariant = Color(0xFF303653),
    error = Color(0xFFFF8B9B),
    scrim = Color(0xCC050714)
)

private val SonaraLightColors = lightColorScheme(
    primary = Color(0xFF7654C8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9DFFF),
    onPrimaryContainer = Color(0xFF2A174F),
    secondary = Color(0xFFB94D8E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD8EC),
    onSecondaryContainer = Color(0xFF41132E),
    tertiary = Color(0xFF167E99),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC9F2FA),
    onTertiaryContainer = Color(0xFF073441),
    background = Color(0xFFF5F2FC),
    surface = Color(0xE6FCFAFF),
    surfaceVariant = Color(0xD9EAE5F5),
    onBackground = Color(0xFF171427),
    onSurface = Color(0xFF171427),
    onSurfaceVariant = Color(0xFF5E5870),
    outline = Color(0xFFB6AACD),
    outlineVariant = Color(0xFFD7CDE6),
    error = Color(0xFFB32645)
)

private val SonaraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun SonaraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) SonaraDarkColors else SonaraLightColors,
        shapes = SonaraShapes,
        content = content
    )
}
