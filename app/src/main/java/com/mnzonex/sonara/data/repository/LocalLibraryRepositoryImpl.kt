package com.mnzonex.sonara.data.repository

import com.mnzonex.sonara.core.database.LocalTrackDao
import com.mnzonex.sonara.core.database.PlaylistEntity
import com.mnzonex.sonara.core.database.SavedTrackEntity
import com.mnzonex.sonara.data.mapper.toDomain
import com.mnzonex.sonara.domain.model.MusicPlaylist
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.domain.repository.LocalLibraryRepository
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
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

    override fun observeRecentlyPlayed(limit: Int): Flow<List<Track>> =
        dao.observeRecentlyPlayed(limit.coerceIn(1, 500))
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeMostPlayed(limit: Int): Flow<List<Track>> =
        dao.observeMostPlayed(limit.coerceIn(1, 500))
            .map { rows -> rows.map { it.toDomain() } }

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
}
