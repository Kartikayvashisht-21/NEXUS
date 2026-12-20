"""Inspect an ARIS Play release using its decoded, packaged manifest and original APK."""
import re
import sys
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

PACKAGE = "ai.openclaw.app"
ANDROID = "{http://schemas.android.com/apk/res/android}"
REQUIRED = {
    "INTERNET", "RECORD_AUDIO", "POST_NOTIFICATIONS", "FOREGROUND_SERVICE",
    "FOREGROUND_SERVICE_MICROPHONE", "FOREGROUND_SERVICE_CONNECTED_DEVICE",
}
OPTIONAL = {
    "ACCESS_NETWORK_STATE", "CHANGE_NETWORK_STATE", "NEARBY_WIFI_DEVICES",
    "ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION", "CAMERA", "MODIFY_AUDIO_SETTINGS",
    "READ_CALENDAR", "WAKE_LOCK",
}
FORBIDDEN_BINDINGS = {
    "android.permission.BIND_ACCESSIBILITY_SERVICE",
    "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
    "android.permission.BIND_DEVICE_ADMIN",
    "android.accessibilityservice.AccessibilityService",
    "android.service.notification.NotificationListenerService",
}
# Exports observed in the phone manifest. A new library entry requires a review.
REVIEWED_EXPORTS = {
    ("activity", PACKAGE + ".MainActivity"): None,
    ("service", PACKAGE + ".wear.WearProxyListenerService"): None,
    ("activity", "androidx.media3.session.BluetoothValidationActivity"): "android.permission.BLUETOOTH_PRIVILEGED",
    ("receiver", "androidx.profileinstaller.ProfileInstallReceiver"): "android.permission.DUMP",
}
DEBUG_CLASSES = ("VoiceE2eService", "VoiceE2eReceiver", "OpenClawAccessibilityService",
                 "DeviceNotificationListenerService", "androidx.compose.ui.tooling.PreviewActivity")


def check_manifest(root):
    errors = []
    if root.tag != "manifest" or root.get("package") != PACKAGE:
        errors.append("Unexpected application ID")
    app = root.find("application")
    if app is None:
        return errors + ["No application"]
    if app.get(ANDROID + "debuggable", "false") != "false" or app.get(ANDROID + "testOnly", "false") != "false":
        errors.append("Debug or test build")
    if app.get(ANDROID + "allowBackup") != "false":
        errors.append("Private application backup is enabled or unspecified")
    sdk = root.find("uses-sdk")
    if sdk is None or sdk.get(ANDROID + "minSdkVersion") != "31" or sdk.get(ANDROID + "targetSdkVersion") != "36":
        errors.append("Review SDK compatibility against the ARIS baseline (31 / 36)")
    permissions = {e.get(ANDROID + "name", "") for e in root if e.tag.startswith("uses-permission")}
    allowed = {"android.permission." + p for p in REQUIRED | OPTIONAL}
    allowed.add(PACKAGE + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
    for p in sorted(permissions - allowed):
        errors.append("Unreviewed permission: " + p)
    for p in sorted(REQUIRED):
        if "android.permission." + p not in permissions:
            errors.append("Required permission absent: " + p)
    for e in app.iter():
        name = e.get(ANDROID + "name", "")
        if name.endswith(DEBUG_CLASSES) or name in FORBIDDEN_BINDINGS or e.get(ANDROID + "permission") in FORBIDDEN_BINDINGS:
            errors.append("Disallowed component or binding: " + name)
        if e.get(ANDROID + "exported") == "true":
            if name.startswith("."):
                name = PACKAGE + name
            component = (e.tag, name)
            if component not in REVIEWED_EXPORTS or e.get(ANDROID + "permission") != REVIEWED_EXPORTS[component]:
                errors.append("Unexpected export or permission: " + name)
    return errors


def check_apk(path):
    errors = []
    with zipfile.ZipFile(path) as apk:
        names = apk.namelist()
        if apk.testzip() or len(set(names)) != len(names):
            errors.append("Corrupted APK or duplicate entries")
        if "AndroidManifest.xml" not in names or "classes.dex" not in names:
            errors.append("Missing manifest or DEX")
        abis = {n.split("/")[1] for n in names if n.startswith("lib/") and n.endswith(".so")}
        if abis != {"arm64-v8a"}:
            errors.append("Unexpected native ABIs: " + ", ".join(sorted(abis)))
        if any(re.search(r"(^|/)(\.env(?:\..*)?|[^/]+\.(?:jks|keystore|p12|pfx|key))$", n, re.I) for n in names):
            errors.append("Potential private signing or environment file")
    return errors


if __name__ == "__main__":
    apk_file, manifest = map(Path, sys.argv[1:])
    findings = check_manifest(ET.parse(manifest).getroot()) + check_apk(apk_file)
    if findings:
        raise SystemExit("\n".join(findings))
    print(f"ARM64 release structure and manifest checks passed ({apk_file.stat().st_size} bytes).")
