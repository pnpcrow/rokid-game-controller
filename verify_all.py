#!/usr/bin/env python3
"""Verify built Rokid Glasses APKs (zip, zipalign, apksigner v2+v3, aapt2 badging, dexdump)."""
import glob
import hashlib
import os
import subprocess
import sys

BASE = os.path.dirname(os.path.abspath(__file__))
SDK = os.environ.get("ANDROID_SDK_ROOT") or os.environ.get("ANDROID_HOME") or "/opt/android-sdk"
bt_candidates = sorted(glob.glob(os.path.join(SDK, "build-tools", "*")))
if not bt_candidates:
    print(f"ERROR: No Android build-tools found under {SDK}", file=sys.stderr)
    sys.exit(1)
BT = os.environ.get("ANDROID_BUILD_TOOLS") or bt_candidates[-1]

APKS = [
    (os.path.join(BASE, "dist", "RokidPhoto.apk"), "com.custom.rokidphoto", "사진 촬영"),
    (os.path.join(BASE, "dist", "RokidVideo.apk"), "com.custom.rokidvideo", "동영상 촬영"),
    (os.path.join(BASE, "dist", "RokidABShortcut.apk"), "com.custom.rokidshortcut", "촬영 단축키"),
]


def run(cmd):
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0:
        print(f"FAIL: {' '.join(cmd)}\n{res.stdout}\n{res.stderr}", file=sys.stderr)
        sys.exit(1)
    return res.stdout


for apk, expected_pkg, expected_label in APKS:
    print(f"=== Verifying {apk} ===")
    run(["unzip", "-tq", apk])
    run([f"{BT}/zipalign", "-c", "4", apk])

    sig_v3 = run([f"{BT}/apksigner", "verify", "--verbose", apk])
    assert "Verified using v3 scheme (APK Signature Scheme v3): true" in sig_v3, sig_v3
    sig_v2 = run([f"{BT}/apksigner", "verify", "--verbose", "--min-sdk-version", "24", "--max-sdk-version", "27", apk])
    assert "Verified using v2 scheme (APK Signature Scheme v2): true" in sig_v2, sig_v2

    badging = run([f"{BT}/aapt2", "dump", "badging", apk])
    assert f"package: name='{expected_pkg}'" in badging, badging
    assert f"application-label:'{expected_label}'" in badging, badging
    assert "launchable-activity:" in badging, badging

    xml = run([f"{BT}/aapt2", "dump", "xmltree", apk, "--file", "AndroidManifest.xml"])
    assert "com.rokid.os.sprite.assistserver" in xml, xml

    run([f"{BT}/dexdump", "-c", apk])

    sha = hashlib.sha256(open(apk, "rb").read()).hexdigest()
    print(f"  OK  pkg={expected_pkg}  label={expected_label}  sha256={sha}")

print("ALL 3 APKS PASSED EVERY VERIFICATION CHECK!")
