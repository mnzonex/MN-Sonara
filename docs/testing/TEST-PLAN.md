# Test plan

## Required gates

### Project foundation
- Gradle sync completes.
- Debug APK builds.
- App installs and launches on an emulator.
- App installs and launches on a physical Android device.

### Local media
- Permission granted, denied, and permanently denied paths.
- Empty library and large library behavior.
- Unsupported and inaccessible files.
- Missing or malformed metadata and artwork.

### Playback
- Play, pause, seek, next, and previous.
- Queue reorder, repeat, and shuffle.
- Audio focus loss and regain.
- Headphones unplugged.
- Bluetooth/media-button controls.
- Notification and lock-screen controls.
- Process recreation and service restart.
- Expired or unavailable remote media.

### Release
- Minified release build.
- APK size recorded by ABI.
- Signature verified with apksigner.
- Install over previous signed release.
- Keystore absent from repository and build logs.
