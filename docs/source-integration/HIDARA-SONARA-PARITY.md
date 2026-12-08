# Hidara → MN Sonara: feature parity and source provenance

Audit date: 8 December 2026  
Audited upstream checkout: FlinnZee/hidara-android at fe91906652371a09a988582a0d86f496f0b85e19  
Sonara branch: phase2/ytmusic-integration

This document separates features that are present, partial, and not implemented. A UI tab or model type alone is not proof that a feature is finished.

## What Sonara has now

| Area | Sonara status | Notes |
|---|---|---|
| YouTube Music Home / Explore | Implemented | Home shelves, Explore shortcuts, moods/genres and category pages |
| Search | Implemented | Suggestions, query search and All / Songs / Videos / Albums / Artists / Playlists filters |
| Catalogue pages | Implemented | Song details, album pages, artist pages and public playlist pages |
| Audio streaming | Implemented and phone-smoke-tested | sonara://ytm/<videoId> is resolved to a remote stream using NewPipe and alternate InnerTube player clients |
| Up Next | Implemented and phone-smoke-tested | Fetches a YouTube Music Next response and adds the songs to Sonara's Media3 queue; tapping a next-track row starts that track |
| Background playback | Implemented | Media3 ExoPlayer owned by SonaraPlaybackService / MediaSessionService |
| Local phone music | Implemented | MediaStore scan, metadata, folders, albums, artists, genres and local playback |
| Local playlists | Implemented | Room-backed create, rename, delete, add/remove tracks |
| Favourites / history | Implemented | Local favourite flag, recent and most-played views |
| Stream cache | Partial | Automatic Media3 LRU cache (128 MiB); a completely cached stream can be replayed offline. This is not a user-managed download library |
| Lyrics | Partial | Fetches the YouTube Music lyrics panel when a lyrics browse ID is available. It is not yet a full timed LRC karaoke / translation system |
| Related tracks | Implemented at UI/API level | Uses the related browse ID when the Next response supplies it |
| Stream quality | Partial | Resolver has High / Normal / DataSaver selection logic, but Sonara does not yet expose a complete quality preference in Settings |
| Radio / mixes | Partial | Next may return radio-like recommendations, but Sonara does not have Hidara's daily, taste-based, mood, era or prompt-generated mix engine |
| Account | Not implemented | There is no sign-in flow, cookie/account store or synced personal YouTube Music library in Sonara |
| Manual offline downloads | Not implemented | Automatic playback caching is not the same as user-requested downloads with a download manager |
| Audio effects | Not implemented | No Sonara equalizer, bass, reverb, nightcore, pitch/speed FX or 8D controls yet |
| Spotify import | Not implemented | No Spotify sign-in or playlist import |
| Cloud sync / handoff | Not implemented | No cloud account, cross-device sync or handoff |
| Wrapped / scrobbling | Not implemented | Sonara has local play counts/history, not Hidara's account-linked Wrapped or scrobbling services |
| App updater | Not implemented | No Hidara-style in-app update system |
| Other streaming sources | Not implemented | Sonara currently integrates YouTube Music; it does not include Hidara's JioSaavn source |

## Hidara features that are not in Sonara yet

The upstream Hidara project contains substantial systems beyond catalogue browsing and stream extraction:

- **Account and personal library:** browser-cookie sign-in, encrypted account storage, account/profile selection, YouTube Music library/history sync.
- **Lyrics:** LRCLIB and YouTube Music providers, timed LRC parsing, synchronisation and translation.
- **Audio processing:** equalizer, bass and reverb controls, slowed/speeded playback, nightcore and other processing through its audio processor.
- **Mixes and discovery:** daily mixes, mood/era mixes, prompt-based mixes, radio/tuners and best-part detection.
- **Downloads:** managed downloads and an offline library, beyond the ordinary playback cache.
- **Cloud:** cloud account, sync and handoff.
- **Integrations:** Spotify playlist import, scrobbling and additional source integration.
- **Listening recap and delivery:** Wrapped and an in-app update mechanism.
- **Player extras:** beat tapping, hi-res input/processing, 8D/orbit effects, queue persistence/preloading and additional player controls.

Those are separate systems. They are not delivered just by importing InnerTube, Parse or StreamResolver.

## Advanced techniques Sonara already uses

