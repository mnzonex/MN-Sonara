package com.mnzonex.sonara.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Offline-first lyrics cache. The raw timed text is retained so it can be reparsed for any song duration. */
@Entity(
    tableName = "lyrics_cache",
    indices = [Index(value = ["fetchedAtEpochMs"])]
)
data class LyricsCacheEntity(
    @PrimaryKey val trackId: String,
    val source: String,
    val text: String?,
    val isSynced: Boolean,
    val fetchedAtEpochMs: Long,
    val offsetMs: Long = 0L
)
