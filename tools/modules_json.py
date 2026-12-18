#!/usr/bin/env python3
"""Lists every Aero Client module for the launcher's Browse page.

usage: tools/modules_json.py [out.json]

Reads the module classes registered in ModuleManager and pulls the name,
description and category out of each constructor's super(...) call.
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "src/aeroclient/java")
MANAGER = os.path.join(SRC, "net/aeroclient/module/ModuleManager.java")

CATEGORY_NAMES = {
    "HUD": "HUD", "PVP": "PvP", "RENDER": "Render", "PERFORMANCE": "Performance", "CHAT": "Chat",
    "UTILITY": "Utility", "COSMETICS": "Cosmetics", "MISC": "Misc", "MOVEMENT": "Movement",
}


def java_string_concat(expr):
    """Joins "a" + "b" style Java string expressions."""
    parts = re.findall(r'"((?:[^"\\]|\\.)*)"', expr)
    return "".join(p.encode("utf-8").decode("unicode_escape").encode("latin-1").decode("utf-8") for p in parts)


def find_class(name, imports):
    for imp in imports:
        if imp.endswith("." + name):
            path = os.path.join(SRC, imp.replace(".", "/") + ".java")
            if os.path.exists(path):
                return path
    for dirpath, _, files in os.walk(os.path.join(SRC, "net/aeroclient/module")):
        if name + ".java" in files:
            return os.path.join(dirpath, name + ".java")
    return None


def main():
    with open(MANAGER, encoding="utf-8") as f:
        manager = f.read()
    imports = re.findall(r"^import\s+([\w.]+);", manager, re.M)
    order = re.findall(r"register\(new (\w+)\(\)\)", manager)
    modules = []
    for cls in order:
        path = find_class(cls, imports)
        if not path:
            continue
        with open(path, encoding="utf-8") as f:
            src = f.read()
        if cls == "TestModule":
            continue  # only in test builds
        strs = r"((?:\"(?:[^\"\\]|\\.)*\"\s*\+?\s*)+)"
        m = re.search(r"super\(\s*" + strs + r",\s*" + strs + r",\s*(?:Category\.(\w+)|\d)", src, re.S)
        if not m:
            print("skipped (no super call):", cls, file=sys.stderr)
            continue
        cat = m.group(3) or "HUD"  # HUD elements don't name a category
        modules.append({
            "name": java_string_concat(m.group(1)),
            "description": java_string_concat(m.group(2)),
            "category": CATEGORY_NAMES.get(cat, cat.title()),
            "on": "enabledByDefault()" in src,
            "old": [java_string_concat(x) for x in re.findall(r'renamedFrom\(([^)]*)\)', src)[:1] for x in re.findall(r'"(?:[^"\\]|\\.)*"', x)],
        })
    out = json.dumps(modules, indent=1, ensure_ascii=False)
    if len(sys.argv) > 1:
        with open(sys.argv[1], "w", encoding="utf-8") as f:
            f.write(out)
    else:
        print(out)
    print(len(modules), "modules", file=sys.stderr)


if __name__ == "__main__":
    main()
