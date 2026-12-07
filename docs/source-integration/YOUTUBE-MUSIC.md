# YouTube Music integration

MN Sonara uses a dedicated catalogue module adapted from Hidara for Android.

## Included Hidara-derived modules

- 'source/youtube/innertube/InnerTube.kt' — YouTube Music web request client.
- 'source/youtube/innertube/Json.kt' — tolerant JSON traversal helpers.
- 'source/youtube/innertube/Parse.kt' — search, album, artist, playlist and queue renderer parsing.
- 'source/youtube/innertube/YouTubeMusic.kt' — search, suggestions, browse pages, albums, artists, playlists, next/related and lyrics lookups.
- 'source/youtube/model/Models.kt' — typed catalogue models.
- 'source/youtube/YouTubeMusicCatalogProvider.kt' — adapter to Sonara's catalogue-provider contract.

Only YouTube Music catalogue-related source was imported. Hidara's local library, player service, app UI, account/cloud sync, update system and branding were not imported.

## Playback boundary

Catalogue results are metadata, not playable audio. They deliberately map to a Track without a playbackUri. Playback must be provided separately through an authorized AudioSourceProvider; Sonara's existing local Media3 player remains unchanged.

## Reliability notes

YouTube Music's web endpoint is undocumented and its response schema can change without notice. All renderer traversal is nullable, requests have finite timeouts, failed requests are allowed to surface to the UI as recoverable errors, and parser tests cover missing/optional fields. Network features must never block local-library playback.

No account cookies are persisted by this module. Signed-in account support is not enabled in this integration step.

## Licensing

The imported source is derived from Hidara for Android and is under GPL-3.0. See the repository LICENSE and THIRD_PARTY_NOTICES.md.
