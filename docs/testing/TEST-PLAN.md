# Test plan

## Automated CI gates

1. Gradle dependency/configuration and Kotlin compilation.
2. JVM unit tests for entity mapping, YouTube Music parsing and HomeViewModel behavior.
3. Android lint.
4. Instrumentation-test source compilation.
5. Database migration test: v1 to v2 schema validation and preservation of an existing track.
6. Room library persistence test: favourites, play counts and playlist membership survive a MediaStore rescan.
7. Compose UI smoke tests on a connected Android device.
8. Debug APK assembly.
9. Minified release APK assembly to catch R8/resource-shrinking issues.

CI compiles instrumentation tests but does not necessarily boot a hosted Android emulator. Connected physical-device runs are required for handset-specific behavior.

## Database and library instrumentation tests

- Migrate a v1 Room database to v2 and validate the complete schema.
- Confirm existing track metadata and playback content URI survive migration.
- Confirm new non-null columns receive safe defaults and nullable fields remain null.
- Confirm favourites, play count and last-played time survive `replaceAll` during a rescan.
- Confirm playlist membership remains attached to the same MediaStore track ID after a rescan.
- Confirm deleting a playlist cascades to its playlist entries.
- Confirm an inserted play increments the count and is visible to recent/most-played queries.

## Physical-device smoke test

1. Install/update the debug APK and launch Sonara without clearing app data.
2. Confirm audio permission handling is correct; grant access when prompted.
3. Confirm local songs load automatically without a manual scan action.
4. Force-close and reopen the app. Confirm the cached library appears while refresh runs.
5. Put Sonara in the background and return. Confirm the library refreshes.
6. Add/remove an indexed audio file while Sonara is open and confirm the library updates.
7. Open Artists, Albums, Folders and Genres; open a group and play a track.
8. Search across title, artist, album, folder, file name and genre.
9. Create a playlist, add multiple songs, remove a song, rename and delete the playlist.
10. Mark/unmark a favourite and verify the state persists after app restart.
11. Play a local song and verify Recently played and Most played update without duplicate counts on pause/resume.
12. Play a track. Confirm audio starts, then pause/resume from notification or lock screen.
13. Unplug wired headphones or disconnect Bluetooth and confirm playback pauses.
14. Deny/revoke audio permission and confirm the library is hidden without a crash; enable access again in Settings.
15. Check empty, small and large local libraries. Save logcat output if any step fails.

## YouTube Music catalogue check

- Open Search music.
- Search for a common song title and verify suggestions/search results on a working network.
- Switch between Songs, Albums, Artists, Playlists and Videos.
- Open an album, artist and playlist browse page.
- Open lyrics for a supported song.
- Open a song in the official YouTube Music app.
- Verify an offline/network error is recoverable and does not interrupt local playback.

Catalogue search results are metadata-only. Direct YouTube Music streaming inside Sonara is not implemented.

## Detailed release verification

- Minified release APK starts on a physical device.
- APK size and ABI contents are recorded.
- APK signature is verified with Android SDK Build Tools.
- Install-over-update test passes using the retained release key.
- Keystore is absent from repository, logs and release artifacts.
- Third-party notices and GPL-3.0 obligations are reviewed.
- Release notes and known limitations are written.

## Known limits

JVM tests and source compilation do not prove real device behavior. A handset pass is required to verify MediaStore results, vendor-specific permission behavior, Bluetooth routing, notification UI, actual network access and audio focus. YouTube Music's undocumented web endpoint may change independently of Sonara.
