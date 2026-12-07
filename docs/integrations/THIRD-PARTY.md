# Third-party components and source integrations

No third-party application source code has been copied into Sonara's repository at foundation stage. The following Android dependencies are managed through Gradle's version catalog.

| Component | Current pin | Upstream | License / notes |
|---|---:|---|---|
| Jetpack Compose BOM | 2026.05.00 | https://developer.android.com/jetpack/compose/bom | AndroidX / Apache-2.0 |
| Activity Compose | 1.12.2 | https://developer.android.com/jetpack/androidx/releases/activity | AndroidX / Apache-2.0 |
| Lifecycle Compose | 2.9.4 | https://developer.android.com/jetpack/androidx/releases/lifecycle | AndroidX / Apache-2.0 |
| Navigation Compose | 2.9.8 | https://developer.android.com/jetpack/androidx/releases/navigation | AndroidX / Apache-2.0 |
| Media3 ExoPlayer + Session | 1.11.1 | https://developer.android.com/jetpack/androidx/releases/media3 | AndroidX / Apache-2.0 |
| Room | 2.8.5 | https://developer.android.com/jetpack/androidx/releases/room | AndroidX / Apache-2.0 |
| DataStore | 1.2.0 | https://developer.android.com/jetpack/androidx/releases/datastore | AndroidX / Apache-2.0 |
| OkHttp | 5.4.0 | https://github.com/square/okhttp | Apache-2.0 |
| Coil | 3.4.0 | https://github.com/coil-kt/coil | Apache-2.0 |
| Kotlin Coroutines | 1.11.0 | https://github.com/Kotlin/kotlinx.coroutines | Apache-2.0 |

## Android build compatibility

The initial dependency set was moved back to Android API 36-compatible stable versions after CI reported that the then-latest Compose 1.13, Material 3 1.5, Navigation 2.10, Coil 3.6, Core 1.19, Lifecycle 2.11, and OkHttp 5.5.1 metadata required API 37. API 37 was not available through the configured Android SDK package channel in GitHub Actions at the time of this foundation build.

Coil 3.5.0 was also found to pull Kotlin 2.4.0 metadata, which is newer than the AGP 9.1.1 built-in Kotlin 2.2 compiler can read; Sonara therefore pins Coil 3.4.0 for the initial build.

The current pin set is intentionally conservative so the first app foundation can compile on the stable API 36 platform. Dependency upgrades must be validated by CI before being adopted.

## Import checklist

Before copying or adapting any upstream code:

1. Record the canonical upstream repository and exact commit or release tag.
2. Read the complete license and any additional asset, font, or model notices.
3. Identify whether the code is copied, modified, linked as a library, or used only as a reference.
4. Preserve copyright and license headers.
5. Record local changes and update this inventory.
6. Review obligations before distributing an APK.

GPL-family components require a separate compatibility and distribution review before integration. Attribution alone does not satisfy every license obligation.

## Reviewed but not copied

The Hidara Android repository and NewPipe Extractor were inspected as architecture references. Their GPL-3.0 licensing and Hidara's private YouTube Music stream-resolution implementation are not part of this foundation. No extraction/bypass implementation has been copied into Sonara.
