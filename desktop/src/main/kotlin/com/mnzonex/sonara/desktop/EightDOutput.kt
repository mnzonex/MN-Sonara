package com.mnzonex.sonara.desktop

import com.sun.jna.Pointer
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.callback.AudioCallbackAdapter
import kotlin.math.*

/** Plays VLC's decoded audio while circling it around the listener once every 8 seconds. */
internal class EightDOutput(private val gain: () -> Float) : AudioCallbackAdapter() {
    private val format = AudioFormat(48_000f, 16, 2, true, false)
    private val line = AudioSystem.getSourceDataLine(format).also {
        it.open(format, 48_000)
        it.start()
    }

    fun close() = line.close()
    private var angle = 0.0

    override fun play(mediaPlayer: MediaPlayer, samples: Pointer, sampleCount: Int, pts: Long) {
        val data = samples.getByteArray(0, sampleCount * 4)
        val level = gain()
        for (i in 0 until sampleCount * 4 step 4) {
            fun read(at: Int) = ((data[at + 1].toInt() shl 8) or (data[at].toInt() and 255)).toFloat()
            fun write(at: Int, value: Float) {
                val v = value.coerceIn(-32768f, 32767f).toInt()
                data[at] = v.toByte(); data[at + 1] = (v shr 8).toByte()
            }
            angle = (angle + 2 * PI / (48_000 * 8)) % (2 * PI)
            val pan = (sin(angle) + 1) * PI / 4
            val depth = level * (1.1f + 0.2f * cos(angle).toFloat())
            val l = read(i); val r = read(i + 2)
            val mid = (l + r) / 2; val side = (l - r) / 4
            write(i, (mid + side) * cos(pan).toFloat() * depth)
            write(i + 2, (mid - side) * sin(pan).toFloat() * depth)
        }
        line.write(data, 0, data.size)
    }

    override fun pause(mediaPlayer: MediaPlayer, pts: Long) = line.stop()
    override fun resume(mediaPlayer: MediaPlayer, pts: Long) { line.start() }
    override fun flush(mediaPlayer: MediaPlayer, pts: Long) = line.flush()
}
