package com.mnzonex.sonara.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE state = 'complete' ORDER BY updatedAtEpochMs DESC")
    fun observeCompleted(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE trackId = :trackId")
    fun observe(trackId: String): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE trackId = :trackId")
    suspend fun get(trackId: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: DownloadEntity)

    @Query("""
        UPDATE downloads
        SET state = :state, bytesDownloaded = :bytesDownloaded, totalBytes = :totalBytes,
            updatedAtEpochMs = :updatedAtEpochMs, error = :error
        WHERE trackId = :trackId
    """)
    suspend fun updateProgress(
        trackId: String,
        state: String,
        bytesDownloaded: Long,
        totalBytes: Long,
        updatedAtEpochMs: Long,
        error: String? = null
    )

    @Query("DELETE FROM downloads WHERE trackId = :trackId")
    suspend fun delete(trackId: String)
}
