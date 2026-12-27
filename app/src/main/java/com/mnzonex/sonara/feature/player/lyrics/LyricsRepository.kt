package com.mnzonex.sonara.feature.player.lyrics

/*
 * Provider integration and lyric parsing adapters include modifications of Hidara for Android
 * by NiMAA (FlinnZee): https://github.com/FlinnZee/hidara-android
 * Audited source snapshot: https://github.com/Shan-droid770/hidara-android/tree/55e74a98720c69905635fa1288e85aea6a91d95b
 * Modified for MN Sonara by MN ZONEX Dev, 2026-12-14.
 * Sonara modifications copyright (C) 2026 MN ZONEX Dev.
 * Licensed under GPL-3.0-only; see the repository LICENSE and THIRD_PARTY_NOTICES.md.
 */

import android.content.SharedPreferences
import com.mnzonex.sonara.core.database.LyricsCacheDao
import com.mnzonex.sonara.core.database.LyricsCacheEntity
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.source.youtube.YouTubeMusicCatalogProvider
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline-first multi-source lyrics. Providers are adapted from Hidara Android (GPL-3.0);
 * Sonara-specific cache and playback integration are maintained separately.
 */
class LyricsRepository(
    http: OkHttpClient,
    private val catalog: YouTubeMusicCatalogProvider,
    private val cache: LyricsCacheDao,
    private val cachePolicyPreferences: SharedPreferences
) {
    data class Result(val lyrics: Lyrics, val offsetMs: Long)

    private val cachePolicyMutex = Mutex()
    @Volatile private var cachePolicyChecked = false

    /** Clear old search-based lyrics once after exact-video priority changes. */
    private suspend fun ensureCachePolicy() {
        if (cachePolicyChecked) return
        cachePolicyMutex.withLock {
            if (cachePolicyChecked) return
            if (cachePolicyPreferences.getInt(KEY_AUTO_LYRICS_POLICY, 0) < AUTO_LYRICS_POLICY_VERSION) {
                cache.clearFallbackLyrics()
                cachePolicyPreferences.edit().putInt(KEY_AUTO_LYRICS_POLICY, AUTO_LYRICS_POLICY_VERSION).commit()
            }
            cachePolicyChecked = true
        }
    }

    private val net = LyricsHttp(
        http,
        "MN-Sonara/${com.mnzonex.sonara.BuildConfig.VERSION_NAME} (Android; GPL-3.0)"
    )
    private val betterLyrics = BetterLyrics(net)
    private val lyricsPlus = LyricsPlus(net)
    private val kuGou = KuGou(net)
    private val unison = Unison(net)
    private val simpMusic = SimpMusic(net)

    suspend fun get(
        track: Track,
        preference: LyricsSource = LyricsSource.Auto,
        refresh: Boolean = false
    ): Result {
        ensureCachePolicy()
        val cached = cache.get(track.id)
        val now = System.currentTimeMillis()
        val cacheMatchesSource = preference == LyricsSource.Auto || cached?.source == preference.key
        val cachedLyricsAreFresh = when {
            cached?.text == null -> cached != null &&
                now - cached.fetchedAtEpochMs < NEGATIVE_CACHE_TTL_MS
            preference != LyricsSource.Auto -> true
            cached.source == LyricsSource.YouTubeMusic.key && cached.isSynced -> true
            else -> now - cached.fetchedAtEpochMs < AUTO_FALLBACK_CACHE_TTL_MS
        }
        val cachedScriptMatches = cached?.text?.let { text ->
            query(track)?.let { !LyricsLanguageMatcher.hasMismatch(it, text) } ?: true
        } ?: true
        if (!refresh && cached != null && cacheMatchesSource && cachedLyricsAreFresh && cachedScriptMatches) {
            return Result(toLyrics(cached, track), cached.offsetMs)
        }

        val found = fetch(track, preference)
        val offset = cached?.offsetMs ?: 0L
        cache.put(
            LyricsCacheEntity(
                trackId = track.id,
                source = found.source,
                text = when (found) {
                    is Lyrics.Synced -> found.raw
                    is Lyrics.Plain -> found.text
                    is Lyrics.None -> null
                },
                isSynced = found is Lyrics.Synced,
                fetchedAtEpochMs = now,
                offsetMs = offset
            )
        )
        cache.prune(300)
        return Result(found, offset)
    }

    suspend fun from(track: Track, source: LyricsSource): Lyrics {
        ensureCachePolicy()
        if (source == LyricsSource.Auto) return get(track, source, refresh = true).lyrics
        val found = ask(source, track)
        if (found !is Lyrics.None) {
            val previous = cache.get(track.id)
            cache.put(
                LyricsCacheEntity(
                    trackId = track.id,
                    source = found.source,
                    text = when (found) {
                        is Lyrics.Synced -> found.raw
                        is Lyrics.Plain -> found.text
                        is Lyrics.None -> null
                    },
                    isSynced = found is Lyrics.Synced,
                    fetchedAtEpochMs = System.currentTimeMillis(),
                    offsetMs = previous?.offsetMs ?: 0L
                )
            )
        }
        return found
    }
    suspend fun setOffset(trackId: String, offsetMs: Long) =
        cache.setOffset(trackId, offsetMs.coerceIn(-15_000L, 15_000L))

    private suspend fun fetch(track: Track, preference: LyricsSource): Lyrics = coroutineScope {
        val order = buildList {
            if (preference != LyricsSource.Auto) add(preference)
            addAll(AUTO_ORDER.filter { it != preference })
        }
        val answers = order.map { source ->
            source to async {
                try {
                    ask(source, track)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
        }
        var plain: Lyrics.Plain? = null
        try {
            for ((source, answer) in answers) {
                val found = answer.await() ?: continue
                if (isPreferredLyricsSource(source, preference) && found !is Lyrics.None) {
                    return@coroutineScope found
                }
                when (found) {
                    is Lyrics.Synced -> return@coroutineScope found
                    is Lyrics.Plain -> if (plain == null) plain = found
                    is Lyrics.None -> Unit
                }
            }
            plain ?: Lyrics.None()
        } finally {
            answers.forEach { it.second.cancel() }
        }
    }

    private suspend fun ask(source: LyricsSource, track: Track): Lyrics {
        val query = query(track) ?: return Lyrics.None(source.key)
        if (track.isLocal && source == LyricsSource.SimpMusic) return Lyrics.None(source.key)

        val found = try {
            when (source) {
                LyricsSource.Auto -> null
                LyricsSource.BetterLyrics -> betterLyrics.find(query)
                LyricsSource.LyricsPlus -> lyricsPlus.find(query)
                LyricsSource.SimpMusic -> simpMusic.find(query)
                LyricsSource.Lrclib -> lrclib(query)
                LyricsSource.KuGou -> kuGou.find(query)
                LyricsSource.Unison -> unison.find(query)
                LyricsSource.YouTubeMusic -> withTimeoutOrNull(YOUTUBE_LYRICS_TIMEOUT_MS) {
                    youtubeLyrics(query)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } ?: return Lyrics.None(source.key)

        if (LyricsLanguageMatcher.hasMismatch(query, found.text)) return Lyrics.None(source.key)
        if (!found.synced) return Lyrics.Plain(found.text.trim(), source.key)
        val (lines, wordLevel) = Lrc.parse(found.text, query.durationMs)
        if (lines.none { it.text.isNotBlank() }) return Lyrics.None(source.key)
        if (lines.all { it.start == 0L }) {
            return Lyrics.Plain(lines.joinToString("\n") { it.text }, source.key)
        }
        return Lyrics.Synced(lines, wordLevel, source.key, found.text)
    }

    private fun query(track: Track): LyricsQuery? {
        val artist = track.artist
            .split(",", "&", " feat.", " ft.")
            .firstOrNull()
            ?.removeSuffix(" - Topic")
            ?.trim()
            ?.ifBlank { null }
            ?: return null
        val videoId = track.playbackUri
            ?.takeIf { it.startsWith("sonara://ytm/") }
            ?.substringAfterLast('/')
            ?.takeIf(String::isNotBlank)
        return LyricsQuery(
            title = Lrc.cleanTitle(track.title).ifBlank { track.title },
            artist = artist,
            album = track.album,
            durationMs = track.durationMs,
            videoId = videoId
        )
    }

    private suspend fun lrclib(query: LyricsQuery): Found? = withContext(Dispatchers.IO) {
        val exact = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", query.title)
            .addQueryParameter("artist_name", query.artist)
            .apply {
                query.album?.takeIf(String::isNotBlank)?.let { addQueryParameter("album_name", it) }
                query.durationMs?.div(1000)?.takeIf { it > 0 }?.let { addQueryParameter("duration", it.toString()) }
            }
            .build()
        parseLrclib(net.get(exact.toString()))?.let { return@withContext it }

        val search = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", query.title)
            .addQueryParameter("artist_name", query.artist)
            .build()
        val body = net.get(search.toString()) ?: return@withContext null
        val rows = runCatching { JSONArray(body) }.getOrNull() ?: return@withContext null
        val targetSeconds = query.durationMs?.div(1000)?.toDouble()
        val matches = (0 until rows.length()).mapNotNull { index ->
            rows.optJSONObject(index)
        }.filter { row ->
            val duration = row.optDouble("duration", Double.NaN)
            targetSeconds == null || duration.isNaN() || abs(duration - targetSeconds) <= 5.0
        }.sortedByDescending { it.optString("syncedLyrics").isNotBlank() }
        matches.firstNotNullOfOrNull { row -> parseLrclib(row.toString()) }
    }

    private fun parseLrclib(body: String?): Found? {
        if (body.isNullOrBlank()) return null
        val record = runCatching { JSONObject(body) }.getOrNull() ?: return null
        if (record.optBoolean("instrumental")) return null
        record.optString("syncedLyrics").takeIf(String::isNotBlank)?.let {
            return Found(it, true)
        }
        return record.optString("plainLyrics").takeIf(String::isNotBlank)?.let {
            Found(it, false)
        }
    }

    private suspend fun youtubeLyrics(query: LyricsQuery): Found? {
        val videoId = query.videoId ?: return null
        val browseId = catalog.next(videoId).lyricsBrowseId ?: return null
        val text = catalog.lyrics(browseId)?.first ?: return null
        return text.takeIf(String::isNotBlank)?.let { Found(it, false) }
    }

    private fun toLyrics(entry: LyricsCacheEntity, track: Track): Lyrics {
        val text = entry.text ?: return Lyrics.None(entry.source)
        if (!entry.isSynced) return Lyrics.Plain(text, entry.source)
        val (lines, wordLevel) = Lrc.parse(text, track.durationMs)
        if (lines.none { it.text.isNotBlank() }) return Lyrics.None(entry.source)
        return Lyrics.Synced(lines, wordLevel, entry.source, text)
    }

    companion object {
        // Retry a no-result cache soon enough to recover after a temporary offline period.
        private const val KEY_AUTO_LYRICS_POLICY = "auto_lyrics_policy_version"
        private const val AUTO_LYRICS_POLICY_VERSION = 2
        private const val NEGATIVE_CACHE_TTL_MS = 30 * 60 * 1000L
        private const val AUTO_FALLBACK_CACHE_TTL_MS = 12 * 60 * 60 * 1000L
        private const val YOUTUBE_LYRICS_TIMEOUT_MS = 4_500L
        // YouTube Music is primary because its lyrics Browse ID belongs to the exact
        // playing video. Search-based providers are fallbacks only when that result is
        // unavailable or rejected by the language matcher.
        private val AUTO_ORDER = listOf(
            LyricsSource.YouTubeMusic,
            LyricsSource.BetterLyrics,
            LyricsSource.LyricsPlus,
            LyricsSource.Unison,
            LyricsSource.Lrclib,
            LyricsSource.KuGou,
            LyricsSource.SimpMusic
        )
    }
}
