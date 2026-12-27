package com.mnzonex.sonara.feature.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.ui.res.painterResource
import com.mnzonex.sonara.R
import com.mnzonex.sonara.core.designsystem.theme.GlassChip
import com.mnzonex.sonara.core.designsystem.theme.GlassGlyphButton
import com.mnzonex.sonara.core.designsystem.theme.GlassPanel
import com.mnzonex.sonara.core.designsystem.theme.SonaraGlyph
import com.mnzonex.sonara.core.designsystem.theme.SonaraGradients
import com.mnzonex.sonara.core.designsystem.theme.SonaraPalette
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.mnzonex.sonara.feature.update.AppUpdateSettingsContent
import kotlin.math.roundToInt

private enum class SettingsPage { MAIN, ABOUT }

private enum class ListeningPeriod(val label: String) {
    TODAY("Last 24 hours"),
    THIS_MONTH("This month"),
    THIS_YEAR("This year"),
    LIFETIME("Lifetime")
}

@Composable
fun SettingsTab(
    viewModel: HomeViewModel,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    var page by remember { mutableStateOf(SettingsPage.MAIN) }
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listeningStats by viewModel.listeningTimeStats.collectAsStateWithLifecycle()
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val hasPermission = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    val hasNotificationPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (page != SettingsPage.MAIN) {
                GlassGlyphButton(
                    onClick = { page = SettingsPage.MAIN },
                    glyph = "back",
                    size = 44.dp,
                    glyphSize = 20.dp
                )
                Spacer(Modifier.width(14.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "PREFERENCES",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )
                Text(
                    if (page == SettingsPage.MAIN) "Settings" else "About Sonara",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.0).sp
                )
            }
        }

        if (page == SettingsPage.MAIN) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(SonaraGradients.Brand)
                    .clickable { page = SettingsPage.ABOUT }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.sonara_brandmark),
                            contentDescription = "Sonara",
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text("MN Sonara", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Music for your moment",
                            color = Color.White.copy(alpha = 0.82f),
                            fontSize = 13.sp
                        )
                        Text(
                            "v${BuildConfig.VERSION_NAME}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    SonaraGlyph("chevron_right", Color.White, 22.dp)
                }
            }
            ListeningAnalyticsCard(
                todayMs = listeningStats.todayMs,
                monthMs = listeningStats.monthMs,
                yearMs = listeningStats.yearMs,
                lifetimeMs = listeningStats.lifetimeMs
            )
        }

        when (page) {
            SettingsPage.MAIN -> {
                SettingsSection("DEVICE LIBRARY") {
                    SettingsActionRow(
                        glyph = "music",
                        accent = SonaraPalette.Violet,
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
                    GlassChip(
                        label = if (hasPermission) "Manage permissions" else "Grant music access",
                        selected = !hasPermission,
                        onClick = { runCatching { context.startActivity(settingsIntent) } },
                        compact = true
                    )
                }

                SettingsSection("NOTIFICATIONS") {
                    SettingsActionRow(
                        glyph = "download",
                        accent = SonaraPalette.Mint,
                        title = "Download progress",
                        description = if (hasNotificationPermission) {
                            "Song names and download progress can appear in notifications"
                        } else {
                            "Allow notifications to follow downloads from the status bar"
                        },
                        trailing = if (hasNotificationPermission) "ON" else "OFF",
                        onClick = { runCatching { context.startActivity(settingsIntent) } }
                    )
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

                SettingsSection("ABOUT") {
                    SettingsActionRow(
                        glyph = "related",
                        accent = SonaraPalette.Fuchsia,
                        title = "MN Sonara",
                        description = "Version ${BuildConfig.VERSION_NAME} · MN ZONEX Dev",
                        trailing = ">",
                        onClick = { page = SettingsPage.ABOUT }
                    )
                }

                SettingsSection("APP UPDATES") {
                    AppUpdateSettingsContent()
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
                        glyph = "related",
                        accent = SonaraPalette.Fuchsia,
                        title = "Developer",
                        description = "MN ZONEX Dev",
                        trailing = " "
                    )
                    SettingsActionRow(
                        glyph = "settings",
                        accent = SonaraPalette.Cyan,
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
private fun ListeningAnalyticsCard(
    todayMs: Long,
    monthMs: Long,
    yearMs: Long,
    lifetimeMs: Long
) {
    var selectedPeriod by remember { mutableStateOf(ListeningPeriod.TODAY) }
    var periodMenuExpanded by remember { mutableStateOf(false) }
    val selectedDuration = when (selectedPeriod) {
        ListeningPeriod.TODAY -> todayMs
        ListeningPeriod.THIS_MONTH -> monthMs
        ListeningPeriod.THIS_YEAR -> yearMs
        ListeningPeriod.LIFETIME -> lifetimeMs
    }
    val colors = MaterialTheme.colorScheme

    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "YOUR LISTENING",
                        color = colors.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.35.sp
                    )
                    Text(
                        "Time with Sonara",
                        color = colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                SonaraGlyph("waveform", colors.primary, 23.dp)
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = true,
                    onClick = { periodMenuExpanded = true },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(selectedPeriod.label, maxLines = 1)
                            Spacer(Modifier.width(5.dp))
                            Text("▾", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                )
                DropdownMenu(
                    expanded = periodMenuExpanded,
                    onDismissRequest = { periodMenuExpanded = false }
                ) {
                    ListeningPeriod.entries.forEach { period ->
                        DropdownMenuItem(
                            text = { Text(period.label) },
                            onClick = {
                                selectedPeriod = period
                                periodMenuExpanded = false
                            }
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surfaceVariant.copy(alpha = 0.58f))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    selectedPeriod.label.uppercase(),
                    color = colors.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.15.sp
                )
                Text(
                    formatListeningDuration(selectedDuration),
                    color = colors.onSurface,
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                "Includes local and online music played while Sonara is running.",
                color = colors.onSurfaceVariant,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}

private fun formatListeningDuration(durationMs: Long): String {
    val totalMinutes = ((durationMs.coerceAtLeast(0L) + 30_000L) / 60_000L)
    val totalHours = totalMinutes / 60L
    val totalDays = totalHours / 24L
    return when {
        totalDays >= 365L -> {
            val years = totalDays / 365L
            val months = (totalDays % 365L) * 12L / 365L
            if (months > 0L) "$years yr $months mo" else "$years yr"
        }
        totalDays > 0L -> {
            val remainingHours = totalHours % 24L
            if (remainingHours > 0L) "$totalDays d $remainingHours h" else "$totalDays d"
        }
        totalHours > 0L -> {
            val remainingMinutes = totalMinutes % 60L
            if (remainingMinutes > 0L) "$totalHours h $remainingMinutes min" else "$totalHours h"
        }
        else -> "$totalMinutes min"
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
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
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
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(44.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(accent),
            contentAlignment = Alignment.Center
        ) {
            SonaraGlyph(glyph, Color.White, 22.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        when {
            trailing == ">" -> SonaraGlyph("chevron_right", MaterialTheme.colorScheme.onSurfaceVariant, 20.dp)
            trailing.isNotBlank() -> Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (trailing == "ON") MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    trailing,
                    color = if (trailing == "ON") MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ThemeChoice(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isDarkPreview = label == "Dark"
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .then(
                if (selected) Modifier.border(2.dp, SonaraGradients.Brand, shape)
                else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (isDarkPreview) Color(0xFF0B0919) else Color(0xFFF6F3FF))
                .padding(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier.fillMaxWidth(0.6f).height(8.dp).clip(RoundedCornerShape(4.dp))
                        .background(SonaraGradients.Brand)
                )
                Box(
                    Modifier.fillMaxWidth(0.9f).height(7.dp).clip(RoundedCornerShape(4.dp))
                        .background(if (isDarkPreview) Color(0xFF2B2750) else Color(0xFFD9D2F2))
                )
                Box(
                    Modifier.fillMaxWidth(0.45f).height(7.dp).clip(RoundedCornerShape(4.dp))
                        .background(if (isDarkPreview) Color(0xFF2B2750) else Color(0xFFD9D2F2))
                )
            }
        }
        Text(
            label,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}