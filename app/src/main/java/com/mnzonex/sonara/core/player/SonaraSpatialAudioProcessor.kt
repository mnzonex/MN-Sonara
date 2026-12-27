package com.mnzonex.sonara.core.player

import android.content.Context
import android.content.SharedPreferences
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/**
 * A low-cost, stereo-only headphone spatial processor.
 *
 * It widens the side channel and moves the stereo image slowly from side to side.
 * The orbit is deliberately subtle, keeps the centre channel stable, and is bypassed
 * completely on phone speakers, mono tracks, and unsupported PCM formats.
 */
@UnstableApi
internal class SonaraSpatialAudioProcessor(context: Context) : BaseAudioProcessor(), AutoCloseable {
    private val preferences = context.applicationContext.getSharedPreferences(
        SonaraAudioEffectsController.PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )
    @Volatile private var enabled = preferences.getBoolean(SonaraAudioEffectsController.KEY_SPATIAL, false)
    @Volatile private var headphoneRoute = false
    private var channels = 2
    private var sampleRate = 44_100
    private var orbitPhase = 0.0
    @Volatile private var activationLogged = false

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key == SonaraAudioEffectsController.KEY_SPATIAL) {
            enabled = prefs.getBoolean(SonaraAudioEffectsController.KEY_SPATIAL, false)
        }
    }

    init {
        preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    fun updateHeadphoneRoute(connected: Boolean) {
        if (headphoneRoute != connected) android.util.Log.i("Sonara8D", "Headphone route connected=$connected")
        headphoneRoute = connected
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        android.util.Log.d("Sonara8D", "Audio format encoding=${inputAudioFormat.encoding}, channels=${inputAudioFormat.channelCount}, rate=${inputAudioFormat.sampleRate}")
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        channels = inputAudioFormat.channelCount
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        orbitPhase = 0.0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val byteCount = inputBuffer.remaining()
        if (byteCount <= 0) return
        val output = replaceOutputBuffer(byteCount).order(ByteOrder.nativeOrder())
        val input = inputBuffer.order(ByteOrder.nativeOrder())
        val active = enabled && headphoneRoute && channels == 2 && (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT || inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT)
        if (active && !activationLogged) {
            activationLogged = true
            android.util.Log.i("Sonara8D", "8D processing active on stereo headphone output.")
        }
        if (!active) activationLogged = false

        if (!active) {
            output.put(input)
            output.flip()
            return
        }

        // A complete orbit takes about 12 seconds; slow movement avoids distracting
        // rapid panning while still making the spatial toggle clearly different.
        val phaseStep = (2.0 * PI * ORBIT_HZ) / sampleRate
        val gainCompensation = 0.90f
        val bytesPerFrame = if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) 8 else 4
        while (input.remaining() >= bytesPerFrame) {
            val left: Float
            val right: Float
            if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
                left = input.float.coerceIn(-1f, 1f)
                right = input.float.coerceIn(-1f, 1f)
            } else {
                left = input.short.toFloat() / 32768f
                right = input.short.toFloat() / 32768f
            }

            val mid = (left + right) * 0.5f
            val side = (left - right) * 0.5f
            val widenedLeft = mid + side * STEREO_WIDTH
            val widenedRight = mid - side * STEREO_WIDTH

            val orbit = sin(orbitPhase).toFloat() * ORBIT_DEPTH
            orbitPhase += phaseStep
            if (orbitPhase >= 2.0 * PI) orbitPhase -= 2.0 * PI

            val leftGain = (1f - orbit).coerceIn(0.55f, 1.25f)
            val rightGain = (1f + orbit).coerceIn(0.55f, 1.25f)
            val processedLeft = (widenedLeft * leftGain * gainCompensation)
                .coerceIn(-1f, 0.99997f)
            val processedRight = (widenedRight * rightGain * gainCompensation)
                .coerceIn(-1f, 0.99997f)

            if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
                output.putFloat(processedLeft)
                output.putFloat(processedRight)
            } else {
                output.putShort((processedLeft * 32767f).toInt().toShort())
                output.putShort((processedRight * 32767f).toInt().toShort())
            }
        }
        output.flip()
    }

    override fun close() {
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private companion object {
        const val STEREO_WIDTH = 1.32f
        const val ORBIT_DEPTH = 0.28f
        const val ORBIT_HZ = 1.0 / 12.0
    }
}
