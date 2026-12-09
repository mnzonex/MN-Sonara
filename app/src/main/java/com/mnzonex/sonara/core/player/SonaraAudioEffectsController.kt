package com.mnzonex.sonara.core.player

import android.content.Context
import android.content.SharedPreferences
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer

/**
 * Optional effects attached only to Sonara's Media3 audio session.
 * Every control defaults to the original, unprocessed audio. Device DSPs that do not
 * expose an effect or grant control are handled gracefully.
 */
internal class SonaraAudioEffectsController(
    context: Context,
    private val audioSessionId: Int
) : AutoCloseable {

    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var effectsInitialized = false
    private var headphonesConnected = false

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_SPATIAL || key == KEY_BASS || key == KEY_PRESET ||
            key == KEY_SPEAKER_CLARITY || key == KEY_LOUDNESS
        ) {
            applyPreferences()
        }
    }

    init {
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        // Apply persisted choices when the playback service is recreated. This also makes
        // settings survive process death without waiting for another toggle or route event.
        applyPreferences()
    }

    fun updateOutputRoute(hasHeadphones: Boolean) {
        if (headphonesConnected == hasHeadphones) return
        headphonesConnected = hasHeadphones
        applyPreferences()
    }

    private fun applyPreferences() {
        val spatialEnabled = preferences.getBoolean(KEY_SPATIAL, false)
        val bassStrength = preferences.getInt(KEY_BASS, 0).coerceIn(0, 100)
        val loudnessGainMb = preferences.getInt(KEY_LOUDNESS, 0).coerceIn(0, MAX_LOUDNESS_GAIN_MB)
        val preset = preferences.getString(KEY_PRESET, PRESET_ORIGINAL) ?: PRESET_ORIGINAL
        val speakerClarity = preferences.getBoolean(KEY_SPEAKER_CLARITY, false)
        val activePreset = if (!headphonesConnected && speakerClarity) PRESET_SPEAKER else preset

        val wantsEqualizer = activePreset != PRESET_ORIGINAL
        val wantsBass = bassStrength > 0
        val wantsSpatial = spatialEnabled && headphonesConnected
        val wantsLoudness = loudnessGainMb > 0

        if (!wantsEqualizer && !wantsBass && !wantsSpatial && !wantsLoudness) {
            disableEffects()
            return
        }

        ensureEffects()
        applyEqualizer(activePreset, wantsEqualizer)
        applyBassBoost(bassStrength)
        applyVirtualizer(wantsSpatial)
        applyLoudnessBoost(loudnessGainMb)
    }

    private fun ensureEffects() {
        if (effectsInitialized) return
        effectsInitialized = true
        equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()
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
                val gainMb = equalizerGain(preset, frequencyHz).coerceIn(minimum, maximum)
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

    private fun applyBassBoost(strength: Int) {
        val effect = bassBoost ?: return
        runCatching {
            if (!effect.hasControl()) return
            effect.setStrength((strength * 10).coerceIn(0, 1_000).toShort())
            effect.enabled = strength > 0
        }
    }

    private fun applyVirtualizer(enabled: Boolean) {
        val effect = virtualizer ?: return
        runCatching {
            if (!effect.hasControl()) return
            // Android's virtualizer widens the headphone image; it is not a rotating-pan
            // trick and is never applied to the built-in phone speaker.
            effect.setStrength(SPATIAL_STRENGTH)
            effect.enabled = enabled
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
        runCatching { virtualizer?.enabled = false }
        runCatching { loudnessEnhancer?.enabled = false }
    }

    override fun close() {
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        disableEffects()
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }

    companion object {
        const val PREFERENCES_NAME = "sonara_audio"
        const val KEY_SPATIAL = "headphone_spatial"
        const val KEY_BASS = "bass_strength"
        const val KEY_LOUDNESS = "loudness_gain_mb"
        const val KEY_PRESET = "equalizer_preset"
        const val KEY_SPEAKER_CLARITY = "speaker_clarity"

        const val PRESET_ORIGINAL = "original"
        const val PRESET_WARM = "warm"
        const val PRESET_VOCAL = "vocal"
        const val PRESET_BASS = "bass"
        const val PRESET_BRIGHT = "bright"
        private const val PRESET_SPEAKER = "speaker"
        private const val SPATIAL_STRENGTH = 700.toShort()
        private const val MAX_LOUDNESS_GAIN_MB = 400
    }
}
