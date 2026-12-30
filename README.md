# MN Sonara

<p align="center">
  <strong>A calm space for the music you love.</strong><br/>
  A desktop and mobile music player by <strong>MN ZONEX Dev</strong>.
</p>

<p align="center">
  <strong>Platforms:</strong> Android Â· Windows 10/11 x64<br/>
  <strong>Android package:</strong> `com.mnzonex.sonara`<br/>
  <strong>Combined release target:</strong> 0.3.16 (Android version code 19)
</p>

---

<p align="center">
  <a href="https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Android.apk"><strong>Download latest Android APK</strong></a> Â·
  <a href="https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Windows-x64.exe"><strong>Download latest Windows installer (.exe)</strong></a> Â·
  <a href="https://github.com/mnzonex/MN-Sonara/releases/latest">Release notes</a>
</p>

## What Sonara is

MN Sonara is a cross-device music player built around two listening libraries in one interface:

- Local music stored on the device: Android uses MediaStore; Windows scans folders selected by the user.
- YouTube Music catalogue discovery and online playback through an unofficial, replaceable source integration.

The Android app is local-first for device-library data. Favourites, playlists, play history, lyrics cache and listening statistics are stored in a local Room database. The Windows desktop app stores its local preferences, favourites, playlists and recent-play history on the PC. Sonara does not require a Sonara account, a cloud database or a media-upload service.

## Features

### Home, discovery and search

- YouTube Music Home shelves, moods, genres and Explore/category pages.
- Live search suggestions, recent searches and prefetched results.
- Search filters for songs, videos, albums, artists and playlists.
- Album, artist and public-playlist pages.
- Remote artwork with Coil memory/disk caching, plus a Sonara fallback for unavailable covers.
- A compact app shell with Home, Library, Playlists and Settings.

### Device music library

- Automatic MediaStore discovery after the user grants audio access.
- Room-backed local metadata, favourites, play counts, playlists and listening history.
- Search by title, artist, album, folder, file name and genre.
- Library sections for songs, albums, artists, folders, genres, favourites, recent/most played items and downloads.
- Rescans merge user-owned favourites and play counts rather than treating a failed scan as an empty library.
- Local audio stays in its original device location; Sonara uses the granted content URI.

### Playback and queue

- One AndroidX Media3 / ExoPlayer session, owned by `SonaraPlaybackService`.
- The same session drives the player UI, notification, lock screen, Bluetooth and Android media controls.
- Local files and online tracks use the same app player and queue.
- Up Next, related-track loading, play-next/queue actions, seek and previous/next controls.
- A mini-player and an expanded player that can be dismissed without stopping playback.
- Buffering and stream failures are represented in playback state rather than pretending a track is playing.
- Android audio-route changes and audio focus are handled by Media3.

### Online stream reliability

- Stable Sonara IDs use the `sonara://ytm/{videoId}` scheme; expiring stream URLs are resolved only when playback needs them.
- The resolver combines adapted YouTube InnerTube client logic with NewPipe Extractor routes.
- Candidate streams are checked before use; requests use bounded byte ranges and retry from the exact unread byte offset.
- Stream cache keys include the video ID and selected format/itag. The cache is LRU-bounded (128 MiB).
- Fully cached streams may replay offline while they remain in that temporary cache. This is separate from a permanent download.

### Lyrics and audio controls

- Multi-provider lyrics lookup: YouTube Music, BetterLyrics, LyricsPlus, KuGou, Unison, SimpMusic and LRCLIB.
- LRC/TTML parsing, line timing and word timing where a provider supplies timestamps.
- Provider/source selection, synchronization offset and local cache.
- Language/script matching prevents obviously unrelated lyrics from being shown.
- A no-lyrics state is shown when providers do not return a suitable result.
- The player mixer includes supported audio controls such as bass, volume lift, speaker clarity and spatial/8D processing.

### Offline listening and downloads

