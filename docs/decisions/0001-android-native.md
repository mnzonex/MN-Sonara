# ADR 0001: Native Android application foundation

- Status: Accepted
- Date: 2026-12-07

## Context

Sonara is a standalone Android music application. It must remain efficient on modest Android devices, have reliable system-integrated playback, and keep its UI independent from music-source implementations.

## Decision

Use Kotlin and Jetpack Compose for the application UI and architecture. Use AndroidX Media3/ExoPlayer for playback and MediaSessionService for background/system media integration. Use Room for structured local data, DataStore for preferences, OkHttp for supported network providers, and Kotlin Coroutines/Flow for asynchronous work.

The first version remains a single Android Gradle module with package-level boundaries. AI inference is excluded from the Android APK.

## Consequences

- Native Android permissions and media lifecycle APIs are available directly.
- A single player owner can coordinate the UI, notification, lock screen, and Bluetooth controls.
- The initial Gradle setup is simpler than a large multi-module build.
- Provider implementations can be added behind stable interfaces and extracted later if useful.
- APK size and memory usage must be measured on release builds and physical devices.
