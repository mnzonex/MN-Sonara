/*
 * Adapted from Hidara for Android by NiMAA (FlinnZee):
 * Upstream project by NiMAA (FlinnZee): https://github.com/FlinnZee/hidara-android
 * Source snapshot: https://github.com/Shan-droid770/hidara-android/tree/fe91906652371a09a988582a0d86f496f0b85e19
 * Modified for MN Sonara by MN ZONEX Dev, 2026-12-14.
 * Sonara modifications copyright (C) 2026 MN ZONEX Dev.
 * Licensed under GPL-3.0-only; see the repository LICENSE and THIRD_PARTY_NOTICES.md.
 */
package com.mnzonex.sonara.source.youtube.stream
import com.mnzonex.sonara.source.youtube.innertube.YtmAuth
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.UnknownHostException
import java.net.URLDecoder
import java.io.InterruptedIOException
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo

/** NewPipeExtractor's network access, done with the app's OkHttp client. */
class NewPipeDownloader(private val client: OkHttpClient) : Downloader() {
    override fun execute(request: org.schabi.newpipe.extractor.downloader.Request): Response {
        val body = request.dataToSend()?.toRequestBody()
            ?: if (request.httpMethod() == "POST") ByteArray(0).toRequestBody() else null
        val builder = Request.Builder()
            .url(request.url())
            .method(request.httpMethod(), body)
            .header("User-Agent", USER_AGENT)
        for ((name, values) in request.headers()) {
            builder.removeHeader(name)
            values.forEach { builder.addHeader(name, it) }
        }

        // Sonara loads recommendations through its catalogue module; NewPipe's extra /next call
        // is not needed to resolve the current song and can hold playback behind another request.
        if (request.url().contains(NEXT_PATH)) {
            return Response(200, "OK", emptyMap(), EMPTY_NEXT_RESPONSE, request.url())
        }

        val cachedPlayerFile = playerFile(request)
        cachedPlayerFile?.takeIf { it.isFile }?.let { file ->
            runCatching { file.readText() }
                .getOrNull()
                ?.takeIf(String::isNotEmpty)
                ?.let { cached ->
                    file.setLastModified(System.currentTimeMillis())
                    return Response(200, "OK", emptyMap(), cached, request.url())
                }
        }

        client.newCall(builder.build()).execute().use { response ->
            if (response.code == 429) {
                throw ReCaptchaException("reCaptcha challenge requested", request.url())
            }
            val bodyText = response.body?.string().orEmpty()
            if (cachedPlayerFile != null && response.code == 200 && bodyText.isNotEmpty()) {
                keepPlayerFile(cachedPlayerFile, bodyText)
            }
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                bodyText,
                response.request.url.toString(),
            )
        }
    }

    private fun playerFile(request: org.schabi.newpipe.extractor.downloader.Request): java.io.File? {
        val directory = playerDir ?: return null
        if (request.httpMethod() != "GET") return null
        val version = PLAYER_JS.find(request.url())?.groupValues ?: return null
        val safeName = (version[1] + "-" + version[2])
            .replace(Regex("[^A-Za-z0-9_.-]"), "_")
            .take(120)
        return java.io.File(directory, "$safeName.js")
    }

    private fun keepPlayerFile(file: java.io.File, body: String) = runCatching {
        file.parentFile?.mkdirs()
        val temporary = java.io.File(file.parentFile, file.name + ".part")
        temporary.writeText(body)
        if (!temporary.renameTo(file)) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
        file.parentFile?.listFiles { candidate -> candidate.name.endsWith(".js") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(MAX_CACHED_PLAYER_FILES)
            ?.forEach { it.delete() }
    }

    companion object {
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

        @Volatile
        var playerDir: java.io.File? = null

        private const val NEXT_PATH = "/youtubei/v1/next"
        private const val EMPTY_NEXT_RESPONSE =
            """{"responseContext":{},"contents":{},"currentVideoEndpoint":{},"trackingParams":""}"""
        private const val MAX_CACHED_PLAYER_FILES = 3
        private val PLAYER_JS = Regex("""/s/player/([A-Za-z0-9_-]+)/(.+?\.js)(?:$|\?)""")
    }
}

