# Hidara to MN Sonara: feature parity and source provenance

**Audit date:** 14 December 2026
**Sonara branch:** `main`
**Catalogue/stream source snapshot reviewed:** Hidara Android commit `fe91906652371a09a988582a0d86f496f0b85e19`
**Lyrics source snapshot reviewed:** Hidara Android commit `55e74a98720c69905635fa1288e85aea6a91d95b`

This document distinguishes feature inspiration from source reuse. Similar functionality or UI patterns do not, by themselves, prove that code was copied. File-level source notices identify the files that contain adapted Hidara code or patterns.

## Current Sonara feature status

| Area | Sonara status | Notes |
|---|---|---|
| YouTube Music Home / Explore | Implemented | Home shelves, moods, genres and category pages |
| Search | Implemented | Suggestions, recent queries and All / Songs / Videos / Albums / Artists / Playlists filters |
| Catalogue pages | Implemented | Song results, album pages, artist pages and public playlists |
| Online audio playback | Implemented | Stable `sonara://ytm/{videoId}` IDs route into Sonara's Media3 player |
| Stream resolution | Implemented with fallbacks | NewPipe Extractor plus InnerTube player clients, candidate validation and request-header matching |
| Range reads / retry | Implemented | Bounded byte ranges, strict Content-Range validation and exact unread-offset retry |
| Up Next / queue | Implemented | Online Next response feeds the Sonara Media3 queue; local and online tracks share the player session |
| Background playback | Implemented | One Media3 ExoPlayer owned by SonaraPlaybackService / MediaSessionService |
| Local device library | Implemented | MediaStore scan, Room metadata, albums, artists, folders, genres and local playback |
| Local playlists / favourites / history | Implemented | Room-backed playlist, favourite, recent and play-count data |
| Lyrics | Implemented | YouTube Music plus BetterLyrics, LyricsPlus, Unison, LRCLIB, KuGou and SimpMusic; line/word timing where available |
| Lyrics language filtering | Implemented | Language/script matching rejects obviously unrelated provider results; empty results show a no-lyrics state |
| Audio controls | Implemented | Mixer UI provides supported controls including bass, volume lift, speaker clarity and spatial/8D processing |
| Permanent YouTube Music downloads | Implemented in source; **distribution blocker** | TrackDownloads writes online tracks to app-private storage. Do not enable/distribute this feature without the required YouTube/rightsholder authorisation, or remove it from a public production build. |
| App updater | Implemented for Release | Checks the stable GitHub latest-release API once per day and supports a manual Settings check. Requires a public repository and a stable release with an APK asset. |
| User account / cloud sync | Not implemented | No complete sign-in UI, account-backed personal library or Sonara cloud sync |
| Spotify import | Not implemented | No Spotify sign-in or playlist import |
| Wrapped / scrobbling | Not implemented | Local listening history exists; account-linked cross-device Wrapped/scrobbling does not |
| Other music providers | Not implemented | Sonara's current online catalogue integration is YouTube Music only |

## What comes from Hidara and what is Sonara-specific

Hidara supplied a foundation for parts of the YouTube Music integration and lyrics stack. Sonara did not import Hidara as a complete application. The Sonara UI shell, local MediaStore library, Room database, navigation, playlists, player service, release updater, branding and app-specific provider boundaries are maintained in this repository.

### Catalogue, model and resolver source

The line counts below were recorded in the 8 December 2026 source comparison against the Hidara Android snapshot at `fe91906652371a09a988582a0d86f496f0b85e19`, after normalising package names. They are provenance comparison metrics, not a legal determination and not current file-line counts.

| Sonara file | Shared lines in that comparison | Treatment |
|---|---:|---|
| `source/youtube/innertube/InnerTube.kt` | 163 / 222 | Adapted request-client base; changed for Sonara's client configuration, timeouts and response handling |
| `source/youtube/innertube/Json.kt` | 64 / 64 | Near-direct helper reuse with Sonara integration |
| `source/youtube/innertube/Parse.kt` | 207 / 239 | Adapted renderer parser mapped into Sonara's own models |
| `source/youtube/innertube/YouTubeMusic.kt` | 271 / 293 | Adapted catalogue/API layer and extended for Sonara's pages, search, Next, lyrics and related calls |
| `source/youtube/model/Models.kt` | 125 / 125 | Reused/adapted model definitions |
| `source/youtube/stream/StreamResolver.kt` | 469 / 710 | Heavily modified resolver; Sonara adds downloader wiring, route handling, validation, fallbacks and tests |

