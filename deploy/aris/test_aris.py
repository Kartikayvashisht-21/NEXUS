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
