#!/usr/bin/env python3
"""Draws Aero Client's built-in capes as animated 64x32 pixel-art PNGs.

Run from the repo root:  python3 tools/make_capes.py
Writes desktopRuntime/resources/assets/minecraft/aeroclient/capes/<id>.png

Each file is a strip of FRAMES pictures stacked top to bottom (64 wide,
32 x FRAMES tall). The game shows one after another, FRAME_MS apart, so the
cape loops smoothly. A one-frame file (64x32) is a cape that doesn't move.

In each 64x32 picture, the part people see on your back is the 10x16 "front"
at (1,1); the inside is the 10x16 at (12,1); the thin edges are at (0,1) and
(11,1); top and bottom strips are at (1,0) and (11,0). The area from (22,0) to
(46,22) is used if you wear an elytra, so it's filled too. Each design below
only draws the 10x16 front for one moment of the loop; the rest is filled in.

All designs are original Aero Client / Youth Center SMP art.
"""
import math
import os
from PIL import Image

OUT = os.path.join("desktopRuntime", "resources", "assets", "minecraft", "aeroclient", "capes")
FRAMES = 16   # pictures in one loop
FRAME_MS = 90  # keep in sync with Cape.FRAME_MS in the Java code
W, H = 10, 16

# ---------------------------------------------------------------- helpers ---

def hexc(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)

def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)

def canvas(fill):
    return [[hexc(fill) for _ in range(W)] for _ in range(H)]

def gradient(stops):
    """Top-to-bottom gradient through a list of colors."""
    g = canvas("#000000")
    cols = [hexc(c) for c in stops]
    for y in range(H):
        t = y / (H - 1) * (len(cols) - 1)
        i = min(int(t), len(cols) - 2)
        c = mix(cols[i], cols[i + 1], t - i)
        for x in range(W):
            g[y][x] = c
    return g

def border(g, color):
    c = hexc(color) if isinstance(color, str) else color
    for x in range(W):
        g[0][x] = g[H - 1][x] = c
    for y in range(H):
        g[y][0] = g[y][W - 1] = c

def put(g, x, y, color):
    if 0 <= x < W and 0 <= y < H:
        g[y][x] = hexc(color) if isinstance(color, str) else color

def stamp(g, rows, x0, y0, palette, wrap_dx=None):
    """Draws a small text picture; '.' leaves the background, other chars use the palette.
    With wrap_dx, the picture is shifted sideways and wraps around inside the border."""
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            if ch == ".":
                continue
            x = x0 + dx
            if wrap_dx is not None:
                x = 1 + (x - 1 + wrap_dx) % (W - 2)
            put(g, x, y0 + dy, palette[ch])

def shine(g, f, strength=0.55, width=1.6):
    """A light band that sweeps diagonally across the cape once per loop (skips the border)."""
    pos = -6 + (f / FRAMES) * (W + H + 12)
    for y in range(1, H - 1):
        for x in range(1, W - 1):
            d = abs((x + y * 0.6) - pos)
            if d < width:
                g[y][x] = mix(g[y][x], (255, 255, 255, 255), strength * (1 - d / width))

def wave(f, period=FRAMES, phase=0.0):
    """0..1 smooth back-and-forth, once per period frames."""
    return 0.5 - 0.5 * math.cos(2 * math.pi * (f / period + phase))

def twinkle(g, f, stars, bright, dim):
    """Stars that fade in and out at different times. stars: list of (x, y, phase 0..1)."""
    for x, y, ph in stars:
        put(g, x, y, mix(hexc(dim), hexc(bright), wave(f, FRAMES, ph)))

# letters and shapes ----------------------------------------------------------

A_BIG = [  # 8x7, left stroke 'a', right stroke 's'
    "...as...",
    "..a..s..",
    "..a..s..",
    ".a....s.",
    ".aaasss.",
    "a......s",
    "a......s",
]
A_SMALL = [  # 6x6
    "..as..",
    ".a..s.",
    "a....s",
    "aaasss",
    "a....s",
    "a....s",
]
Y = ["y.y", "y.y", ".y.", ".y.", ".y."]
C = [".yy", "y..", "y..", "y..", ".yy"]

def yc(g, x, y, color):
    stamp(g, Y, x, y, {"y": color})
    stamp(g, C, x + 4, y, {"y": color})