### Adapted playback/data-source patterns

| Sonara file | Shared lines in that comparison | Treatment |
|---|---:|---|
| `core/player/ChunkedDataSource.kt` | 76 / 153 | Portions/patterns adapted, then hardened with strict range-header, offset and length validation plus exact-offset retry |
| `core/player/SonaraMediaDataSource.kt` | 53 / 113 | Routing pattern adapted; Sonara adds stable `sonara://ytm/` IDs, local URI passthrough, completed-download lookup and format-aware cache routing |

### Lyrics source

The lyrics parser/provider source was compared with the Hidara snapshot at `55e74a98720c69905635fa1288e85aea6a91d95b`. Adapted files include:

- `feature/player/lyrics/Lrc.kt` — LRC parsing, word tags, timing interpolation and title cleanup.
- `feature/player/lyrics/Providers.kt` — provider adapters and TTML/LRC conversion for BetterLyrics, LyricsPlus, KuGou, Unison and SimpMusic.
- `feature/player/lyrics/LyricsRepository.kt` — provider/cache orchestration patterns adapted to Sonara's Room cache, source priority and language matcher.

The local source files carry attribution headers with the upstream author identity, source snapshot, Sonara modification date and GPL-3.0-only reference.

### Sonara-owned architecture and integration

The following are Sonara app implementations or app-specific integrations, not wholesale Hidara UI imports:

- `MainActivity.kt`, `feature/home`, `feature/search`, `feature/player`, `feature/playlists`, `feature/settings` and `feature/navigation`: Sonara's Compose UI and user flows.
- `core/database`, `data/scanner`, `data/repository`, `domain` and Room schema/migrations: Sonara's local-first data architecture.
- `SonaraPlaybackService.kt`, `LocalPlaybackController.kt`, `PlaybackController.kt` and Media3 session wiring: Sonara's own playback ownership and app integration.
- `YouTubeMusicCatalogProvider.kt`, `YouTubeMusicModule.kt` and source contracts: Sonara's provider boundary, track mapping and lifecycle.
- `TrackDownloads.kt`, `AppUpdateManager.kt` and their app UI/workers: Sonara release/download integrations. The YouTube Music download capability is a production distribution blocker pending authorisation or removal.

NewPipe Extractor is a Gradle dependency, not a wholesale copy of its source.

## Performance and verification snapshot

On 14 December 2026, local verification completed with:

- 57 unit tests passed, 0 failures, 0 errors and 0 skipped.
- Android lint passed.
- Instrumentation-test Kotlin compilation passed.
- Perf and minified Release APK assembly passed.
- Release APK Signature Scheme v2 verification passed.
- Manual ZTE Z2466 / Android 15 smoke checks covered Home, Library, Playlists, Settings, local playback, Pause/Resume, Up Next, Lyrics and Mixer.

A standalone playlist-scroll Macrobenchmark passed after its test data was changed to seed only once. Its recorded CPU frame values were P50 17.6 ms and P95 34.9 ms. The complete physical-device benchmark suite has **not** been reliably verified: the Android 15 instrumentation runner has shown `UiAutomation` / `DeadObjectException` failures while exporting traces. This is a test-runner limitation observed in the session, not evidence of a Sonara app crash. Do not describe the app as jank-free or the full benchmark suite as passed.

## Important service and distribution caveats

- YouTube Music's InnerTube endpoints and stream URLs are undocumented and may change, expire or be blocked.
- NewPipe Extractor is not an official YouTube API and does not imply YouTube authorisation.
- The source contains permanent YouTube Music offline-download functionality. YouTube's Terms restrict downloading Service content except where authorised or permitted in writing. Obtain the necessary permissions or remove/disable this capability before a production APK release.
- The updater's public latest-release endpoint requires this same repository to be publicly readable. It will return 404 to unauthenticated users while the repository remains private.
- Every APK distributed under GPLv3 must be accompanied by the applicable corresponding source and license notices.

See [THIRD_PARTY_NOTICES.md](../../THIRD_PARTY_NOTICES.md), [the dependency inventory](../integrations/THIRD-PARTY.md) and [the release guide](../RELEASE-GUIDE.md).
