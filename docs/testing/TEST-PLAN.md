# MN Sonara test plan

Updated: 14 December 2026.

## Automated CI gates

Run from the repository root:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:compileDebugAndroidTestKotlin
.\gradlew.bat :app:assemblePerf
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease
```

These checks cover JVM unit tests, Android lint, Android instrumentation-source compilation and all app build variants. A successful build is not a substitute for connected-device tests.

## Database and library tests

- Validate all committed Room schema migrations through the current schema version (7).
- Confirm existing tracks, favourites, play counts, playlist entries, lyrics cache and download records survive applicable migrations.
- Confirm MediaStore rescans add/update/remove rows without discarding user-owned favourites, play counts or playlist membership.
- Confirm failed/empty MediaStore queries do not replace a previously saved library as if the device had no music.
- Confirm playlist create, rename, delete, add and remove behavior.
- Confirm download records and file removal remain consistent if the download capability is enabled in a permitted test environment.

## Physical-device smoke test

1. Install/update the Perf APK using `adb install -r`; do not clear app data for an install-over-update test.
2. Grant audio permission and confirm local songs are discovered automatically.
3. Confirm Library, Playlists, Settings and Search navigation.
4. Force-close and reopen; confirm library, favourites, playlists and listening history persist.
5. Search local songs by title, artist, album, folder, file name and genre.
6. Open and play a local track. Test Play/Pause, seek, previous/next and queue behavior.
7. Put Sonara in the background. Test notification, lock-screen, audio focus and background playback.
8. Test wired-headset unplug and Bluetooth disconnect on a real headset, and record the MediaSession state before/after.
9. Test online catalogue suggestions/results, album/artist/playlist pages and stream playback on a working network.
10. Test Up Next, queue continuation, route fallback and network failure/retry.
11. Test Lyrics with timed LRC/TTML, plain lyrics, wrong-language provider results and a true no-lyrics result.
12. Test Mixer controls and restore defaults after the test.
13. Revoke/regrant media permission; confirm the app responds without a crash.
14. Test process recreation, screen rotation (if supported), low storage and network loss.
15. Save Logcat and test reports for every failure; distinguish app exceptions from Android test-runner failures.

## App updates

Only the signed Release build uses the public updater. After the repository is Public and a stable GitHub Release includes an APK asset:

- Test the latest-release API from a clean, unauthenticated client.
- Test Settings → App Updates → Check for updates.
- Test the once-per-24-hour automatic check.
- Test downloading and handing the APK to Android's package installer.
- Verify package ID, increasing version code, retained signing certificate and user data after install-over-update.
- Test no-update, malformed metadata, bad URL, missing APK, bad digest, network loss and installer-cancel states.

## Download policy gate

The source contains a persistent YouTube Music download implementation. Do not test or distribute downloads of YouTube Service content in production until the required YouTube/rightsholder authorisation is documented. If the permission cannot be obtained, remove/disable this feature for production. Local device-file offline playback is tested separately.

## Performance test plan

Use the same device/build and repeatable cold/warm conditions for:

- Cold startup / time to initial display.
- Home feed scroll and artwork loading.
- Library list scroll and local artwork.
- Playlists grid scroll.
- Settings scroll.
- Player/lyrics/Up Next interactions.

Record Macrobenchmark FrameTimingMetric (frame duration and frame overrun) and inspect Perfetto traces for slow frames. Report sample count, P50/P90/P95/P99 and janky-frame rate. Do not claim zero jank from one swipe, a unit test, or an APK build.

The ZTE Z2466 / Android 15 Macrobenchmark runner has shown UiAutomation / DeadObjectException failures while exporting traces. A standalone playlist-scroll benchmark passed; the full device suite remains unverified. See [ROADMAP.md](../ROADMAP.md).

## Known limits

- YouTube Music uses undocumented web endpoints and can change independently of Sonara.
- Catalogue availability does not guarantee every track will stream on every network/device.
- Unit tests and source compilation do not prove Bluetooth routing, notification behavior, service compatibility, UI smoothness or update installation on real devices.
- The complete physical-device Macrobenchmark suite has not yet produced a reliable pass.
