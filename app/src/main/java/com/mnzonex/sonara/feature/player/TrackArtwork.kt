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

// Keep embedded/content artwork decoding from saturating low-end CPUs during fast list scrolls.
private val localArtworkDispatcher = Dispatchers.IO.limitedParallelism(2)

private val localArtworkCache = object : LruCache<String, ImageBitmap>(16 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int =
        ((value.width.toLong() * value.height.toLong() * 4L) / 1024L)
            .toInt()
            .coerceAtLeast(1)
}

// Remember tracks that have no embedded/content artwork. Without a negative cache,
// every time a lazy-list row is disposed and rebound MediaMetadataRetriever is opened again.
private val missingArtworkCache = object : LruCache<String, Unit>(512) {
    override fun sizeOf(key: String, value: Unit): Int = 1
}

private val googleArtworkSizeSuffix = Regex("""=w\d+-h\d+.*$""")

private fun artworkUrlForDisplay(url: String, maxDimension: Int?): String {
    if (
        maxDimension == null ||
        (!url.contains("googleusercontent.com") && !url.contains("ggpht.com"))
    ) return url

    return url.replace(
        googleArtworkSizeSuffix,
        "=w${maxDimension}-h${maxDimension}-l90-rj"
    )
}

/**
 * Warm Coil's disk and memory caches for the next Home covers. Enqueued requests are decoded
 * off the main thread by the app ImageLoader and share the same transformed URL as TrackArtwork.
 */
fun prefetchRemoteArtwork(
    context: Context,
    artworkUri: String?,
    maxDimension: Int = 320
) {
    val url = artworkUri?.takeIf {
        it.startsWith("https://", ignoreCase = true) ||
            it.startsWith("http://", ignoreCase = true)
    } ?: return
    val request = ImageRequest.Builder(context)
        .data(artworkUrlForDisplay(url, maxDimension))
        .size(maxDimension)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .networkCachePolicy(CachePolicy.ENABLED)
        .allowHardware(true)
        .crossfade(false)
        .build()
    context.imageLoader.enqueue(request)
}

/**
 * Sonara's signature artwork fallback: an aurora orb with a track-specific waveform.
 * It stays visually distinct from the launcher icon and varies deterministically by title.
 */
