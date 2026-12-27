package com.mnzonex.sonara.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.mnzonex.sonara.core.database.SonaraDatabase

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SonaraDatabase::class.java
    )

    @Test
    fun migration1To2PreservesExistingTracksAndAddsLibraryDefaults() {
        val oldDatabase = helper.createDatabase(TEST_DATABASE, 1)
        oldDatabase.execSQL(
            """
            INSERT INTO local_tracks (
                mediaStoreId, title, artist, album, durationMs,
                artworkUri, playbackUri, dateModifiedSeconds
            ) VALUES (
                'legacy-track-1', 'Legacy Song', 'Legacy Artist', 'Legacy Album',
                185000, NULL, 'content://media/external/audio/media/1', 1700000000
            )
            """.trimIndent()
        )
        oldDatabase.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DATABASE,
            2,
            true,
            SonaraDatabase.MIGRATION_1_2
        )

        migrated.query(
            """
            SELECT mediaStoreId, title, artist, album, durationMs,
                   playbackUri, dateModifiedSeconds, sizeBytes,
                   dateAddedSeconds, isFavorite, playCount, folderName,
                   lastPlayedAtEpochMs
            FROM local_tracks
            WHERE mediaStoreId = 'legacy-track-1'
            """.trimIndent()
        ).use { cursor ->
            assertTrue("Legacy track should survive migration", cursor.moveToFirst())
            assertEquals("legacy-track-1", cursor.getString(0))
            assertEquals("Legacy Song", cursor.getString(1))
            assertEquals("Legacy Artist", cursor.getString(2))
            assertEquals("Legacy Album", cursor.getString(3))
            assertEquals(185000L, cursor.getLong(4))
            assertEquals("content://media/external/audio/media/1", cursor.getString(5))
            assertEquals(1700000000L, cursor.getLong(6))
            assertEquals(0L, cursor.getLong(7))
            assertEquals(0L, cursor.getLong(8))
            assertEquals(0L, cursor.getLong(9))
            assertEquals(0L, cursor.getLong(10))
            assertTrue(cursor.isNull(11))
            assertTrue(cursor.isNull(12))
            assertFalse(cursor.isNull(0))
        }

        migrated.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name IN ('playlists', 'playlist_tracks', 'play_history')"
        ).use { cursor ->
            val tables = buildSet {
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
            assertEquals(setOf("playlists", "playlist_tracks", "play_history"), tables)
        }

        migrated.close()
    }

    @Test
    fun migration2To3AddsRemoteTrackMetadataWithoutDroppingExistingPlaylistEntries() {
        val oldDatabase = helper.createDatabase(TEST_DATABASE_V2, 2)
        oldDatabase.execSQL(
            """
            INSERT INTO playlists (playlistId, name, createdAtEpochMs, updatedAtEpochMs)
            VALUES ('legacy-playlist', 'Legacy playlist', 100, 100)
            """.trimIndent()
        )
        oldDatabase.execSQL(
            """
            INSERT INTO playlist_tracks (playlistId, mediaStoreId, position, addedAtEpochMs)
            VALUES ('legacy-playlist', 'legacy-local-track', 0, 200)
            """.trimIndent()
        )
        oldDatabase.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DATABASE_V2,
            3,
            true,
            SonaraDatabase.MIGRATION_2_3
        )

        migrated.query(
            """
            SELECT mediaStoreId, title, artist, sourceId, playbackUri, isLocal
            FROM playlist_tracks
            WHERE playlistId = 'legacy-playlist'
            """.trimIndent()
        ).use { cursor ->
            assertTrue("Existing playlist entry should survive", cursor.moveToFirst())
            assertEquals("legacy-local-track", cursor.getString(0))
            assertTrue(cursor.isNull(1))
            assertTrue(cursor.isNull(2))
            assertTrue(cursor.isNull(3))
            assertTrue(cursor.isNull(4))
            assertTrue(cursor.isNull(5))
        }
    }

    @Test
    fun migration3To4CreatesPersistentSavedTracksTable() {
        val oldDatabase = helper.createDatabase(TEST_DATABASE_V3, 3)
        oldDatabase.execSQL(
            """
            INSERT INTO playlists (playlistId, name, createdAtEpochMs, updatedAtEpochMs)
            VALUES ('playlist-v3', 'Existing playlist', 100, 100)
            """.trimIndent()
        )
        oldDatabase.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DATABASE_V3,
            4,
            true,
            SonaraDatabase.MIGRATION_3_4
        )

        migrated.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'saved_tracks'"
        ).use { cursor ->
            assertTrue("Saved tracks table should be created", cursor.moveToFirst())
        }
        migrated.query("SELECT name FROM playlists WHERE playlistId = 'playlist-v3'").use { cursor ->
            assertTrue("Existing playlists must be preserved", cursor.moveToFirst())
            assertEquals("Existing playlist", cursor.getString(0))
        }
        migrated.execSQL(
            """
            INSERT INTO saved_tracks (
                trackId, title, artist, album, artworkUri, durationMs,
                sourceId, isLocal, playbackUri, savedAtEpochMs
            ) VALUES (
                'youtube_music:video-1', 'Saved song', 'Artist', NULL, NULL, 180000,
                'youtube_music', 0, 'sonara://ytm/video-1', 500
            )
            """.trimIndent()
        )
        migrated.query(
            "SELECT title, sourceId, isLocal, playbackUri FROM saved_tracks WHERE trackId = 'youtube_music:video-1'"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Saved song", cursor.getString(0))
            assertEquals("youtube_music", cursor.getString(1))
            assertEquals(0L, cursor.getLong(2))
            assertEquals("sonara://ytm/video-1", cursor.getString(3))
        }
        migrated.close()
    }

    @Test
    fun migration4To5CreatesLyricsCacheWithoutDroppingUserLibraryData() {
        val oldDatabase = helper.createDatabase(TEST_DATABASE_V4, 4)
        oldDatabase.execSQL(
            """
            INSERT INTO playlists (playlistId, name, createdAtEpochMs, updatedAtEpochMs)
            VALUES ('playlist-v4', 'Keep this playlist', 100, 200)
            """.trimIndent()
        )
        oldDatabase.execSQL(
            """
            INSERT INTO saved_tracks (
                trackId, title, artist, sourceId, isLocal, savedAtEpochMs
            ) VALUES (
                'youtube_music:keep', 'Saved song', 'Artist', 'youtube_music', 0, 300
            )
            """.trimIndent()
        )
        oldDatabase.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DATABASE_V4,
            5,
            true,
            SonaraDatabase.MIGRATION_4_5
        )

        migrated.query(
            "SELECT name FROM playlists WHERE playlistId = 'playlist-v4'"
        ).use { cursor ->
            assertTrue("Existing playlist should survive the lyrics migration", cursor.moveToFirst())
            assertEquals("Keep this playlist", cursor.getString(0))
        }
        migrated.query(
            "SELECT title FROM saved_tracks WHERE trackId = 'youtube_music:keep'"
        ).use { cursor ->
            assertTrue("Existing saved track should survive the lyrics migration", cursor.moveToFirst())
            assertEquals("Saved song", cursor.getString(0))
        }

        migrated.execSQL(
            """
            INSERT INTO lyrics_cache (
                trackId, source, text, isSynced, fetchedAtEpochMs
            ) VALUES (
                'youtube_music:keep', 'lrclib', '[00:01.00]Hello', 1, 400
            )
            """.trimIndent()
        )
        migrated.query(
            "SELECT source, text, isSynced, offsetMs FROM lyrics_cache WHERE trackId = 'youtube_music:keep'"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("lrclib", cursor.getString(0))
            assertEquals("[00:01.00]Hello", cursor.getString(1))
            assertEquals(1L, cursor.getLong(2))
            assertEquals(0L, cursor.getLong(3))
        }
        migrated.close()
    }

    @Test
    fun migration5To6AddsDownloadsWithoutDroppingExistingUserData() {
        val oldDatabase = helper.createDatabase(TEST_DATABASE_V5, 5)
        oldDatabase.execSQL(
            """
            INSERT INTO playlists (playlistId, name, createdAtEpochMs, updatedAtEpochMs)
            VALUES ('playlist-v5', 'Keep playlist', 100, 200)
            """.trimIndent()
        )
        oldDatabase.execSQL(
            """
            INSERT INTO saved_tracks (
                trackId, title, artist, sourceId, isLocal, savedAtEpochMs
            ) VALUES ('saved-v5', 'Saved before download migration', 'Artist', 'youtube_music', 0, 300)
            """.trimIndent()
        )
        oldDatabase.execSQL(
            """
            INSERT INTO lyrics_cache (trackId, source, text, isSynced, fetchedAtEpochMs, offsetMs)
            VALUES ('saved-v5', 'lrclib', '[00:01.00]Keep me', 1, 400, 0)
            """.trimIndent()
        )
        oldDatabase.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DATABASE_V5,
            6,
            true,
            SonaraDatabase.MIGRATION_5_6
        )

        migrated.query("SELECT name FROM playlists WHERE playlistId = 'playlist-v5'").use { cursor ->
            assertTrue("Existing playlists must survive the downloads migration", cursor.moveToFirst())
            assertEquals("Keep playlist", cursor.getString(0))
        }
        migrated.query("SELECT title FROM saved_tracks WHERE trackId = 'saved-v5'").use { cursor ->
            assertTrue("Saved tracks must survive the downloads migration", cursor.moveToFirst())
            assertEquals("Saved before download migration", cursor.getString(0))
        }
        migrated.query("SELECT text FROM lyrics_cache WHERE trackId = 'saved-v5'").use { cursor ->
            assertTrue("Lyrics cache must survive the downloads migration", cursor.moveToFirst())
            assertEquals("[00:01.00]Keep me", cursor.getString(0))
        }
        migrated.execSQL(
            """
            INSERT INTO downloads (
                trackId, title, artist, sourceId, playbackUri, state,
                bytesDownloaded, totalBytes, updatedAtEpochMs
            ) VALUES (
                'download-v5', 'Offline song', 'Artist', 'youtube_music',
                'sonara://ytm/offline-song', 'complete', 2048, 2048, 500
            )
            """.trimIndent()
        )
        migrated.query("SELECT title, state, bytesDownloaded FROM downloads WHERE trackId = 'download-v5'").use { cursor ->
            assertTrue("Downloads table should accept migrated-version records", cursor.moveToFirst())
            assertEquals("Offline song", cursor.getString(0))
            assertEquals("complete", cursor.getString(1))
            assertEquals(2048L, cursor.getLong(2))
        }
        migrated.close()
    }

    @Test
    fun migration6To7AddsOnlinePlayHistoryWithoutDroppingDownloadsOrLibraryData() {
        val oldDatabase = helper.createDatabase(TEST_DATABASE_V6, 6)
        oldDatabase.execSQL(
            """
            INSERT INTO playlists (playlistId, name, createdAtEpochMs, updatedAtEpochMs)
            VALUES ('playlist-v6', 'Keep playlist', 100, 200)
            """.trimIndent()
        )
        oldDatabase.execSQL(
            """
            INSERT INTO downloads (
                trackId, title, artist, sourceId, playbackUri, state,
                bytesDownloaded, totalBytes, updatedAtEpochMs
            ) VALUES (
                'download-v6', 'Existing download', 'Artist', 'youtube_music',
                'sonara://ytm/existing', 'complete', 4096, 4096, 300
            )
            """.trimIndent()
        )
        oldDatabase.close()

        val migrated = helper.runMigrationsAndValidate(
            TEST_DATABASE_V6,
            7,
            true,
            SonaraDatabase.MIGRATION_6_7
        )

        migrated.query("SELECT name FROM playlists WHERE playlistId = 'playlist-v6'").use { cursor ->
            assertTrue("Existing playlists must survive the online-history migration", cursor.moveToFirst())
            assertEquals("Keep playlist", cursor.getString(0))
        }
        migrated.query("SELECT title, state FROM downloads WHERE trackId = 'download-v6'").use { cursor ->
            assertTrue("Existing downloads must survive the online-history migration", cursor.moveToFirst())
            assertEquals("Existing download", cursor.getString(0))
            assertEquals("complete", cursor.getString(1))
        }
        migrated.execSQL(
            """
            INSERT INTO online_play_history (
                trackId, title, artist, sourceId, playbackUri, playCount, lastPlayedAtEpochMs
            ) VALUES (
                'youtube_music:history-1', 'Played song', 'Artist', 'youtube_music',
                'sonara://ytm/history-1', 3, 600
            )
            """.trimIndent()
        )
        migrated.query("SELECT title, playCount FROM online_play_history WHERE trackId = 'youtube_music:history-1'").use { cursor ->
            assertTrue("Online play history table should accept migrated-version records", cursor.moveToFirst())
            assertEquals("Played song", cursor.getString(0))
            assertEquals(3L, cursor.getLong(1))
        }
        migrated.close()
    }

    private companion object {
        const val TEST_DATABASE = "sonara-migration-test"
        const val TEST_DATABASE_V2 = "sonara-migration-v2-test"
        const val TEST_DATABASE_V3 = "sonara-migration-v3-test"
        const val TEST_DATABASE_V4 = "sonara-migration-v4-test"
        const val TEST_DATABASE_V5 = "sonara-migration-v5-test"
        const val TEST_DATABASE_V6 = "sonara-migration-v6-test"
    }
}
