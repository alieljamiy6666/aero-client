#!/usr/bin/env python3
"""Draws the pixel art for the Youth Center SMP featured server.

Run from the repo root:  python3 tools/make_server_art.py
Writes into desktopRuntime/resources/assets/minecraft/aeroclient/server/:

  yc_icon.png          64x64  a placeholder icon, shown only until the server's
                              real icon has loaded once (the game loads the real
                              one from the server and remembers it)
  games/<id>.png       32x32  one tile per game on the Server Info screen

Everything is drawn on a small grid (32x32 for the icon, 16x16 for the game
tiles) and then blown up 2x with hard edges, so it stays crisp pixel art.
All of it is original Aero Client / Youth Center SMP art.
"""
import os
from PIL import Image

OUT = os.path.join("desktopRuntime", "resources", "assets", "minecraft", "aeroclient", "server")


def hexc(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


class Grid:
    def __init__(self, size):
        self.size = size
        self.px = [[(0, 0, 0, 0) for _ in range(size)] for _ in range(size)]

    def put(self, x, y, c):
        if 0 <= x < self.size and 0 <= y < self.size:
            self.px[y][x] = hexc(c) if isinstance(c, str) else c

    def get(self, x, y):
        return self.px[y][x]

    def stamp(self, rows, x0, y0, palette):
        """'.' is left alone; every other character is looked up in the palette."""
        for dy, row in enumerate(rows):
            for dx, ch in enumerate(row):
                if ch != ".":
                    self.put(x0 + dx, y0 + dy, palette[ch])

    def save(self, path, scale):
        img = Image.new("RGBA", (self.size, self.size))
        img.putdata([c for row in self.px for c in row])
        img = img.resize((self.size * scale, self.size * scale), Image.NEAREST)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        img.save(path, optimize=True)


def inside_round(x, y, size, r):
    """True if (x, y) is inside a square with corners rounded by r pixels."""
    cx = min(max(x, r), size - 1 - r)
    cy = min(max(y, r), size - 1 - r)
    dx, dy = x - cx, y - cy
    return dx * dx + dy * dy <= r * r + r * 0.6


def tile(g, top, bottom, edge, r):
    """A rounded tile: a top-to-bottom gradient with a 1-pixel border."""
    n = g.size
    t, b, e = hexc(top), hexc(bottom), hexc(edge)
    for y in range(n):
        for x in range(n):
            if not inside_round(x, y, n, r):
                continue
            outer = not (inside_round(x - 1, y, n, r) and inside_round(x + 1, y, n, r)
                         and inside_round(x, y - 1, n, r) and inside_round(x, y + 1, n, r))
            g.put(x, y, e if outer else mix(t, b, y / (n - 1)))


# ------------------------------------------------------------ server icon ---

Y = ["##.....##",
     "##.....##",
     ".##...##.",
     "..##.##..",
     "...###...",
     "...###...",
     "...###...",
     "...###...",
     "...###...",
     "...###...",
     "...###..."]

C = ["..#####..",
     ".#######.",
     "###...###",
     "##.......",
     "##.......",
     "##.......",
     "##.......",
     "##.......",
     "###...###",
     ".#######.",
     "..#####.."]

SMP = ["###.#...#.###",
       "#...##.##.#.#",
       "###.#.#.#.###",
       "..#.#...#.#..",
       "###.#...#.#.."]


def server_icon():
    g = Grid(32)
    tile(g, "#16234A", "#0A1128", "#F59E0B", 6)
    # a soft glow behind the letters
    for y in range(4, 20):
        for x in range(4, 28):
            d = ((x - 15.5) / 12.0) ** 2 + ((y - 11) / 8.0) ** 2
            if d < 1.0 and g.get(x, y)[3]:
                g.put(x, y, mix(g.get(x, y), hexc("#2B3F7A"), (1.0 - d) * 0.8))
    gold_top, gold_bottom = hexc("#FDE68A"), hexc("#F59E0B")
    for ox, letter in ((6, Y), (17, C)):
        g.stamp(letter, ox, 7, {"#": "#7C2D12"})  # shadow, one pixel down
        for dy, row in enumerate(letter):
            for dx, ch in enumerate(row):
                if ch == "#":
                    g.put(ox + dx, 6 + dy, mix(gold_top, gold_bottom, dy / 10.0))
    g.stamp(SMP, 10, 22, {"#": "#E0E7FF"})
    # a little sparkle in the corner
    g.stamp([".#.", "###", ".#."], 25, 3, {"#": "#FEF3C7"})
    g.put(26, 4, "#FFFFFF")
    return g


# ------------------------------------------------------------- game tiles ---

GRASS = {"g": "#4ADE80", "G": "#16A34A", "d": "#92400E", "D": "#78350F"}


def game_parkour():
    g = Grid(16)
    tile(g, "#7DD3FC", "#2563EB", "#1E3A8A", 3)
    g.stamp(["ggg", "dDd", "ddD"], 1, 11, GRASS)
    g.stamp(["ggg", "dDd", "ddD"], 6, 8, GRASS)
    g.stamp(["yyy", "YyY", "YYY"], 11, 5, {"y": "#FDE047", "Y": "#CA8A04"})  # the finish
    g.stamp(["h", "b", "b"], 4, 6, {"h": "#FDE68A", "b": "#1D4ED8"})  # a player mid-jump
    g.stamp(["w.", ".w"], 2, 7, {"w": "#E0F2FE"})  # motion lines
    return g


def game_bedwars():
    g = Grid(16)
    tile(g, "#B91C1C", "#7F1D1D", "#450A0A", 3)
    g.stamp(["ww........",
             "wwrrrrrrrr",
             "rrrrrrrrrr",
             "RRRRRRRRRR",
             "b........b"], 3, 7, {"w": "#F5F5F4", "r": "#EF4444", "R": "#991B1B", "b": "#78350F"})
    g.stamp(["z.", ".z"], 9, 3, {"z": "#FEE2E2"})
    g.put(12, 2, "#FCA5A5")
    return g


def game_kitpvp():
    g = Grid(16)
    tile(g, "#4B5563", "#1F2937", "#111827", 3)
    g.stamp(["s........s",
             ".s......s.",
             "..s....s..",
             "...s..s...",
             "....ss....",
             "....ss....",
             "...g..g...",
             "..h....h..",
             ".h......h."], 3, 3, {"s": "#E5E7EB", "g": "#FACC15", "h": "#92400E"})
    g.put(7, 7, "#FFFFFF")
    g.put(8, 7, "#FFFFFF")
    return g


def game_lava():
    g = Grid(16)
    tile(g, "#FDBA74", "#C2410C", "#7C2D12", 3)
    g.stamp(["pp", "pP", "pP", "pP"], 7, 4, {"p": "#78716C", "P": "#57534E"})  # the last safe pillar
    g.stamp(["..yy....yy..",
             "yyYYyyyyYYyy",
             "YYYYYYYYYYYY"], 2, 8, {"y": "#FDE047", "Y": "#F97316"})
    g.stamp(["o..o.oo.o..o", "oooooooooooo"], 2, 11, {"o": "#EA580C"})
    g.put(4, 6, "#FEF08A")
    g.put(12, 5, "#FEF08A")
    return g


def game_oneblock():
    g = Grid(16)
    tile(g, "#BAE6FD", "#38BDF8", "#0369A1", 3)
    g.stamp(["gggggg",
             "gGgggG",
             "dDdddD",
             "ddDddd",
             "dddDdd",
             "DddddD"], 5, 4, GRASS)
    g.stamp(["..ww..", "wwwwww"], 5, 12, {"w": "#E0F2FE"})  # a cloud under the floating block
    return g


def game_pillars():
    g = Grid(16)
    tile(g, "#4C1D95", "#1E1B4B", "#A78BFA", 3)
    g.stamp(["..y..", ".yyy.", "..y.."], 6, 2, {"y": "#FACC15"})
    g.stamp(["......PP......",
             "......pP......",
             "..PP..pP......",
             "..pP..pP..PP..",
             "..pP..pP..pP..",
             "..pP..pP..pP..",
             "..pP..pP..pP.."], 1, 6, {"p": "#A8A29E", "P": "#78716C"})
    return g


GAMES = {
    "parkour": game_parkour,
    "bedwars": game_bedwars,
    "kitpvp": game_kitpvp,
    "floor_is_lava": game_lava,
    "oneblock": game_oneblock,
    "pillars_of_fortune": game_pillars,
}


def main():
    server_icon().save(os.path.join(OUT, "yc_icon.png"), 2)
    for name, draw in GAMES.items():
        draw().save(os.path.join(OUT, "games", name + ".png"), 2)
    print("wrote", 1 + len(GAMES), "pictures to", OUT)


if __name__ == "__main__":
    main()
