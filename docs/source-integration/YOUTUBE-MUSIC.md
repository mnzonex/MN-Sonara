# YouTube Music integration

MN Sonara integrates YouTube Music catalogue discovery and online stream playback while keeping the device's local MediaStore library and Media3 playback service as Sonara-owned systems.

## Catalogue and live search

The catalogue module is adapted from Hidara for Android. Its source provenance is recorded in the file headers, `THIRD_PARTY_NOTICES.md` and [Hidara–Sonara source provenance](HIDARA-SONARA-PARITY.md).

- `source/youtube/innertube/InnerTube.kt` — YouTube Music web request client.
- `source/youtube/innertube/Json.kt` — tolerant JSON traversal helpers.
- `source/youtube/innertube/Parse.kt` — Home, search, album, artist, playlist and queue renderer parsing.
- `source/youtube/innertube/YouTubeMusic.kt` — Home shelves, live suggestions, search, categories, pages, Next/lyrics/related lookups.
- `source/youtube/model/Models.kt` — typed catalogue models.
- `source/youtube/YouTubeMusicCatalogProvider.kt` — adapter to Sonara's provider contract and stable `sonara://ytm/{videoId}` media IDs.

Suggestions are requested after typing pauses. Full results can be prefetched, and recent searches are stored locally on the device.

## In-app audio playback

A catalogue result is mapped to a Sonara `Track` with a stable `sonara://ytm/{videoId}` URI. It enters the same Media3 queue and MediaSessionService used by local files; it does not open the YouTube Music app.

The playback path is:

1. Sonara's Media3 data source recognises the `sonara://ytm/{videoId}` URI.
2. The resolver tries NewPipe Extractor and alternate YouTube InnerTube player clients.
3. Each candidate is checked with a ranged byte request and the headers expected by the client that issued it.
4. Media3 reads the selected stream through OkHttp in bounded byte ranges. Interrupted reads retry from the exact unread offset.
5. Resolved audio is cached under a video-ID plus format/itag key. Expired or rejected stream responses trigger a bounded re-resolution/fallback path.

The automatic stream cache is LRU-bounded to 128 MiB. A fully cached item can replay offline while retained in this temporary cache; that cache alone is not a permanent download.

## Persistent offline-download code: production restriction

The repository currently contains a separate `TrackDownloads` worker. It resolves a YouTube Music stream, writes audio in bounded ranges to Sonara's app-private storage, saves metadata/progress in Room and exposes the result in the Library's Downloads section.

This implementation is **not approved for production distribution unless the required rights have been obtained**. YouTube's Terms restrict downloading or otherwise using Service content except where the Service expressly authorises it or YouTube and, where applicable, rightsholders give prior written permission. Sonara's unofficial InnerTube/NewPipe integration does not grant download rights. Before publishing a production APK, obtain and document the required authorisation or remove/disable YouTube Music downloads from the production app. Keep local-file offline playback separate. See https://www.youtube.com/t/terms.

## Reliability and limitations

YouTube Music's web endpoints and stream URLs are undocumented and can change or be restricted without notice. Some tracks may be unavailable, and network restrictions or bot checks may prevent playback. The resolver includes fallback routes and user-facing retry guidance; it cannot guarantee service availability or bypass every bot/sign-in challenge.

Sonara does not claim official YouTube API access or endorsement. The current integration is an unofficial web-endpoint client, not a client using the official YouTube Data/API service. No account cookies are collected or persisted by the current user-facing app flow. Signed-in account playback is not enabled.

Review the [YouTube Terms](https://www.youtube.com/t/terms). The [YouTube API Services Developer Policies](https://developers.google.com/youtube/terms/developer-policies) separately govern clients using YouTube API Services; they should not be described as the protocol used by Sonara's current InnerTube integration.

## Licensing

The adapted Hidara code is licensed under GPL-3.0. NewPipe Extractor v0.27.1 is included as a GPL-3.0 dependency. See the repository `LICENSE`, `COPYRIGHT`, `THIRD_PARTY_NOTICES.md` and `docs/integrations/THIRD-PARTY.md` before distributing Sonara.
