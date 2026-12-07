# Test plan

## Automated CI gates

1. Gradle dependency/configuration and Kotlin compilation.
2. Local JVM unit tests for entity mapping and HomeViewModel sync/error behavior.
3. Android lint.
4. Debug APK assembly.
5. Minified release APK assembly to catch R8/resource-shrinking issues.
6. Android API 35 emulator smoke test for app launch and the home/library screen.

## Manual physical-device gates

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

CI cannot verify the actual music files, vendor-specific MediaStore behavior, Bluetooth routing, notification UI, or audio focus behavior on the user's handset. Those require the physical-device pass above.
