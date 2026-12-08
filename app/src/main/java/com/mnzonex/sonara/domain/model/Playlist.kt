package com.mnzonex.sonara.domain.model

data class MusicPlaylist(
    val id: String,
    val name: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
