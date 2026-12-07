# Test plan

## Automated CI gates

1. Gradle dependency/configuration and Kotlin compilation.
2. Local JVM unit tests for entity mapping and HomeViewModel sync/error behavior.
3. Android lint.
4. Instrumentation smoke-test source compilation.
5. Debug APK assembly.
6. Minified release APK assembly to catch R8/resource-shrinking issues.

CI does not start a hosted Android emulator. The instrumentation test can be run against a connected physical phone with USB debugging enabled.

## Physical-device smoke test

1. Install the debug APK and launch Sonara.
2. Confirm the first-launch audio permission prompt appears; grant it.
3. Confirm local songs load automatically without a scan button.
4. Force-close and reopen the app. Confirm the cached library appears while refresh runs.
5. Put Sonara in the background and return. Confirm the library refreshes.
6. Add a supported audio file while Sonara is open; wait for Android MediaStore to index it and confirm it appears.
7. Remove a test audio file and confirm it disappears after the index updates.
8. Play a track. Confirm audio starts, then pause/resume from the notification or lock screen.
9. Unplug wired headphones or disconnect Bluetooth and confirm playback pauses.
10. Deny/revoke audio permission and confirm the library is hidden without a crash; allow access again in Settings and reopen.
11. Check an empty library and a larger library.
12. Save a logcat capture if any step fails.

## Detailed physical-device gates

### Install and permissions
- Fresh install and first-launch audio permission prompt.
- Grant, deny, deny repeatedly, and enable permission through Android Settings.
- Revoke permission in Settings while the app is backgrounded.
- Relaunch after process death and after device reboot.

### Local media library
- Empty device, one audio file, and a large library.
- MP3, M4A/AAC, FLAC and other formats supported by the device decoder.
- Missing/unknown title, artist or album metadata.
- Missing artwork and deleted/moved files.
- Add/remove files while app is foregrounded and during an active scan.
- Audio copied to SD card or secondary external storage where available.
- MediaStore unavailable or temporarily returning a null cursor; cached list must not be erased.

### Playback
- Play a track, then pause/resume from notification and lock screen.
- Next/previous queue items and end-of-queue behavior.
- Audio focus interruption by another app, then regain focus.
- Unplug wired headphones and disconnect Bluetooth output.
- Screen off, app backgrounded, and navigation away from Sonara.
- Remove/revoke access to a file during playback and confirm graceful error handling.
- Process/service recreation.

### Release verification
- Minified release APK starts on a physical device.
- APK size recorded.
- Signature verified with apksigner.
- Install over the previous signed release.
- Keystore absent from repository and build logs.

## Known limits

JVM tests and source compilation do not prove real device behavior. The handset pass is required to verify actual MediaStore contents, vendor-specific permission behavior, Bluetooth routing, notification UI and audio focus.
