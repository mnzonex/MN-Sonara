package com.mnzonex.sonara.source.youtube

import com.mnzonex.sonara.domain.model.Track
import com.mnzonex.sonara.source.api.CatalogSearchResult
import com.mnzonex.sonara.source.api.MusicCatalogProvider
import com.mnzonex.sonara.source.youtube.innertube.YouTubeMusic
import com.mnzonex.sonara.source.youtube.model.MusicItem
import com.mnzonex.sonara.source.youtube.model.NextPage
import com.mnzonex.sonara.source.youtube.model.SearchFilter
import com.mnzonex.sonara.source.youtube.model.SearchPage
import com.mnzonex.sonara.source.youtube.model.Song
import com.mnzonex.sonara.source.youtube.model.Shelf
import com.mnzonex.sonara.source.youtube.model.ExplorePage
import com.mnzonex.sonara.source.youtube.model.Category
import java.util.concurrent.ConcurrentHashMap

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

    private data class CachedNextPage(
        val page: NextPage,
        val storedAtMillis: Long
    )

    /** The player screen and autoplay controller share one short-lived Next response. */
    private val nextPageCache = ConcurrentHashMap<String, CachedNextPage>()

    override suspend fun search(query: String): CatalogSearchResult {
        if (query.isBlank()) return CatalogSearchResult(emptyList())
        val page = searchPage(query.trim(), SearchFilter.Songs)
        return CatalogSearchResult(page.songs().map { it.toTrack() }.distinctBy(Track::id))
    }

    suspend fun searchPage(
        query: String,
        filter: SearchFilter = SearchFilter.All,
        continuationToken: String? = null
    ): SearchPage {
        require(query.isNotBlank()) { "Search query must not be blank." }
        return if (continuationToken.isNullOrBlank()) music.search(query.trim(), filter)
        else music.searchNext(continuationToken)
    }

    suspend fun suggestions(query: String) = music.suggestions(query.trim())

    /** Starts the full result request while the person is still looking at live suggestions. */
    fun prefetch(query: String, filter: SearchFilter = SearchFilter.All) {
        music.prefetch(query.trim(), filter)
    }

    suspend fun home(pages: Int = 2): List<Shelf> = music.home(pages)

    suspend fun homePage(continuationToken: String? = null) =
        music.homePage(continuationToken)

    suspend fun explore(): ExplorePage = music.explore()

    suspend fun categoryPage(category: Category): List<Shelf> =
        music.categoryPage(category.browseId, category.params)

    suspend fun album(browseId: String) = music.album(browseId)

    suspend fun artist(browseId: String) = music.artist(browseId)

    suspend fun playlist(playlistId: String) = music.playlist(playlistId)

    suspend fun next(videoId: String, playlistId: String? = null): NextPage {
        val key = videoId + "|" + (playlistId ?: "")
        val now = System.currentTimeMillis()
        nextPageCache[key]?.let { cached ->
            if (now - cached.storedAtMillis in 0 until NEXT_CACHE_TTL_MS &&
                cached.page.songs.isNotEmpty()
            ) {
                return cached.page
            }
            nextPageCache.remove(key, cached)
        }

        val page = music.next(videoId, playlistId)
        // Do not pin empty responses: transient/rate-limit failures can recover on retry.
        if (page.songs.isNotEmpty()) {
            nextPageCache[key] = CachedNextPage(page, now)
            if (nextPageCache.size > MAX_CACHED_NEXT_PAGES) {
                val oldest = nextPageCache.entries.minByOrNull { it.value.storedAtMillis }?.key
                if (oldest != null) nextPageCache.remove(oldest)
            }
        }
        return page
    }

    suspend fun lyrics(lyricsBrowseId: String) = music.lyrics(lyricsBrowseId)

    suspend fun related(relatedBrowseId: String): List<Shelf> =
        music.related(relatedBrowseId)

    fun mapSong(song: Song): Track = song.toTrack()

    fun toTracks(songs: List<Song>): List<Track> = songs.map(::mapSong)

    private fun SearchPage.songs(): List<Song> = buildList {
        (top as? Song)?.let(::add)
        shelves.forEach { shelf -> shelf.items.filterIsInstanceTo(this) }
    }

    private fun Song.toTrack(): Track = Track(
        id = "$PROVIDER_ID:$id",
        title = title.ifBlank { "Unknown title" },
        artist = artistLine.ifBlank { "Unknown artist" },
        album = album?.title,
        artworkUri = thumbnail,
        durationMs = durationMs,
        sourceId = PROVIDER_ID,
        isLocal = false,
        playbackUri = "$PLAYBACK_SCHEME://$PLAYBACK_HOST/$id"
    )

    companion object {
        const val PROVIDER_ID = "youtube_music"
        const val PLAYBACK_SCHEME = "sonara"
        const val PLAYBACK_HOST = "ytm"
        private const val NEXT_CACHE_TTL_MS = 90_000L
        private const val MAX_CACHED_NEXT_PAGES = 48
    }
}


