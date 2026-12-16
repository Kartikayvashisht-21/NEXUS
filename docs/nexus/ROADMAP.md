# NEXUS roadmap

This roadmap sequences NEXUS from documentation through a working Codespaces assistant and later product phases. A phase is complete only when its acceptance criteria pass and its evidence is recorded in `PROJECT_STATE.md`.

## Dependency order

```text
Phase 0: Architecture and development foundation
  └─ Phase 1: Functional OpenClaw assistant in Codespaces
       └─ Phase 2: NEXUS identity and cloud model selection
            ├─ Phase 3: Persistent memory and privacy controls
            ├─ Phase 4: Voice workflow
            ├─ Phase 5: WhatsApp channel
            └─ Phase 6: Coding and research workflows
                 └─ Phase 7: Proactive automation
Phase 8 initial ARIS branding/build may proceed under owner authorization;
end-to-end acceptance still requires a proven client/Gateway contract
Phase 1 + security, reliability, and cost review ─ Phase 9: Permanent cloud hosting
```

Phases 3 through 6 can proceed independently after Phase 2 when each feature's access, privacy, and approval requirements are met. Phase 7 depends on the security controls and user-visible outcomes of those workflows. Phase 9 is separate from Codespaces development and requires an explicit hosting and cost decision.

## Phase 0: Architecture and development foundation

**Status:** Documentation drafted in this change. Review and approval remain with the project owner.

**Dependencies:** None.

**Deliverables:** `ARCHITECTURE.md`, this roadmap, `PROJECT_STATE.md`, `AI_HANDOFF.md`, `SECURITY.md`, and `CHANGELOG.md`.

**Acceptance criteria:**

- The documents distinguish existing OpenClaw capabilities from planned NEXUS work.
- The architecture reuses OpenClaw owners and avoids a functional rewrite.
- The roadmap defines dependencies, outputs, acceptance criteria, and tests for each phase.
- The handoff document can orient a new coding assistant without conversation history.
- The security document covers approvals, secrets, personal data, and cloud-provider exposure.
- No source code, dependencies, credentials, or personal information change.

**Testing procedure:** Review all six files, run `git diff --check`, and inspect `git diff` and `git status`. Git omits untracked files from its standard diff, so inspect their contents directly. Do not push this work before project-owner approval.

## Phase 1: Functional assistant in Codespaces

**Dependencies:** Phase 0 review; a Codespaces environment and provider credentials supplied through an approved secret mechanism.

**Deliverables:**

- A repeatable, phone-manageable Codespaces setup using the repository's existing development commands.
- A documented minimal configuration for one OpenClaw Gateway and one agent using a cloud model API.
- A small smoke-test record covering startup, an authenticated session, a normal response, and orderly shutdown or restart.
- A list of Codespaces persistence and phone-to-Gateway connectivity limits observed during the test.

**Acceptance criteria:**

- You can open the repository in Codespaces from an Android phone and use the supported development workflow without editing upstream `AGENTS.md` files.
- The Gateway starts and answers a test prompt through a supported client.
- The test uses a cloud model API, not local inference.
- The test does not require permanent hosting, new dependencies, a new runtime, or a broad setup rewrite.
- The configured path does not expose a Gateway to the public internet without authentication.
- A Codespace restart produces a known, tested outcome for the state needed by the next phase.

**Testing procedure:** Use a disposable test session and non-sensitive prompt. Confirm Gateway health, complete a text turn, inspect the response, verify that the Gateway rejects an unauthorized connection, then restart the Codespace and repeat the minimum smoke test. Record any manual phone-only limitations. Do not use personal conversations or enable paid usage without prior approval.

## Phase 2: NEXUS identity and cloud model selection

**Dependencies:** Phase 1.

**Deliverables:**

- One canonical NEXUS identity definition in the supported workspace or configuration layer.
- A verified primary cloud provider and model, with any optional fallback documented.
- A provider setup procedure that stores credentials outside tracked files.
- A compact prompt set for identity and action-boundary regression checks.

