package com.mnzonex.sonara.data.repository

import com.mnzonex.sonara.core.database.LocalTrackDao
import com.mnzonex.sonara.core.database.OnlinePlayHistoryEntity
import com.mnzonex.sonara.core.database.PlaylistEntity
import com.mnzonex.sonara.core.database.SavedTrackEntity
import com.mnzonex.sonara.data.mapper.toDomain
import com.mnzonex.sonara.domain.model.ListeningTimeStats
import com.mnzonex.sonara.domain.model.MusicPlaylist
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.domain.repository.LocalLibraryRepository
import java.util.Calendar
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class LocalLibraryRepositoryImpl(
    private val dao: LocalTrackDao,
    private val clock: () -> Long = System::currentTimeMillis
) : LocalLibraryRepository {

    override fun observeFavorites(): Flow<List<Track>> =
        combine(dao.observeFavorites(), dao.observeSavedTracks()) { localRows, savedRows ->
            buildList {
                addAll(localRows.map { it.toDomain() })
                addAll(savedRows.map { row ->
                    Track(
                        id = row.trackId,
                        title = row.title,
                        artist = row.artist,
                        album = row.album,
                        artworkUri = row.artworkUri,
                        durationMs = row.durationMs,
                        sourceId = row.sourceId,
                        isLocal = row.isLocal,
                        playbackUri = row.playbackUri,
                        isFavorite = true
                    )
                })
            }.sortedBy { it.title.lowercase() }
        }

    override fun observeRecentlyPlayed(limit: Int): Flow<List<Track>> {
        val safeLimit = limit.coerceIn(1, 500)
        return combine(
            dao.observeRecentlyPlayed(safeLimit),
            dao.observeRecentlyPlayedOnline(safeLimit)
        ) { localRows, onlineRows ->
            (localRows.map { it.toDomain() } + onlineRows.map { it.toDomainTrack() })
                .sortedByDescending { it.lastPlayedAtEpochMs ?: 0L }
                .take(safeLimit)
        }
    }

    override fun observeMostPlayed(limit: Int): Flow<List<Track>> {
        val safeLimit = limit.coerceIn(1, 500)
        return combine(
            dao.observeMostPlayed(safeLimit),
            dao.observeMostPlayedOnline(safeLimit)
        ) { localRows, onlineRows ->
            (localRows.map { it.toDomain() } + onlineRows.map { it.toDomainTrack() })
                .sortedWith(
                    compareByDescending<Track> { it.playCount }
                        .thenByDescending { it.lastPlayedAtEpochMs ?: 0L }
                        .thenBy { it.title.lowercase() }
                )
                .take(safeLimit)
        }
    }

    override fun observePlaylists(): Flow<List<MusicPlaylist>> =
        dao.observePlaylists().map { rows ->
            rows.map {
                MusicPlaylist(
                    id = it.playlistId,
                    name = it.name,
                    createdAtEpochMs = it.createdAtEpochMs,
                    updatedAtEpochMs = it.updatedAtEpochMs
                )
            }
        }

    override fun observePlaylistTracks(playlistId: String): Flow<List<Track>> =
        dao.observePlaylistTracks(playlistId).map { rows -> rows.map { it.toDomain() } }

    override fun observeListeningTimeStats(): Flow<ListeningTimeStats> = flow {
        // Recalculate both the time-window boundaries and upper timestamp as time advances.
        // A fixed upper bound captured when Sonara first opens would ignore every later play.
        while (true) {
            val now = clock()
            val calendar = Calendar.getInstance().apply { timeInMillis = now }
            val dayStart = (calendar.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val monthStart = (calendar.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val yearStart = (calendar.clone() as Calendar).apply {
                set(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val today = dao.getListeningDuration(dayStart, now + 1L)
            val month = dao.getListeningDuration(monthStart, now + 1L)
            val year = dao.getListeningDuration(yearStart, now + 1L)
            val lifetime = dao.getListeningDuration(0L, now + 1L)
            emit(ListeningTimeStats(today, month, year, lifetime))
            delay(LISTENING_STATS_REFRESH_MS)
        }
    }

    override suspend fun setFavorite(trackId: String, favorite: Boolean) {
        dao.updateFavorite(trackId, favorite)
    }

    override suspend fun saveTrack(track: Track) {
        require(track.id.isNotBlank()) { "Track ID is missing." }
        require(track.sourceId.isNotBlank()) { "Track source is missing." }
        require(!track.isLocal) { "Device music is saved through its MediaStore entry." }
        require(
            track.sourceId == "youtube_music" &&
                track.playbackUri?.startsWith("sonara://ytm/") == true
        ) { "This online track does not have a supported Sonara playback ID." }

        dao.saveTrack(
            SavedTrackEntity(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                artworkUri = track.artworkUri,
                durationMs = track.durationMs,
                sourceId = track.sourceId,
                isLocal = false,
                playbackUri = track.playbackUri,
                savedAtEpochMs = clock()
            )
        )
    }

    override suspend fun removeSavedTrack(trackId: String) {
        dao.removeSavedTrack(trackId)
    }

    override suspend fun recordLocalPlay(trackId: String, listenedDurationMs: Long) {
        dao.recordLocalPlay(trackId, clock(), listenedDurationMs)
    }

    override suspend fun recordOnlinePlay(track: Track) {
        require(!track.isLocal && track.sourceId == "youtube_music") {
            "Only online YouTube Music tracks use the online listening history."
        }
        val playbackUri = track.playbackUri
            ?.takeIf { it.startsWith("sonara://ytm/") }
            ?: throw IllegalArgumentException("This song has no valid online playback ID.")
        dao.recordOnlinePlay(
            OnlinePlayHistoryEntity(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                artworkUri = track.artworkUri,
                durationMs = track.durationMs,
                sourceId = track.sourceId,
                playbackUri = playbackUri,
                playCount = 0,
                lastPlayedAtEpochMs = clock()
            )
        )
    }

    override suspend fun recordListeningDuration(
        trackId: String,
        sourceId: String,
        playedAtEpochMs: Long,
        listenedDurationMs: Long
    ) {
        val duration = listenedDurationMs.coerceIn(0L, MAX_LISTENING_SEGMENT_MS)
        if (trackId.isBlank() || duration <= 0L) return
        dao.insertListeningDuration(
            com.mnzonex.sonara.core.database.PlayHistoryEntity(
                trackId = trackId,
                sourceId = sourceId,
                playedAtEpochMs = playedAtEpochMs,
                listenedDurationMs = duration
            )
        )
    }

    private companion object {
        const val MAX_LISTENING_SEGMENT_MS = 60_000L
        const val LISTENING_STATS_REFRESH_MS = 15_000L
    }

    override suspend fun createPlaylist(name: String): String {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Playlist name cannot be blank." }
        require(cleanName.length <= 80) { "Playlist name is too long." }
        val now = clock()
        val id = UUID.randomUUID().toString()
        dao.insertPlaylist(
            PlaylistEntity(
                playlistId = id,
                name = cleanName,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )
        return id
    }

    override suspend fun renamePlaylist(playlistId: String, name: String) {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Playlist name cannot be blank." }
        require(cleanName.length <= 80) { "Playlist name is too long." }
        dao.renamePlaylist(playlistId, cleanName, clock())
    }

    override suspend fun deletePlaylist(playlistId: String) {
        dao.deletePlaylist(playlistId)
    }

    override suspend fun addTrackToPlaylist(playlistId: String, track: Track) {
        require(track.id.isNotBlank()) { "Track ID is missing." }
        require(track.sourceId.isNotBlank()) { "Track source is missing." }
        if (!track.isLocal && track.sourceId == "youtube_music") {
            require(track.playbackUri?.startsWith("sonara://ytm/") == true) {
                "This YouTube Music track does not have a valid Sonara playback ID."
            }
        }
        dao.addTrackToPlaylist(
            playlistId = playlistId,
            trackId = track.id,
            addedAtEpochMs = clock(),
            title = track.title,
            artist = track.artist,
            album = track.album,
            artworkUri = track.artworkUri,
            durationMs = track.durationMs,
            sourceId = track.sourceId,
            playbackUri = track.playbackUri,
            isLocal = track.isLocal
        )
    }

    override suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        dao.deletePlaylistTrack(playlistId, trackId)
    }

    override suspend fun reorderPlaylistTracks(playlistId: String, orderedTrackIds: List<String>) {
        val normalized = orderedTrackIds.distinct()
        if (normalized.size > 1) dao.reorderPlaylistTracks(playlistId, normalized)
    }
}


private fun OnlinePlayHistoryEntity.toDomainTrack(): Track = Track(
    id = trackId,
    title = title,
    artist = artist,
    album = album,
    artworkUri = artworkUri,
    durationMs = durationMs,
    sourceId = sourceId,
    isLocal = false,
    playbackUri = playbackUri,
    isFavorite = false,
    playCount = playCount,
    lastPlayedAtEpochMs = lastPlayedAtEpochMs
)
