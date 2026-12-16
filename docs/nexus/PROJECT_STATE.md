# NEXUS project state

This file is the current project snapshot. Update it when work changes a phase, a decision, or an acceptance result. Separate verified repository facts from project goals and assumptions.

## Snapshot

| Field | Current value |
| --- | --- |
| Project | NEXUS, a personal autonomous AI assistant inspired by JARVIS, FRIDAY, and EDITH |
| Repository basis | OpenClaw source repository |
| Reviewed revision | ARIS Android source checkpoint `32e1cf512` on `aris/android-v1` (OpenClaw base revision `ded1ff0d9`) |
| Repository package version | `2026.12.3` |
| Phase | Phase 1, Functional assistant in Codespaces; Phase 8, ARIS Android client |
| Status | Phase 1 remains unverified. The previous PlayDebug APK is available from CI run `49791436809` (139,759,263 bytes). Android source changes now disable notification-listener access in the Play personal flavor and prepare protected signing, but those changes haven't been tested or built. No ARIS release key or signed release APK exists. Gateway, provider, live model turn, and physical phone install remain unverified. |
| Runtime validation | Node `v24.22.2`, npm `11.19.1`, and pnpm `12.15.0` are installed; Node meets OpenClaw's documented Node 24 floor. No OpenClaw command or Gateway smoke test has run. The published-runtime install was not executed. |
| Hosting | Not selected. Codespaces functional testing is the next runtime milestone. |
| Provider configuration | Not established for NEXUS. Groq lists `openai/gpt-oss-120b` as a production model (131,072-token context; 65,536 max output), priced at $0.33/M input and $0.71/M output tokens. No free tier is listed. OpenClaw documents the model as `groq/openai/gpt-oss-120b`, using its official `@openclaw/groq-provider` plugin and `GROQ_API_KEY`. No key is configured and no request has been made. |
| Optional fallback | OpenClaw's provider docs list `google/gemini-3.8-flash` as stable. Google AI Studio advertises a free tier for limited models, but says free-tier content may be used to improve its products. The exact model's available tier and quota must be checked in the account before enabling it. Gemini is not configured or tested. Avoid the OpenClaw-documented `google/gemini-4-argon` default: Google's current model page says it is deprecated effective 2026-12-15 and requests route to Gemini 4 Carbon rates. |
| Published runtime | npm registry reports `openclaw@2026.12.11` as latest on 2026-12-15, with 359,800,394 bytes unpacked and Node engine `>=24.16.0 <25 || >=26.1.0`. The checkout is `2026.12.3`. The documented npm global install is the supported prebuilt route and avoids a monorepo build. `openclaw` was not on PATH; the install request was denied and was not retried. |
| Gateway security | Gateway status was not checked and no Gateway was initialized by this task. Keep it authenticated and on a private Codespaces-forwarded route; do not make a public port. Verify authorization rejection before any real use. |
| Credentials | No provider or Gateway credentials have been supplied or written. Add provider keys as Codespaces secrets (`GROQ_API_KEY` and, only if selected, `GEMINI_API_KEY`); do not paste them into chat, terminal history, or tracked files. |
| Android branding | In progress on `aris/android-v1`. The existing Android client has ARIS branding and a procedural Canvas core tied to observed app states. Previous focused regressions and the full Android unit suite passed in runs `49784423147` and `49791436809`. Those runs predate the current permission changes. The previous downloadable PlayDebug artifact is [`ARIS-v1.0.apk`](https://github.com/Kartikayvashisht-21/NEXUS/actions/runs/49791436809/artifacts/16996113454) (139,759,263 bytes). The Android SDK is absent locally. No signed release APK, phone installation, Gateway pairing, or live Gateway turn is verified. |

## Verified repository context

- The repository contains OpenClaw Gateway, agent runtime, provider, channel, automation, memory, and Android application documentation and source areas.
- OpenClaw documents WhatsApp as an existing channel and Android as a Gateway companion application with chat and voice features.
- OpenClaw documents persistent workspace memory and existing automation capabilities.
- The repository includes Android-specific contributor guidance. Preserve it and all existing upstream `AGENTS.md` files.
- No repository-root `.devcontainer/` directory was found during this review. Verify the current Codespaces workflow during Phase 1.
- This snapshot does not establish a configured NEXUS Gateway, provider credentials, live model route, permanent host, or physical-device connection. Android branding does not establish those runtime capabilities.
- The six NEXUS documentation files are tracked under `docs/nexus/` and committed in `2e0fa2024` (`docs(nexus): record phase 1 readiness`).
- The npm registry's current `latest` metadata identifies `openclaw@2026.12.11` (359,800,394 unpacked bytes). This is smaller than the repository's documented full-build peak but still a substantial published package. No `openclaw` executable was on `PATH`; installation was not performed.
- Groq's [current model catalog](https://console.groq.com/docs/models) lists `openai/gpt-oss-120b` as a production model at $0.33/M input and $0.71/M output tokens, with a 131,072-token context and 65,536-token maximum completion. The catalog does not list a free tier.
- Google's [current model list](https://ai.google.dev/gemini-api/docs/models) includes Gemini 3.8 Flash, and its [pricing page](https://ai.google.dev/gemini-api/docs/pricing) describes a limited free tier and states that free-tier content may be used to improve Google products. Model-specific free-tier eligibility and quota are account-dependent and remain unverified.
- The two failing Android Overview tests pass in GitHub Actions run `49784423147`. The first full run exposed a test selector that located the lazy Overview list through a title item disposed during scrolling; the tests now use a stable list tag. Final run `49791436809` passes `:app:assemblePlayDebug`, the full `:app:testPlayDebugUnitTest` suite, APK structure/DEX/package/ARIS-label checks, and artifact upload. Its verified `ARIS-v1.0.apk` artifact is 139,759,263 bytes. During diagnosis, the debug source set's `OpenClaw Dev` app-name override was changed to `A.R.I.S.`, and ZIP entry checks were changed to avoid quiet-grep/pipefail failures. Gateway pairing and physical installation remain unverified.
- Source checkpoint `32e1cf512` removes the notification-listener service from the Play flavor. It also gates settings, onboarding, node commands, and event forwarding. SMS, call-log, and accessibility declarations remain in the third-party flavor. They weren't present in the previously inspected PlayDebug manifest. Tests cover the variant cutover, but these current changes haven't run through Android tests or a build.
- No Android dependency or upstream signing asset changed. Existing release settings provide R8 and resource shrinking. The new Gradle property configures the PlayRelease variant to emit only `arm64-v8a`. The manual workflow `.github/workflows/aris-android-release.yml` separates `initialize` (generate and upload only a password-encrypted PKCS#12 backup) from `build` (restore the saved key, run focused tests, build, and verify the signed APK and merged manifest). It doesn't upload to Google Play or publish a GitHub Release.
- No dedicated ARIS release key or password has been generated. The `aris-signing` GitHub Actions environment isn't available to this session. Its secret lookup returned HTTP 404. The release certificate SHA-256 is pending initialization. The repository is public, so repository readers can download the encrypted backup artifact. Protect it with a high-entropy password kept outside the repository.

## Decisions recorded

- Reuse OpenClaw's existing Gateway, runtime, memory, provider adapters, automation, integrations, and mobile applications.
- Keep one NEXUS identity across configured models.
- Use cloud model APIs only, initially evaluating Groq, Gemini, and OpenRouter.
- Prove a functional assistant in Codespaces before choosing permanent hosting.
- Prefer the published npm runtime for Phase 1 over building the entire repository. The documented npm install path supports npm 11.16+ with `--allow-scripts=openclaw`; pnpm is only needed to build from source.
- The owner authorized initial ARIS branding and a personal debug APK before Phase 1 is complete. End-to-end Gateway acceptance, store signing, and public release remain separate gates.
- The owner authorized committing and pushing the non-sensitive ARIS source and signing workflow. The current instruction pauses builds and credential generation. No store upload or public release is authorized.
- Require explicit approval for sensitive actions and protect credentials and personal information.
- Phase 0 was documentation-only; no functional NEXUS implementation is established by its documents.

## Current blockers and unknowns

- Complete a localhost/private-forwarded authenticated Gateway startup and rejection test; no public Gateway port is authorized.
- For a future Groq response, add `GROQ_API_KEY` through Codespaces secrets and explicitly authorize the paid request; no live Groq call was made for this phase checkpoint.
- If a no-cost Gemini route is considered instead, verify that `google/gemini-3.8-flash` is available on the user's free tier and obtain acceptance of Google's free-tier data-use terms before sending even synthetic prompts.
- Verify the exact phone-to-Gateway connection path and restart behavior during the Codespaces smoke test.
- Decide what memory should persist in a disposable Codespace and how to inspect or delete it.
- Select the voice path and test it end to end before committing to a particular interaction design.
- Decide the WhatsApp account and approved-sender policy before linking an account.
- Choose any permanent host, budget, backup policy, and availability expectations only after Codespaces testing.
- Configure and verify an authenticated Gateway before claiming the app connects to NEXUS. Obtain separate approval for store signing or public release.
- Before signing, create and protect the `aris-signing` Actions environment, add `ARIS_ANDROID_STORE_PASSWORD` from a password manager, and follow [ARIS Android signing](../../apps/android/ARIS_SIGNING.md). After the owner resumes, initialize the key, download and privately back up the encrypted keystore, record and pin its certificate fingerprint, store the keystore as an Actions secret, then run `build`.
- Targeted Android tests and the release build remain unrun. `pnpm check:workflows` couldn't load because repository `node_modules` is absent, and no Android SDK is installed locally. Workflow YAML parsing, embedded Bash syntax, and `git diff --check` passed.

## Phase tracking

| Phase | Status | Evidence or next action |
| --- | --- | --- |
| 0. Architecture and development foundation | Complete; committed | All six documents are tracked and committed in `2e0fa2024`; `git diff --cached --check` passed before commit. |
| 1. Functional assistant in Codespaces | In progress; runtime not started | Node/npm/pnpm versions and current published package/provider references checked. Published runtime install was denied and not retried. Gateway authentication/rejection, API key setup, live response, Android access, and restart proof remain pending. No live model call was made, as selected. |
| 2. NEXUS identity and cloud model selection | Not started | Follow Phase 1; verify provider details and choose one canonical identity source. |
| 3. Persistent memory and privacy controls | Not started | Define scope and retention before storing real user information. |
| 4. Voice workflow | Not started | Validate an existing supported Android-to-Gateway voice path. |
| 5. WhatsApp channel | Not started | Set sender restrictions before linking the channel. |
| 6. Coding and research workflows | Not started | Reuse existing tools and approvals; test against synthetic or public data. |
| 7. Proactive automation | Not started | Require an explicit schedule, delivery scope, and disable path. |
| 8. Branded Android application | In progress | Reuse the existing OpenClaw client and pairing. Branding and the animated core are in the previous PlayDebug artifact. Source checkpoint `32e1cf512` disables notification-listener access in the Play flavor and prepares reusable, protected ARM64 signing. Current tests and builds are unrun. No key or signed release exists. After the owner resumes and configures the environment, follow [ARIS Android signing](../../apps/android/ARIS_SIGNING.md), then verify the APK, Play Protect result, phone installation, Gateway pairing, and a real Gateway turn. |
| 9. Permanent cloud hosting | Not started | Keep separate from Codespaces and obtain explicit cost and deployment approval. |

## Update procedure

When advancing a phase, record its status, the exact tests run and their outcomes, unresolved failures, and the next authorized action. Do not mark an acceptance criterion complete because a document or test fixture exists. Record observed behavior. Keep secrets and personal data out of this status file.
