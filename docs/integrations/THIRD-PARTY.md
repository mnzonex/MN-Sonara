# Third-party components and source integrations

This inventory reflects the dependencies and adapted source actually present in the repository. Keep it in sync with `gradle/libs.versions.toml`.

## Adapted application source

| Component | Source | Use in Sonara | License / notes |
|---|---|---|---|
| Hidara for Android | https://github.com/FlinnZee/hidara-android | Adapted YouTube Music InnerTube client, JSON helpers, catalogue parsing/models and stream resolver logic | GPL-3.0; see `LICENSE`, `THIRD_PARTY_NOTICES.md` and `docs/source-integration/YOUTUBE-MUSIC.md` |

Sonara adapts the YouTube Music catalogue and stream-resolution parts of Hidara. Its application UI, local library, account/cloud sync, update system, branding and playback service are not included. Sonara keeps its own Media3 MediaSessionService and local playback controller.

## Gradle dependencies

| Component | Current pin | Upstream | License / notes |
|---|---:|---|---|
| Jetpack Compose BOM | 2026.05.00 | https://developer.android.com/jetpack/compose/bom | AndroidX / Apache-2.0 |
| Activity Compose | 1.12.2 | https://developer.android.com/jetpack/androidx/releases/activity | AndroidX / Apache-2.0 |
| Lifecycle Compose | 2.9.4 | https://developer.android.com/jetpack/androidx/releases/lifecycle | AndroidX / Apache-2.0 |
| Media3 ExoPlayer + Session + OkHttp DataSource + Database | 1.11.1 | https://developer.android.com/jetpack/androidx/releases/media3 | AndroidX / Apache-2.0 |
| NewPipe Extractor | v0.27.1 | https://github.com/TeamNewPipe/NewPipeExtractor | GPL-3.0-or-later |
| Room | 2.8.5 | https://developer.android.com/jetpack/androidx/releases/room | AndroidX / Apache-2.0 |
| OkHttp | 4.12.0 | https://github.com/square/okhttp | Apache-2.0 |
| Kotlin Serialization | 1.9.0 | https://github.com/Kotlin/kotlinx.serialization | Apache-2.0 |
| Coil Compose | 2.7.0 | https://github.com/coil-kt/coil | Apache-2.0 |
| Kotlin Coroutines | 1.11.0 | https://github.com/Kotlin/kotlinx.coroutines | Apache-2.0 |
| AndroidX Test + JUnit | Version catalog | https://developer.android.com/training/testing | Apache-2.0 / EPL-1.0 for JUnit |

## Android build compatibility

The project currently compiles against Android SDK 36 and Kotlin 2.2.10. OkHttp 4.12.0 and Kotlin Serialization 1.9.0 are pinned to versions compatible with this toolchain. Dependency upgrades must be validated by unit tests, Android lint, debug/release builds and connected-device tests before adoption.

## Source import checklist

Before copying or adapting upstream code:
1. Record the canonical upstream repository and exact commit or release tag.
2. Read the complete license and any additional asset, font or model notices.
3. Identify whether the code is copied, modified, linked as a library or used only as a reference.
4. Preserve copyright and license notices.
5. Record local changes and update this inventory.
6. Review source and binary distribution obligations before publishing.

## External stream extraction

NewPipe Extractor is used as a dependency, not copied wholesale into the source tree. Sonara provides its own Downloader implementation, combines NewPipe extraction with fallback InnerTube player clients, and routes the resolved URL through Sonara's Media3 data source and bounded cache. This does not make YouTube's private endpoints stable or official.

The combined Sonara application is distributed under GPL-3.0-only because it includes modified GPL-3.0 source. The corresponding source and license are kept in this repository. Review the license requirements before distributing APKs or other binaries.
