package com.mnzonex.sonara.source.youtube

import com.mnzonex.sonara.source.youtube.innertube.InnerTube
import com.mnzonex.sonara.source.youtube.innertube.YouTubeMusic
import com.mnzonex.sonara.source.youtube.stream.StreamResolver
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
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        // Catalogue lookups must settle before the UI retry/empty state is shown.
        // Audio streaming uses the separate streamingHttpClient below.
        .callTimeout(7, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    val api: InnerTube = InnerTube(
        http = httpClient,
        locale = locale
    )

    val music: YouTubeMusic = YouTubeMusic(api)

    /** Stream extraction has a bounded timeout separate from catalogue and long audio requests. */
    val resolverHttpClient: OkHttpClient = httpClient.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    /** NewPipe + YouTube InnerTube fallbacks for actual audio streams. */
    val streamResolver: StreamResolver = StreamResolver(resolverHttpClient)

    /** Long-lived audio reads must not inherit the short API call timeout. */
    val streamingHttpClient: OkHttpClient = httpClient.newBuilder()
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    val catalogProvider: YouTubeMusicCatalogProvider =
        YouTubeMusicCatalogProvider(music)
}

