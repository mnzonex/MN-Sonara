package com.mnzonex.sonara.source.youtube

import com.mnzonex.sonara.source.youtube.innertube.InnerTube
import com.mnzonex.sonara.source.youtube.innertube.YouTubeMusic
import com.mnzonex.sonara.source.youtube.model.ArtistRef
import com.mnzonex.sonara.source.youtube.model.Song
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeMusicCatalogProviderTest {
    @Test
    fun mapsSongsToStableSonaraPlaybackUrisWithoutMarkingThemLocal() {
        val provider = YouTubeMusicCatalogProvider(
            YouTubeMusic(InnerTube(OkHttpClient()))
        )
        val song = Song(
            id = "video123",
            title = "Test Song",
            artists = listOf(ArtistRef("Test Artist")),
            durationMs = 184_000L,
            thumbnail = "https://example.test/cover.jpg"
        )

        val track = provider.mapSong(song)

        assertEquals("youtube_music:video123", track.id)
        assertEquals("youtube_music", track.sourceId)
        assertFalse(track.isLocal)
        assertEquals("sonara://ytm/video123", track.playbackUri)
        assertEquals("Test Song", track.title)
        assertEquals("Test Artist", track.artist)
        assertEquals(184_000L, track.durationMs)
        assertEquals("https://example.test/cover.jpg", track.artworkUri)
        assertTrue(track.playbackUri!!.startsWith("sonara://ytm/"))
    }

    @Test
    fun convertsMultipleSongsInTheirOriginalQueueOrder() {
        val provider = YouTubeMusicCatalogProvider(
            YouTubeMusic(InnerTube(OkHttpClient()))
        )
        val songs = listOf(
            Song(id = "first", title = "First"),
            Song(id = "second", title = "Second"),
            Song(id = "third", title = "Third")
        )

        val tracks = provider.toTracks(songs)

        assertEquals(
            listOf("youtube_music:first", "youtube_music:second", "youtube_music:third"),
            tracks.map { it.id }
        )
        assertEquals(
            listOf("sonara://ytm/first", "sonara://ytm/second", "sonara://ytm/third"),
            tracks.map { it.playbackUri }
        )
    }
}
