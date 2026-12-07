package com.mnzonex.sonara.feature.player

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.mnzonex.sonara.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Loads artwork away from the main thread. MediaStore album art is preferred;
 * embedded artwork in the original audio file is the fallback before the app mark.
 */
@Composable
fun TrackArtwork(
    artworkUri: String?,
    sourceUri: String?,
    modifier: Modifier = Modifier,
    description: String = "Album artwork"
) {
    val context = LocalContext.current
    val artwork = produceState<ImageBitmap?>(
        initialValue = null,
        artworkUri,
        sourceUri
    ) {
        value = withContext(Dispatchers.IO) {
            loadArtwork(context, artworkUri, sourceUri)
        }
    }.value

    if (artwork != null) {
        Image(
            bitmap = artwork,
            contentDescription = description,
            modifier = modifier.clip(MaterialTheme.shapes.medium),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_sonara_mark),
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
    val uri = runCatching { artworkUri.toUri() }.getOrNull() ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }

    val boundsRead = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        bounds.outWidth > 0 && bounds.outHeight > 0
    }.getOrDefault(false)

    if (!boundsRead) return null

    val options = bitmapOptions(bounds.outWidth, bounds.outHeight)
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
        }
    }.getOrNull()
}

private fun decodeEmbeddedArtwork(context: Context, sourceUri: String): ImageBitmap? {
    val uri = runCatching { sourceUri.toUri() }.getOrNull() ?: return null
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
    while (longestSide / sampleSize > 720 && sampleSize < 16) {
        sampleSize *= 2
    }

    return BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    }
}
