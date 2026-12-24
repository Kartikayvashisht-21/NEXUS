"""Private A.R.I.S. Linux gateway launcher. Requires OpenClaw and Python 3.10+."""
import argparse
import getpass
import json
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import sys
from urllib.error import HTTPError
from urllib.request import Request, build_opener, ProxyHandler

ROOT = Path.home() / ".aris-nexus"
PORT = 18791
BASE = f"http://127.0.0.1:{PORT}"


def config(directory, model):
    return {
        "gateway": {"mode": "local", "port": PORT, "bind": "loopback",
                    "auth": {"mode": "token", "allowTailscale": False},
                    "controlUi": {"enabled": False}},
        "agents": {"defaults": {"workspace": str(directory / "workspace"),
                                "model": {"primary": "google/" + model}}},
        "tools": {"allow": ["read", "write", "memory_search", "memory_get", "web_search"],
                  "fs": {"workspaceOnly": True}, "web": {"search": {"provider": "gemini"}}},
        "plugins": {"entries": {"google": {"config": {"webSearch": {"model": model}}}}},
    }


def create(path, data):
    try:
        with path.open("x", encoding="utf8") as stream:
            stream.write(data)
    except FileExistsError:
        pass


def setup(directory, model, key):
    if not key.strip() or any(ch.isspace() for ch in key):
        raise ValueError("Missing or invalid key")
    directory.mkdir(mode=0o700, parents=True, exist_ok=True)
    if directory.is_symlink() or directory.stat().st_mode & 0o077:
        raise ValueError("Private directory required")
    workspace = directory / "workspace"
    workspace.mkdir(mode=0o700, exist_ok=True)
    create(directory / "token", secrets.token_hex(32))
    create(directory / "gemini", key)
    create(directory / "openclaw.json", json.dumps(config(directory, model), indent=2))
    create(workspace / "MEMORY.md", "# Explicitly saved preferences\n")
    create(workspace / "SOUL.md", (Path(__file__).parent / "SOUL.md").read_text())


def check(base=BASE):
    client = build_opener(ProxyHandler({}))
    for route, field in [("/healthz", "ok"), ("/readyz", "ready")]:
        with client.open(base + route, timeout=8) as reply:
            if reply.geturl() != base + route or json.load(reply).get(field) is not True:
                raise RuntimeError("Gateway is not ready")
    try:
        with client.open(Request(base + "/tools/invoke", data=b"{}"), timeout=8):
            raise RuntimeError("Unauthenticated request accepted")
    except HTTPError as exc:
        if exc.code != 401:
            raise


def pair(host):
    if not sys.stdout.isatty():
        raise ValueError("Use a private interactive terminal")
    check()
    if host == "usb":
        subprocess.run(["adb", "reverse", f"tcp:{PORT}", f"tcp:{PORT}"], check=True)
        url = BASE.replace("http:", "ws:")
    else:
        status = json.loads(subprocess.check_output(["tailscale", "status", "--json"]))
        domain = status["Self"]["DNSName"].rstrip(".")
        if not domain.endswith(".ts.net") or status["BackendState"] != "Running":
            raise RuntimeError("Connect Tailscale first")
        check("https://" + domain)
        url = "wss://" + domain
    subprocess.run(["openclaw", "qr", "--limited", "--url", url, "--setup-code-only"], check=True)


def main():
    os.umask(0o077)
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["init", "start", "check", "usb", "pair", "devices", "install"])
    args = parser.parse_args()
    if args.action == "check":
        check()
        print("Ready. Unauthenticated tool access rejected.")
        return
    binary = shutil.which("openclaw")
    if not binary:
        raise SystemExit("OpenClaw CLI required")
    if args.action == "init":
        key = (ROOT / "gemini").read_text() if (ROOT / "gemini").exists() else (
            os.getenv("GEMINI_API_KEY") or getpass.getpass("Gemini API key (hidden): "))
        setup(ROOT, os.getenv("ARIS_MODEL", "gemini-3.5-flash-lite"), key)
    if not (ROOT / "gemini").exists():
        raise SystemExit("Run init first")
    os.environ.update(OPENCLAW_STATE_DIR=str(ROOT), OPENCLAW_CONFIG_PATH=str(ROOT / "openclaw.json"),
                      OPENCLAW_GATEWAY_PORT=str(PORT), OPENCLAW_GATEWAY_TOKEN=(ROOT / "token").read_text(),
                      GEMINI_API_KEY=(ROOT / "gemini").read_text())
    if args.action == "init":
        subprocess.run([binary, "config", "validate"], check=True)
    elif args.action == "start":
        os.execl(binary, binary, "gateway", "run", "--bind", "loopback", "--port", str(PORT))
    elif args.action == "install":
        unit = Path.home() / ".config/systemd/user/aris-nexus.service"
        unit.parent.mkdir(parents=True, exist_ok=True)
        script = Path(__file__).resolve()
        if any(ch in str(script) + binary for ch in '"%$\n\\'):
            raise ValueError("Unsupported installation path")
        unit.write_text(f"""[Unit]
Description=ARIS personal gateway
After=network-online.target
[Service]
Environment="PATH={Path(binary).parent}:/usr/local/bin:/usr/bin:/bin"
ExecStart=/usr/bin/python3 "{script}" start
Restart=on-failure
RestartSec=15
UMask=0077
[Install]
WantedBy=default.target
""")
        subprocess.run(["systemctl", "--user", "daemon-reload"], check=True)
        subprocess.run(["systemctl", "--user", "enable", "--now", unit.name], check=True)
    elif args.action == "devices":
        subprocess.run([binary, "devices", "list"], check=True)
    else:
        pair(args.action)


if __name__ == "__main__":
    main()
