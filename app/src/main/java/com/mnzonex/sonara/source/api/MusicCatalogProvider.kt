package com.mnzonex.sonara.source.api

import com.mnzonex.sonara.domain.model.Track

/**
 * A catalogue provider exposes searchable music metadata.
 * It does not imply that the provider can supply playable audio.
 */
interface MusicCatalogProvider {
    val providerId: String

    suspend fun search(query: String): CatalogSearchResult
}

data class CatalogSearchResult(
    val tracks: List<Track>,
    val nextPageToken: String? = null
)
