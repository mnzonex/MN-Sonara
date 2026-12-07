package com.mnzonex.sonara.domain.repository

import com.mnzonex.sonara.domain.model.Track
import kotlinx.coroutines.flow.Flow

interface LocalMusicRepository {
    fun observeLocalTracks(): Flow<List<Track>>
    suspend fun scanAndReplace(): Int
    fun observeMediaChanges(): Flow<Unit>
}
