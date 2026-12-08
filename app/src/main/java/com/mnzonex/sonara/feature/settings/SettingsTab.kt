package com.mnzonex.sonara.feature.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnzonex.sonara.BuildConfig
import com.mnzonex.sonara.core.designsystem.theme.GlassChip
import com.mnzonex.sonara.core.designsystem.theme.GlassPanel
import com.mnzonex.sonara.feature.home.HomeViewModel

private enum class SettingsPage {
    MAIN,
    ABOUT,
    OPEN_SOURCE
}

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
    val settingsIntent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (page != SettingsPage.MAIN) {
                TextButton(onClick = { page = SettingsPage.MAIN }) {
                    Text("‹  Settings")
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    when (page) {
                        SettingsPage.MAIN -> "Settings"
                        SettingsPage.ABOUT -> "About MN Sonara"
                        SettingsPage.OPEN_SOURCE -> "Open-source & licences"
                    },
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.95).sp
                )
                Text(
                    when (page) {
                        SettingsPage.MAIN -> "A few things to make Sonara yours."
                        SettingsPage.ABOUT -> "Music for your moment."
                        SettingsPage.OPEN_SOURCE -> "Third-party components and licences."
                    },
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
                    fontSize = 12.sp
                )
            }
        }

        when (page) {
            SettingsPage.MAIN -> {
                SettingsGroup(title = "DEVICE LIBRARY") {
                    SettingsLine(
                        title = "Music and audio access",
                        detail = if (hasPermission && state.hasAudioAccess) {
                            "Allowed | Songs on this device are available"
                        } else if (hasPermission) {
                            "Allowed | Refresh your library from here"
                        } else {
                            "Permission needed to show music stored on your phone"
                        },
                        trailing = if (hasPermission) "ON" else "OFF"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { runCatching { context.startActivity(settingsIntent) } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp)
                        ) { Text("Permissions") }
                        Button(
                            onClick = viewModel::refreshLibrary,
                            enabled = hasPermission && !state.isScanning,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp)
                        ) { Text(if (state.isScanning) "Updating…" else "Refresh library") }
                    }
                }

                SettingsGroup(title = "APPEARANCE") {
                    SettingsLine(
                        title = "Dark appearance",
                        detail = if (darkTheme) "Dark mode is on" else "Light mode is on",
                        trailing = if (darkTheme) "DARK" else "LIGHT"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        GlassChip(
                            label = "Dark",
                            selected = darkTheme,
                            onClick = { onDarkThemeChange(true) },
                            modifier = Modifier.weight(1f)
                        )
                        GlassChip(
                            label = "Light",
                            selected = !darkTheme,
                            onClick = { onDarkThemeChange(false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                SettingsGroup(title = "ABOUT") {
                    SettingsActionLine(
                        title = "MN Sonara",
                        detail = "Version ${BuildConfig.VERSION_NAME} | Built by MN ZONEX Dev",
                        onClick = { page = SettingsPage.ABOUT }
                    )
                    SettingsActionLine(
                        title = "Open-source & licences",
                        detail = "How third-party open-source components are used",
                        onClick = { page = SettingsPage.OPEN_SOURCE }
                    )
                }

                Text(
                    "Local music remains on your device. Online streams need an internet connection.",
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            SettingsPage.ABOUT -> {
                SettingsGroup(title = "THE APP") {
                    Text(
                        "MN Sonara is a personal music player built around your own music library and music discovery.",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        lineHeight = 22.sp
                    )
                    Text(
                        "Designed and developed by MN ZONEX Dev.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                    Text(
                        "Version ${BuildConfig.VERSION_NAME}",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                        fontSize = 11.sp
                    )
                }
                SettingsGroup(title = "COPYRIGHT") {
                    Text(
                        "© 2026 MN ZONEX Dev · MN Sonara. Third-party components retain their own copyrights and licence terms.",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 21.sp
                    )
                }
            }

            SettingsPage.OPEN_SOURCE -> {
                SettingsGroup(title = "THIRD-PARTY SOFTWARE") {
                    Text(
                        "YouTube Music catalogue and stream integration adapt open-source work from Hidara and NewPipe Extractor. Synchronized lyrics parsing and provider adapters also adapt Hidara modules. All upstream licences and attributions are retained in the source repository.",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 21.sp
                    )
                    Text(
                        "The project repository includes the applicable licence text and a third-party notices file identifying the upstream projects and the areas used.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        lineHeight = 20.sp
                    )
                    Text(
                        "Review LICENSE and THIRD_PARTY_NOTICES.md in the source repository before redistributing modified source or binaries.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        lineHeight = 20.sp
                    )
                }
                SettingsGroup(title = "SERVICE NOTE") {
                    Text(
                        "YouTube Music is an independently operated service. Sonara is not affiliated with or endorsed by YouTube or Google. Online endpoints and availability can change.",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp
        )
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(25.dp),
            borderAlpha = 0.20f,
            elevation = 7.dp
        ) {
            Column(
                Modifier.fillMaxWidth().padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) { content() }
        }
    }
}

@Composable
private fun SettingsLine(
    title: String,
    detail: String,
    trailing: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f), fontSize = 11.sp, lineHeight = 16.sp)
        }
        Text(
            trailing,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun SettingsActionLine(
    title: String,
    detail: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text("›", color = MaterialTheme.colorScheme.primary, fontSize = 21.sp)
        }
        Text(
            detail,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f),
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }
}
