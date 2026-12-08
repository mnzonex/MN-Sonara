package com.mnzonex.sonara

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mnzonex.sonara.core.designsystem.theme.SonaraTheme
import com.mnzonex.sonara.feature.home.HomeViewModel
import com.mnzonex.sonara.feature.home.HomeViewModelFactory
import com.mnzonex.sonara.feature.navigation.SonaraAppShell

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
                SonaraAppShell(
                    viewModel = homeViewModel,
                    youtubeMusicProvider = appContainer.youtubeMusicCatalogProvider,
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
