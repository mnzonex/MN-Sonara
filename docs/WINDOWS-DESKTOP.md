# MN Sonara Windows desktop

Status: pre-release implementation, source version 0.2.0.

## Why the desktop target shares Android source

The desktop app is a separate Compose Multiplatform JVM application in `desktop/`. It shares the platform-neutral Kotlin track model, YouTube Music catalogue/source client, stream resolver and lyrics parsing/provider modules with Android. The Android app keeps its own Jetpack Compose UI, Media3 player service, Room database, MediaStore scanner and Android lifecycle integrations.

This is not an Android APK running inside an emulator. The Windows build uses native JVM/Compose UI and a Windows audio engine.

## Desktop features

- Wide desktop navigation with Home discovery, song search, local Library, Favorites, Playlists, Downloads and Settings.
- User-selected local music folders, recursive scan and metadata reading with jaudiotagger.
- Shared YouTube Music catalogue discovery and stream resolution.
- Online playback, local-file playback, queue progression and transport/seek/volume controls.
- Existing YouTube Music offline-download resolver and download workflow; files are stored under `%USERPROFILE%\Music\MN Sonara\Downloads`.
- Local favourites, playlists, recently played list and mixer preferences stored in Windows user preferences.
- Shared lyrics providers and LRC parsing, with synchronized lines when provider timing is available.
- Desktop mixer controls: Original/Warm/Vocal/Bass/Bright EQ presets, Bass Boost, Volume Lift and optional VLC spatializer filter. The spatializer setting applies to tracks started after it is changed.

Android-only features such as MediaSession notifications/lock-screen control, MediaStore permissions, Android Room migrations and hardware-specific Android audio effects do not carry over to Windows.

## Audio runtime

Windows playback uses vlcj with the official VideoLAN libVLC runtime. The installer workflow downloads the VideoLAN VLC 3.0.24 Windows x64 archive, verifies its pinned SHA-256 checksum, and includes the unmodified runtime under the application resources directory. Users should not need to install VLC separately when using the CI package.

The runtime is third-party software; see `THIRD_PARTY_NOTICES.md` and the license files shipped under the packaged common licenses directory. The workflow also retains the full VLC runtime directory (including its upstream COPYING/LICENSE files) rather than extracting only the DLLs.

## Update mechanism

The Windows updater reads:

`https://api.github.com/repos/mnzonex/MN-Sonara/releases/latest`

It accepts only the exact `MN-Sonara-Windows-x64.exe` asset on the expected GitHub release download path, requires a valid GitHub SHA-256 digest and plausible file size, then verifies the downloaded file's size, MZ executable header and SHA-256 digest. The user must choose Download and then Install. The app does not silently replace its own running executable.

Every later stable release must keep these asset names stable:

- Android: `MN-Sonara-Android.apk`
- Windows: `MN-Sonara-Windows-x64.exe`

Do not publish a Windows-only stable release while Android is still on a lower version. The first combined stable release is planned for Android `0.2.0` / versionCode `12` and desktop `0.2.0`, on a single `v0.2.0` GitHub Release with both files attached.

## Local compile and tests

Requirements:

- JDK 21 for the desktop JVM target.
- Git and the checked-in Gradle Wrapper.
- Windows x64 for native EXE packaging.
- WiX Toolset 3.14.1 for the Compose/JPackage EXE installer target.

Run from the repository root:

```powershell
.\gradlew.bat :desktop:test
.\gradlew.bat :desktop:compileKotlin
```

For a local runtime test, install VLC x64 or place an unmodified VLC runtime containing `libvlc.dll` and the `plugins` directory at `desktop/resources/windows-x64/vlc`. The application also searches common Program Files VLC locations.

The release packaging build is performed by `.github/workflows/desktop-windows.yml`. It downloads and verifies the VLC runtime, stages the notices and license text, runs the desktop tests and creates `MN-Sonara-Windows-x64.exe` as a GitHub Actions artifact.

## Signing and verification limits

The current desktop workflow creates an unsigned EXE installer. No trusted Windows Authenticode certificate is configured. Do not claim that the preview EXE is SmartScreen-trusted or publisher-verified. Compose updater integrity checks (GitHub asset SHA-256) are separate from Windows Authenticode publisher signing.

Before making a public stable desktop release, test the EXE on a clean Windows machine, verify the VLC runtime loads from the packaged resource path, run local/online playback and download smoke tests, and secure a trusted code-signing route.
