# MN Sonara Windows desktop

Status: Combined release target 0.3.16 (Android versionName 0.3.16, versionCode 19; Windows desktop package version 0.3.16).

## Architecture

The desktop app is a separate Compose Multiplatform JVM application in the desktop module. It shares the platform-neutral Kotlin track model, YouTube Music catalogue/source client, stream resolver and lyrics parsing/provider modules with Android. The Android app keeps its own Jetpack Compose UI, Media3 player service, Room database, MediaStore scanner and Android lifecycle integrations.

This is a native Windows desktop application, not an Android APK running inside an emulator.

## Desktop features

- Wide desktop navigation with Home discovery, song search, local Library, Favorites, Playlists, Downloads and Settings.
- User-selected local music folders, recursive scan and metadata reading with jaudiotagger.
- Shared YouTube Music catalogue discovery and stream resolution.
- Online playback, local-file playback, queue progression and transport/seek/volume controls.
- Offline downloads save matching song artwork and lyrics sidecars where lyrics are available; files are stored under %USERPROFILE%\Music\MN Sonara\Downloads.
- Downloaded YouTube Music tracks are preferred for playback when available, including offline launch; failed stream switches stop the previous track and offer retry.
- Local favourites, playlists, recently played list and mixer preferences stored in Windows user preferences.
- Shared lyrics providers and LRC parsing, with synchronized lines when provider timing is available.
- Desktop quick mixer: Master Output and Tone & Enhancement in the player side panel; Advanced Mixer expands into the main workspace beside the persistent player.
- Advanced mixer controls: Original/Warm/Vocal/Bass/Bright EQ presets, Bass Boost, Volume Lift, output monitor and optional VLC spatializer filter.
- Playlist detail: upper-left Back control, playlist-aware Play/Pause and functional Repeat off/one/all modes.
- Optional always-on-top mini player opens at the top-centre when enabled and can be moved with the mouse using its drag strip.
- Smooth, continuous gradient seek line with a draggable thumb and animated progress interpolation.
- A single smooth audio-level trace driven by the Windows default output endpoint's live peak meter. It reads a scalar OS level only; it does not record audio or create a second VLC decoder.
- Close-to-tray keeps the notification-area icon and opens the floating mini-player as a utility window without a separate taskbar button; hidden main UI is released while playback continues.
- The mini-player close icon is included in the packaged desktop resources.
- Discovery and search pages load continuation pages near the end of the list; the Home feed adds a Best mix for you shelf from remote listening history.
- Lazy horizontal discovery shelves and a 32 MiB LRU artwork cache; downloaded artwork is capped at 8 MiB and resized to a maximum 384 px edge before caching.
- Live Search tab suggestions show matching songs and query completions while typing; full song results load only after Enter/Search or selecting a query suggestion.
- Search results continue loading near the end of the list and retain a retry path when a continuation request fails.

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

It accepts only the exact MN-Sonara-Windows-x64.exe asset on the expected GitHub release download path, requires a valid GitHub SHA-256 digest and plausible file size, then verifies the downloaded file's size, MZ executable header and SHA-256 digest. A newer release is downloaded and verified automatically. Settings shows the download progress bar and percentage. When a verified installer is ready, closing the main window exits directly and starts the WiX Burn installer if nothing is playing; during playback, use Exit MN Sonara from the tray menu. The updater starts the installer with the quiet and no-restart switches and never installs over the running process. Settings also keeps manual check controls. To verify completion, reopen the app and confirm the installed version. Successful stable-release responses alone update the separate lastSuccessfulCheckEpochMs cache; HTTP/network/invalid-response failures are never cached, and older lastCheckEpochMs failure timestamps are ignored.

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

The local 0.3.14 installation smoke test is performed on a Windows 11 x64 device. An isolated cold launch showed the main window in 4.94 seconds (Responding=True; about 330 MiB working set). Closing that window opened the mini-player as a visible WS_EX_TOOLWINDOW without WS_EX_APPWINDOW, so it does not create a separate taskbar app button. This does not claim real speaker/headphone playback, online YouTube stream or lyrics-provider testing, or physical tests on every Windows 10/11 build and hardware configuration.
