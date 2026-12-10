package com.mnzonex.sonara

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
            val appContainer by (application as SonaraApplication).containerState.collectAsState()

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
            }
        }
    }
}