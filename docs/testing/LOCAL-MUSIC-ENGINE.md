# Local Music Engine — automatic sync verification

This milestone uses Android MediaStore, Room, lifecycle-aware permission handling and a foreground ContentObserver. It does not require a manual scan action.

## Automated checks

- testDebugUnitTest verifies MediaStore row to domain mapping.
- assembleDebug verifies Kotlin, Compose, Room/KSP and Media3 integration through GitHub Actions.

## Manual device verification

Run on Android 8.0+ devices, including a lower-end physical phone.

1. Install the debug APK and open Sonara. Android shows the audio permission prompt on first launch (not during installation).
2. Grant audio access. Sonara should automatically load the device's indexed music without a scan button.
3. Close and reopen Sonara. The Room cache should appear immediately while MediaStore refreshes in the background.
4. Send Sonara to the background and return to it. The library should refresh automatically.
5. Add or remove a music file while Sonara is foregrounded. After Android indexes the file, the list should update without user action.
6. Deny audio access. Sonara should show a friendly explanation, remain usable without crashing, and request access again on a later foreground entry.
7. Revoke audio access in Android Settings while Sonara is backgrounded, then return. Sonara should request access and stop showing stale library items if access remains denied.
8. Test an empty device and confirm the empty-library message is shown after discovery completes.
9. Tap a track and verify that playback starts. Test lock-screen/notification controls separately.

## Implementation details

- The permission is READ_MEDIA_AUDIO on Android 13+ and READ_EXTERNAL_STORAGE on Android 8.0–12L.
- A LifecycleEventObserver handles foreground/background transitions. Permission requests are not repeated while the same permission dialog is being dismissed.
- MediaStore queries run on Dispatchers.IO.
- Room is the persistent metadata cache; UI observes its Flow so cached tracks can render before a refresh finishes.
- A conflated ContentObserver signal is debounced before a refresh, avoiding a full query for every rapid media-index notification.
- The observer is cancelled when Sonara leaves the foreground.
- No MANAGE_EXTERNAL_STORAGE permission is requested. Audio bytes are not copied or uploaded.

Android may stop displaying a permission dialog after repeated denials. In that case, the user must enable Music and audio access for Sonara in Android Settings.
