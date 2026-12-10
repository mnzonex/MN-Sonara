package com.mnzonex.sonara.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "playlists",
    indices = [Index(value = ["name"])]
)
data class PlaylistEntity(
    @PrimaryKey val playlistId: String,
    val name: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "mediaStoreId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["playlistId"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["mediaStoreId"])
    ]
)
data class PlaylistTrackEntity(
    val playlistId: String,
    /** Stable local MediaStore ID or provider-qualified ID such as youtube_music:VIDEO_ID. */
    val mediaStoreId: String,
    val position: Int,
    val addedAtEpochMs: Long,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val artworkUri: String? = null,
    val durationMs: Long? = null,
    val sourceId: String? = null,
    val playbackUri: String? = null,
    val isLocal: Boolean? = null
)

/** Playlist projection. Local MediaStore metadata wins; saved provider metadata is the fallback. */
data class PlaylistTrackRecord(
    val id: String,
    val title: String,
    val artist: String,
    val album: String?,
    val artworkUri: String?,
    val durationMs: Long?,
    val sourceId: String,
    val isLocal: Boolean,
    val playbackUri: String?,
    val folderName: String?,
    val relativePath: String?,
    val fileName: String?,
    val mimeType: String?,
    val sizeBytes: Long,
    val dateAddedSeconds: Long,
    val genre: String?,
    val isFavorite: Boolean,
    val playCount: Int,
    val lastPlayedAtEpochMs: Long?
)

@Entity(
    tableName = "play_history",
    indices = [
        Index(value = ["trackId"]),
        Index(value = ["playedAtEpochMs"])
    ]
)
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val historyId: Long = 0,
    val trackId: String,
    val sourceId: String,
    val playedAtEpochMs: Long,
    val listenedDurationMs: Long
)


/** One durable row per online track for low-cost personalised discovery. */
@Entity(
    tableName = "online_play_history",
    indices = [
        Index(value = ["playCount"]),
        Index(value = ["lastPlayedAtEpochMs"])
    ]
)
data class OnlinePlayHistoryEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val artworkUri: String? = null,
    val durationMs: Long? = null,
    val sourceId: String,
    val playbackUri: String,
    val playCount: Int,
    val lastPlayedAtEpochMs: Long
)