/** A playable audio URL for one song, the headers to fetch it with, and when YouTube stops honouring it. */
data class ResolvedStream(
    val videoId: String,
    val url: String,
    val mimeType: String,
    val bitrate: Int,
    val expiresAt: Long,
    val durationMs: Long,
    /** Extra request headers the stream needs (the client's own User-Agent and origin). */
    val headers: Map<String, String> = emptyMap(),
    /** Which route got it, for logs and tests. */
    val via: String = "newpipe",
) {
    /** Keep formats under different cache keys: bytes from different itags must never be mixed. */
    val cacheKey: String
        get() {
            val format = FORMAT_ID.find(url)?.groupValues?.get(1)
                ?: "${mimeType.substringAfter('/').ifBlank { "audio" }}-$bitrate"
            return "youtube-music:$videoId:$format"
        }

    private companion object {
        val FORMAT_ID = Regex("""[?&]itag=(\d+)""")
    }
}

enum class StreamQuality { High, Normal, DataSaver }

open class StreamUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)

class NetworkUnavailableException(message: String, cause: Throwable? = null) :
    StreamUnavailableException(message, cause)

/**
 * YouTube's "Sign in to confirm you're not a bot", after every route was
 * tried. It happens a lot on VPNs and datacenter addresses. The message says
 * what helps, in the same words as the desktop app.
 */
class BotCheckException(val signedIn: Boolean, val onVpn: Boolean = false) : StreamUnavailableException(
    when {
        onVpn -> "YouTube is blocking this VPN server. Switch to another server, or let Sonara bypass the VPN " +
            "(Split tunneling in your VPN app), then tap Retry."
        signedIn -> "YouTube wants this connection to prove it isn't a bot, even with your account. That happens a lot on " +
            "VPNs: let Sonara bypass the VPN (split tunneling) or switch servers, then tap Retry."
        else -> "YouTube wants this connection to prove it isn't a bot, which happens a lot on VPNs. Let Sonara bypass the " +
            "VPN (split tunneling) or switch servers, or connect your YouTube Music account."
    },
)

/**
 * Turns a YouTube video id into an audio stream URL.
 *
 * The usual route is NewPipeExtractor, which handles YouTube's ciphers. When
 * YouTube answers with its bot check (common on VPNs), the same ladder as the
 * desktop app's: other YouTube apps' clients are asked instead (with the
 * account's cookies first when signed in), and each candidate URL must serve
 * real bytes before it's used. Whatever gets through is tried first for the
 * next 30 minutes; when nothing does, songs fail straight away for 5 minutes
 * rather than walking the whole ladder each time.
 */
