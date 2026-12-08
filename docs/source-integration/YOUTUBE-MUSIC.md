# YouTube Music integration

MN Sonara integrates YouTube Music discovery and stream playback while keeping its existing local MediaStore library and Media3 playback service.

## Catalogue and live search

The catalogue module is adapted from Hidara for Android and contains:
- `source/youtube/innertube/InnerTube.kt` — YouTube Music web request client.
- `source/youtube/innertube/Json.kt` — tolerant JSON traversal helpers.
- `source/youtube/innertube/Parse.kt` — search, home, album, artist, playlist and queue renderer parsing.
- `source/youtube/innertube/YouTubeMusic.kt` — home shelves, live search suggestions, cached/prefetched search, categories, albums, artists, playlists and next-page lookups.
- `source/youtube/model/Models.kt` — typed catalogue models.
- `source/youtube/YouTubeMusicCatalogProvider.kt` — adapter to Sonara's catalogue provider and stable `sonara://ytm/{videoId}` media IDs.

Search follows Hidara's responsive interaction pattern: suggestions are requested shortly after typing stops, while full results are prefetched in the background. Submitting a query reuses the prefetched result when it is ready. Recent searches are stored locally on the device.

## In-app audio playback

A YouTube Music song is converted to a Sonara `Track` with a stable `sonara://ytm/{videoId}` URI. It enters the same Media3 queue and MediaSessionService used by local files; it does not open the YouTube Music app.

The playback path is:

1. Sonara's Media3 data source recognises the `sonara://ytm/{videoId}` URI.
2. The resolver tries direct InnerTube player clients first, then NewPipe Extractor and other supported fallback clients.
3. Each candidate URL is checked with a ranged byte request and the headers expected by the client that issued it.
4. Media3 reads the selected stream through OkHttp in bounded ranges. Interrupted ranges retry from the exact byte offset already received.
5. Resolved audio is cached under a video-ID plus format/itag key. Expired or rejected stream responses cause one fresh resolution attempt.

The audio cache is bounded to 128 MiB and uses an LRU eviction policy. A short-lived YouTube URL is never stored as the permanent track identifier. Fully cached tracks may replay offline while they remain in this temporary cache; Sonara does not provide a permanent offline-download library for YouTube Music content. Local `content://` and `file://` playback continues through Android's default data source.

## Reliability and limitations

YouTube Music's web endpoints and stream URLs are undocumented and can change or be restricted without notice. Some tracks may be unavailable, and network restrictions or bot checks may prevent playback. Errors are surfaced through the player state so the UI can show a retry/fallback message rather than leaving a false playing state.

No account cookies are collected or persisted by this module. Signed-in account playback is not enabled. The integration does not bypass DRM or claim official YouTube API access.

## Licensing

The adapted Hidara code is licensed under GPL-3.0. NewPipe Extractor is included as a GPL-3.0-or-later dependency. See `LICENSE`, `THIRD_PARTY_NOTICES.md` and `docs/integrations/THIRD-PARTY.md` before distributing Sonara.
