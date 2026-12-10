package com.mnzonex.sonara.core.player

import android.content.Context
import android.content.SharedPreferences
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer

/**
 * Hardware-backed EQ, bass and volume controls attached to Sonara's AudioTrack session.
 * Headphone spatial processing is performed by SonaraSpatialAudioProcessor in Media3's PCM
 * pipeline, so this controller deliberately does not create a second Virtualizer effect.
 */
internal class SonaraAudioEffectsController(
    context: Context,
    private val audioSessionId: Int
) : AutoCloseable {

    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var effectsInitialized = false
    private var headphonesConnected = false

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (
            key == KEY_BASS ||
            key == KEY_PRESET ||
            key == KEY_SPEAKER_CLARITY ||
            key == KEY_LOUDNESS ||
            key == KEY_EQ_CUSTOM ||
            key == KEY_EQ_60 ||
            key == KEY_EQ_250 ||
            key == KEY_EQ_1000 ||
            key == KEY_EQ_4000 ||
            key == KEY_EQ_12000
        ) {
            applyPreferences()
        }
    }

    init {
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        applyPreferences()
    }

    fun updateOutputRoute(hasHeadphones: Boolean) {
        if (headphonesConnected == hasHeadphones) return
        headphonesConnected = hasHeadphones
        applyPreferences()
    }

    private fun applyPreferences() {
        val bassStrength = preferences.getInt(KEY_BASS, 0).coerceIn(0, 100)
        val loudnessGainMb = preferences.getInt(KEY_LOUDNESS, 0).coerceIn(0, MAX_LOUDNESS_GAIN_MB)
        val preset = preferences.getString(KEY_PRESET, PRESET_ORIGINAL) ?: PRESET_ORIGINAL
        val speakerClarity = preferences.getBoolean(KEY_SPEAKER_CLARITY, false)
        val customEqualizer = preferences.getBoolean(KEY_EQ_CUSTOM, false)
        val activePreset = when {
            !headphonesConnected && speakerClarity -> PRESET_SPEAKER
            customEqualizer -> PRESET_CUSTOM
            else -> preset
        }

        val wantsEqualizer = activePreset != PRESET_ORIGINAL
        val wantsBass = bassStrength > 0
        val wantsLoudness = loudnessGainMb > 0

        if (!wantsEqualizer && !wantsBass && !wantsLoudness) {
            disableEffects()
            return
        }

        ensureEffects()
        applyEqualizer(activePreset, wantsEqualizer)
        applyBassBoost(bassStrength)
        applyLoudnessBoost(loudnessGainMb)
    }

    private fun ensureEffects() {
        if (effectsInitialized) return
        effectsInitialized = true
        equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
        loudnessEnhancer = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()
    }

    private fun applyEqualizer(preset: String, enabled: Boolean) {
        val effect = equalizer ?: return
        runCatching {
            if (!effect.hasControl()) return
            val range = effect.bandLevelRange
            val minimum = range[0].toInt()
            val maximum = range[1].toInt()
            for (index in 0 until effect.numberOfBands.toInt()) {
                val frequencyHz = effect.getCenterFreq(index.toShort()) / 1_000
                val requestedGain = if (preset == PRESET_CUSTOM) {
                    customEqualizerGain(frequencyHz)
                } else {
                    equalizerGain(preset, frequencyHz)
                }
                val gainMb = requestedGain.coerceIn(minimum, maximum)
                effect.setBandLevel(index.toShort(), gainMb.toShort())
            }
            effect.enabled = enabled
        }
    }

    private fun equalizerGain(preset: String, frequencyHz: Int): Int = when (preset) {
        PRESET_WARM -> when {
            frequencyHz < 150 -> 150
            frequencyHz < 500 -> 80
            frequencyHz >= 8_000 -> -50
            else -> 0
        }
        PRESET_VOCAL -> when {
            frequencyHz < 150 -> -100
            frequencyHz in 500..4_000 -> 150
            frequencyHz >= 8_000 -> 30
            else -> 0
        }
        PRESET_BASS -> when {
            frequencyHz < 150 -> 250
            frequencyHz < 500 -> 130
            frequencyHz >= 8_000 -> -40
            else -> 0
        }
        PRESET_BRIGHT -> when {
            frequencyHz < 150 -> -50
            frequencyHz in 1_000..8_000 -> 140
            frequencyHz > 8_000 -> 70
            else -> 0
        }
        PRESET_SPEAKER -> when {
            frequencyHz < 150 -> 70
            frequencyHz in 250..700 -> 40
            frequencyHz in 1_000..5_000 -> 110
            frequencyHz > 8_000 -> 30
            else -> 0
        }
        else -> 0
    }

    /** Interpolates the five user EQ points in log-frequency space for the device's actual bands. */
    private fun customEqualizerGain(frequencyHz: Int): Int {
        val frequencies = intArrayOf(60, 250, 1_000, 4_000, 12_000)
        val gains = intArrayOf(
            preferences.getInt(KEY_EQ_60, 0),
            preferences.getInt(KEY_EQ_250, 0),
            preferences.getInt(KEY_EQ_1000, 0),
            preferences.getInt(KEY_EQ_4000, 0),
            preferences.getInt(KEY_EQ_12000, 0)
        )
        if (frequencyHz <= frequencies.first()) return gains.first()
        if (frequencyHz >= frequencies.last()) return gains.last()

        val upper = frequencies.indexOfFirst { it >= frequencyHz }.coerceAtLeast(1)
        val lower = upper - 1
        val logLow = kotlin.math.ln(frequencies[lower].toDouble())
        val logHigh = kotlin.math.ln(frequencies[upper].toDouble())
        val fraction = (
            (kotlin.math.ln(frequencyHz.toDouble()) - logLow) / (logHigh - logLow)
        ).toFloat()
        return (gains[lower] + (gains[upper] - gains[lower]) * fraction).toInt()
    }

    private fun applyBassBoost(strength: Int) {
        val effect = bassBoost ?: return
        runCatching {
            if (!effect.hasControl()) return
            effect.setStrength((strength * 10).coerceIn(0, 1_000).toShort())
            effect.enabled = strength > 0
        }
    }

    private fun applyLoudnessBoost(gainMb: Int) {
        val effect = loudnessEnhancer ?: return
        runCatching {
            if (!effect.hasControl()) return
            effect.setTargetGain(gainMb)
            effect.enabled = gainMb > 0
        }
    }

    private fun disableEffects() {
        runCatching { equalizer?.enabled = false }
        runCatching { bassBoost?.enabled = false }
        runCatching { loudnessEnhancer?.enabled = false }
    }

    override fun close() {
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        disableEffects()
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
    }

    companion object {
        const val PREFERENCES_NAME = "sonara_audio"
        const val KEY_SPATIAL = "headphone_spatial"
        const val KEY_BASS = "bass_strength"
        const val KEY_LOUDNESS = "loudness_gain_mb"
        const val KEY_PRESET = "equalizer_preset"
        const val KEY_SPEAKER_CLARITY = "speaker_clarity"
        const val KEY_EQ_CUSTOM = "equalizer_custom_enabled"
        const val KEY_EQ_60 = "equalizer_60hz_mb"
        const val KEY_EQ_250 = "equalizer_250hz_mb"
        const val KEY_EQ_1000 = "equalizer_1khz_mb"
        const val KEY_EQ_4000 = "equalizer_4khz_mb"
        const val KEY_EQ_12000 = "equalizer_12khz_mb"

        const val PRESET_ORIGINAL = "original"
        const val PRESET_WARM = "warm"
        const val PRESET_VOCAL = "vocal"
        const val PRESET_BASS = "bass"
        const val PRESET_BRIGHT = "bright"
        const val PRESET_CUSTOM = "custom"
        private const val PRESET_SPEAKER = "speaker"
        private const val MAX_LOUDNESS_GAIN_MB = 400
    }
}
