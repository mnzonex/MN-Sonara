# MN Sonara — current status and release roadmap

**Updated:** 27 December 2026
**Branch:** `main`
**Current source version:** `0.1.8` / version code `11`

This document reflects the current source and the checks actually completed. Device-level checks and the complete performance matrix remain separate release caveats.

## Implemented

### App shell and discovery
- Home, Library, Playlists and Settings are integrated in the app shell.
- YouTube Music Home/Explore shelves, moods/genres, search suggestions, recent searches and filtered search are implemented.
- Album, artist, public-playlist and queue flows map catalogue results into Sonara-owned models.
- Artwork is cached with Coil and uses bounded decoding/cache policies and Sonara fallback resources.

### Local library and persistence
- MediaStore discovery runs after the user grants audio access and refreshes on foreground/library changes.
- Room stores local track metadata, favourites, playlists, listening history, play counts and lyrics cache.
- Database schema is version 7, with migration coverage for the existing schema history.
- Library scanning merges user-owned metadata instead of replacing favourites/play counts after a scan.
- Library sections include device music, favourites/history, playlists and Downloads.

### Playback and player
- One Media3 ExoPlayer/MediaSessionService owns local and online playback.
- Notifications, lock-screen controls, queue and background playback use the same session.
- The expanded player, mini-player, Up Next and related-track flows are integrated.
- Stream cache is format-aware and LRU-bounded (128 MiB); the range data source validates Content-Range and retries at the exact unread offset.
- Mixer controls include supported bass/volume/speaker/spatial controls.
- Lyrics use YouTube Music and multiple fallback providers, LRC/TTML parsing, line/word timing where provided, language matching, source selection and cache.
- The existing YouTube Music discovery, online playback and persistent offline-download workflow remain available. Completed offline audio and artwork are stored in Sonara's app-private storage.

### Windows desktop companion — pre-release source

- A separate Compose Multiplatform Windows module lives in `desktop/`; the Android app module remains unchanged in its platform UI and runtime.
- The desktop source set compiles the shared Kotlin track model, YouTube Music catalogue client/InnerTube code, stream resolver and lyrics providers/parsers directly from the Android source tree.
- The Windows UI has a wide navigation/content/player layout, Home discovery, song search, local library folder picker, metadata scanning, favourites, playlists, downloads, recently played history, queue controls, synced/plain lyrics and playback controls.
- The current YouTube Music discovery, online stream resolution and offline-download resolver remain available in the desktop app. The desktop downloader stores completed files in the user's Music/MN Sonara/Downloads folder.
- Windows playback uses vlcj/libVLC. A desktop mixer now includes Original/Warm/Vocal/Bass/Bright EQ presets, Bass Boost, Volume Lift and an optional VLC spatializer filter. The spatializer control applies to newly started tracks.
- Desktop preferences, folders, favourites, playlists, recent-play history and mixer settings are stored locally on Windows; no cloud sync or Sonara account has been introduced.
- The desktop updater checks the same GitHub Releases API, accepts only the exact `MN-Sonara-Windows-x64.exe` release asset with a valid SHA-256 digest, validates the executable and launches the installer only after user action.
- `.github/workflows/desktop-windows.yml` builds Windows x64 packages on a hosted runner, verifies the official VLC 3.0.24 archive checksum, bundles the runtime and uploads an Actions artifact.

### Release and updates
- Release builds use the retained local Android keystore; signing material stays outside Git.
- Release-only update checks read the public GitHub latest stable release API, validate the exact stable APK asset name/URL, APK size and ZIP signature, and verify the GitHub asset SHA-256 digest when supplied.
- Auto-update checks run at most once every 24 hours in the signed Release build; manual checks are available in Settings.
- Debug, Perf and Benchmark variants do not call the public updater.
- Every release must attach the signed APK as `MN-Sonara-Android.apk`; the version belongs in the release tag/title, not the stable asset filename.

## Verification completed on 27 December 2026