class StreamResolver(
    private val client: OkHttpClient,
    private val quality: () -> StreamQuality = { StreamQuality.High },
    private val downloadQuality: () -> StreamQuality = { StreamQuality.High },
    private val auth: () -> YtmAuth? = { null },
    /** Whether the phone's connection goes through a VPN, for the message. */
    private val onVpn: () -> Boolean = { false },
) {
    private class CachedStream(
        val stream: ResolvedStream,
        val quality: StreamQuality,
        @Volatile var playedAt: Long = 0L,
    )

    private val cacheLock = Any()
    // Audio URLs expire; bound the process cache so long listening sessions stay predictable.
    private val cache = LinkedHashMap<String, CachedStream>(MAX_CACHED_STREAMS + 1, 0.75f, true)
    private val failedRoutes = ConcurrentHashMap<String, MutableSet<Route>>()
    private val inFlight = ConcurrentHashMap<String, FutureTask<ResolvedStream>>()
    // Removed/private/region-locked tracks are stable failures for a short period; keep this bounded too.
    private val unavailable = ConcurrentHashMap<String, Pair<Long, StreamUnavailableException>>()
    private val json = Json { ignoreUnknownKeys = true }

    /** Deterministic seams for expiry and resolver behavior tests. */
    @Volatile internal var clock: () -> Long = System::currentTimeMillis
    internal var unavailableContent: (Throwable) -> Boolean = { it is ContentNotAvailableException }
    internal var visitorLoader: () -> String? = {
        val request = Request.Builder()
            .url("https://www.youtube.com/sw.js_data")
            .header("User-Agent", NewPipeDownloader.USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            VISITOR.find(response.body?.string().orEmpty())?.groupValues?.get(1)
        }
    }
    internal var playerCodeWarmer: (String) -> Unit = { videoId ->
        YoutubeJavaScriptPlayerManager.getSignatureTimestamp(videoId)
    }

    /** Test seams for route and byte-probe failure cases. */
    internal var newPipeRoute: ((String, StreamQuality) -> ResolvedStream?)? = null
    internal var routeOrderOverride: List<Route>? = null
    internal var routeAttemptOverride: ((Route, String, StreamQuality) -> ResolvedStream)? = null
    internal var streamProbe: (ResolvedStream) -> Unit = { probe(it) }

    @Volatile private var winner: Route? = null
    @Volatile private var winnerAt = 0L
    @Volatile private var allFailedAt = 0L

    /** YouTube's visitor id. Without one, several clients answer with the bot check even on a home connection. */
    @Volatile private var visitor: String? = null
    @Volatile private var visitorAt = 0L

    /**
     * Forget what the last tries learned: the connection changed (a VPN turned on or off, another
     * network) or the person pressed Retry, so the bot check may be gone.
     */
    fun reset() {
        allFailedAt = 0
        winner = null
        visitor = null
        visitorAt = 0L
        failedRoutes.clear()
        unavailable.clear()
    }

    /**
     * Prime YouTube's lightweight visitor id without blocking app startup or the first screen.
     * Call from a background dispatcher. Player JavaScript is fetched only on an unmetered link.
     */
    fun warmUp(unmetered: Boolean) {
        runCatching { visitor() }
        if (unmetered) runCatching { playerCodeWarmer(WARM_VIDEO) }
    }

    init {
        initNewPipe(client)
    }

    fun cached(videoId: String): ResolvedStream? = cached(videoId, quality())

    /** A quality change invalidates old URLs unless this song is already playing. */
    fun cached(videoId: String, requestedQuality: StreamQuality): ResolvedStream? = synchronized(cacheLock) {
        val held = cache[videoId] ?: return@synchronized null
        val now = clock()
        if (held.stream.expiresAt - now <= MARGIN_MS) {
            cache.remove(videoId)
            null
        } else if (held.quality != requestedQuality &&
            (held.playedAt == 0L || now - held.playedAt > PIN_MS)
        ) {
            cache.remove(videoId)
            null
        } else {
            held.stream
        }
    }

    /** Mark the stream currently consumed by the player so quality changes cannot splice files. */
    fun playing(videoId: String) {
        synchronized(cacheLock) { cache[videoId]?.playedAt = clock() }
    }

    private fun rememberResolved(videoId: String, stream: ResolvedStream, resolvedQuality: StreamQuality) {
        synchronized(cacheLock) {
            cache[videoId] = CachedStream(stream, resolvedQuality)
            while (cache.size > MAX_CACHED_STREAMS) {
                val iterator = cache.entries.iterator()
                if (!iterator.hasNext()) break
                iterator.next()
                iterator.remove()
            }
        }
    }

    private fun rememberUnavailable(videoId: String, error: StreamUnavailableException) {
        unavailable[videoId] = clock() to error
        while (unavailable.size > MAX_UNAVAILABLE_ENTRIES) {
            val oldest = unavailable.entries.minByOrNull { it.value.first } ?: break
            unavailable.remove(oldest.key, oldest.value)
        }
    }

    private fun rememberFailedRoute(videoId: String, route: Route) {
        failedRoutes.computeIfAbsent(videoId) { ConcurrentHashMap.newKeySet<Route>() }.add(route)
        if (failedRoutes.size > MAX_FAILED_ROUTE_ENTRIES) {
            failedRoutes.keys.firstOrNull { it != videoId }?.let(failedRoutes::remove)
        }
    }

    fun forget(videoId: String) {
        synchronized(cacheLock) { cache.remove(videoId) }
        failedRoutes.remove(videoId)
        unavailable.remove(videoId)
    }

    /** Invalidate one expired/rejected player client and continue through the remaining routes. */
    fun forget(videoId: String, failedVia: String) {
        synchronized(cacheLock) { cache.remove(videoId) }
        val routeName = failedVia.substringBefore('+').trim()
        val route = Route.entries.firstOrNull { it.name.equals(routeName, ignoreCase = true) }
            ?: return
        rememberFailedRoute(videoId, route)
    }

    /**
     * Concurrent playback/read-ahead requests for the same song and quality share one extraction.
     * The task is removed after completion so later calls can refresh an expired URL.
     */
    fun resolveBlocking(videoId: String): ResolvedStream {
        val requestedQuality = quality()
        cached(videoId, requestedQuality)?.let { return it }

        val requestKey = "$videoId\u0000${requestedQuality.name}"
        val candidate = FutureTask {
            extract(videoId, requestedQuality).also { rememberResolved(videoId, it, requestedQuality) }
        }
        val running = inFlight.putIfAbsent(requestKey, candidate)
        if (running == null) {
            try {
                candidate.run()
                return await(candidate)
            } finally {
                inFlight.remove(requestKey, candidate)
            }
        }
        return await(running)
    }

    private fun await(task: FutureTask<ResolvedStream>): ResolvedStream = try {
        task.get()
    } catch (error: InterruptedException) {
        Thread.currentThread().interrupt()
        throw InterruptedIOException("interrupted while resolving a YouTube stream").also { it.initCause(error) }
    } catch (error: ExecutionException) {
        throw error.cause ?: error
    }

    /** A fresh URL at the download quality; not cached, downloads ask once. */
    fun resolveForDownload(videoId: String): ResolvedStream = extract(videoId, downloadQuality())

    suspend fun resolve(videoId: String): ResolvedStream = withContext(Dispatchers.IO) { resolveBlocking(videoId) }

    // The ladder

    enum class Route { NewPipe, Account, VisionOs, AndroidVr, IosProducer, Android, TvSimply, WebMusic }

    private fun routes(): List<Route> {
        routeOrderOverride?.let { return it }
        val signedIn = auth() != null
        // These direct clients usually return ready-to-use audio URLs without parsing the watch page.
        val ladder = buildList {
            add(Route.VisionOs)
            add(Route.AndroidVr)
            add(Route.NewPipe)
            if (signedIn) add(Route.Account)
            add(Route.IosProducer)
            add(Route.Android)
            add(Route.TvSimply)
            add(Route.WebMusic)
        }
        val sticky = winner?.takeIf { System.currentTimeMillis() - winnerAt < STICKY_MS }
        return if (sticky != null) listOf(sticky) + (ladder - sticky) else ladder
    }

    private fun extract(videoId: String, quality: StreamQuality): ResolvedStream {
        unavailable[videoId]?.let { (failedAt, error) ->
            val age = clock() - failedAt
            if (age in 0L until UNPLAYABLE_MS) throw error
            unavailable.remove(videoId)
        }
        val signedIn = auth() != null
        if (System.currentTimeMillis() - allFailedAt < FAIL_FAST_MS) throw BotCheckException(signedIn, onVpn())
        var botCheck = false
        var last: Exception? = null
        // After a full miss, once more with a brand-new visitor id: YouTube often lets a fresh one through
        val excluded = failedRoutes[videoId]?.toSet().orEmpty()
        val second = listOf(Route.VisionOs, Route.AndroidVr, Route.IosProducer, Route.Android)
            .filterNot { it in excluded }
        val tries = routes().filterNot { it in excluded }.map { it to false } +
            second.map { it to true }
        for ((route, fresh) in tries) {
            if (fresh && !botCheck) break
            if (fresh && route == second.firstOrNull()) visitor(fresh = true)
            try {
                val stream = attempt(route, videoId, quality)
                streamProbe(stream)
                // Remember a successful route (except the account-only route) for quicker next-song startup.
                val won = route.takeIf { it != Route.Account }
                if (won != winner) {
                    winner = won
                    winnerAt = System.currentTimeMillis()
                }
                allFailedAt = 0
                failedRoutes.remove(videoId)
                logRoute(route, "ok", stream)
                return stream
            } catch (e: Exception) {
                if (isNetworkUnavailable(e)) {
                    throw NetworkUnavailableException(
                        "No internet connection. Connect Wi-Fi or mobile data to stream this song.",
                        e
                    )
                }
                last = e
                runCatching {
                    java.util.logging.Logger.getLogger("SonaraStream").warning(
                        "Stream route $route failed: ${e.javaClass.simpleName}: ${e.message?.take(180)}"
                    )
                }
                val bot = isBotCheck(e)
                if (route == Route.NewPipe && !bot && unavailableContent(e)) {
                    val verdict = StreamUnavailableException("This song isn't available on YouTube: ${e.message}", e)
                    rememberUnavailable(videoId, verdict)
                    throw verdict
                }
                botCheck = botCheck || bot
                // Keep trying alternate clients. NewPipe can reject one route while another
                // InnerTube client still has a usable stream for the same video ID.
            }
        }
        if (botCheck) {
            allFailedAt = System.currentTimeMillis()
            throw BotCheckException(signedIn, onVpn())
        }
        throw StreamUnavailableException("Couldn't get this song from YouTube: ${last?.message}", last)
    }

    /** For tests: one route on its own, checked the same way the ladder checks it. */
    internal fun viaRoute(route: Route, videoId: String): ResolvedStream =
        attempt(route, videoId, quality()).also(streamProbe)

    private fun isNetworkUnavailable(error: Throwable): Boolean {
        val causes = generateSequence(error) { it.cause }.take(12)
        return causes.any {
            it is UnknownHostException || it is NoRouteToHostException ||
                (it is SocketException && it.message.orEmpty().lowercase().let { message ->
                    message.contains("network is unreachable") ||
                        message.contains("no route to host")
                })
        }
    }

    private fun isBotCheck(e: Throwable): Boolean = generateSequence(e) { it.cause }.any {
        it is SignInConfirmNotBotException || it is BotWall ||
            (it.message?.contains("not a bot", ignoreCase = true) == true)
    }

    private fun attempt(route: Route, videoId: String, quality: StreamQuality): ResolvedStream =
        routeAttemptOverride?.invoke(route, videoId, quality) ?: when (route) {
            Route.NewPipe -> newPipeRoute?.invoke(videoId, quality) ?: newPipe(videoId, quality)
            Route.Account -> innerTube(WEB_MUSIC, videoId, quality, auth())
            Route.VisionOs -> innerTube(VISIONOS, videoId, quality, null)
            Route.AndroidVr -> innerTube(ANDROID_VR, videoId, quality, null)
            Route.IosProducer -> innerTube(IOS_PRODUCER, videoId, quality, null)
            Route.Android -> innerTube(ANDROID, videoId, quality, null)
            Route.TvSimply -> innerTube(TV_SIMPLY, videoId, quality, null)
            Route.WebMusic -> innerTube(WEB_MUSIC, videoId, quality, null)
        }

    private fun newPipe(videoId: String, quality: StreamQuality): ResolvedStream {
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
        val streams = info.audioStreams.filter { it.isUrl && it.content.isNotBlank() }
        val original = streams.filter { it.audioTrackType == null || it.audioTrackType?.name == "ORIGINAL" }.ifEmpty { streams }
        val byRate = original.sortedBy { kbps(it) }
        val stream = pick(byRate, quality) { kbps(it) } ?: throw StreamUnavailableException("YouTube offered no audio for this song")
        val url = stream.content
        return ResolvedStream(
            videoId = videoId,
            url = url,
            mimeType = stream.format?.mimeType ?: "audio/webm",
            bitrate = kbps(stream),
            expiresAt = expiry(url),
            durationMs = info.duration * 1000,
            headers = headersFor(url),
        )
    }

    /** NewPipe gives the average in kbit/s and the nominal rate in bit/s. */
    private fun kbps(stream: AudioStream): Int =
        if (stream.averageBitrate > 0) stream.averageBitrate else stream.bitrate / 1000

    private fun <T> pick(byRate: List<T>, quality: StreamQuality, kbps: (T) -> Int): T? = when (quality) {
        StreamQuality.High -> byRate.lastOrNull()
        StreamQuality.Normal -> byRate.lastOrNull { kbps(it) <= 140 } ?: byRate.firstOrNull()
        StreamQuality.DataSaver -> byRate.firstOrNull()
    }

    private fun expiry(url: String): Long =
        EXPIRE.find(url)?.groupValues?.get(1)?.toLongOrNull()?.times(1000) ?: (System.currentTimeMillis() + 5 * 3600_000L)

    // Other YouTube apps' clients (the same set and versions yt-dlp uses)

    private class Client(
        val name: String,
        val version: String,
        val id: Int,
        val host: String,
        val userAgent: String?,
        val needsPlayerJs: Boolean,
        val extra: Map<String, String> = emptyMap(),
        val androidSdk: Int? = null,
    )

    /** The bot check, as an InnerTube player answer says it. */
    private class BotWall(reason: String) : Exception(reason)

    /** A visitor id from YouTube itself (cached for a few hours; [fresh] asks for a new one). */
    private fun visitor(fresh: Boolean = false): String? {
        val now = System.currentTimeMillis()
        visitor?.takeIf { !fresh && now - visitorAt < VISITOR_TTL_MS }?.let { return it }
        val id = runCatching { visitorLoader() }.getOrNull()
        if (id != null) {
            visitor = id
            visitorAt = now
        }
        return id ?: visitor
    }

    private fun innerTube(c: Client, videoId: String, quality: StreamQuality, account: YtmAuth?): ResolvedStream {
        val sts = if (c.needsPlayerJs) YoutubeJavaScriptPlayerManager.getSignatureTimestamp(videoId) else null
        val visitorId = if (account == null) visitor() else null
        val body = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", c.name)
                    put("clientVersion", c.version)
                    put("hl", "en")
                    put("gl", "US")
                    visitorId?.let { put("visitorData", it) }
                    c.extra.forEach { (k, v) -> put(k, v) }
                    c.androidSdk?.let { put("androidSdkVersion", it) }
                }
            }
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            if (sts != null) {
                putJsonObject("playbackContext") {
                    putJsonObject("contentPlaybackContext") {
                        put("html5Preference", "HTML5_PREF_WANTS")
                        put("signatureTimestamp", sts)
                    }
                }
            }
        }
        val origin = "https://${c.host}"
        val request = Request.Builder()
            .url("$origin/youtubei/v1/player?prettyPrint=false")
            .post(body.toString().toRequestBody(JSON_TYPE))
            .header("X-YouTube-Client-Name", c.id.toString())
            .header("X-YouTube-Client-Version", c.version)
            .header("Origin", origin)
            .apply {
                header("User-Agent", c.userAgent ?: NewPipeDownloader.USER_AGENT)
                visitorId?.let { header("X-Goog-Visitor-Id", it) }
                if (account != null) {
                    header("Cookie", account.cookie)
                    account.authorization(origin)?.let { header("Authorization", it) }
                    header("X-Goog-AuthUser", "0")
                }
            }
            .build()
        val response = client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw StreamUnavailableException("${c.name} answered ${r.code}")
            json.parseToJsonElement(r.body?.string().orEmpty()).jsonObject
        }
        val playability = response["playabilityStatus"]?.jsonObject
        val status = playability?.get("status")?.jsonPrimitive?.contentOrNull
        if (status != "OK") {
            val reason = playability?.get("reason")?.jsonPrimitive?.contentOrNull ?: status.orEmpty()
            if (status == "LOGIN_REQUIRED" || reason.contains("bot", ignoreCase = true)) throw BotWall(reason)
            throw StreamUnavailableException("${c.name}: $reason")
        }
        val data = response["streamingData"]?.jsonObject ?: throw StreamUnavailableException("${c.name}: no streams")
        // Formats without an address are for YouTube's own streaming protocol, which isn't usable here
        val addressed = { f: JsonObject -> f["url"] != null || f["signatureCipher"] != null }
        val formats = (data["adaptiveFormats"] as? JsonArray).orEmpty().map { it.jsonObject }.filter(addressed)
        val audio = formats.filter { it.mime().startsWith("audio/") }
            .sortedBy { it["bitrate"]?.jsonPrimitive?.intOrNull ?: 0 }
        // Some clients offer only the 360p file with sound (itag 18); it plays fine as audio
        val chosen = pick(audio, quality) { (it["bitrate"]?.jsonPrimitive?.intOrNull ?: 0) / 1000 }
            ?: (data["formats"] as? JsonArray).orEmpty().map { it.jsonObject }.filter(addressed).firstOrNull { it.itag() == 18 }
            ?: throw StreamUnavailableException("${c.name}: no audio")
        val url = streamUrl(chosen, videoId, c.needsPlayerJs)
        val duration = (chosen["approxDurationMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull())
            ?: (response["videoDetails"]?.jsonObject?.get("lengthSeconds")?.jsonPrimitive?.contentOrNull?.toLongOrNull()?.times(1000))
            ?: 0
        return ResolvedStream(
            videoId = videoId,
            url = url,
            mimeType = chosen.mime(),
            bitrate = (chosen["bitrate"]?.jsonPrimitive?.intOrNull ?: 0) / 1000,
            expiresAt = expiry(url),
            durationMs = duration,
            headers = headersFor(url),
            via = c.name.lowercase() + if (account != null) "+account" else "",
        )
    }

    private fun JsonObject.mime(): String = this["mimeType"]?.jsonPrimitive?.contentOrNull?.substringBefore(';')?.trim().orEmpty()

    private fun JsonObject.itag(): Int = this["itag"]?.jsonPrimitive?.intOrNull ?: 0

    /** The format's URL, its signature and throttling parameter worked out when the client needs YouTube's player code. */
    private fun streamUrl(format: JsonObject, videoId: String, needsPlayerJs: Boolean): String {
        format["url"]?.jsonPrimitive?.contentOrNull?.let { plain ->
            if (!needsPlayerJs) return plain
            // When YouTube's player code can't be read, try the address as it is; the probe decides
            return runCatching { YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(videoId, plain) }
                .getOrDefault(plain)
        }
        val cipher = format["signatureCipher"]?.jsonPrimitive?.contentOrNull
            ?: throw StreamUnavailableException("stream has no address")
        val parts = cipher.split('&').associate {
            it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }
        val base = parts["url"] ?: throw StreamUnavailableException("stream has no address")
        val signature = YoutubeJavaScriptPlayerManager.deobfuscateSignature(videoId, parts["s"].orEmpty())
        val signed = "$base&${parts["sp"] ?: "signature"}=$signature"
        return YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(videoId, signed)
    }

    /** A candidate must serve byte ranges near the start and beyond the first megabyte. */
    private fun probe(stream: ResolvedStream) {
        val size = CLEN.find(stream.url)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val start = if (size > DEEP_PROBE + 2L) DEEP_PROBE else 0L
        val request = Request.Builder()
            .url(stream.url)
            .header("Range", "bytes=$start-${start + 1L}")
            .apply { stream.headers.forEach { (k, v) -> header(k, v) } }
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code != 206) {
                throw StreamUnavailableException(
                    "${stream.via} stream did not honour the byte-range probe (HTTP ${response.code})"
                )
            }
            val contentRange = response.header("Content-Range")
                ?: throw StreamUnavailableException("${stream.via} stream omitted Content-Range.")
            val rangeMatch = CONTENT_RANGE.matchEntire(contentRange.trim())
                ?: throw StreamUnavailableException("${stream.via} returned an invalid Content-Range.")
            val actualStart = rangeMatch.groupValues[1].toLongOrNull()
            if (actualStart != start) {
                throw StreamUnavailableException("${stream.via} returned the wrong audio byte range.")
            }
            val contentType = response.header("Content-Type").orEmpty().substringBefore(';').trim()
            if (contentType.isNotBlank() &&
                !contentType.startsWith("audio/") &&
                !contentType.startsWith("video/") &&
                contentType != "application/octet-stream"
            ) {
                throw StreamUnavailableException("${stream.via} returned non-audio content ($contentType)")
            }
        }
    }

    private fun logRoute(route: Route, result: String, stream: ResolvedStream? = null) {
        runCatching {
            val detail = if (stream == null) result else
                "$result via=${stream.via} type=${stream.mimeType} bitrate=${stream.bitrate}"
            java.util.logging.Logger.getLogger("SonaraStream").info("route=$route $detail")
        }
    }
    companion object {
        private const val MAX_CACHED_STREAMS = 128
        private const val MAX_FAILED_ROUTE_ENTRIES = 256
        private const val MAX_UNAVAILABLE_ENTRIES = 256
        private const val MARGIN_MS = 10 * 60_000L
        private const val PIN_MS = 15 * 60_000L
        private const val STICKY_MS = 30 * 60_000L
        private const val FAIL_FAST_MS = 5 * 60_000L
        private const val VISITOR_TTL_MS = 6 * 3600_000L
        private const val UNPLAYABLE_MS = 10 * 60_000L
        private const val WARM_VIDEO = "jNQXAC9IVRw"
        private const val DEEP_PROBE = 1_100_000L
        private val CLEN = Regex("""[?&]clen=(\d+)""")
        private val CONTENT_RANGE = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""")
        private val CLIENT_PARAM = Regex("""[?&]c=([A-Za-z0-9_]+)""")
        private val EXPIRE = Regex("""[?&]expire=(\d+)""")
        private val VISITOR = Regex(""""(Cg[A-Za-z0-9_%-]{20,})"""")
        private val JSON_TYPE = "application/json".toMediaType()
        private const val IOS_AGENT =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"

        /** Google expects the stream request to resemble the client that obtained the URL. */
        fun headersFor(url: String): Map<String, String> {
            val clientName = CLIENT_PARAM.find(url)?.groupValues?.get(1)?.uppercase().orEmpty()
            val app = listOf(IOS_PRODUCER, VISIONOS, ANDROID_VR, ANDROID)
                .firstOrNull { it.name == clientName }
            return when {
                app?.userAgent != null -> mapOf("User-Agent" to app.userAgent)
                clientName.startsWith("IOS") -> mapOf("User-Agent" to IOS_AGENT)
                clientName.startsWith("ANDROID") -> mapOf("User-Agent" to ANDROID.userAgent!!)
                clientName == "WEB_REMIX" -> webHeaders("https://music.youtube.com")
                else -> webHeaders("https://www.youtube.com")
            }
        }

        private fun webHeaders(origin: String) = mapOf(
            "User-Agent" to NewPipeDownloader.USER_AGENT,
            "Origin" to origin,
            "Referer" to "$origin/"
        )

        private val IOS_PRODUCER = Client(
            name = "IOS_PRODUCER", version = "0.147.945", id = 92, host = "www.youtube.com",
            userAgent = "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            needsPlayerJs = false,
            extra = mapOf("deviceMake" to "Apple", "deviceModel" to "iPhone16,2", "osName" to "iPhone", "osVersion" to "18.3.2.22D82"),
        )
        private val VISIONOS = Client(
            name = "VISIONOS", version = "1.02", id = 101, host = "www.youtube.com",
            userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15",
            needsPlayerJs = false,
            extra = mapOf("deviceMake" to "Apple", "deviceModel" to "RealityDevice17,1", "osName" to "visionOS", "osVersion" to "26.5.23O471"),
        )
        private val ANDROID_VR = Client(
            name = "ANDROID_VR", version = "1.65.10", id = 28, host = "www.youtube.com",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            needsPlayerJs = false,
            extra = mapOf("deviceMake" to "Oculus", "deviceModel" to "Quest 3", "osName" to "Android", "osVersion" to "12L"),
            androidSdk = 32,
        )
        private val ANDROID = Client(
            name = "ANDROID", version = "21.26.364", id = 3, host = "www.youtube.com",
            userAgent = "com.google.android.youtube/21.26.364 (Linux; U; Android 11) gzip",
            needsPlayerJs = false,
            extra = mapOf("osName" to "Android", "osVersion" to "11"),
            androidSdk = 30,
        )
        private val TV_SIMPLY = Client(
            name = "TVHTML5_SIMPLY", version = "1.0", id = 75, host = "www.youtube.com",
            userAgent = null, needsPlayerJs = true,
        )
        private val WEB_MUSIC = Client(
            name = "WEB_REMIX", version = "1.20260707.12.00", id = 67, host = "music.youtube.com",
            userAgent = null, needsPlayerJs = true,
        )

        @Volatile private var initialised = false

        fun initNewPipe(client: OkHttpClient) {
            if (initialised) return
            synchronized(this) {
                if (initialised) return
                NewPipe.init(NewPipeDownloader(client), Localization("en", "US"))
                initialised = true
            }
        }
    }
}
