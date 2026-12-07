# MN Sonara

<p align="center">
  <strong>A calm space for the music you love.</strong><br/>
  A lightweight, Android-native music player by MN ZONEX Dev.
</p>

<p align="center">
  <strong>Status:</strong> Foundation in progress · <strong>Platform:</strong> Android · <strong>Package:</strong> `com.mnzonex.sonara`
</p>

---

## Contents

- [Project vision](#project-vision)
- [Product principles](#product-principles)
- [Planned features](#planned-features)
- [Architecture](#architecture)
- [Repository layout](#repository-layout)
- [Technology stack](#technology-stack)
- [Playback design](#playback-design)
- [Music source integrations](#music-source-integrations)
- [Local data and privacy](#local-data-and-privacy)
- [Performance and app size](#performance-and-app-size)
- [Build and development](#build-and-development)
- [Signing and releases](#signing-and-releases)
- [Testing strategy](#testing-strategy)
- [Open-source notices](#open-source-notices)
- [Roadmap](#roadmap)

## Project vision

MN Sonara is a standalone Android music application focused on a calm listening experience, reliable playback, and a clean separation between the user interface and the underlying music services.

The first release is being built as a local-first Android application. It should remain useful without requiring a Sonara account or a custom media-storage backend. Music files selected by the user stay on the device; app preferences, queues, and library metadata are stored locally.

Sonara is developed under the MN ZONEX Dev identity.

## Product principles

1. **Native Android first** — Kotlin, Jetpack Compose, and Android platform media APIs.
2. **Playback reliability** — background playback, persistent queues, notification controls, and proper audio focus.
3. **Local-first** — no mandatory account, cloud database, analytics SDK, or media-upload server.
4. **Small and efficient** — avoid unnecessary native engines, bundled codecs, large assets, and duplicate libraries.
5. **Replaceable integrations** — catalogue providers and playback sources sit behind interfaces so a provider can be replaced without rewriting screens or playback state.
6. **Accessible and calm UI** — simple hierarchy, readable typography, sensible touch targets, and restrained motion.
7. **Test each layer** — build and verify each feature before adding the next one.

## Planned features

Feature status is tracked here. A checked item means it has been implemented and tested, not merely designed.

| Feature | Status |
|---|---|
| Android-native project foundation | In progress |
| Minimal Compose home and navigation | Planned |
| On-device audio library scan | Planned |
| Search and browse provider interface | Planned |
| Media3 playback session and local queue handoff | Implemented — first pass; device validation pending |
| Background playback service foundation | Implemented — notification/device checks pending |
| Media notification, lock-screen and headset controls | Planned |
| Queue, repeat, shuffle and persistence | Planned |
| Artwork loading and bounded image cache | Planned |
| Local favourites, playlists and history | Planned |
| Lyrics provider interface | Planned |
| Audio effects using supported Android APIs | Planned |
| Import/share links from supported sources | Planned |
| Signed release APK and update verification | Planned |

The roadmap is deliberately incremental. A feature is not marked complete until its main path, failure states, and regression tests have been checked.

## Architecture

Sonara uses a single Android application module initially, organized into clear package boundaries. This keeps the first APK and Gradle setup simple while preserving the option to extract stable components into Gradle modules later.

### Dependency direction

```text
Compose UI / Features
        |
        v
 ViewModels / UI State
        |
        v
     Domain
        |
        v
 Data + Provider Adapters
        |
        +------ Room / DataStore
        |
        +------ Media3 Player
        |
        +------ Supported network providers
```

Rules:

- UI code must not call HTTP endpoints or database DAOs directly.
- Feature screens consume immutable UI state and send user actions to ViewModels.
- Domain models must not depend on Android UI classes.
- Provider-specific models are mapped into Sonara domain models at the data boundary.
- Playback is controlled through one player/session owner; screens observe state rather than creating players.
- Long-running work uses coroutines and the appropriate Android lifecycle component.
- Secrets, cookies, access tokens, or signing credentials must never be committed to the repository.

### Main packages

- `core/common` — shared result types, dispatchers, and small cross-feature utilities.
- `core/designsystem` — theme, typography, reusable UI primitives, and icons.
- `core/database` — Room database, entities, DAOs, and migrations.
- `core/datastore` — user preferences and playback settings.
- `core/network` — shared OkHttp configuration and network policies.
- `core/player` — Media3 player ownership, media session, playback service, and queue state.
- `domain` — app-facing models, repository contracts, and use cases.
- `data` — repository implementations and mapping code.
- `source/api` — provider interfaces and capability models.
- `feature` — Compose screens and ViewModels grouped by feature.
- `navigation` — app navigation graph and route definitions.
- `di` — lightweight dependency wiring. A DI framework is not required for the first version.

## Repository layout

```text
MN-Sonara/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/mnzonex/sonara/
│       │   │   ├── MainActivity.kt
│       │   │   ├── SonaraApplication.kt
│       │   │   ├── navigation/
│       │   │   ├── di/
│       │   │   ├── core/
│       │   │   │   ├── common/
│       │   │   │   ├── designsystem/theme/
│       │   │   │   ├── database/
│       │   │   │   ├── datastore/
│       │   │   │   ├── network/
│       │   │   │   └── player/
│       │   │   ├── domain/
│       │   │   │   ├── model/
│       │   │   │   ├── repository/
│       │   │   │   └── usecase/
│       │   │   ├── data/
│       │   │   │   ├── repository/
│       │   │   │   └── mapper/
│       │   │   ├── source/api/
│       │   │   └── feature/
│       │   │       ├── home/
│       │   │       ├── search/
│       │   │       ├── library/
│       │   │       ├── player/
│       │   │       └── settings/
│       │   ├── res/
│       │   └── assets/
│       ├── test/
│       └── androidTest/
├── docs/
│   ├── architecture/
│   ├── decisions/
│   ├── integrations/
│   ├── testing/
│   └── release/
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/gradle-wrapper.properties
├── .github/
│   └── workflows/
├── .gitignore
├── build.gradle.kts
├── gradle.properties
├── settings.gradle.kts
├── signing.properties.example
└── README.md
```

The checked-in tree may contain fewer implementation files while the foundation is being built. Empty directories are represented with `.gitkeep` files and are not a sign that a feature is complete.

## Technology stack

| Area | Selected technology | Purpose |
|---|---|---|
| Language | Kotlin | Main application code |
| UI | Jetpack Compose + Material 3 | Native UI |
| Playback | AndroidX Media3 / ExoPlayer | Audio playback and media session |
| Local database | Room | Library metadata, playlists, history and queue persistence |
| Preferences | DataStore | Small user and playback settings |
| Networking | OkHttp | Shared HTTP client for supported providers |
| Async work | Kotlin Coroutines + Flow | Background and reactive work |
| Images | Coil 3 | Artwork loading with bounded memory/disk caching |
| Build | Gradle Kotlin DSL + version catalog | Reproducible dependency management |
| Tests | JUnit, AndroidX Test, Compose UI Test | Unit and device/UI verification |

The app will not bundle FFmpeg or a second media engine in the initial version. Android's built-in media stack and Media3 are the default playback path. Any future native dependency must justify its APK-size, ABI, RAM, and maintenance cost.

AI models and AI inference are not part of the Android APK. Any future AI functionality belongs in a separate Windows desktop companion project.

## Playback design

The playback layer is a single source of truth.

- A Media3 `ExoPlayer` instance is owned by the playback service layer, not by a Compose screen.
- A `MediaSessionService` exposes playback to Android system controls.
- The UI connects through a controller and observes playback state.
- Queue changes are represented in app state and persisted when appropriate.
- Audio focus, noisy-output events, headset/Bluetooth actions, and service lifecycle are handled centrally.
- Player resources are released with the service lifecycle.
- Artwork and metadata failures must not stop audio playback.
- Playback errors must be translated into user-readable states and logged without collecting personal media data.

## Music source integrations

Provider integrations are isolated behind interfaces in `source/api`. A provider can expose catalogue search, artist/album/playlist information, artwork, lyrics, or playable media only for capabilities it is permitted and technically able to provide.

Important integration rules:

- Do not assume a catalogue result is itself a playable audio source.
- Keep metadata lookup and audio playback resolution as separate capabilities.
- Respect the source's terms, access controls, subscription requirements, and regional restrictions.
- Do not implement private-token impersonation, cookie extraction, proxy/tunnel workarounds, or bypasses of ad, Premium, background-playback, or download restrictions.
- Where a source does not permit in-app playback, use its official app or supported hand-off flow.
- Before importing code from another project, record its exact upstream URL, commit/tag, license, modifications, and required notices in `docs/integrations/`.

No third-party extractor implementation is included in this initial foundation. Integration decisions will be made source-by-source after technical and license review.

## Local data and privacy

- No mandatory Sonara account.
- No custom media upload or music storage backend.
- Local library scan and playback data remain on-device.
- Ask only for Android permissions required for a user-visible feature.
- Do not request broad storage access when Android's MediaStore or Storage Access Framework is sufficient.
- Network requests should be limited to features the user invokes.
- Do not add analytics or crash-reporting SDKs by default.
- Never log private URLs, authentication headers, cookies, tokens, or full local file paths.

## Performance and app size

The initial engineering goal is to keep the release APK lean, with an aspirational target below 30 MB where the selected dependencies and ABI packaging allow it. This is a target, not a measured guarantee.

Performance priorities:

- Use platform codecs through Media3 instead of bundling duplicate codec stacks.
- Avoid loading full-resolution artwork into lists.
- Bound image memory and disk caches.
- Paginate provider search and library queries.
- Keep database work off the main thread.
- Avoid unnecessary background polling and wake locks.
- Test both 32-bit and 64-bit devices where the dependency set supports them.
- Profile on a lower-end physical Android phone as well as an emulator.

Any APK-size claim must be measured from a release build and reported with its ABI and build configuration.

## Local music engine

The first local-library implementation reads indexed audio from Android MediaStore after the user grants the Android audio permission. Track metadata and content URIs are cached in Room; audio files are not copied or uploaded. The UI sends a local playback queue to the ExoPlayer instance owned by `SonaraPlaybackService`. The scanner currently runs on demand when the user taps **Scan device**. See [the local music engine test checklist](docs/testing/LOCAL-MUSIC-ENGINE.md).

## Build and development

### Requirements

- Android Studio with a JDK 17-compatible toolchain.
- Android SDK and platform tools matching the versions in the Gradle configuration.
- Internet access for the first Gradle dependency sync.

### Open the project

1. Clone the repository.
2. Open the repository root in Android Studio.
3. Allow Gradle to sync.
4. Run the `app` configuration on an emulator or physical Android device.

### Prepare the Gradle Wrapper

The repository pins Gradle 9.3.1 in `gradle/wrapper/gradle-wrapper.properties`. The wrapper scripts and wrapper JAR must be generated once with a local Gradle installation, then committed:

```powershell
.\\scripts\\setup-gradle-wrapper.ps1
```

This creates `gradlew`, `gradlew.bat`, and `gradle/wrapper/gradle-wrapper.jar`. Keep the generated wrapper files in Git so every developer and release build uses the same Gradle version.

### Command-line build

After the wrapper files have been generated and committed:

```powershell
# Windows
.\gradlew.bat test
.\gradlew.bat :app:assembleDebug
```

```bash
# macOS / Linux
./gradlew test
./gradlew :app:assembleDebug
```

The debug APK is normally generated under `app/build/outputs/apk/debug/`.

## Signing and releases

The Android application ID is:

```text
com.mnzonex.sonara
```

Release builds must be signed with a dedicated Sonara upload/release keystore. The private `.jks` file and passwords are kept outside Git and outside the app source code.

Local signing configuration:

1. Create the keystore once and keep at least two secure backups.
2. Copy `signing.properties.example` to `signing.properties`.
3. Fill in the local keystore path, alias, and passwords.
4. Keep `signing.properties` and all keystore files out of Git.
5. Configure the release build to read the local properties only when present.
6. Verify the resulting APK signature before distribution.

The same signing identity must be used for every update to an installed Sonara app. Losing the key can prevent normal in-place updates. Never paste the keystore or passwords into chat, issues, commits, or workflow logs.

The first public release workflow will be added only after local debug and release builds, signing verification, and smoke tests pass.

## Testing strategy

Testing is feature-by-feature rather than a single final build.

| Layer | What to verify |
|---|---|
| Domain | Model invariants, queue rules, use-case behavior |
| Data | Mapping, repository behavior, error handling |
| Database | DAO behavior and migration tests |
| Player | State transitions, queue operations, audio focus and recovery |
| UI | Navigation, loading/empty/error states, accessibility semantics |
| Device | Background playback, notification controls, Bluetooth/headset actions, process recreation |
| Release | APK size, manifest permissions, signature verification, install/update behavior |

A feature is ready only when tests cover its normal path and relevant failure paths.

## Open-source notices

Third-party dependencies and copied source code are not interchangeable:

- A Maven dependency must be tracked with its artifact coordinates and license.
- Copied source code must retain its required copyright and license notices.
- Modified upstream code must be documented with the upstream revision and local changes.
- GPL-family code may impose source-distribution and license obligations on a combined derivative application. Review those obligations before integrating or distributing it.
- Do not remove license headers or upstream attribution.

The dependency inventory and per-integration decisions belong in `docs/integrations/THIRD-PARTY.md`.

## Roadmap

1. Establish a reproducible Android project foundation.
2. Build and install the first minimal Compose shell.
3. Add local audio discovery and a local-only playback path.
4. Add Media3 background playback and persistent queue behavior.
5. Add library, favourites, playlists, and search UI.
6. Evaluate external catalogue/source integrations individually.
7. Add lyrics, audio effects, and optional import/share workflows.
8. Profile, test, sign, and prepare the first sideloadable release.

---

**MN Sonara** · Built by **MN ZONEX Dev** · Sri Lanka
