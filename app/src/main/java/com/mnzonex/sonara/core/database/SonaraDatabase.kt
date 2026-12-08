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
        PlayHistoryEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class SonaraDatabase : RoomDatabase() {
    abstract fun localTrackDao(): LocalTrackDao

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

        @Volatile private var instance: SonaraDatabase? = null

        fun getInstance(context: Context): SonaraDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SonaraDatabase::class.java,
                    "sonara.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
