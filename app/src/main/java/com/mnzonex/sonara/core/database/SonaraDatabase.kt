package com.mnzonex.sonara.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LocalTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        PlayHistoryEntity::class,
        SavedTrackEntity::class,
        LyricsCacheEntity::class,
        DownloadEntity::class,
        OnlinePlayHistoryEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class SonaraDatabase : RoomDatabase() {
    abstract fun localTrackDao(): LocalTrackDao
    abstract fun lyricsCacheDao(): LyricsCacheDao
    abstract fun downloadDao(): DownloadDao

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_tracks ADD COLUMN relativePath TEXT")
                db.execSQL("ALTER TABLE local_tracks ADD COLUMN folderName TEXT")
                db.execSQL("ALTER TABLE local_tracks ADD COLUMN displayName TEXT")
                db.execSQL("ALTER TABLE local_tracks ADD COLUMN mimeType TEXT")
                db.execSQL("ALTER TABLE local_tracks ADD COLUMN sizeBytes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_tracks ADD COLUMN dateAddedSeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_tracks ADD COLUMN genre TEXT")
                db.execSQL("ALTER TABLE local_tracks ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_tracks ADD COLUMN playCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_tracks ADD COLUMN lastPlayedAtEpochMs INTEGER")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS playlists (
                        playlistId TEXT NOT NULL,
                        name TEXT NOT NULL,
                        createdAtEpochMs INTEGER NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL,
                        PRIMARY KEY(playlistId)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlists_name ON playlists(name)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS playlist_tracks (
                        playlistId TEXT NOT NULL,
                        mediaStoreId TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        addedAtEpochMs INTEGER NOT NULL,
                        PRIMARY KEY(playlistId, mediaStoreId),
                        FOREIGN KEY(playlistId) REFERENCES playlists(playlistId)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_tracks_playlistId ON playlist_tracks(playlistId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_tracks_mediaStoreId ON playlist_tracks(mediaStoreId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS play_history (
                        historyId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        trackId TEXT NOT NULL,
                        sourceId TEXT NOT NULL,
                        playedAtEpochMs INTEGER NOT NULL,
                        listenedDurationMs INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_play_history_trackId ON play_history(trackId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_play_history_playedAtEpochMs ON play_history(playedAtEpochMs)")

                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_album ON local_tracks(album)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_folderName ON local_tracks(folderName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_genre ON local_tracks(genre)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_lastPlayedAtEpochMs ON local_tracks(lastPlayedAtEpochMs)")
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlist_tracks ADD COLUMN title TEXT")
                db.execSQL("ALTER TABLE playlist_tracks ADD COLUMN artist TEXT")
                db.execSQL("ALTER TABLE playlist_tracks ADD COLUMN album TEXT")
                db.execSQL("ALTER TABLE playlist_tracks ADD COLUMN artworkUri TEXT")
                db.execSQL("ALTER TABLE playlist_tracks ADD COLUMN durationMs INTEGER")
                db.execSQL("ALTER TABLE playlist_tracks ADD COLUMN sourceId TEXT")
                db.execSQL("ALTER TABLE playlist_tracks ADD COLUMN playbackUri TEXT")
                db.execSQL("ALTER TABLE playlist_tracks ADD COLUMN isLocal INTEGER")
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS saved_tracks (
                        trackId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT,
                        artworkUri TEXT,
                        durationMs INTEGER,
                        sourceId TEXT NOT NULL,
                        isLocal INTEGER NOT NULL DEFAULT 0,
                        playbackUri TEXT,
                        savedAtEpochMs INTEGER NOT NULL,
                        PRIMARY KEY(trackId)
                    )
                """.trimIndent())
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_saved_tracks_savedAtEpochMs " +
                        "ON saved_tracks(savedAtEpochMs)"
                )
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS lyrics_cache (
                        trackId TEXT NOT NULL,
                        source TEXT NOT NULL,
                        text TEXT,
                        isSynced INTEGER NOT NULL,
                        fetchedAtEpochMs INTEGER NOT NULL,
                        offsetMs INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(trackId)
                    )
                """.trimIndent())
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_lyrics_cache_fetchedAtEpochMs " +
                        "ON lyrics_cache(fetchedAtEpochMs)"
                )
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS downloads (
                        trackId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT,
                        artworkUri TEXT,
                        durationMs INTEGER,
                        sourceId TEXT NOT NULL,
                        playbackUri TEXT NOT NULL,
                        state TEXT NOT NULL,
                        filePath TEXT,
                        bytesDownloaded INTEGER NOT NULL,
                        totalBytes INTEGER NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL,
                        error TEXT,
                        PRIMARY KEY(trackId)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_downloads_state ON downloads(state)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_downloads_updatedAtEpochMs ON downloads(updatedAtEpochMs)")
            }
        }

        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS online_play_history (
                        trackId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT,
                        artworkUri TEXT,
                        durationMs INTEGER,
                        sourceId TEXT NOT NULL,
                        playbackUri TEXT NOT NULL,
                        playCount INTEGER NOT NULL,
                        lastPlayedAtEpochMs INTEGER NOT NULL,
                        PRIMARY KEY(trackId)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_online_play_history_playCount ON online_play_history(playCount)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_online_play_history_lastPlayedAtEpochMs ON online_play_history(lastPlayedAtEpochMs)")
            }
        }

        @Volatile private var instance: SonaraDatabase? = null

        fun getInstance(context: Context): SonaraDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SonaraDatabase::class.java,
                    "sonara.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
