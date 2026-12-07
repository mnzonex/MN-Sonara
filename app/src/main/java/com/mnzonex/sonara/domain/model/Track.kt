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
    val playbackUri: String? = null
)
