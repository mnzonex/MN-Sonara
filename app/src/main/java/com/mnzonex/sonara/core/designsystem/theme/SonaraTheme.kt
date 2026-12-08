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
    primary = Color(0xFFC5B5FF),
    onPrimary = Color(0xFF171321),
    primaryContainer = Color(0xFF29233B),
    onPrimaryContainer = Color(0xFFEAE3FF),
    secondary = Color(0xFFFFB39F),
    onSecondary = Color(0xFF24130F),
    secondaryContainer = Color(0xFF3A2521),
    onSecondaryContainer = Color(0xFFFFE2D9),
    tertiary = Color(0xFF91D8CD),
    onTertiary = Color(0xFF10201E),
    tertiaryContainer = Color(0xFF1C3430),
    onTertiaryContainer = Color(0xFFD2F4EE),
    background = Color(0xFF09090B),
    surface = Color(0xFF151518),
    surfaceVariant = Color(0xFF202024),
    onBackground = Color(0xFFF6F5F7),
    onSurface = Color(0xFFF6F5F7),
    onSurfaceVariant = Color(0xFFA2A0A9),
    outline = Color(0xFF39383F),
    outlineVariant = Color(0xFF29282E),
    error = Color(0xFFFF8B91),
    scrim = Color(0xCC000000)
)

private val SonaraLightColors = lightColorScheme(
    primary = Color(0xFF6956B8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAE4FF),
    onPrimaryContainer = Color(0xFF251B45),
    secondary = Color(0xFFB85D48),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE1D9),
    onSecondaryContainer = Color(0xFF421D15),
    tertiary = Color(0xFF2C8277),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD0F2EC),
    onTertiaryContainer = Color(0xFF0C3933),
    background = Color(0xFFF7F7F8),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEDEDF0),
    onBackground = Color(0xFF17171B),
    onSurface = Color(0xFF17171B),
    onSurfaceVariant = Color(0xFF66656F),
    outline = Color(0xFFD7D6DC),
    outlineVariant = Color(0xFFE5E4E9),
    error = Color(0xFFB3263B)
)

private val SonaraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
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
