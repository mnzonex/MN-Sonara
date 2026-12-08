package com.mnzonex.sonara.data.mapper

import com.mnzonex.sonara.core.database.PlaylistTrackRecord
import com.mnzonex.sonara.domain.model.Track

fun PlaylistTrackRecord.toDomain(): Track = Track(
    id = id,
    title = title,
    artist = artist,
    album = album,
    artworkUri = artworkUri,
    durationMs = durationMs,
    sourceId = sourceId,
    isLocal = isLocal,
    playbackUri = playbackUri,
    folderName = folderName,
    relativePath = relativePath,
    fileName = fileName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    dateAddedSeconds = dateAddedSeconds,
    genre = genre,
    isFavorite = isFavorite,
    playCount = playCount,
    lastPlayedAtEpochMs = lastPlayedAtEpochMs
)
