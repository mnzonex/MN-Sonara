package com.mnzonex.sonara.feature.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnzonex.sonara.BuildConfig
import com.mnzonex.sonara.feature.home.HomeViewModel
import com.mnzonex.sonara.core.player.SonaraAudioEffectsController
import kotlin.math.roundToInt

private enum class SettingsPage { MAIN, ABOUT }

@Composable
fun SettingsTab(
    viewModel: HomeViewModel,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    var page by remember { mutableStateOf(SettingsPage.MAIN) }
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val hasPermission = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    val audioPreferences = remember(context) {
        context.getSharedPreferences(SonaraAudioEffectsController.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE)
    }
    var spatialAudio by remember(audioPreferences) {
        mutableStateOf(audioPreferences.getBoolean(SonaraAudioEffectsController.KEY_SPATIAL, false))
    }
    var speakerClarity by remember(audioPreferences) {
        mutableStateOf(audioPreferences.getBoolean(SonaraAudioEffectsController.KEY_SPEAKER_CLARITY, false))
    }
    var bassStrength by remember(audioPreferences) {
        mutableFloatStateOf(audioPreferences.getInt(SonaraAudioEffectsController.KEY_BASS, 0).toFloat())
    }
    var loudnessGainDb by remember(audioPreferences) {
        mutableFloatStateOf(audioPreferences.getInt(SonaraAudioEffectsController.KEY_LOUDNESS, 0) / 100f)
    }
    var equalizerPreset by remember(audioPreferences) {
        mutableStateOf(audioPreferences.getString(SonaraAudioEffectsController.KEY_PRESET, SonaraAudioEffectsController.PRESET_ORIGINAL)
            ?: SonaraAudioEffectsController.PRESET_ORIGINAL)
    }
    val equalizerPresets = listOf(
        SonaraAudioEffectsController.PRESET_ORIGINAL to "Original",
        SonaraAudioEffectsController.PRESET_WARM to "Warm",
        SonaraAudioEffectsController.PRESET_VOCAL to "Vocal",
        SonaraAudioEffectsController.PRESET_BASS to "Bass",
        SonaraAudioEffectsController.PRESET_BRIGHT to "Bright"
    )
    val settingsIntent = remember(context) {
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (page != SettingsPage.MAIN) {
                TextButton(onClick = { page = SettingsPage.MAIN }) {
                    Text("‹  Settings")
                }
            }
            Text(
                if (page == SettingsPage.MAIN) "Settings" else "About Sonara",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.9).sp
            )
            Text(
                if (page == SettingsPage.MAIN) "A calmer way to make Sonara yours."
                else "Music for your moment.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }

        when (page) {
            SettingsPage.MAIN -> {
                SettingsSection("DEVICE LIBRARY") {
                    SettingsActionRow(
                        glyph = "♫",
                        accent = Color(0xFFBDAAFF),
                        title = "Music and audio",
                        description = if (hasPermission && state.hasAudioAccess) {
                            "${state.tracks.size} songs found on this device"
                        } else if (hasPermission) {
                            "Access is enabled for music stored on this device"
                        } else {
                            "Allow access to show music stored on your phone"
                        },
                        trailing = if (hasPermission) "ON" else "OFF",
                        onClick = { runCatching { context.startActivity(settingsIntent) } }
                    )
                    OutlinedButton(
                        onClick = { runCatching { context.startActivity(settingsIntent) } },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(if (hasPermission) "Manage permissions" else "Grant music access") }
                }

                SettingsSection("APPEARANCE") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "Theme",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Choose how Sonara looks on this device",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        ThemeChoice("Dark", selected = darkTheme, modifier = Modifier.weight(1f)) {
                            onDarkThemeChange(true)
                        }
                        ThemeChoice("Light", selected = !darkTheme, modifier = Modifier.weight(1f)) {
                            onDarkThemeChange(false)
                        }
                    }
                }

                SettingsSection("SOUND") {
                    SoundToggleRow(
                        title = "8D / headphone spatial",
                        description = "Adds a wider soundstage on headphones. Never applies to the phone speaker.",
                        checked = spatialAudio,
                        onCheckedChange = {
                            spatialAudio = it
                            audioPreferences.edit().putBoolean(SonaraAudioEffectsController.KEY_SPATIAL, it).apply()
                        }
                    )
                    SectionDivider()
                    SoundToggleRow(
                        title = "Speaker clarity",
                        description = "A gentle presence tune for the built-in phone speaker. Suspended when headphones are connected.",
                        checked = speakerClarity,
                        onCheckedChange = {
                            speakerClarity = it
                            audioPreferences.edit().putBoolean(SonaraAudioEffectsController.KEY_SPEAKER_CLARITY, it).apply()
                        }
                    )
                    SectionDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Volume lift",
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                String.format(java.util.Locale.ROOT, "+%.1f dB", loudnessGainDb),
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = loudnessGainDb,
                            onValueChange = { loudnessGainDb = it },
                            onValueChangeFinished = {
                                audioPreferences.edit().putInt(
                                    SonaraAudioEffectsController.KEY_LOUDNESS,
                                    (loudnessGainDb * 100f).roundToInt().coerceIn(0, 400)
                                ).apply()
                            },
                            valueRange = 0f..4f,
                            steps = 7
                        )
                        Text(
                            "Adds gain to quieter mixes; higher levels can compress peaks. 0 dB keeps the original level.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }
                    SectionDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Bass boost",
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${bassStrength.roundToInt()}%",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = bassStrength,
                            onValueChange = { bassStrength = it },
                            onValueChangeFinished = {
                                audioPreferences.edit().putInt(
                                    SonaraAudioEffectsController.KEY_BASS,
                                    bassStrength.roundToInt().coerceIn(0, 100)
                                ).apply()
                            },
                            valueRange = 0f..100f
                        )
                        Text(
                            "Leave at 0% for the original bass response.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Equalizer",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            equalizerPresets.forEach { (key, label) ->
                                FilterChip(
                                    selected = equalizerPreset == key,
                                    onClick = {
                                        equalizerPreset = key
                                        audioPreferences.edit()
                                            .putString(SonaraAudioEffectsController.KEY_PRESET, key)
                                            .apply()
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    Text(
                        "All effects start neutral. Availability and character depend on your phone's audio hardware.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }

                SettingsSection("ABOUT") {
                    SettingsActionRow(
                        glyph = "S",
                        accent = Color(0xFFBDAAFF),
                        title = "MN Sonara",
                        description = "Version ${BuildConfig.VERSION_NAME} · MN ZONEX Dev",
                        trailing = "›",
                        onClick = { page = SettingsPage.ABOUT }
                    )
                }

                Text(
                    "Your local music stays on your device. Online music needs an internet connection.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            SettingsPage.ABOUT -> {
                SettingsSection("MN SONARA") {
                    Text(
                        "Your local music library and online music discovery, brought together in one simple player.",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                    SectionDivider()
                    SettingsActionRow(
                        glyph = "S",
                        accent = Color(0xFFBDAAFF),
                        title = "Developer",
                        description = "MN ZONEX Dev",
                        trailing = " "
                    )
                    SettingsActionRow(
                        glyph = "v",
                        accent = Color(0xFF91D8CD),
                        title = "App version",
                        description = BuildConfig.VERSION_NAME,
                        trailing = " "
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) { content() }
        }
    }
}

@Composable
private fun SettingsActionRow(
    glyph: String,
    accent: Color,
    title: String,
    description: String,
    trailing: String,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier.size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(glyph, color = accent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        if (trailing.isNotBlank()) {
            Text(
                trailing,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SoundToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ThemeChoice(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}
