package com.mnzonex.sonara.feature.player

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.CachePolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.mnzonex.sonara.R
import kotlin.math.max

private val localArtworkCache = object : LruCache<String, ImageBitmap>(12 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int =
        ((value.width.toLong() * value.height.toLong() * 4L) / 1024L)
            .toInt()
            .coerceAtLeast(1)
}

/**
 * Artwork fallback is intentionally Sonara-neutral: never show the app launcher mark
 * as an album cover. A small vinyl-inspired motif keeps empty artwork elegant and crisp.
 */
@Composable
fun MusicArtworkPlaceholder(
    modifier: Modifier = Modifier,
    description: String = "Music artwork",
    shape: Shape = MaterialTheme.shapes.medium
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.surfaceVariant.copy(alpha = 0.98f),
                        colors.primary.copy(alpha = 0.16f),
                        colors.tertiary.copy(alpha = 0.10f),
                        colors.surface.copy(alpha = 0.96f)
                    )
                )
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize(0.56f)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.47f
            drawCircle(
                brush = Brush.linearGradient(
                    listOf(
                        colors.primary.copy(alpha = 0.42f),
                        colors.secondary.copy(alpha = 0.28f),
                        colors.tertiary.copy(alpha = 0.26f)
                    )
                ),
                radius = radius,
                center = center
            )
            drawCircle(
                color = colors.onSurface.copy(alpha = 0.16f),
                radius = radius * 0.78f,
                center = center,
                style = Stroke(width = radius * 0.035f)
            )
            drawCircle(
                color = colors.onSurface.copy(alpha = 0.13f),
                radius = radius * 0.55f,
                center = center,
                style = Stroke(width = radius * 0.025f)
            )
            drawCircle(
                color = colors.surface.copy(alpha = 0.92f),
                radius = radius * 0.18f,
                center = center
            )
            drawCircle(
                color = colors.primary.copy(alpha = 0.90f),
                radius = radius * 0.075f,
                center = center
            )
            drawArc(
                color = colors.onSurface.copy(alpha = 0.42f),
                startAngle = 214f,
                sweepAngle = 100f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 0.40f, center.y - radius * 0.40f),
                size = androidx.compose.ui.geometry.Size(radius * 0.80f, radius * 0.80f),
                style = Stroke(width = radius * 0.045f)
            )
        }
    }
}

@Composable
fun TrackArtwork(
    artworkUri: String?,
    sourceUri: String?,
    modifier: Modifier = Modifier,
    description: String = "Album artwork",
    shape: Shape = MaterialTheme.shapes.medium,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val isRemoteArtwork = artworkUri?.startsWith("https://", true) == true ||
        artworkUri?.startsWith("http://", true) == true

    if (isRemoteArtwork) {
        val request = remember(context, artworkUri) {
            ImageRequest.Builder(context)
                .data(artworkUri)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
        val placeholder = painterResource(R.drawable.sonara_art_placeholder)
        AsyncImage(
            model = request,
            contentDescription = description,
            modifier = modifier.clip(shape),
            contentScale = contentScale,
            placeholder = placeholder,
            error = placeholder
        )
        return
    }

    var artwork by remember(artworkUri, sourceUri) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(artworkUri, sourceUri) {
        artwork = withContext(Dispatchers.IO) {
            loadArtwork(context, artworkUri, sourceUri)
        }
    }

    val bitmap = artwork
    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap,
            contentDescription = description,
            modifier = modifier.clip(shape),
            contentScale = contentScale
        )
    } else {
        MusicArtworkPlaceholder(
            modifier = modifier,
            description = description,
            shape = shape
        )
    }
}

private fun loadArtwork(
    context: Context,
    artworkUri: String?,
    sourceUri: String?
): ImageBitmap? {
    val cacheKey = listOf(artworkUri.orEmpty(), sourceUri.orEmpty()).joinToString("|")
        .takeIf(String::isNotBlank)
    cacheKey?.let { localArtworkCache.get(it)?.let { cached -> return cached } }

    val decoded = artworkUri?.takeIf(String::isNotBlank)?.let { uri ->
        decodeContentArtwork(context, uri)
    } ?: sourceUri?.takeIf(String::isNotBlank)?.let { uri ->
        decodeEmbeddedArtwork(context, uri)
    }

    if (decoded != null && cacheKey != null) {
        localArtworkCache.put(cacheKey, decoded)
    }
    return decoded
}

private fun decodeContentArtwork(context: Context, artworkUri: String): ImageBitmap? {
    val uri = runCatching { android.net.Uri.parse(artworkUri) }.getOrNull() ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsRead = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        bounds.outWidth > 0 && bounds.outHeight > 0
    }.getOrDefault(false)
    if (!boundsRead) return null

    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(
                stream,
                null,
                bitmapOptions(bounds.outWidth, bounds.outHeight)
            )?.asImageBitmap()
        }
    }.getOrNull()
}

private fun decodeEmbeddedArtwork(context: Context, sourceUri: String): ImageBitmap? {
    val uri = runCatching { android.net.Uri.parse(sourceUri) }.getOrNull() ?: return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val picture = retriever.embeddedPicture ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(picture, 0, picture.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        BitmapFactory.decodeByteArray(
            picture,
            0,
            picture.size,
            bitmapOptions(bounds.outWidth, bounds.outHeight)
        )?.asImageBitmap()
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun bitmapOptions(width: Int, height: Int): BitmapFactory.Options {
    val longestSide = max(width, height)
    var sampleSize = 1
    while (longestSide / sampleSize > 576 && sampleSize < 16) sampleSize *= 2
    return BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    }
}
