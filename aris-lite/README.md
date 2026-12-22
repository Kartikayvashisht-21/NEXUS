# A.R.I.S. Lite workbench
Companion module, separate from the full OpenClaw Android project.
After review and merge into main the repository owner can run ARIS Workbench from Actions. Blank task tests a sample label change without AI. For AI edits add GEMINI_API_KEY in GitHub Actions secrets. Use a restricted key and check quotas. A task sends Main.java and the task to Gemini. Treat inputs, logs and artifacts as public. Never submit credentials as a task.

Only Main.java is edited on an ephemeral runner. Download review.patch and inspect before applying with git apply from the repo root in a separate branch. Review all changes before installation. The generated APK uses a disposable test key and cannot update your personal install. Use a test emulator. No automated merge, release or deployment. Roll back source changes by reverting the reviewed commit.

Local build: JDK 17, Android SDK 35 and build-tools 35.0.0, ANDROID_HOME set to an absolute path. Run python3 verify.py then bash build.sh in a fresh directory. For personal signing set SIGNING to your keystore path and PASS via private environment. Do not commit keys. Android 8+, test voice and intents manually.

v0.5: Developer tools can dispatch tasks with a session-only GitHub fine-grained token (NEXUS only, Actions read/write). Public status refreshes every 15 seconds while the panel is visible. Last dispatched run ID survives restart. Manual submissions on GitHub are separate. Test artifacts require GitHub login; do not uninstall your personal version to use them. Failed step hints only; no automatic repair. No release key included.
v0.7 supersedes the earlier smoke test instructions. Empty task forces a syntax failure then a deterministic repair. Live tasks permit two additional Gemini calls for detected Java compiler errors. No infrastructure retry. attempts.txt and review.patch are public artifacts. Test signing only.