GRASS_BLOCK = [  # 6x6
    "gGgGgg",
    "GgGgGG",
    "dDdddD",
    "DddDdd",
    "ddDdDd",
    "dDddDd",
]
GRASS = {"g": "#4ADE80", "G": "#16A34A", "d": "#A16207", "D": "#78350F"}

# ------------------------------------------------------------- designs -----
# Each takes the frame number f (0..FRAMES-1) and returns (front, inside, edge).

def aero_classic(f):
    g = canvas("#0F1E3A")
    border(g, mix(hexc("#38BDF8"), hexc("#BAE6FD"), wave(f) * 0.6))  # the border softly glows
    stamp(g, A_BIG, 1, 2, {"a": "#E0F2FE", "s": "#7DD3FC"})
    stamp(g, ["########"], 1, 10, {"#": "#1D4ED8"})
    # the chevron climbs up a step every few frames
    lift = (f // 4) % 4
    stamp(g, ["...##...", "..#..#..", ".#....#."], 1, 12 - (1 if lift == 3 else 0), {"#": "#38BDF8"})
    shine(g, f)
    return g, "#0A1428", "#38BDF8"

def aero_sky(f):
    g = gradient(["#BAE6FD", "#38BDF8", "#0369A1"])
    border(g, "#0EA5E9")
    drift = f // 2  # clouds drift sideways and wrap around
    stamp(g, [".ww.....", "wwww...."], 1, 1, {"w": "#F8FAFC"}, wrap_dx=drift)
    stamp(g, ["......ww", ".....www"], 1, 3, {"w": "#F1F5F9"}, wrap_dx=-drift)
    stamp(g, A_SMALL, 2, 6 + (1 if (f // 4) % 2 else 0), {"a": "#FFFFFF", "s": "#E0F2FE"})  # A floats
    stamp(g, ["..w.....", ".....w..", "w......."], 1, 12, {"w": "#E0F2FE"}, wrap_dx=drift)
    return g, "#075985", "#0EA5E9"

def aero_midnight(f):
    g = gradient(["#111A33", "#0B1020", "#03050B"])
    border(g, "#312E81")
    twinkle(g, f, [(1, 1, 0.0), (8, 1, 0.3), (5, 2, 0.55), (1, 3, 0.8), (7, 3, 0.15),
                   (3, 12, 0.4), (8, 12, 0.7), (1, 13, 0.9), (7, 13, 0.25)], "#F8FAFC", "#1E293B")
    glow = wave(f)
    stamp(g, A_BIG, 1, 4, {"a": mix(hexc("#818CF8"), hexc("#E0E7FF"), glow),
                           "s": mix(hexc("#4F46E5"), hexc("#A5B4FC"), glow)})
    return g, "#05070F", "#4338CA"

def aero_sunset(f):
    g = gradient(["#FDE68A", "#FB923C", "#F43F5E", "#7C3AED"])
    border(g, "#9A3412")
    stamp(g, A_SMALL, 2, 2, {"a": "#1E1B4B", "s": "#312E81"})
    sun = mix(hexc("#FEF3C7"), hexc("#FFFFFF"), wave(f))
    stamp(g, ["..oooo..", ".oooooo.", "oooooooo"], 1, 10, {"o": sun})
    # sparkles on the water move along
    stamp(g, ["hhhhhhhh", "kkhhkkhh"], 1, 13, {"h": "#4C1D95", "k": "#2E1065"})
    for i in range(2):
        put(g, 1 + (f // 2 + i * 4) % 8, 13, "#C4B5FD")
    return g, "#5B21B6", "#9A3412"

def aero_storm(f):
    flash = f in (3, 4, 11)  # lightning strikes twice per loop
    g = gradient(["#6B7280", "#374151", "#1F2937"] if flash else ["#4B5563", "#1F2937", "#111827"])
    border(g, "#FDE047" if flash else "#6B7280")
    drift = f // 3
    stamp(g, [".cc..ccc", "cccccccc", ".CCCC.CC"], 1, 1, {"c": "#D1D5DB", "C": "#9CA3AF"}, wrap_dx=drift)
    if f in (2, 3, 4, 10, 11):
        stamp(g, ["....yy..", "...yy...", "..yy....", ".yyyyy..", "...yy...", "..yy....", ".yy.....", "y......."],
              1, 5, {"y": "#FFFFFF" if flash else "#FDE047"})
    else:
        stamp(g, ["....yy..", "...yy..."], 1, 5, {"y": "#A16207"})  # just the spark in the cloud
    return g, "#0B0F17", "#6B7280"

def aero_galaxy(f):
    g = gradient(["#1E1B4B", "#312E81", "#0F172A"])
    border(g, "#6366F1")
    twinkle(g, f, [(1, 1, 0.0), (6, 1, 0.5), (4, 2, 0.25), (8, 2, 0.75), (1, 3, 0.6),
                   (2, 12, 0.35), (7, 12, 0.85), (5, 13, 0.1), (1, 14, 0.55), (3, 14, 0.9)], "#F8FAFC", "#312E81")
    stamp(g, ["...pp...", "..pppp..", "........", "..pppp..", "...pp..."], 1, 6, {"p": "#FB923C"})
    # the ring spins: a bright spot runs along it
    stamp(g, ["rrrrrrrr"], 1, 8, {"r": "#FDE68A"})
    put(g, 1 + (f // 2) % 8, 8, "#FFFFFF")
    put(g, 3 + (f // 4) % 2, 7, "#FDBA74")
    return g, "#0B0A24", "#6366F1"

def aero_frost(f):
    g = gradient(["#F0F9FF", "#BAE6FD", "#7DD3FC"])
    border(g, "#0EA5E9")
    core = mix(hexc("#38BDF8"), hexc("#FFFFFF"), wave(f))
    stamp(g, ["...s...", ".s.s.s.", "..sss..", "sssbsss", "..sss..", ".s.s.s.", "...s..."], 2, 3,
          {"s": "#FFFFFF", "b": core})
    # snow falls and wraps from bottom to top
    for x, start in ((1, 0), (3, 5), (5, 10), (7, 3), (8, 12), (2, 8), (6, 1)):
        y = 1 + (start + f) % 14
        if not (3 <= y <= 9 and 2 <= x <= 8):
            put(g, x, y, "#FFFFFF")
    return g, "#0369A1", "#0EA5E9"

def aero_ember(f):
    g = gradient(["#0C0A09", "#1C1917", "#431407"])
    border(g, "#9A3412")
    # embers rise and wrap from top to bottom
    for x, start, col in ((2, 0, "#F97316"), (5, 4, "#FBBF24"), (7, 9, "#DC2626"), (3, 12, "#FBBF24"),
                          (8, 6, "#F97316"), (1, 2, "#DC2626"), (6, 13, "#F97316")):
        y = 1 + (start - f) % 9
        put(g, x, y, col)
    flicker = (f // 2) % 2
    stamp(g, ["...e....", "..eEe..e", ".eEEEe..", "eErrrEe.", "rrrrrrrr"] if flicker else
             ["....e...", "e.eEe...", ".eEEEe..", "eErrrEe.", "rrrrrrrr"], 1, 10,
          {"e": "#F97316", "E": "#FBBF24", "r": "#B91C1C"})
    return g, "#1C0A04", "#9A3412"

def aero_ocean(f):
    g = canvas("#164E63")
    for y, col in enumerate(["#67E8F9", "#22D3EE", "#06B6D4", "#0891B2", "#0E7490", "#155E75", "#164E63", "#083344"]):
        for row in (y * 2, y * 2 + 1):
            for x in range(W):
                g[row][x] = hexc(col)
    border(g, "#22D3EE")
    s = f // 2  # waves roll sideways, each row at its own speed
    stamp(g, ["ww...ww.", "..www..w"], 1, 4, {"w": "#ECFEFF"}, wrap_dx=s)
    stamp(g, [".ww...ww", "w..www.."], 1, 8, {"w": "#CFFAFE"}, wrap_dx=-s)
    stamp(g, ["ww...ww.", "..www..w"], 1, 12, {"w": "#A5F3FC"}, wrap_dx=s // 2)
    return g, "#082F49", "#22D3EE"

def aero_neon(f):
    g = canvas("#0A0A12")
    border(g, mix(hexc("#E879F9"), hexc("#22D3EE"), wave(f)))
    twinkle(g, f, [(1, 1, 0.0), (7, 1, 0.5), (4, 2, 0.25)], "#F0ABFC", "#3B0764")
    t = wave(f)
    stamp(g, A_SMALL, 2, 3, {"a": mix(hexc("#22D3EE"), hexc("#F0ABFC"), t), "s": mix(hexc("#67E8F9"), hexc("#E879F9"), t)})
    # the floor grid rushes toward you
    stamp(g, ["MMMMMMMM"], 1, 10, {"M": "#F0ABFC"})
    for y in range(11, 15):
        for x in range(1, 9):
            put(g, x, y, "#0A0A12")
    for x in (1, 4, 5, 8):
        for y in range(11, 15):
            put(g, x, y, "#A21CAF")
    line = 11 + (f // 4) % 4
    for x in range(1, 9):
        put(g, x, line, "#E879F9")
    return g, "#05050A", "#E879F9"

def yc_classic(f):
    g = canvas("#111827")
    border(g, "#F59E0B")
    stamp(g, ["########"], 1, 1, {"#": "#1F2937"})
    yc(g, 1, 3, "#FCD34D")
    stamp(g, GRASS_BLOCK, 2, 9, GRASS)
    shine(g, f, 0.6)
    return g, "#0B0F17", "#F59E0B"

def yc_lava(f):
    g = gradient(["#1C1917", "#292524", "#7C2D12", "#F97316", "#FDE047"])
    border(g, "#B45309")
    yc(g, 1, 1, mix(hexc("#FB923C"), hexc("#FDBA74"), wave(f)))
    stamp(g, ["pppp....", "pPpp..pp", "......pP"], 1, 7, {"p": "#57534E", "P": "#44403C"})
    s = f // 2  # the lava flows
    stamp(g, [".y..yy..", "yyyy..yy", "..yy.y.y"], 1, 12, {"y": "#FEF08A"}, wrap_dx=s)
    if f % 8 < 3:  # a bubble pops
        put(g, 1 + (f // 8 * 5 + 2) % 8, 11 - f % 8, "#FDE047")
    return g, "#431407", "#B45309"

def yc_bedwars(f):
    g = canvas("#7F1D1D")
    border(g, mix(hexc("#FCA5A5"), hexc("#FEE2E2"), wave(f)))
    yc(g, 1, 2, "#FFFFFF")
    stamp(g, ["ww......", "wwrrrrrr", "rrrrrrrr", "b......b"], 1, 9,
          {"w": "#F5F5F4", "r": "#DC2626", "b": "#78350F"})
    # little z's float up from the bed
    for i, start in enumerate((0, 8)):
        step = (f + start) % FRAMES
        if step < 8:  # just above the bed, under the letters
            put(g, 4 + i * 2 + step // 4, 8 - step // 4, "#E5E7EB" if step < 5 else "#9CA3AF")
    stamp(g, ["########"], 1, 14, {"#": "#991B1B"})
    return g, "#450A0A", "#FCA5A5"

def yc_oneblock(f):
    g = gradient(["#7DD3FC", "#38BDF8", "#0284C7"])
    border(g, "#16A34A")
    yc(g, 1, 1, "#FFFFFF")
    bob = 1 if (f // 4) % 2 else 0  # the block floats up and down
    stamp(g, GRASS_BLOCK, 2, 8 - bob, GRASS)
    put(g, 1 + (f // 2) % 8, 7, "#E0F2FE")
    return g, "#075985", "#16A34A"

def yc_parkour(f):
    g = gradient(["#BFDBFE", "#93C5FD", "#60A5FA"])
    border(g, "#2563EB")
    yc(g, 1, 1, "#1E3A8A")
    stamp(g, ["......yy", "......YY", "........", "...gg...", "...bB...", "........", "gg......", "bB......"],
          1, 7, {"g": "#4ADE80", "b": "#A16207", "B": "#78350F", "y": "#FDE047", "Y": "#CA8A04"})
    # a tiny player hops from block to block up to the gold finish
    path = [(2, 12), (2, 11), (3, 10), (4, 9), (4, 9), (5, 8), (6, 7), (7, 6),
            (7, 6), (7, 6), (7, 5), (7, 6), (7, 6), (5, 9), (3, 11), (2, 12)]
    x, y = path[f % len(path)]
    put(g, x, y - 1, "#FDE68A")  # head
    put(g, x, y, "#1D4ED8")      # body
    return g, "#1E3A8A", "#2563EB"

def yc_kitpvp(f):
    g = gradient(["#450A0A", "#7F1D1D", "#450A0A"])
    border(g, "#9CA3AF")
    yc(g, 1, 1, "#F3F4F6")
    stamp(g, ["s......s", ".s....s.", "..s..s..", "...ss...", "..g..g..", ".h....h.", "h......h"], 1, 7,
          {"s": "#E5E7EB", "g": "#FACC15", "h": "#92400E"})
    if f % 8 in (0, 1, 2):  # the swords clash: a spark at the cross
        spark = ["y.y", ".Y.", "y.y"] if f % 8 == 1 else [".y.", "yYy", ".y."]
        stamp(g, spark, 3, 9, {"y": "#FDE047", "Y": "#FFFFFF"})
    return g, "#2A0505", "#9CA3AF"

def yc_pillars(f):
    g = gradient(["#1E1B4B", "#140F33", "#0B0718"])
    border(g, "#A78BFA")
    yc(g, 1, 1, "#DDD6FE")
    star = ["...y....", "..yyy...", "...y...."] if (f // 4) % 2 == 0 else ["..y.y...", "...y....", "..y.y..."]
    stamp(g, star, 2, 6, {"y": mix(hexc("#FACC15"), hexc("#FEF9C3"), wave(f))})
    stamp(g, ["....PP..", "....pP..", ".PP.pP..", ".pP.pP.P", ".pP.pP.p", ".pP.pP.p"], 0, 9,
          {"p": "#57534E", "P": "#78716C"})
    return g, "#0B0718", "#A78BFA"

def yc_champion(f):
    g = gradient(["#1E3A8A", "#1E40AF", "#172554"])
    border(g, "#EAB308")
    yc(g, 1, 1, "#FDE047")
    stamp(g, ["g.gggg.g", "g.gGgg.g", ".ggGggg.", "..gggg..", "...gg...", "...gg...", "..gggg.."], 1, 7,
          {"g": "#FACC15", "G": "#FEF9C3"})
    shine(g, f, 0.7)
    return g, "#0F1A3D", "#EAB308"

DESIGNS = {
    "aero_classic": aero_classic, "aero_sky": aero_sky, "aero_midnight": aero_midnight,
    "aero_sunset": aero_sunset, "aero_storm": aero_storm, "aero_galaxy": aero_galaxy,
    "aero_frost": aero_frost, "aero_ember": aero_ember, "aero_ocean": aero_ocean, "aero_neon": aero_neon,
    "yc_classic": yc_classic, "yc_lava": yc_lava, "yc_bedwars": yc_bedwars, "yc_oneblock": yc_oneblock,
    "yc_parkour": yc_parkour, "yc_kitpvp": yc_kitpvp, "yc_pillars": yc_pillars, "yc_champion": yc_champion,
}

# --------------------------------------------------------------- output ---

def draw_frame(px, oy, front, inside, edge):
    inside_c, edge_c = hexc(inside), hexc(edge)
    for y in range(H):
        for x in range(W):
            px[1 + x, oy + 1 + y] = front[y][x]                       # outside (what people see)
            px[12 + x, oy + 1 + y] = mix(inside_c, front[y][x], 0.15)  # inside, darker
        px[0, oy + 1 + y] = edge_c
        px[11, oy + 1 + y] = edge_c
    for x in range(W):
        px[1 + x, oy] = edge_c
        px[11 + x, oy] = edge_c
    # elytra: the same picture stretched to 10x20 on both sides of the wing
    for y in range(20):
        for x in range(W):
            c = front[min(H - 1, y * H // 20)][x]
            px[24 + x, oy + 2 + y] = c
            px[36 + x, oy + 2 + y] = mix(inside_c, c, 0.15)
        for x in (22, 23, 34, 35):
            px[x, oy + 2 + y] = edge_c
    for x in range(W):
        for y in range(2):
            px[24 + x, oy + y] = edge_c
            px[34 + x, oy + y] = edge_c

def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in DESIGNS.items():
        img = Image.new("RGBA", (64, 32 * FRAMES), (0, 0, 0, 0))
        px = img.load()
        for f in range(FRAMES):
            front, inside, edge = fn(f)
            draw_frame(px, 32 * f, front, inside, edge)
        img.save(os.path.join(OUT, name + ".png"))
        print("wrote", name)

if __name__ == "__main__":
    main()
