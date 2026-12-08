package com.mnzonex.sonara.database

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mnzonex.sonara.core.database.LocalTrackEntity
import com.mnzonex.sonara.core.database.PlaylistEntity
import com.mnzonex.sonara.core.database.SonaraDatabase
import com.mnzonex.sonara.data.repository.LocalLibraryRepositoryImpl
import com.mnzonex.sonara.domain.model.Track
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalLibraryDaoTest {
    private lateinit var database: SonaraDatabase

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            SonaraDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() {
        if (::database.isInitialized) database.close()
    }

    @Test
    fun savesOnlineMusicToLibraryWithoutAddingItToMediaStoreRows() = runBlocking {
        val dao = database.localTrackDao()
        val repository = LocalLibraryRepositoryImpl(dao) { 42_000L }
        val onlineTrack = Track(
            id = "youtube_music:video-77",
            title = "Saved online song",
            artist = "Online artist",
            album = "Online album",
            artworkUri = "https://example.test/cover.jpg",
            durationMs = 205_000L,
            sourceId = "youtube_music",
            isLocal = false,
            playbackUri = "sonara://ytm/video-77"
        )

        repository.saveTrack(onlineTrack)

        val favourites = repository.observeFavorites().first()
        assertEquals(1, favourites.size)
        assertEquals(onlineTrack.id, favourites.single().id)
        assertFalse(favourites.single().isLocal)
        assertEquals(onlineTrack.playbackUri, favourites.single().playbackUri)
        assertTrue(dao.getAllSnapshot().isEmpty())

        dao.insertPlaylist(
            PlaylistEntity(
                playlistId = "saved-online-playlist",
                name = "Saved",
                createdAtEpochMs = 10L,
                updatedAtEpochMs = 10L
            )
        )
        repository.addTrackToPlaylist("saved-online-playlist", onlineTrack)
        val playlistTrack = dao.observePlaylistTracks("saved-online-playlist").first().single()
        assertTrue(playlistTrack.isFavorite)
        assertFalse(playlistTrack.isLocal)

        repository.removeSavedTrack(onlineTrack.id)
        assertTrue(repository.observeFavorites().first().isEmpty())
        assertFalse(dao.observePlaylistTracks("saved-online-playlist").first().single().isFavorite)
    }

    @Test
    fun rescanPreservesFavouritesHistoryAndPlaylistMembership() = runBlocking {
        val dao = database.localTrackDao()
        val original = sampleTrack(
            id = "track-1",
            title = "Original title",
            genre = "Pop"
        )
        val second = sampleTrack(id = "track-2", title = "Second song")
        dao.replaceAll(listOf(original, second))

        dao.updateFavorite("track-1", true)
        dao.recordLocalPlay("track-1", playedAtEpochMs = 1_000L, listenedDurationMs = 60_000L)
        dao.recordLocalPlay("track-1", playedAtEpochMs = 1_500L, listenedDurationMs = 60_000L)
        dao.recordLocalPlay("track-2", playedAtEpochMs = 2_000L, listenedDurationMs = 10_000L)

        dao.insertPlaylist(
            PlaylistEntity(
                playlistId = "playlist-1",
                name = "Chill",
                createdAtEpochMs = 100L,
                updatedAtEpochMs = 100L
            )
        )
        dao.addTrackToPlaylist("playlist-1", "track-1", addedAtEpochMs = 3_000L)
        dao.addTrackToPlaylist(
            playlistId = "playlist-1",
            trackId = "youtube_music:online-1",
            addedAtEpochMs = 3_100L,
            title = "Online Song",
            artist = "Online Artist",
            album = "Online Album",
            artworkUri = "https://example.test/cover.jpg",
            durationMs = 210_000L,
            sourceId = "youtube_music",
            playbackUri = "sonara://ytm/online-1",
            isLocal = false
        )

        // MediaStore provides fresh metadata, but user-owned library state must survive.
        dao.replaceAll(
            listOf(
                original.copy(
                    title = "Refreshed title",
                    genre = null,
                    isFavorite = false,
                    playCount = 0,
                    lastPlayedAtEpochMs = null
                ),
                second.copy(title = "Refreshed second song")
            )
        )

        val refreshed = dao.getAllSnapshot().associateBy { it.mediaStoreId }
        val firstTrack = refreshed.getValue("track-1")
        assertEquals("Refreshed title", firstTrack.title)
        assertTrue(firstTrack.isFavorite)
        assertEquals(2, firstTrack.playCount)
        assertEquals(1_500L, firstTrack.lastPlayedAtEpochMs)
        assertEquals("Pop", firstTrack.genre)

        assertEquals(
            listOf("track-1"),
            dao.observeFavorites().first().map { it.mediaStoreId }
        )
        assertEquals(
            "track-2",
            dao.observeRecentlyPlayed(limit = 10).first().first().mediaStoreId
        )
        assertEquals(
            "track-1",
            dao.observeMostPlayed(limit = 10).first().first().mediaStoreId
        )
        val playlistTracks = dao.observePlaylistTracks("playlist-1").first()
        assertEquals(
            listOf("Refreshed title", "Online Song"),
            playlistTracks.map { it.title }
        )
        assertEquals("youtube_music", playlistTracks[1].sourceId)
        assertFalse(playlistTracks[1].isLocal)
        assertEquals("sonara://ytm/online-1", playlistTracks[1].playbackUri)
        assertEquals("Online Artist", playlistTracks[1].artist)

        dao.deletePlaylist("playlist-1")
        assertTrue(dao.observePlaylistTracks("playlist-1").first().isEmpty())
    }

    @Test
    fun rescanAddsChangedAndRemovedTracksIncrementally() = runBlocking {
        val dao = database.localTrackDao()
        val kept = sampleTrack(id = "keep", title = "Original")
        val removed = sampleTrack(id = "remove", title = "No longer on device")
        val added = sampleTrack(id = "added", title = "New song")

        dao.replaceAll(listOf(kept, removed))
        dao.updateFavorite("keep", true)
        dao.replaceAll(listOf(kept.copy(title = "Updated title"), added))

        val current = dao.getAllSnapshot().associateBy { it.mediaStoreId }
        assertEquals(setOf("keep", "added"), current.keys)
        assertEquals("Updated title", current.getValue("keep").title)
        assertTrue(current.getValue("keep").isFavorite)
        assertEquals("New song", current.getValue("added").title)
    }

    @Test
    fun emptyRescanClearsTheLocalLibrary() = runBlocking {
        val dao = database.localTrackDao()
        dao.replaceAll(listOf(sampleTrack(id = "keep", title = "Song")))

        dao.replaceAll(emptyList())

        assertTrue(dao.getAllSnapshot().isEmpty())
    }

    private fun sampleTrack(
        id: String,
        title: String,
        genre: String? = null
    ) = LocalTrackEntity(
        mediaStoreId = id,
        title = title,
        artist = "Test Artist",
        album = "Test Album",
        durationMs = 180_000L,
        artworkUri = null,
        playbackUri = "content://media/external/audio/media/$id",
        dateModifiedSeconds = 1_700_000_000L,
        relativePath = "Music/Chill",
        folderName = "Chill",
        displayName = "$title.mp3",
        mimeType = "audio/mpeg",
        sizeBytes = 4_000L,
        dateAddedSeconds = 1_700_000_000L,
        genre = genre
    )
}
