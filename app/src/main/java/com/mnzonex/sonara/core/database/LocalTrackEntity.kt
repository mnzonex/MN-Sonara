package com.mnzonex.sonara.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A lightweight snapshot of a MediaStore audio item.
 * We intentionally store content URIs and metadata, never raw filesystem paths.
 */
@Entity(
    tableName = "local_tracks",
    indices = [Index(value = ["title"]), Index(value = ["artist"])]
)
data class LocalTrackEntity(
    @PrimaryKey val mediaStoreId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUri: String?,
    val playbackUri: String,
    val dateModifiedSeconds: Long
)
