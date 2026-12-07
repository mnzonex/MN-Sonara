package com.mnzonex.sonara

import android.app.Application
import com.mnzonex.sonara.di.AppContainer

class SonaraApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
