package com.mnzonex.sonara.domain.repository

import com.mnzonex.sonara.domain.model.Track
import kotlinx.coroutines.flow.Flow

interface LocalMusicRepository {
    fun observeLocalTracks(): Flow<List<Track>>
    suspend fun scanAndReplace(): Int
    suspend fun renameTrack(trackId: String, newTitle: String) {
        throw UnsupportedOperationException("This music source does not support renaming.")
    }
    fun observeMediaChanges(): Flow<Unit>
}
