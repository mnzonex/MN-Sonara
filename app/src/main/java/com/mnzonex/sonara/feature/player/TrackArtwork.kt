package com.mnzonex.sonara.feature.player

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.mnzonex.sonara.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Prefer provider artwork. Keep a neutral surface while it loads; only show
 * Sonara's mark after an actual miss, not for one frame before the image arrives.
 */
@Composable
fun TrackArtwork(
    artworkUri: String?,
    sourceUri: String?,
    modifier: Modifier = Modifier,
    description: String = "Album artwork"
) {
    val context = LocalContext.current
    val isRemoteArtwork = artworkUri?.startsWith("https://", true) == true ||
        artworkUri?.startsWith("http://", true) == true

    if (isRemoteArtwork) {
        val request = remember(context, artworkUri) {
            ImageRequest.Builder(context)
                .data(artworkUri)
                .crossfade(false)
                .build()
        }
        Box(
            modifier = modifier
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = request,
                contentDescription = description,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
                error = painterResource(R.drawable.sonara_glass_icon),
                fallback = painterResource(R.drawable.sonara_glass_icon)
            )
        }
        return
    }

    var artwork by remember(artworkUri, sourceUri) { mutableStateOf<ImageBitmap?>(null) }
    var finishedLoading by remember(artworkUri, sourceUri) { mutableStateOf(false) }

    LaunchedEffect(artworkUri, sourceUri) {
        finishedLoading = false
        artwork = withContext(Dispatchers.IO) {
            loadArtwork(context, artworkUri, sourceUri)
        }
        finishedLoading = true
    }

    when {
        artwork != null -> Image(
            bitmap = artwork!!,
            contentDescription = description,
            modifier = modifier.clip(MaterialTheme.shapes.medium),
            contentScale = ContentScale.Crop
        )
        !finishedLoading -> Box(
            modifier = modifier
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        else -> Box(
            modifier = modifier
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.sonara_glass_icon),
                contentDescription = description,
                modifier = Modifier.fillMaxSize(0.38f),
                contentScale = ContentScale.Fit
            )
        }
    }
}

private fun loadArtwork(
    context: Context,
    artworkUri: String?,
    sourceUri: String?
): ImageBitmap? {
    artworkUri?.takeIf(String::isNotBlank)?.let { uri ->
        decodeContentArtwork(context, uri)?.let { return it }
    }
    sourceUri?.takeIf(String::isNotBlank)?.let { uri ->
        decodeEmbeddedArtwork(context, uri)?.let { return it }
    }
    return null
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
    while (longestSide / sampleSize > 720 && sampleSize < 16) sampleSize *= 2
    return BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    }
}
