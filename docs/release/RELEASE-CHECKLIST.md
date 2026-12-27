# MN Sonara release checklist

## Source and repository safety

- [ ] Review all tracked/untracked files; exclude temporary captures, local build output and personal data.
- [ ] Search the complete Git history for credentials, tokens, passwords, keystores, signing files and private user data.
- [ ] Confirm `signing.properties`, `sonara-release.jks`, `local.properties`, `.env*` and backup files are ignored and not tracked.
- [ ] Review branches, tags, GitHub Actions workflows/logs/artifacts, issues, pull requests and settings before changing the same repository from Private to Public.
- [ ] Keep the original `LICENSE`, `COPYRIGHT`, `THIRD_PARTY_NOTICES.md` and source-provenance records.

## Build and verification

- [ ] Run `:app:testDebugUnitTest`.
- [ ] Run `:app:lintDebug`.
- [ ] Compile `:app:compileDebugAndroidTestKotlin`.
- [ ] Build `:app:assemblePerf`, `:app:assembleDebug` and `:app:assembleRelease`.
- [ ] Verify the minified Release APK and its APK signature.
- [ ] Record package ID, version name/code, min/target SDK, ABI, size and SHA-256.
- [ ] Complete physical-device tests for local scan, migration, playlists, playback, background/notification/media controls, seek, lyrics, network failures and update installation.
- [ ] Complete the full physical Macrobenchmark suite; do not claim zero jank from partial tests or compilation alone.

## Policy and third-party review

- [ ] Review all direct and transitive dependency licenses and the source reuse table.
- [ ] Confirm every adapted source file carries the original source attribution and modification notice.
- [ ] Confirm GPL-3.0 corresponding source and notices are publicly available for the exact APK source commit.
- [ ] Review the legal/terms and rights implications of the existing unofficial YouTube Music offline-download implementation and document the release decision; do not claim YouTube endorsement or official API status.
- [ ] Confirm the app does not claim official YouTube API status or endorsement.

## Stable release and updater

- [ ] The same `mnzonex/MN-Sonara` repository is Public.
- [ ] Create a stable (not draft/pre-release) GitHub Release from the tested commit/tag.
- [ ] Attach the signed APK and publish release notes, checksum, known limitations and exact source link.
- [ ] Confirm latest-release API and APK URL work without GitHub authentication.
- [ ] Install over an existing installation and verify the retained release signing certificate and user data.
- [ ] Verify Settings → App Updates and the 24-hour release-build update check.
- [ ] Re-check that the keystore and passwords are absent from Git, Actions logs and all release artifacts.
