package com.mnzonex.sonara.core.player

/*
 * The provider-routing/data-source pattern includes portions adapted from Hidara for Android
 * by NiMAA (FlinnZee): https://github.com/FlinnZee/hidara-android
 * Audited source snapshot: https://github.com/Shan-droid770/hidara-android/tree/fe91906652371a09a988582a0d86f496f0b85e19
 * Reworked for Sonara's stable media IDs, local URI passthrough and format-aware cache by
 * MN ZONEX Dev, 2026-12-14. Sonara modifications copyright (C) 2026 MN ZONEX Dev.
 * Licensed under GPL-3.0-only; see LICENSE and THIRD_PARTY_NOTICES.md.
 */

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.mnzonex.sonara.source.youtube.stream.NewPipeDownloader
import com.mnzonex.sonara.source.youtube.stream.StreamResolver
import okhttp3.OkHttpClient

/**
 * Routes Sonara's own ytm:// IDs to the resolver and disk cache.
 * Local content:// and file:// audio always goes through Android's default source.
 */
@UnstableApi
class SonaraMediaDataSourceFactory(
    context: Context,
    httpClient: OkHttpClient,
    private val cacheProvider: () -> Cache,
    private val resolver: StreamResolver,
    private val downloadedFileFor: (String) -> java.io.File? = { null }
) : DataSource.Factory {

    private val localFactory = DefaultDataSource.Factory(context)
    // Do not open the disk cache for local-only listening or during MediaSessionService startup.
    // The first remote source is created on Media3's playback/load path, not the UI thread.
    private val cache: Cache by lazy(LazyThreadSafetyMode.SYNCHRONIZED, cacheProvider)
    private val remoteFactory: CacheDataSource.Factory by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(
                ChunkedDataSourceFactory(
                    OkHttpDataSource.Factory(httpClient)
                        .setUserAgent(NewPipeDownloader.USER_AGENT)
                )
            )
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    override fun createDataSource(): DataSource =
        RoutingDataSource(
            localFactory.createDataSource(),
            { remoteFactory },
            { cache },
            resolver,
            downloadedFileFor
        )

    private class RoutingDataSource(
        private val local: DataSource,
        private val remoteFactoryProvider: () -> CacheDataSource.Factory,
        private val cacheProvider: () -> Cache,
        private val resolver: StreamResolver,
        private val downloadedFileFor: (String) -> java.io.File?
    ) : DataSource {

        private var active: DataSource? = null
        private val transferListeners = mutableListOf<TransferListener>()

        override fun open(dataSpec: DataSpec): Long {
            val uri = dataSpec.uri
            if (uri.scheme != SCHEME || uri.host != YOUTUBE_HOST) {
                active = local
                return local.open(dataSpec)
            }

            val videoId = uri.lastPathSegment
                ?.takeIf(String::isNotBlank)
                ?: throw IllegalStateException("The YouTube Music item has no video ID.")

            // Prefer a completed app-private file so downloads work in airplane mode.
            downloadedFileFor(videoId)?.takeIf { it.isFile && it.length() > 0L }?.let { file ->
                active = local
                android.util.Log.i(TAG, "offline download hit video=$videoId bytes=" + file.length())
                return local.open(dataSpec.buildUpon().setUri(Uri.fromFile(file)).build())
            }

            // The complete stream cache is the next offline source before live resolution.
            openFromCompleteCache(dataSpec, videoId)?.let { return it }
            return openResolved(dataSpec, videoId, fallbackRoutesRemaining = MAX_ROUTE_FALLBACKS)
        }

        private fun openFromCompleteCache(original: DataSpec, videoId: String): Long? {
            val cache = cacheProvider()
            val prefix = "$CACHE_PREFIX$videoId:"
            val keys = cache.keys
                .filter { it.startsWith(prefix) }
                .sorted()
                .toMutableList()
            // Older Sonara builds used a single per-video key; keep those cached songs playable.
            keys += "$CACHE_PREFIX$videoId"

            for (key in keys.distinct()) {
                val contentLength = cache.getContentMetadata(key)
                    .get(ContentMetadata.KEY_CONTENT_LENGTH, C.LENGTH_UNSET.toLong())
                if (contentLength <= 0L || !cache.isCached(key, 0L, contentLength)) continue

                val position = original.position.coerceIn(0L, contentLength)
                val length = if (original.length == C.LENGTH_UNSET.toLong()) {
                    contentLength - position
                } else {
                    minOf(original.length, contentLength - position)
                }
                if (length <= 0L) return 0L

                val source = newRemoteSource()
                active = source
                val cachedSpec = original.buildUpon()
                    .setUri(Uri.parse("https://sonara-cache.invalid/$videoId"))
                    .setKey(key)
                    .setPosition(position)
                    .setLength(length)
                    .build()

                return try {
                    android.util.Log.i(
                        TAG,
                        "offline cache hit video=$videoId bytes=$contentLength"
                    )
                    source.open(cachedSpec)
                } catch (error: Exception) {
                    source.close()
                    active = null
                    throw error
                }
            }
            return null
        }

        private fun openResolved(
            original: DataSpec,
            videoId: String,
            fallbackRoutesRemaining: Int
        ): Long {
            val stream = resolver.resolveBlocking(videoId)
            val source = newRemoteSource()
            active = source
            val resolvedSpec = original.buildUpon()
                .setUri(stream.url.toUri())
                .setKey(stream.cacheKey)
                .setHttpRequestHeaders(original.httpRequestHeaders + stream.headers)
                .build()

            return try {
                android.util.Log.i(
                    TAG,
                    "stream start video=$videoId route=${stream.via} type=${stream.mimeType} bitrate=${stream.bitrate}"
                )
                source.open(resolvedSpec).also { resolver.playing(videoId) }
            } catch (error: HttpDataSource.InvalidResponseCodeException) {
                source.close()
                active = null
                if (fallbackRoutesRemaining > 0 && error.responseCode in RETRY_CODES) {
                    android.util.Log.w(
                        TAG,
                        "Stream route ${stream.via} returned HTTP ${error.responseCode}; trying another player client."
                    )
                    resolver.forget(videoId, stream.via)
                    openResolved(original, videoId, fallbackRoutesRemaining - 1)
                } else {
                    throw error
                }
            } catch (error: java.io.IOException) {
                source.close()
                active = null
                if (
                    fallbackRoutesRemaining > 0 &&
                    error !is java.io.InterruptedIOException &&
                    !isOfflineFailure(error)
                ) {
                    android.util.Log.w(TAG, "Stream route ${stream.via} failed before audio started; trying another client.", error)
                    resolver.forget(videoId, stream.via)
                    openResolved(original, videoId, fallbackRoutesRemaining - 1)
                } else {
                    throw error
                }
            }
        }

        private fun isOfflineFailure(error: Throwable): Boolean =
            generateSequence(error) { it.cause }.take(12).any {
                it is java.net.UnknownHostException || it is java.net.NoRouteToHostException ||
                    (it is java.net.SocketException && it.message.orEmpty().lowercase().let { message ->
                        message.contains("network is unreachable") || message.contains("no route to host")
                    })
            }

        private fun newRemoteSource(): DataSource =
            remoteFactoryProvider().createDataSource().also { source ->
                transferListeners.forEach(source::addTransferListener)
            }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            active?.read(buffer, offset, length) ?: error("read called before open")

        override fun getUri(): Uri? = active?.uri

        override fun getResponseHeaders(): Map<String, List<String>> =
            active?.responseHeaders.orEmpty()

        override fun close() {
            active?.close()
            active = null
        }

        override fun addTransferListener(transferListener: TransferListener) {
            if (transferListeners.none { it === transferListener }) {
                transferListeners += transferListener
                local.addTransferListener(transferListener)
                active?.takeIf { it !== local }?.addTransferListener(transferListener)
            }
        }
    }

    companion object {
        const val SCHEME = "sonara"
        const val YOUTUBE_HOST = "ytm"
        private const val CACHE_PREFIX = "youtube-music:"
        private const val CACHE_LENGTH_KEY = "exo_len"
        private const val MAX_ROUTE_FALLBACKS = 3
        private const val TAG = "SonaraStream"
        private val RETRY_CODES = setOf(401, 403, 404, 410, 429, 500, 502, 503, 504)
    }
}
