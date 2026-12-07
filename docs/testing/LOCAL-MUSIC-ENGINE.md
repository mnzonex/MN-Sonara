# Local Music Engine — automatic sync verification

This milestone uses Android MediaStore, Room, lifecycle-aware permission handling and a foreground ContentObserver. It does not require a manual scan action.

## Automated checks

- Mapper unit tests verify MediaStore entity to domain-model conversion.
- HomeViewModel unit tests cover successful loading, retained cache after scan errors, permission revocation, refresh events arriving during an active scan, observer shutdown in the background, and denied-permission state.
- Compose instrumentation smoke-test source is compiled in CI.
- CI runs unit tests, Android lint, instrumentation-test source compilation, debug APK build and minified release APK build.
- CI does not boot a hosted emulator; install and playback smoke tests are performed on a physical phone.

## Manual device verification

Run on Android 8.0+ devices, including a lower-end physical phone.

1. Install the debug APK and open Sonara. Android shows the audio permission prompt on first launch (not during installation).
2. Grant audio access. Sonara should automatically load the device's indexed music without a scan button.
3. Close and reopen Sonara. The Room cache should appear immediately while MediaStore refreshes it in the background.
4. Send Sonara to the background and return to it. The library should refresh automatically.
5. Add or remove a music file while Sonara is foregrounded. After Android indexes the file, the list should update without user action.
6. Deny audio access. Sonara should show a friendly explanation, remain usable without crashing, and request access again on a later foreground entry.
7. Revoke audio access in Android Settings while Sonara is backgrounded, then return. Sonara should hide stale library items and request access again.
8. Test an empty device and confirm the empty-library message is shown after discovery completes.
9. Tap a track and verify playback starts. Test pause/resume, audio focus interruption, unplugging headphones, and notification/lock-screen controls.
10. Test a large library and add/remove files while a refresh is already running. The queued refresh should eventually reflect the latest MediaStore state.

## Failure handling

- A genuine empty MediaStore cursor is treated as an empty library.
- A null MediaStore cursor is treated as a scan failure, not an empty library. This prevents a transient provider failure from deleting the saved Room cache.
- If a scan fails, the last saved library is retained and the UI shows a recoverable message.
- Media change notifications received during an active scan queue one additional refresh instead of being dropped.
- Permission revocation clears the visible library and stops the foreground observer.
- Playback connection and player errors are returned to the UI; unplayable or missing selected tracks do not silently start a different song.

## Implementation details

- The permission is READ_MEDIA_AUDIO on Android 13+ and READ_EXTERNAL_STORAGE on Android 8.0–12L.
- Permission requests are lifecycle-aware and deduplicated for a foreground session.
- If Android stops displaying the permission dialog after repeated denials, the UI offers a direct link to Sonara's app settings.
- MediaStore queries run on Dispatchers.IO.
- Room is the persistent metadata cache; UI observes its Flow so cached tracks can render before a refresh finishes.
- A conflated ContentObserver signal is debounced before a refresh, avoiding a full query for every rapid media-index notification.
- The observer is cancelled when Sonara leaves the foreground or audio access is revoked.
- ExoPlayer handles audio focus and stops playback when audio output becomes noisy (for example, wired headphones are unplugged).
- No MANAGE_EXTERNAL_STORAGE permission is requested. Audio bytes are not copied or uploaded.

Android may stop displaying a permission dialog after repeated denials. In that case, enable Music and audio access for Sonara in Android Settings.
