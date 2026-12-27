# Historical Sonara low-end device performance audit

**Original audit date:** 8–9 December 2026
**Current implementation/status:** see [the current roadmap](../ROADMAP.md), updated 14 December 2026.

> This document preserves measurements and engineering notes from the original performance worktree. Branch names, test counts, APK signing state and measurements below are historical snapshots, not the current build status. The work is now integrated into `main`; the current branch and verification state are recorded in the roadmap.

## Original scope and branch isolation

At the time, low-end playback/data-source changes were developed in `perf/low-end-device` and integrated with the UI redesign in `release/sonara-unified`. The original note that `main` was untouched described that historical worktree only; it is no longer the current repository state.

## Test device

- ZTE Z2466
- Android 15 (API 35), 32-bit ARM
- Approximately 1.9 GiB physical RAM

## Initial graphics snapshot

Before those performance changes, the installed debug app reported 1,562 accumulated frames and 974 janky frames (about 62.36%). Reported frame percentiles were 48 ms (p50), 73 ms (p90), 113 ms (p95), and 500 ms (p99). Process memory was about 99.5 MiB PSS.

**Important:** these were accumulated `dumpsys gfxinfo` counters, not a clean, repeatable benchmark. They identify a need for profiling but do not prove which screen or code path caused the jank. The original app was also a different redesign build, so the raw frame numbers must not be treated as a controlled A/B comparison.

## Engineering changes recorded in the original audit

1. `ChunkedDataSource`: replaced recursive range reads with an iterative loop. If a server ends a validated byte range early, reopen from the exact unread offset and retry instead of reporting a truncated stream as a completed song.
2. Added regression coverage that simulates an early end-of-range and verifies the complete byte stream is recovered.
3. `LocalTrackDao.replaceAll`: preserve user-owned play/favourite/history metadata, insert only changed/new rows and remove deleted IDs in batches.
4. Added tests for incremental add/update/remove behavior and empty-library scans.
5. `LocalPlaybackController`: reuse the queue ID snapshot until the timeline changes and reduce repeated artwork logging.
6. Lazy-initialize the remote disk cache only for YouTube Music playback; local-file playback and service startup avoid scanning the remote cache.
7. Configure a bounded audio allocator buffer for audio-only ExoPlayer while retaining time-based buffering thresholds.
8. Add a separate profileable `.perf` build type so physical performance tests do not replace the existing debug app.

These are historical notes. Current source may contain subsequent adaptations; use the current source and test results as the authority.

## Historical verification snapshot

The original audit reported unit/instrumentation runs, lint and APK builds on the ZTE phone. Its release APK was unsigned at that time, and the old test/benchmark results must not be substituted for the current 14 December verification.

## Profiling guidance

- Measure cold startup, Home feed scroll, Library scroll, Playlists scroll, Settings scroll and player/lyrics interactions.
- Capture FrameTimingMetric frame duration/overrun percentiles and inspect Perfetto traces.
- Repeat scenarios on the same device/build with the same cold/warm conditions.
- Track P50/P90/P95/P99 and janky-frame rate.
- Compare the same test scenario before and after a code change; do not infer causes from aggregate gfxinfo totals alone.

The 14 December playlist-scroll measurement recorded CPU frame P50 17.6 ms and P95 34.9 ms, but the complete physical Macrobenchmark suite did not reliably finish because the Android 15 instrumentation runner lost its UiAutomation connection during trace export. See [ROADMAP.md](../ROADMAP.md) for the current verification summary.

## Acceptance rule

Do not call the app “lag-free” based on compilation or unit tests. Accept a performance change only after the same repeatable device scenario shows reduced high-percentile frame overrun/jank without playback, scanning, queue, lyrics or database regressions.
