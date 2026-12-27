# Third-party notices and source acknowledgements

This file records third-party code, dependencies and assets included in MN Sonara. It distinguishes code that is adapted or used as a library from projects reviewed only for ideas. Keep this inventory aligned with the source headers and `gradle/libs.versions.toml`.

## Adapted application source

### Hidara for Android — NiMAA (FlinnZee)

- Original project: https://github.com/FlinnZee/hidara-android
- Author/maintainer identity shown by upstream: NiMAA / FlinnZee.
- License: GNU General Public License v3.0 (GPL-3.0).
- Catalogue/stream source snapshot used for the comparison: commit `fe91906652371a09a988582a0d86f496f0b85e19` (Hidara Android v0.11.0 source snapshot).
- Lyrics source snapshot inspected: commit `55e74a98720c69905635fa1288e85aea6a91d95b` (Hidara Android v0.9.1 source snapshot).
- The source snapshots are readable at:
  - https://github.com/Shan-droid770/hidara-android/tree/fe91906652371a09a988582a0d86f496f0b85e19
  - https://github.com/Shan-droid770/hidara-android/tree/55e74a98720c69905635fa1288e85aea6a91d95b

The following Sonara modules contain adapted or reused Hidara source:

| Sonara file / area | Upstream source area | Nature of reuse |
|---|---|---|
| `source/youtube/innertube/InnerTube.kt` | Hidara YouTube Music InnerTube client | Adapted request/client layer, package-renamed and changed for Sonara's app integration and request policies |
| `source/youtube/innertube/Json.kt` | Hidara JSON traversal helpers | Near-direct helper reuse with Sonara-specific integration |
| `source/youtube/innertube/Parse.kt` | Hidara catalogue renderer parser | Adapted parser; Sonara maps upstream renderer data into its own models |
| `source/youtube/innertube/YouTubeMusic.kt` | Hidara YouTube Music API layer | Adapted catalogue/search/page/queue operations and Sonara-specific integration |
| `source/youtube/model/Models.kt` | Hidara catalogue models | Reused/adapted model definitions |
| `source/youtube/stream/StreamResolver.kt` | Hidara stream resolver | Heavily modified resolver with Sonara downloader wiring, validation, fallback/error handling and tests |
| `feature/player/lyrics/Lrc.kt` | Hidara LRC parser | Adapted LRC parsing, word timing and interpolation |
| `feature/player/lyrics/Providers.kt` | Hidara lyrics provider adapters | Adapted TTML/LRC and provider integrations |
| `feature/player/lyrics/LyricsRepository.kt` | Hidara lyrics lookup/cache integration patterns | Adapted provider orchestration with Sonara's Room cache, source priority and language matching |
| `core/player/ChunkedDataSource.kt` | Hidara range-reading implementation/pattern | Portions and design adapted; Sonara adds strict range validation, exact-offset retry and regression tests |
| `core/player/SonaraMediaDataSource.kt` | Hidara media-source routing pattern | Adapted routing pattern; Sonara adds stable `sonara://ytm/` IDs, local URI passthrough and format-aware cache |

These files retain source/provenance headers. They were package-renamed and modified for MN Sonara. Sonara's Compose application shell, local MediaStore library, Room database, playlists, navigation, update flow, branding, player service and app-specific provider contracts are Sonara implementations. The table does not imply that every Sonara module came from Hidara.

### NewPipe Extractor

- Project: https://github.com/TeamNewPipe/NewPipeExtractor
- Dependency: `com.github.TeamNewPipe:NewPipeExtractor:v0.27.1`
- License at the pinned upstream version: GNU General Public License v3.0 (GPL-3.0).
- Use: library dependency for stream extraction and player JavaScript handling.
- Sonara implements its own NewPipe Downloader adapter and combines the extracted stream with Sonara's route validation and Media3 data source.

NewPipe Extractor is consumed as a Gradle dependency; the library is not copied wholesale into Sonara's source tree. Review its upstream repository and license when changing the pinned version.

### VideoLAN VLC / libVLC Windows runtime

