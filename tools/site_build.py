#!/usr/bin/env python3
"""Puts the Aero Launcher together with the game.

usage:
  tools/site_build.py <folder with the web build>
      The web build's index.html (the game on its own) becomes play.html, and
      the launcher (site/index.html) becomes index.html. The launcher starts
      the game in the same page: loading bar -> setup -> launcher -> Launch ->
      "Loading Eaglercraft 1.12" -> "Starting Up Eaglercraft 1.12" -> game.

  tools/site_build.py --offline-template <out.txt>
      Makes the template MakeOfflineDownload fills in: the same launcher, with
      the whole game inside the one file (${classes_js}, ${assets_epk}).

Everything the launcher needs (versions, mods, news, the Aero server address)
is put inside the page, so it works without fetching anything.
"""
import base64
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SITE = os.path.join(ROOT, "site")
RES = os.path.join(ROOT, "desktopRuntime/resources/assets/minecraft/aeroclient")


def version():
    with open(os.path.join(ROOT, "src/aeroclient/java/net/aeroclient/AeroClient.java"), encoding="utf-8") as f:
        m = re.search(r'VERSION\s*=\s*"([^"]+)"', f.read())
    return m.group(1) if m else ""


def news(limit=8):
    entries, cur = [], None
    with open(os.path.join(RES, "changelog.txt"), encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line.strip() or line.startswith("//"):
                continue
            if line.startswith("# "):
                ver, _, title = line[2:].partition("|")
                cur = {"version": ver.strip(), "title": title.strip(), "items": []}
                entries.append(cur)
            elif cur is not None and len(line) > 2 and line[0] in "+*x" and line[1] == " ":
                cur["items"].append({"kind": line[0], "text": line[2:].strip()})
    return entries[:limit]


def server():
    try:
        with open(os.path.join(RES, "server.txt"), encoding="utf-8") as f:
            url = f.read().strip()
    except OSError:
        return ""
    return url if url.startswith("https://") or url.startswith("http://localhost") else ""


def modules():
    out = subprocess.run([sys.executable, os.path.join(ROOT, "tools/modules_json.py")], capture_output=True, text=True, check=True)
    return json.loads(out.stdout)


def versions():
    with open(os.path.join(SITE, "versions.json"), encoding="utf-8") as f:
        return json.load(f)


def namespace():
    """Where the game keeps its things in the browser's storage (the launcher reads and writes some of them)."""
    with open(os.path.join(ROOT, "src/main/java/net/lax1dude/eaglercraft/EaglercraftVersion.java"), encoding="utf-8") as f:
        m = re.search(r'localStorageNamespace\s*=\s*"([^"]+)"', f.read())
    return m.group(1) if m else "_eaglercraft_1.12"


SKIN_DIR = os.path.join(ROOT, "desktopRuntime/resources/assets/eagler/skins")


def skins():
    """The game's default skins (Eaglercraft's), for the setup's skin picker and your profile picture."""
    src = os.path.join(ROOT, "src/main/java/net/lax1dude/eaglercraft/profile/DefaultSkins.java")
    with open(src, encoding="utf-8") as f:
        rows = re.findall(r'\w+\((\d+), "([^"]+)", new ResourceLocation\("eagler:skins/([^"]+)"\), SkinModel\.(\w+)\)', f.read())
    out = []
    for num, name, file, model in rows:
        path = os.path.join(SKIN_DIR, file)
        if not os.path.exists(path):
            continue
        with open(path, "rb") as f:
            png = "data:image/png;base64," + base64.b64encode(f.read()).decode("ascii")
        out.append({"id": int(num), "name": name, "model": "alex" if model == "ALEX" else "steve", "png": png})
    out.sort(key=lambda s: s["id"])
    if [s["id"] for s in out] != list(range(len(out))):
        raise SystemExit("default skins: the numbers should go 0, 1, 2, ...")
    return out


def data(boot, sizes=None, built="", key=""):
    d = {"boot": boot, "version": version(), "news": news(), "versions": versions(), "modules": modules(), "server": server(),
         "ns": namespace(), "skins": skins()}
    if sizes:
        d["sizes"] = sizes
    if key:
        d["key"] = key  # (the game files are fetched as classes.js?v=<key>, so a new release never mixes with a saved old one)
    if built:
        d["built"] = "__AERO_BUILT__"
    text = json.dumps(d, separators=(",", ":"), ensure_ascii=False)
    # safe inside a <script>, and no "${" for MakeOfflineDownload to trip over
    text = text.replace("</", "<\\/").replace("${", "$\\u007b")
    return text.replace("__AERO_BUILT__", built)


NET = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "desktopRuntime", "resources", "assets", "minecraft",
                   "aeroclient", "aeronet.js")


