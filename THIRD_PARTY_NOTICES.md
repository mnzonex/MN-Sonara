# Third-party notices

## Hidara for Android - adapted YouTube Music integration and stream resolver

Source: https://github.com/FlinnZee/hidara-android
License: GNU General Public License v3.0 (GPL-3.0)

MN Sonara adapts the following Hidara source modules:
- YouTube Music InnerTube client, JSON traversal, response parsing and catalogue models.
- Stream resolver with NewPipe-first extraction and YouTube InnerTube client fallbacks.
- Media3 data-source routing pattern for resolving stable YouTube video IDs to temporary audio URLs.

The code has been package-renamed and modified for MN Sonara. Hidara's application UI, local library, account/cloud system, updater, player service, and branding are not included. Sonara continues to use its own Media3 MediaSessionService and local playback controller.

## NewPipe Extractor

Source: https://github.com/TeamNewPipe/NewPipeExtractor
Dependency: `com.github.TeamNewPipe:NewPipeExtractor:v0.27.1`
License: GNU General Public License v3.0 or later (GPL-3.0-or-later)

NewPipe Extractor is used as the first YouTube audio extraction route. Sonara's stream resolver falls back to alternate YouTube InnerTube clients when that route cannot provide a usable stream.

## Distribution and service notes

This application is distributed under GPL-3.0-only. A copy of the license is provided in `LICENSE`. Review the applicable GPL obligations and all dependency notices before redistributing modified binaries.

YouTube Music access uses undocumented web endpoints and public stream URLs. It is not an official YouTube API or an endorsement by YouTube. Service responses, stream URLs and availability may change or be restricted.


## Hidara lyrics parser and provider adapters

Source: https://github.com/FlinnZee/hidara-android
Version reviewed: v0.13.1
License: GNU General Public License v3.0 (GPL-3.0)

MN Sonara adapts the following upstream modules into its own lyrics repository and Room cache:
- LRC parsing, word timestamp handling, line interpolation and title normalisation from `data/lyrics/Lrc.kt`.
- TTML parsing and provider adapters from `data/lyrics/Providers.kt` for BetterLyrics, LyricsPlus, KuGou, Unison and SimpMusic.

The package names and integration have been changed for MN Sonara. Lyrics are fetched from their respective third-party services, stored in the user's local lyrics cache, and displayed with source attribution. Availability and service endpoints can change independently of Sonara.

## Phosphor Icons

Source: https://github.com/phosphor-icons/react  
License: MIT

MN Sonara uses selected Phosphor icon paths as Android vector drawable resources. The source icon set is MIT-licensed; the generated vector resources are stored under `app/src/main/res/drawable/ph_*.xml`.
