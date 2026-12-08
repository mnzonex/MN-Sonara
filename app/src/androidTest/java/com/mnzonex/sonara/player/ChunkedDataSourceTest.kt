package com.mnzonex.sonara.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.mnzonex.sonara.core.player.ChunkedDataSource
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@UnstableApi
private class FakeRangeSource(
    private val content: ByteArray,
    private var dropAfter: Long = -1L
) : DataSource {
    val opened = mutableListOf<Pair<Long, Long>>()
    private var position = 0L
    private var remaining = 0L
    private var sent = 0L
    private var spec: DataSpec? = null

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        position = dataSpec.position
        val requested = if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
            content.size.toLong() - position
        } else {
            dataSpec.length
        }
        remaining = minOf(requested, content.size.toLong() - position)
        opened += dataSpec.position to dataSpec.length
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (remaining <= 0L) return C.RESULT_END_OF_INPUT
        if (dropAfter >= 0L && sent >= dropAfter) {
            dropAfter = -1L
            throw IOException("simulated dropped connection")
        }
        val count = minOf(length.toLong(), remaining, 7_000L).toInt()
        System.arraycopy(content, position.toInt(), buffer, offset, count)
        position += count
        remaining -= count
        sent += count
        return count
    }

    override fun getUri(): Uri? = spec?.uri
    override fun getResponseHeaders(): Map<String, List<String>> = emptyMap()
    override fun close() = Unit
    override fun addTransferListener(transferListener: TransferListener) = Unit
}

@UnstableApi
class ChunkedDataSourceTest {
    private val content = ByteArray(2_600_000) { (it * 31 % 251).toByte() }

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

    private fun address(client: String, includeLength: Boolean = true) = Uri.parse(
        "https://rr1---sn-abc.googlevideo.com/videoplayback?expire=1893456000&c=$client" +
            if (includeLength) "&clen=${content.size}" else ""
    )

    @Test
    fun readsTheWholeFileAsSmallRanges() {
        val upstream = FakeRangeSource(content)
        val result = readAll(ChunkedDataSource(upstream), DataSpec(address("WEB_REMIX")))

        assertArrayEquals(content, result)
        assertEquals(3, upstream.opened.size)
        assertTrue(upstream.opened.all { it.second <= ChunkedDataSource.CHUNK_BYTES })
    }

    @Test
    fun usesSmallerRangesForAndroidVr() {
        val upstream = FakeRangeSource(content)
        val result = readAll(ChunkedDataSource(upstream), DataSpec(address("ANDROID_VR")))

        assertArrayEquals(content, result)
        assertTrue(upstream.opened.all { it.second <= ChunkedDataSource.SMALL_CHUNK_BYTES })
    }

    @Test
    fun resumesAtTheCurrentByteAfterAConnectionDrop() {
        val upstream = FakeRangeSource(content, dropAfter = 1_200_000L)
        val result = readAll(ChunkedDataSource(upstream), DataSpec(address("WEB_REMIX")))

        assertArrayEquals(content, result)
        assertTrue(upstream.opened.size >= 4)
        assertTrue(upstream.opened.zipWithNext().any { (first, second) -> second.first > first.first })
    }

    @Test
    fun canStartReadingFromASeekPosition() {
        val upstream = FakeRangeSource(content)
        val result = readAll(
            ChunkedDataSource(upstream),
            DataSpec.Builder()
                .setUri(address("IOS"))
                .setPosition(1_500_000L)
                .build()
        )

        assertArrayEquals(content.copyOfRange(1_500_000, content.size), result)
    }

    @Test
    fun discoversTheLengthFromContentRangeWhenClenIsMissing() {
        val upstream = FakeRangeSource(content)
        val result = readAll(
            ChunkedDataSource(upstream),
            DataSpec(address("WEB_REMIX", includeLength = false))
        )

        assertArrayEquals(content, result)
    }

    @Test
    fun leavesNonGooglevideoUrlsUntouched() {
        val upstream = FakeRangeSource(content)
        val result = readAll(
            ChunkedDataSource(upstream),
            DataSpec(Uri.parse("https://example.test/music.mp3"))
        )

        assertArrayEquals(content, result)
        assertEquals(1, upstream.opened.size)
        assertEquals(C.LENGTH_UNSET.toLong(), upstream.opened.single().second)
    }
}
