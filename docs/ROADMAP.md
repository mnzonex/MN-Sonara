# MN Sonara — implementation status and roadmap

**Updated:** 8 December 2026
**Branch:** `main`

This is the implementation roadmap, not a UI design specification. Keep the current visual layout stable until the product owner supplies the next design direction.

## Current build — implemented

### Navigation and search
- Search opens inside the main app shell; Home, Library, Playlists and Settings remain available.
- Search field requests focus and opens the keyboard when it is opened from Home.
- The bottom navigation and mini-player are lifted above the keyboard using IME insets.
- System Back from the search root returns to Home; Back inside an item detail returns to the previous search context.
- Search results and suggestion artwork use the provider result and fallbacks.

### Player
- The header says `NOW PLAYING` and shows the current song title; the provider name is not used as the title.
- Lyrics and Up Next are separate panels. Lyrics and queue requests have independent loading and error states.
- YouTube Music's available lyrics are fetched and displayed; current response is plain text, not yet time-synchronised line highlighting.
- Up Next can start a selected item in the Sonara queue.
- The bookmark action opens Save to playlist; it can create a playlist and automatically add the current song.
- Local and YouTube Music entries share the same playlist table. Provider ID, title, artist, album, artwork, duration, source and playback URI are retained.
- The expanded player can be dismissed with a downward gesture or a rightward swipe over the artwork. Dismissal only closes the expanded screen; the playback service stays alive and the mini-player remains.
- Buffering keeps the Play/Pause glyph visible with a progress ring.
- Artwork loads on a neutral placeholder; the Sonara fallback mark is only used after a real miss.
- Media3 is configured to pause when audio is rerouted from a headset to the device speaker.

### Local library and persistence
- Library search, sections, sorting, favourites, recents, play counts and playlist create/rename/delete are present.
- Room schema version 3 stores remote playlist metadata as well as local MediaStore entries.
- Migration 1→2 and 2→3 tests protect pre-existing data.
- Rescanning MediaStore merges user-owned favourites/play counts instead of discarding them.

### Settings and ownership information
- Settings focuses on Device Library, Appearance and About.
- Dark and light themes are persisted in app preferences.
- About and Open-source & licences are separate pages.
- Third-party component attribution remains in the repository, not embedded as a long list in the UI.

## Current verification

The following verification was run on the connected ZTE Z2466 / Android 15 device and the Windows Gradle build environment:

- Unit tests: **31 passed, 0 failed** (LocalTrackMapper 2, HomeViewModel 17, StreamResolver 6, YouTubeMusicCatalogProvider 2, YouTubeMusicParser 4).
- Instrumentation tests: **19 executed, 0 failed, 2 skipped**. The two existing local-player UI smoke tests remain skipped on this device test profile.
- Debug lint and release lint: passed.
- Debug APK and minified release APK: assembled successfully. Release is unsigned; no signing credentials were configured. R8 emitted one non-fatal optional service-file warning for `javax.script.ScriptEngineFactory`.
- Physical device (ZTE Z2466 / Android 15, cellular data): live YouTube Music suggestions/results loaded; multiple tracks played through Sonara's Media3 player; playback stayed active across Next transitions; queue extended to 26 items (current track plus up to 25 recommendations); current artwork updated with track changes; Up Next thumbnails and Tamil lyrics loaded. No Media3 Source error or fatal app exception appeared in the captured playback logs.
- Range-reader instrumentation covered 1 MiB chunks, 512 KiB client ranges, exact-offset retry after a simulated mobile-network drop, and pass-through for non-Googlevideo/local sources.
- The phone was not connected to a Bluetooth headset during this session, so the disconnect/pause path was verified from the Media3 configuration, not from a physical headset unplug test.
- Home displays its local shell and loading placeholders while remote shelves are fetched; faster cold-start shelf hydration remains a Phase 1 optimisation item.

## Phase plan

### Phase 1 — stability, startup and network resilience
1. Add a fast local first frame: show the Home shell and cached discovery state immediately, then refresh remote shelves in the background.
2. Persist the latest successful Home/Explore response with a clear freshness timestamp and a safe expiry policy.
3. Add bounded retry/backoff, request cancellation, connect/read timeouts and clear offline/partial-results states.
4. Audit every artwork and stream request for duplicate fetches, memory pressure and cache eviction.
5. Add tests for repeated track selection, switching tabs during buffering, orientation/process recreation and network loss during search/playback.
6. Perform a real Bluetooth headset disconnect test and record the MediaSession state before and after the disconnect.

**Exit criteria:** no blank cold-start frame beyond the platform launch transition; Home remains usable offline; no UI lock-up during a slow request; no duplicate playback services.

