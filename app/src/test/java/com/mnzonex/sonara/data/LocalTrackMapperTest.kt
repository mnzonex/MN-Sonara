package com.mnzonex.sonara.data

import com.mnzonex.sonara.core.database.LocalTrackEntity
import com.mnzonex.sonara.data.mapper.toDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalTrackMapperTest {
    @Test
    fun mapsMediaStoreRowToLocalDomainTrack() {
        val entity = LocalTrackEntity(
            mediaStoreId = "42",
            title = "Quiet Morning",
            artist = "Sonara Test Artist",
            album = "First Light",
            durationMs = 187_000L,
            artworkUri = "content://media/external/audio/albumart/7",
            playbackUri = "content://media/external/audio/media/42",
            dateModifiedSeconds = 1_700_000_000L
        )

        val track = entity.toDomain()

        assertEquals("42", track.id)
        assertEquals("Quiet Morning", track.title)
        assertEquals("Sonara Test Artist", track.artist)
        assertEquals("First Light", track.album)
        assertEquals(187_000L, track.durationMs)
        assertEquals(entity.artworkUri, track.artworkUri)
        assertEquals(entity.playbackUri, track.playbackUri)
        assertEquals("local", track.sourceId)
        assertTrue(track.isLocal)
    }

    @Test
    fun mapsBlankAlbumToNull() {
        val entity = LocalTrackEntity(
            mediaStoreId = "43",
            title = "Single",
            artist = "Artist",
            album = "",
            durationMs = 90_000L,
            artworkUri = null,
            playbackUri = "content://media/external/audio/media/43",
            dateModifiedSeconds = 0L
        )
        assertEquals(null, entity.toDomain().album)
    }
}
