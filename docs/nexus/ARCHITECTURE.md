# NEXUS architecture

NEXUS is a personal autonomous AI assistant inspired by JARVIS, FRIDAY, and EDITH. This document describes the intended NEXUS product architecture, not functionality already shipped by this repository.

## Architecture decision

Build NEXUS as a branded, configured experience on top of OpenClaw. Keep OpenClaw's Gateway and agent runtime as the execution foundation. Reuse its provider adapters, memory, automation, integrations, and companion applications. Add a NEXUS-specific layer only when existing configuration, workspace instructions, skills, or supported extension points cannot meet a verified requirement.

Do not fork or replace a subsystem to change branding or defaults. Do not introduce local model inference. NEXUS calls cloud model APIs only. Start by testing the existing development workflow in GitHub Codespaces before considering a permanent host.

## System boundaries

```text
Android phone
  ├─ GitHub Codespaces in the mobile browser: edit, review, and operate the dev workspace
  └─ OpenClaw Android app: later branded NEXUS client
       │ authenticated Gateway connection
       ▼
OpenClaw Gateway in the Codespaces development environment
  ├─ One NEXUS agent identity, workspace, sessions, and permissions
  ├─ Existing channel, voice, tool, memory, and automation owners
  └─ Existing provider adapters
       │ HTTPS API requests
       ▼
Cloud model providers: initially evaluate Groq, Gemini, and OpenRouter
```

GitHub Codespaces is the first development and functional-test environment. It is not the permanent hosting plan. A Codespace can stop or be deleted, so do not treat it as durable production infrastructure. Store durable state only through existing supported OpenClaw mechanisms and verify what survives a Codespace restart before relying on it.

The Android phone has two distinct roles. Use its browser to manage the Codespace and coding-agent workflow. Use the Android app as a Gateway client when that connection is supported and safe to expose. Do not assume the Codespace is reachable from the phone without a verified, authenticated connection path.

## Ownership and reuse

| Responsibility | NEXUS approach |
| --- | --- |
| Sessions, tools, event routing, and channel connections | Reuse the OpenClaw Gateway. |
| Agent turns, tool policy, and model routing | Reuse the OpenClaw agent runtime and provider adapters. |
| Stable NEXUS name, tone, and behavior | Define one reviewed identity source in the agent workspace or supported configuration. Keep identity independent of model-specific prompts where possible. |
| Persistent memory | Reuse the existing OpenClaw workspace memory and search behavior. Define what may be remembered and how the user can inspect or remove it. |
| WhatsApp | Reuse the existing WhatsApp channel and its pairing, allowlist, and session controls. |
| Voice | Reuse available OpenClaw voice interfaces and provider integrations. Validate the full selected phone-to-Gateway-to-provider path before selecting a specific voice design. |
| Coding and research | Use existing tools, skills, and approval policies. Do not add a second tool runner or research subsystem without evidence that the existing one cannot meet the need. |
| Proactive behavior | Use existing automation facilities only after an explicit schedule, scope, and approval policy are defined. |
| Android experience | First use the existing Android app. Brand or customize it only after the Gateway workflow works and the app boundary is understood. |
| Durable hosting | Decide in a later phase after Codespaces validation. Keep hosting, backup, access, and cost decisions out of Phase 0. |

This ownership map follows the rule that one system owns each responsibility. NEXUS configuration should select or constrain existing behavior, not duplicate its state.

## Consistent assistant identity

The NEXUS identity belongs to the product configuration, not to a particular model. Store its name, stable instructions, tone, user-approved capabilities, and action boundaries in one canonical location. Keep provider-specific setup limited to model selection, credentials, and documented capability differences.

When a provider or model changes, preserve the same agent identity, workspace, memory owner, channel access rules, and approval requirements. Test identity portability with the same representative prompts on each configured model. Treat behavioral differences as compatibility findings, not as a reason to create a different NEXUS persona for every model.

Do not describe planned identity prompts, provider availability, or memory policy as already configured. Record implementation and test evidence in the project state when those decisions are made.

## Cloud model providers

NEXUS uses hosted model APIs only. Initially evaluate Groq, Gemini, and OpenRouter through OpenClaw's existing provider support. Confirm the current provider identifier, model availability, supported features, and authentication path against the checkout and provider documentation before configuration.

Prefer usable free tiers where available, but do not promise free access, stable quotas, or specific models. Provider terms and limits change. Track rate limits, privacy terms, retention, and any paid usage before enabling a model. Keep a deliberate default model and a tested fallback only when the fallback preserves the required identity and action policy.

Never put an API key in source, documentation, a prompt, or a terminal transcript. Use a supported secret mechanism and test that logs and error reports do not reveal it.

## Data flow and trust

1. A user sends a request through a supported OpenClaw client or channel.
2. The Gateway applies its existing authentication, channel access, session, and tool policies.
3. The NEXUS agent reads only the workspace context and memory permitted for that session.
4. The selected cloud provider receives the prompt and any included context or attachments.
5. The agent returns a response or proposes a tool action.
6. OpenClaw's existing tool and approval boundaries govern the action. NEXUS must not treat a model's wording as approval.

Treat inbound channel messages, attachments, search results, and other external content as untrusted input. Keep private personal information out of provider requests unless the user has chosen that use and the data is needed for the task. Use explicit approval for sensitive actions as described in `SECURITY.md`.

## Change boundary

Before adding code, identify the existing OpenClaw owner for the capability and prove the current Codespaces workflow. Prefer configuration or workspace customization first, a supported plugin or integration second, and core changes only when those options fail a documented acceptance test. Keep permanent hosting and Android rebranding as later, separately reviewable changes.
