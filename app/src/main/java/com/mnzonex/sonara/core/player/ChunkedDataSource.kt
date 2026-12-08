package com.mnzonex.sonara.core.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Reads Googlevideo audio URLs in bounded byte ranges.
 *
 * A dropped mobile connection only retries the current range from the byte offset already read,
 * rather than restarting the complete song request. Non-Googlevideo/local sources pass through.
 */
@UnstableApi
class ChunkedDataSource(
    private val upstream: DataSource
) : DataSource {

    private var originalSpec: DataSpec? = null
    private var passthrough = false
    private var chunkSize = 0L
    private var position = 0L
    private var endExclusive = UNKNOWN_END
    private var bytesReadInChunk = 0L
    private var requestedChunkLength = 0L
    private var opened = false
    private var retries = 0

    override fun open(dataSpec: DataSpec): Long {
        close()
        val size = chunkFor(dataSpec.uri)
        if (size <= 0L) {
            passthrough = true
            return upstream.open(dataSpec)
        }

        passthrough = false
        originalSpec = dataSpec
        chunkSize = size
        position = dataSpec.position
        retries = 0

        val declaredLength = dataSpec.uri.getQueryParameter("clen")?.toLongOrNull()
        endExclusive = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> position + dataSpec.length
            declaredLength != null -> declaredLength
            else -> UNKNOWN_END
        }

        if (endExclusive >= 0L && endExclusive <= position) return 0L

        openChunkWithRetry()
        if (endExclusive == UNKNOWN_END) {
            endExclusive = totalFromHeaders() ?: UNKNOWN_END
        }

        return if (endExclusive != UNKNOWN_END) {
            (endExclusive - dataSpec.position).coerceAtLeast(0L)
        } else {
            C.LENGTH_UNSET.toLong()
        }
    }

    private fun openChunkWithRetry() {
        var lastError: IOException? = null
        repeat(MAX_RETRIES + 1) { attempt ->
            try {
                openChunk()
                return
            } catch (error: InterruptedIOException) {
                throw error
            } catch (error: IOException) {
                lastError = error
                closeUpstream()
                if (attempt == MAX_RETRIES) throw error
            }
        }
        throw lastError ?: IOException("Unable to open the next audio range.")
    }

    private fun openChunk() {
        val base = originalSpec ?: throw IOException("Data source is not open.")
        val remaining = if (endExclusive != UNKNOWN_END) {
            (endExclusive - position).coerceAtLeast(0L)
        } else {
            chunkSize
        }
        if (remaining == 0L) {
            opened = false
            return
        }

        requestedChunkLength = minOf(chunkSize, remaining)
        bytesReadInChunk = 0L
        val chunkSpec = base.buildUpon()
            .setPosition(position)
            .setLength(requestedChunkLength)
            .build()
        upstream.open(chunkSpec)
        opened = true
    }

    private fun totalFromHeaders(): Long? =
        upstream.responseHeaders.entries
            .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value
            ?.firstOrNull()
            ?.substringAfterLast('/')
            ?.trim()
            ?.toLongOrNull()

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (passthrough) return upstream.read(buffer, offset, length)
        if (length == 0) return 0
        if (endExclusive != UNKNOWN_END && position >= endExclusive) return C.RESULT_END_OF_INPUT
        if (!opened) openChunkWithRetry()

        val count = try {
            upstream.read(buffer, offset, length)
        } catch (error: InterruptedIOException) {
            throw error
        } catch (error: IOException) {
            if (retries >= MAX_RETRIES) throw error
            retries += 1
            closeUpstream()
            openChunkWithRetry()
            return read(buffer, offset, length)
        }

        if (count == C.RESULT_END_OF_INPUT) {
            val shortRange = bytesReadInChunk < requestedChunkLength
            closeUpstream()

            if (bytesReadInChunk == 0L || (endExclusive == UNKNOWN_END && shortRange)) {
                return C.RESULT_END_OF_INPUT
            }
            if (shortRange && endExclusive != UNKNOWN_END) {
                endExclusive = position
            }
            if (endExclusive != UNKNOWN_END && position >= endExclusive) {
                return C.RESULT_END_OF_INPUT
            }

            openChunkWithRetry()
            return read(buffer, offset, length)
        }

        if (count > 0) {
            position += count
            bytesReadInChunk += count
            retries = 0
        }
        return count
    }

    private fun closeUpstream() {
        if (opened) {
            opened = false
            runCatching { upstream.close() }
        }
    }

    override fun getUri(): Uri? =
        if (passthrough) upstream.uri else originalSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        if (passthrough) {
            upstream.close()
        } else {
            closeUpstream()
        }
        originalSpec = null
        passthrough = false
        position = 0L
        endExclusive = UNKNOWN_END
        retries = 0
    }

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    companion object {
        private const val MAX_RETRIES = 3
        private const val UNKNOWN_END = -1L
        const val CHUNK_BYTES = 1L shl 20
        const val SMALL_CHUNK_BYTES = 512L shl 10

        fun chunkFor(uri: Uri): Long {
            val host = uri.host ?: return 0L
            if (!host.endsWith(".googlevideo.com")) return 0L
            return when (uri.getQueryParameter("c")?.uppercase()) {
                "ANDROID_VR", "TVHTML5_SIMPLY" -> SMALL_CHUNK_BYTES
                else -> CHUNK_BYTES
            }
        }
    }
}