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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnzonex.sonara.BuildConfig
import com.mnzonex.sonara.R
import com.mnzonex.sonara.core.designsystem.theme.GlassPanel
import com.mnzonex.sonara.feature.home.HomeViewModel

private enum class SettingsPage { MAIN, ABOUT }

@Composable
fun SettingsTab(
    viewModel: HomeViewModel,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    var page by remember { mutableStateOf(SettingsPage.MAIN) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val state by viewModel.uiState.collectAsState()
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
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (page != SettingsPage.MAIN) {
                TextButton(onClick = { page = SettingsPage.MAIN }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            painterResource(R.drawable.ph_caret_left),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Settings")
                    }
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
                if (page == SettingsPage.MAIN) "Make your listening experience yours."
                else "Music for your moment.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }

        when (page) {
            SettingsPage.MAIN -> {
                SettingsSection("DEVICE LIBRARY") {
                    SettingsActionRow(
                        icon = R.drawable.ph_device_mobile,
                        accent = Color(0xFF78C8E8),
                        title = "Music and audio access",
                        description = if (hasPermission && state.hasAudioAccess) {
                            "${state.tracks.size} songs available on this device"
                        } else {
                            "Open Android settings to manage music permission"
                        },
                        trailing = if (hasPermission) "Allowed" else "Set up",
                        onClick = { runCatching { context.startActivity(settingsIntent) } }
                    )
                }

                SettingsSection("NOTIFICATIONS") {
                    SettingsActionRow(
                        icon = R.drawable.ph_download_simple,
                        accent = Color(0xFF83D3C5),
                        title = "Download progress",
                        description = if (hasNotificationPermission) {
                            "Song names and download progress can appear in notifications"
                        } else {
                            "Allow notifications to follow downloads from the status bar"
                        },
                        trailing = if (hasNotificationPermission) "Allowed" else "Set up",
                        onClick = { runCatching { context.startActivity(settingsIntent) } }
                    )
                }

                SettingsSection("APPEARANCE") {
                    Text(
                        "Theme",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Choose the look that feels right.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.76f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ThemeChoice(
                                label = "Light",
                                icon = R.drawable.ph_palette,
                                selected = !darkTheme,
                                modifier = Modifier.weight(1f)
                            ) { onDarkThemeChange(false) }
                            ThemeChoice(
                                label = "Dark",
                                icon = R.drawable.ph_moon,
                                selected = darkTheme,
                                modifier = Modifier.weight(1f)
                            ) { onDarkThemeChange(true) }
                        }
                    }
                }

                SettingsSection("ABOUT") {
                    SettingsActionRow(
                        icon = R.drawable.ph_music_note,
                        accent = Color(0xFFBDAAFF),
                        title = "MN Sonara",
                        description = "Version ${BuildConfig.VERSION_NAME} · MN ZONEX Dev",
                        trailing = "›",
                        onClick = { page = SettingsPage.ABOUT }
                    )
                }

                Text(
                    "Your local music stays on this device. Online music needs an internet connection.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }

            SettingsPage.ABOUT -> {
                SettingsSection("MN SONARA") {
                    Text(
                        "Your local music library and online music discovery, brought together in one player.",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                    SettingsActionRow(
                        icon = R.drawable.ph_music_note,
                        accent = Color(0xFFBDAAFF),
                        title = "Developer",
                        description = "MN ZONEX Dev",
                        trailing = ""
                    )
                    SettingsActionRow(
                        icon = R.drawable.ph_check_circle,
                        accent = Color(0xFF83D3C5),
                        title = "App version",
                        description = BuildConfig.VERSION_NAME,
                        trailing = ""
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.25.sp
        )
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            borderAlpha = 0.18f,
            elevation = 3.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) { content() }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: Int,
    accent: Color,
    title: String,
    description: String,
    trailing: String,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(21.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp)
        }
        if (trailing.isNotBlank() && trailing != "›") {
            Text(
                trailing,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (trailing == "›") {
            Icon(
                painterResource(R.drawable.ph_caret_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ThemeChoice(
    label: String,
    icon: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(13.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.42f) else Color.Transparent
        ),
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp)
            )
            Text(
                label,
                modifier = Modifier.padding(start = 7.dp),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
