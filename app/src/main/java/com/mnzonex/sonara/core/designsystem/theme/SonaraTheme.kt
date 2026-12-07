package com.mnzonex.sonara.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SonaraColors = darkColorScheme(
    primary = Color(0xFFD8C8F2),
    onPrimary = Color(0xFF241D31),
    secondary = Color(0xFFB7A8D0),
    background = Color(0xFF101014),
    surface = Color(0xFF18181E),
    onBackground = Color(0xFFF2EFF7),
    onSurface = Color(0xFFF2EFF7)
)

@Composable
fun SonaraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SonaraColors,
        content = content
    )
}
