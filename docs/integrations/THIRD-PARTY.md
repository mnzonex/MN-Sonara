# Third-party components and source integrations

Updated: 14 December 2026.

This inventory records direct source reuse and direct Gradle dependencies. Update it whenever the code or `gradle/libs.versions.toml` changes. Transitive dependencies retain their own upstream licenses; consult the dependency's exact pinned source/release and included notices before redistributing.

## Adapted application source

| Component | Upstream source | Sonara use | License |
|---|---|---|---|
| Hidara for Android — catalogue | https://github.com/FlinnZee/hidara-android; audited snapshot `fe91906652371a09a988582a0d86f496f0b85e19` | Adapted InnerTube client, JSON traversal, catalogue parser/models and YouTube Music API layer | GPL-3.0 |
| Hidara for Android — stream resolution | Same upstream; audited snapshot above | Heavily modified stream resolver, plus portions/patterns used by the chunked data source and Media3 routing | GPL-3.0 |
| Hidara for Android — lyrics | Same upstream; inspected snapshot `55e74a98720c69905635fa1288e85aea6a91d95b` | Adapted LRC parser, word timing, TTML parsing and provider adapters | GPL-3.0 |

Sonara package-renames and modifies the listed source. File-level headers identify the author, source snapshot, Sonara modification date and license. The app UI, local library, data model boundaries, Room database, player service, update flow and branding are maintained as Sonara code. See [Hidara–Sonara source provenance](../source-integration/HIDARA-SONARA-PARITY.md).

## Direct Gradle dependencies

| Component | Pinned version | Upstream | License / notes |
|---|---:|---|---|
| Android Gradle Plugin | 9.1.1 | https://developer.android.com/build/releases/gradle-plugin | Google terms; build tooling, not shipped app code |
| Kotlin | 2.2.10 | https://kotlinlang.org/ | Apache-2.0 |
| Kotlin Symbol Processing | 2.3.12 | https://github.com/google/ksp | Apache-2.0 |
| Jetpack Compose BOM | 2026.05.00 | https://developer.android.com/jetpack/compose/bom | AndroidX / Apache-2.0 |
| Activity Compose | 1.12.2 | https://developer.android.com/jetpack/androidx/releases/activity | AndroidX / Apache-2.0 |
| Lifecycle Compose | 2.9.4 | https://developer.android.com/jetpack/androidx/releases/lifecycle | AndroidX / Apache-2.0 |
| Media3 ExoPlayer / Session / OkHttp DataSource / Database | 1.11.1 | https://developer.android.com/jetpack/androidx/releases/media3 | AndroidX / Apache-2.0 |
| WorkManager KTX | 2.12.0 | https://developer.android.com/jetpack/androidx/releases/work | AndroidX / Apache-2.0 |
| NewPipe Extractor | v0.27.1 | https://github.com/TeamNewPipe/NewPipeExtractor | GPL-3.0 at the pinned upstream version |
| Room | 2.8.5 | https://developer.android.com/jetpack/androidx/releases/room | AndroidX / Apache-2.0 |
| OkHttp | 4.12.0 | https://github.com/square/okhttp | Apache-2.0 |
| Kotlin Serialization | 1.9.0 | https://github.com/Kotlin/kotlinx.serialization | Apache-2.0 |
| Kotlin Coroutines | 1.11.0 | https://github.com/Kotlin/kotlinx.coroutines | Apache-2.0 |
| Coil Compose | 2.7.0 | https://github.com/coil-kt/coil | Apache-2.0 |
| JUnit | 4.13.2 | https://github.com/junit-team/junit4 | EPL-1.0 |
| AndroidX Test JUnit | 1.3.0 | https://developer.android.com/training/testing | AndroidX / Apache-2.0 |
| AndroidX Test Espresso | 3.7.0 | https://developer.android.com/training/testing/espresso | AndroidX / Apache-2.0 |
| AndroidX Test Rules | 1.7.0 | https://developer.android.com/training/testing | AndroidX / Apache-2.0 |

## Assets

| Asset set | Upstream | Location | License |
|---|---|---|---|
| Selected Phosphor icons | https://github.com/phosphor-icons/react | `app/src/main/res/drawable/ph_*.xml` | MIT; resource comments preserve attribution |

## Source import and release checklist

1. Record the canonical upstream project and exact source commit/tag.
2. Read the complete upstream license and any asset/font/model notices.
3. Classify the use: copied source, modified source, library dependency or reference-only research.
4. Keep original copyright and license notices; add a Sonara modification notice where source is adapted.
5. Update `THIRD_PARTY_NOTICES.md` and the README credits.
6. Verify the matching corresponding source and all required notices are available for every distributed APK.
7. Never add an upstream logo, trademark or asset unless the relevant terms permit it.

## External stream extraction and service limitations

NewPipe Extractor is a library dependency. Sonara supplies its own Downloader adapter, combines extraction with fallback InnerTube player clients, checks candidate byte ranges and routes the result through Sonara's Media3 data source and bounded cache. This does not make YouTube's private endpoints official or stable.

The YouTube Music integration is unofficial and carries service compatibility and terms risk. The current app retains persistent offline downloads of online tracks. This implementation does not grant rights to copy or store service content; users and redistributors should review the [YouTube Terms](https://www.youtube.com/t/terms) and applicable rightsholder requirements. Do not claim YouTube endorsement or official API status.

## License of the combined application

The combined MN Sonara source is distributed under **GPL-3.0-only**. The GPLv3 license text is kept in the repository's root `LICENSE`. The MIT-licensed icon assets retain their own notices; they do not change the license obligations of the combined application.
