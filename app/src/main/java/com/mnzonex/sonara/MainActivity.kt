package com.mnzonex.sonara

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mnzonex.sonara.core.designsystem.theme.SonaraTheme
import com.mnzonex.sonara.feature.home.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SonaraTheme {
                HomeScreen()
            }
        }
    }
}
