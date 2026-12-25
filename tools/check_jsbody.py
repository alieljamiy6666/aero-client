"""Checks the browser scripts inside the Java code (@JSBody) for things TeaVM turns into broken JavaScript.

TeaVM re-writes each @JSBody script with only the brackets it thinks it needs, so a statement that starts with a
bracketed function, like "(function () { ... })();", comes out as "function () { ... }();", which no browser runs
("Function statements require a function name"): the whole game then fails to start. That happened to the first
3.2.4 test build. Use "var name = function () { ... };" or a plain block instead.

    python3 tools/check_jsbody.py        (exit code 1 and a list if something is found)
"""
import os
import re
import sys

ROOTS = ["src/teavm/java", "src/wasm-gc-teavm/java"]


def java_strings(text, at):
    """Reads Java string literals joined by + from position at, returns (value, end)."""
    out = []
    i = at
    while True:
        while True:  # spaces, "+" and Java comments between the pieces
            while i < len(text) and text[i] in " \t\r\n+":
                i += 1
            if text.startswith("//", i):
                i = text.index("\n", i)
            elif text.startswith("/*", i):
                i = text.index("*/", i) + 2
            else:
                break
        if i >= len(text) or text[i] != '"':
            return "".join(out), i
        i += 1
        buf = []
        while text[i] != '"':
            if text[i] == "\\":
                nxt = text[i + 1]
                buf.append({"n": "\n", "t": "\t", "r": "\r", '"': '"', "'": "'", "\\": "\\"}.get(nxt, nxt))
                i += 2
            else:
                buf.append(text[i])
                i += 1
        out.append("".join(buf))
        i += 1


def scripts():
    for root in ROOTS:
        for folder, _, files in os.walk(root):
            for name in files:
                if not name.endswith(".java"):
                    continue
                path = os.path.join(folder, name)
                text = open(path, encoding="utf-8").read()
                for m in re.finditer(r"@JSBody\s*\([^)]*?script\s*=\s*", text, re.S):
                    value, _ = java_strings(text, m.end())
                    yield path, text.count("\n", 0, m.start()) + 1, value


def code_only(js):
    # blank out quoted text (the scripts here use no regex literals or template strings)
    return re.sub(r'"(?:[^"\\\n]|\\.)*"|\'(?:[^\'\\\n]|\\.)*\'', '""', js)


problems = []
count = 0
for path, line, js in scripts():
    count += 1
    code = code_only(js)
    if re.search(r"(^|[;{}])\s*\(\s*function\b", code):
        problems.append("%s:%d: a statement starts with \"(function\" (TeaVM drops the brackets)" % (path, line))
    if re.search(r"(^|[;{}])\s*\(\s*\{", code):
        problems.append("%s:%d: a statement starts with \"({\" (TeaVM drops the brackets)" % (path, line))
for p in problems:
    print(p)
print("%d browser scripts checked, %d problems" % (count, len(problems)))
sys.exit(1 if problems else 0)
