"""Private ARIS signing. Run a reviewed copy outside CI. Never pass passwords on the command line."""
import argparse
import getpass
import hashlib
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import warnings
import xml.etree.ElementTree as ET

from aris_audit import check_apk, check_manifest

ALIAS = "aris-release"
PASSWORD_ENV = "ARIS_EPHEMERAL_KEY_PASSWORD"


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def pin(text):
    value = text.strip().lower().replace(":", "")
    if not re.fullmatch("[0-9a-f]{64}", value):
        raise ValueError("A full SHA-256 fingerprint is required.")
    return value


def run(command, password=None):
    env = os.environ.copy()
    for var in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS", PASSWORD_ENV):
        env.pop(var, None)
    if password is not None:
        env[PASSWORD_ENV] = password
    result = subprocess.run(command, env=env, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                            stderr=subprocess.PIPE, check=False)
    if result.returncode:
        raise ValueError(f"{Path(command[0]).name} {command[1]} failed ({result.returncode}). Check tools, file and credentials privately.")
    return result.stdout


def require_private_path(path):
    parent = path.parent.resolve(strict=True)
    if path.is_symlink() or parent.stat().st_uid != os.getuid() or parent.stat().st_mode & 0o077:
        raise ValueError("Use an owner-only directory outside the checkout without symlinks.")
    if any((directory / ".git").exists() for directory in [parent, *parent.parents]):
        raise ValueError("Never keep signing keys in a Git checkout.")
    if path.exists() and (not path.is_file() or path.stat().st_uid != os.getuid() or path.stat().st_mode & 0o077):
        raise ValueError("Keystore must be an owner-only regular file.")


def certificate(key, password):
    flags = ["-keystore", key, "-alias", ALIAS, "-storetype", "PKCS12", "-storepass:env", PASSWORD_ENV]
    # A certificate-only import must fail the private-key check. Discard the CSR locally.
    run(["keytool", "-certreq", *flags], password)
    return hashlib.sha256(run(["keytool", "-exportcert", *flags], password)).hexdigest()


def initialize(key, backup, password):
    for path in (key, backup):
        require_private_path(path)
        if path.exists():
            raise ValueError("Signing file already exists. Recover and verify it instead of replacing it.")
    if key.parent.samefile(backup.parent):
        raise ValueError("The backup belongs in a separate private vault.")
    if len(password) < 32 or not password.isascii() or not password.isprintable():
        raise ValueError("Use at least 32 random printable ASCII characters from a password manager.")
    with tempfile.TemporaryDirectory(dir=key.parent) as temp:
        local = Path(temp) / "aris-release.p12"
        run(["keytool", "-genkeypair", "-noprompt", "-keyalg", "RSA", "-keysize", "3072",
             "-validity", "10958", "-alias", ALIAS, "-dname", "CN=A.R.I.S. Personal",
             "-storetype", "PKCS12", "-keystore", local, "-storepass:env", PASSWORD_ENV], password)
        fingerprint = certificate(local, password)
        for path in (key, backup):
            with local.open("rb") as src, path.open("xb") as out:
                shutil.copyfileobj(src, out)
                out.flush()
                os.fsync(out.fileno())
            if digest(local) != digest(path) or certificate(path, password) != fingerprint:
                raise ValueError("Recovery copy verification failed. Preserve the original key.")
    return fingerprint


def verify_apk(apk, expected):
    report = run(["apksigner", "verify", "--verbose", "--print-certs", apk]).decode()
    signers = re.findall(r"^Signer #\d+ certificate SHA-256 digest:\s*([0-9A-Fa-f:]+)\s*$", report, re.M)
    if [pin(s) for s in signers] != [pin(expected)]:
        raise ValueError("APK signer count or certificate mismatch.")
    if not re.search(r"^Verified using v[23](?:\.\d+)? scheme .*: true\s*$", report, re.M):
        raise ValueError("No verified modern APK signature.")
    inspect(apk)


