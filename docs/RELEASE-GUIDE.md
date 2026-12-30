# MN Sonara â€” source publication, signed APK and in-app updates

Updated: 30 December 2026.

## Repository and current build

- Source repository: https://github.com/mnzonex/MN-Sonara
- Default branch: `main`
- Application ID: `com.mnzonex.sonara`
- Combined release target: 0.3.16 (Android versionCode 19; Windows desktop 0.3.16)
- Stable Android asset name: `MN-Sonara-Android.apk`
- Stable Android APK URL: `https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Android.apk`
- Stable Windows EXE URL: `https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Windows-x64.exe`
- Local Release output: `app/build/outputs/apk/release/app-release.apk`

### Previous verified Android build baseline â€” v0.1.8 (27 December 2026)

| Check | Result |
|---|---|
| Version | `0.1.8` / versionCode `11` |
| Package | `com.mnzonex.sonara` |
| SDK | min 26 / target 36 |
| Unit tests | 57 passed, 0 failures, 0 errors, 0 skipped |
| Android lint | Passed |
| Instrumentation source compilation | Passed (not device-executed in this session) |
| Minified Perf APK | Assembled; APK Signature Scheme v2 verified |
| Minified Release APK | Assembled; APK Signature Scheme v2 verified |
| Release APK size | 3,254,076 bytes |
| Release APK SHA-256 | `CA9E706967C161DF3B4ED3EE5AB99E5007CBC2973118405213B9C74877F0CC70` |
| Release signer | `MN ZONEX Dev` certificate; SHA-256 fingerprint `5d9b7a36b72ecc362acf6a59aed3e89f5ae71185cf3107663fac0c72a26365c6` |

The build completed successfully. Android Studio/JDK 21 was used with the committed Gradle 9.3.1 wrapper. The full physical-device and Macrobenchmark checks were not repeated because no Android device was connected.

The existing `mnzonex/MN-Sonara` repository is Public. Android binaries and exact corresponding source are published as normal GitHub Releases in this same repository.

## Release scope and known limitations

The Android release retains the existing YouTube Music catalogue discovery, streaming, lyrics and offline-download implementation. The offline workflow resolves and stores online audio in Sonara's private app storage with progress and removal controls. This remains an unofficial third-party integration; YouTube can change or restrict the endpoints, and the integration does not establish permission to copy or store service content. The user and redistributor remain responsible for reviewing applicable service terms and rights. Sonara must not claim YouTube endorsement or official API status.

The full physical Macrobenchmark suite has not been reliably verified on the ZTE / Android 15 device because the runner previously lost its UiAutomation connection while exporting traces. An isolated playlist-scroll benchmark passed, but this is not a full performance pass and does not support a zero-jank claim. Complete available build/unit/lint tests and report the physical-device limitation honestly.

## Public repository hygiene

The repository is already public. Before every push or release, keep these protections in place:

1. Commit only source, required assets, build scripts and public documentation. Do not commit local build output, test captures, personal files or temporary archives.
2. Keep `signing.properties`, `sonara-release.jks`, `local.properties`, `.env*`, secret folders and private backups outside Git.
3. Scan new commits and review the reachable Git history for accidentally committed credentials, tokens, signing keys, local paths or personal data. Adding a `.gitignore` rule does not remove a secret from prior commits; rotate exposed credentials and assess history cleanup.
4. Keep Actions permissions read-only unless a release job requires additional access. Never upload the local signing keystore as a public artifact.
5. Preserve `LICENSE`, `COPYRIGHT`, `THIRD_PARTY_NOTICES.md` and provenance notes with every source release.

## Build the signed Release APK

