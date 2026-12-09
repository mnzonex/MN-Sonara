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
    primary = Color(0xFFD5C2FF),
    onPrimary = Color(0xFF21163A),
    primaryContainer = Color(0xFF3A2B59),
    onPrimaryContainer = Color(0xFFF1E9FF),
    secondary = Color(0xFFFFA8D2),
    onSecondary = Color(0xFF35162A),
    secondaryContainer = Color(0xFF542B45),
    onSecondaryContainer = Color(0xFFFFE4F2),
    tertiary = Color(0xFF8BE6F3),
    onTertiary = Color(0xFF0D2830),
    tertiaryContainer = Color(0xFF193E49),
    onTertiaryContainer = Color(0xFFD9F9FF),
    background = Color(0xFF080713),
    surface = Color(0xFF171426),
    surfaceVariant = Color(0xFF242039),
    onBackground = Color(0xFFF7F3FF),
    onSurface = Color(0xFFF7F3FF),
    onSurfaceVariant = Color(0xFFBEB8D0),
    outline = Color(0xFF56506D),
    outlineVariant = Color(0xFF383149),
    error = Color(0xFFFF8B9B),
    scrim = Color(0xCC050410)
)

private val SonaraLightColors = lightColorScheme(
    primary = Color(0xFF7054BD),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E0FF),
    onPrimaryContainer = Color(0xFF251747),
    secondary = Color(0xFFB64F8A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDEC),
    onSecondaryContainer = Color(0xFF45132F),
    tertiary = Color(0xFF187E98),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFF4FA),
    onTertiaryContainer = Color(0xFF0B3440),
    background = Color(0xFFF6F4FB),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFECE8F4),
    onBackground = Color(0xFF171326),
    onSurface = Color(0xFF171326),
    onSurfaceVariant = Color(0xFF625D72),
    outline = Color(0xFFB8AFCB),
    outlineVariant = Color(0xFFDDD7E8),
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
