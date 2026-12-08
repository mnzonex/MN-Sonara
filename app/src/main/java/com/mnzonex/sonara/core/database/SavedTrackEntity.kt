package com.mnzonex.sonara.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A saved online track, kept separately from the device's MediaStore snapshot. */
@Entity(
    tableName = "saved_tracks",
    indices = [Index(value = ["savedAtEpochMs"])]
)
data class SavedTrackEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val artworkUri: String? = null,
    val durationMs: Long? = null,
    val sourceId: String,
    val isLocal: Boolean = false,
    val playbackUri: String? = null,
    val savedAtEpochMs: Long
)
