package com.mnzonex.sonara.core.player

/*
 * The bounded range-reading implementation includes portions/patterns adapted from
 * Hidara for Android by NiMAA (FlinnZee):
 * Upstream project by NiMAA (FlinnZee): https://github.com/FlinnZee/hidara-android
 * Audited source snapshot: https://github.com/Shan-droid770/hidara-android/tree/fe91906652371a09a988582a0d86f496f0b85e19
 * Reworked for Sonara's strict byte-range validation and retry behavior by MN ZONEX Dev,
 * 2026-12-14. Sonara modifications copyright (C) 2026 MN ZONEX Dev.
 * Licensed under GPL-3.0-only; see LICENSE and THIRD_PARTY_NOTICES.md.
 */

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Reads Googlevideo audio in bounded byte ranges.
 *
 * If a mobile connection drops, the current range is reopened at the exact unread byte offset.
 * Non-Googlevideo sources (including local MediaStore audio) are passed through unchanged.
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
        chunkSize = chunkFor(dataSpec.uri)
        if (chunkSize <= 0L) {
            passthrough = true
            return upstream.open(dataSpec)
        }

        originalSpec = dataSpec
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
        return if (endExclusive != UNKNOWN_END) {
            (endExclusive - dataSpec.position).coerceAtLeast(0L)
        } else {
            C.LENGTH_UNSET.toLong()
        }
    }

    private fun openChunkWithRetry() {
        var lastError: IOException? = null
        repeat(MAX_OPEN_RETRIES + 1) { attempt ->
            try {
                openChunk()
                return
            } catch (error: InterruptedIOException) {
                throw error
            } catch (error: RangeNotSupportedException) {
                closeUpstream()
                throw error
            } catch (error: IOException) {
                lastError = error
                closeUpstream()
                if (attempt == MAX_OPEN_RETRIES) throw error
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

        // Never concatenate bytes from the beginning of the file when a CDN silently ignores
        // a non-zero Range request. That produces a playable-looking but corrupted audio stream.
        val range = parseContentRange(upstream.responseHeaders)
            ?: throw RangeNotSupportedException("The audio server did not return a Content-Range header.")
        if (range.first != position) {
            throw RangeNotSupportedException(
                "The audio server returned byte ${range.first} when byte $position was requested."
            )
        }

        val actualLength = range.last - range.first + 1L
        if (actualLength <= 0L || actualLength > requestedChunkLength) {
            throw RangeNotSupportedException("The audio server returned an invalid byte range.")
        }

        requestedChunkLength = actualLength
        if (range.total != UNKNOWN_END) {
            endExclusive = range.total
        } else if (actualLength < minOf(chunkSize, remaining)) {
            // A shorter final range with no declared total still gives us an unambiguous EOF.
            endExclusive = position + actualLength
        }
    }

    private data class ContentRange(
        val first: Long,
        val last: Long,
        val total: Long
    )

    private fun parseContentRange(headers: Map<String, List<String>>): ContentRange? {
        val value = headers.entries
            .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value
            ?.firstOrNull()
            ?: return null
        val match = CONTENT_RANGE.matchEntire(value.trim()) ?: return null
        val first = match.groupValues[1].toLongOrNull() ?: return null
        val last = match.groupValues[2].toLongOrNull() ?: return null
        val total = match.groupValues[3].takeUnless { it == "*" }?.toLongOrNull() ?: UNKNOWN_END
        if (last < first || (total != UNKNOWN_END && last >= total)) return null
        return ContentRange(first, last, total)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (passthrough) return upstream.read(buffer, offset, length)
        if (length == 0) return 0

        // Use a loop rather than recursive reads at chunk boundaries. A premature EOF is not a
        // valid end-of-track signal when the server promised more bytes in Content-Range.
        while (true) {
            if (endExclusive != UNKNOWN_END && position >= endExclusive) {
                return C.RESULT_END_OF_INPUT
            }
            if (!opened) openChunkWithRetry()

            val count = try {
                upstream.read(buffer, offset, length)
            } catch (error: InterruptedIOException) {
                throw error
            } catch (error: IOException) {
                if (retries >= MAX_READ_RETRIES) throw error
                retries += 1
                closeUpstream()
                openChunkWithRetry()
                continue
            }

            if (count == C.RESULT_END_OF_INPUT) {
                val rangeIncomplete = bytesReadInChunk < requestedChunkLength
                closeUpstream()

                if (rangeIncomplete) {
                    // The current connection ended before the validated byte range was complete.
                    // Reopen at the exact unread offset instead of silently truncating the song.
                    if (endExclusive != UNKNOWN_END && position >= endExclusive) {
                        return C.RESULT_END_OF_INPUT
                    }
                    if (retries >= MAX_READ_RETRIES) {
                        throw EOFException(
                            "The audio server ended a byte range before all requested bytes arrived."
                        )
                    }
                    retries += 1
                    openChunkWithRetry()
                    continue
                }

                if (endExclusive != UNKNOWN_END && position >= endExclusive) {
                    return C.RESULT_END_OF_INPUT
                }

                openChunkWithRetry()
                continue
            }

            if (count > 0) {
                position += count
                bytesReadInChunk += count
                retries = 0
            }
            return count
        }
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

    private class RangeNotSupportedException(message: String) : IOException(message)

    companion object {
        private const val MAX_OPEN_RETRIES = 2
        private const val MAX_READ_RETRIES = 3
        private const val UNKNOWN_END = -1L
        const val CHUNK_BYTES = 1L shl 20
        const val SMALL_CHUNK_BYTES = 512L shl 10
        private val CONTENT_RANGE = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""")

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
