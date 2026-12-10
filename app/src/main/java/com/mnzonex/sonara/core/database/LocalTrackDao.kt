package com.mnzonex.sonara.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class LocalTrackDao {
    @Query("SELECT * FROM local_tracks ORDER BY title COLLATE NOCASE ASC")
    abstract fun observeAll(): Flow<List<LocalTrackEntity>>

    @Query("SELECT COALESCE(SUM(listenedDurationMs), 0) FROM play_history WHERE playedAtEpochMs >= :startEpochMs AND playedAtEpochMs < :endEpochMs")
    abstract suspend fun getListeningDuration(startEpochMs: Long, endEpochMs: Long): Long

    @Insert
    abstract suspend fun insertListeningDuration(entry: PlayHistoryEntity)

    @Query("SELECT * FROM local_tracks WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    abstract fun observeFavorites(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM saved_tracks ORDER BY title COLLATE NOCASE ASC")
    abstract fun observeSavedTracks(): Flow<List<SavedTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun saveTrack(track: SavedTrackEntity)

    @Query("DELETE FROM saved_tracks WHERE trackId = :trackId")
    abstract suspend fun removeSavedTrack(trackId: String)

    @Query("SELECT * FROM online_play_history WHERE trackId = :trackId LIMIT 1")
    abstract suspend fun onlinePlayHistory(trackId: String): OnlinePlayHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun putOnlinePlayHistory(entry: OnlinePlayHistoryEntity)

    @Query("SELECT * FROM online_play_history ORDER BY lastPlayedAtEpochMs DESC LIMIT :limit")
    abstract fun observeRecentlyPlayedOnline(limit: Int): Flow<List<OnlinePlayHistoryEntity>>

    @Query("SELECT * FROM online_play_history ORDER BY playCount DESC, lastPlayedAtEpochMs DESC LIMIT :limit")
    abstract fun observeMostPlayedOnline(limit: Int): Flow<List<OnlinePlayHistoryEntity>>

    @Transaction
    open suspend fun recordOnlinePlay(entry: OnlinePlayHistoryEntity) {
        val previous = onlinePlayHistory(entry.trackId)
        putOnlinePlayHistory(entry.copy(playCount = (previous?.playCount ?: 0) + 1))
    }

    @Query("""
        SELECT * FROM local_tracks
        WHERE lastPlayedAtEpochMs IS NOT NULL
        ORDER BY lastPlayedAtEpochMs DESC
        LIMIT :limit
    """)
    abstract fun observeRecentlyPlayed(limit: Int): Flow<List<LocalTrackEntity>>

    @Query("""
        SELECT * FROM local_tracks
        WHERE playCount > 0
        ORDER BY playCount DESC, lastPlayedAtEpochMs DESC, title COLLATE NOCASE ASC
        LIMIT :limit
    """)
    abstract fun observeMostPlayed(limit: Int): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks")
    abstract suspend fun getAllSnapshot(): List<LocalTrackEntity>

    @Query("DELETE FROM local_tracks")
    abstract suspend fun deleteAll()

    @Query("DELETE FROM local_tracks WHERE mediaStoreId IN (:trackIds)")
    abstract suspend fun deleteByMediaStoreIds(trackIds: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(tracks: List<LocalTrackEntity>)

    @Query("UPDATE local_tracks SET isFavorite = :favorite WHERE mediaStoreId = :trackId")
    abstract suspend fun updateFavorite(trackId: String, favorite: Boolean)

    @Query("""
        UPDATE local_tracks
        SET playCount = playCount + 1, lastPlayedAtEpochMs = :playedAtEpochMs
        WHERE mediaStoreId = :trackId
    """)
    abstract suspend fun incrementPlayCount(trackId: String, playedAtEpochMs: Long)

    @Insert
    abstract suspend fun insertPlayHistory(entry: PlayHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertPlaylist(playlist: PlaylistEntity)

    @Query("SELECT * FROM playlists ORDER BY updatedAtEpochMs DESC, name COLLATE NOCASE ASC")
    abstract fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("""
        SELECT
            p.mediaStoreId AS id,
            COALESCE(l.title, p.title, 'Unknown title') AS title,
            COALESCE(l.artist, p.artist, 'Unknown artist') AS artist,
            COALESCE(NULLIF(l.album, ''), p.album) AS album,
            COALESCE(l.artworkUri, p.artworkUri) AS artworkUri,
            COALESCE(l.durationMs, p.durationMs) AS durationMs,
            CASE WHEN l.mediaStoreId IS NOT NULL THEN 'local'
                 ELSE COALESCE(p.sourceId, 'youtube_music') END AS sourceId,
            CASE WHEN l.mediaStoreId IS NOT NULL THEN 1
                 ELSE COALESCE(p.isLocal, 0) END AS isLocal,
            COALESCE(l.playbackUri, p.playbackUri) AS playbackUri,
            l.folderName AS folderName,
            l.relativePath AS relativePath,
            l.displayName AS fileName,
            l.mimeType AS mimeType,
            COALESCE(l.sizeBytes, 0) AS sizeBytes,
            COALESCE(l.dateAddedSeconds, 0) AS dateAddedSeconds,
            l.genre AS genre,
            CASE WHEN l.mediaStoreId IS NOT NULL THEN COALESCE(l.isFavorite, 0)
                 WHEN s.trackId IS NOT NULL THEN 1 ELSE 0 END AS isFavorite,
            COALESCE(l.playCount, 0) AS playCount,
            l.lastPlayedAtEpochMs AS lastPlayedAtEpochMs
        FROM playlist_tracks AS p
        LEFT JOIN local_tracks AS l ON l.mediaStoreId = p.mediaStoreId
        LEFT JOIN saved_tracks AS s ON s.trackId = p.mediaStoreId
        WHERE p.playlistId = :playlistId
        ORDER BY p.position ASC
    """)
    abstract fun observePlaylistTracks(playlistId: String): Flow<List<PlaylistTrackRecord>>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    abstract suspend fun nextPlaylistPosition(playlistId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertPlaylistTrack(entry: PlaylistTrackEntity): Long

    @Query("""
        DELETE FROM playlist_tracks
        WHERE playlistId = :playlistId AND mediaStoreId = :trackId
    """)
    abstract suspend fun deletePlaylistTrack(playlistId: String, trackId: String)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND mediaStoreId = :trackId")
    abstract suspend fun updatePlaylistTrackPosition(playlistId: String, trackId: String, position: Int)

    @Transaction
    open suspend fun reorderPlaylistTracks(playlistId: String, orderedTrackIds: List<String>) {
        orderedTrackIds.forEachIndexed { position, trackId ->
            updatePlaylistTrackPosition(playlistId, trackId, position)
        }
    }

    @Query("""
        UPDATE playlists
        SET name = :name, updatedAtEpochMs = :updatedAtEpochMs
        WHERE playlistId = :playlistId
    """)
    abstract suspend fun renamePlaylist(
        playlistId: String,
        name: String,
        updatedAtEpochMs: Long
    )

    @Query("DELETE FROM playlists WHERE playlistId = :playlistId")
    abstract suspend fun deletePlaylist(playlistId: String)

    @Transaction
    open suspend fun replaceAll(tracks: List<LocalTrackEntity>) {
        if (tracks.isEmpty()) {
            deleteAll()
            return
        }

        val previousRows = getAllSnapshot()
        val previous = previousRows.associateBy(LocalTrackEntity::mediaStoreId)
        val scannedIds = HashSet<String>(tracks.size)
        val changedRows = ArrayList<LocalTrackEntity>()

        tracks.forEach { scanned ->
            scannedIds += scanned.mediaStoreId
            val saved = previous[scanned.mediaStoreId]
            val merged = if (saved == null) {
                scanned
            } else {
                scanned.copy(
                    isFavorite = saved.isFavorite,
                    playCount = saved.playCount,
                    lastPlayedAtEpochMs = saved.lastPlayedAtEpochMs,
                    genre = scanned.genre ?: saved.genre
                )
            }

            // A foreground MediaStore refresh often returns identical metadata. Avoid replacing
            // those rows so Room does not invalidate every library observer on every scan.
            if (merged != saved) changedRows += merged
        }

        if (changedRows.isNotEmpty()) insertAll(changedRows)

        // Stay below SQLite's bind-parameter limit on devices with large music libraries,
        // without materializing a second list containing every removed ID.
        val removedIds = previousRows.asSequence()
            .map(LocalTrackEntity::mediaStoreId)
            .filterNot(scannedIds::contains)
            .chunked(MAX_DELETE_BATCH_SIZE)
        for (batch in removedIds) {
            deleteByMediaStoreIds(batch)
        }
    }

    private companion object {
        const val MAX_DELETE_BATCH_SIZE = 500
    }

    @Transaction
    open suspend fun recordLocalPlay(trackId: String, playedAtEpochMs: Long, listenedDurationMs: Long) {
        incrementPlayCount(trackId, playedAtEpochMs)
        insertPlayHistory(
            PlayHistoryEntity(
                trackId = trackId,
                sourceId = "local",
                playedAtEpochMs = playedAtEpochMs,
                listenedDurationMs = listenedDurationMs.coerceAtLeast(0L)
            )
        )
    }

    @Transaction
    open suspend fun addTrackToPlaylist(
        playlistId: String,
        trackId: String,
        addedAtEpochMs: Long,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        artworkUri: String? = null,
        durationMs: Long? = null,
        sourceId: String? = null,
        playbackUri: String? = null,
        isLocal: Boolean? = null
    ) {
        insertPlaylistTrack(
            PlaylistTrackEntity(
                playlistId = playlistId,
                mediaStoreId = trackId,
                position = nextPlaylistPosition(playlistId),
                addedAtEpochMs = addedAtEpochMs,
                title = title,
                artist = artist,
                album = album,
                artworkUri = artworkUri,
                durationMs = durationMs,
                sourceId = sourceId,
                playbackUri = playbackUri,
                isLocal = isLocal
            )
        )
    }
}