def inspect(apk):
    run(["zipalign", "-c", "-P", "16", "4", apk])
    manifest = ET.fromstring(run(["apkanalyzer", "manifest", "print", apk]))
    errors = check_manifest(manifest) + check_apk(apk)
    if errors:
        raise ValueError("\n".join(errors))
    if b"application-label:'A.R.I.S.'" not in run(["aapt", "dump", "badging", apk]).splitlines():
        raise ValueError("Unexpected app label.")


def sign(args):
    if args.output.exists() or args.output.is_symlink():
        raise ValueError("Choose a new output path.")
    require_private_path(args.key)
    if not args.key.is_file():
        raise ValueError("Private keystore missing. Restore the existing one.")
    with tempfile.TemporaryDirectory(dir=args.output.parent) as temp:
        unsigned, signed = Path(temp) / "candidate.apk", Path(temp) / "signed.apk"
        shutil.copyfile(args.candidate, unsigned)
        if digest(unsigned) != pin(args.sha256):
            raise ValueError("Candidate hash disagrees with the reviewed CI run.")
        inspect(unsigned)
        password = ask_password()
        if certificate(args.key, password) != pin(args.cert):
            raise ValueError("Keystore does not match the permanent certificate.")
        run(["apksigner", "sign", "--ks", args.key, "--ks-type", "PKCS12", "--ks-key-alias", ALIAS,
             "--ks-pass", "env:" + PASSWORD_ENV, "--key-pass", "env:" + PASSWORD_ENV,
             "--v4-signing-enabled", "false", "--out", signed, unsigned], password)
        verify_apk(signed, args.cert)
        os.link(signed, args.output)
    print("Verified APK SHA-256", digest(args.output))
    print("Signer certificate SHA-256", pin(args.cert))


def ask_password(prompt="Keystore password (hidden): "):
    if not sys.stdin.isatty():
        raise ValueError("Use a private interactive terminal.")
    with warnings.catch_warnings():
        warnings.simplefilter("error", getpass.GetPassWarning)
        try:
            return getpass.getpass(prompt)
        except getpass.GetPassWarning as error:
            raise ValueError("Cannot disable terminal echo. No password was read.") from error


def main():
    if os.environ.get("CI") or os.environ.get("GITHUB_ACTIONS"):
        raise ValueError("Signing is deliberately unavailable in CI.")
    os.umask(0o077)
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="action", required=True)
    create = sub.add_parser("init")
    create.add_argument("key", type=Path)
    create.add_argument("backup", type=Path)
    create.add_argument("--first-key-confirmed", action="store_true", required=True)
    recover = sub.add_parser("check-key")
    recover.add_argument("key", type=Path)
    recover.add_argument("--cert", required=True)
    prepare = sub.add_parser("sign")
    prepare.add_argument("key", type=Path)
    prepare.add_argument("candidate", type=Path)
    prepare.add_argument("output", type=Path)
    prepare.add_argument("--sha256", required=True)
    prepare.add_argument("--cert", required=True)
    verify = sub.add_parser("verify")
    verify.add_argument("apk", type=Path)
    verify.add_argument("--cert", required=True)
    args = parser.parse_args()
    if args.action == "init":
        password = ask_password()
        if password != ask_password("Repeat password (hidden): "):
            raise ValueError("Password confirmation failed.")
        print("Certificate SHA-256", initialize(args.key, args.backup, password))
    elif args.action == "check-key":
        require_private_path(args.key)
        if certificate(args.key, ask_password()) != pin(args.cert):
            raise ValueError("Certificate mismatch.")
        print("Private key check and certificate match succeeded.")
    elif args.action == "sign":
        sign(args)
    else:
        verify_apk(args.apk, args.cert)
        print("Verified APK SHA-256", digest(args.apk))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, ET.ParseError) as error:
        sys.exit(str(error))
