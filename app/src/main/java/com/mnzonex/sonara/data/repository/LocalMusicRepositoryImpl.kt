package com.mnzonex.sonara.data.repository

import com.mnzonex.sonara.core.database.LocalTrackDao
import com.mnzonex.sonara.data.mapper.toDomain
import com.mnzonex.sonara.data.scanner.MediaStoreLocalAudioScanner
import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.domain.repository.LocalMusicRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalMusicRepositoryImpl(
    private val dao: LocalTrackDao,
    private val scanner: MediaStoreLocalAudioScanner
) : LocalMusicRepository {
    override fun observeLocalTracks(): Flow<List<Track>> =
        dao.observeAll().map { tracks -> tracks.map { it.toDomain() } }

    override suspend fun scanAndReplace(): Int = withContext(Dispatchers.IO) {
        val tracks = scanner.scan()
        dao.replaceAll(tracks)
        tracks.size
    }

    override suspend fun renameTrack(trackId: String, newTitle: String) {
        scanner.renameTrack(trackId, newTitle)
    }

    override fun observeMediaChanges(): Flow<Unit> = scanner.observeChanges()
}
