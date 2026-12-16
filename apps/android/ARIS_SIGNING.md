# ARIS Android signing

Use this guide to create the personal ARIS signing key once, back it up, and build signed ARM64 APKs without publishing a release.

## Signing identity

- **Application ID**: `ai.openclaw.app`
- **Key alias**: `aris-release`
- **Certificate SHA-256**: Record the fingerprint from the first `initialize` workflow run here before using `build`.

The personal APK uses a new ARIS key. It doesn't use the upstream OpenClaw certificate. Keep the same keystore for every update. If you lose or rotate it, Android won't accept updates over this app.

## Protect the signing environment

Create the `aris-signing` GitHub Actions environment for `Kartikayvashisht-21/NEXUS`. Restrict it to `aris/android-v1` and require maintainer approval before jobs use its secrets.

Create `ARIS_ANDROID_STORE_PASSWORD` as an environment secret. Generate a random password with at least 32 characters in your password manager. Don't send it in chat or store it in the repository.

The repository is public. GitHub Actions artifacts can be downloaded by repository readers. The keystore backup artifact contains only the password-encrypted PKCS#12 file. Use a high-entropy password, download the backup promptly, and store it in a private encrypted vault.

## Initialize the key once

1. Open **Actions → ARIS Android Release APK → Run workflow** on `aris/android-v1`.
2. Select `initialize` only for the first key creation. This generates the `aris-release` key, reports its certificate fingerprint, and uploads the password-encrypted keystore. It doesn't build or publish an APK.
3. Download `ARIS-signing-backup-encrypted` and store the `.p12` file in a private encrypted vault. The artifact expires after seven days.
4. Record the certificate SHA-256 from the workflow summary in this guide and as the `ARIS_ANDROID_CERT_SHA256` environment variable.
5. Add the keystore to the environment secrets without printing its base64 data:

   ```sh
   base64 --wrap=0 aris-release.p12 | gh secret set ARIS_ANDROID_KEYSTORE_BASE64 --repo Kartikayvashisht-21/NEXUS --env aris-signing
   ```

   Set the public certificate pin from the workflow summary:

   ```sh
   gh variable set ARIS_ANDROID_CERT_SHA256 --body "PASTE_CERTIFICATE_SHA256_HERE" --repo Kartikayvashisht-21/NEXUS --env aris-signing
   ```

6. Run the workflow again with `build`. It checks the stored keystore and certificate pin, runs focused tests, then builds and verifies the signed ARM64 APK. The workflow refuses initialization after the keystore secret or certificate pin exists. Don't select `initialize` for updates.

## Build future updates

Select `build` in **Actions → ARIS Android Release APK**. The workflow reads `ARIS_ANDROID_KEYSTORE_BASE64` and `ARIS_ANDROID_STORE_PASSWORD` from the protected `aris-signing` environment, checks the certificate pin, runs focused Android tests, and uploads `ARIS-v1.0.apk` as an Actions artifact.

The workflow uses the release build's existing R8 and resource shrinking, and packages only `arm64-v8a`. It doesn't upload to Google Play or publish a GitHub Release. It never writes the keystore or password into source, logs, or Git.

To restore signing on another trusted runner, add the backed-up encrypted keystore as `ARIS_ANDROID_KEYSTORE_BASE64` and the password as `ARIS_ANDROID_STORE_PASSWORD` in the protected environment. Keep the fingerprint pin unchanged.
