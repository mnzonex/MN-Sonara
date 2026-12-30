package com.mnzonex.sonara.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val MixerSurface = Color(0xFF17132D)
private val MixerAccent = Color(0xFFB794FF)
private val MixerMuted = Color(0xFFABA6C8)

@Composable
private fun MixerChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color(0xFF160D2B) else MixerMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) Brush.horizontalGradient(listOf(Color(0xFFB794FF), Color(0xFF5EEAD4))) else Brush.horizontalGradient(listOf(Color(0xFF282341), Color(0xFF211C38))))
            .border(1.dp, if (selected) Color.White.copy(0.35f) else Color.White.copy(0.08f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp)
    )
}

@Composable
private fun MixerControlCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MixerSurface.copy(alpha = 0.95f),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.075f))
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
internal fun BasicMixerControls(
    state: DesktopUiState,
    model: DesktopAppModel,
    onOpenAdvancedMixer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MixerControlCard("MASTER OUTPUT") {
            Text(
                "Master output  " + (clampMasterVolume(state.volume) * 100).roundToInt() + "%",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Slider(
                value = clampMasterVolume(state.volume),
                onValueChange = model::setVolume,
                valueRange = 0f..2f,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF5EEAD4),
                    activeTrackColor = MixerAccent,
                    inactiveTrackColor = Color(0xFF39324F)
                )
            )
            Text("Maximum output: 200%", color = MixerMuted, fontSize = 9.sp)
            if (state.volume > 1.25f) {
                Text("High volume may distort and can damage speakers or hearing.", color = Color(0xFFFFB4A8), fontSize = 10.sp)
            }
        }
        MixerControlCard("TONE & ENHANCEMENT") {
            Text("Bass boost  " + (state.bassBoost * 100).roundToInt() + "%", color = Color.White, fontSize = 10.sp)
            Slider(
                value = state.bassBoost,
                onValueChange = { model.setAudioEffects(bassBoost = it) },
                colors = SliderDefaults.colors(thumbColor = Color(0xFF5EEAD4), activeTrackColor = Color(0xFF5EEAD4))
            )
            Text("Volume lift  " + (state.volumeLift * 100).roundToInt() + "%", color = Color.White, fontSize = 10.sp)
            Slider(
                value = state.volumeLift,
                onValueChange = { model.setAudioEffects(volumeLift = it) },
                colors = SliderDefaults.colors(thumbColor = Color(0xFFFF7EB6), activeTrackColor = Color(0xFFFF7EB6))
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("8D audio (headphones)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text("Subtle stereo ambience", color = MixerMuted, fontSize = 9.sp)
                }
                Switch(
                    checked = state.spatializerEnabled,
                    onCheckedChange = { model.setAudioEffects(spatializer = it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF160D2B), checkedTrackColor = MixerAccent)
                )
            }
        }
    }
}
@Composable
internal fun AdvancedMixerWorkspace(
    state: DesktopUiState,
    model: DesktopAppModel,
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    Row(
        Modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF140D25), Color(0xFF090812), Color(0xFF0B1A23))))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            Modifier.weight(0.64f).fillMaxHeight(),
            color = Color(0xD916122E),
            shape = RoundedCornerShape(26.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.13f))
        ) {
            AdvancedMixer(
                state = state,
                model = model,
                onBack = onBack,
                onDone = onDone,
                modifier = Modifier.fillMaxSize()
            )
        }
        Surface(
            Modifier.weight(0.36f).fillMaxHeight(),
            color = Color(0xD916122E),
            shape = RoundedCornerShape(26.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.13f))
        ) {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("NOW PLAYING", color = MixerAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.25.sp)
                MiniNowPlaying(state, model, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun AdvancedMixer(
    state: DesktopUiState,
    model: DesktopAppModel,
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bands = remember { mutableStateListOf(*model.audioEngine.bands.toTypedArray()) }
    val names = listOf("60 Hz", "170 Hz", "310 Hz", "600 Hz", "1 kHz", "3 kHz", "6 kHz", "12 kHz", "14 kHz", "16 kHz")

    fun resetMixer() {
        names.indices.forEach { index ->
            bands[index] = 0f
            model.setBand(index, 0f)
        }
        model.setAudioEffects(
            preset = DesktopEqPreset.ORIGINAL,
            bassBoost = 0f,
            volumeLift = 0f,
            spatializer = false
        )
    }

    Column(
        modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF21183F), Color(0xFF12101F), Color(0xFF101B27))))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Keep navigation and actions outside the scrolling region so they never get clipped.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)) {
                Text("Back", color = MixerMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Advanced mixer", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Shape the sound while your player stays visible.", color = MixerMuted, fontSize = 10.sp, maxLines = 1)
            }
            TextButton(onClick = ::resetMixer, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)) {
                Text("Reset", color = MixerMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = onDone,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MixerAccent, contentColor = Color(0xFF160D2B)),
                shape = RoundedCornerShape(13.dp)
            ) { Text("Done", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DesktopEqPreset.entries.forEach { preset ->
                MixerChip(preset.label, state.equalizerPreset == preset) { model.setAudioEffects(preset = preset) }
            }
            MixerChip("8D", state.spatializerEnabled) { model.setAudioEffects(spatializer = !state.spatializerEnabled) }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MixerControlCard("OUTPUT MONITOR") {
                SpectrumBars(state, model, Modifier.fillMaxWidth().height(58.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when {
                            state.isPlaybackLoading -> "BUFFERING"
                            state.isPlaying -> "LIVE OUTPUT"
                            else -> "OUTPUT IDLE"
                        },
                        color = MixerMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("${(clampMasterVolume(state.volume) * 100).roundToInt()}%", color = Color(0xFF5EEAD4), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            MixerControlCard("MASTER OUTPUT") {
                Text("${(clampMasterVolume(state.volume) * 100).roundToInt()}%", color = MixerAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Slider(
                    value = clampMasterVolume(state.volume),
                    onValueChange = model::setVolume,
                    valueRange = 0f..2f,
                    colors = SliderDefaults.colors(thumbColor = Color(0xFF5EEAD4), activeTrackColor = MixerAccent, inactiveTrackColor = Color(0xFF39324F))
                )
                Text("Maximum output: 200%", color = MixerMuted, fontSize = 9.sp)
                if (state.volume > 1.25f) Text("High volume may distort and can damage speakers or hearing.", color = Color(0xFFFFB4A8), fontSize = 10.sp)
            }
            MixerControlCard("10-BAND EQUALIZER") {
                names.forEachIndexed { index, name ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(name, color = MixerMuted, fontSize = 10.sp, modifier = Modifier.width(48.dp))
                        Slider(
                            value = bands[index],
                            onValueChange = { bands[index] = it; model.setBand(index, it) },
                            valueRange = -12f..12f,
                            modifier = Modifier.weight(1f).height(28.dp),
                            colors = SliderDefaults.colors(thumbColor = MixerAccent, activeTrackColor = MixerAccent, inactiveTrackColor = Color(0xFF39324F))
                        )
                        Text("%+.0f dB".format(bands[index]), color = Color.White, fontSize = 9.sp, modifier = Modifier.width(42.dp))
                    }
                }
            }
            MixerControlCard("TONE & ENHANCEMENT") {
                Text("Bass boost  ${(state.bassBoost * 100).roundToInt()}%", color = Color.White, fontSize = 10.sp)
                Slider(state.bassBoost, { model.setAudioEffects(bassBoost = it) }, colors = SliderDefaults.colors(thumbColor = Color(0xFF5EEAD4), activeTrackColor = Color(0xFF5EEAD4)))
                Text("Volume lift  ${(state.volumeLift * 100).roundToInt()}%", color = Color.White, fontSize = 10.sp)
                Slider(state.volumeLift, { model.setAudioEffects(volumeLift = it) }, colors = SliderDefaults.colors(thumbColor = Color(0xFFFF7EB6), activeTrackColor = Color(0xFFFF7EB6)))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("8D audio (headphones)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("Subtle stereo ambience", color = MixerMuted, fontSize = 9.sp)
                    }
                    Switch(
                        checked = state.spatializerEnabled,
                        onCheckedChange = { model.setAudioEffects(spatializer = it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF160D2B), checkedTrackColor = MixerAccent)
                    )
                }
            }
        }
    }
}
