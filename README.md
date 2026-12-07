# MN Sonara

<p align="center">
  <strong>A calm space for the music you love.</strong><br/>
  A lightweight, Android-native music player by MN ZONEX Dev.
</p>

<p align="center">
  <strong>Status:</strong> Local library and playback foundation · <strong>Platform:</strong> Android · <strong>Package:</strong> com.mnzonex.sonara
</p>

---

## Project vision

MN Sonara is a standalone Android music application focused on a calm listening experience, reliable playback, and a clean separation between the user interface and the underlying music services.

The first release is local-first. It works without a Sonara account or custom media-storage backend. User music remains on the device; preferences and library metadata are stored locally.

## Current local music experience

- On the first app launch, Sonara requests Android's audio permission. Android does not allow an ordinary app to display a runtime permission prompt during installation.
- Once access is granted, Sonara automatically discovers indexed audio through Android MediaStore and stores track metadata/content URIs in Room.
- The cached library appears immediately on later launches while Sonara refreshes it from MediaStore.
- Every time the app returns to the foreground, Sonara refreshes the local library automatically.
- While Sonara is in the foreground, a MediaStore ContentObserver watches for audio-library changes and coalesces rapid updates before refreshing.
- If permission is denied, the app explains why the library is unavailable and requests access again on a later foreground entry. Android may stop showing the permission dialog after repeated denials; in that case, the user must enable Music and audio access in system Settings.
- Audio files are not copied, moved, or uploaded. Sonara stores metadata and content URIs only.

## Architecture and product principles

1. **Native Android first** — Kotlin, Jetpack Compose, AndroidX Media3 and Android platform APIs.
2. **Playback reliability** — a single ExoPlayer owned by MediaSessionService.
3. **Local-first** — no mandatory account, cloud database, analytics SDK, or media-upload server.
4. **Small and efficient** — avoid duplicate playback engines, bundled codecs, and unnecessary native libraries.
5. **Replaceable integrations** — catalogue and playable-source capabilities remain separate behind interfaces.
6. **Accessible UI** — clear hierarchy, readable typography, useful empty/loading/error states, and no developer-only controls.
7. **Test each layer** — verify every feature before adding the next one.

## Technology stack

| Area | Technology | Purpose |
|---|---|---|
| Language | Kotlin | App logic |
| UI | Jetpack Compose + Material 3 | Native interface |
| Playback | AndroidX Media3 / ExoPlayer | Audio playback and system media session |
| Local database | Room | Cached music metadata, playlists and history |
| Device library | Android MediaStore + ContentObserver | Automatic discovery and change detection |
| Preferences | DataStore | Playback and app preferences |
| Networking | OkHttp | Supported network providers |
| Async work | Kotlin Coroutines + Flow | Background and reactive work |
| Artwork | Coil 3 | Artwork loading |
| Tests | JUnit, AndroidX Test, Compose UI Test | Unit and device verification |

AI inference is not part of the Android APK. Any future AI functionality belongs in a separate Windows desktop companion.

## Main package boundaries

- core/database — Room entities, DAOs and database.
- core/player — Media3 player service, session and controller.
- data/scanner — MediaStore scanner and content observer.
- data/repository — repository implementation.
- domain — app-facing models and repository contracts.
- feature — Compose screens and ViewModels.
- source/api — catalogue and playback-source contracts.

## Build and verify

Open the repository root in Android Studio with JDK 17 and Android SDK 36. The committed Gradle Wrapper is used for sync and command-line builds. On Windows:

```powershell
.\\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin :app:assembleDebug :app:assembleRelease
```

To run the instrumentation launch test on a connected physical Android phone with USB debugging enabled:

```powershell
.\\gradlew.bat :app:connectedDebugAndroidTest
```

GitHub Actions runs unit tests, lint, instrumentation-test source compilation and debug/release APK builds. It does not boot a hosted emulator. Actual installation, permission, media scanning and playback checks are performed on a physical phone. The debug APK is uploaded as a workflow artifact while it is retained.

## Signing

The application ID is com.mnzonex.sonara. Release builds use the dedicated Sonara keystore configured locally through signing.properties. Never commit the .jks file or signing passwords. The same signing identity must be used for every future update.

## Validation checklist

- First launch requests audio access.
- Granting access triggers an automatic library load without a scan button.
- Relaunching the app refreshes the cached library automatically.
- Returning from background refreshes the library.
- Adding/removing an indexed audio file while Sonara is foregrounded updates the library.
- Denying permission shows a calm explanation and no crash.
- Track selection hands the local queue to MediaSessionService.
- Background audio and system media controls are verified on physical devices before release.

---

**MN Sonara** · Built by **MN ZONEX Dev** · Sri Lanka
