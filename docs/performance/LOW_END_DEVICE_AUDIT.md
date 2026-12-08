# Sonara Low-End Device Performance Audit

## Scope and branch isolation

The low-end playback/data-source changes were developed in `perf/low-end-device` and are now merged into `release/sonara-unified` alongside the Aurora Glass redesign, the multi-source synchronized-lyrics integration, and the supplied UI handoff. The `main` branch was not changed. All source branches and their commits remain available.

## Test device

- ZTE Z2466
- Android 15 (API 35), 32-bit ARM
- Approximately 1.9 GiB physical RAM

## Initial graphics snapshot

Before the performance changes, the installed debug app reported 1,562 accumulated frames and 974 janky frames (about 62.36%). Reported frame percentiles were 48 ms (p50), 73 ms (p90), 113 ms (p95), and 500 ms (p99). Process memory was about 99.5 MiB PSS.

**Important:** these were accumulated `dumpsys gfxinfo` counters, not a clean, repeatable benchmark. They identify a serious need for profiling but do not prove which screen or code path caused the jank. The original app was also the active redesign build, while this performance worktree starts from `origin/main`; do not compare their raw frame numbers as an A/B result.

## Changes in this branch

1. `ChunkedDataSource`: replaced recursive range reads with an iterative loop. If a server ends a validated byte range early, reopen from the exact unread offset and retry instead of reporting a truncated stream as a completed song. Throw an EOF error after bounded retries.
2. Added a regression test that simulates an early end-of-range and verifies the complete byte stream is recovered.
3. `LocalTrackDao.replaceAll`: preserve user-owned play/favourite/history metadata but only insert changed/new rows, and delete removed IDs in batches of 500. Unchanged rescans no longer delete and reinsert the entire library.
4. Added tests for incremental add/update/remove behavior and empty-library scans.
5. `LocalPlaybackController`: reuse the queue ID snapshot until the timeline changes; reduce repeated debug artwork logging to track changes.
6. `SonaraMediaDataSourceFactory` and `SonaraPlaybackService`: lazy-initialize the disk cache only for YouTube Music playback. Local-file playback and service startup avoid creating/scanning the remote audio cache.
7. Set a 4 MiB target allocator buffer for the audio-only ExoPlayer while leaving the existing time-based buffer thresholds unchanged.
8. Added a separate `.perf` build type and directed instrumentation tests to it, so physical tests do not replace the existing `.debug` app.

## Verification

- `testPerfUnitTest`, `lintDebug`, `compilePerfAndroidTestKotlin`, `assembleDebug`, `assemblePerf`, and `assembleRelease` all completed successfully.
- `lintDebug` reports 0 errors and 14 warnings. The warnings are dependency-version notices; no lint warning was promoted to an error.
- Release shrinking emitted a non-fatal R8 warning for the optional `META-INF/services/javax.script.ScriptEngineFactory` service entry; the unsigned release APK was still assembled.
- On the ZTE phone, the targeted instrumentation run passed **13/13** tests:
  - ChunkedDataSource: 8/8
  - LocalLibraryDao: 3/3
  - Database migrations: 2/2
- The unfiltered 17-test run had four failures in `HomeScreenSmokeTest` before UI assertions ran. Android 15 on this device failed to grant runtime permissions through UiAutomation and reported an already-registered UiAutomation service. Those four UI tests are therefore an instrumentation-environment issue in this run; they are not counted as passes.
- The existing debug package was left installed; physical tests used `com.mnzonex.sonara.perf`.

## Next profiling pass

The current redesign worktree was inspected read-only. These are candidates to measure, not proven causes:

- The lyrics-only interpolation clock now updates every 100 ms; only the lyrics leaves collect this local clock. Word highlighting remains time-based, while the artwork, metadata and shell stay outside its recomposition scope.
- `AuroraBackdrop` is now a flat opaque background; `GlassPanel` is an opaque surface with a single outline and no backdrop blur, animated sheen or shadow. Repeated list items use simple rows and dividers rather than individual elevated cards.
- Several Compose flows use `collectAsState()`; use lifecycle-aware collection where appropriate so hidden/background screens do not continue unnecessary work.
- The full player now collects a progress-free playback snapshot; the 500 ms transport clock is isolated to seek/progress and lyric leaves rather than invalidating the entire player and shell.

Add a Macrobenchmark run on the final merged UI build for cold startup, Home feed scroll, Library scroll, and Now Playing/lyrics. Capture `FrameTimingMetric` and inspect p50/p90/p95/p99 frame duration and frame overrun alongside Perfetto traces. On a 60 Hz display, the nominal frame budget is about 16.7 ms. Repeat each scenario several times on the same device and build; compare the same cold/warm conditions.

