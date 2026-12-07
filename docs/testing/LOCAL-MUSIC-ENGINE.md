# Local Music Engine — first verification pass

This milestone adds a local-only MediaStore scanner, a Room metadata snapshot, and queue handoff to the existing MediaSessionService.

## Automated checks

- `:app:testDebugUnitTest` verifies the MediaStore-entity to domain-model mapping.
- `:app:assembleDebug` verifies Android source, Compose, Room/KSP, and Media3 integration through GitHub Actions.

## Manual device checks

Run these on an Android 8.0+ device. Prefer a lower-end physical device for the first pass.

1. Install the debug APK and open Sonara.
2. Tap **Scan device**. On Android 13+, grant **Music and audio** access. On Android 8.0–12L, grant the legacy media read permission requested by Android.
3. Confirm that audio tracks appear with title, artist, album (when available), and duration.
4. Tap a track and verify that playback starts.
5. Start a track, leave Sonara, lock the screen, and verify that playback continues.
6. Use the Android media notification and a connected headset/Bluetooth control to pause or resume and skip.
7. Add or remove an audio file on the device, scan again, and verify that the Room snapshot matches the current MediaStore result.
8. Deny the permission and verify that Sonara explains why scanning is unavailable instead of crashing.
9. Test a device with no indexed music and verify the empty-library state.

## Scope and known limits

- The scanner reads user-visible audio rows from MediaStore and does not request `MANAGE_EXTERNAL_STORAGE`.
- Files are not copied or uploaded. Sonara stores metadata and content URIs locally.
- The library currently refreshes when the user taps **Scan device**; a background observer and incremental scan are not part of this milestone.
- Selecting a track sends the current local library as a playback queue to the existing MediaSessionService.
- Queue restoration after process death, playback progress persistence, favourites, playlists, and advanced player UI remain future work.
- MediaStore may not index every file format or folder immediately. An empty scan does not prove there are no audio files anywhere on the device.
