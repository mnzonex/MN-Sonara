package com.mnzonex.sonara.desktop

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.sin

class VlcRuntimeIntegrationTest {
    @Test
    fun bundledAudioRuntimeDecodesPcmWave() {
        val runtimePath = System.getenv("SONARA_VLC_PATH")
        assumeTrue("Set SONARA_VLC_PATH to run the bundled VLC integration test.", !runtimePath.isNullOrBlank())

        val runtime = File(requireNotNull(runtimePath))
        val plugins = File(runtime, "plugins")
        assumeTrue("Bundled VLC runtime is incomplete.", File(runtime, "libvlc.dll").isFile && plugins.isDirectory)

        System.setProperty("jna.library.path", runtime.absolutePath)
        System.setProperty("jna.boot.library.path", runtime.absolutePath)
        assertTrue("VLC native libraries were not discovered.", NativeDiscovery().discover())

        val wav = Files.createTempFile("mn-sonara-vlc-smoke-", ".wav")
        val factory = MediaPlayerFactory(
            "--no-video",
            "--quiet",
            "--aout=dummy",
        )
        val player = factory.mediaPlayers().newMediaPlayer()
        val finished = CountDownLatch(1)
        val playbackError = AtomicReference<String?>(null)

        player.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
            override fun finished(mediaPlayer: MediaPlayer) {
                finished.countDown()
            }

            override fun error(mediaPlayer: MediaPlayer) {
                playbackError.set("VLC reported an audio decode or playback error.")
                finished.countDown()
            }
        })

        try {
            writeTestWave(wav.toFile())
            assertTrue("VLC refused to start the local audio test file.", player.media().play(wav.toAbsolutePath().toString()))
            assertTrue(
                "VLC did not finish decoding the test audio within 12 seconds. " + playbackError.get().orEmpty(),
                finished.await(12, TimeUnit.SECONDS)
            )
            assertTrue(playbackError.get().orEmpty(), playbackError.get() == null)
        } finally {
            runCatching { player.controls().stop() }
            runCatching { player.release() }
            runCatching { factory.release() }
            Files.deleteIfExists(wav)
        }
    }

    private fun writeTestWave(file: File) {
        val sampleRate = 22_050
        val sampleCount = sampleRate * 2
        val payloadBytes = sampleCount * 2
        val buffer = ByteBuffer.allocate(44 + payloadBytes).order(ByteOrder.LITTLE_ENDIAN)

        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(36 + payloadBytes)
        buffer.put("WAVEfmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16)
        buffer.putShort(1)
        buffer.putShort(1)
        buffer.putInt(sampleRate)
        buffer.putInt(sampleRate * 2)
        buffer.putShort(2)
        buffer.putShort(16)
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(payloadBytes)

        repeat(sampleCount) { index ->
            val sample = (sin(2.0 * PI * 440.0 * index / sampleRate) * 6000.0).toInt().toShort()
            buffer.putShort(sample)
        }
        Files.write(file.toPath(), buffer.array())
    }
}
