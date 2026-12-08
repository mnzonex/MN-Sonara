# MN Sonara

<p align="center">
  <strong>A calm space for the music you love.</strong><br/>
  A lightweight, Android-native music app by MN ZONEX Dev.
</p>

<p align="center">
  <strong>Status:</strong> Local music library, YouTube Music discovery and in-app stream playback ·
  <strong>Platform:</strong> Android ·
  <strong>Package:</strong> com.mnzonex.sonara
</p>

---

## Project vision

MN Sonara is a standalone Android music application focused on a calm listening experience, reliable playback, and a clean separation between the user interface and music providers.

The app is local-first. It works without a Sonara account or custom media-storage backend. User music remains on the device; library metadata, favourites, playlists and play counts are stored locally.

## Home and discovery

- Opens to a minimal black/charcoal Home feed with compact artwork shelves, slim mood filters and cached thumbnails. Missing upstream artwork uses a neutral placeholder.
- Provides live search suggestions as the user types, recent searches, and prefetched full results.
- Supports Songs, Albums, Artists, Playlists and Videos filters.
- Opens album, artist and playlist pages, including Play Album and Play Playlist queue actions.
- Selecting a YouTube Music song starts it in Sonara's own player. It does not send the user to the YouTube Music app.
- Search remains inside the main app shell; the bottom navigation hides while the keyboard is visible and returns when Search closes. Library, Search and Playlist lists use lightweight rows and separators; Settings uses grouped sections.
- Lyrics work for local and YouTube Music tracks through automatic multi-provider lookup, with line-synced and word-synced karaoke highlighting where timing is available. Users can choose a source, refresh lyrics, adjust synchronization, and tap a line to seek. Results and offsets are cached locally in Room.
- The full player includes Up Next, Related, synchronized lyrics, and save-to-playlist actions. Artwork and audio preparation remain independent of the lyrics network lookup.
- Remote artwork uses Coil memory and disk caches (96 MiB disk budget, crossfade disabled); local embedded covers use sampled 768 px decoding and a bounded in-memory cache.

## Local music library

- Discovers indexed audio through Android MediaStore after the user grants audio permission.
- Caches metadata and content URIs in Room. Audio files are never copied, moved or uploaded.
- Refreshes automatically on app foreground and when MediaStore reports library changes.
- Keeps the last saved library when a refresh fails instead of treating a failed query as an empty library.
- Supports search across song title, artist, album, folder, file name and genre.
- Groups music by artist, album, folder and genre.
- Includes favourites, recently played, most played, recently added and playlists.
- Playlists can be created, renamed and deleted; local device songs and YouTube Music catalogue tracks can be added to the same playlist and removed later.
- Playlist entries retain provider metadata and stable playback IDs even when a local MediaStore rescan runs.
- Includes a duplicate-candidate view based on matching title and artist metadata. It is a review aid, not a byte-for-byte or hash-based duplicate guarantee.
- Supports sorting by title, artist, date added, duration and play count.

## Playback

- AndroidX Media3 / ExoPlayer is owned by a single MediaSessionService.
- The same playback session drives the in-app player, notification, Bluetooth and Android media controls.
- Local playback uses MediaStore content URIs; Sonara does not copy music files.
- YouTube Music tracks use stable `sonara://ytm/{videoId}` media IDs that are resolved to temporary audio URLs when playback starts.
- The resolver tries direct YouTube InnerTube player clients and NewPipe Extractor fallbacks. Each candidate must pass a real byte probe and receives client-matched request headers.
- Audio is read in bounded byte ranges (1 MiB normally, 512 KiB for selected clients) with retries from the exact interrupted offset. If a route fails before audio starts, Sonara invalidates that player client and tries up to three alternate routes before reporting a playback error.
- The 128 MiB LRU disk cache is keyed by video ID and selected stream format/itag, so audio bytes from different formats are never mixed. A fully cached track can replay offline while it remains in the cache; this is not a permanent offline download.
- Playback and stream errors are reflected in Media3 state so the UI can provide retry and fallback feedback.
- Buffering keeps the Play/Pause control visible with a progress ring, and artwork uses a neutral loading surface to avoid a fallback-logo flash.
- The expanded player can be dismissed with a downward or rightward swipe without stopping playback; the mini-player remains in the app shell.
- Media3 handles noisy audio-route changes and pauses when output switches from a headset to the device speaker.

## Offline playback and YouTube Music service limitations

Indexed local audio files remain available for offline playback because they are already stored on the device. Sonara does not provide a permanent offline-download feature for YouTube Music tracks. YouTube's Terms restrict downloading or otherwise using Service content except where the Service expressly authorises it or YouTube/rightsholders give prior written permission. YouTube's API developer policies separately prohibit API clients from downloading/storing audiovisual copies or offering offline playback without prior written approval. The stream cache used during online playback is bounded and temporary; it is not an offline-download library.