## Integrated UI and player efficiency work

- The app shell retains tab state across switches and keeps the already-fetched Home/Explore content in parent state. The compact floating dock limits persistent visual area and its labels animate only on the selected item.
- Artwork uses memory/disk/network Coil caches for remote covers, a bounded local-art LRU, sampled local bitmap decoding, and a Sonara music-art placeholder rather than the launcher logo.
- The player separates metadata/transport state from its high-frequency playback progress state. Lyrics are cached locally and the lyric interpolation clock is scoped to the lyric views.
- Aurora background gradients and glass-panel sheen brushes are cached with `drawWithCache` instead of being recreated on every draw.

These are implementation-level optimizations. This merge has been build-verified, but it does not yet include a repeatable before/after Macrobenchmark of the final redesigned build.

## Minimal UI and device validation (2026-12-08)

The full app UI was simplified to a near-black/charcoal surface system with crisp white titles, muted secondary text and a restrained lavender accent. Home uses compact square artwork shelves and slim mood chips; Library, Search results and Playlists use flat rows with dividers; Settings uses grouped sections; the player uses a single artwork frame and static controls. Tab switching, player-panel expansion and lyric auto-scroll no longer use large slide/scale/scroll animations.

Image loading uses Coil memory caching (8% of app heap), a 96 MiB persistent artwork disk cache and no crossfade. Local cover decoding is sampled to a maximum 768 px longest edge, with a bounded 16 MiB local artwork LRU. Missing upstream artwork still uses the neutral local placeholder; no placeholder is presented as a real album cover.

YouTube Music catalogue HTTP calls now have a 7-second total call timeout (4-second connect, 6-second read/write bounds). Stream resolution and long audio reads use separate clients and retain their longer/unbounded read policy. The Home/Explore UI also has an 8-second fallback state so it does not remain on skeleton loading indefinitely.

### Unit, UI and lint verification

- `testPerfUnitTest`: 39/39 passed.
- `connectedPerfAndroidTest` on ZTE Z2466 / Android 15: 20/20 passed, 0 skipped, 0 failed. This includes Home/tab/settings navigation, Search close, Play/Pause state, player transport, local library/database and stream data-source tests.
- `compilePerfAndroidTestKotlin`, `compilePerfKotlin`, `lintDebug`, `assembleDebug`, `assemblePerf` and `assembleRelease`: successful; `lintDebug` reported 0 errors and 21 warnings.
- R8 emitted a non-fatal warning for the optional `META-INF/services/javax.script.ScriptEngineFactory` service entry. The release APK still assembled.
- The repo has no production `signing.properties`. For device comparison only, the unsigned release APK was copied and signed with the local Android debug key. That test-signed APK must not be redistributed as a production release.

### Debug versus minified release (same phone)

Three force-stop/launch measurements were made for each installed build using `adb shell am start -W`:

| Metric | Debug | Minified release test build |
|---|---:|---:|
| Cold-start median | 5,829 ms | 878 ms |
| Process PSS after launch | 97,382 KiB | 45,981 KiB |

The same warm-up and scripted swipe sequence was then applied after `dumpsys gfxinfo reset`. These are one device-side swipe pass per screen, not a Macrobenchmark/Perfetto study:

| Screen | Build | Frames | Janky frames | p50 | p90 | p95 | p99 |
|---|---|---:|---:|---:|---:|---:|---:|
| Home | Debug | 143 | 24.48% (35) | 23 ms | 48 ms | 85 ms | 500 ms |
| Home | Release | 196 | 5.61% (11) | 15 ms | 18 ms | 24 ms | 129 ms |
| Library | Debug | 73 | 12.33% (9) | 20 ms | 34 ms | 93 ms | 1,450 ms |
| Library | Release | 84 | 4.76% (4) | 14 ms | 17 ms | 18 ms | 31 ms |
| Settings | Debug | 61 | 6.56% (4) | 18 ms | 21 ms | 23 ms | 32 ms |
| Settings | Release | 63 | 3.17% (2) | 13 ms | 15 ms | 15 ms | 22 ms |

These results show a substantial debug-build overhead on this device. They do not prove that every device or every interaction is hitch-free: the release Home swipe still had an occasional long frame (p99 129 ms), and more repeated runs plus Macrobenchmark/Perfetto traces remain advisable before making a universal smoothness claim.
## Acceptance rule

Do not call the app “lag-free” based on compilation or unit tests. Accept a performance change only after the same repeatable device scenario shows reduced high-percentile frame overrun/jank without playback, scanning, queue, lyrics, or database regressions.