@Composable
fun MusicArtworkPlaceholder(
    modifier: Modifier = Modifier,
    description: String = "Music artwork",
    shape: Shape = MaterialTheme.shapes.medium
) {
    val colors = MaterialTheme.colorScheme
    val seed = description.hashCode()
    // Keep the original Sonara aurora palette: every track gets its own colour family
    // while sharing the same orb, orbit and waveform visual identity.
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
            val center = Offset(
                size.width * (0.38f + offsetX * 0.24f),
                size.height * (0.30f + offsetY * 0.24f)
            )
            val orbRadius = short * 0.28f

            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accentA.copy(alpha = 0.34f), accentB.copy(alpha = 0.08f), Color.Transparent),
                    center = center,
                    radius = short * 0.52f
                ),
                radius = short * 0.52f,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = orbRadius * 1.30f,
                center = center,
                style = Stroke(width = short * 0.012f)
            )
            drawCircle(
                color = accentA.copy(alpha = 0.52f),
                radius = orbRadius,
                center = center,
                style = Stroke(width = short * 0.065f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.20f),
                radius = orbRadius * 0.64f,
                center = center,
                style = Stroke(width = short * 0.012f)
            )

            // Small orbit points and offset arcs give each fallback a unique Sonara identity.
            val orbitRadius = short * 0.39f
            for (index in 0 until 7) {
                val angle = Math.toRadians((index * 360.0 / 7.0) + (seed and 0x1f))
                val point = Offset(
                    center.x + kotlin.math.cos(angle).toFloat() * orbitRadius,
                    center.y + kotlin.math.sin(angle).toFloat() * orbitRadius
                )
                drawCircle(
                    color = if (index % 2 == 0) Color.White.copy(alpha = 0.48f) else accentB.copy(alpha = 0.90f),
                    radius = short * if (index % 2 == 0) 0.012f else 0.018f,
                    center = point
                )
            }
            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = 205f + (seed and 0x3f),
                sweepAngle = 92f,
                useCenter = false,
                topLeft = Offset(center.x - short * 0.46f, center.y - short * 0.46f),
                size = Size(short * 0.92f, short * 0.92f),
                style = Stroke(width = short * 0.010f)
            )

            // A compact waveform makes the artwork read as music, not a generic gradient tile.
            val barCount = 9
            val barWidth = short * 0.026f
            val barGap = short * 0.020f
            val groupWidth = barCount * barWidth + (barCount - 1) * barGap
            val barTop = size.height * 0.72f
            for (index in 0 until barCount) {
                val variation = ((seed ushr (index * 2)) and 0x0f).toFloat() / 15f
                val height = short * (0.075f + variation * 0.12f)
                val left = (size.width - groupWidth) / 2f + index * (barWidth + barGap)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.54f + variation * 0.34f),
                    topLeft = Offset(left, barTop - height / 2f),
                    size = Size(barWidth, height),
                    cornerRadius = CornerRadius(barWidth / 2f)
                )
            }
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
    contentScale: ContentScale = ContentScale.Crop,
    remoteMaxDimension: Int? = null,
    localMaxDimension: Int? = null
) {
    val context = LocalContext.current
    val isRemoteArtwork = artworkUri?.startsWith("https://", true) == true ||
        artworkUri?.startsWith("http://", true) == true

    if (isRemoteArtwork) {
        val remoteRequestUrl = remember(artworkUri, remoteMaxDimension) {
            artworkUri?.let { artworkUrlForDisplay(it, remoteMaxDimension) }
        }
        val request = remember(context, remoteRequestUrl) {
            ImageRequest.Builder(context)
                .data(remoteRequestUrl)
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

    val decodeMaxDimension = (localMaxDimension ?: 768).coerceIn(96, 1536)
    LaunchedEffect(artworkUri, sourceUri, decodeMaxDimension) {
        artwork = withContext(localArtworkDispatcher) {
            loadArtwork(context, artworkUri, sourceUri, decodeMaxDimension)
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
    sourceUri: String?,
    maxDimension: Int = 768
): ImageBitmap? {
    val targetDimension = maxDimension.coerceIn(96, 1536)
    // Keep separately decoded thumbnail and player-cover variants from reusing the wrong size.
    val hasArtworkSource = !artworkUri.isNullOrBlank() || !sourceUri.isNullOrBlank()
    val cacheKey = if (hasArtworkSource) {
        listOf(artworkUri.orEmpty(), sourceUri.orEmpty(), targetDimension.toString())
            .joinToString("|")
    } else {
        null
    }
    // A missing-art result is independent of requested bitmap size, unlike a decoded image.
    val missingCacheKey = if (hasArtworkSource) {
        listOf(artworkUri.orEmpty(), sourceUri.orEmpty()).joinToString("|")
    } else {
        null
    }
    cacheKey?.let { key ->
        localArtworkCache.get(key)?.let { cached -> return cached }
    }
    missingCacheKey?.let { key ->
        if (missingArtworkCache.get(key) != null) return null
    }

    val decodedFromContent = artworkUri?.takeIf(String::isNotBlank)?.let { uri ->
        decodeContentArtwork(context, uri, targetDimension)
    }
    val embeddedResult = if (decodedFromContent == null) {
        sourceUri?.takeIf(String::isNotBlank)?.let { uri ->
            decodeEmbeddedArtwork(context, uri, targetDimension)
        }
    } else {
        null
    }
    val decoded = decodedFromContent ?: embeddedResult?.bitmap

    if (decoded != null) {
        missingCacheKey?.let(missingArtworkCache::remove)
        cacheKey?.let { localArtworkCache.put(it, decoded) }
    } else if (embeddedResult?.confirmedMissing == true) {
        // Cache only a confirmed "no embedded picture" result. Transient content-URI,
        // permission and I/O failures must be retried on the next bind. This key is size-free.
        missingCacheKey?.let { missingArtworkCache.put(it, Unit) }
    }
    return decoded
}

private fun decodeContentArtwork(
    context: Context,
    artworkUri: String,
    maxDimension: Int
): ImageBitmap? {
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
                bitmapOptions(bounds.outWidth, bounds.outHeight, maxDimension)
            )?.asImageBitmap()
        }
    }.getOrNull()
}

private data class EmbeddedArtworkResult(
    val bitmap: ImageBitmap?,
    val confirmedMissing: Boolean = false
)

private fun decodeEmbeddedArtwork(
    context: Context,
    sourceUri: String,
    maxDimension: Int
): EmbeddedArtworkResult {
    val uri = runCatching { android.net.Uri.parse(sourceUri) }.getOrNull()
        ?: return EmbeddedArtworkResult(null)
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val picture = retriever.embeddedPicture
            ?: return EmbeddedArtworkResult(bitmap = null, confirmedMissing = true)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(picture, 0, picture.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return EmbeddedArtworkResult(null)
        }
        val decoded = BitmapFactory.decodeByteArray(
            picture,
            0,
            picture.size,
            bitmapOptions(bounds.outWidth, bounds.outHeight, maxDimension)
        )?.asImageBitmap()
        EmbeddedArtworkResult(decoded)
    } catch (_: Exception) {
        // Keep transient I/O / security failures retryable rather than caching a false miss.
        EmbeddedArtworkResult(null)
    } finally {
        runCatching { retriever.release() }
    }
}

private fun bitmapOptions(
    width: Int,
    height: Int,
    maxDimension: Int
): BitmapFactory.Options {
    val longestSide = max(width, height)
    val target = maxDimension.coerceIn(96, 1536)
    var sampleSize = 1
    // BitmapFactory samples by powers of two; choose the smallest decode that stays within
    // the display target while retaining enough pixels for high-density screens.
    while (longestSide / sampleSize > target && sampleSize < 128) {
        sampleSize *= 2
    }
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
                    loadArtwork(context, artworkUri, sourceUri, maxDimension = 192)?.asAndroidBitmap()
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
