# Android signing

Sonara uses a dedicated Android release keystore. The keystore and local signing properties must remain outside Git.

## Local setup

1. Generate the keystore once using Android Studio's signing tools or `keytool`.
2. Store it outside the repository.
3. Make at least two secure backups.
4. Copy `signing.properties.example` to the ignored file `signing.properties`.
5. Fill in the absolute keystore path, store password, alias, and key password.
6. Build a release APK and verify it using Android SDK Build Tools' `apksigner`.

Never commit the keystore, `signing.properties`, passwords, CI secrets, or private signing backups.

The same signing identity must be retained for every in-place update of the installed application. If the key is lost, users may need to uninstall the previous version before installing a differently signed build.
