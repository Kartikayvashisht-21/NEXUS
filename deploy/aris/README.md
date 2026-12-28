# NEXUS • A.R.I.S. private gateway

For a single trusted Linux user with Python 3.10+, Node 24 and the OpenClaw CLI. This creates an independent profile at ~/.aris-nexus. It leaves the standard OpenClaw account and the development Codespace unchanged. Never commit that private directory. Keys are files readable by your Linux account. Use disk encryption, a private user account and a free-quota API key. Gemini receives prompts and search requests. Model availability, quotas and billing depend on your Google project.

## One-time setup

From this directory run:

```sh
python3 aris.py init
python3 aris.py install
python3 aris.py check
```

Enter the Gemini key only in the hidden prompt. The first init accepts ARIS_MODEL for a different supported Google model name without the google/ prefix. Subsequent init preserves existing preferences, keys and configuration. Keep this folder at its current path after installation. The user service starts on login and restarts on failure. Allow a few minutes for the first startup before checking. If systemd is absent, use python3 aris.py start in a terminal instead of install. A sleeping or powered-off host cannot serve clients. Neither mode buys hosting or keeps a Codespace awake.

## Connect the Android client

For USB, install adb on the host, authorise the trusted PC on Android, and run python3 aris.py usb. Revoke USB debugging afterwards. For private remote access use a dedicated Tailscale host with the phone on the same private network. On a host without an existing Serve route, configure tailscale serve --bg 18791 and run python3 aris.py pair. Keep Funnel off. The launcher checks readiness and rejects an endpoint that permits anonymous tool requests. Keep the setup code private. Choose Scan QR or setup code on Android. A pending request can be inspected using python3 aris.py devices. Only approve a verified request for your own phone using the same profile.

## Demo and maintenance

1. Before pairing, choose Call or message a contact. Search by name, choose a phone row, then review the dialler or message draft. Use an international number with + prefix for standard WhatsApp. Cancel without sending for a demo.
2. Ask to save a fictional favourite colour. Check ~/.aris-nexus/workspace/MEMORY.md. Start a fresh session and ask for the colour. Saved preferences and chat histories are distinct.
3. Request a current web fact. Inspect the web_search tool result and compare the source with the answer. A URL alone is insufficient evidence.
4. Run python3 -m unittest -v locally for launcher tests. Check service status with systemctl --user status aris-nexus. Stop with systemctl --user disable --now aris-nexus. Remove the dedicated Serve route with tailscale serve --https=443 off if configured for this gateway.

## ECC-inspired intelligence

The original ARIS gateway uses OpenClaw Active Memory for bounded recall in
private conversations, native Skill Workshop for proposed learned skills, and
at most two read-only research/review subagents (one level, three minutes each).
The workspace skill `aris-ecc` provides the planning, memory and review workflow.
The existing Gemini model and private profile remain in use. No Claude API key
or external ECC hooks are required.

For an existing private profile, stop the gateway, then run
`python3 aris.py upgrade` from this directory and restart the gateway using
the usual start/install process. The command validates the candidate using
OpenClaw before replacing the config and saves the original as
`openclaw.pre-ecc.json`. It preserves explicitly configured settings and
only expands the original default tool allowlist. Custom allowlists may
need manual review. The command does not overwrite memory, credentials,
SOUL.md or an existing aris-ecc workspace skill.

Try saving a fictional preference, start a new private chat and ask for it.
For learning, use `/learn drafts` to review background suggestions. Ask for
two independent research workers on a complex question and check that their
results actually arrive. Recall, reviews and workers may consume extra Gemini
quota. All require a running compatible OpenClaw gateway. Android sends chat
to the gateway and continues to use its existing native contact and voice UI.
