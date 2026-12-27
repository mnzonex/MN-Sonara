package com.mnzonex.sonara.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface LyricsCacheDao {
    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun get(trackId: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: LyricsCacheEntity)

    @Query("DELETE FROM lyrics_cache WHERE source != 'youtube'")
    suspend fun clearFallbackLyrics()

    @Query("UPDATE lyrics_cache SET offsetMs = :offsetMs WHERE trackId = :trackId")
    suspend fun setOffset(trackId: String, offsetMs: Long)

    @Query(
        "DELETE FROM lyrics_cache WHERE trackId NOT IN " +
            "(SELECT trackId FROM lyrics_cache ORDER BY fetchedAtEpochMs DESC LIMIT :maxEntries)"
    )
    suspend fun prune(maxEntries: Int)
}
