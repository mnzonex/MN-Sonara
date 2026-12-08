package com.mnzonex.sonara.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SonaraDarkColors = darkColorScheme(
    primary = Color(0xFFD8C8F2),
    onPrimary = Color(0xFF241D31),
    secondary = Color(0xFFB7A8D0),
    background = Color(0xFF101014),
    surface = Color(0xFF18181E),
    surfaceVariant = Color(0xFF302E35),
    onBackground = Color(0xFFF2EFF7),
    onSurface = Color(0xFFF2EFF7)
)

private val SonaraLightColors = lightColorScheme(
    primary = Color(0xFF554273),
    onPrimary = Color.White,
    secondary = Color(0xFF65547D),
    background = Color(0xFFFAF9FC),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFECE8F2),
    onBackground = Color(0xFF17151B),
    onSurface = Color(0xFF17151B)
)

@Composable
fun SonaraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) SonaraDarkColors else SonaraLightColors,
        content = content
    )
}