def net_script():
    """The built-in network (accounts without a server), so the launcher can make and log in to accounts."""
    with open(NET, encoding="utf-8") as f:
        code = f.read()
    if "</" in code or "${" in code:
        raise SystemExit("aeronet.js can't go inside the page: it has '</' or '${'")
    return "<script>\n" + code + "\n</script>"


def data_uri(name, mime="image/png"):
    with open(os.path.join(SITE, name), "rb") as f:
        return "data:" + mime + ";base64," + base64.b64encode(f.read()).decode("ascii")


def launcher():
    with open(os.path.join(SITE, "index.html"), encoding="utf-8") as f:
        return f.read()


def web(out):
    game = os.path.join(out, "index.html")
    if os.path.exists(game):
        shutil.move(game, os.path.join(out, "play.html"))
    for name in ("logo.png", "emblem.png", "versions.json", "aero-pixel.ttf", "aero-pixel-bold.ttf", "manifest.webmanifest",
                 "icon-192.png", "icon-512.png", "icon-maskable-512.png", "apple-icon-180.png"):
        shutil.copy(os.path.join(SITE, name), os.path.join(out, name))
    sizes = {}
    digest = hashlib.sha1()
    for key, name in (("classes", "classes.js"), ("assets", "assets.epk")):
        p = os.path.join(out, name)
        if os.path.exists(p):
            sizes[key] = os.path.getsize(p)
            with open(p, "rb") as f:
                for chunk in iter(lambda: f.read(1 << 20), b""):
                    digest.update(chunk)
    build_key = re.sub(r"[^0-9A-Za-z.]", "", version()) + "-" + digest.hexdigest()[:10]
    # install as an app: the helper that keeps the game for playing with no internet
    with open(os.path.join(SITE, "sw.js"), encoding="utf-8") as f:
        sw = f.read()
    with open(os.path.join(out, "sw.js"), "w", encoding="utf-8") as f:
        f.write(sw.replace("__AERO_CACHE__", build_key).replace("__AERO_KEY__", build_key))
    page = launcher()
    page = page.replace("<!--AERO_DATA-->", "<script>window.AERO_DATA = " + data("web", sizes, key=build_key) + ";</script>\n" + net_script())
    page = page.replace("<!--AERO_HEAD-->", "").replace("<!--AERO_GAME-->", "")
    with open(os.path.join(out, "index.html"), "w", encoding="utf-8") as f:
        f.write(page)
    with open(os.path.join(out, "build.json"), "w", encoding="utf-8") as f:
        json.dump({"version": version(), "news": news(), "server": server(), "sizes": sizes}, f, indent=1)
    print("launcher ready in", out, "(game on its own at play.html), version", version())


OFFLINE_GAME = """<script type="text/javascript">
"use strict";
var relayId = Math.floor(Math.random() * 3);
window.eaglercraftXOpts = { container: "game_frame", worldsDB: "worlds" };
</script>
<script type="text/javascript">
"use strict";
if(typeof window !== "undefined") window.eaglercraftXClientScriptElement = document.currentScript;
${classes_js}
</script>
<script type="text/javascript">
"use strict";
window.eaglercraftXOpts.assetsURI = ${assets_epk};
</script>"""


def offline(out):
    page = launcher()
    page = page.replace("<!--AERO_DATA-->", "<script>window.AERO_DATA = " + data("offline", built="${date}") + ";</script>\n"
                        + net_script())
    # the game itself goes in <head>, so it's all ready when the launcher's loading bar finishes
    page = page.replace("<!--AERO_HEAD-->", OFFLINE_GAME).replace("<!--AERO_GAME-->", "")
    page = page.replace('src="logo.png"', 'src="' + data_uri("logo.png") + '"')
    page = page.replace('src="emblem.png"', 'src="' + data_uri("emblem.png") + '"')
    page = page.replace('href="favicon.png"', 'href="' + data_uri("emblem.png") + '"')
    # the launcher's own pixel font, inside the file too
    for name in ("aero-pixel.ttf", "aero-pixel-bold.ttf"):
        if page.count('url("' + name + '")') != 1:
            raise SystemExit("offline template: expected one " + name)
        page = page.replace('url("' + name + '")', 'url("' + data_uri(name, "font/ttf") + '")')
    page = page.replace("<title>Aero Client</title>", "<title>Aero Client 1.12.2</title>")
    for key in ("${classes_js}", "${assets_epk}"):
        if page.count(key) != 1:
            raise SystemExit("offline template: expected one " + key)
    with open(out, "w", encoding="utf-8") as f:
        f.write(page)
    print("offline template with the launcher:", out)


def main():
    if len(sys.argv) == 3 and sys.argv[1] == "--offline-template":
        offline(sys.argv[2])
    elif len(sys.argv) == 2:
        web(sys.argv[1])
    else:
        print(__doc__)
        sys.exit(2)


if __name__ == "__main__":
    main()
