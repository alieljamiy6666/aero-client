#!/usr/bin/env python3
"""Aero Client (Minecraft 1.20 batch 16): 1.20's block names as this client's blocks, for block displays.

Writes desktopRuntime/resources/assets/minecraft/aero/flattening.json: {1.20 name: [1.12/Aero name, {properties}]}
for every 1.20 block whose name or default state differs here. From the structure converters' 1.20 -> 1.12 block
conversion (the same one the villages, ruins and so on were converted with), and a few more by hand.

    python3 make_flattening.py <1.20.1 assets/minecraft>
"""
import importlib
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
REG = set(json.load(open(os.path.join(HERE, "data", "aero_blocks.json"))))
COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue",
          "brown", "green", "red", "black"]
COLOR112 = {"light_gray": "silver"}
HEADS = {"skeleton_skull": 0, "wither_skeleton_skull": 1, "zombie_head": 2, "player_head": 3, "creeper_head": 4, "dragon_head": 5,
         "piglin_head": 6}

EXTRA = {"chiseled_quartz_block": ["quartz_block", {"variant": "chiseled"}], "quartz_pillar": ["quartz_block", {"variant": "lines_y"}],
         "chiseled_red_sandstone": ["red_sandstone", {"type": "chiseled_red_sandstone"}],
         "cut_red_sandstone": ["red_sandstone", {"type": "smooth_red_sandstone"}],
         "dark_prismarine": ["prismarine", {"variant": "dark_prismarine"}], "prismarine_bricks": ["prismarine", {"variant": "prismarine_bricks"}],
         "end_stone_bricks": ["end_bricks", {}], "nether_bricks": ["nether_brick", {}], "red_nether_bricks": ["red_nether_brick", {}],
         "nether_quartz_ore": ["quartz_ore", {}], "lily_pad": ["waterlily", {}], "lilac": ["double_plant", {"variant": "syringa", "half": "lower"}],
         "peony": ["double_plant", {"variant": "paeonia", "half": "lower"}], "rose_bush": ["double_plant", {"variant": "double_rose", "half": "lower"}],
         "sunflower": ["double_plant", {"variant": "sunflower", "half": "lower"}],
         "mushroom_stem": ["brown_mushroom_block", {"variant": "all_stem"}], "podzol": ["dirt", {"variant": "podzol"}],
         "red_sand": ["sand", {"variant": "red_sand"}], "powered_rail": ["golden_rail", {}], "nether_portal": ["portal", {}],
         "oak_sign": ["standing_sign", {}], "oak_wall_sign": ["wall_sign", {}], "slime_block": ["slime", {}],
         "sugar_cane": ["reeds", {}], "wet_sponge": ["sponge", {"wet": "true"}], "soul_wall_torch": ["soul_torch", {}],
         "attached_melon_stem": ["melon_stem", {"age": "7"}], "attached_pumpkin_stem": ["pumpkin_stem", {"age": "7"}],
         "light_gray_shulker_box": ["silver_shulker_box", {}],
         # (1.12's stone slabs)
         "red_sandstone_slab": ["stone_slab2", {"variant": "red_sandstone", "half": "bottom"}],
         "nether_brick_slab": ["stone_slab", {"variant": "nether_brick", "half": "bottom"}],
         "quartz_slab": ["stone_slab", {"variant": "quartz", "half": "bottom"}],
         "petrified_oak_slab": ["stone_slab", {"variant": "wood_old", "half": "bottom"}]}
for v, t in [("stone", "stone"), ("cobblestone", "cobblestone"), ("stone_bricks", "stone_brick"), ("mossy_stone_bricks", "mossy_brick"),
             ("cracked_stone_bricks", "cracked_brick"), ("chiseled_stone_bricks", "chiseled_brick")]:
    EXTRA["infested_" + v] = ["monster_egg", {"variant": t}]
for c in COLORS:
    EXTRA[c + "_concrete"] = ["concrete", {"color": COLOR112.get(c, c)}]
    EXTRA[c + "_concrete_powder"] = ["concrete_powder", {"color": COLOR112.get(c, c)}]
    EXTRA[c + "_banner"] = ["standing_banner", {}]
    EXTRA[c + "_wall_banner"] = ["wall_banner", {}]
for h in HEADS:
    EXTRA[h] = ["skull", {"facing": "up"}]
    EXTRA[h.replace("_skull", "_wall_skull").replace("_head", "_wall_head")] = ["skull", {"facing": "north"}]


def main(assets120):
    names = sorted(f[:-5] for f in os.listdir(os.path.join(assets120, "blockstates")) if f.endswith(".json"))
    mods = [importlib.import_module(m) for m in ("convert_villages", "convert_ruins", "convert_ancient_city",
                                                 "convert_ocean_structures", "convert_bastions", "convert_pillager_outpost")]
    table = {}
    for n in names:
        if n in EXTRA:
            if EXTRA[n][0] in REG:
                table[n] = EXTRA[n]
            continue
        for m in mods:
            try:
                r = m.convert_state("minecraft:" + n, {})
            except Exception:
                continue
            if r is None:
                continue
            n112, p = r[0].replace("minecraft:", ""), dict(r[1])
            if n112 != n or p:
                table[n] = [n112, p]
            break
    out = os.path.join(HERE, "..", "desktopRuntime", "resources", "assets", "minecraft", "aero", "flattening.json")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w") as f:
        json.dump(table, f, sort_keys=True, separators=(",", ":"))
    print("flattening: %d of %d 1.20 block names differ here" % (len(table), len(names)))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/home/claude/packs/mc_1201/assets/minecraft")
