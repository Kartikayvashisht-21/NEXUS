# A.R.I.S. personal release and recovery

The personal package remains `ai.openclaw.app`, with minimum Android 12 (API 31), target 36 and ARM64 only. A separately signed OpenClaw installation with the same ID can block installation. Preserve its data and resolve any conflict before proceeding. Do not remove an installed app automatically. The certificate fingerprint is still unconfirmed.

## Prepare one unsigned candidate

Use the reviewed source on `aris/android-v1`. Include `[aris-release]` in the head commit message to run the candidate workflow and skip the duplicate debug job. Manual dispatch requires the workflow on the default branch. No app signing key, password, Gateway state, or provider credential belongs in this public repository or its artifacts. Supersede the previous public backup workflow completely before using this procedure.

The job compiles Play and third-party test sources, runs focused regression tests, assembles the PlayRelease ARM64 APK with R8 and resource shrinking, then checks the packaged manifest, native ABI, ZIP, label, alignment and dependency resolution. Inspect the run, exact commit, permissions and dependencies. Save the reviewed candidate hash from the run summary separately. Download the matching unsigned artifact during its seven-day retention. Never distribute or install the intermediate file.

## Establish the signing identity privately

Use a trusted private Linux environment with Python 3.11+, JDK keytool, Android command-line tools and Build Tools 37.0.0 on PATH. Review both Python scripts before running them with a key. Keep the signing machine separate from untrusted build scripts. From the repository root, use the commands below as an operator reference.

1. Check prior releases, the private vault, signing environment metadata and any existing certificate pin. If a key exists, recover it and confirm the fingerprint. A missing permission or unavailable vault does not establish absence.
2. Only for a confirmed first key, prepare two owner-only directories (mode 0700) outside Git on separate protected storage. Set the shell variables KEY and BACKUP to new file paths in those directories. Save a random password of at least 32 printable ASCII characters separately in a password manager. Enter it only at the hidden local prompt.
3. Run the following initialization once. The script generates an RSA 3072 PKCS#12 key under alias `aris-release` with about 30 years of validity, verifies both copies and reports the public certificate SHA-256. It refuses to overwrite either copy.

```sh
python3 -B apps/android/scripts/aris_sign.py init "$KEY" "$BACKUP" --first-key-confirmed
```

Record the certificate fingerprint independently as CERT. Verify the backup on separate trusted storage before first use. In a partial failure, preserve any existing files and recover the original identity before retrying.

```sh
python3 -B apps/android/scripts/aris_sign.py check-key "$BACKUP" --cert "$CERT"
```

## Sign and verify privately

Use the previously pinned CERT and independently reviewed SHA256 of the unsigned candidate. Use a new output path. Keep the working directory private. The signer checks the input before reading a password, verifies the signature and signer count, and repeats structural checks after signing.

```sh
python3 -B apps/android/scripts/aris_sign.py sign "$KEY" "$CANDIDATE" "$OUTPUT" --sha256 "$SHA256" --cert "$CERT"
python3 -B apps/android/scripts/aris_sign.py verify "$OUTPUT" --cert "$CERT"
```

Keep a private record of commit, APK digest, certificate pin, version code and verification results. Retain the same key and increase the version code for updates. Never send a key or password in chat. If signing alone fails, retain the verified input and diagnose the failure before rebuilding.

## Device acceptance

Keep Play Protect enabled. Record the exact warning if installation is blocked and stop. Test the core with real Gateway events, microphone consent, notifications, authenticated WSS pairing and a rejected unauthorized connection. Confirm an update preserves data. Only the verified signed APK can be delivered privately. No store upload or public release is authorized.
