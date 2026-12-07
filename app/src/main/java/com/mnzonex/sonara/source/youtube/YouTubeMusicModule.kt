package com.mnzonex.sonara.source.youtube

import com.mnzonex.sonara.source.youtube.innertube.InnerTube
import com.mnzonex.sonara.source.youtube.innertube.YouTubeMusic
import java.util.Locale
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/**
 * A process-wide YouTube Music catalogue client.
 *
 * Requests are bounded by timeouts and use a shared connection pool. No account
 * cookies or credentials are persisted by this module.
 */
class YouTubeMusicModule(
    locale: Locale = Locale.getDefault()
) {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    val api: InnerTube = InnerTube(
        http = httpClient,
        locale = locale
    )

    val music: YouTubeMusic = YouTubeMusic(api)

    val catalogProvider: YouTubeMusicCatalogProvider =
        YouTubeMusicCatalogProvider(music)
}

