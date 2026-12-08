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
