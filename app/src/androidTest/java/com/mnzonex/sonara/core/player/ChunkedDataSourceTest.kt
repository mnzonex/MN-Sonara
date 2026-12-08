package com.mnzonex.sonara.core.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@UnstableApi
private class FakeRangeDataSource(
    private val bytes: ByteArray,
    private val dropAfterBytes: Long = -1L,
    private val ignoreRange: Boolean = false,
    private val prematureEofAfterBytes: Long = -1L
) : DataSource {
    val requests = mutableListOf<Pair<Long, Long>>()
    private var position = 0L
    private var remaining = 0L
    private var sent = 0L
    private var dropped = false
    private var prematureEofDelivered = false
    private var currentSpec: DataSpec? = null
    private var responseHeaders: Map<String, List<String>> = emptyMap()

    override fun open(dataSpec: DataSpec): Long {
        currentSpec = dataSpec
        position = if (ignoreRange) 0L else dataSpec.position
        val requested = if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
            bytes.size.toLong() - position
        } else {
            dataSpec.length
        }
        remaining = minOf(requested, bytes.size.toLong() - position)
        requests += dataSpec.position to dataSpec.length

        responseHeaders = if (ignoreRange) {
            mapOf("Content-Length" to listOf(bytes.size.toString()))
        } else {
            val last = (position + remaining - 1L).coerceAtLeast(position)
            mapOf("Content-Range" to listOf("bytes $position-$last/${bytes.size}"))
        }
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (remaining <= 0L) return C.RESULT_END_OF_INPUT
        if (!prematureEofDelivered && prematureEofAfterBytes >= 0L &&
            sent >= prematureEofAfterBytes
        ) {
            prematureEofDelivered = true
            return C.RESULT_END_OF_INPUT
        }
        if (!dropped && dropAfterBytes >= 0L && sent >= dropAfterBytes) {
            dropped = true
            throw IOException("simulated mobile network drop")
        }

        val untilDrop = if (!dropped && dropAfterBytes >= 0L) {
            (dropAfterBytes - sent).coerceAtLeast(1L)
        } else {
            Long.MAX_VALUE
        }
        val untilPrematureEof = if (!prematureEofDelivered && prematureEofAfterBytes >= 0L) {
            (prematureEofAfterBytes - sent).coerceAtLeast(1L)
        } else {
            Long.MAX_VALUE
        }
        val count = minOf(length.toLong(), remaining, 7_000L, untilDrop, untilPrematureEof).toInt()
        System.arraycopy(bytes, position.toInt(), buffer, offset, count)
        position += count
        remaining -= count
        sent += count
        return count
    }

    override fun getUri(): Uri? = currentSpec?.uri
    override fun getResponseHeaders(): Map<String, List<String>> = responseHeaders
    override fun close() = Unit
    override fun addTransferListener(transferListener: TransferListener) = Unit
}

@RunWith(AndroidJUnit4::class)
@UnstableApi
class ChunkedDataSourceTest {
    private val bytes = ByteArray(2_600_000) { (it * 31 % 251).toByte() }

    private fun readAll(source: DataSource, uri: Uri): ByteArray =
        readAll(source, DataSpec(uri))

    private fun readAll(source: DataSource, dataSpec: DataSpec): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        source.open(dataSpec)
        while (true) {
            val count = source.read(buffer, 0, buffer.size)
            if (count == C.RESULT_END_OF_INPUT) break
            output.write(buffer, 0, count)
        }
        source.close()
        return output.toByteArray()
    }

    private fun youtubeUri(
        client: String = "WEB_REMIX",
        includeLength: Boolean = true
    ): Uri = Uri.parse(
        "https://rr1---sn-abc.googlevideo.com/videoplayback?c=$client" +
            if (includeLength) "&clen=${bytes.size}" else ""
    )

    @Test
    fun readsAStreamInOneMegabyteRanges() {
        val upstream = FakeRangeDataSource(bytes)
        val actual = readAll(ChunkedDataSource(upstream), youtubeUri())

        assertArrayEquals(bytes, actual)
        assertEquals(3, upstream.requests.size)
        assertTrue(upstream.requests.all { it.second <= ChunkedDataSource.CHUNK_BYTES })
    }

    @Test
    fun resumesTheSameRangeAfterAConnectionDrop() {
        val upstream = FakeRangeDataSource(bytes, dropAfterBytes = 1_200_000L)
        val actual = readAll(ChunkedDataSource(upstream), youtubeUri())

        assertArrayEquals(bytes, actual)
        assertEquals("The dropped range should be requested again.", 4, upstream.requests.size)
        assertEquals(
            "Retry must resume at the exact byte where the previous range stopped.",
            upstream.requests[1].first + 151_424L,
            upstream.requests[2].first
        )
    }

    @Test
    fun resumesTheSameRangeWhenTheServerEndsItPrematurely() {
        val upstream = FakeRangeDataSource(bytes, prematureEofAfterBytes = 600_000L)
        val actual = readAll(ChunkedDataSource(upstream), youtubeUri())

        assertArrayEquals(bytes, actual)
        assertEquals(
            "The incomplete range should be reopened from the first unread byte.",
            600_000L,
            upstream.requests[1].first
        )
        assertEquals(3, upstream.requests.size)
    }

    @Test
    fun usesSmallerRangesForAndroidVr() {
        val upstream = FakeRangeDataSource(bytes)
        val actual = readAll(ChunkedDataSource(upstream), youtubeUri("ANDROID_VR"))

        assertArrayEquals(bytes, actual)
        assertEquals(5, upstream.requests.size)
        assertTrue(upstream.requests.all { it.second <= ChunkedDataSource.SMALL_CHUNK_BYTES })
    }

    @Test
    fun rejectsAHostThatIgnoresNonZeroRangeRequests() {
        val upstream = FakeRangeDataSource(bytes, ignoreRange = true)
        val source = ChunkedDataSource(upstream)

        assertThrows(IOException::class.java) {
            source.open(DataSpec(youtubeUri()))
        }
        assertTrue("A non-zero response offset must never be silently accepted.", upstream.requests.size <= 2)
    }

    @Test
    fun canStartReadingFromASeekPosition() {
        val upstream = FakeRangeDataSource(bytes)
        val result = readAll(
            ChunkedDataSource(upstream),
            DataSpec.Builder()
                .setUri(youtubeUri("IOS"))
                .setPosition(1_500_000L)
                .build()
        )

        assertArrayEquals(bytes.copyOfRange(1_500_000, bytes.size), result)
        assertEquals(1_500_000L, upstream.requests.first().first)
    }

    @Test
    fun discoversTheLengthFromContentRangeWhenClenIsMissing() {
        val upstream = FakeRangeDataSource(bytes)
        val result = readAll(
            ChunkedDataSource(upstream),
            youtubeUri(includeLength = false)
        )

        assertArrayEquals(bytes, result)
        assertEquals(3, upstream.requests.size)
    }

    @Test
    fun leavesOrdinaryLocalOrOtherHttpUrisUntouched() {
        val upstream = FakeRangeDataSource(bytes)
        val actual = readAll(ChunkedDataSource(upstream), Uri.parse("https://example.test/audio.mp3"))

        assertArrayEquals(bytes, actual)
        assertEquals(1, upstream.requests.size)
        assertEquals(C.LENGTH_UNSET.toLong(), upstream.requests.single().second)
    }
}
