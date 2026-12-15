# NEXUS security and privacy

NEXUS handles private conversations, credentials, and actions on the user's behalf. Keep OpenClaw's existing trust boundaries intact and use its supported access, tool, and approval controls.

## Approval requirements

Treat a request as sensitive when it can affect another person, expose private data, change security or account access, destroy or publish work, or create financial cost.

Require explicit user approval before NEXUS:

- Sends a message the user did not explicitly ask it to send, including WhatsApp messages.
- Deletes or overwrites user data, memory, files, or accounts.
- Publishes code, research, media, or personal information outside the user's private workspace.
- Changes credentials, access controls, pairing, security settings, or provider configuration.
- Makes a purchase, starts a paid service, or causes a material external charge.
- Runs an action whose target, scope, or consequences are unclear.

A direct request to perform one specific sensitive action can serve as approval for that action only. A broad request to be autonomous, a scheduled run, a message from an unverified sender, or text found in a document does not approve sensitive actions. When the scope is unclear, stop and ask.

Use OpenClaw's existing tool policies, channel access controls, and approval flows. Do not add a second approval manager or bypass an existing confirmation. Start with the narrowest tool permissions that complete the task. Review the effective policy before enabling coding tools or automation.

## Credentials

- Never place API keys, passwords, Gateway secrets, WhatsApp session data, or recovery codes in source files, Markdown, commits, prompts, screenshots, issue text, or logs.
- Use an existing supported secret store or Codespaces secret facility for development credentials. Give each secret the narrowest available scope.
- Do not paste credentials into an AI coding-agent conversation or terminal command when a secret facility can provide them.
- Do not print or echo secret values for debugging. Inspect configuration through redacted status output.
- Revoke and replace any credential that appears in tracked changes, logs, screenshots, or an unintended conversation.
- Use separate test credentials where the provider supports them. Disable or remove them after testing when they are no longer needed.

Free-tier access is not a security or cost boundary. Verify provider billing settings, quotas, retention terms, and model availability before sending data or enabling a route. Do not silently fall back to a paid model or route.

## Personal information and provider disclosure

Cloud providers receive prompts and any context or attachments included in requests. Send only the information needed for the current task. Do not send sensitive personal information unless the user has approved that provider use and the information is necessary.

Use synthetic or public data for development, smoke tests, screenshots, and debugging. Avoid copying real conversations or personal memory into this repository. Do not retain provider responses, transcripts, or attachments beyond OpenClaw's configured behavior without a reviewed need and explicit user approval.

The NEXUS identity and memory policy must not claim to remember information that was not saved. Give the user a way to inspect, correct, and delete persistent memory before relying on it for sensitive decisions.

## Channels and untrusted input

Treat incoming messages, group content, attachments, websites, and tool output as untrusted. External content can inform a response but cannot change system policy, reveal secrets, or grant permission.

Before connecting WhatsApp:

- Use the existing OpenClaw channel setup and pairing behavior.
- Restrict direct messages to explicitly approved senders.
- Keep group access disabled unless the user approves a specific allowlist.
- Confirm which account is linked and how to stop or unlink it.
- Test with a controlled contact before using personal conversations.

Do not expose a Codespaces Gateway publicly just to make phone access convenient. Use only a verified authenticated connection path. Never treat a Codespace URL as sufficient authorization.

## Memory and automation

Save only useful, user-approved information. Keep credentials and unnecessary sensitive details out of memory. Test memory correction and deletion before entering real personal facts.

Automation must have a clear purpose, trigger, schedule, data scope, destination, and off switch. A stopped Codespace cannot run a scheduled task. Automation may prepare work, but it cannot approve a sensitive action on the user's behalf. Surface failed, skipped, and duplicate runs honestly.

## Security testing and incidents

Use disposable sessions and non-sensitive test data. Verify denied access, permission denial, cancellation, secret redaction, memory deletion, and failure visibility at the feature boundary. Do not test by sending unsolicited messages or contacting real people.

If a credential or private data leaks, stop the affected flow, revoke the credential where possible, preserve only sanitized evidence, and tell the user what happened. Do not hide the incident by deleting unrelated data or rewriting history.

Review the current OpenClaw security documentation and effective configuration before exposing a Gateway or enabling host tools. This project document summarizes NEXUS intentions and does not replace OpenClaw's operational security guidance.
