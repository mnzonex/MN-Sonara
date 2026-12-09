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
    primary = Color(0xFFBDEBD8),
    onPrimary = Color(0xFF10271F),
    primaryContainer = Color(0xFF244B3E),
    onPrimaryContainer = Color(0xFFE2F8ED),
    secondary = Color(0xFFD6B8FF),
    onSecondary = Color(0xFF2D1E43),
    secondaryContainer = Color(0xFF41315A),
    onSecondaryContainer = Color(0xFFF0E4FF),
    tertiary = Color(0xFF8DDCE9),
    onTertiary = Color(0xFF10282D),
    tertiaryContainer = Color(0xFF1D4149),
    onTertiaryContainer = Color(0xFFDDF8FC),
    background = Color(0xFF090D11),
    surface = Color(0xFF131A20),
    surfaceVariant = Color(0xFF1D2830),
    onBackground = Color(0xFFF4F7F8),
    onSurface = Color(0xFFF4F7F8),
    onSurfaceVariant = Color(0xFFADBBC0),
    outline = Color(0xFF526168),
    outlineVariant = Color(0xFF2D3A41),
    error = Color(0xFFFF8D98),
    scrim = Color(0xD9070B0F)
)

private val SonaraLightColors = lightColorScheme(
    primary = Color(0xFF326B59),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EFE3),
    onPrimaryContainer = Color(0xFF12372B),
    secondary = Color(0xFF7259A5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8DFF8),
    onSecondaryContainer = Color(0xFF30214D),
    tertiary = Color(0xFF247D8A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD0EFF2),
    onTertiaryContainer = Color(0xFF0C3940),
    background = Color(0xFFF4F7F5),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE8EFEB),
    onBackground = Color(0xFF151E1A),
    onSurface = Color(0xFF151E1A),
    onSurfaceVariant = Color(0xFF5E6D66),
    outline = Color(0xFF9DADA5),
    outlineVariant = Color(0xFFD6E0DA),
    error = Color(0xFFB32645)
)

private val SonaraShapes = Shapes(
    extraSmall = RoundedCornerShape(7.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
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
