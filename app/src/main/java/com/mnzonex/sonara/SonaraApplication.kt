package com.mnzonex.sonara

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.mnzonex.sonara.di.AppContainer
import com.mnzonex.sonara.source.youtube.stream.NewPipeDownloader
import java.io.File

class SonaraApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            MemoryCache.Builder(this@SonaraApplication)
                .maxSizePercent(0.08)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(File(cacheDir, "sonara-artwork-cache"))
                .maxSizeBytes(96L * 1024L * 1024L)
                .build()
        }
        .crossfade(false)
        .build()

    override fun onCreate() {
        super.onCreate()
        NewPipeDownloader.playerDir = File(cacheDir, "youtube-player")
        container = AppContainer(this)
    }
}
