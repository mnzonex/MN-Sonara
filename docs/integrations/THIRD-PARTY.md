# Third-party components and source integrations

No third-party application source code has been copied into Sonara's repository at foundation stage.

| Component | Upstream | Version/revision | License | Local changes | Status |
|---|---|---|---|---|---|
| AndroidX Media3 | https://developer.android.com/jetpack/androidx/releases/media3 | 1.11.1 | AndroidX | None | Gradle dependency |
| Room | https://developer.android.com/jetpack/androidx/releases/room | 2.8.5 | AndroidX | None | Gradle dependency |
| OkHttp | https://github.com/square/okhttp | 5.5.1 | Apache-2.0 | None | Gradle dependency |
| Coil | https://github.com/coil-kt/coil | 3.6.3 | Apache-2.0 | None | Gradle dependency |

## Import checklist

Before copying or adapting any upstream code:

1. Record the canonical upstream repository and exact commit or release tag.
2. Read the complete license and any additional asset, font, or model notices.
3. Identify whether the code is copied, modified, linked as a library, or used only as a reference.
4. Preserve copyright and license headers.
5. Record local changes and update this inventory.
6. Review obligations before distributing an APK.

GPL-family components require a separate compatibility and distribution review before integration. Attribution alone does not satisfy every license obligation.
