package com.mnzonex.sonara.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import javax.imageio.ImageIO

private object SonaraBrandAssets {
    val mark: ImageBitmap? by lazy {
        runCatching {
            SonaraBrandAssets::class.java.getResourceAsStream("/branding/sonara_brandmark.png")?.use {
                ImageIO.read(it)?.toComposeImageBitmap()
            }
        }.getOrNull()
    }
}

@Composable
fun SonaraBrandmark(modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val mark = remember { SonaraBrandAssets.mark }
    if (mark != null) {
        Image(bitmap = mark, contentDescription = "MN Sonara", modifier = modifier.size(size))
    } else {
        Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
            SonaraGlyph("music", androidx.compose.ui.graphics.Color(0xFFB794FF), size * 0.72f)
        }
    }
}