package com.mnzonex.sonara

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mnzonex.sonara.core.designsystem.theme.SonaraTheme
import com.mnzonex.sonara.feature.home.HomeViewModel
import com.mnzonex.sonara.feature.home.HomeViewModelFactory
import com.mnzonex.sonara.feature.navigation.SonaraAppShell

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

        val appContainer = (application as SonaraApplication).container
        setContent {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModelFactory(appContainer)
            )
            val preferences = remember {
                getSharedPreferences("sonara_appearance", MODE_PRIVATE)
            }
            var darkTheme by remember {
                mutableStateOf(preferences.getBoolean("dark_theme", true))
            }

            SonaraTheme(darkTheme = darkTheme) {
                SideEffect {
                    WindowInsetsControllerCompat(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !darkTheme
                        isAppearanceLightNavigationBars = !darkTheme
                    }
                }
                SonaraAppShell(
                    viewModel = homeViewModel,
                    youtubeMusicProvider = appContainer.youtubeMusicCatalogProvider,
                    lyricsRepository = appContainer.lyricsRepository,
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
