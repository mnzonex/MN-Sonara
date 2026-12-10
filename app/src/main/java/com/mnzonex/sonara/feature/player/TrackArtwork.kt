package com.mnzonex.sonara.feature.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.request.CachePolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

private val localArtworkCache = object : LruCache<String, ImageBitmap>(16 * 1024) {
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
    val seed = description.hashCode()
    val hue = (kotlin.math.abs(seed.toLong() % 360L)).toFloat()
    val accentA = Color.hsv(hue, 0.62f, 0.72f)
    val accentB = Color.hsv((hue + 48f) % 360f, 0.55f, 0.46f)
    val accentC = Color.hsv((hue + 185f) % 360f, 0.42f, 0.32f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accentA.copy(alpha = 0.76f), accentB.copy(alpha = 0.68f), accentC)
                )
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val short = size.minDimension
            val offsetX = ((seed ushr 5) and 0xff).toFloat() / 255f
            val offsetY = ((seed ushr 13) and 0xff).toFloat() / 255f
            val center = Offset(size.width * (0.34f + offsetX * 0.32f), size.height * (0.30f + offsetY * 0.34f))
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = short * 0.43f,
                center = center,
                style = Stroke(width = short * 0.012f)
            )
            drawCircle(
                color = accentA.copy(alpha = 0.38f),
                radius = short * 0.32f,
                center = center,
                style = Stroke(width = short * 0.075f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = short * 0.22f,
                center = center,
                style = Stroke(width = short * 0.012f)
            )
            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent)),
                topLeft = Offset(size.width * 0.05f, size.height * 0.70f),
                size = Size(size.width * 0.90f, size.height * 0.24f),
                cornerRadius = CornerRadius(short * 0.08f)
            )
        }
        androidx.compose.material3.Icon(
            painter = androidx.compose.ui.res.painterResource(com.mnzonex.sonara.R.drawable.ph_music_note),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.82f),
            modifier = Modifier.fillMaxSize(0.20f)
        )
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
        AsyncImage(
            model = request,
            contentDescription = description,
            modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = contentScale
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
    while (longestSide / sampleSize > 768 && sampleSize < 16) sampleSize *= 2
    return BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
    }
}


/**
 * Samples the existing Coil/local artwork on a worker thread and returns a restrained accent.
 * Used only for the player backdrop; artwork itself continues to use the same cached loader.
 */
@Composable
fun rememberArtworkAccent(artworkUri: String?, sourceUri: String?): Color {
    val context = LocalContext.current
    val fallback = MaterialTheme.colorScheme.primary
    var accent by remember(artworkUri, sourceUri) { mutableStateOf<Color?>(null) }

    LaunchedEffect(artworkUri, sourceUri) {
        accent = withContext(Dispatchers.IO) {
            runCatching {
                val remote = artworkUri?.startsWith("https://", true) == true ||
                    artworkUri?.startsWith("http://", true) == true
                val bitmap = if (remote) {
                    val request = ImageRequest.Builder(context)
                        .data(artworkUri)
                        .size(72)
                        .allowHardware(false)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .networkCachePolicy(CachePolicy.ENABLED)
                        .build()
                    val result = context.imageLoader.execute(request) as? SuccessResult
                    (result?.drawable as? BitmapDrawable)?.bitmap
                } else {
                    loadArtwork(context, artworkUri, sourceUri)?.asAndroidBitmap()
                }
                bitmap?.let(::sampleArtworkAccent)
            }.getOrNull()
        }
    }
    return accent ?: fallback
}

private fun sampleArtworkAccent(bitmap: Bitmap): Color {
    val xStep = (bitmap.width / 18).coerceAtLeast(1)
    val yStep = (bitmap.height / 18).coerceAtLeast(1)
    var red = 0.0
    var green = 0.0
    var blue = 0.0
    var weightTotal = 0.0
    val hsv = FloatArray(3)
    for (y in 0 until bitmap.height step yStep) {
        for (x in 0 until bitmap.width step xStep) {
            val pixel = bitmap.getPixel(x, y)
            if (android.graphics.Color.alpha(pixel) < 180) continue
            android.graphics.Color.colorToHSV(pixel, hsv)
            if (hsv[1] < 0.20f || hsv[2] < 0.16f || hsv[2] > 0.94f) continue
            val weight = hsv[1].toDouble() * (0.4 + hsv[2].toDouble() * 0.6)
            red += android.graphics.Color.red(pixel) * weight
            green += android.graphics.Color.green(pixel) * weight
            blue += android.graphics.Color.blue(pixel) * weight
            weightTotal += weight
        }
    }
    if (weightTotal <= 0.0) return Color(0xFF7B67C8)
    return Color(
        android.graphics.Color.rgb(
            (red / weightTotal).toInt().coerceIn(0, 255),
            (green / weightTotal).toInt().coerceIn(0, 255),
            (blue / weightTotal).toInt().coerceIn(0, 255)
        )
    )
}