On Windows, from the repository root:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:compileDebugAndroidTestKotlin
.\gradlew.bat :app:assemblePerf
.\gradlew.bat :app:assembleRelease
```

Output: `app/build/outputs/apk/release/app-release.apk`.

The release keystore is configured through the ignored local `signing.properties` file. Keep `sonara-release.jks` and all signing passwords encrypted and backed up outside the repository. Every in-place update must use the same release certificate.

Verify the APK before publishing:

```powershell
apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
Get-FileHash app/build/outputs/apk/release/app-release.apk -Algorithm SHA256
```

Confirm the package ID, version code/name, min/target SDK, APK size and signing certificate. Record the APK SHA-256 in the release notes.

## Publish a stable GitHub Release in this repository

After the tested source and APK are ready:

1. Review the source diff and commit the intended changes to `main`.
2. Push the reviewed commit to `origin/main`.
3. Re-run unit tests, lint, instrumentation compilation, APK builds and the relevant physical-device checks against that commit.
4. Create a tag that matches both platform versions, prefixed with `v` (for this build: v0.3.16).
5. Run [MN Sonara Combined Release](../.github/workflows/android-release.yml) for that tag. It builds the Windows x64 installer and signed Android APK on separate runners, then publishes one stable release only after both jobs pass.
6. Confirm the release contains `MN-Sonara-Android.apk`, `MN-Sonara-Windows-x64.exe`, `SHA256SUMS.txt` and `SHA256SUMS-Windows.txt`. The EXE is uploaded directly as a Release asset; the temporary Actions artifact ZIP is not published.
7. Include release notes, both SHA-256 manifests, known limitations and a link to the exact source tag/commit. The corresponding source and all required license/third-party notices must be available from the same public repository.
8. Confirm the latest release metadata endpoint and both direct asset URLs work from a clean, unauthenticated client.

Both platform updaters request release metadata from:

`https://api.github.com/repos/mnzonex/MN-Sonara/releases/latest`

The Android download link is intentionally stable across all releases:

`https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Android.apk`

The Windows installer has its own direct latest-download URL:

`https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Windows-x64.exe`

Both assets live in the same combined release. Android selects only the APK; Windows selects only the EXE. The repository is public, so both URLs work without authentication. Do not embed a personal GitHub token in either application.

## How in-app updates work

- Android signed Release builds check for a newer stable release at most once per 24 hours after onboarding.
- Users can also choose Settings â†’ App Updates â†’ Check for updates.
- The Android updater requires the exact `MN-Sonara-Android.apk` asset on a tagged stable release, downloads through its stable latest-release URL into Sonara's private cache, validates APK ZIP signature/size and checks the GitHub asset SHA-256 digest when supplied.
- Sonara opens Android's package installer. Android requires the user to allow installation from Sonara and approve the update; Sonara cannot silently install a normal APK.
- Android verifies that the incoming APK has the same signing certificate as the installed app before replacing it.
- Windows desktop checks GitHub Releases when the app starts. When a newer stable installer is available it downloads automatically, verifies the expected size, PE MZ header and SHA-256 digest, and retries temporary network/download failures every 15 seconds with exponential backoff up to 2 minutes. After the user exits the app, it launches the WiX Burn installer with -quiet -norestart; the user does not need to press Download or Install.
- Debug, Perf and Benchmark variants intentionally do not call the public updater.

## GPL source and notice requirements

The combined Sonara application is distributed under GPL-3.0-only because it contains modified GPL-3.0 Hidara source and uses NewPipe Extractor under GPL-3.0. The repository's `LICENSE`, `COPYRIGHT`, `THIRD_PARTY_NOTICES.md`, dependency inventory and source-provenance documentation must remain available.

For every distributed APK, the corresponding source for the exact build must be available under the applicable GPL terms. When using a GitHub Release, link clearly to the exact source tag/commit and retain all upstream copyright/licence notices. Do not relicense the combined application as MIT: an MIT notice for the selected Phosphor icons applies only to those assets and does not replace the GPL obligations for adapted source.

This checklist is an engineering/release guide, not legal advice.

## Every future update

1. Increase `versionCode` by at least one.
2. Update `versionName`.
3. Keep the same application ID and release signing identity.
4. Update README and release notes; update provenance and third-party records if any component changes.
5. Run tests, lint, compile instrumentation tests and build Perf/Release variants.
6. Complete physical-device regression and verify install-over-update with the retained key.
7. Publish the signed APK and corresponding source from the same commit/tag.


## Windows installer release and direct download

The Windows desktop updater reads the same latest stable release metadata but selects only MN-Sonara-Windows-x64.exe. The v0.3.16 installer is targeted at Windows 10/11 x64, bundles a Java 21 runtime and selected audio-only VLC components, and is configured for per-user installation. Its stable public URL is:

`https://github.com/mnzonex/MN-Sonara/releases/latest/download/MN-Sonara-Windows-x64.exe`

The combined release workflow builds the installer on windows-latest, runs desktop unit tests including the VLC audio-runtime integration test, and packages the native installer using the same trimmed audio-only VLC staging script. The installer is transferred between workflow jobs as a temporary Actions artifact, then extracted and uploaded as the raw `.exe` file. GitHub's temporary artifact ZIP is never attached to the public release.

The Windows updater verifies the GitHub release asset size, PE executable signature (MZ header) and SHA-256 digest before offering the installer to the user. A trusted Authenticode publisher certificate is not configured yet, so Windows SmartScreen may show an unknown-publisher warning.
