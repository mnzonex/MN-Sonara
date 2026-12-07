# Sonara architecture overview

## Current shape

Sonara begins as one Android application module. Packages are separated by responsibility so code can be extracted into Gradle modules later without coupling features to providers or Android framework details.

## Layer boundaries

- **Feature/UI:** Compose screens, UI state, and user interactions.
- **Domain:** app-owned models, repository contracts, and use cases.
- **Data:** repository implementations, local data mapping, and provider orchestration.
- **Core:** reusable infrastructure such as database, preferences, networking, and playback.
- **Source API:** capability-first contracts for catalogue, artwork, lyrics, and playable audio.

## Important invariants

1. Compose screens do not own ExoPlayer instances.
2. Only the playback layer owns the player and MediaSession.
3. A catalogue result does not imply playable audio.
4. No provider implementation may bypass access controls or subscription restrictions.
5. Network and database operations never run on the main thread.
6. No credentials or signing material are stored in source control.
7. Each feature must include tests for success, empty, and failure states.

## First implementation sequence

1. Verify Gradle project sync and debug build.
2. Finish app shell and navigation.
3. Implement local audio discovery.
4. Implement Media3 queue and service connection.
5. Add persistent library, favourites, and playlists.
6. Evaluate provider integrations with a written license and compatibility review.
