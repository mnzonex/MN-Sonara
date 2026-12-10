package com.mnzonex.sonara

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.mnzonex.sonara.di.AppContainer
import com.mnzonex.sonara.source.youtube.stream.NewPipeDownloader
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow

class SonaraApplication : Application(), ImageLoaderFactory {
    @Volatile
    lateinit var container: AppContainer
        private set

    private val _containerState = MutableStateFlow<AppContainer?>(null)
    val containerState: StateFlow<AppContainer?> = _containerState.asStateFlow()
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
        // Keep image work off the UI thread and bound parallel work on lower-end phones.
        // Four fetches keep shelves filling quickly; two decoders avoid CPU contention.
        .fetcherDispatcher(Dispatchers.IO.limitedParallelism(4))
        .decoderDispatcher(Dispatchers.IO.limitedParallelism(2))
        .bitmapFactoryMaxParallelism(2)
        .crossfade(false)
        .build()

    override fun onCreate() {
        super.onCreate()
        NewPipeDownloader.playerDir = File(cacheDir, "youtube-player")

        // Database/HTTP/download dependency construction is not startup-critical.
        // Build it away from the main thread so the first Compose frame can appear sooner.
        applicationScope.launch {
            runCatching { AppContainer(this@SonaraApplication) }
                .onSuccess { ready ->
                    container = ready
                    _containerState.value = ready
                }
                .onFailure { error ->
                    android.util.Log.e("SonaraStartup", "App dependencies could not initialize", error)
                }
        }
    }
}