| Check | Result |
|---|---|
| Unit tests | **57 passed, 0 failures, 0 errors, 0 skipped** |
| Android lint | `:app:lintDebug` passed |
| Instrumentation test source | `:app:compileDebugAndroidTestKotlin` passed; instrumentation was not run on a device in this session |
| Perf APK | Minified Perf APK assembled; APK Signature Scheme v2 verified |
| Release APK | Minified Release APK assembled; APK Signature Scheme v2 verified |
| Release package/version | `com.mnzonex.sonara`, `0.1.8`, version code `11`, min SDK 26, target SDK 36 |
| Release APK size | 3,254,076 bytes |
| Release APK SHA-256 | `CA9E706967C161DF3B4ED3EE5AB99E5007CBC2973118405213B9C74877F0CC70` |
| Release signer | `CN=MN ZONEX Dev, OU=MN Sonara, O=MN ZONEX Dev, L=Sri Lanka, C=LK` |
| Git whitespace check | `git diff --check` passed |
| Windows desktop clean compile | `:desktop:clean :desktop:test :desktop:compileKotlin` passed; 5 updater unit tests passed |
| Android source compatibility | `:app:compileDebugKotlin` passed after extracting shared JVM-compatible source |
| Windows EXE packaging | Workflow authored; hosted Windows packaging job not yet run |

The build emitted non-fatal deprecation warnings for Android system-bar colour/contrast APIs and an R8 warning about an optional `javax.script.ScriptEngineFactory` service entry. The build still completed successfully.

The latest physical-device smoke test on record is from 14 December 2026 on ZTE Z2466 / Android 15; it exercised Home, Library, Playlists, Settings, local playback, Pause/Resume, Up Next, Lyrics and Mixer. The Android device is not connected in this release session, so a new installation, live network playback, update install-over-existing-app and permissions regression were not re-run. Keep those as pending device checks.

The full six-screen Macrobenchmark suite has not completed reliably because Android 15 instrumentation previously lost its UiAutomation connection while exporting results. A standalone playlist-scroll benchmark passed earlier, but no zero-jank claim is made.

## Release caveats and remaining verification

### Unofficial YouTube Music integration and offline-download terms

The app retains its current YouTube Music discovery, streaming, lyrics and persistent offline-download implementation. The downloader stores audio and artwork in Sonara's private storage. The integration uses undocumented endpoints and third-party extraction code; it is not official and does not grant rights to copy or store service content. Users and redistributors should review and follow applicable YouTube terms and rightsholder requirements. Do not imply YouTube endorsement or official API status; a successful build does not establish legal permission.

### Public repository and stable update release

The repository `mnzonex/MN-Sonara` is public. The Android Release updater expects the fixed APK asset name `MN-Sonara-Android.apk`. Every future update must increment versionCode, use the retained release key, publish the exact tested source/tag and replace that fixed asset on a stable GitHub Release.

Never place `signing.properties`, `sonara-release.jks`, passwords, API tokens or private keys in Git or release assets. Keep the APK checksum and matching GPL source/notices with each release.

### Full performance matrix

Resolve the ZTE/Android 15 Macrobenchmark runner's UiAutomation/trace-export issue, rerun all six screen benchmarks, and capture cold-start, frame CPU/GPU and overrun percentiles. Test another low-memory Android device before claiming broad device performance.

## Next steps

1. Run the Windows Desktop CI workflow and inspect the installer contents, runtime loading, package size and checksum before treating the EXE as ready.
2. Complete Windows smoke tests for local playback, YouTube Music search/streaming, offline downloads, queue progression, lyrics, mixer controls and update hand-off. The app has not been opened or GUI-tested in this build session.
3. Keep the first desktop package as a preview/Actions artifact; it is not yet a published stable desktop release and no trusted Windows Authenticode signature is configured.
4. When the desktop build is verified, align both apps at `0.2.0`: Android versionName `0.2.0`, versionCode `12`, desktop package version `0.2.0`. Publish both `MN-Sonara-Android.apk` and `MN-Sonara-Windows-x64.exe` on the same stable `v0.2.0` release so neither updater sees an incompatible latest release.
5. Obtain a trusted Windows Authenticode signing route and verify the publisher signature/SmartScreen behaviour before describing public EXEs as trusted-signed.

## Research references

Auxio, InnerTune, RiMusic, Kasette and Music App were reviewed for feature/UX/architecture ideas as documented in the README. They are research references only; Sonara does not claim to have copied code from them. Direct source reuse and dependencies are listed in `THIRD_PARTY_NOTICES.md`.
