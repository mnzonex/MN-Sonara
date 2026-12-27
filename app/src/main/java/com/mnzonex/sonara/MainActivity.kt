package com.mnzonex.sonara

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mnzonex.sonara.core.designsystem.theme.SonaraTheme
import com.mnzonex.sonara.feature.home.HomeViewModel
import com.mnzonex.sonara.feature.home.HomeViewModelFactory
import com.mnzonex.sonara.feature.navigation.SonaraAppShell
import com.mnzonex.sonara.feature.onboarding.WelcomeFlow
import com.mnzonex.sonara.feature.update.AppUpdateInfo
import com.mnzonex.sonara.feature.update.AppUpdateManager
import com.mnzonex.sonara.feature.update.InstallerResult
import com.mnzonex.sonara.feature.update.UpdateCheckResult
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Draw the Aurora backdrop behind transparent system bars on modern Android.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            val preferences = remember {
                getSharedPreferences("sonara_appearance", MODE_PRIVATE)
            }
            var darkTheme by remember {
                mutableStateOf(preferences.getBoolean("dark_theme", true))
            }
            val onboardingPreferences = remember {
                getSharedPreferences("sonara_onboarding", MODE_PRIVATE)
            }
            var welcomeComplete by remember {
                val packageInfo = packageManager.getPackageInfo(packageName, 0)
                val isFreshInstall = packageInfo.firstInstallTime == packageInfo.lastUpdateTime
                mutableStateOf(
                    onboardingPreferences.getBoolean("welcome_complete", false) || !isFreshInstall
                )
            }
            // The application builds its container on Dispatchers.IO and publishes it
            // once ready. Collecting this state keeps database/client construction off the UI thread.
            val appContainer by (application as SonaraApplication).containerState.collectAsStateWithLifecycle()

            SonaraTheme(darkTheme = darkTheme) {
                SideEffect {
                    WindowInsetsControllerCompat(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !darkTheme
                        isAppearanceLightNavigationBars = !darkTheme
                    }
                }
                val container = appContainer
                if (container == null) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "SONARA",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 4.sp
                        )
                    }
                } else if (!welcomeComplete) {
                    WelcomeFlow(onComplete = { welcomeComplete = true })
                } else {
                    val homeViewModel: HomeViewModel = viewModel(
                        factory = HomeViewModelFactory(container)
                    )
                    SonaraAppShell(
                        viewModel = homeViewModel,
                        youtubeMusicProvider = container.youtubeMusicCatalogProvider,
                        lyricsRepository = container.lyricsRepository,
                        darkTheme = darkTheme,
                        onDarkThemeChange = { enabled ->
                            darkTheme = enabled
                            preferences.edit().putBoolean("dark_theme", enabled).apply()
                        }
                    )
                }
                AutoUpdatePrompt(enabled = container != null && welcomeComplete)
            }
        }
    }
}

@Composable
private fun AutoUpdatePrompt(enabled: Boolean) {
    val context = LocalContext.current
    val updater = remember(context) { AppUpdateManager(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var downloadBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }

    LaunchedEffect(enabled, BuildConfig.APPLICATION_ID) {
        if (!enabled || BuildConfig.APPLICATION_ID != "com.mnzonex.sonara") return@LaunchedEffect
        val preferences = context.getSharedPreferences("sonara_update_checks", 0)
        val now = System.currentTimeMillis()
        val lastCheck = preferences.getLong("last_check", 0L)
        if (now - lastCheck < 24L * 60L * 60L * 1000L) return@LaunchedEffect

        when (val result = updater.checkForUpdate()) {
            is UpdateCheckResult.Available -> {
                preferences.edit().putLong("last_check", now).apply()
                availableUpdate = result.update
            }
            UpdateCheckResult.UpToDate -> preferences.edit().putLong("last_check", now).apply()
            is UpdateCheckResult.Failed -> {
                // Avoid repeated requests on every launch during an outage or before the first release.
                preferences.edit().putLong("last_check", now - 18L * 60L * 60L * 1000L).apply()
            }
        }
    }

    availableUpdate?.let { update ->
        AlertDialog(
            onDismissRequest = { availableUpdate = null },
            title = { Text("MN Sonara update") },
            text = {
                Text(
                    "Version " + update.versionName + " is available.\n\n" +
                        update.notes.take(600) +
                        if (statusMessage.isNotBlank()) "\n\n" + statusMessage else ""
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !downloadBusy,
                    onClick = {
                        scope.launch {
                            downloadBusy = true
                            statusMessage = "Downloading the signed update…"
                            runCatching { updater.downloadApk(update) }
                                .onSuccess { apk ->
                                    statusMessage = when (updater.launchInstaller(apk)) {
                                        InstallerResult.STARTED -> "Opening Android's installer…"
                                        InstallerResult.PERMISSION_REQUIRED ->
                                            "Allow Sonara to install apps in Android settings, then tap Install again."
                                        InstallerResult.FAILED -> "Could not open Android's installer."
                                    }
                                }
                                .onFailure {
                                    statusMessage = it.message ?: "The update could not be downloaded."
                                }
                            downloadBusy = false
                        }
                    }
                ) {
                    Text(if (downloadBusy) "Downloading…" else "Download & install")
                }
            },
            dismissButton = {
                TextButton(onClick = { availableUpdate = null }) { Text("Later") }
            }
        )
    }
}
