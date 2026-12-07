package com.mnzonex.sonara

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mnzonex.sonara.core.designsystem.theme.SonaraTheme
import com.mnzonex.sonara.feature.home.HomeScreen
import com.mnzonex.sonara.feature.home.HomeViewModel
import com.mnzonex.sonara.feature.home.HomeViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appContainer = (application as SonaraApplication).container
        setContent {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModelFactory(appContainer)
            )
            SonaraTheme {
                HomeScreen(
                    viewModel = homeViewModel,
                    youtubeMusicProvider = appContainer.youtubeMusicCatalogProvider
                )
            }
        }
    }
}
