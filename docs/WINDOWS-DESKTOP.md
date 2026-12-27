# MN Sonara Windows desktop

Status: Windows x64 desktop release, source version 0.2.1.

## Architecture

The desktop app is a separate Compose Multiplatform JVM application in the desktop module. It shares the platform-neutral Kotlin track model, YouTube Music catalogue/source client, stream resolver and lyrics parsing/provider modules with Android. The Android app keeps its own Jetpack Compose UI, Media3 player service, Room database, MediaStore scanner and Android lifecycle integrations.

This is a native Windows desktop application, not an Android APK running inside an emulator.

## Desktop features

- Wide desktop navigation with Home discovery, song search, local Library, Favorites, Playlists, Downloads and Settings.
- User-selected local music folders, recursive scan and metadata reading with jaudiotagger.
- Shared YouTube Music catalogue discovery and stream resolution.
- Online playback, local-file playback, queue progression and transport/seek/volume controls.
- Existing online-source offline-download workflow; files are stored under %USERPROFILE%\Music\MN Sonara\Downloads.
- Local favourites, playlists, recently played list and mixer preferences stored in Windows user preferences.
- Shared lyrics providers and LRC parsing, with synchronized lines when provider timing is available.
- Desktop mixer controls: Original/Warm/Vocal/Bass/Bright EQ presets, Bass Boost, Volume Lift and optional VLC spatializer filter.

Android-only features such as MediaSession notifications/lock-screen control, MediaStore permissions, Android Room migrations and hardware-specific Android audio effects do not carry over to Windows.

## Windows support

- Supported target: Windows 10 x64 and Windows 11 x64.
- This installer contains x64 binaries. It is not a 32-bit or ARM64 package.
- Windows 7/8 and Windows on ARM are not supported or claimed as tested.
- The app bundles its own Java 21 runtime, so end users do not need to install Java separately.
- The installer is configured for per-user installation. A normal install should not require administrator privileges.
- The app bundles its required VLC audio runtime subset. Users do not need to install VLC separately.

## Audio runtime and package-size optimization

Windows playback uses vlcj with the official VideoLAN libVLC 3.0.24 runtime. The script at scripts/windows/stage-vlc-runtime.ps1 first verifies the upstream Windows x64 archive against its pinned SHA-256 digest, then stages only the selected audio runtime files.

The staged subset retains the libVLC core, local and HTTP/HTTPS access, supported audio codecs/demuxers, Windows audio output, equalizer, spatializer, HRTF data and required helper plugins. Unused GUI, video rendering/filters, subtitle rendering, visualisation, broadcast/casting/server and unrelated capture/disc/network modules are excluded. This reduced the staged VLC payload from about 188 MiB to about 51 MiB on the verified archive; the locally built installer measured about 92.3 MiB.

The VLC COPYING/AUTHORS/THANKS files and the repository's third-party notices and relevant licence texts are included in the packaged common license resources. Component licences can differ between libVLC and individual plugins; review the bundled notices before redistributing.

## Update mechanism

The Windows updater reads:

https://api.github.com/repos/mnzonex/MN-Sonara/releases/latest

It accepts only the exact MN-Sonara-Windows-x64.exe asset on the expected GitHub release download path, requires a valid GitHub SHA-256 digest and plausible file size, then verifies the downloaded file's size, MZ executable header and SHA-256 digest. The user must choose Download and then Install. The app does not silently replace its own running executable.

Every later stable release must keep these asset names stable:

- Android: MN-Sonara-Android.apk
- Windows: MN-Sonara-Windows-x64.exe

Both files belong to the same aligned combined release. Do not publish a Windows-only stable release while Android is still on a lower version.

## Build and test locally

Requirements:

- JDK 21 for the desktop JVM target.
- Git and the checked-in Gradle Wrapper.
- Windows x64 for native EXE packaging.
- WiX Toolset 3.14.1 for the Compose/JPackage EXE installer target.

~~~powershell
.\gradlew.bat :desktop:test
.\gradlew.bat :desktop:compileKotlin
~~~

To test the bundled audio runtime, set SONARA_VLC_PATH to desktop/resources/windows-x64/vlc and run :desktop:test. VlcRuntimeIntegrationTest uses vlcj/libVLC to decode a generated PCM WAV file. This validates native loading and local audio decoding, but does not replace a physical speaker/headphone test, online streaming test or clean-machine compatibility test.

The CI/release workflows download the pinned VLC archive and run the same staging script used for local builds. Generated files under desktop/resources/ are intentionally ignored by Git; only the reproducible staging script and notices are committed.

## Signing and verification limits

The Windows installer is not signed with a publicly trusted Authenticode certificate. Windows SmartScreen may display an unknown-publisher warning. The app's updater SHA-256 validation is separate from Windows publisher signing.

The local build and installation smoke test are performed on a Windows 11 x64 device. This alone does not claim a physical test on every Windows 10/11 build or hardware configuration. CI verifies the Windows build and tests; further real-device playback/streaming coverage should be recorded separately.
