#!/usr/bin/env python3
"""
Builds the Meta Quest app (AeroClient-Quest.apk) with Meta's Bubblewrap (@meta-quest/bubblewrap-cli): an Android
app that opens the Aero Client website as a VR app on the Quest (immersive mode): tapping it shows Aero Client's logo
in VR, then the game, with no browser window. It needs the website to be up (it reads the app manifest from it), and
https://alieljamiy6666.github.io/.well-known/assetlinks.json (see quest/README.md): without it an immersive app
doesn't start. Run in CI (GitHub Actions) where Node, JDK 17 and the
Android SDK are there:

    python3 tools/quest_apk.py OUT_DIR

The signing key is quest/aero-client-quest.keystore (kept in the project on purpose, see quest/README.md), so every
new version installs over the old one.
"""
import json
import os
import re
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SITE = "https://alieljamiy6666.github.io/aero-client/"
KEY_PASSWORD = "aeroclient-quest"  # (not a secret: see quest/README.md)


def version():
    src = open(os.path.join(ROOT, "src/aeroclient/java/net/aeroclient/AeroClient.java"), encoding="utf-8").read()
    v = re.search(r'VERSION = "([0-9.]+)"', src).group(1)
    parts = [int(p) for p in v.split(".")] + [0, 0]
    return v, parts[0] * 10000 + parts[1] * 100 + parts[2]


def main():
    out = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else "quest-build")
    work = os.path.join(out, "project")
    shutil.rmtree(work, ignore_errors=True)
    os.makedirs(work)
    name, code = version()
    shutil.copy(os.path.join(ROOT, "quest/aero-client-quest.keystore"), os.path.join(work, "aero-client-quest.keystore"))
    dark = "#0B0F15"
    twa = {
        "packageId": "io.github.alieljamiy6666.aeroclient",
        "host": "alieljamiy6666.github.io",
        "name": "Aero Client",
        "launcherName": "Aero Client",
        "display": "standalone",
        "orientation": "landscape",
        "themeColor": dark, "themeColorDark": dark,
        "navigationColor": dark, "navigationColorDark": dark,
        "navigationDividerColor": dark, "navigationDividerColorDark": dark,
        "backgroundColor": dark,
        "enableNotifications": False,
        "enableMicrophone": True,  # (voice calls with friends ask first, in the game)
        "startUrl": "/aero-client/?app=quest",  # (the page goes straight into VR when it sees this)
        "iconUrl": SITE + "icon-512.png",
        "maskableIconUrl": SITE + "icon-maskable-512.png",
        "splashScreenFadeOutDuration": 300,
        "signingKey": {"path": "./aero-client-quest.keystore", "alias": "aeroclient"},
        "appVersionName": name,
        "appVersionCode": code,
        "shortcuts": [],
        "generatorApp": "bubblewrap-cli",
        "webManifestUrl": SITE + "manifest.webmanifest",
        "fullScopeUrl": SITE,
        "fallbackType": "customtabs",
        "features": {},
        "alphaDependencies": {"enabled": False},
        "enableSiteSettingsShortcut": False,
        "isChromeOSOnly": False,
        "isMetaQuest": True,
        "horizonOSAppMode": "immersive",  # a VR app: straight into VR when you tap it (no window)
        "minSdkVersion": 23,
        "fingerprints": [],
        "additionalTrustedOrigins": [],
        "retainedBundles": [],
    }
    with open(os.path.join(work, "twa-manifest.json"), "w") as f:
        json.dump(twa, f, indent=2)

    # where the JDK and Android SDK are (so Bubblewrap asks nothing)
    jdk = os.environ.get("JAVA_HOME_17_X64") or os.environ.get("JAVA_HOME")
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    cfg_dir = os.path.expanduser("~/.bubblewrap")
    os.makedirs(cfg_dir, exist_ok=True)
    with open(os.path.join(cfg_dir, "config.json"), "w") as f:
        json.dump({"jdkPath": jdk, "androidSdkPath": sdk}, f)
    print("JDK:", jdk, " Android SDK:", sdk, " version:", name, code, flush=True)

    env = dict(os.environ, BUBBLEWRAP_KEYSTORE_PASSWORD=KEY_PASSWORD, BUBBLEWRAP_KEY_PASSWORD=KEY_PASSWORD)
    nothing = subprocess.DEVNULL  # (no one to answer questions: a question stops it instead of waiting)
    subprocess.run(["bubblewrap", "update", "--skipVersionUpgrade"], cwd=work, env=env, stdin=nothing, check=True)
    # (the Android project uses mavenCentral, not the old jcenter)
    for dirpath, _dirs, files in os.walk(work):
        for fn in files:
            if fn.endswith(".gradle"):
                p = os.path.join(dirpath, fn)
                s = open(p, encoding="utf-8").read()
                s2 = s.replace("jcenter()", "mavenCentral()")
                # (Meta: a Quest web app targets Android API 32 or lower)
                s2 = re.sub(r"targetSdkVersion\s+\d+", "targetSdkVersion 32", s2)
                s2 = re.sub(r"targetSdk\s*=\s*\d+", "targetSdk = 32", s2)
                if s2 != s:
                    open(p, "w", encoding="utf-8").write(s2)
    subprocess.run(["bubblewrap", "build"], cwd=work, env=env, stdin=nothing, check=True)
    apk = os.path.join(work, "app-release-signed.apk")
    if not os.path.exists(apk):
        sys.exit("no APK was made")
    dest = os.path.join(out, "AeroClient-Quest.apk")
    shutil.copy(apk, dest)
    print("made", dest, os.path.getsize(dest), "bytes", flush=True)


if __name__ == "__main__":
    main()