- Music files already stored on the device remain available for offline playback through Android MediaStore.
- The current app also includes a persistent offline-download workflow for YouTube Music catalogue tracks. Completed audio and artwork are stored in Sonara's app-private storage, with progress, retry and remove controls in the Library.
- This online-source feature depends on an unofficial integration and is subject to YouTube service changes and applicable terms/rights. Sonara is not endorsed by YouTube. Users should review the [YouTube Terms](https://www.youtube.com/t/terms) and applicable rights before using or redistributing this feature.

## Technical architecture

| Area | Implementation |
|---|---|
| Language | Kotlin |
| UI | Android: Jetpack Compose + Material 3; Windows: Compose Multiplatform + Material 3 |
| Playback | Android: Media3 / ExoPlayer / MediaSession; Windows: vlcj + libVLC |
| Local storage | Android: Room; Windows: local Java Preferences for desktop metadata and preferences |
| Library | Android MediaStore + ContentObserver; Windows user-selected folder scanning + jaudiotagger |
| Catalogue | Adapted YouTube Music InnerTube client and Sonara provider adapter |
| Stream extraction | NewPipe Extractor plus InnerTube fallbacks |
| Network | OkHttp |
| JSON | Kotlin Serialization |
| Artwork | Coil |
| Background work | Kotlin Coroutines, Flow and Android WorkManager |
| Tests | Android JUnit, AndroidX Test, Room migration tests and Macrobenchmark; desktop JUnit updater tests |

### Package boundaries

- `core/database` â€” Room entities, DAOs, schema migrations and persisted library data.
- `core/player` â€” Media3 service/session, playback controllers and stream-aware data sources.
- `data/scanner` â€” MediaStore scanner and content observation.
- `data/repository` â€” local-library and playback-facing repository implementations.
- `domain` â€” app-facing models and repository contracts.
- `feature` â€” Compose screens, navigation, ViewModels and user interactions.
- `source/api` â€” source-provider contracts.
- `source/youtube` â€” YouTube Music catalogue client, stream resolver, models and adapter.
- `feature/player/lyrics` â€” lyrics providers, parsers, language filtering and cache integration.
- `feature/update` â€” stable GitHub release parsing, APK download validation and Android installer hand-off.

## Build from source

### Requirements

- Android build: Android Studio with JDK 17, Android SDK Platform 36 and matching Build Tools.
- Windows desktop build: JDK 21 and WiX Toolset 3.14.1.
- Windows: use `gradlew.bat`; macOS/Linux: use `./gradlew`.

The committed Gradle Wrapper is the build authority.

### Windows

Run from the repository root:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:compileDebugAndroidTestKotlin
.\gradlew.bat :app:assemblePerf
.\gradlew.bat :app:assembleRelease
```

The release build requires a local `signing.properties` file that points to your own release keystore. Copy `signing.properties.example` and configure it locally. Never commit the keystore or passwords.

### Windows desktop

The desktop module needs JDK 21. Run its source compilation and unit tests with:

```powershell
.\gradlew.bat :desktop:test
.\gradlew.bat :desktop:compileKotlin
```

The Windows installer is built by [Windows Desktop CI](.github/workflows/desktop-windows.yml). That workflow installs WiX, verifies the official VLC archive checksum, stages the selected audio-only runtime through scripts/windows/stage-vlc-runtime.ps1, and creates the unsigned Windows EXE Actions artifact. See [docs/WINDOWS-DESKTOP.md](docs/WINDOWS-DESKTOP.md) for its runtime, update and verification details.

### Physical-device verification

Connect an Android device with USB debugging enabled:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat :macrobenchmark:connectedBenchmarkAndroidTest
```

Macrobenchmark results are device- and runner-dependent. The ZTE/Android 15 runner has produced `UiAutomation` / `DeadObjectException` failures while exporting traces. The individual playlist-scroll benchmark passed after its test-data setup was fixed, but the complete six-screen Macrobenchmark suite has not yet been reliably verified on that device. Do not interpret this as zero jank or a complete performance pass.

Also perform a manual device test for permissions, local scanning, library persistence, player controls, background playback, Bluetooth/media controls, lyrics fallback, network loss and app updates. Unit tests and compilation do not replace live service/device testing.

## Releases and in-app updates

- Application ID: `com.mnzonex.sonara`.
- Release signing must use the same private keystore for every in-place update.
- The signed Release build checks the repository's latest stable GitHub Release once per 24 hours and offers a manual check in Settings.
- Update downloads are checked for an allowed HTTPS GitHub release path, plausible size, APK ZIP signature and the release SHA-256 digest when present.
- Android's package installer performs the final update; the user must approve installation and grant the required install permission.
- The Android updater selects the signed `MN-Sonara-Android.apk` asset from the latest combined GitHub Release. The Windows updater independently selects `MN-Sonara-Windows-x64.exe` from the same release metadata. Both stable asset URLs are public; no GitHub token is embedded in either application.
- Debug, Perf and Benchmark variants do not run the public updater.

A combined release must include the signed Android APK, the direct Windows installer EXE, both platform checksum manifests, release notes and the corresponding source for that exact build. Keep the source archive and dependency notices accessible with the release. See [docs/RELEASE-GUIDE.md](docs/RELEASE-GUIDE.md).

## Windows desktop

The Windows desktop app is built in the same repository with Compose Multiplatform. It reuses the shared Kotlin track model, YouTube Music catalogue client, stream resolver, and lyrics parsers/providers from the Android source rather than maintaining a separate music-source implementation.

The Windows desktop app currently includes a Windows-oriented library/search layout, local music-folder scanning, YouTube Music discovery/search, online playback, the existing offline-download path, favourites, playlists, recent-play history, a playback queue, lyrics and desktop audio controls. Some Android-only integrations do not map directly to Windows; Android notifications/MediaSession, MediaStore/Room, and the Android-specific audio effects are not claimed as desktop features.

The Windows desktop release target is 0.3.16. The built-in updater checks GitHub on app startup, downloads and verifies new installers automatically, retries temporary network failures with bounded backoff, and starts the quiet Windows installer after the app exits. Settings retains a manual update check and shows download progress; a verified installer applies quietly when the app exits.

### Windows build

- CI workflow: [Windows Desktop CI](.github/workflows/desktop-windows.yml). The combined public release is produced by [MN Sonara Combined Release](.github/workflows/android-release.yml).
- Target: Windows 10 and Windows 11, x64 installer (MN-Sonara-Windows-x64.exe). 32-bit Windows, Windows 7/8 and Windows ARM64 are not supported targets.
- Build toolchain: JDK 21 and WiX Toolset 3. The installer is configured for per-user installation and does not require administrator privileges for the normal install path.
- The workflow verifies the official VLC 3.0.24 Windows x64 archive SHA-256 and bundles a selected audio-only runtime subset (audio codecs, HTTP(S)/local access, equalizer, spatializer and Windows audio output). Unused GUI, video, subtitle, visualisation and server/casting plugins are omitted. Required upstream VLC notices and applicable licence texts are included. A separate VLC installation is not required.
- The desktop updater checks the public GitHub Releases API on startup, accepts only the exact MN-Sonara-Windows-x64.exe release asset, validates its size, MZ header and SHA-256 digest, and downloads it automatically. It retries failed checks/downloads with a 15-second to 2-minute backoff and schedules a quiet installer launch after the app exits; Settings retains a manual update check and shows download progress. Only successful stable-release checks update the 24-hour cache; failed HTTP/network responses do not, and legacy failure-cache timestamps are ignored.
- Stable direct downloads: [Android APK](https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Android.apk) Â· [Windows x64 installer](https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Windows-x64.exe). The links are separate even though both files belong to the same release.
- Each combined stable release carries both `MN-Sonara-Android.apk` and `MN-Sonara-Windows-x64.exe` under one aligned version tag. Android and Windows update managers select only their own named asset from the shared release.

The Windows desktop app also exposes the Windows VLC equalizer presets (Original, Warm, Vocal, Bass, Bright), Bass Boost, Volume Lift and the optional VLC spatializer filter. Mixer choices are saved locally. See [the Windows desktop notes](docs/WINDOWS-DESKTOP.md) for the build/runtime and updater details.

The Windows installer is attached to the combined GitHub Release as a direct `.exe` file. The ZIP generated internally by GitHub Actions is only temporary artifact transport and is not the public download. The installer is not signed with a publicly trusted Windows Authenticode certificate yet, so SmartScreen may show an unknown-publisher warning.

## Privacy and service limitations

- No mandatory Sonara sign-in or Sonara cloud account.
- Device library metadata and user preferences are stored locally.
- Local audio files are not uploaded by the MediaStore scanner.
- YouTube Music integration uses undocumented web endpoints; it is not the official YouTube Data/API client, and YouTube does not endorse Sonara.
- Service responses, stream URLs, bot checks and availability can change without notice. Some tracks may fail to resolve.
- Sonara does not bypass DRM. Review the [YouTube Terms](https://www.youtube.com/t/terms) and the [YouTube API Services Developer Policies](https://developers.google.com/youtube/terms/developer-policies) before enabling or distributing any feature that interacts with YouTube content. The API policy applies to API Clients using YouTube API Services; Sonara's current integration is an unofficial web-endpoint integration, not an official API integration.

## Credits and acknowledgements

### Code and assets used

- **Hidara for Android â€” NiMAA (FlinnZee):** selected YouTube Music InnerTube client, JSON traversal, catalogue parsing/models and stream-resolver source were adapted and modified for Sonara. The LRC parser and lyrics-provider adapters were also adapted. The specific source snapshots, file mapping and modification notes are recorded in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and [the source-provenance audit](docs/source-integration/HIDARA-SONARA-PARITY.md).
- **NewPipe Extractor â€” TeamNewPipe:** used as a library dependency for stream extraction; it is not copied wholesale into Sonara.
- **Phosphor Icons:** selected icon paths are used as Android vector drawables under the MIT license. See the notices for the exact resource location and attribution.

### Design and feature research (no code copied)

The following open-source projects were reviewed for feature ideas or UX/architecture patterns. They are not Sonara dependencies, and no source code from them is claimed as copied:

- [Auxio](https://github.com/OxygenCobalt/Auxio) â€” local music library, tags and Media3 architecture.
- [InnerTune](https://github.com/z-huang/InnerTune) â€” YouTube Music catalogue and player feature research.
- [RiMusic](https://github.com/OpenSoftware-World/RiMusic) â€” lyrics, library and listening-feature research.
- [Kasette](https://f-droid.org/en/packages/com.kasette.app/) â€” minimal local-first library and navigation ideas.
- [Music App](https://github.com/dariomatias-dev/music_app) â€” queue, sleep timer and playback UX research.

Names and logos belong to their respective authors. Listing a project as a research reference is not a claim of endorsement or affiliation.

## License

The combined MN Sonara application source is distributed under the **GNU General Public License v3.0 only (GPL-3.0-only)**. The repository includes the complete license text in [LICENSE](LICENSE).

GPL-3.0 is retained because Sonara contains modified Hidara-derived GPL-3.0 source and uses the GPL-3.0 NewPipe Extractor dependency. MIT is a permissive license and cannot be used to remove the upstream GPL obligations from code derived from those components. Keep upstream notices, the source-provenance records and applicable third-party license notices when redistributing.

The root [LICENSE](LICENSE) is the complete, unchanged GNU GPL v3 text; [COPYRIGHT](COPYRIGHT) records MN ZONEX Dev ownership and project notices. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and [docs/integrations/THIRD-PARTY.md](docs/integrations/THIRD-PARTY.md) for component-level details. This documentation is not legal advice.

---

**MN Sonara** Â· Built by **MN ZONEX Dev** Â· Sri Lanka
