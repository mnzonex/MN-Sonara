package com.mnzonex.sonara.source.youtube

import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.source.api.CatalogSearchResult
import com.mnzonex.sonara.source.api.MusicCatalogProvider
import com.mnzonex.sonara.source.youtube.innertube.YouTubeMusic
import com.mnzonex.sonara.source.youtube.model.MusicItem
import com.mnzonex.sonara.source.youtube.model.SearchFilter
import com.mnzonex.sonara.source.youtube.model.SearchPage
import com.mnzonex.sonara.source.youtube.model.Song

/**
 * Adapts YouTube Music catalogue metadata to Sonara's provider contract.
 *
 * Catalogue access and playable media are deliberately separate: a search result
 * does not claim to have an authorized playable URI.
 */
class YouTubeMusicCatalogProvider(
    private val music: YouTubeMusic
) : MusicCatalogProvider {
    override val providerId: String = PROVIDER_ID

    override suspend fun search(query: String): CatalogSearchResult {
        if (query.isBlank()) return CatalogSearchResult(emptyList())
        val page = searchPage(query.trim(), SearchFilter.Songs)
        return CatalogSearchResult(page.songs().map { it.toTrack() }.distinctBy(Track::id))
    }

    suspend fun searchPage(
        query: String,
        filter: SearchFilter = SearchFilter.All
    ): SearchPage {
        require(query.isNotBlank()) { "Search query must not be blank." }
        return music.search(query.trim(), filter)
    }

    suspend fun suggestions(query: String) = music.suggestions(query.trim())

    suspend fun album(browseId: String) = music.album(browseId)

    suspend fun artist(browseId: String) = music.artist(browseId)

    suspend fun playlist(playlistId: String) = music.playlist(playlistId)

    suspend fun next(videoId: String, playlistId: String? = null) =
        music.next(videoId, playlistId)

    suspend fun lyrics(lyricsBrowseId: String) = music.lyrics(lyricsBrowseId)

    private fun SearchPage.songs(): List<Song> = buildList {
        (top as? Song)?.let(::add)
        shelves.forEach { shelf -> shelf.items.filterIsInstanceTo(this) }
    }

    private fun Song.toTrack() = Track(
        id = "$PROVIDER_ID:$id",
        title = title.ifBlank { "Unknown title" },
        artist = artistLine.ifBlank { "Unknown artist" },
        album = album?.title,
        artworkUri = thumbnail,
        durationMs = durationMs,
        sourceId = PROVIDER_ID,
        isLocal = false,
        playbackUri = null
    )

    companion object {
        const val PROVIDER_ID = "youtube_music"
    }
}


