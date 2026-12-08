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

- The lyrics-only interpolation clock now updates every 60 ms rather than 40 ms. Profile word-highlight accuracy and frame cost on the final device before reducing its cadence further.
- `AuroraBackdrop` now builds size-dependent gradients in `drawWithCache`; `GlassPanel` caches its sheen brush. Repeated panel shadows/borders still need measurement in a Macrobenchmark/Perfetto trace.
- Several Compose flows use `collectAsState()`; use lifecycle-aware collection where appropriate so hidden/background screens do not continue unnecessary work.
- The full player now collects a progress-free playback snapshot; the 500 ms transport clock is isolated to seek/progress and lyric leaves rather than invalidating the entire player and shell.

Add a Macrobenchmark run on the final merged UI build for cold startup, Home feed scroll, Library scroll, and Now Playing/lyrics. Capture `FrameTimingMetric` and inspect p50/p90/p95/p99 frame duration and frame overrun alongside Perfetto traces. On a 60 Hz display, the nominal frame budget is about 16.7 ms. Repeat each scenario several times on the same device and build; compare the same cold/warm conditions.

## Integrated UI and player efficiency work

- The app shell retains tab state across switches and keeps the already-fetched Home/Explore content in parent state. The compact floating dock limits persistent visual area and its labels animate only on the selected item.
- Artwork uses memory/disk/network Coil caches for remote covers, a bounded local-art LRU, sampled local bitmap decoding, and a Sonara music-art placeholder rather than the launcher logo.
- The player separates metadata/transport state from its high-frequency playback progress state. Lyrics are cached locally and the lyric interpolation clock is scoped to the lyric views.
- Aurora background gradients and glass-panel sheen brushes are cached with `drawWithCache` instead of being recreated on every draw.

These are implementation-level optimizations. This merge has been build-verified, but it does not yet include a repeatable before/after Macrobenchmark of the final redesigned build.

## Acceptance rule

Do not call the app “lag-free” based on compilation or unit tests. Accept a performance change only after the same repeatable device scenario shows reduced high-percentile frame overrun/jank without playback, scanning, queue, lyrics, or database regressions.