### Phase 2 — app-private offline library for files the user owns
1. Add an `Available offline` action only for local files already on the device or audio imported by the user from a document picker.
2. Copy an explicitly selected local/imported file into an app-private Sonara media directory using streaming I/O; never load the whole file into memory.
3. Verify file size and SHA-256 before marking the copy complete. Write to a temporary file, fsync/close, then atomically rename.
4. Store source URI, private file URI, size, hash, created time and offline status in Room.
5. Show progress, pause/resume, retry, cancel, storage used, remove-copy and delete-with-confirmation controls.
6. Resolve local playback from the private file when present; if missing/corrupt, show a recovery action and fall back to the original local URI where available.
7. Keep the original user file untouched. Removing an offline copy deletes only the Sonara-owned copy.
8. Add storage quota/free-space checks and cleanup for incomplete temporary files.

**Important source boundary:** this phase is for music files the user already owns or has permission to store. Do not turn YouTube Music stream URLs into downloadable files. YouTube's Terms restrict downloading or otherwise using Service content except where the Service expressly authorises it or YouTube/rightsholders give prior written permission. YouTube's API developer policies separately prohibit API clients from downloading/storing audiovisual copies or offering offline playback without prior written approval. Sonara's current extractor is unofficial and is not a grant of download rights. Revisit YouTube offline support only with written authorisation and a compliant provider.

### Phase 3 — player and queue capabilities
1. Add queue view with reorder, remove, play-next and add-to-queue actions.
2. Add shuffle and repeat-one/repeat-all with persisted state.
3. Add sleep timer with end-of-track and countdown modes.
4. Add gapless playback first for compatible local files; then evaluate crossfade as an opt-in setting.
5. Add playback speed and pitch only after the basic transport is stable.
6. Consider external equalizer integration; avoid embedding an unmaintained DSP implementation without a license and device compatibility review.
7. Expand lyrics: timed LRC provider, auto-scroll, manual offset and a clear plain-text fallback.

### Phase 4 — deeper library and metadata
1. Normalise album artist, multi-artist, track/disc number and release-date tags.
2. Add reliable folder inclusion/exclusion and removable SD-card behaviour.
3. Replace the current title+artist duplicate heuristic with file size/hash matching and a safe review-before-delete flow.
4. Add playlist reorder, multi-select, smart playlists, export/import and backup/restore.
5. Add listening statistics with a clear opt-out and local-only storage.
6. Add Android Auto only after media-session browse and search flows have automated tests.

### Phase 5 — source reliability and release hardening
1. Keep catalogue discovery and playable-media resolution behind separate provider interfaces.
2. Add contract tests and fixtures for Innertube response changes; never treat a parser failure as an empty playlist.
3. Add source-health telemetry locally (diagnostic counters only; no server upload unless separately consented).
4. Review YouTube terms, branding, playback context and redistribution constraints before any public distribution; the current unofficial extractor has ongoing service-compatibility and terms risk.
5. Complete privacy text, permission rationale, data export/delete behaviour, security review, dependency/license inventory and signed release update testing.
6. Run a physical-device matrix across Android versions and at least one low-memory device before publishing.

## Open-source projects reviewed for feature patterns

These projects were reviewed on 8 December 2026 as design/architecture references. They are not a blanket permission to copy code. A component must be checked at its exact upstream revision, with its licence, notices, dependencies and source modifications recorded before it is reused.

| Project | Useful patterns to study | Licence / reuse note |
|---|---|---|
| [Auxio](https://github.com/OxygenCobalt/Auxio) | Media3 playback, precise tags, album-artist model, folder/SD-card handling, playlists, gapless playback, ReplayGain, embedded cover art | GPL-3.0-or-later; compatible reuse still requires GPL obligations and attribution |
| [InnerTune](https://github.com/z-huang/InnerTune) | YouTube Music catalogue concepts, queue, synced lyrics, lyric translation, dynamic themes, quick picks | GPL-3.0; any adapted code must remain under compatible GPL terms |
| [RiMusic](https://github.com/OpenSoftware-World/RiMusic) | Listening statistics, lyric translation/editing, playlist import/export, sleep timer, audio controls, theme options | Review for feature ideas only until the exact source licence and current revision are confirmed |
| [Kasette](https://f-droid.org/en/packages/com.kasette.app/) | Minimal offline local-first model, fixed bottom navigation, Back behaviour, embedded cover art, library backup/restore | BSD 3-Clause; retain copyright, conditions and disclaimer for any code reuse |
| [Music App](https://github.com/dariomatias-dev/music_app) | Persistent queue, gapless/crossfade, folder management, sleep timer, favourites and listening stats | MIT; retain notice and licence if code is reused |

Feature takeaways: prioritise fast local-first startup, persistent navigation, reliable queue state, recoverable local downloads, timed lyrics, folder/SD-card support and export/restore. Avoid copying a whole app or lifting UI code; Sonara should preserve its own architecture and later follow the separate visual design brief.

## Product-owner design handoff

Keep the functional shell, page boundaries, state models and playback behaviour stable. The next UI design pass can replace visual layout, typography, colour, iconography and motion without changing repository, playlist, provider or Media3 contracts.
