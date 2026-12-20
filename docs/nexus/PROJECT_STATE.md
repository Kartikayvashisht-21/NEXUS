# NEXUS project state

This file is the current project snapshot. Update it when work changes a phase, a decision, or an acceptance result. Separate verified repository facts from project goals and assumptions.

## Snapshot

Reviewed December 20, 2026 on `aris/android-v1` at `baccecb2360ccc2bdb65a3b956317747787fc5da`. Base package version 2026.12.3. The personal release is in progress.

- [Run 8](https://github.com/Kartikayvashisht-21/NEXUS/actions/runs/49791436809) passed assembly, PlayDebug unit tests and package checks on `09ffb240d`. Its ZIP was 139,759,263 bytes. The extracted APK was 139,759,123 bytes with SHA-256 `3300f2ffe2a12bff6aef94766e6dfca0d02f2f8f0abff7ab59dfa3aa75cba364`. Its merged manifest includes a notification listener. The precise Play Protect reason remains unconfirmed.
- The Play source removes notification listening. The proposed changes also disable contacts, motion and calendar writes, retain optional calendar reading and normal notifications, and connect the Overview core to real tool and chat states. The third-party flavor retains its separate capability set.
- Eight offline tests passed with `python3 -B -m unittest -v test_aris_release` in `apps/android/scripts`, including disposable key recovery. Both workflow YAML files and nine Bash snippets parsed. The release audit correctly rejected the earlier debug APK. Android compilation, Android tests on this revision, release manifest and dependency checks, permanent signing, installation and phone behavior remain pending.
- The owner reports an existing Codespace Gateway, Gemini and persistent state. Inspect the live instance privately before changing, migrating or reinstalling anything. Runtime paths, uncommitted files, credentials, memory persistence and model routes have not been independently verified. No deployment, billing, WhatsApp pairing or public release occurred in this review.

## Verified repository context

- The repository contains OpenClaw Gateway, agent runtime, provider, channel, automation, memory, and Android application documentation and source areas.
- OpenClaw documents WhatsApp as an existing channel and Android as a Gateway companion application with chat and voice features.
- OpenClaw documents persistent workspace memory and existing automation capabilities.
- The repository includes Android-specific contributor guidance. Preserve it and all existing upstream `AGENTS.md` files.
- No repository-root `.devcontainer/` directory was found during this review. Verify the current Codespaces workflow during Phase 1.
- This snapshot does not establish a configured NEXUS Gateway, provider credentials, live model route, permanent host, or physical-device connection. Android branding does not establish those runtime capabilities.
- The six NEXUS documentation files are tracked under `docs/nexus/` and committed in `2e0fa2024` (`docs(nexus): record phase 1 readiness`).
- Earlier Actions failures included UI tests and separate artifact verification failures after successful assembly. Debug results predate the new release work.
- OpenClaw already supplies the Android client, Gateway, provider adapters and backup CLI. No dependency or upstream license change is part of the personal release patch.

## Phase tracking

| Phase | Status | Acceptance evidence still needed |
| --- | --- | --- |
| 0. Foundation | Documented | Six original documents tracked in `2e0fa2024` |
| 1. Gateway | Owner reports working | Successful authenticated request and rejection without authorization |
| 2. Identity and providers | Reported | Consistent A.R.I.S. identity and a fallback using authorized providers |
| 3. Memory | Reported | A synthetic fact survives restart, can be deleted, and stays private |
| 4. Voice | Pending | Phone tests in English, Hindi and Hinglish |
| 5. WhatsApp | Deferred | Phone acceptance, restricted senders and explicit send confirmation |
| 6. Coding and research | Reported | File and test results on a disposable project, verified live source |
| 7. Scheduled tasks | Reported | Single execution and notification across a controlled restart |
| 8. Android | Debug APK verified | Optimized signed release, Play Protect, phone and background checks |
| 9. Hosting | Research only | Private startup, verified recovery and no duplicate jobs |

## Next acceptance checks

1. Review and publish the non-sensitive changes on the existing branch. Use the guarded candidate workflow described in `apps/android/ARIS_SIGNING.md`. Check the merged release permissions and review the resolved dependencies. Diagnose compilation, test, assembly and audit failures independently.
2. Confirm whether a signing key exists in private storage. Verify independent recovery and pin the certificate before signing. Test on the owner's phone with Play Protect enabled.
3. Verify authenticated chat, rejected access, actual core events and voice. Confirm persistence across restarts, intentional provider fallback, consent and notification behavior. Keep WhatsApp unpaired until phone acceptance.
4. Inspect active runtime paths and make a verified, encrypted backup before moving to a private persistent host. Keep paid billing off. Retain a tested rollback.

## Update procedure

When advancing a phase, record its status, the exact tests run and their outcomes, unresolved failures, and the next authorized action. Do not mark an acceptance criterion complete because a document or test fixture exists. Record observed behavior. Keep secrets and personal data out of this status file.
