package com.mnzonex.sonara.domain.repository

import com.mnzonex.sonara.domain.model.MusicPlaylist
import com.mnzonex.sonara.domain.model.Track
import kotlinx.coroutines.flow.Flow

interface LocalLibraryRepository {
    fun observeFavorites(): Flow<List<Track>>
    fun observeRecentlyPlayed(limit: Int = 50): Flow<List<Track>>
    fun observeMostPlayed(limit: Int = 50): Flow<List<Track>>
    fun observePlaylists(): Flow<List<MusicPlaylist>>
    fun observePlaylistTracks(playlistId: String): Flow<List<Track>>

    suspend fun setFavorite(trackId: String, favorite: Boolean)
    suspend fun saveTrack(track: Track)
    suspend fun removeSavedTrack(trackId: String)
    suspend fun recordLocalPlay(trackId: String, listenedDurationMs: Long = 0L)
    suspend fun recordOnlinePlay(track: Track)
    suspend fun createPlaylist(name: String): String
    suspend fun renamePlaylist(playlistId: String, name: String)
    suspend fun deletePlaylist(playlistId: String)
    suspend fun addTrackToPlaylist(playlistId: String, track: Track)
    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String)
}
