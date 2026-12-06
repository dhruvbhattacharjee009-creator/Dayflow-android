# Publishing signed DAYFLOW updates

DAYFLOW's in-app updater reads the latest **published** GitHub Release. A release must contain:
- `DAYFLOW-v0.2.0.apk` (the exact filename is referenced by the metadata)
- `dayflow-update.json` with version information and the APK SHA-256 checksum

The `Signed Release` GitHub Actions workflow builds, signs, hashes, and publishes both assets when a `v*` tag is pushed.

## Preserve the installed app's signing identity

Android only accepts an in-place APK update when the new APK is signed by the same signing certificate as the installed app. The repository does not contain a release keystore, and GitHub Actions debug builds use temporary debug signing keys. **Do not generate a replacement key if users already have an installed DAYFLOW APK.**

Before publishing a signed release, obtain the original `.jks` / `.keystore` file used to sign the APK currently installed by users. If it is unavailable, an in-place update of those installations cannot be guaranteed; the original app must be re-signed with its original key or users will need to uninstall/reinstall (which can remove local app data).

## Configure GitHub Actions secrets

In GitHub: repository **Settings → Secrets and variables → Actions → New repository secret**, add:

- `DAYFLOW_KEYSTORE_BASE64`: Base64 encoding of the original keystore file (encode locally; never commit the keystore).
- `DAYFLOW_KEYSTORE_PASSWORD`: keystore password.
- `DAYFLOW_KEY_ALIAS`: original key alias.
- `DAYFLOW_KEY_PASSWORD`: original key password.

Keep these secrets private. Do not paste passwords or keystore contents into issues, commits, or chat.

## Publish

The current release configuration is versionName `0.2.0`, versionCode `2`, minSdk `26`. Confirm the version values and release notes before the next release, then create and push the matching tag:

```bash
git tag v0.2.0
git push origin v0.2.0
```

The workflow creates a draft, uploads the APK and checksum metadata, then publishes it. The updater automatically downloads only over unmetered Wi-Fi and always hands installation to Android's package installer for user confirmation.
