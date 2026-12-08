package com.mnzonex.sonara.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A lightweight snapshot of a MediaStore audio item.
 * We intentionally store content URIs and relative folder metadata, never absolute file paths.
 */
@Entity(
    tableName = "local_tracks",
    indices = [
        Index(value = ["title"]),
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["folderName"]),
        Index(value = ["genre"]),
        Index(value = ["lastPlayedAtEpochMs"])
    ]
)
data class LocalTrackEntity(
    @PrimaryKey val mediaStoreId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUri: String?,
    val playbackUri: String,
    val dateModifiedSeconds: Long,
    val relativePath: String? = null,
    val folderName: String? = null,
    val displayName: String? = null,
    val mimeType: String? = null,
    val sizeBytes: Long = 0L,
    val dateAddedSeconds: Long = 0L,
    val genre: String? = null,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAtEpochMs: Long? = null
)
