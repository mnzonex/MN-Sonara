package com.mnzonex.sonara.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "downloads",
    indices = [
        Index(value = ["state"]),
        Index(value = ["updatedAtEpochMs"])
    ]
)
data class DownloadEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String?,
    val artworkUri: String?,
    val durationMs: Long?,
    val sourceId: String,
    val playbackUri: String,
    val state: String,
    val filePath: String?,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val updatedAtEpochMs: Long,
    val error: String? = null
) {
    companion object {
        const val QUEUED = "queued"
        const val RUNNING = "running"
        const val COMPLETE = "complete"
        const val FAILED = "failed"
    }
}