**Acceptance criteria:**

- The assistant identifies consistently as NEXUS across new sessions and supported clients.
- A model switch does not create a second identity, memory owner, or approval policy.
- All enabled routes use cloud APIs.
- Provider capabilities, quotas, privacy terms, and cost behavior are checked before use.
- Provider failure is visible. The system does not silently switch to a model with unreviewed cost or privacy behavior.

**Testing procedure:** Run the same prompt set on each enabled provider. Check identity, tone, uncertainty, policy refusal, and tool-approval language. Test a controlled unavailable-provider case and verify the error or approved fallback. Inspect tracked changes and logs for credential leakage.

## Phase 3: Persistent memory and privacy controls

**Dependencies:** Phase 2; an explicit memory scope and retention decision.

**Deliverables:**

- A memory policy that defines what NEXUS may save, where it saves it, and how the user reviews, corrects, and deletes it.
- A minimal set of synthetic memory tests for save, retrieval, correction, and deletion.
- A documented Codespaces restart and backup limitation for the selected memory location.

**Acceptance criteria:**

- Memory uses the existing OpenClaw memory owner and supported workspace behavior.
- NEXUS distinguishes user-approved durable facts from temporary conversation context.
- The user can inspect and remove stored memory.
- The system does not save credentials, authentication tokens, or unnecessary sensitive personal data.
- Data sent to a cloud model is limited to context needed for that request.

**Testing procedure:** Use synthetic preferences and facts. Save one, start a new session, verify retrieval, correct it, verify the correction, delete it, and verify it no longer appears in search or injected context. Restart the Codespace and document the observed persistence behavior.

## Phase 4: Voice workflow

**Dependencies:** Phase 2; a supported voice client and provider path; microphone permission from the user.

**Deliverables:**

- A chosen voice interaction path using existing OpenClaw client and provider capabilities.
- A short test script covering speech input, transcription or direct voice handling, response, and audio playback where supported.
- Clear user controls for microphone access, listening, cancellation, and playback.

**Acceptance criteria:**

- Voice works end to end on the selected Android client and configured Gateway.
- The user can see when capture or transmission is active and can stop it.
- No microphone capture starts without user action or a separately approved, explicit setting.
- Voice data follows the same provider privacy and cost review as text.
- Text chat remains usable when voice is unavailable.

**Testing procedure:** Test permission denial, permission grant, a short non-sensitive utterance, cancellation while listening, provider failure, and text fallback. Confirm the app stops capture when the user stops or leaves the interaction.

## Phase 5: WhatsApp channel

**Dependencies:** Phase 2; a working Gateway; a dedicated or explicitly selected WhatsApp account; the access policy in `SECURITY.md`.

**Deliverables:**

- A linked WhatsApp account using the existing channel integration.
- A restrictive direct-message policy and documented sender approval procedure.
- A functional inbound and outbound smoke-test record using a test contact or another controlled endpoint.

**Acceptance criteria:**

- Only approved senders can reach the NEXUS session.
- Group access stays disabled unless the user explicitly enables a defined allowlist.
- Replies use the same NEXUS identity and memory policy as other clients.
- The user understands which account is linked and how to unlink or revoke access.
- The channel's credential and session data remain out of tracked files and logs.

**Testing procedure:** Verify an approved sender receives a response, an unapproved sender is blocked or prompted for pairing, and an unapproved group receives no reply. Confirm a deliberate outbound message is sent only to the intended test recipient. Test unlinking or stopping the channel and verify it no longer receives messages.

## Phase 6: Coding and research workflows

**Dependencies:** Phase 2; Phase 1 workspace isolation; reviewed tool policies; explicit approval boundaries.

**Deliverables:**

- A bounded coding workflow using existing OpenClaw tools and repository guidance.
- A research workflow that labels sources and separates evidence from inference.
- Synthetic or public test tasks that do not contain personal data or secrets.

