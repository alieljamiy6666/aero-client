#!/usr/bin/env python3
"""Aero Client version helper.

The version lives in ONE place: VERSION in
src/aeroclient/java/net/aeroclient/AeroClient.java. Everything else (the title
screen, the release name, the download names) reads it from there.

Version numbers go MAJOR.MINOR.PATCH:
  1.0.0 -> 1.0.1   a fix, nothing new           (python3 tools/version.py bump patch)
  1.0.1 -> 1.1.0   something new                (python3 tools/version.py bump minor)
  1.1.0 -> 2.0.0   a big change, like a new Minecraft version (bump major)

Commands:
  python3 tools/version.py show            prints the version
  python3 tools/version.py bump patch      raises it (or minor, major, or e.g. 1.2.3)
                                           and adds empty entries to both changelogs
  python3 tools/version.py notes FILE      used by the release job: checks that
                                           CHANGELOG.md has this version, writes the
                                           release notes to FILE, prints version=...

You don't need this script: you can also edit VERSION and CHANGELOG.md by hand
on GitHub (see docs/RELEASING.md).
"""
import datetime
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/aeroclient/java/net/aeroclient/AeroClient.java"
CHANGELOG = ROOT / "CHANGELOG.md"
INGAME = ROOT / "desktopRuntime/resources/assets/minecraft/aeroclient/changelog.txt"

VERSION_LINE = re.compile(r'(public static final String VERSION = ")(\d+\.\d+\.\d+)(";)')
SEMVER = re.compile(r"^\d+\.\d+\.\d+$")
SITE = "https://alieljamiy6666.github.io/aero-client/"


def fail(message):
    print("error: " + message, file=sys.stderr)
    sys.exit(1)


def current():
    match = VERSION_LINE.search(JAVA.read_text(encoding="utf-8"))
    if not match:
        fail("couldn't find VERSION in " + str(JAVA.relative_to(ROOT)))
    return match.group(2)


def changelog_section(version):
    """The text under '## [version]' in CHANGELOG.md, or None."""
    lines = CHANGELOG.read_text(encoding="utf-8").splitlines()
    body, inside = [], False
    for line in lines:
        heading = re.match(r"^## \[?(\d+\.\d+\.\d+)\]?", line)
        if heading:
            if inside:
                break
            inside = heading.group(1) == version
            continue
        if inside:
            if line.startswith("[") and "]: http" in line:
                continue  # link definitions at the bottom
            body.append(line)
    return "\n".join(body).strip() if inside else None


def bump(arg):
    old = current()
    major, minor, patch = (int(x) for x in old.split("."))
    if arg == "patch":
        new = f"{major}.{minor}.{patch + 1}"
    elif arg == "minor":
        new = f"{major}.{minor + 1}.0"
    elif arg == "major":
        new = f"{major + 1}.0.0"
    elif SEMVER.match(arg):
        new = arg
    else:
        fail("use patch, minor, major or a number like 1.2.3")
    if tuple(map(int, new.split("."))) <= tuple(map(int, old.split("."))):
        fail(f"{new} isn't higher than {old}")

    java = JAVA.read_text(encoding="utf-8")
    JAVA.write_text(VERSION_LINE.sub(lambda m: m.group(1) + new + m.group(3), java, count=1), encoding="utf-8")

    text = CHANGELOG.read_text(encoding="utf-8")
    first = re.search(r"^## ", text, re.M)
    entry = (f"## [{new}] - {datetime.date.today().isoformat()}\n\n"
             "### Added\n- \n\n### Changed\n- \n\n### Fixed\n- \n\n")
    text = text[:first.start()] + entry + text[first.start():] if first else text + "\n" + entry
    CHANGELOG.write_text(text, encoding="utf-8")

    ingame = INGAME.read_text(encoding="utf-8")
    first = re.search(r"^# ", ingame, re.M)
    template = (f"// Fill this in for {new}, then remove the // at the start of each line:\n"
                f"// # {new} | A short title\n// + Something new\n// * Something better\n// x A fix\n\n")
    ingame = ingame[:first.start()] + template + ingame[first.start():] if first else ingame + "\n" + template
    INGAME.write_text(ingame, encoding="utf-8")

    print(f"{old} -> {new}")
    print("Now fill in the new entries in CHANGELOG.md and")
    print("desktopRuntime/resources/assets/minecraft/aeroclient/changelog.txt (the in-game What's New).")


def notes(out):
    version = current()
    section = changelog_section(version)
    if section is None:
        fail(f"CHANGELOG.md has no '## [{version}]' entry. Add one before releasing (docs/RELEASING.md).")
    if re.search(r"^- *$", section, re.M):
        fail(f"the {version} entry in CHANGELOG.md still has empty '- ' lines. Fill them in or remove them.")
    if not re.search(rf"^# {re.escape(version)} \|", INGAME.read_text(encoding="utf-8"), re.M):
        print(f"::warning::the in-game changelog (changelog.txt) has no '# {version} |' entry, "
              "so What's New won't show this version.", file=sys.stderr)
    text = (f"**Play in your browser:** {SITE}\n\n"
            "**Offline:** download `Aero_Client_Offline.html` below and open it in Chrome, Edge, "
            "Firefox or Safari. It works without internet; you only need internet to join servers.\n\n"
            f"## What's new in {version}\n\n{section}\n")
    pathlib.Path(out).write_text(text, encoding="utf-8")
    print(f"version={version}")


def main():
    args = sys.argv[1:]
    if not args or args[0] == "show":
        print(current())
    elif args[0] == "bump" and len(args) == 2:
        bump(args[1])
    elif args[0] == "notes" and len(args) == 2:
        notes(args[1])
    else:
        print(__doc__)
        sys.exit(1)


if __name__ == "__main__":
    main()
