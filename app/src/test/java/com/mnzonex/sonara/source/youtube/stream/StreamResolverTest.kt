package com.mnzonex.sonara.source.youtube.stream

import java.net.UnknownHostException
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class StreamResolverTest {
    private val http = OkHttpClient()
    private lateinit var resolver: StreamResolver
    private var extractionCalls = 0
    private val probedStreams = mutableListOf<ResolvedStream>()

    @Before
    fun setUp() {
        extractionCalls = 0
        probedStreams.clear()
        resolver = StreamResolver(http)
        resolver.routeOrderOverride = listOf(StreamResolver.Route.NewPipe)
        resolver.streamProbe = { probedStreams += it }
        resolver.newPipeRoute = { videoId, _ ->
            extractionCalls += 1
            ResolvedStream(
                videoId = videoId,
                url = "https://audio.example.test/$videoId",
                mimeType = "audio/webm",
                bitrate = 128,
                expiresAt = System.currentTimeMillis() + ONE_HOUR_MS,
                durationMs = 180_000L,
                via = "unit-test"
            )
        }
    }

    @After
    fun tearDown() {
        http.connectionPool.evictAll()
        http.cache?.close()
    }

    @Test
    fun reusesAStreamUrlWhileItHasMoreThanTheSafetyMarginRemaining() {
        val first = resolver.resolveBlocking("video123")
        val second = resolver.resolveBlocking("video123")

        assertSame(first, second)
        assertEquals(1, extractionCalls)
        assertEquals("video123", second.videoId)
        assertEquals(listOf(first), probedStreams)
    }

    @Test
    fun evictsLeastRecentlyUsedStreamUrlsWhenCacheIsFull() {
        resolver.resolveBlocking("video0")
        for (index in 1 until 128) {
            resolver.resolveBlocking("video$index")
        }

        // Touch the first entry so the second entry becomes least recently used.
        assertNotNull(resolver.cached("video0"))
        resolver.resolveBlocking("video128")

        assertNotNull(resolver.cached("video0"))
        assertNull(resolver.cached("video1"))
        assertNotNull(resolver.cached("video128"))
    }
    @Test
    fun refreshesAStreamUrlWhenItIsCloseToExpiry() {
        resolver.newPipeRoute = { videoId, _ ->
            extractionCalls += 1
            ResolvedStream(
                videoId = videoId,
                url = "https://audio.example.test/$videoId/$extractionCalls",
                mimeType = "audio/webm",
                bitrate = 128,
                expiresAt = System.currentTimeMillis() + FIVE_MINUTES_MS,
                durationMs = 180_000L,
                via = "unit-test"
            )
        }

        val first = resolver.resolveBlocking("video123")
        val second = resolver.resolveBlocking("video123")

        assertEquals(2, extractionCalls)
        assertEquals("https://audio.example.test/video123/1", first.url)
        assertEquals("https://audio.example.test/video123/2", second.url)
    }

    @Test
    fun mapsTheStreamClientToTheHeadersRequiredForAudioRequests() {
        val vision = StreamResolver.headersFor("https://rr1.googlevideo.com/videoplayback?c=VISIONOS")
        val androidVr = StreamResolver.headersFor("https://rr1.googlevideo.com/videoplayback?c=ANDROID_VR")
        val webMusic = StreamResolver.headersFor("https://rr1.googlevideo.com/videoplayback?c=WEB_REMIX")

        assertTrue(vision.getValue("User-Agent").contains("Safari"))
        assertTrue(androidVr.getValue("User-Agent").startsWith("com.google.android.apps.youtube.vr"))
        assertEquals("https://music.youtube.com", webMusic.getValue("Origin"))
        assertEquals("https://music.youtube.com/", webMusic.getValue("Referer"))
    }

    @Test
    fun cacheKeySeparatesDifferentAudioFormats() {
        val opus = ResolvedStream(
            videoId = "video123",
            url = "https://audio.example.test/play?itag=251&expire=9999999999",
            mimeType = "audio/webm",
            bitrate = 128,
            expiresAt = System.currentTimeMillis() + ONE_HOUR_MS,
            durationMs = 180_000L
        )
        val aac = opus.copy(
            url = "https://audio.example.test/play?itag=140&expire=9999999999",
            mimeType = "audio/mp4",
            bitrate = 128
        )

        assertEquals("youtube-music:video123:251", opus.cacheKey)
        assertEquals("youtube-music:video123:140", aac.cacheKey)
    }

    @Test
    fun rejectedAudioUrlFallsBackToTheNextResolverRoute() {
        resolver.routeOrderOverride = listOf(
            StreamResolver.Route.NewPipe,
            StreamResolver.Route.VisionOs
        )
        resolver.routeAttemptOverride = { route, videoId, _ ->
            ResolvedStream(
                videoId = videoId,
                url = "https://audio.example.test/$route",
                mimeType = "audio/webm",
                bitrate = 160,
                expiresAt = System.currentTimeMillis() + ONE_HOUR_MS,
                durationMs = 180_000L,
                via = route.name.lowercase()
            )
        }
        resolver.streamProbe = { stream ->
            probedStreams += stream
            if (stream.via == "newpipe") {
                throw StreamUnavailableException("HTTP 403")
            }
        }

        val playable = resolver.resolveBlocking("fallback-video")

        assertEquals("visionos", playable.via)
        assertEquals(listOf("newpipe", "visionos"), probedStreams.map { it.via })
    }

    @Test
    fun rejectedPlayerClientIsSkippedWhenTheStreamIsResolvedAgain() {
        resolver.routeOrderOverride = listOf(
            StreamResolver.Route.VisionOs,
            StreamResolver.Route.AndroidVr
        )
        resolver.routeAttemptOverride = { route, videoId, _ ->
            ResolvedStream(
                videoId = videoId,
                url = "https://audio.example.test/$route",
                mimeType = "audio/webm",
                bitrate = 160,
                expiresAt = System.currentTimeMillis() + ONE_HOUR_MS,
                durationMs = 180_000L,
                via = route.name.lowercase()
            )
        }
        resolver.forget("route-fallback-video", "visionos")

        val stream = resolver.resolveBlocking("route-fallback-video")

        assertEquals("androidvr", stream.via)
    }

    @Test
    fun stopsTheFallbackLadderImmediatelyWhenThereIsNoNetwork() {
        var attemptedRoutes = 0
        resolver.routeOrderOverride = listOf(
            StreamResolver.Route.NewPipe,
            StreamResolver.Route.VisionOs,
            StreamResolver.Route.AndroidVr
        )
        resolver.routeAttemptOverride = { _, videoId, _ ->
            attemptedRoutes += 1
            throw UnknownHostException("Unable to resolve host")
        }

        val error = assertThrows(NetworkUnavailableException::class.java) {
            resolver.resolveBlocking("offline-video")
        }

        assertTrue(error.message.orEmpty().contains("No internet connection"))
        assertEquals(1, attemptedRoutes)
    }

    @Test
    fun streamHeadersMatchTheClientThatRequestedTheUrl() {
        val vision = StreamResolver.headersFor("https://x.googlevideo.com/videoplayback?c=VISIONOS")
        val vr = StreamResolver.headersFor("https://x.googlevideo.com/videoplayback?c=ANDROID_VR")
        val music = StreamResolver.headersFor("https://x.googlevideo.com/videoplayback?c=WEB_REMIX")

        assertTrue(vision["User-Agent"].orEmpty().contains("Safari"))
        assertTrue(vr["User-Agent"].orEmpty().contains("youtube.vr"))
        assertEquals("https://music.youtube.com", music["Origin"])
        assertEquals("https://music.youtube.com/", music["Referer"])
    }

    private companion object {
        const val ONE_HOUR_MS = 60 * 60 * 1_000L
        const val FIVE_MINUTES_MS = 5 * 60 * 1_000L
    }
}
