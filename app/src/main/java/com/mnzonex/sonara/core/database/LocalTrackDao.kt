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

    @Query("DELETE FROM local_tracks")
    abstract suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(tracks: List<LocalTrackEntity>)

    @Transaction
    open suspend fun replaceAll(tracks: List<LocalTrackEntity>) {
        deleteAll()
        if (tracks.isNotEmpty()) insertAll(tracks)
    }
}