- Upstream project: https://www.videolan.org/vlc/ and https://github.com/videolan/vlc.
- Source archive: VLC 3.0.24 Windows x64 archive at https://download.videolan.org/pub/videolan/vlc/3.0.24/win64/vlc-3.0.24-win64.zip.
- The Windows staging script verifies the upstream archive SHA-256 (fcf30850371ad10c9373cc4f0f4501e7dee49e3e9ae9f20c72fb2661a1ca6323) before extracting it.
- Sonara distributes a selected audio-only subset of the official runtime: libVLC core libraries, selected access/demux/audio codec and audio processing plugins, Windows audio output and the HRTF data used by the spatializer. Unused GUI, video-rendering, subtitle, visualisation, broadcast/casting/server and unrelated capture/disc modules are not included.
- VideoLAN identifies libVLC as LGPLv2-or-later, while VLC and individual modules/plugins can carry GPLv2-or-later or other component-specific terms. The exact licence of each retained component must be respected; the VLC upstream COPYING notice and source link are included with the desktop distribution. See VideoLAN's legal guidance: https://docs.videolan.me/vlc-user/en/support/faq/legalconcerns.html.
- Corresponding upstream source: https://download.videolan.org/pub/videolan/vlc/3.0.24/vlc-3.0.24.tar.xz. The runtime files are redistributed from the official upstream archive; Sonara does not claim ownership of VLC or endorsement by VideoLAN.

### vlcj

- Project: https://github.com/caprica/vlcj
- Dependency: uk.co.caprica:vlcj:4.12.1.
- License: GNU General Public License v3.0 or later (GPL-3.0-or-later).
- Use: Java/JNA binding used by the Windows desktop audio engine to call libVLC.
- Upstream license: https://github.com/caprica/vlcj/blob/master/doc/README.LICENSE.

### jaudiotagger

- Project: https://bitbucket.org/ijabz/jaudiotagger.
- Dependency: net.jthink:jaudiotagger:3.0.1.
- License: GNU Lesser General Public License v2.1 or later (LGPL-2.1-or-later).
- Use: read local audio metadata while scanning Windows music folders.
- Retain the LGPL notice with desktop distributions; the Windows Desktop CI workflow includes the LGPL-2.1 license text in the packaged common resources.

## Icons and assets

### Phosphor Icons

- Project: https://github.com/phosphor-icons/react
- License: MIT.
- Use: selected Phosphor icon paths are stored as Android vector drawable resources named `app/src/main/res/drawable/ph_*.xml`.
- The generated vector resource files contain an attribution comment. The MIT license and copyright notice must be retained when those assets are redistributed.

Sonara's own name, package ID and MN ZONEX Dev branding are separate from third-party project names and logos.

## Design and feature research only — no code copied

The following projects were reviewed for feature ideas, interaction patterns or architecture. They are not Sonara dependencies, and Sonara does not claim to include their source code:

| Project | Reference | Research area | Reuse status |
|---|---|---|---|
| Auxio | https://github.com/OxygenCobalt/Auxio | Local library, tags, Media3 and playback architecture | Research only; no code copied |
| InnerTune | https://github.com/z-huang/InnerTune | YouTube Music catalogue, queue and synced-lyrics feature ideas | Research only; no code copied |
| RiMusic | https://github.com/OpenSoftware-World/RiMusic | Lyrics, listening statistics and library feature ideas | Research only; no code copied; exact upstream license was not verified for this audit |
| Kasette | https://f-droid.org/en/packages/com.kasette.app/ | Minimal local-first library and navigation | Research only; no code copied |
| Music App | https://github.com/dariomatias-dev/music_app | Queue, sleep timer and playback UX | Research only; no code copied |

Listing a project here is an acknowledgement of research, not an endorsement, affiliation or claim that Sonara is a fork of that project.

## YouTube Music and service notices

Sonara's YouTube Music integration is unofficial. It uses undocumented web endpoints and NewPipe Extractor; it is not an official YouTube API integration and does not imply endorsement by YouTube. Endpoint behavior, bot checks, stream availability and service terms may change.

The current Sonara app retains a persistent YouTube Music offline-download implementation. It is part of the app's existing feature set, but this notice does not grant permission to copy or store YouTube service content. The integration is unofficial, may stop working when service endpoints change, and must not be presented as YouTube-endorsed or as an official API client. Users and redistributors should review the applicable YouTube terms and rightsholder requirements before using or redistributing downloaded content. Local files already on the device remain a separate offline playback path. See https://www.youtube.com/t/terms.

## Combined application license

The combined MN Sonara application source is distributed under **GNU GPL v3.0 only (GPL-3.0-only)**. The repository's `LICENSE` is the complete GPL v3 text. The GPL license is not replaced by the MIT license of the Phosphor icon assets: those icon assets keep their own MIT notice while the combined application follows GPLv3 due to its adapted GPL-3.0 source and GPL-3.0 dependency.

When distributing a binary, provide the corresponding source and license/third-party notices required by GPLv3. Keep the release source at the same version/commit as the APK. This notice is an attribution record, not legal advice.
