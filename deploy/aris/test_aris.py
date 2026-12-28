import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from urllib.error import HTTPError
from io import BytesIO

import aris


class GatewayTests(unittest.TestCase):
    def test_reinitialising_preserves_data_and_credentials(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            old = os.umask(0o077)
            try:
                aris.setup(root, "fixture", "dummy")
                token = (root / "token").read_bytes()
                memory = root / "workspace/MEMORY.md"
                memory.write_text("blue")
                aris.setup(root, "other", "another")
                self.assertEqual(memory.read_text(), "blue")
                self.assertEqual((root / "token").read_bytes(), token)
                self.assertEqual((root / "gemini").read_text(), "dummy")
                self.assertEqual((root / "token").stat().st_mode & 0o077, 0)
                self.assertNotIn("dummy", (root / "openclaw.json").read_text())
            finally:
                os.umask(old)

    def test_workspace_only(self):
        config = aris.config(Path("/tmp/example"), "fixture")
        self.assertTrue(config["tools"]["fs"]["workspaceOnly"])
        self.assertNotIn("exec", config["tools"]["allow"])
        self.assertEqual(config["gateway"]["bind"], "loopback")

    def test_ecc_defaults_are_bounded(self):
        config = aris.config(Path("/tmp/example"), "fixture")
        self.assertEqual(config["tools"]["allow"], aris.BASE_TOOLS + aris.ECC_TOOLS)
        self.assertEqual(config["tools"]["subagents"]["tools"]["allow"], ["read", "web_search"])
        self.assertEqual(config["agents"]["defaults"]["subagents"]["maxSpawnDepth"], 1)
        entries = config["plugins"]["entries"]
        self.assertEqual(entries["active-memory"]["config"]["allowedChatTypes"], ["direct", "explicit"])
        self.assertEqual(entries["skill-workshop"]["config"]["autonomous"]["mode"], "propose")
        self.assertTrue(config["meta"]["migrations"]["skillWorkshopPlugin"])

    def test_upgrade_preserves_profile_and_is_idempotent(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            aris.setup(root, "fixture", "dummy")
            config = aris.config(root, "fixture")
            config["tools"]["allow"] = aris.BASE_TOOLS.copy()
            del config["tools"]["subagents"]
            del config["agents"]["defaults"]["subagents"]
            del config["plugins"]["entries"]["active-memory"]
            del config["plugins"]["entries"]["skill-workshop"]
            path = root / "openclaw.json"
            original = json.dumps(config)
            path.write_text(original)
            memory = root / "workspace/MEMORY.md"
            memory.write_text("fictional preference")
            soul = root / "workspace/SOUL.md"
            soul.write_text("custom persona")
            validate = unittest.mock.Mock()
            aris.upgrade(root, validate)
            validate.assert_called_once()
            self.assertEqual(json.loads(path.read_text())["tools"]["allow"], aris.BASE_TOOLS + aris.ECC_TOOLS)
            self.assertEqual((root / "openclaw.pre-ecc.json").read_text(), original)
            self.assertEqual(memory.read_text(), "fictional preference")
            self.assertEqual(soul.read_text(), "custom persona")
            self.assertEqual((root / "gemini").read_text(), "dummy")
            self.assertTrue((root / "workspace/skills/aris-ecc/SKILL.md").exists())
            aris.upgrade(root, validate)
            validate.assert_called_once()

    def test_upgrade_failure_and_custom_policy(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            aris.setup(root, "fixture", "dummy")
            config = aris.config(root, "fixture")
            config["tools"]["allow"] = ["read"]
            config["plugins"]["entries"]["active-memory"] = {"enabled": False}
            del config["plugins"]["entries"]["skill-workshop"]
            path = root / "openclaw.json"
            original = json.dumps(config)
            path.write_text(original)
            def reject(_):
                raise RuntimeError("invalid configuration")
            with self.assertRaises(RuntimeError):
                aris.upgrade(root, reject)
            self.assertEqual(path.read_text(), original)
            self.assertFalse((root / "openclaw.pre-ecc.json").exists())
            aris.upgrade(root, lambda _: None)
            updated = json.loads(path.read_text())
            self.assertEqual(updated["tools"]["allow"], ["read"])
            self.assertFalse(updated["plugins"]["entries"]["active-memory"]["enabled"])

    @staticmethod
    def response(route, content):
        stream = BytesIO(content)
        stream.geturl = lambda: aris.BASE + route
        return stream

    @patch("aris.build_opener")
    def test_requires_401(self, client):
        for result in [HTTPError("", 401, "", {}, None), BytesIO(b"{}")]:
            client.return_value.open.side_effect = [
                self.response("/healthz", b'{"ok":true}'),
                self.response("/readyz", b'{"ready":true}'), result]
            if isinstance(result, HTTPError):
                aris.check()
            else:
                with self.assertRaises(RuntimeError):
                    aris.check()

    @patch("aris.build_opener")
    def test_refuse_unready(self, client):
        client.return_value.open.side_effect = [
            self.response("/healthz", b'{"ok":true}'),
            self.response("/readyz", b'{"ready":false}')]
        with self.assertRaises(RuntimeError):
            aris.check()

    @patch("aris.sys.stdout.isatty", return_value=False)
    def test_no_setup_code_in_logs(self, _):
        with self.assertRaises(ValueError):
            aris.pair("usb")

    @patch("aris.sys.stdout.isatty", return_value=True)
    @patch("aris.check")
    @patch("aris.subprocess.check_output", return_value=b'{"BackendState":"Running","Self":{"DNSName":"host.test.ts.net."}}')
    @patch("aris.subprocess.run")
    def test_pair_private(self, run, status, check, tty):
        aris.pair("pair")
        check.assert_called_with("https://host.test.ts.net")
        run.assert_called_once_with(["openclaw", "qr", "--limited", "--url",
                                     "wss://host.test.ts.net", "--setup-code-only"], check=True)