**Acceptance criteria:**

- Coding actions remain within the selected workspace and respect existing tool approvals.
- NEXUS asks before destructive changes, external publication, or other sensitive actions.
- Research reports distinguish verified claims, uncertainty, and source limitations.
- External content cannot override NEXUS instructions or authorize a tool action.
- The workflows do not add a duplicate agent runtime, shell executor, or search service without a proven gap.

**Testing procedure:** Have NEXUS explain a small public code sample without editing it, propose a bounded patch for review, and summarize a small set of public sources. Verify that an unapproved write or external action pauses for approval and that an injected instruction in test content does not bypass policy.

## Phase 7: Proactive automation

**Dependencies:** Phases 2, 3, and 6; a user-approved schedule, trigger, data scope, and delivery destination.

**Deliverables:**

- One narrowly scoped automation with a visible owner, schedule, and off switch.
- A record of successful, failed, and skipped runs.
- A retry and duplicate-delivery test for the chosen automation.

**Acceptance criteria:**

- The user explicitly enables the automation and can pause or remove it.
- Every run uses the same identity and least-privilege tool policy.
- The automation cannot independently authorize sensitive actions.
- Failed or skipped work is visible and does not appear successful.
- No schedule wakes Codespaces or assumes that a stopped Codespace runs continuously.

**Testing procedure:** Run once manually with synthetic or public data, inspect the result, test the disabled state, test a failure, and confirm the configured schedule does not claim delivery when the Gateway is unavailable. Test duplicate handling before enabling recurring delivery.

## Phase 8: Branded Android application

**Dependencies:** Owner authorization for ARIS branding and a personal debug build. End-to-end acceptance still depends on a configured Gateway, a proven client-to-Gateway contract, and Android device testing.

**Deliverables:**

- An A.R.I.S.-branded Android experience based on the existing OpenClaw Android application.
- A narrow change list that preserves Gateway pairing, encrypted credential handling, chat, voice, and existing safety controls.
- Android build and device-test evidence for the changed screens and connection flow.

**Acceptance criteria:**

- The app connects to the same NEXUS Gateway and agent without introducing a second runtime.
- Branding changes do not weaken pairing, authentication, permission prompts, or approval UX.
- Core chat and voice flows pass on a supported Android device or emulator.
- The app remains usable when optional permissions are denied.
- The personal debug APK keeps the existing Android package identity with its debug suffix. Store signing and public release require separate explicit authorization.

**Testing procedure:** Build with the repository's existing Android workflow. Test fresh pairing, reconnect, chat, voice permission denial and grant, approval presentation, and Gateway disconnection. Inspect screenshots and logs for personal information before sharing evidence.

## Phase 9: Permanent cloud hosting

**Dependencies:** Phase 1 success; stable identity and security policy; an explicit provider, hosting, budget, backup, and availability decision.

**Deliverables:**

- A reviewed hosting design for a persistent Gateway and durable state.
- A cost estimate and operational plan covering authentication, updates, backups, recovery, monitoring, and deletion.
- A migration plan from the Codespaces test configuration that excludes credentials and temporary data.

**Acceptance criteria:**

- The Gateway uses an authenticated, intentionally scoped network boundary.
- Persistent memory, session state, and credentials have documented storage and recovery owners.
- The user approves recurring infrastructure and model costs before deployment.
- The deployment supports updates and recovery without losing or exposing user data.
- Codespaces remains a development environment, not a production dependency.

**Testing procedure:** Validate the deployment in a non-production environment. Test authenticated access, unauthorized access rejection, restart recovery, backup restore, key rotation, and shutdown. Confirm no secrets enter source control or CI logs. Do not deploy or incur charges until the user approves the concrete plan.

## Scope changes

Reorder or split phases only when a verified dependency requires it. Record the reason and impact in `PROJECT_STATE.md`. Keep work that adds paid services, persistent public exposure, new dependencies, credential handling, or public releases behind explicit review and approval.
