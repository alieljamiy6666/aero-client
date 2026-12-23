#!/usr/bin/env python3
"""Makes "Aero Pixel", the launcher's own pixel font (site/aero-pixel.ttf).

Every letter is drawn here as a little 5x7 picture (our own design, not copied
from any game or font). Small letters use the same shapes as capitals, so it's
a titles-and-buttons font. Run it again after changing a letter:

  python3 tools/make_pixel_font.py
"""
import os

from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "site", "aero-pixel.ttf")
OUT_BOLD = os.path.join(ROOT, "site", "aero-pixel-bold.ttf")
P = 110  # one pixel, in font units (1000 per em): 7 pixels tall capitals

# each glyph: rows from the top; row 7 (if given) hangs below the line
G = {
    "A": [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "B": ["####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."],
    "C": [".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."],
    "D": ["####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    "F": ["#####", "#....", "#....", "####.", "#....", "#....", "#...."],
    "G": [".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".####"],
    "H": ["#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "I": ["###", ".#.", ".#.", ".#.", ".#.", ".#.", "###"],
    "J": ["..###", "...#.", "...#.", "...#.", "#..#.", "#..#.", ".##.."],
    "K": ["#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"],
    "L": ["#....", "#....", "#....", "#....", "#....", "#....", "#####"],
    "M": ["#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"],
    "N": ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
    "O": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "P": ["####.", "#...#", "#...#", "####.", "#....", "#....", "#...."],
    "Q": [".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"],
    "R": ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    "S": [".####", "#....", "#....", ".###.", "....#", "....#", "####."],
    "T": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    "U": ["#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "V": ["#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    "W": ["#...#", "#...#", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#."],
    "X": ["#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"],
    "Y": ["#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."],
    "Z": ["#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"],
    "0": [".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."],
    "1": [".#.", "##.", ".#.", ".#.", ".#.", ".#.", "###"],
    "2": [".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"],
    "3": ["####.", "....#", "....#", ".###.", "....#", "....#", "####."],
    "4": ["...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."],
    "5": ["#####", "#....", "####.", "....#", "....#", "#...#", ".###."],
    "6": [".###.", "#....", "#....", "####.", "#...#", "#...#", ".###."],
    "7": ["#####", "....#", "...#.", "..#..", "..#..", "..#..", "..#.."],
    "8": [".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."],
    "9": [".###.", "#...#", "#...#", ".####", "....#", "....#", ".###."],
    ".": [".", ".", ".", ".", ".", ".", "#"],
    ",": ["..", "..", "..", "..", "..", "..", ".#", "#."],
    ":": [".", ".", "#", ".", ".", "#", "."],
    ";": ["..", "..", ".#", "..", "..", ".#", "#."],
    "!": ["#", "#", "#", "#", "#", ".", "#"],
    "?": [".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#.."],
    "'": ["#", "#", ".", ".", ".", ".", "."],
    '"': ["#.#", "#.#", "...", "...", "...", "...", "..."],
    "-": ["....", "....", "....", "####", "....", "....", "...."],
    "_": [".....", ".....", ".....", ".....", ".....", ".....", ".....", "#####"],
    "/": ["....#", "....#", "...#.", "..#..", ".#...", "#....", "#...."],
    "\\": ["#....", "#....", ".#...", "..#..", "...#.", "....#", "....#"],
    "(": ["..#", ".#.", "#..", "#..", "#..", ".#.", "..#"],
    ")": ["#..", ".#.", "..#", "..#", "..#", ".#.", "#.."],
    "[": ["###", "#..", "#..", "#..", "#..", "#..", "###"],
    "]": ["###", "..#", "..#", "..#", "..#", "..#", "###"],
    "+": [".....", "..#..", "..#..", "#####", "..#..", "..#..", "....."],
    "=": [".....", ".....", "#####", ".....", "#####", ".....", "....."],
    "#": [".#.#.", ".#.#.", "#####", ".#.#.", "#####", ".#.#.", ".#.#."],
    "%": ["##..#", "##..#", "...#.", "..#..", ".#...", "#..##", "#..##"],
    "&": [".##..", "#..#.", "#.#..", ".#...", "#.#.#", "#..#.", ".##.#"],
    "*": [".....", "#.#.#", ".###.", "#####", ".###.", "#.#.#", "....."],
    "<": ["...#", "..#.", ".#..", "#...", ".#..", "..#.", "...#"],
    ">": ["#...", ".#..", "..#.", "...#", "..#.", ".#..", "#..."],
    "@": [".###.", "#...#", "#.###", "#.#.#", "#.###", "#....", ".####"],
    "$": ["..#..", ".####", "#.#..", ".###.", "..#.#", "####.", "..#.."],
    "^": [".#.", "#.#", "...", "...", "...", "...", "..."],
    "|": ["#", "#", "#", "#", "#", "#", "#"],
    "~": [".....", ".....", ".#...", "#.#.#", "...#.", ".....", "....."],
    "\u00b7": [".", ".", ".", "#", ".", ".", "."],  # middle dot
    "\u2192": [".....", "..#..", "...#.", "#####", "...#.", "..#..", "....."],  # arrow right
    "\u2190": [".....", "..#..", ".#...", "#####", ".#...", "..#..", "....."],  # arrow left
    "\u00d7": [".....", ".....", "#...#", ".#.#.", "..#..", ".#.#.", "#...#"],  # times
    "\u2026": [".....", ".....", ".....", ".....", ".....", ".....", "#.#.#"],  # ...
}
NAMES = {".": "period", ",": "comma", ":": "colon", ";": "semicolon", "!": "exclam", "?": "question", "'": "quotesingle",
         '"': "quotedbl", "-": "hyphen", "_": "underscore", "/": "slash", "\\": "backslash", "(": "parenleft", ")": "parenright",
         "[": "bracketleft", "]": "bracketright", "+": "plus", "=": "equal", "#": "numbersign", "%": "percent",
         "&": "ampersand", "*": "asterisk", "<": "less", ">": "greater", "@": "at", "$": "dollar", "^": "asciicircum",
         "|": "bar", "~": "asciitilde", "\u00b7": "periodcentered", "\u2192": "arrowright", "\u2190": "arrowleft",
         "\u00d7": "multiply", "\u2026": "ellipsis"}
for d in "0123456789":
    NAMES[d] = ["zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine"][int(d)]


def glyph_of(rows):
    pen = TTGlyphPen(None)
    for r, row in enumerate(rows):
        y0 = (6 - r) * P  # row 6 sits on the line; row 7 hangs below it
        x = 0
        while x < len(row):
            if row[x] != "#":
                x += 1
                continue
            x1 = x
            while x1 < len(row) and row[x1] == "#":
                x1 += 1
            # one run of pixels as a rectangle (clockwise, as TrueType wants)
            pen.moveTo((x * P, y0))
            pen.lineTo((x * P, y0 + P))
            pen.lineTo((x1 * P, y0 + P))
            pen.lineTo((x1 * P, y0))
            pen.closePath()
            x = x1
    return pen.glyph()


def bolder(rows):
    """The bold letters: every pixel also fills the one to its right (chunkier, for big titles)."""
    out = []
    for row in rows:
        r = row + "."
        out.append("".join("#" if r[i] == "#" or (i > 0 and r[i - 1] == "#") else "." for i in range(len(r))))
    return out


def build(out, bold):
    order = [".notdef", "space"]
    glyphs = {".notdef": glyph_of(["#####", "#...#", "#...#", "#...#", "#...#", "#...#", "#####"]), "space": TTGlyphPen(None).glyph()}
    metrics = {".notdef": (6 * P, 0), "space": (4 * P, 0)}
    cmap = {0x20: "space", 0xA0: "space"}
    for ch, rows in G.items():
        if bold:
            rows = bolder(rows)
        name = NAMES.get(ch, ch)
        order.append(name)
        glyphs[name] = glyph_of(rows)
        width = max(len(r) for r in rows)
        metrics[name] = ((width + 1) * P, 0)
        cmap[ord(ch)] = name
        if ch.isalpha():
            cmap[ord(ch.lower())] = name  # small letters look like capitals
    fb = FontBuilder(1000, isTTF=True)
    fb.setupGlyphOrder(order)
    fb.setupCharacterMap(cmap)
    fb.setupGlyf(glyphs)
    fb.setupHorizontalMetrics(metrics)
    fb.setupHorizontalHeader(ascent=880, descent=-220)
    style = "Bold" if bold else "Regular"
    fb.setupNameTable({"familyName": "Aero Pixel", "styleName": style, "uniqueFontIdentifier": "Aero Pixel " + style,
                       "fullName": "Aero Pixel " + style, "psName": "AeroPixel-" + style, "version": "Version 1.0",
                       "copyright": "Aero Pixel, made for Aero Client"})
    fb.setupOS2(sTypoAscender=880, sTypoDescender=-220, sTypoLineGap=0, usWinAscent=880, usWinDescent=220,
                sxHeight=7 * P, sCapHeight=7 * P, achVendID="AERO", usWeightClass=700 if bold else 400,
                fsSelection=0x20 if bold else 0x40)
    fb.setupPost()
    fb.font["head"].macStyle = 1 if bold else 0
    fb.save(out)
    print("wrote", out, os.path.getsize(out), "bytes,", len(G), "letters")


def main():
    build(OUT, False)
    build(OUT_BOLD, True)


if __name__ == "__main__":
    main()
