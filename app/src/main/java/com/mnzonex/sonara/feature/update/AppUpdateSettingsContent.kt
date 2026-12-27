package com.mnzonex.sonara.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mnzonex.sonara.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AppUpdateSettingsContent() {
    val context = LocalContext.current
    val manager = remember(context) { AppUpdateManager(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val releaseBuild = BuildConfig.APPLICATION_ID == "com.mnzonex.sonara"
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var message by remember { mutableStateOf("") }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(
            if (releaseBuild) "Sonara checks GitHub for stable updates once a day. You can also check manually."
            else "Automatic updates are enabled in the signed release build.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        OutlinedButton(
            enabled = releaseBuild && !checking && !downloading,
            onClick = {
                scope.launch {
                    checking = true
                    message = "Checking GitHub Releases…"
                    when (val result = withContext(Dispatchers.IO) { manager.checkForUpdate() }) {
                        is UpdateCheckResult.Available -> {
                            update = result.update
                            message = "Version " + result.update.versionName + " is available."
                        }
                        UpdateCheckResult.UpToDate -> {
                            update = null
                            message = "You already have the latest version."
                        }
                        is UpdateCheckResult.Failed -> {
                            update = null
                            message = result.reason
                        }
                    }
                    checking = false
                }
            }
        ) { Text(if (checking) "Checking…" else "Check for updates") }

        update?.let { available ->
            Text(
                "MN Sonara " + available.versionName,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            if (available.notes.isNotBlank()) {
                Text(
                    available.notes.take(500),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
            OutlinedButton(
                enabled = !downloading,
                onClick = {
                    scope.launch {
                        downloading = true
                        message = "Downloading the signed update…"
                        runCatching { withContext(Dispatchers.IO) { manager.downloadApk(available) } }
                            .onSuccess { apk ->
                                message = when (manager.launchInstaller(apk)) {
                                    InstallerResult.STARTED -> "Opening Android's installer…"
                                    InstallerResult.PERMISSION_REQUIRED ->
                                        "Allow Sonara to install apps in Android settings, then tap Install update again."
                                    InstallerResult.FAILED -> "Could not open Android's installer."
                                }
                            }
                            .onFailure { message = it.message ?: "The update could not be downloaded." }
                        downloading = false
                    }
                }
            ) { Text(if (downloading) "Downloading…" else "Install update") }
        }
        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}
