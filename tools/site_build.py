#!/usr/bin/env python3
"""Puts the Aero Launcher together with the game for the website.

usage: tools/site_build.py <folder with the web build>

The web build's index.html (the game) becomes play.html, and the launcher in
site/ becomes index.html. build.json gets the version and the latest
"What's new" entries (from the in-game changelog) for the launcher.
"""
import json
import os
import re
import shutil
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def version():
    with open(os.path.join(ROOT, "src/aeroclient/java/net/aeroclient/AeroClient.java"), encoding="utf-8") as f:
        m = re.search(r'VERSION\s*=\s*"([^"]+)"', f.read())
    return m.group(1) if m else ""


def news(limit=8):
    path = os.path.join(ROOT, "desktopRuntime/resources/assets/minecraft/aeroclient/changelog.txt")
    entries, cur = [], None
    with open(path, encoding="utf-8") as f:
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


def main():
    out = sys.argv[1]
    game = os.path.join(out, "index.html")
    if os.path.exists(game):
        shutil.move(game, os.path.join(out, "play.html"))
    for name in os.listdir(os.path.join(ROOT, "site")):
        shutil.copy(os.path.join(ROOT, "site", name), os.path.join(out, name))
    with open(os.path.join(out, "build.json"), "w", encoding="utf-8") as f:
        json.dump({"version": version(), "news": news()}, f, indent=1)
    print("launcher ready in", out, "(game at play.html), version", version())


if __name__ == "__main__":
    main()
