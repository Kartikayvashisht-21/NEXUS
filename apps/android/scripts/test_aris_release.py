"""Offline regression tests. The key test creates and deletes only its own temporary material."""
import os
from pathlib import Path
import secrets
import shutil
import tempfile
import unittest
import xml.etree.ElementTree as ET
import zipfile

import aris_audit as audit
import aris_sign as signer


class ManifestAuditTest(unittest.TestCase):
    def setUp(self):
        self.root = ET.fromstring(
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="ai.openclaw.app">'
            '<uses-sdk android:minSdkVersion="31" android:targetSdkVersion="36"/>'
            '<application android:allowBackup="false">'
            '<activity android:name=".MainActivity" android:exported="true"/>'
            '</application></manifest>'
        )
        self.app = self.root.find("application")
        for item in audit.REQUIRED:
            ET.SubElement(self.root, "uses-permission", {audit.ANDROID + "name": "android.permission." + item})

    def test_accepts_minimal_manifest_and_optional_calendar_read(self):
        ET.SubElement(self.root, "uses-permission", {audit.ANDROID + "name": "android.permission.READ_CALENDAR"})
        self.assertEqual(audit.check_manifest(self.root), [])

    def test_rejects_new_permissions_even_with_version_qualifier(self):
        for extra in ("READ_SMS", "READ_CONTACTS", "WRITE_CONTACTS", "ACTIVITY_RECOGNITION",
                      "WRITE_CALENDAR", "READ_CALL_LOG", "ACCESS_BACKGROUND_LOCATION", "NEW_PRIVILEGE"):
            node = ET.SubElement(self.root, "uses-permission-sdk-23",
                                 {audit.ANDROID + "name": "android.permission." + extra})
            self.assertTrue(any(extra in error for error in audit.check_manifest(self.root)))
            self.root.remove(node)

    def test_rejects_restricted_service_even_when_private(self):
        for binding in audit.FORBIDDEN_BINDINGS:
            node = ET.SubElement(self.app, "service", {audit.ANDROID + "exported": "false",
                                                       audit.ANDROID + "permission": binding})
            self.assertTrue(audit.check_manifest(self.root))
            self.app.remove(node)

    def test_rejects_unexpected_export_and_unprotected_receiver(self):
        receiver = ET.SubElement(self.app, "receiver", {audit.ANDROID + "exported": "true",
                                                        audit.ANDROID + "name": ".Unknown"})
        self.assertTrue(audit.check_manifest(self.root))
        receiver.set(audit.ANDROID + "name", "androidx.profileinstaller.ProfileInstallReceiver")
        self.assertTrue(audit.check_manifest(self.root))
        receiver.set(audit.ANDROID + "permission", "android.permission.DUMP")
        self.assertEqual(audit.check_manifest(self.root), [])

    def test_rejects_missing_audio_debuggable_and_backup(self):
        for flag in ("allowBackup", "testOnly", "debuggable"):
            self.app.set(audit.ANDROID + flag, "true")
            self.assertTrue(audit.check_manifest(self.root))
            self.app.set(audit.ANDROID + flag, "false")
        self.root.remove(next(n for n in self.root if n.get(audit.ANDROID + "name", "").endswith("RECORD_AUDIO")))
        self.assertTrue(audit.check_manifest(self.root))

    def test_archive_checks_dex_arm64_and_keys(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "fixture.zip"
            with zipfile.ZipFile(path, "w") as archive:
                archive.writestr("AndroidManifest.xml", b"")
                archive.writestr("lib/arm64-v8a/example.so", b"")
            self.assertTrue(audit.check_apk(path))
            with zipfile.ZipFile(path, "a") as archive:
                archive.writestr("classes.dex", b"")
            self.assertEqual(audit.check_apk(path), [])
            with zipfile.ZipFile(path, "a") as archive:
                archive.writestr("lib/x86/example.so", b"")
                archive.writestr("assets/accidental.p12", b"")
            self.assertEqual(len(audit.check_apk(path)), 2)


@unittest.skipIf(os.environ.get("CI") or os.environ.get("GITHUB_ACTIONS") or not shutil.which("keytool"),
                 "Local JDK test only")
class PrivateKeyTest(unittest.TestCase):
    def test_fingerprint_and_privacy_guards(self):
        with self.assertRaises(ValueError):
            signer.pin("AB:CD")
        with tempfile.TemporaryDirectory() as tmp:
            checkout = Path(tmp)
            (checkout / ".git").mkdir()
            with self.assertRaises(ValueError):
                signer.require_private_path(checkout / "key.p12")

    def test_disposable_key_and_recovery(self):
        with tempfile.TemporaryDirectory() as tmp:
            key = Path(tmp) / "vault" / "test.p12"
            backup = Path(tmp) / "recovery" / "test.p12"
            key.parent.mkdir(mode=0o700)
            backup.parent.mkdir(mode=0o700)
            password = secrets.token_urlsafe(36)
            with self.assertRaises(ValueError):
                signer.initialize(key, backup, "short")
            with self.assertRaises(ValueError):
                signer.initialize(key, key.with_name("same-directory.p12"), password)
            original = os.umask(0o077)
            try:
                fingerprint = signer.initialize(key, backup, password)
            finally:
                os.umask(original)
            self.assertEqual(signer.digest(key), signer.digest(backup))
            with self.assertRaises(ValueError):
                signer.initialize(key, backup, password)
            key.unlink()
            signer.require_private_path(backup)
            self.assertEqual(signer.certificate(backup, password), signer.pin(fingerprint))
            with self.assertRaises(ValueError):
                signer.certificate(backup, secrets.token_urlsafe(36))


if __name__ == "__main__":
    unittest.main()
