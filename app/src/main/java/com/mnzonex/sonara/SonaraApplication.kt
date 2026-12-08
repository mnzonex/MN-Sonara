package com.mnzonex.sonara

import android.app.Application
import com.mnzonex.sonara.di.AppContainer
import com.mnzonex.sonara.source.youtube.stream.NewPipeDownloader
import java.io.File

class SonaraApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        NewPipeDownloader.playerDir = File(cacheDir, "youtube-player")
        container = AppContainer(this)
    }
}