The YouTube Music integration relies on undocumented web endpoints and third-party extraction code. It is not an official YouTube API and does not imply YouTube authorisation or endorsement. Automated access through an unofficial client has ongoing service-terms and compatibility risk. YouTube may change responses, expire URLs, block requests or impose bot checks. Review the [YouTube Terms](https://www.youtube.com/t/terms) and [YouTube API developer policies](https://developers.google.com/youtube/terms/developer-policies) before public distribution. Some tracks can therefore be temporarily unavailable. Sonara does not collect or persist YouTube account cookies, and it does not bypass DRM.

## Architecture and product principles

1. **Native Android first** — Kotlin, Jetpack Compose, AndroidX Media3 and Android platform APIs.
2. **One playback engine** — local and YouTube Music tracks use the same ExoPlayer and MediaSession.
3. **Local-first** — no mandatory account, cloud database, analytics SDK or media-upload server.
4. **Replaceable integrations** — catalogue and playable-media access remain separate behind provider boundaries.
5. **Small and efficient** — bounded stream cache, a 7-second catalogue request deadline, Coil memory/disk artwork caches, sampled local covers and flat UI surfaces with minimal transitions.
6. **Accessible UI** — readable typography, useful loading/error/empty states and explicit playback controls.
7. **Test each layer** — verify features before expanding provider functionality.

## Technology stack

| Area | Technology | Purpose |
|---|---|---|
| Language | Kotlin | App logic |
| UI | Jetpack Compose + Material 3 | Native interface |
| Playback | AndroidX Media3 / ExoPlayer | Local and online playback, system media session |
| YouTube extraction | NewPipe Extractor 0.27.1 + adapted InnerTube resolver | Resolve online audio streams |
| Local database | Room | Cached tracks, favourites, playlists and play history |
| Device library | Android MediaStore + ContentObserver | Automatic discovery and change detection |
| Networking | OkHttp 4.12 | Catalogue requests and audio streams |
| JSON | Kotlin serialization | Provider response handling |
| Artwork | Coil 2.7 | Artwork loading |
| Async work | Kotlin Coroutines + Flow | Background and reactive work |
| Tests | JUnit, AndroidX Test, Compose UI Test | Unit and device verification |

AI inference is not part of the Android APK. Any future AI functionality belongs in a separate Windows desktop companion.

## Main package boundaries

- `core/database` — Room entities, DAOs, migrations and database.
- `core/player` — Media3 player service, session, controller and stream-aware data source.
- `data/scanner` — MediaStore scanner and content observer.
- `data/repository` — local library repository implementations.
- `domain` — app-facing models and repository contracts.
- `feature` — Compose screens, navigation and ViewModels.
- `source/api` — catalogue and playback-source contracts.
- `source/youtube` — YouTube Music catalogue client, stream resolver, models and adapter.

## Build and verify

Open the repository root in Android Studio with JDK 17 and Android SDK 36. The committed Gradle Wrapper is used for sync and command-line builds.

On Windows:

```powershell
.\gradlew.bat :app:testPerfUnitTest :app:compilePerfAndroidTestKotlin :app:lintDebug :app:assembleDebug :app:assemblePerf :app:assembleRelease
```

Run the database migration and UI smoke tests on a connected physical phone:

```powershell
.\gradlew.bat :app:connectedPerfAndroidTest
```

Live YouTube Music discovery and audio streaming require a working internet connection. Also perform a manual device check for search suggestions, album/playlist queue playback, buffering, seeking, Bluetooth/media controls and fallback errors. Unit and instrumentation tests do not replace a real network playback check.

## Roadmap

See [docs/ROADMAP.md](docs/ROADMAP.md) for the current implementation status, physical-device test results, open-source feature research and the phased next steps. See [Hidara–Sonara feature parity and source provenance](docs/source-integration/HIDARA-SONARA-PARITY.md) for the feature-by-feature comparison and the modules directly reused, adapted or written for Sonara.

## Signing and distribution

The application ID is `com.mnzonex.sonara`. Release builds use the dedicated Sonara keystore configured locally through `signing.properties`. Never commit the keystore or signing passwords. The same signing identity must be used for every future update.

The repository includes Hidara-derived GPL-3.0 source and the NewPipe Extractor GPL-3.0-or-later dependency. Review `LICENSE`, `THIRD_PARTY_NOTICES.md` and `docs/integrations/THIRD-PARTY.md` before distributing modified APKs.

---

**MN Sonara** · Built by **MN ZONEX Dev** · Sri Lanka
