package com.mnzonex.sonara.data.mapper

import com.mnzonex.sonara.core.database.LocalTrackEntity
import com.mnzonex.sonara.domain.model.Track

fun LocalTrackEntity.toDomain(): Track = Track(
    id = mediaStoreId,
    title = title,
    artist = artist,
    album = album.takeIf(String::isNotBlank),
    artworkUri = artworkUri,
    durationMs = durationMs,
    sourceId = "local",
    isLocal = true,
    playbackUri = playbackUri,
    folderName = folderName,
    relativePath = relativePath,
    fileName = displayName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    dateAddedSeconds = dateAddedSeconds,
    genre = genre,
    isFavorite = isFavorite,
    playCount = playCount,
    lastPlayedAtEpochMs = lastPlayedAtEpochMs
)