1. **InnerTube catalogue parsing.** Sonara calls the YouTube Music WEB_REMIX endpoints, parses different renderer layouts, reads continuation tokens and maps results into Sonara-owned domain models.
2. **Multiple stream-extraction routes.** The resolver combines NewPipe Extractor with alternate YouTube InnerTube player clients. It remembers a successful client temporarily and skips clients already rejected for a track.
3. **Player-JavaScript handling.** The resolver delegates signature / throttling deciphering to NewPipe's player-JS support when a route requires it.
4. **Candidate validation.** Before accepting a candidate stream, the resolver probes a byte range, checks Content-Range, validates the returned offset and rejects non-audio content types.
5. **Resumable ranged streaming.** Sonara's ChunkedDataSource requests bounded ranges (1 MiB, or 512 KiB for selected clients), resumes from the exact unread offset after a transient read error, retries a bounded number of times, and refuses servers that silently ignore range offsets.
6. **Format-aware cache keys.** The cache key includes the video ID and audio format / itag, avoiding mixing bytes from two different formats.
7. **Playback cache and offline replay.** The Media3 cache is LRU-limited to 128 MiB; the data source checks for a complete cached item before resolving a fresh, expiring URL.
8. **Separate network clients.** Catalogue, resolver and long-running audio transfer use separate timeout policies over shared OkHttp connection pools.
9. **Background player ownership.** A single MediaSessionService-owned player handles the queue, background audio, notification/media controls and audio focus.
10. **Local-first library.** Room stores local library metadata, favourites, playlists and play history; MediaStore is rescanned without replacing the user's saved favourite/play-count metadata.

## What was imported, adapted or written for Sonara

The comparison below is line-level similarity against the audited upstream checkout after normalising package names. The numbers are a provenance aid, not a licence analysis or proof of authorship.

### Hidara-derived catalogue code

| Sonara file | Shared lines after package rename | Treatment |
|---|---:|---|
| source/youtube/innertube/InnerTube.kt | 163 / 222 Hidara lines | Imported as a base, then modified for Sonara's anonymous-only client, timeout and response handling |
| source/youtube/innertube/Json.kt | 64 / 64 Hidara lines | Near-direct reuse, with small Sonara additions |
| source/youtube/innertube/Parse.kt | 207 / 239 Hidara lines | Imported parser base; changed for Sonara's model and fallback thumbnail handling |
| source/youtube/innertube/YouTubeMusic.kt | 271 / 293 Hidara lines | Imported API layer; adapted/extended for Sonara's pages, search and Next/lyrics/related calls |
| source/youtube/model/Models.kt | 125 / 125 Hidara lines | Model definitions reused with Sonara package / small integration changes |
| source/youtube/stream/StreamResolver.kt | 469 / 710 Hidara lines | Heavily adapted Hidara-derived resolver; not an untouched copy. Sonara adds its downloader wiring, route/error handling, test seams and integration details |

### Adapted player/data-source patterns

| Sonara file | Shared lines after package rename | Treatment |
|---|---:|---|
| core/player/ChunkedDataSource.kt | 76 / 153 Hidara lines | Same range-reading concept and portions of the implementation, hardened in Sonara with strict range-header/offset/length validation and more explicit retry handling |
| core/player/SonaraMediaDataSource.kt | 53 / 113 Hidara lines | Hidara data-source pattern adapted; Sonara adds sonara://ytm/ routing, local URI passthrough, format-aware cache routing and complete-cache replay |

### Sonara-specific integration and implementation

These are not Hidara UI files copied into Sonara:

- YouTubeMusicCatalogProvider.kt and YouTubeMusicModule.kt: Sonara's provider boundary, Track mapping, request-client ownership and Next-page cache.
- core/player/LocalPlaybackController.kt, SonaraPlaybackService.kt and the Media3 playback/session wiring: Sonara's own player architecture and app integration.
- feature/home, feature/search, feature/player, feature/playlists, feature/settings and feature/navigation: Sonara's Compose UI and flows.
- data/scanner, data/repository, domain, core/database and Room entities/DAOs: Sonara's local-library architecture.
- The ChunkedDataSource regression tests, resolver tests and Sonara-specific adapter tests.

NewPipe Extractor is a third-party library dependency used by the resolver; it is not the same thing as copying Hidara's source files.

## Known caveats

- YouTube Music's InnerTube endpoints and player clients are undocumented and can change without notice.
- A successful Home/search response does not prove every stream will resolve. The live phone test confirms one search and several queue tracks; it is not a guarantee for every song, country, network or future endpoint change.
- YouTube can reject a client, URL or IP temporarily. Sonara has route fallbacks and friendlier errors, but cannot guarantee availability or bypass every bot / sign-in challenge.
- Automatic cache replay only works when the complete item is already cached and retained by the 128 MiB LRU cache.
- Hidara-derived source and NewPipe Extractor carry licence obligations. Keep the repository LICENSE and THIRD_PARTY_NOTICES.md with distributed source/binaries, and review the upstream licence terms before redistribution.

## Immediate next parity priorities

1. Finish live-device verification of artwork fallback, Up Next/queue transition, lyrics/related and local playback.
2. Make initial Home loading resilient so partial Home/Explore content can render as soon as each request succeeds.
3. Add a proper Settings-backed stream quality choice and bounded network/error diagnostics.
4. Implement synced LRC lyrics before attempting translation.
5. Add effects, managed downloads and account/cloud features only as separate, tested modules; do not mix them into the catalogue parser/player path.
