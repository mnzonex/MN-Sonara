package com.mnzonex.sonara.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Sonara "Neon Aurora" visual identity.
 * Deep ink backgrounds, a violet -> fuchsia brand gradient, and cool cyan / warm coral accents.
 */
object SonaraPalette {
    val Violet = Color(0xFF8B5CF6)
    val Indigo = Color(0xFF6366F1)
    val Fuchsia = Color(0xFFEC4899)
    val Coral = Color(0xFFFF7A59)
    val Amber = Color(0xFFFBBF24)
    val Cyan = Color(0xFF22D3EE)
    val Mint = Color(0xFF34D399)
}

object SonaraGradients {
    /** Signature gradient for primary actions: play buttons, selected tabs, hero accents. */
    val Brand: Brush = Brush.linearGradient(
        listOf(SonaraPalette.Violet, SonaraPalette.Fuchsia)
    )

    /** Warmer variant used for highlights and the liked-songs tile. */
    val Sunset: Brush = Brush.linearGradient(
        listOf(SonaraPalette.Fuchsia, SonaraPalette.Coral)
    )

    val Ocean: Brush = Brush.linearGradient(
        listOf(SonaraPalette.Indigo, SonaraPalette.Cyan)
    )

    val Mint: Brush = Brush.linearGradient(
        listOf(SonaraPalette.Cyan, SonaraPalette.Mint)
    )

    val Amber: Brush = Brush.linearGradient(
        listOf(SonaraPalette.Coral, SonaraPalette.Amber)
    )

    /** Rotating accents so lists of moods / tiles each get their own colour. */
    val Accents: List<Brush> = listOf(Brand, Sunset, Ocean, Mint, Amber)
}

/** Shared layout rhythm so every screen uses the same margins and radii. */
object SonaraDimens {
    val ScreenPadding = 20.dp
    val SectionSpacing = 26.dp
    val CardRadius = 24.dp
    val TileRadius = 20.dp
    val ArtworkRadius = 18.dp
    val DockRadius = 30.dp
}

val LocalSonaraDark = staticCompositionLocalOf { true }

private val SonaraDarkColors = darkColorScheme(
    primary = Color(0xFFB794FF),
    onPrimary = Color(0xFF1B0A36),
    primaryContainer = Color(0xFF33225E),
    onPrimaryContainer = Color(0xFFEDE3FF),
    secondary = Color(0xFFFF7EB6),
    onSecondary = Color(0xFF3A0E25),
    secondaryContainer = Color(0xFF4E1B38),
    onSecondaryContainer = Color(0xFFFFDCEB),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF05302B),
    tertiaryContainer = Color(0xFF0F3B37),
    onTertiaryContainer = Color(0xFFC9FBF1),
    background = Color(0xFF07060E),
    surface = Color(0xFF13112A),
    surfaceVariant = Color(0xFF1E1B38),
    onBackground = Color(0xFFF7F5FF),
    onSurface = Color(0xFFF7F5FF),
    onSurfaceVariant = Color(0xFFABA6C8),
    outline = Color(0xFF433E6E),
    outlineVariant = Color(0xFF2B2750),
    error = Color(0xFFFF8B9B),
    scrim = Color(0xCC000000)
)

private val SonaraLightColors = lightColorScheme(
    primary = Color(0xFF6D43E0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBE2FF),
    onPrimaryContainer = Color(0xFF26144F),
    secondary = Color(0xFFD1337F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCEB),
    onSecondaryContainer = Color(0xFF45102B),
    tertiary = Color(0xFF0F8F7F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCDF6EE),
    onTertiaryContainer = Color(0xFF05302B),
    background = Color(0xFFF6F3FF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEBE6FA),
    onBackground = Color(0xFF17132B),
    onSurface = Color(0xFF17132B),
    onSurfaceVariant = Color(0xFF665F86),
    outline = Color(0xFFCFC8EA),
    outlineVariant = Color(0xFFE2DDF4),
    error = Color(0xFFB3263B)
)

private val SonaraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val SonaraTypography = Typography(
    headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.0).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
)

@Composable
fun SonaraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalSonaraDark provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) SonaraDarkColors else SonaraLightColors,
            shapes = SonaraShapes,
            typography = SonaraTypography,
            content = content
        )
    }
}
