package com.mnzonex.sonara.domain.model

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val artworkUri: String? = null,
    val durationMs: Long? = null,
    val sourceId: String,
    val isLocal: Boolean,
    val playbackUri: String? = null,
    val folderName: String? = null,
    val relativePath: String? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    val sizeBytes: Long = 0L,
    val dateAddedSeconds: Long = 0L,
    val genre: String? = null,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAtEpochMs: Long? = null
)
