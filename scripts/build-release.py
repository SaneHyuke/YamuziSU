#!/usr/bin/env python3
"""Build and verify a release using the locally stored permanent OTA key."""
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
manager = root / "manager"
signing = Path.home() / ".local/share/yamuzisu/signing"
credentials = json.loads((signing / "credentials.json").read_text())
expected = (manager / "ota-signing-cert.sha256").read_text().strip()
if not re.fullmatch(r"[0-9a-f]{64}", expected):
    sys.exit("Invalid expected signing certificate fingerprint")
env = os.environ.copy()
env.update({
    "YAMUZISU_KEYSTORE_FILE": str(signing / "release.p12"),
    "YAMUZISU_STORE_PASSWORD": credentials["storePassword"],
    "YAMUZISU_KEY_ALIAS": credentials["alias"],
    "YAMUZISU_KEY_PASSWORD": credentials["keyPassword"],
})
certificate = subprocess.run([
    "keytool", "-exportcert", "-keystore", env["YAMUZISU_KEYSTORE_FILE"],
    "-alias", env["YAMUZISU_KEY_ALIAS"], "-storepass:env", "YAMUZISU_STORE_PASSWORD",
], env=env, capture_output=True, check=True).stdout
import hashlib
if hashlib.sha256(certificate).hexdigest() != expected:
    sys.exit("Local keystore does not match the permanent OTA certificate")
gradle = env.get("GRADLE") or shutil.which("gradle")
if not gradle:
    sys.exit("Gradle not found. Set GRADLE to its executable.")
subprocess.run([gradle, *sys.argv[1:], ":app:assembleRelease"], cwd=manager, env=env, check=True)
sdk = Path(env.get("ANDROID_HOME") or env.get("ANDROID_SDK_ROOT") or Path.home() / "Android/sdk")
signers = list((sdk / "build-tools").glob("*/apksigner"))
if not signers:
    sys.exit("Android SDK apksigner not found")
signer = max(signers, key=lambda p: tuple(int(n) for n in re.findall(r"\d+", p.parent.name)))
apk = manager / "app/build/outputs/apk/release/app-release.apk"
verification = subprocess.run([str(signer), "verify", "--print-certs", str(apk)],
                              capture_output=True, text=True, check=True).stdout
match = re.search(r"Signer #1 certificate SHA-256 digest: ([0-9a-f]+)", verification)
if not match or match.group(1) != expected:
    sys.exit("Built APK has an unexpected signing certificate")
version = re.search(r'(?m)^\s*versionName = "([^"]+)"', (manager / "app/build.gradle.kts").read_text()).group(1)
dist = root / "dist"
dist.mkdir(exist_ok=True)
output = dist / f"YamuziSU-Manager-v{version}.apk"
shutil.copy2(apk, output)
print(f"Verified release APK: {output}")
