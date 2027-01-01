#!/usr/bin/env python3
"""
Aero Client: generates every asset the Netherite + Minecraft 26.3 content
needs, so none of it can show up as a purple-and-black "missing" block:

* blockstates/*.json, models/block/*.json, models/item/*.json
* recipes/aero/*.json (+ recipes/eagler_recipe_loader/aero_recipes.json)
* English names in lang/en_us.lang (between the AERO markers)
* stand-in textures, made by recoloring the client's own textures
  (e.g. Netherite tools = the diamond tools in Netherite colors). A stand-in
  is only written when the file doesn't exist yet, so real 26.3 textures you
  drop in later are never overwritten (use --force-textures to remake them).

The block/item names, IDs and metadata here MUST match the Java code in
net/minecraft/block/AeroBlocks.java, net/minecraft/item/AeroItems.java and
net/minecraft/client/renderer/AeroModels.java.

Run from the repo root:  python3 tools/generate_aero_assets.py
"""

import argparse
import colorsys
import copy
import json
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "desktopRuntime", "resources", "assets", "minecraft")

# EnumDyeColor order: (metadata, getName(), getUnlocalizedName(), English, texture suffix)
COLORS = [
    (0, "white", "white", "White"), (1, "orange", "orange", "Orange"),
    (2, "magenta", "magenta", "Magenta"), (3, "light_blue", "lightBlue", "Light Blue"),
    (4, "yellow", "yellow", "Yellow"), (5, "lime", "lime", "Lime"), (6, "pink", "pink", "Pink"),
    (7, "gray", "gray", "Gray"), (8, "silver", "silver", "Light Gray"), (9, "cyan", "cyan", "Cyan"),
    (10, "purple", "purple", "Purple"), (11, "blue", "blue", "Blue"), (12, "brown", "brown", "Brown"),
    (13, "green", "green", "Green"), (14, "red", "red", "Red"), (15, "black", "black", "Black"),
]

written = {"blockstates": 0, "models": 0, "recipes": 0, "textures": 0}


# ----------------------------------------------------------------------------
# small helpers
# ----------------------------------------------------------------------------

def path(rel):
    return os.path.join(A, rel)


def read_json(rel):
    with open(path(rel)) as f:
        return json.load(f)


def write_json(rel, obj, kind):
    p = path(rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=4)
        f.write("\n")
    written[kind] += 1


def model(name, obj):
    write_json("models/block/%s.json" % name, obj, "models")


def item_model(name, obj):
    write_json("models/item/%s.json" % name, obj, "models")


def blockstate(name, obj):
    write_json("blockstates/%s.json" % name, obj, "blockstates")


def item_from_block(name, block_model=None):
    item_model(name, {"parent": "block/" + (block_model or name)})


def item_generated(name, texture, handheld=False):
    item_model(name, {"parent": "item/handheld" if handheld else "item/generated",
                      "textures": {"layer0": texture}})


def retexture(src_model, dst_model, swap):
    """Copy a vanilla block model, replacing texture names (and parent names) from `swap`."""
    js = read_json("models/block/%s.json" % src_model)
    js = copy.deepcopy(js)
    for k, v in list(js.get("textures", {}).items()):
        js["textures"][k] = swap.get(v, v)
    model(dst_model, js)


def rename_models_in_blockstate(src, dst, swap_names):
    """Copy a vanilla blockstate, renaming the models it points at."""
    js = copy.deepcopy(read_json("blockstates/%s.json" % src))

    def fix(entry):
        if isinstance(entry, list):
            for e in entry:
                fix(e)
        elif isinstance(entry, dict) and "model" in entry:
            entry["model"] = swap_names.get(entry["model"], entry["model"])

    for v in (js.get("variants") or {}).values():
        fix(v)
    for part in js.get("multipart") or []:
        fix(part.get("apply"))
    blockstate(dst, js)
    return js


# ----------------------------------------------------------------------------
# stand-in textures
# ----------------------------------------------------------------------------

FORCE = False
REAL_DIR = None  # modern assets/minecraft folder given with --real (26.3: Netherite + 26.3 blocks)
REAL120_DIR = None  # Minecraft 1.20.1 assets/minecraft folder given with --real120
# Things 1.20.1 draws with a block entity renderer that 26.3 turned into block models:
# their models/blockstates always come from 26.3.
ALWAYS_263 = ("_hanging_sign", "template_hanging_sign", "template_attached_hanging_sign",
              "template_wall_hanging_sign")


def real_src(sub, rel, force_263=False):
    """Where an official file comes from: Minecraft 1.20.1 if it has it (so 1.20 content
    looks exactly like 1.20), otherwise 26.3 (Netherite is identical in both; the
    26.3 blocks only exist there)."""
    name = os.path.basename(rel)
    if REAL120_DIR and not force_263 and not any(k in name for k in ALWAYS_263):
        p = os.path.join(REAL120_DIR, sub, rel)
        if os.path.exists(p):
            return p
    return os.path.join(REAL_DIR, sub, rel)
REAL_MANIFEST = os.path.join(HERE, "aero_real_textures.json")
MODEL_CACHE = os.path.join(HERE, "aero_models")  # Mojang models converted to 1.12, kept in the repo


def load_manifest():
    if os.path.exists(REAL_MANIFEST):
        with open(REAL_MANIFEST) as f:
            return json.load(f)
    return {}


REAL = {}


def tex_exists(rel):
    return os.path.exists(path("textures/%s.png" % rel))


def save_tex(rel, img):
    p = path("textures/%s.png" % rel)
    if rel in REAL:
        return  # a real (official) texture lives here: never replace it with a stand-in
    if os.path.exists(p) and not FORCE:
        return
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p, optimize=True)
    written["textures"] += 1


def load_tex(rel):
    """First animation frame of a texture, as RGBA."""
    img = Image.open(path("textures/%s.png" % rel)).convert("RGBA")
    w, h = img.size
    if h > w and h % w == 0:
        img = img.crop((0, 0, w, w))
    return img


def lum(r, g, b):
    return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0


def gradient(stops, t):
    t = max(0.0, min(1.0, t))
    for i in range(len(stops) - 1):
        a, b = stops[i], stops[i + 1]
        if t <= b[0]:
            f = (t - a[0]) / max(1e-6, b[0] - a[0])
            return tuple(int(round(a[1][j] + (b[1][j] - a[1][j]) * f)) for j in range(3))
    return stops[-1][1]


def hexc(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def stops_of(*cols):
    n = len(cols) - 1
    return [(i / n, hexc(c)) for i, c in enumerate(cols)]


NETHERITE = stops_of("#141016", "#221b24", "#322836", "#443848", "#5a4c5e", "#76687a")
DEBRIS = stops_of("#2a1714", "#43241f", "#5e342d", "#76453c", "#8f5a4f", "#a77768")
SCRAP = stops_of("#2e1a13", "#4b2a1f", "#68392a", "#86503b", "#a56b52", "#c08a6e")
HANDLE = stops_of("#170f0e", "#2a1b18", "#3d2822", "#52372e")
POPLAR_PLANK = stops_of("#5c5346", "#857a68", "#a89c86", "#c4b8a0", "#d9cfb9")
POPLAR_BARK = stops_of("#363528", "#5a5a47", "#868870", "#adb094", "#cdd0b6")
POPLAR_RING = stops_of("#6b604f", "#958870", "#b9ac92", "#d2c6ad")
STRIPPED = stops_of("#8c7e64", "#ad9f83", "#c7baa0", "#ddd2bb")
STRAW = stops_of("#6e5a1c", "#a68b2c", "#cdb246", "#e8d36a", "#f5e69a")
SHELF = stops_of("#5a3317", "#8a4f22", "#b5712f", "#d29a4e", "#ead0a0")


def remap(img, stops, select=None, lo=None, hi=None):
    """Recolor pixels (optionally only those `select` accepts) onto a gradient by brightness."""
    img = img.copy()
    px = img.load()
    w, h = img.size
    vals = [lum(*px[x, y][:3]) for y in range(h) for x in range(w)
            if px[x, y][3] > 0 and (select is None or select(*px[x, y][:3]))]
    if not vals:
        return img
    lo = min(vals) if lo is None else lo
    hi = max(vals) if hi is None else hi
    span = max(1e-6, hi - lo)
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a == 0 or (select is not None and not select(r, g, b)):
                continue
            c = gradient(stops, (lum(r, g, b) - lo) / span)
            px[x, y] = (c[0], c[1], c[2], a)
    return img


def is_cyan(r, g, b):
    hh, s, v = colorsys.rgb_to_hsv(r / 255.0, g / 255.0, b / 255.0)
    return 0.40 <= hh <= 0.58 and s >= 0.18 and v >= 0.12


def is_gold(r, g, b):
    hh, s, v = colorsys.rgb_to_hsv(r / 255.0, g / 255.0, b / 255.0)
    return 0.06 <= hh <= 0.20 and s >= 0.25


def is_warm(r, g, b):
    """Gold ingot body AND its dark orange outline."""
    hh, s, v = colorsys.rgb_to_hsv(r / 255.0, g / 255.0, b / 255.0)
    return (hh <= 0.20 or hh >= 0.95) and s >= 0.2


def is_brownish(r, g, b):
    """Wooden stick pixels on a tool."""
    hh, s, v = colorsys.rgb_to_hsv(r / 255.0, g / 255.0, b / 255.0)
    return (hh <= 0.14 or hh >= 0.97) and s >= 0.2 and v >= 0.12


def mix_lum(a, b, wa):
    """Blend the brightness of two same-size textures (keeps a's alpha)."""
    a = a.copy()
    b = b.resize(a.size, Image.NEAREST)
    pa, pb = a.load(), b.load()
    for y in range(a.size[1]):
        for x in range(a.size[0]):
            r, g, bl, al = pa[x, y]
            l = int(255 * (wa * lum(r, g, bl) + (1 - wa) * lum(*pb[x, y][:3])))
            pa[x, y] = (l, l, l, al)
    return a


def speckle(img, color, chance, seed):
    """Sprinkle a few light flecks, like the gray bits in ancient debris."""
    import random
    rnd = random.Random(seed)
    img = img.copy()
    px = img.load()
    for y in range(img.size[1]):
        for x in range(img.size[0]):
            if px[x, y][3] > 0 and rnd.random() < chance:
                px[x, y] = color + (px[x, y][3],)
    return img


def is_greenish(r, g, b):
    hh, s, v = colorsys.rgb_to_hsv(r / 255.0, g / 255.0, b / 255.0)
    return 0.15 <= hh <= 0.45 and s >= 0.15


def colorize(img, rgb, keep_contrast=1.0):
    """For grayscale (biome-tinted) textures: bake a color in, like the game's tint would."""
    img = img.copy()
    px = img.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            l = lum(r, g, b) ** keep_contrast
            px[x, y] = (int(rgb[0] * l), int(rgb[1] * l), int(rgb[2] * l), a)
    return img


def make_textures():
    # Netherite: recolor the (backported) diamond / gold textures
    for t in ("sword", "shovel", "pickaxe", "axe", "hoe"):
        tool = remap(load_tex("items/diamond_" + t), NETHERITE, is_cyan)
        save_tex("items/netherite_" + t, remap(tool, HANDLE, is_brownish))  # dark Netherite handle
    for t in ("helmet", "chestplate", "leggings", "boots"):
        save_tex("items/netherite_" + t, remap(load_tex("items/diamond_" + t), NETHERITE, is_cyan))
    save_tex("items/netherite_ingot", remap(load_tex("items/gold_ingot"), NETHERITE, is_warm))
    save_tex("items/netherite_scrap", remap(load_tex("items/coal"), SCRAP))
    for layer in ("1", "2"):
        src = Image.open(path("textures/models/armor/diamond_layer_%s.png" % layer)).convert("RGBA")
        save_tex("models/armor/netherite_layer_" + layer, remap(src, NETHERITE, is_cyan))
    save_tex("blocks/netherite_block", remap(load_tex("blocks/iron_block"), NETHERITE))
    # Ancient debris: wood-like grain/rings mixed with netherrack's grit, reddish brown, gray flecks
    rack = load_tex("blocks/netherrack")
    side = remap(mix_lum(load_tex("blocks/log_oak"), rack, 0.55), DEBRIS)
    top = remap(mix_lum(load_tex("blocks/log_oak_top"), rack, 0.7), DEBRIS)
    save_tex("blocks/ancient_debris_side", speckle(side, (156, 136, 130), 0.06, 1))
    save_tex("blocks/ancient_debris_top", speckle(top, (156, 136, 130), 0.04, 2))

    # Poplar wood set
    save_tex("blocks/poplar_planks", remap(load_tex("blocks/planks_birch"), POPLAR_PLANK))
    save_tex("blocks/poplar_log", remap(load_tex("blocks/log_birch"), POPLAR_BARK))
    save_tex("blocks/poplar_log_top", remap(load_tex("blocks/log_birch_top"), POPLAR_RING))
    save_tex("blocks/stripped_poplar_log", remap(load_tex("blocks/planks_birch").rotate(90), STRIPPED))
    save_tex("blocks/stripped_poplar_log_top", remap(load_tex("blocks/log_birch_top"), STRIPPED))
    save_tex("blocks/poplar_door_bottom", remap(load_tex("blocks/door_birch_lower"), POPLAR_PLANK))
    save_tex("blocks/poplar_door_top", remap(load_tex("blocks/door_birch_upper"), POPLAR_PLANK))
    save_tex("blocks/poplar_trapdoor", remap(load_tex("blocks/trapdoor"), POPLAR_PLANK))
    save_tex("items/poplar_door", remap(load_tex("items/door_birch"), POPLAR_PLANK))
    save_tex("blocks/poplar_sapling",
             remap(load_tex("blocks/sapling_birch"), stops_of("#6b2410", "#b8501c", "#e8902e", "#f7c060"),
                   is_greenish))
    leaves = load_tex("blocks/leaves_oak")
    save_tex("blocks/red_poplar_leaves", colorize(leaves, (214, 58, 36)))
    save_tex("blocks/orange_poplar_leaves", colorize(leaves, (232, 128, 30)))
    save_tex("blocks/yellow_poplar_leaves", colorize(leaves, (240, 200, 44)))

    # Flora + functional blocks
    save_tex("blocks/red_shrub", colorize(load_tex("blocks/tallgrass"), (196, 42, 34)))
    if "blocks/shelf_mushroom_stage1" not in REAL:
        save_tex("blocks/shelf_mushroom_top", remap(load_tex("blocks/mushroom_block_skin_brown"), SHELF))
        save_tex("blocks/shelf_mushroom_bottom", remap(load_tex("blocks/mushroom_block_inside"),
                                                       stops_of("#a08f72", "#cfbf9f", "#e8dcc2")))
    if "blocks/straw_bed" in REAL:
        return  # the real straw bed model + item model need no stand-ins
    save_tex("blocks/straw_bed_top", remap(load_tex("blocks/hay_block_top"), STRAW))
    save_tex("blocks/straw_bed_side", remap(load_tex("blocks/hay_block_side"), STRAW))

    # Straw bed item icon: straw pixels cut into a bed shape
    straw = remap(load_tex("blocks/hay_block_side"), STRAW).resize((16, 16), Image.NEAREST)
    icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    ip, sp = icon.load(), straw.load()
    for y in range(6, 12):
        for x in range(1, 15):
            ip[x, y] = sp[x, y]
    for y in range(4, 6):
        for x in range(10, 15):
            ip[x, y] = sp[x, y]
    for x in range(1, 15):
        r, g, b, a = sp[x, 11]
        ip[x, 11] = (r * 3 // 4, g * 3 // 4, b * 3 // 4, 255)
    save_tex("items/straw_bed", icon)


# ----------------------------------------------------------------------------
# real (official) textures + models from a modern assets folder (--real)
# ----------------------------------------------------------------------------

# The 20 pottery sherds of Minecraft 1.20 (same order as AeroItems.SHERDS)
SHERDS = ["angler", "archer", "arms_up", "blade", "brewer", "burn", "danger", "explorer", "friend", "heart",
          "heartbreak", "howl", "miner", "mourner", "plenty", "prize", "sheaf", "shelter", "skull", "snort"]


HANGING_WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "poplar", "cherry", "bamboo", "crimson",
                 "warped", "mangrove"]
VANILLA_WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak"]
COPPER_STAGES = ["", "exposed_", "weathered_", "oxidized_"]
AMETHYST_BUDS = ["small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud", "amethyst_cluster"]
BATCH2_BLOCK_TEXTURES = (
    ["smithing_table_bottom", "smithing_table_front", "smithing_table_side", "smithing_table_top", "chain",
     "copper_ore", "raw_copper_block", "copper_block", "exposed_copper", "weathered_copper", "oxidized_copper",
     "amethyst_block", "budding_amethyst", "calcite", "smooth_basalt", "tinted_glass"]
    + [st + "cut_copper" for st in COPPER_STAGES] + AMETHYST_BUDS
    + ["stripped_%s_log_top" % w for w in VANILLA_WOODS])
BATCH2_ITEM_TEXTURES = ["chain", "raw_copper", "copper_ingot", "amethyst_shard",
                        "netherite_upgrade_smithing_template"]
DEEPSLATE_ORE_NAMES = ["coal", "iron", "gold", "redstone", "lapis", "diamond", "emerald", "copper"]
DEEPSLATE_SHAPED = [("cobbled_deepslate", "cobbled_deepslate"), ("polished_deepslate", "polished_deepslate"),
                    ("deepslate_brick", "deepslate_bricks"), ("deepslate_tile", "deepslate_tiles")]
BATCH3_BLOCK_TEXTURES = (
    ["deepslate", "deepslate_top", "cobbled_deepslate", "polished_deepslate", "deepslate_bricks",
     "cracked_deepslate_bricks", "deepslate_tiles", "cracked_deepslate_tiles", "chiseled_deepslate", "tuff",
     "lightning_rod", "lightning_rod_on", "bee_nest_bottom", "bee_nest_front", "bee_nest_front_honey",
     "bee_nest_side", "bee_nest_top", "beehive_end", "beehive_front", "beehive_front_honey", "beehive_side",
     "honey_block_bottom", "honey_block_side", "honey_block_top", "honeycomb_block", "cornflower",
     "lily_of_the_valley"]
    + ["deepslate_%s_ore" % o for o in DEEPSLATE_ORE_NAMES])
BATCH3_BLOCK_TEXTURES += ["campfire_fire", "campfire_log", "campfire_log_lit", "soul_campfire_fire",
                          "soul_campfire_log_lit"]
BATCH3_ITEM_TEXTURES = ["honeycomb", "honey_bottle", "spyglass", "spyglass_model", "campfire", "soul_campfire",
                        "blue_dye", "white_dye", "black_dye", "brown_dye"]
BATCH3_OTHER_TEXTURES = ["entity/bee/bee", "entity/bee/bee_angry", "entity/bee/bee_nectar",
                         "entity/bee/bee_angry_nectar", "misc/spyglass_scope"] + [
                         "particle/big_smoke_%d" % i for i in range(12)]
DEEPSLATE_WALLS = ["cobbled_deepslate", "polished_deepslate", "deepslate_brick", "deepslate_tile"]
# Minecraft 1.20 batch 5: candles, scaffolding, blackstone, basalt, lantern, sniffer egg, glow squid, camel, rafts
CANDLE_COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
                 "purple", "blue", "brown", "green", "red", "black"]
CANDLES = ["candle"] + [c + "_candle" for c in CANDLE_COLORS]
BLACKSTONE_SHAPED = [("blackstone", "blackstone"), ("polished_blackstone", "polished_blackstone"),
                     ("polished_blackstone_brick", "polished_blackstone_bricks")]
BATCH5_BLOCK_TEXTURES = (
    CANDLES + [c + "_lit" for c in CANDLES]
    + ["scaffolding_bottom", "scaffolding_side", "scaffolding_top", "blackstone", "blackstone_top",
       "polished_blackstone", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks",
       "chiseled_polished_blackstone", "gilded_blackstone", "basalt_side", "basalt_top", "polished_basalt_side",
       "polished_basalt_top", "lantern", "glow_item_frame"]
    + ["sniffer_egg_%s_%s" % (st, f) for st in ("not_cracked", "slightly_cracked", "very_cracked")
       for f in ("bottom", "east", "north", "south", "top", "west")])
BATCH5_ITEM_TEXTURES = CANDLES + ["glow_ink_sac", "glow_item_frame", "bamboo_raft", "bamboo_chest_raft", "lantern",
                                  "sniffer_egg"]
BATCH5_OTHER_TEXTURES = ["entity/squid/glow_squid", "entity/camel/camel", "entity/sniffer/sniffer",
                         "entity/boat/bamboo", "entity/chest_boat/bamboo", "particle/glow", "entity/piglin/piglin",
                         "entity/piglin/piglin_brute", "entity/hoglin/hoglin"]
NETHER_WOODS = ["crimson", "warped"]
BATCH6_BLOCK_TEXTURES = (
    ["%s%s_stem%s" % (st, w, t) for w in NETHER_WOODS for st in ("", "stripped_") for t in ("", "_top")]
    + ["%s_%s" % (w, t) for w in NETHER_WOODS for t in ("planks", "door_bottom", "door_top", "trapdoor", "nylium",
                                                          "nylium_side", "fungus", "roots")]
    + ["weeping_vines", "weeping_vines_plant", "twisting_vines", "twisting_vines_plant", "nether_sprouts",
       "warped_wart_block", "soul_soil", "soul_fire_0", "soul_fire_1", "soul_torch", "soul_lantern",
       "crying_obsidian", "lodestone_side", "lodestone_top", "nether_gold_ore", "shroomlight", "moss_block",
       "azalea_leaves", "flowering_azalea_leaves", "azalea_plant", "azalea_side", "azalea_top",
       "flowering_azalea_side", "flowering_azalea_top", "cave_vines", "cave_vines_lit", "cave_vines_plant",
       "cave_vines_plant_lit", "spore_blossom", "spore_blossom_base", "rooted_dirt", "hanging_roots"])
BATCH6_ITEM_TEXTURES = ["crossbow_standby", "crossbow_pulling_0", "crossbow_pulling_1", "crossbow_pulling_2",
                        "crossbow_arrow", "crossbow_firework", "glow_berries", "music_disc_pigstep",
                        "piglin_banner_pattern", "warped_fungus_on_a_stick", "crimson_door", "warped_door",
                        "soul_lantern", "nether_sprouts"]
BATCH6_OTHER_TEXTURES = (["entity/strider/strider", "entity/strider/strider_cold", "entity/strider/strider_saddle",
                          "entity/banner/piglin", "entity/shield/piglin", "particle/soul_fire_flame"]
                         + ["particle/soul_%d" % i for i in range(11)])
# Minecraft 1.20 batch 7: the other woods' signs, glow lichen, dripleaves, respawn anchor, potted plants, zoglin
SIGN_WOODS = ["spruce", "birch", "jungle", "acacia", "dark_oak", "poplar", "cherry", "bamboo", "crimson", "warped",
              "mangrove"]
POTTED_120 = [("cornflower", "potted_cornflower"), ("lily_of_the_valley", "potted_lily_of_the_valley"),
              ("torchflower", "potted_torchflower"), ("cherry_sapling", "potted_cherry_sapling"),
              ("poplar_sapling", "potted_poplar_sapling"), ("bamboo", "potted_bamboo"),
              ("crimson_fungus", "potted_crimson_fungus"), ("warped_fungus", "potted_warped_fungus"),
              ("crimson_roots", "potted_crimson_roots"), ("warped_roots", "potted_warped_roots"),
              ("azalea", "potted_azalea_bush"), ("flowering_azalea", "potted_flowering_azalea_bush"),
              ("mangrove_propagule", "potted_mangrove_propagule"), ("wither_rose", "potted_wither_rose")]
BATCH7_BLOCK_TEXTURES = (
    ["%s_sign" % w for w in SIGN_WOODS]
    + ["glow_lichen", "big_dripleaf_side", "big_dripleaf_stem", "big_dripleaf_tip", "big_dripleaf_top",
       "small_dripleaf_side", "small_dripleaf_stem_bottom", "small_dripleaf_stem_top", "small_dripleaf_top",
       "respawn_anchor_bottom", "respawn_anchor_top", "respawn_anchor_top_off", "bamboo_singleleaf",
       "crimson_roots_pot", "warped_roots_pot", "potted_azalea_bush_plant", "potted_azalea_bush_side",
       "potted_azalea_bush_top", "potted_flowering_azalea_bush_plant", "potted_flowering_azalea_bush_side",
       "potted_flowering_azalea_bush_top"]
    + ["respawn_anchor_side%d" % i for i in range(5)])
BATCH7_ITEM_TEXTURES = ["%s_sign" % w for w in SIGN_WOODS]
# (the sign editing screen draws a sign's board with its entity texture, like 1.20)
BATCH7_OTHER_TEXTURES = ["entity/hoglin/zoglin"] + ["entity/signs/%s" % w for w in SIGN_WOODS if w != "poplar"]
# Minecraft 1.20 batch 8: axolotls, tropical fish and their buckets, the Relic disc, infested/reinforced deepslate
BATCH8_BLOCK_TEXTURES = ["reinforced_deepslate_top", "reinforced_deepslate_side", "reinforced_deepslate_bottom"]
BATCH8_ITEM_TEXTURES = ["axolotl_bucket", "tropical_fish_bucket", "music_disc_relic"]
BATCH8_OTHER_TEXTURES = (["entity/axolotl/axolotl_%s" % v for v in ("lucy", "wild", "gold", "cyan", "blue")]
                         + ["entity/fish/tropical_a", "entity/fish/tropical_b"]
                         + ["entity/fish/tropical_%s_pattern_%d" % (k, i) for k in "ab" for i in range(1, 7)])
# Minecraft 1.20 batch 9: cod, salmon, pufferfish and their buckets, drowned, the trident, the nautilus shell
BATCH9_ITEM_TEXTURES = ["cod_bucket", "salmon_bucket", "pufferfish_bucket", "trident", "nautilus_shell"]
CORAL_KINDS = ["tube", "brain", "bubble", "fire", "horn"]
OCEAN_BLOCKS = ([d + c + s for c in CORAL_KINDS for d in ("", "dead_")
                 for s in ("_coral_block", "_coral", "_coral_fan", "_coral_wall_fan")]
                + ["sea_pickle", "seagrass", "tall_seagrass", "kelp", "kelp_plant", "dried_kelp_block", "blue_ice"])
BATCH9_BLOCK_TEXTURES = ([d + c + s for c in CORAL_KINDS for d in ("", "dead_")
                          for s in ("_coral_block", "_coral", "_coral_fan")]
                         + ["sea_pickle", "seagrass", "tall_seagrass_bottom", "tall_seagrass_top", "kelp",
                            "kelp_plant", "dried_kelp_top", "dried_kelp_side", "dried_kelp_bottom", "blue_ice"])
BATCH9_ITEM_TEXTURES += ["dried_kelp", "kelp", "sea_pickle", "seagrass"]
# 1.20's water is a grey texture tinted by each biome's water color (1.12's is blue, tinted white)
BATCH9_BLOCK_TEXTURES += ["water_still", "water_flow", "water_overlay"]
# batch 9 (part 2): mangroves, mud, frogs
MANGROVE_BLOCK_TEXTURES = ["mangrove_log", "mangrove_log_top", "stripped_mangrove_log", "stripped_mangrove_log_top",
                           "mangrove_planks", "mangrove_door_bottom", "mangrove_door_top", "mangrove_trapdoor",
                           "mangrove_leaves", "mangrove_propagule", "mangrove_propagule_hanging",
                           "mangrove_roots_side", "mangrove_roots_top", "muddy_mangrove_roots_side",
                           "muddy_mangrove_roots_top", "mud", "packed_mud", "mud_bricks", "frogspawn"] + [
                           "%s_froglight_%s" % (c, f) for c in ("ochre", "verdant", "pearlescent")
                           for f in ("side", "top")]
BATCH9_BLOCK_TEXTURES += MANGROVE_BLOCK_TEXTURES
BATCH9_ITEM_TEXTURES += ["mangrove_door", "mangrove_propagule", "tadpole_bucket"]
BATCH9_OTHER_TEXTURES = ["entity/fish/cod", "entity/fish/salmon", "entity/fish/pufferfish", "entity/zombie/drowned",
                         "entity/zombie/drowned_outer_layer", "entity/trident", "entity/trident_riptide"]
BATCH9_OTHER_TEXTURES += ["misc/underwater"]
BOAT_WOODS_120 = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry"]
BATCH10_BLOCK_TEXTURES = (["turtle_egg", "turtle_egg_slightly_cracked", "turtle_egg_very_cracked", "conduit"]
                          + [w + "_trapdoor" for w in BOAT_WOODS_120[1:6]])
BATCH10_ITEM_TEXTURES = (["mangrove_boat", "cherry_boat"] + [w + "_chest_boat" for w in BOAT_WOODS_120]
                         + ["turtle_helmet", "scute", "heart_of_the_sea", "turtle_egg", "suspicious_stew"])
BATCH10_OTHER_TEXTURES = (["entity/boat/mangrove", "entity/boat/cherry"] + ["entity/chest_boat/" + w for w in BOAT_WOODS_120]
                          + ["entity/turtle/big_sea_turtle", "entity/dolphin", "particle/nautilus",
                             "mob_effect/conduit_power", "mob_effect/dolphins_grace", "models/armor/turtle_layer_1",
                             "map/map_icons"]
                          + ["entity/conduit/" + t for t in ("base", "cage", "wind", "wind_vertical", "open_eye",
                                                             "closed_eye")])
# batch 11 (part 1): raw metal blocks, the wither rose, sweet berries, job blocks
BATCH11_BLOCK_TEXTURES = (["raw_iron_block", "raw_gold_block", "wither_rose"]
                          + ["sweet_berry_bush_stage%d" % i for i in range(4)]
                          + ["barrel_top", "barrel_top_open", "barrel_side", "barrel_bottom",
                             "smoker_top", "smoker_side", "smoker_bottom", "smoker_front", "smoker_front_on",
                             "blast_furnace_top", "blast_furnace_side", "blast_furnace_front",
                             "blast_furnace_front_on", "composter_top", "composter_side", "composter_bottom",
                             "composter_compost", "composter_ready", "fletching_table_top", "fletching_table_side",
                             "fletching_table_front", "stonecutter_bottom", "stonecutter_saw", "stonecutter_side",
                             "stonecutter_top", "grindstone_pivot", "grindstone_round", "grindstone_side",
                             "loom_bottom", "loom_front", "loom_side", "loom_top", "cartography_table_side1",
                             "cartography_table_side2", "cartography_table_side3", "cartography_table_top",
                             "lectern_base", "lectern_front", "lectern_sides", "lectern_top", "bell_bottom",
                             "bell_side", "bell_top"])
BANNER_PATTERNS_11 = ["flower", "creeper", "skull", "mojang", "globe"]
BATCH11_ITEM_TEXTURES = (["raw_iron", "raw_gold", "sweet_berries", "bell"]
                         + [b + "_banner_pattern" for b in BANNER_PATTERNS_11])
# batch 11 (part 2): dripstone, powder snow, goats
BATCH11B_BLOCK_TEXTURES = (["dripstone_block", "powder_snow"]
                           + ["pointed_dripstone_%s_%s" % (d, t) for d in ("up", "down")
                              for t in ("tip_merge", "tip", "frustum", "middle", "base")])
BATCH11B_ITEM_TEXTURES = ["pointed_dripstone", "powder_snow_bucket", "goat_horn"]
BATCH11B_OTHER_TEXTURES = ["entity/goat/goat", "misc/powder_snow_outline"]
# batch 11 (part 3): the Deep Dark
BATCH11C_BLOCK_TEXTURES = ["sculk", "sculk_vein", "sculk_catalyst_bottom", "sculk_catalyst_side",
                           "sculk_catalyst_side_bloom", "sculk_catalyst_top", "sculk_catalyst_top_bloom",
                           "sculk_sensor_bottom", "sculk_sensor_side", "sculk_sensor_tendril_active",
                           "sculk_sensor_tendril_inactive", "sculk_sensor_top", "sculk_shrieker_bottom",
                           "sculk_shrieker_can_summon_inner_top", "sculk_shrieker_inner_top", "sculk_shrieker_side",
                           "sculk_shrieker_top", "target_side", "target_top"]
BATCH11C_ITEM_TEXTURES = (["echo_shard", "disc_fragment_5", "music_disc_5", "music_disc_otherside"]
                          + ["recovery_compass_%02d" % i for i in range(32)])
BATCH11C_OTHER_TEXTURES = (["entity/warden/" + t for t in ("warden", "warden_bioluminescent_layer", "warden_heart",
                                                            "warden_pulsating_spots_1", "warden_pulsating_spots_2")]
                           + ["mob_effect/darkness", "particle/shriek", "particle/vibration"]
                           + ["particle/sculk_soul_%d" % i for i in range(11)]
                           + ["particle/sculk_charge_%d" % i for i in range(7)]
                           + ["particle/sculk_charge_pop_%d" % i for i in range(4)]
                           + ["particle/sonic_boom_%d" % i for i in range(16)])
# batch 11 (part 4): phantoms, foxes, pandas, pillagers, ravagers, raids
BATCH11D_ITEM_TEXTURES = ["phantom_membrane"]
BATCH11D_OTHER_TEXTURES = (["entity/phantom", "entity/phantom_eyes", "entity/illager/pillager", "entity/illager/ravager"]
                           + ["entity/fox/" + t for t in ("fox", "fox_sleep", "snow_fox", "snow_fox_sleep")]
                           + ["entity/panda/" + t for t in ("panda", "lazy_panda", "worried_panda", "playful_panda",
                                                           "brown_panda", "weak_panda", "aggressive_panda")]
                           + ["mob_effect/slow_falling", "mob_effect/bad_omen", "mob_effect/hero_of_the_village"])
# batch 12: 1.20's cats (all eleven kinds and the collar) and the allay
BATCH12_OTHER_TEXTURES = (["entity/cat/" + t for t in ("tabby", "black", "red", "siamese", "british_shorthair", "calico",
                                                        "persian", "ragdoll", "white", "jellie", "all_black", "ocelot",
                                                        "cat_collar")]
                          + ["entity/allay/allay"])
# batch 12: 1.20's villager and zombie villager layers (base, biome type, job, level badge), under Aero's own folders
# (1.12's villager textures keep their names)
BATCH12_VILLAGER_TEXTURES = {}
for _kind in ("villager", "zombie_villager"):
    BATCH12_VILLAGER_TEXTURES["entity/aero_%s/%s" % (_kind, _kind)] = "entity/%s/%s" % (_kind, _kind)
    for _t in ("desert", "jungle", "plains", "savanna", "snow", "swamp", "taiga"):
        BATCH12_VILLAGER_TEXTURES["entity/aero_%s/type/%s" % (_kind, _t)] = "entity/%s/type/%s" % (_kind, _t)
    for _p in ("armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman", "fletcher", "leatherworker",
               "librarian", "mason", "nitwit", "shepherd", "toolsmith", "weaponsmith"):
        BATCH12_VILLAGER_TEXTURES["entity/aero_%s/profession/%s" % (_kind, _p)] = "entity/%s/profession/%s" % (_kind, _p)
    for _l in ("stone", "iron", "gold", "emerald", "diamond"):
        BATCH12_VILLAGER_TEXTURES["entity/aero_%s/profession_level/%s" % (_kind, _l)] = "entity/%s/profession_level/%s" % (_kind, _l)
# batch 14: the 1.16 Nether bricks and quartz bricks
BATCH14_BLOCK_TEXTURES = ["quartz_bricks", "cracked_nether_bricks", "chiseled_nether_bricks",
                          "calibrated_sculk_sensor_amethyst", "calibrated_sculk_sensor_input_side",
                          "calibrated_sculk_sensor_top"]
# batch 14: the wandering trader and its llamas' decor
BATCH14_OTHER_TEXTURES = ["entity/wandering_trader", "entity/llama/decor/trader_llama"]
# batch 16: the light's pictures, leather horse armor, the plain shulker (box), the zombified piglin
BATCH16_ITEM_TEXTURES = ["light_%02d" % _i for _i in range(16)] + ["leather_horse_armor"]
BATCH16_OTHER_TEXTURES = ["entity/shulker/shulker", "entity/piglin/zombified_piglin"]
# batch 17: 1.20's trade screen
BATCH17_OTHER_TEXTURES = ["gui/container/villager2",
                          # part 3: 1.20's creative tabs (26 wide, 7 to a row)
                          "gui/container/creative_inventory/tabs",
                          # and the furnace recipe book (1.20's recipe book texture has its furnace filter button)
                          "gui/recipe_book", "gui/recipe_button",
                          # part 4: nausea's haze when Distortion Effects is turned down
                          "misc/nausea"]
# batch 18: red and brown mooshrooms, and the iron golem's cracks
BATCH18_OTHER_TEXTURES = ["entity/cow/red_mooshroom", "entity/cow/brown_mooshroom"] + [
    "entity/iron_golem/iron_golem_crackiness_" + _c for _c in ("low", "medium", "high")]
BATCH17_BLOCK_TEXTURES = ["jigsaw_top", "jigsaw_bottom", "jigsaw_side", "jigsaw_lock"]

# batch 17 (part 2): usage lines of 1.13+'s commands, and what this version can't do
COMMAND_LANG_117 = [
    "commands.execute.usage=/execute <as|at|positioned|rotated|facing|align|anchored|in|summon|if|unless|store|run> ... OR /execute <entity> <x> <y> <z> <command>",
    "commands.data.usage=/data <get|merge|modify|remove> <block <pos>|entity <target>|storage <id>> [path] ...",
    "commands.tag.usage=/tag <targets> <add|remove|list> [name]",
    "commands.team.usage=/team <add|remove|empty|join|leave|list|modify> ...",
    "commands.bossbar.usage=/bossbar <add|get|list|remove|set> ...",
    "commands.schedule.usage=/schedule <function <function> <time> [append|replace]|clear <function>>",
    "commands.forceload.usage=/forceload <add|remove|query> [<from>] [<to>] OR /forceload remove all",
    "commands.item.usage=/item <replace <block <pos>|entity <targets>> <slot> <with <item> [count]|from <block <pos>|entity <source>> <slot> [modifier]>|modify <block <pos>|entity <targets>> <slot> <modifier>>",
    "commands.loot.usage=/loot <give <players>|insert <pos>|spawn <pos>|replace ...> <loot <table>|fish <table> <pos>|kill <target>|mine <pos>> [tool]",
    "commands.attribute.usage=/attribute <target> <attribute> <get [scale]|base get [scale]|base set <value>|modifier ...>",
    "commands.damage.usage=/damage <target> <amount> [<damageType> [by <entity> [from <cause>]]]",
    "commands.ride.usage=/ride <target> <mount <vehicle>|dismount>",
    "commands.place.usage=/place <feature|structure|template> <id> [pos]",
    "commands.fillbiome.usage=/fillbiome <from> <to> <biome> [replace <filter>]",
    "commands.spectate.usage=/spectate [<target>] [<player>]",
    "commands.teammsg.usage=/teammsg <message>",
    "commands.experience.usage=/experience <add|set|query> <targets> [amount] [points|levels]",
    # batch 18: data packs
    "commands.datapack.usage=/datapack <list [available|enabled]|enable <pack> [first|last|before <pack>|after <pack>]|disable <pack>>",
    "aero.commands.datapack.vanilla=The vanilla pack can't be turned off",
    "aero.datapack.add=Add Data Pack...",
    "aero.datapack.uploading=Adding %s...",
    "aero.datapack.upload.failed=The data pack didn't arrive whole: try again",
    "aero.datapack.upload.notapack=That file isn't a data pack (it has no pack.mcmeta)",
    "aero.datapack.upload.toobig=That file is too big for a data pack here (8 MB at most)",
    "aero.datapack.hint=Click a pack to turn it on or off: the world's data reloads",
    "aero.commands.loot.unknown=Unknown loot table %s",
    "aero.commands.place.unsupported=%s can't be placed with /place in this version",
]
BATCH11_OTHER_TEXTURES = ["entity/bell/bell_body", "gui/container/stonecutter", "gui/container/grindstone",
                          "gui/container/loom", "gui/container/cartography_table"]
BATCH9_OTHER_TEXTURES += ["entity/frog/temperate_frog", "entity/frog/warm_frog", "entity/frog/cold_frog",
                          "entity/tadpole/tadpole"]
# the smithing screen's grey "what goes here" icons (1.12 already has the armor slot ones)
SMITHING_SLOT_ICONS = ["empty_slot_smithing_template_armor_trim", "empty_slot_smithing_template_netherite_upgrade",
                       "empty_slot_sword", "empty_slot_pickaxe", "empty_slot_axe", "empty_slot_hoe",
                       "empty_slot_shovel", "empty_slot_ingot", "empty_slot_redstone_dust", "empty_slot_quartz",
                       "empty_slot_emerald", "empty_slot_diamond", "empty_slot_lapis_lazuli",
                       "empty_slot_amethyst_shard"]


def c26(name):
    """1.12 color name -> modern color name."""
    return "light_gray" if name == "silver" else name


def real_texture_map():
    m = {}
    for t in ("ingot", "scrap", "sword", "shovel", "pickaxe", "axe", "hoe", "helmet", "chestplate", "leggings",
              "boots"):
        m["items/netherite_" + t] = "item/netherite_" + t
    m["models/armor/netherite_layer_1"] = "entity/equipment/humanoid/netherite"
    m["models/armor/netherite_layer_2"] = "entity/equipment/humanoid_leggings/netherite"
    for b in ("ancient_debris_side", "ancient_debris_top", "netherite_block", "poplar_planks", "poplar_log",
              "poplar_log_top", "stripped_poplar_log", "stripped_poplar_log_top", "poplar_door_bottom",
              "poplar_door_top", "poplar_trapdoor", "poplar_sapling", "red_poplar_leaves", "orange_poplar_leaves",
              "yellow_poplar_leaves", "red_shrub", "shelf_mushroom_stage0", "shelf_mushroom_stage1",
              "shelf_mushroom_particle", "straw_bed", "straw_bed_particle"):
        m["blocks/" + b] = "block/" + b
    m["items/poplar_door"] = "item/poplar_door"
    for b in ("cherry_log", "cherry_log_top", "stripped_cherry_log", "stripped_cherry_log_top", "cherry_planks",
              "cherry_door_bottom", "cherry_door_top", "cherry_trapdoor", "cherry_sapling", "cherry_leaves",
              "pink_petals", "pink_petals_stem", "bamboo_block", "bamboo_block_top", "stripped_bamboo_block",
              "stripped_bamboo_block_top", "bamboo_planks", "bamboo_mosaic", "bamboo_door_bottom", "bamboo_door_top",
              "bamboo_trapdoor", "bamboo_fence", "bamboo_fence_gate", "bamboo_fence_particle",
              "bamboo_fence_gate_particle"):
        m["blocks/" + b] = "block/" + b
    for i in ("cherry_door", "bamboo_door", "pink_petals"):
        m["items/" + i] = "item/" + i
    for meta, name, unloc, english in COLORS:
        m["blocks/cushion_" + name] = "entity/cushion/%s_cushion" % c26(name)
        m["items/%s_cushion" % name] = "item/%s_cushion" % c26(name)
    # chiseled bookshelf, hanging signs (+ the stripped logs 1.20 uses for their particles)
    for b in ("chiseled_bookshelf_empty", "chiseled_bookshelf_occupied", "chiseled_bookshelf_side",
              "chiseled_bookshelf_top"):
        m["blocks/" + b] = "block/" + b
    for w in HANGING_WOODS:
        m["blocks/%s_hanging_sign" % w] = "block/%s_hanging_sign" % w
        m["items/%s_hanging_sign" % w] = "item/%s_hanging_sign" % w
        m["gui/hanging_signs/" + w] = "gui/hanging_signs/" + w
    for w in ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak"):
        m["blocks/stripped_%s_log" % w] = "block/stripped_%s_log" % w
    # the bamboo plant
    for b in ("bamboo_stalk", "bamboo_small_leaves", "bamboo_large_leaves", "bamboo_stage0"):
        m["blocks/" + b] = "block/" + b
    m["items/bamboo"] = "item/bamboo"
    # Minecraft 1.20 archaeology
    for i in range(4):
        m["blocks/suspicious_sand_%d" % i] = "block/suspicious_sand_%d" % i
        m["blocks/suspicious_gravel_%d" % i] = "block/suspicious_gravel_%d" % i
    for b in ("torchflower", "torchflower_crop_stage0", "torchflower_crop_stage1", "pitcher_crop_bottom",
              "pitcher_crop_side", "pitcher_crop_top", "pitcher_crop_bottom_stage_1", "pitcher_crop_bottom_stage_2",
              "pitcher_crop_bottom_stage_3", "pitcher_crop_bottom_stage_4", "pitcher_crop_top_stage_3",
              "pitcher_crop_top_stage_4"):
        m["blocks/" + b] = "block/" + b
    for i in ["brush", "torchflower_seeds", "pitcher_pod", "pitcher_plant"] + [s + "_pottery_sherd" for s in SHERDS]:
        m["items/" + i] = "item/" + i
    for p in TRIM_PATTERNS:
        m["items/%s_armor_trim_smithing_template" % p] = "item/%s_armor_trim_smithing_template" % p
    for t in ["decorated_pot_base", "decorated_pot_side"] + [s + "_pottery_pattern" for s in SHERDS]:
        m["entity/decorated_pot/" + t] = "entity/decorated_pot/" + t
    # Minecraft 1.20: smithing table, chain, stripped logs, copper, amethyst
    for b in BATCH2_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH2_ITEM_TEXTURES + SMITHING_SLOT_ICONS:
        m["items/" + i] = "item/" + i
    m["gui/container/smithing"] = "gui/container/smithing"
    # Minecraft 1.20 batch 3: deepslate, lightning rod, bees, honey, spyglass
    for b in BATCH3_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH3_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH3_OTHER_TEXTURES:
        m[t] = t
    # Minecraft 1.20 batch 5
    for b in BATCH5_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH5_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH5_OTHER_TEXTURES:
        m[t] = t
    # Minecraft 1.20 batch 6
    for b in BATCH6_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH6_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH6_OTHER_TEXTURES:
        m[t] = t
    # Minecraft 1.20 batch 7 (the signs' block textures only exist in 26.3: 1.20.1 drew signs with a renderer)
    for b in BATCH7_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH7_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH7_OTHER_TEXTURES:
        m[t] = t
    for b in BATCH8_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH8_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH8_OTHER_TEXTURES:
        m[t] = t
    for b in BATCH9_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH9_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH9_OTHER_TEXTURES:
        m[t] = t
    for b in BATCH10_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH10_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH10_OTHER_TEXTURES:
        m[t] = t
    for b in BATCH11_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH11_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH11_OTHER_TEXTURES:
        m[t] = t
    for b in BATCH11B_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH11B_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH11B_OTHER_TEXTURES:
        m[t] = t
    for b in BATCH11C_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for i in BATCH11C_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH11C_OTHER_TEXTURES:
        m[t] = t
    for i in BATCH11D_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH11D_OTHER_TEXTURES:
        m[t] = t
    for t in BATCH12_OTHER_TEXTURES:
        m[t] = t
    m.update(BATCH12_VILLAGER_TEXTURES)
    for b in BATCH14_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    for t in BATCH14_OTHER_TEXTURES:
        m[t] = t
    for i in BATCH16_ITEM_TEXTURES:
        m["items/" + i] = "item/" + i
    for t in BATCH16_OTHER_TEXTURES:
        m[t] = t
    for t in BATCH17_OTHER_TEXTURES:
        m[t] = t
    for t in BATCH18_OTHER_TEXTURES:
        m[t] = t
    for b in BATCH17_BLOCK_TEXTURES:
        m["blocks/" + b] = "block/" + b
    # (1.12 names the shulker boxes' tops "shulker_top_<color>")
    m["blocks/shulker_top_plain"] = "block/shulker_box"
    return m


def import_real_textures():
    """Copy official textures, checked the way 1.12 loads them (square, or a valid animation strip)."""
    sys.path.insert(0, HERE)
    import backport_textures as bt
    done, missing = {}, []
    for dest, src in sorted(real_texture_map().items()):
        sp = real_src("textures", src + ".png")
        if not os.path.exists(sp):
            missing.append(src)
            continue
        img = Image.open(sp).convert("RGBA")
        w, h = img.size
        meta = None
        if os.path.exists(sp + ".mcmeta"):
            with open(sp + ".mcmeta") as f:
                meta = json.load(f)
        atlas = dest.startswith("blocks/") or dest.startswith("items/")
        dp = path("textures/%s.png" % dest)
        if atlas and not bt.sprite_ok(w, h, meta):
            if h > w and h % w == 0:
                img = img.crop((0, 0, w, w))  # animation we can't use: first frame only
                meta = None
            else:
                missing.append(src + " (bad size %dx%d)" % (w, h))
                continue
        os.makedirs(os.path.dirname(dp), exist_ok=True)
        img.save(dp, optimize=True)
        if atlas and bt.has_animation(meta):
            with open(dp + ".mcmeta", "w") as f:
                json.dump({"animation": meta["animation"]}, f, indent=2)
        elif os.path.exists(dp + ".mcmeta"):
            os.remove(dp + ".mcmeta")
        done[dest] = src
        written["textures"] += 1
    with open(REAL_MANIFEST, "w") as f:
        json.dump(done, f, indent=2, sort_keys=True)
        f.write("\n")
    return done, missing


ROTATIONS_112 = (0, 22.5, -22.5, 45, -45)
TURN_Y = {90: {"north": "west", "west": "south", "south": "east", "east": "north"},
          -90: {"north": "east", "east": "south", "south": "west", "west": "north"},
          180: {"north": "south", "south": "north", "east": "west", "west": "east"}}


def fit_rotation(e):
    """1.12 only allows element rotations of 0, +-22.5 and +-45 degrees. Newer
    models use others (e.g. -67.5 for hanging sign chains). A Y rotation like that
    is the same as first turning the element a quarter turn (which just moves its
    corners and renames its side faces) and then rotating by an allowed angle."""
    r = e.get("rotation")
    if r and r["angle"] != 0 and abs(r["angle"]) < 0.01:
        # (26.3's sign boards have a 0.0001 degree turn, which 1.12 refuses: none)
        del e["rotation"]
        return
    if not r or r["angle"] in ROTATIONS_112:
        return
    if r["axis"] != "y":
        raise SystemExit("can't convert a %r rotation on axis %s" % (r["angle"], r["axis"]))
    for turn in (90, -90, 180):
        rest = r["angle"] - turn
        if rest in ROTATIONS_112:
            break
    else:
        raise SystemExit("can't convert rotation %r" % r["angle"])
    ox, oz = r["origin"][0], r["origin"][2]
    import math
    c, sn = round(math.cos(math.radians(turn))), round(math.sin(math.radians(turn)))

    def rot(x, z):  # same direction as 1.12's FaceBakery rotation about +Y
        dx, dz = x - ox, z - oz
        return ox + dx * c + dz * sn, oz - dx * sn + dz * c
    x1, z1 = rot(e["from"][0], e["from"][2])
    x2, z2 = rot(e["to"][0], e["to"][2])
    e["from"] = [round(min(x1, x2), 5), e["from"][1], round(min(z1, z2), 5)]
    e["to"] = [round(max(x1, x2), 5), e["to"][1], round(max(z1, z2), 5)]
    names = TURN_Y[turn]
    faces = {}
    # top/bottom faces stay put but their picture must turn with the element
    # (worked out from FaceBakery's vertex order for UP and DOWN faces)
    turn_uv = {"up": {-90: 90, 90: 270, 180: 180}, "down": {-90: 270, 90: 90, 180: 180}}
    for fname, fc in e["faces"].items():
        fc = dict(fc)
        if fc.get("cullface") in names:
            fc["cullface"] = names[fc["cullface"]]
        if fname in turn_uv:
            rot = (fc.get("rotation", 0) + turn_uv[fname][turn]) % 360
            if rot:
                fc["rotation"] = rot
            else:
                fc.pop("rotation", None)
            faces[fname] = fc
        else:
            faces[names[fname]] = fc
    e["faces"] = faces
    if rest == 0:
        e.pop("rotation")
    else:
        r["angle"] = rest


# modern block texture names that 1.12 calls something else
TEXTURE_NAMES_112 = {"mossy_cobblestone": "cobblestone_mossy", "nether_quartz_ore": "quartz_ore",
                     "nether_bricks": "nether_brick", "red_nether_bricks": "red_nether_brick",
                     "dirt_path_top": "grass_path_top", "oak_planks": "planks_oak",
                     "spruce_planks": "planks_spruce", "birch_planks": "planks_birch",
                     "jungle_planks": "planks_jungle", "acacia_planks": "planks_acacia",
                     "dark_oak_planks": "planks_big_oak",
                     # batch 11: 1.12 calls the stone variants "stone_*" (and smooth stone is the stone slab's top)
                     "andesite": "stone_andesite", "polished_andesite": "stone_andesite_smooth",
                     "diorite": "stone_diorite", "polished_diorite": "stone_diorite_smooth",
                     "granite": "stone_granite", "polished_granite": "stone_granite_smooth",
                     "smooth_stone": "stone_slab_top", "smooth_stone_slab_side": "stone_slab_side",
                     "oak_log": "log_oak", "spruce_log": "log_spruce", "birch_log": "log_birch",
                     "jungle_log": "log_jungle", "acacia_log": "log_acacia", "dark_oak_log": "log_big_oak",
                     # batch 12 (the sandstone wall)
                     "sandstone": "sandstone_normal",
                     # batch 14 (the 1.14 walls, stairs and slabs of the old stones)
                     "bricks": "brick", "stone_bricks": "stonebrick", "mossy_stone_bricks": "stonebrick_mossy",
                     "end_stone_bricks": "end_bricks", "prismarine": "prismarine_rough",
                     "dark_prismarine": "prismarine_dark", "red_sandstone": "red_sandstone_normal",
                     "cut_sandstone": "sandstone_smooth", "cut_red_sandstone": "red_sandstone_smooth"}


def convert_modern_model(js):
    """A modern block model JSON -> 1.12 format (texture paths, parent, unsupported keys)."""
    def tex(v):
        if not isinstance(v, str) or v.startswith("#"):
            return v
        v = v.replace("minecraft:", "")
        if v.startswith("block/") and v[len("block/"):] in TEXTURE_NAMES_112:
            return "blocks/" + TEXTURE_NAMES_112[v[len("block/"):]]
        if v.startswith("block/"):
            return "blocks/" + v[len("block/"):]
        if v.startswith("item/"):
            return "items/" + v[len("item/"):]
        return v
    out = {}
    if "parent" in js:
        out["parent"] = js["parent"].replace("minecraft:", "")
    if "ambientocclusion" in js:
        out["ambientocclusion"] = js["ambientocclusion"]
    if "textures" in js:
        tx = {k: tex(v) for k, v in js["textures"].items()}
        # 1.12 can't follow a "#name" that points at another texture of the SAME model
        # (it calls that an "upward reference" and uses the missing texture), so
        # replace those with the real texture name here.
        for _ in range(8):
            for k, v in list(tx.items()):
                if isinstance(v, str) and v.startswith("#") and v[1:] in tx and v[1:] != k:
                    tx[k] = tx[v[1:]]
        # "particle": "#particle" just means "the child model sets this": drop it
        tx = {k: v for k, v in tx.items() if v != "#" + k}
        out["textures"] = tx
    if "display" in js:
        out["display"] = js["display"]
    if "elements" in js:
        els = []
        for e in js["elements"]:
            ne = {"from": e["from"], "to": e["to"], "faces": {}}
            if "rotation" in e:
                r = dict(e["rotation"])
                r.pop("x", None), r.pop("y", None), r.pop("z", None)
                if "angle" in r and "axis" in r and "origin" in r:
                    ne["rotation"] = {k: r[k] for k in ("origin", "axis", "angle", "rescale") if k in r}
            if "shade" in e:
                ne["shade"] = e["shade"]
            if e.get("shade_direction_override") == "up":
                ne["shade"] = False  # lit as if facing up = full brightness, which is 1.12's "shade": false
            for fname, fc in e["faces"].items():
                ne["faces"][fname] = {k: fc[k] for k in ("uv", "texture", "cullface", "rotation", "tintindex")
                                      if k in fc}
                # 1.20's scaffolding says "bottom"/"top"; 1.12 only knows "down"/"up"
                cf = ne["faces"][fname].get("cullface")
                if cf in ("bottom", "top"):
                    ne["faces"][fname]["cullface"] = "down" if cf == "bottom" else "up"
            fit_rotation(ne)
            els.append(ne)
        out["elements"] = els
    return out


def cached_model(name):
    """A Mojang model (already converted to 1.12). Refreshed from --real, otherwise read from tools/aero_models."""
    cp = os.path.join(MODEL_CACHE, name + ".json")
    if REAL_DIR:
        src = real_src("models/block", name + ".json")
        if os.path.exists(src):
            with open(src) as f:
                js = convert_modern_model(json.load(f))
            os.makedirs(MODEL_CACHE, exist_ok=True)
            with open(cp, "w") as f:
                json.dump(js, f, indent=2)
                f.write("\n")
    if os.path.exists(cp):
        with open(cp) as f:
            return json.load(f)
    return None


VANILLA_MODELS = None


def vanilla_models():
    global VANILLA_MODELS
    if VANILLA_MODELS is None:
        with open(os.path.join(HERE, "vanilla_1.12_block_models.txt")) as f:
            VANILLA_MODELS = set(l.strip() for l in f if l.strip())
    return VANILLA_MODELS


STONE_SHAPES_11 = ["andesite", "polished_andesite", "diorite", "polished_diorite", "granite", "polished_granite"]


def make_batch11():
    """Minecraft 1.20 batch 11 (part 1): raw iron and gold, andesite/diorite/granite stairs, slabs and
    walls, the wither rose, sweet berries, the barrel, smoker, blast furnace, composter, fletching table."""
    for b in ("raw_iron_block", "raw_gold_block", "wither_rose", "sweet_berry_bush", "barrel", "smoker",
              "blast_furnace", "composter", "fletching_table", "smooth_stone"):
        import_modern_blockstate(b)
    for s in STONE_SHAPES_11:
        import_modern_blockstate(s + "_stairs")
        import_modern_model(s + "_slab")
        import_modern_model(s + "_slab_top")
        import_modern_model(s)  # the double slab
        slab_blockstates(s, s + "_slab", s + "_slab_top", s)
        import_modern_item_model(s + "_stairs")
    for w in ("andesite", "diorite", "granite"):
        import_modern_blockstate(w + "_wall")
        import_modern_model(w + "_wall_inventory")
        import_modern_item_model(w + "_wall")
    for i in ("raw_iron", "raw_gold", "sweet_berries", "raw_iron_block", "raw_gold_block", "wither_rose", "barrel",
              "smoker", "blast_furnace", "composter", "fletching_table", "smooth_stone"):
        import_modern_item_model(i)
    # the rest of the job blocks and the bell
    for b in ("stonecutter", "grindstone", "loom", "cartography_table", "bell"):
        import_modern_blockstate(b)
    # 1.20 draws the lectern's book with a block entity, so its blockstate only has "facing";
    # 1.12 needs a variant for every state (has_book, powered) or the block has no model
    lect = import_modern_blockstate("lectern")
    blockstate("lectern", expand_variants(lect, [("has_book", ["false", "true"]), ("powered", ["false", "true"])]))
    for i in ("stonecutter", "grindstone", "loom", "cartography_table", "lectern", "bell"):
        import_modern_item_model(i)
    for b in BANNER_PATTERNS_11:
        import_modern_item_model(b + "_banner_pattern")
    # 1.20.1's globe pattern is grey+alpha; 1.12 reads a pattern's coverage from its red channel
    # (where alpha isn't 0), so the grey is multiplied by the alpha first
    if REAL120_DIR:
        for kind in ("banner", "shield"):
            img = Image.open(real_src("textures", "entity/%s/globe.png" % kind)).convert("LA")
            out = Image.new("RGBA", img.size, (0, 0, 0, 0))
            for y in range(img.size[1]):
                for x in range(img.size[0]):
                    l, a = img.getpixel((x, y))
                    if a:
                        v = l * a // 255
                        out.putpixel((x, y), (v, v, v, 255))
            dp = path("textures/entity/%s/globe.png" % kind)
            os.makedirs(os.path.dirname(dp), exist_ok=True)
            out.save(dp)
            written["textures"] += 1
    make_stonecutting_11()


def make_batch11b():
    """Minecraft 1.20 batch 11 (part 2): dripstone, powder snow and its bucket, the lava and powder snow
    cauldrons, goat horns."""
    for b in ("dripstone_block", "pointed_dripstone", "powder_snow", "lava_cauldron", "powder_snow_cauldron"):
        import_modern_blockstate(b)
    for i in ("dripstone_block", "pointed_dripstone", "powder_snow_bucket", "tooting_goat_horn"):
        import_modern_item_model(i)
    import_modern_item_model("goat_horn", overrides=True)


def make_batch11c():
    """Minecraft 1.20 batch 11 (part 3): the Deep Dark: sculk, sculk veins, the sculk sensor, shrieker and
    catalyst, the target block, echo shards, the recovery compass, disc 5 and otherside."""
    for b in ("sculk", "sculk_catalyst"):
        import_modern_blockstate(b)
    # sculk veins: 4 blocks (floor/ceiling faces) share 1.20's multipart blockstate, like glow lichen
    js = import_modern_blockstate("sculk_vein")
    for name in ("floor_sculk_vein", "ceiling_sculk_vein", "floor_ceiling_sculk_vein"):
        blockstate(name, js)
    import_modern_blockstate("sculk_sensor")
    shr = import_modern_blockstate("sculk_shrieker")
    blockstate("sculk_shrieker", expand_variants(shr, [("shrieking", ["false", "true"])]))
    tgt = import_modern_blockstate("target")
    blockstate("target", expand_variants(tgt, [("power", [str(i) for i in range(16)])]))
    for i in ("sculk", "sculk_vein", "sculk_sensor", "sculk_shrieker", "sculk_catalyst", "target", "echo_shard",
              "disc_fragment_5", "music_disc_5", "music_disc_otherside"):
        import_modern_item_model(i)
    for n in range(32):
        if n != 16:  # (16 is the plain recovery compass's own texture)
            import_modern_item_model("recovery_compass_%02d" % n)
    import_modern_item_model("recovery_compass", overrides=True)


def make_batch11d():
    """Minecraft 1.20 batch 11 (part 4): mossy cobblestone stairs and slab (pillager outposts), the phantom
    membrane."""
    import_modern_blockstate("mossy_cobblestone_stairs")
    import_modern_model("mossy_cobblestone_slab")
    import_modern_model("mossy_cobblestone_slab_top")
    slab_blockstates("mossy_cobblestone", "mossy_cobblestone_slab", "mossy_cobblestone_slab_top", "mossy_cobblestone")
    import_modern_item_model("mossy_cobblestone_stairs")
    import_modern_item_model("phantom_membrane")


def make_batch12():
    """Minecraft 1.20 batch 12: the jobless villager and the mason, from 1.20's villager layers
    (base, plains type, profession) in 1.12's villager layout (its robe is 18 pixels long, not 20); smooth
    sandstone, its stairs and slab, and the sandstone wall (desert villages)."""
    # (1.12's cut sandstone already has the blockstate and item model "smooth_sandstone")
    import_modern_blockstate("smooth_sandstone", dst="aero_smooth_sandstone")
    import_modern_item_model("smooth_sandstone", dst="aero_smooth_sandstone")
    import_modern_blockstate("smooth_sandstone_stairs")
    import_modern_model("smooth_sandstone_slab")
    import_modern_model("smooth_sandstone_slab_top")
    slab_blockstates("smooth_sandstone", "smooth_sandstone_slab", "smooth_sandstone_slab_top", "smooth_sandstone")
    import_modern_blockstate("sandstone_wall")
    import_modern_model("sandstone_wall_inventory")
    for i in ("smooth_sandstone_stairs", "sandstone_wall"):
        import_modern_item_model(i)
    if not REAL120_DIR:
        return
    base_dir = os.path.join(REAL120_DIR, "textures", "entity", "villager")
    for name, prof in (("aero_unemployed", None), ("aero_mason", "mason")):
        img = Image.open(os.path.join(base_dir, "villager.png")).convert("RGBA")
        layers = [os.path.join(base_dir, "type", "plains.png")]
        if prof:
            layers.append(os.path.join(base_dir, "profession", prof + ".png"))
        for lp in layers:
            img = Image.alpha_composite(img, Image.open(lp).convert("RGBA").crop((0, 0, 64, 64)))
        out = img.copy()
        # robe (0,38) 8x20x6 in 1.20 -> 8x18x6 in 1.12: keep the top 16 rows of its sides and the 2-row hem
        out.paste(img.crop((0, 44, 28, 60)), (0, 44))
        out.paste(img.crop((0, 62, 28, 64)), (0, 60))
        out.paste(Image.new("RGBA", (28, 2), (0, 0, 0, 0)), (0, 62))
        dp = path("textures/entity/villager/%s.png" % name)
        os.makedirs(os.path.dirname(dp), exist_ok=True)
        out.save(dp)
        written["textures"] += 1


BATCH14_WALLS = ["brick", "stone_brick", "mossy_stone_brick", "nether_brick", "red_nether_brick", "end_stone_brick",
                 "prismarine", "red_sandstone"]
BATCH14_STAIRS = ["mossy_stone_brick", "end_stone_brick", "red_nether_brick", "prismarine", "prismarine_brick",
                  "dark_prismarine", "smooth_quartz", "smooth_red_sandstone"]
# slab -> its double slab's (full block's) 1.20 model
BATCH14_SLABS = {"mossy_stone_brick": "mossy_stone_bricks", "end_stone_brick": "end_stone_bricks",
                 "red_nether_brick": "red_nether_bricks", "prismarine": "prismarine",
                 "prismarine_brick": "prismarine_bricks", "dark_prismarine": "dark_prismarine",
                 "smooth_quartz": "smooth_quartz", "smooth_red_sandstone": "smooth_red_sandstone",
                 "cut_sandstone": "cut_sandstone", "cut_red_sandstone": "cut_red_sandstone"}


def make_batch14():
    """Minecraft 1.20 batch 14: the walls, stairs and slabs 1.14 gave the old stones, smooth quartz, smooth red
    sandstone, quartz bricks, cracked and chiseled nether bricks."""
    for b in ("smooth_quartz", "quartz_bricks", "cracked_nether_bricks", "chiseled_nether_bricks"):
        import_modern_blockstate(b)
        import_modern_item_model(b)
    # (1.12's cut red sandstone already has the blockstate and item model "smooth_red_sandstone")
    import_modern_blockstate("smooth_red_sandstone", dst="aero_smooth_red_sandstone")
    import_modern_item_model("smooth_red_sandstone", dst="aero_smooth_red_sandstone")
    for w in BATCH14_WALLS:
        import_modern_blockstate(w + "_wall")
        import_modern_model(w + "_wall_inventory")
        import_modern_item_model(w + "_wall")
    for st in BATCH14_STAIRS:
        import_modern_blockstate(st + "_stairs")
        import_modern_item_model(st + "_stairs")
    for sl, full in BATCH14_SLABS.items():
        half = import_modern_model(sl + "_slab")
        top = import_modern_model(sl + "_slab_top")
        slab_blockstates(sl, half, top, import_modern_model(full))
    # 1.14's plain stone stairs and slab, under Aero names (1.12 already uses "stone_stairs" and "stone_slab")
    import_modern_blockstate("stone_stairs", dst="aero_stone_stairs")
    import_modern_item_model("stone_stairs", dst="aero_stone_stairs")
    slab_blockstates("aero_stone", import_modern_model("stone_slab"), import_modern_model("stone_slab_top"),
                     import_modern_model("stone"))
    import_modern_blockstate("calibrated_sculk_sensor")
    import_modern_item_model("calibrated_sculk_sensor")
    # the piglin head (skull type 6), drawn like the other heads
    item_model("skull_piglin", {"parent": "item/skull"})


def make_batch17():
    """Minecraft 1.20 batch 17 (part 4): the debug stick and the jigsaw block."""
    import_modern_item_model("debug_stick")
    import_modern_blockstate("jigsaw")
    import_modern_item_model("jigsaw")


def make_batch16():
    """Minecraft 1.20 batch 16: 1.13's plain pumpkin, the light's item pictures, leather horse armor."""
    import_modern_blockstate("pumpkin", dst="aero_pumpkin")
    import_modern_item_model("pumpkin", dst="aero_pumpkin")
    for i in range(16):
        import_modern_item_model("light_%02d" % i)
    import_modern_item_model("leather_horse_armor")
    make_leather_horse_armor()
    plain_mansion_pumpkins()


def plain_mansion_pumpkins():
    """The woodland mansion's pumpkin farm room (1x2_a8) grows 1.13's plain pumpkins, like 1.20's."""
    sys.path.insert(0, HERE)
    import convert_villages as cv
    p = path("structures/mansion/1x2_a8.nbt")
    d = cv.load_nbt(p)
    changed = False
    for e in d[1]["palette"][1]:
        if e[1]["Name"][1] == "minecraft:pumpkin":
            e[1]["Name"] = ("str", "minecraft:aero_pumpkin")
            e[1].pop("Properties", None)
            changed = True
    if changed:
        cv.save_nbt(p, d)


# 1.20's horse model (64x64) and 1.12's (128x128): each box's texture offset and size (u, v, w, h, d)
HORSE_120 = {"body": (0, 32, 10, 10, 22), "neck": (0, 35, 4, 12, 7), "head": (0, 13, 6, 5, 7),
             "mane": (56, 36, 2, 16, 2), "mouth": (0, 25, 4, 5, 5), "leg": (48, 21, 4, 11, 4)}
HORSE_112 = {"body": (0, 34, 10, 10, 24), "neck": (0, 12, 4, 14, 8), "head": (0, 0, 5, 5, 7),
             "mane": (58, 0, 2, 16, 4), "upper_mouth": (24, 18, 4, 3, 6), "lower_mouth": (24, 27, 4, 2, 5),
             "back_leg": [(78, 29, 4, 9, 5), (96, 29, 4, 9, 5)], "front_leg": [(44, 29, 3, 8, 4), (60, 29, 3, 8, 4)],
             "shin": [(78, 43, 3, 5, 3), (96, 43, 3, 5, 3), (44, 41, 3, 5, 3), (60, 41, 3, 5, 3)],
             "hoof": [(78, 51, 4, 3, 4), (96, 51, 4, 3, 4), (44, 51, 4, 3, 4), (60, 51, 4, 3, 4)]}


def box_faces(u, v, w, h, d):
    """A model box's 6 texture rectangles (x, y, width, height), the way 1.12 and 1.20 both lay them out."""
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "west": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "east": (u + d + w, v + d, d, h), "south": (u + d + w + d, v + d, w, h)}


def make_leather_horse_armor():
    """1.12's horse model is 1.12's (128x128 texture), so 1.20's leather horse armor (for the 1.14 model, 64x64)
    is moved box face by box face onto it: body, neck, head, mane, mouth (split into 1.12's upper and lower
    jaw) and the legs (each 1.20 leg split into 1.12's thigh, shin and hoof)."""
    dst = path("textures/entity/horse/armor/horse_armor_leather.png")
    if REAL120_DIR is None:
        return
    src = Image.open(os.path.join(REAL120_DIR, "textures", "entity", "horse", "armor",
                                  "horse_armor_leather.png")).convert("RGBA")
    out = Image.new("RGBA", (128, 128), (0, 0, 0, 0))

    def put(sbox, dbox, rows=None):
        sf, df = box_faces(*sbox), box_faces(*dbox)
        for face in sf:
            sx, sy, sw, sh = sf[face]
            dx, dy, dw, dh = df[face]
            if rows and face not in ("up", "down"):
                # only these rows (as a share of the height) of the 1.20 side faces
                a, b = rows
                sy, sh = sy + int(round(sh * a)), max(1, int(round(sh * b)) - int(round(sh * a)))
            if dw <= 0 or dh <= 0 or sw <= 0 or sh <= 0:
                continue
            if rows and face == "up" and rows[0] > 0 or rows and face == "down" and rows[1] < 1:
                continue
            part = src.crop((sx, sy, sx + sw, sy + sh)).resize((dw, dh), Image.NEAREST)
            out.paste(part, (dx, dy))

    put(HORSE_120["body"], HORSE_112["body"])
    put(HORSE_120["neck"], HORSE_112["neck"])
    put(HORSE_120["head"], HORSE_112["head"])
    put(HORSE_120["mane"], HORSE_112["mane"])
    put(HORSE_120["mouth"], HORSE_112["upper_mouth"], (0.0, 0.6))
    put(HORSE_120["mouth"], HORSE_112["lower_mouth"], (0.6, 1.0))
    for thigh in HORSE_112["back_leg"] + HORSE_112["front_leg"]:
        put(HORSE_120["leg"], thigh, (0.0, 0.55))
    for shin in HORSE_112["shin"]:
        put(HORSE_120["leg"], shin, (0.55, 0.8))
    for hoof in HORSE_112["hoof"]:
        put(HORSE_120["leg"], hoof, (0.75, 1.0))
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    out.save(dst)


def expand_variants(js, props):
    """Add properties a modern blockstate leaves out: every variant is copied for each value
    (keys sorted by property name, the way 1.12 writes them)."""
    import itertools
    out = {}
    for key, model in js["variants"].items():
        base = dict(kv.split("=") for kv in key.split(",") if kv and kv != "normal")
        for combo in itertools.product(*[vals for _, vals in props]):
            d = dict(base)
            d.update({n: v for (n, _), v in zip(props, combo)})
            out[",".join("%s=%s" % (k, d[k]) for k in sorted(d))] = copy.deepcopy(model)
    return {"variants": out}


# 1.20 names of blocks 1.12 already has, as (1.12 name, data). 1.20 names not listed are used
# as they are (Aero's own blocks); the game skips recipes whose items don't exist.
FLAT_112 = {"stone": ("stone", 0), "granite": ("stone", 1), "polished_granite": ("stone", 2),
            "diorite": ("stone", 3), "polished_diorite": ("stone", 4), "andesite": ("stone", 5),
            "polished_andesite": ("stone", 6), "stone_bricks": ("stonebrick", 0),
            "mossy_stone_bricks": ("stonebrick", 1), "cracked_stone_bricks": ("stonebrick", 2),
            "chiseled_stone_bricks": ("stonebrick", 3), "sandstone": ("sandstone", 0),
            "chiseled_sandstone": ("sandstone", 1), "cut_sandstone": ("sandstone", 2),
            "red_sandstone": ("red_sandstone", 0), "chiseled_red_sandstone": ("red_sandstone", 1),
            "cut_red_sandstone": ("red_sandstone", 2), "quartz_block": ("quartz_block", 0),
            "chiseled_quartz_block": ("quartz_block", 1), "quartz_pillar": ("quartz_block", 2),
            "prismarine": ("prismarine", 0), "prismarine_bricks": ("prismarine", 1),
            "dark_prismarine": ("prismarine", 2), "end_stone_bricks": ("end_bricks", 0),
            "nether_bricks": ("nether_brick", 0), "red_nether_bricks": ("red_nether_brick", 0),
            "bricks": ("brick_block", 0), "mossy_cobblestone": ("mossy_cobblestone", 0),
            "smooth_stone_slab": ("stone_slab", 0), "sandstone_slab": ("stone_slab", 1),
            "cobblestone_slab": ("stone_slab", 3), "brick_slab": ("stone_slab", 4),
            "stone_brick_slab": ("stone_slab", 5), "nether_brick_slab": ("stone_slab", 6),
            "quartz_slab": ("stone_slab", 7), "red_sandstone_slab": ("stone_slab2", 0),
            "cobblestone_stairs": ("stone_stairs", 0), "cobblestone_wall": ("cobblestone_wall", 0),
            "mossy_cobblestone_wall": ("cobblestone_wall", 1),
            # 1.20's plain stone slab and stairs: 1.12 uses these names for other blocks
            "stone_slab": ("aero_stone_slab", 0), "stone_stairs": ("aero_stone_stairs", 0)}


def make_stonecutting_11():
    """1.20.1's stonecutter recipes in 1.12 names, read by AeroStonecutting."""
    # the 1.20.1 data pack (recipes); its converted list is kept in the repo, so this is optional
    src = os.environ.get("AERO_DATA1201", "/home/claude/packs/data1201/data/minecraft/recipes")
    cache = os.path.join(MODEL_CACHE, "stonecutting_1201.json")
    if os.path.isdir(src):
        raw = []
        for n in sorted(os.listdir(src)):
            if n.endswith("_stonecutting.json"):
                with open(os.path.join(src, n)) as f:
                    js = json.load(f)
                if js.get("type") != "minecraft:stonecutting":
                    continue
                ing = js["ingredient"]
                ing = ing[0] if isinstance(ing, list) else ing
                if "item" not in ing:
                    continue
                raw.append([ing["item"].replace("minecraft:", ""), js["result"].replace("minecraft:", ""),
                            js.get("count", 1)])
        with open(cache, "w") as f:
            json.dump(raw, f, indent=1)
            f.write("\n")
    with open(cache) as f:
        raw = json.load(f)
    out = []
    for a, b, n in raw:
        ia = FLAT_112.get(a, (a, 0))
        ib = FLAT_112.get(b, (b, 0))
        if ia is None or ib is None:
            continue
        out.append({"in": ia[0], "inData": ia[1], "out": ib[0], "outData": ib[1], "count": n})
    write_json("aero/stonecutting.json", out, "recipes")


def modern_name(ref):
    """'minecraft:block/cherry_planks' -> 'cherry_planks'."""
    ref = ref.replace("minecraft:", "")
    return ref[len("block/"):] if ref.startswith("block/") else ref


# Modern "draw nothing" block models have no elements. 1.12 would call that a
# missing model (purple/black), so they get one zero-size element instead.
INVISIBLE_ELEMENT = {"from": [8, 8, 8], "to": [8, 8, 8],
                     "faces": {"up": {"uv": [0, 0, 0, 0], "texture": "#particle"}}}


def import_modern_model(name, is_parent=False, done=None, force_263=False):
    """Import a modern block model and its whole parent chain. Returns the 1.12 model
    name to use. Templates (parents) live in aero_modern/ so they can never replace
    a vanilla 1.12 model of the same name; so does any model whose name 1.12 already uses."""
    done = done if done is not None else {}
    if name in done:
        return done[name]
    if name == "block" or name.startswith("builtin/"):
        return name
    out = ("aero_modern/" + name) if (is_parent or name in vanilla_models()) else name
    done[name] = out
    cp = os.path.join(MODEL_CACHE, "modern", name + ".json")
    if REAL_DIR:
        src = real_src("models/block", name + ".json", force_263)
        with open(src) as f:
            js = convert_modern_model(json.load(f))
        os.makedirs(os.path.dirname(cp), exist_ok=True)
        with open(cp, "w") as f:
            json.dump(js, f, indent=2)
            f.write("\n")
    with open(cp) as f:
        js = json.load(f)
    if "parent" in js:
        p = modern_name(js["parent"])
        js["parent"] = "block/" + import_modern_model(p, True, done, force_263)
    elif not is_parent and not js.get("elements"):
        js["elements"] = [INVISIBLE_ELEMENT]
    model(out, js)
    return out


def import_modern_blockstate(block, dst=None, extra=None, force_263=False):
    """Import a modern blockstate (+ models) for a block whose 1.12 properties match."""
    cp = os.path.join(MODEL_CACHE, "modern_blockstates", block + ".json")
    if REAL_DIR:
        with open(real_src("blockstates", block + ".json", force_263)) as f:
            js = json.load(f)
        os.makedirs(os.path.dirname(cp), exist_ok=True)
        with open(cp, "w") as f:
            json.dump(js, f, indent=2)
            f.write("\n")
    with open(cp) as f:
        js = json.load(f)
    done = {}

    def fix(entry):
        for e in (entry if isinstance(entry, list) else [entry]):
            e["model"] = import_modern_model(modern_name(e["model"]), False, done, force_263)

    if "variants" in js and "" in js["variants"]:
        js["variants"]["normal"] = js["variants"].pop("")
    for v in (js.get("variants") or {}).values():
        fix(v)
    for part in js.get("multipart") or []:
        fix(part["apply"])
        if "when" in part:
            part["when"] = fix_when(part["when"])
    if extra:
        js.setdefault("variants", {}).update(extra)
    blockstate(dst or block, js)
    return js


def fix_when(w):
    """1.12 multipart conditions: several keys in one object are ANDed, and "OR" works,
    but there is no "AND" key (added later), so {"AND": [{a}, {b}]} becomes {a, b}."""
    if isinstance(w, dict) and "AND" in w:
        merged = {}
        for part in w["AND"]:
            part = fix_when(part)
            if "OR" in part or "AND" in part:
                raise SystemExit("can't convert nested multipart condition %r" % (w,))
            merged.update(part)
        return merged
    if isinstance(w, dict) and "OR" in w:
        return {"OR": [fix_when(x) for x in w["OR"]]}
    return w


FACE_ROT180 = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "up", "down": "down"}


def straw_bed_item_model(head, foot):
    """26.3 draws the straw bed item as both halves; 1.12 needs one model, so the
    halves are turned 180 degrees, put one after the other, and shrunk to fit."""
    els = []

    def add(model, dz):
        for e in model["elements"]:
            f, t = e["from"], e["to"]
            # 180 deg about Y, then move by (16, 0, dz), then scale by 0.5 around (8, 0, 16) -> (8, 0, 8)
            pts = []
            for p in (f, t):
                x, y, z = 16 - p[0], p[1], dz - p[2]
                pts.append([8 + (x - 8) * 0.5, y * 0.5, 8 + (z - 16) * 0.5])
            nf = [min(pts[0][i], pts[1][i]) for i in range(3)]
            nt = [max(pts[0][i], pts[1][i]) for i in range(3)]
            faces = {}
            for fn, fc in e["faces"].items():
                fc = dict(fc)
                fc.pop("cullface", None)
                if fn in ("up", "down"):
                    fc["rotation"] = (fc.get("rotation", 0) + 180) % 360
                faces[FACE_ROT180[fn]] = fc
            els.append({"from": nf, "to": nt, "faces": faces})

    add(head, 16)
    add(foot, 32)
    return {"parent": "block/block", "textures": head["textures"], "elements": els,
            "display": {"gui": {"rotation": [30, 160, 0], "translation": [0, 2, 0], "scale": [0.9, 0.9, 0.9]},
                        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
                        "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
                        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0],
                                                  "scale": [0.5, 0.5, 0.5]},
                        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0],
                                                  "scale": [0.6, 0.6, 0.6]},
                        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0],
                                                 "scale": [0.6, 0.6, 0.6]}}}


# ----------------------------------------------------------------------------
# models + blockstates
# ----------------------------------------------------------------------------

def simple_block(name, model_obj):
    blockstate(name, {"variants": {"normal": {"model": name}}})
    model(name, model_obj)
    item_from_block(name)


def make_netherite():
    blockstate("ancient_debris", {"variants": {"normal": {"model": "ancient_debris"}}})
    model("ancient_debris", {"parent": "block/cube_column",
                             "textures": {"end": "blocks/ancient_debris_top", "side": "blocks/ancient_debris_side"}})
    item_from_block("ancient_debris")
    simple_block("netherite_block", {"parent": "block/cube_all", "textures": {"all": "blocks/netherite_block"}})

    for t in ("sword", "shovel", "pickaxe", "axe", "hoe"):
        item_generated("netherite_" + t, "items/netherite_" + t, handheld=True)
    for t in ("ingot", "scrap", "helmet", "chestplate", "leggings", "boots"):
        item_generated("netherite_" + t, "items/netherite_" + t)


PLANK_SWAP = {"blocks/planks_oak": "blocks/poplar_planks",
              "blocks/door_wood_lower": "blocks/poplar_door_bottom",
              "blocks/door_wood_upper": "blocks/poplar_door_top",
              "blocks/trapdoor": "blocks/poplar_trapdoor"}


def make_poplar():
    for name, side, end in (("poplar_log", "blocks/poplar_log", "blocks/poplar_log_top"),
                            ("stripped_poplar_log", "blocks/stripped_poplar_log",
                             "blocks/stripped_poplar_log_top")):
        bark = name.replace("_log", "_bark")
        blockstate(name, {"variants": {"axis=y": {"model": name}, "axis=z": {"model": name, "x": 90},
                                       "axis=x": {"model": name, "x": 90, "y": 90},
                                       "axis=none": {"model": bark}}})
        model(name, {"parent": "block/cube_column", "textures": {"end": end, "side": side}})
        model(bark, {"parent": "block/cube_all", "textures": {"all": side}})
        item_from_block(name)

    simple_block("poplar_planks", {"parent": "block/cube_all", "textures": {"all": "blocks/poplar_planks"}})

    # stairs (vanilla oak stairs, retextured)
    for src, dst in (("oak_stairs", "poplar_stairs"), ("oak_inner_stairs", "poplar_inner_stairs"),
                     ("oak_outer_stairs", "poplar_outer_stairs")):
        retexture(src, dst, PLANK_SWAP)
    rename_models_in_blockstate("oak_stairs", "poplar_stairs",
                                {"oak_stairs": "poplar_stairs", "oak_inner_stairs": "poplar_inner_stairs",
                                 "oak_outer_stairs": "poplar_outer_stairs"})
    item_from_block("poplar_stairs")

    # slabs
    retexture("half_slab_oak", "half_slab_poplar", PLANK_SWAP)
    retexture("upper_slab_oak", "upper_slab_poplar", PLANK_SWAP)
    blockstate("poplar_slab", {"variants": {"half=bottom,variant=default": {"model": "half_slab_poplar"},
                                            "half=top,variant=default": {"model": "upper_slab_poplar"}}})
    blockstate("double_poplar_slab", {"variants": {"variant=default": {"model": "poplar_planks"}}})
    item_from_block("poplar_slab", "half_slab_poplar")

    # fence + gate
    for part in ("post", "side", "inventory"):
        retexture("oak_fence_" + part, "poplar_fence_" + part, PLANK_SWAP)
    rename_models_in_blockstate("fence", "poplar_fence",
                                {"oak_fence_post": "poplar_fence_post", "oak_fence_side": "poplar_fence_side"})
    item_from_block("poplar_fence", "poplar_fence_inventory")
    gate_names = {}
    for m in ("oak_fence_gate_closed", "oak_fence_gate_open", "oak_wall_gate_closed", "oak_wall_gate_open"):
        n = m.replace("oak_", "poplar_")
        retexture(m, n, PLANK_SWAP)
        gate_names[m] = n
    rename_models_in_blockstate("fence_gate", "poplar_fence_gate", gate_names)
    item_from_block("poplar_fence_gate", "poplar_fence_gate_closed")

    # door
    door_names = {}
    for m in ("wooden_door_bottom", "wooden_door_bottom_rh", "wooden_door_top", "wooden_door_top_rh"):
        n = m.replace("wooden_door", "poplar_door")
        retexture(m, n, PLANK_SWAP)
        door_names[m] = n
    rename_models_in_blockstate("wooden_door", "poplar_door", door_names)
    item_generated("poplar_door", "items/poplar_door")

    # trapdoor
    trap_names = {}
    for m in ("wooden_trapdoor_bottom", "wooden_trapdoor_top", "wooden_trapdoor_open"):
        n = m.replace("wooden_trapdoor", "poplar_trapdoor")
        retexture(m, n, PLANK_SWAP)
        trap_names[m] = n
    rename_models_in_blockstate("trapdoor", "poplar_trapdoor", trap_names)
    item_from_block("poplar_trapdoor", "poplar_trapdoor_bottom")

    # button + pressure plate
    for m in ("wooden_button", "wooden_button_pressed", "wooden_button_inventory"):
        retexture(m, m.replace("wooden_", "poplar_"), PLANK_SWAP)
    rename_models_in_blockstate("wooden_button", "poplar_button",
                                {"wooden_button": "poplar_button", "wooden_button_pressed": "poplar_button_pressed"})
    item_from_block("poplar_button", "poplar_button_inventory")
    for m in ("wooden_pressure_plate_up", "wooden_pressure_plate_down"):
        retexture(m, m.replace("wooden_", "poplar_"), PLANK_SWAP)
    rename_models_in_blockstate("wooden_pressure_plate", "poplar_pressure_plate",
                                {"wooden_pressure_plate_up": "poplar_pressure_plate_up",
                                 "wooden_pressure_plate_down": "poplar_pressure_plate_down"})
    item_from_block("poplar_pressure_plate", "poplar_pressure_plate_up")

    # sapling + leaves (leaves use block/leaves, but no color handler is registered,
    # so their color comes only from the texture)
    blockstate("poplar_sapling", {"variants": {"normal": {"model": "poplar_sapling"}}})
    model("poplar_sapling", {"parent": "block/cross", "textures": {"cross": "blocks/poplar_sapling"}})
    item_generated("poplar_sapling", "blocks/poplar_sapling")
    for c in ("red", "orange", "yellow"):
        n = c + "_poplar_leaves"
        simple_block(n, {"parent": "block/leaves", "textures": {"all": "blocks/" + n}})


def box(frm, to, faces, rot=None):
    el = {"from": frm, "to": to, "faces": faces}
    if rot:
        el["rotation"] = rot
    return el


def face(tex, uv=None, cull=None):
    f = {"texture": tex}
    if uv:
        f["uv"] = uv
    if cull:
        f["cullface"] = cull
    return f


def button_models(prefix, planks_tex):
    for m in ("wooden_button", "wooden_button_pressed", "wooden_button_inventory"):
        retexture(m, m.replace("wooden", prefix), {"blocks/planks_oak": planks_tex})
    rename_models_in_blockstate("wooden_button", prefix + "_button",
                                {"wooden_button": prefix + "_button",
                                 "wooden_button_pressed": prefix + "_button_pressed"})
    item_from_block(prefix + "_button", prefix + "_button_inventory")


def log_with_none(block, none_model, none_side_tex=None):
    """Modern log blockstates have axis x/y/z; 1.12 logs also have axis=none (bark on all sides)."""
    if none_side_tex:
        model(none_model, {"parent": "block/cube_all", "textures": {"all": none_side_tex}})
    else:
        import_modern_model(none_model)
    import_modern_blockstate(block, extra={"axis=none": {"model": none_model}})


def slab_blockstates(prefix, half_model, top_model, full_model):
    blockstate(prefix + "_slab", {"variants": {"half=bottom,variant=default": {"model": half_model},
                                               "half=top,variant=default": {"model": top_model}}})
    blockstate("double_" + prefix + "_slab", {"variants": {"variant=default": {"model": full_model}}})
    item_from_block(prefix + "_slab", half_model)


def make_1_20_wood():
    # Poplar wood (26.3)
    for b in ("poplar_wood", "stripped_poplar_wood"):
        log_with_none(b, b)
        item_from_block(b)

    # ---- Cherry ----
    for b in ("cherry_log", "stripped_cherry_log", "cherry_wood", "stripped_cherry_wood"):
        none = b.replace("_log", "_wood")
        log_with_none(b, none)
        item_from_block(b, b if "wood" in b else b + "_y")  # cherry logs use per-axis models
    for b in ("cherry_planks", "cherry_stairs", "cherry_fence", "cherry_fence_gate", "cherry_door",
              "cherry_trapdoor", "cherry_pressure_plate", "pink_petals"):
        import_modern_blockstate(b)
    import_modern_model("cherry_slab")
    import_modern_model("cherry_slab_top")
    slab_blockstates("cherry", "cherry_slab", "cherry_slab_top", "cherry_planks")
    button_models("cherry", "blocks/cherry_planks")
    import_modern_model("cherry_fence_inventory")
    item_from_block("cherry_planks")
    item_from_block("cherry_stairs")
    item_from_block("cherry_fence", "cherry_fence_inventory")
    item_from_block("cherry_fence_gate")
    item_from_block("cherry_trapdoor", "cherry_trapdoor_bottom")
    item_from_block("cherry_pressure_plate")
    item_generated("cherry_door", "items/cherry_door")
    item_generated("pink_petals", "items/pink_petals")
    blockstate("cherry_sapling", {"variants": {"normal": {"model": "cherry_sapling"}}})
    model("cherry_sapling", {"parent": "block/cross", "textures": {"cross": "blocks/cherry_sapling"}})
    item_generated("cherry_sapling", "blocks/cherry_sapling")
    simple_block("cherry_leaves", {"parent": "block/leaves", "textures": {"all": "blocks/cherry_leaves"}})

    # ---- Bamboo ----
    log_with_none("bamboo_block", "bamboo_block_bark", "blocks/bamboo_block")
    log_with_none("stripped_bamboo_block", "stripped_bamboo_block_bark", "blocks/stripped_bamboo_block")
    item_from_block("bamboo_block", "bamboo_block_y")
    item_from_block("stripped_bamboo_block", "stripped_bamboo_block_y")
    for b in ("bamboo_planks", "bamboo_mosaic", "bamboo_stairs", "bamboo_mosaic_stairs", "bamboo_fence",
              "bamboo_fence_gate", "bamboo_door", "bamboo_trapdoor", "bamboo_pressure_plate"):
        import_modern_blockstate(b)
    for m in ("bamboo_slab", "bamboo_slab_top", "bamboo_mosaic_slab", "bamboo_mosaic_slab_top",
              "bamboo_fence_inventory"):
        import_modern_model(m)
    slab_blockstates("bamboo", "bamboo_slab", "bamboo_slab_top", "bamboo_planks")
    slab_blockstates("bamboo_mosaic", "bamboo_mosaic_slab", "bamboo_mosaic_slab_top", "bamboo_mosaic")
    button_models("bamboo", "blocks/bamboo_planks")
    for b in ("bamboo_planks", "bamboo_mosaic", "bamboo_stairs", "bamboo_mosaic_stairs", "bamboo_fence_gate",
              "bamboo_pressure_plate"):
        item_from_block(b)
    # (1.20's bamboo fence item model has no particle texture: the missing texture's. Its own one, like the post's)
    model("bamboo_fence_inventory", {"parent": "block/aero_modern/custom_fence_inventory",
                                     "textures": {"texture": "blocks/bamboo_fence", "particle": "blocks/bamboo_fence_particle"}})
    item_from_block("bamboo_fence", "bamboo_fence_inventory")
    item_from_block("bamboo_trapdoor", "bamboo_trapdoor_bottom")
    item_generated("bamboo_door", "items/bamboo_door")


def make_flora_and_functional():
    # Red shrub: plain (untinted) cross
    blockstate("red_shrub", {"variants": {"normal": {"model": "red_shrub"}}})
    model("red_shrub", {"parent": "block/cross", "textures": {"cross": "blocks/red_shrub"}})
    item_generated("red_shrub", "blocks/red_shrub")

    # Shelf mushroom: two growth stages (age 0 small, age 1 large). FACING = the way it sticks out.
    st0, st1 = cached_model("shelf_mushroom_stage0"), cached_model("shelf_mushroom_stage1")
    if st0 and st1 and tex_exists("blocks/shelf_mushroom_stage1"):
        model("shelf_mushroom_stage0", st0)
        model("shelf_mushroom_stage1", st1)
        rot = {"north": 0, "east": 90, "south": 180, "west": 270}  # Mojang's models stick out to the north
        names = ("shelf_mushroom_stage0", "shelf_mushroom_stage1")
        item_from_block("shelf_mushroom", "shelf_mushroom_stage1")
    else:
        model("shelf_mushroom", {
            "parent": "block/block", "ambientocclusion": False,
            "textures": {"particle": "blocks/shelf_mushroom_top", "top": "blocks/shelf_mushroom_top",
                         "bottom": "blocks/shelf_mushroom_bottom"},
            "elements": [box([1, 7, 0], [15, 10, 7], {
                "up": face("#top", [1, 0, 15, 7]), "down": face("#bottom", [1, 9, 15, 16]),
                "south": face("#top", [1, 6, 15, 9]), "east": face("#top", [9, 6, 16, 9]),
                "west": face("#top", [0, 6, 7, 9]), "north": face("#bottom", [1, 6, 15, 9])})]})
        rot = {"south": 0, "west": 90, "north": 180, "east": 270}  # stand-in sticks out to the south
        names = ("shelf_mushroom", "shelf_mushroom")
        item_from_block("shelf_mushroom")
    sv = {}
    for age in (0, 1):
        for facing, y in rot.items():
            v = {"model": names[age]}
            if y:
                v["y"] = y
            sv["age=%d,facing=%s" % (age, facing)] = v
    blockstate("shelf_mushroom", {"variants": sv})

    # Straw bed: Mojang's 26.3 models (head + foot); item = both halves, shrunk
    head, foot = cached_model("straw_bed_head"), cached_model("straw_bed_foot")
    if head and foot and tex_exists("blocks/straw_bed"):
        model("straw_bed_head", head)
        model("straw_bed_foot", foot)
        item_model("straw_bed", straw_bed_item_model(head, foot))
    else:
        tex = {"particle": "blocks/straw_bed_top", "top": "blocks/straw_bed_top", "side": "blocks/straw_bed_side"}
        mattress = box([0, 0, 0], [16, 3, 16], {
            "up": face("#top"), "down": face("#side", cull="down"),
            "north": face("#side", [0, 13, 16, 16]), "south": face("#side", [0, 13, 16, 16]),
            "east": face("#side", [0, 13, 16, 16]), "west": face("#side", [0, 13, 16, 16])})
        pillow = box([2, 3, 9], [14, 5, 15], {
            "up": face("#top", [2, 9, 14, 15]), "north": face("#side", [2, 11, 14, 13]),
            "south": face("#side", [2, 11, 14, 13]), "east": face("#side", [9, 11, 15, 13]),
            "west": face("#side", [1, 11, 7, 13])})
        model("straw_bed_foot", {"parent": "block/block", "textures": tex, "elements": [mattress]})
        model("straw_bed_head", {"parent": "block/block", "textures": tex, "elements": [mattress, pillow]})
        item_generated("straw_bed", "items/straw_bed")
    variants = {}
    for facing, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
        for part in ("foot", "head"):
            v = {"model": "straw_bed_" + part}
            if y:
                v["y"] = y
            variants["facing=%s,part=%s" % (facing, part)] = v
    blockstate("straw_bed", {"variants": variants})

    # Cushions: the real 26.3 cushion is a 16x4x16 pad (texture laid out like a mob's box)
    cv = {}
    for meta, name, unloc, english in COLORS:
        n = name + "_cushion"
        real = "blocks/cushion_" + name
        if tex_exists(real):
            t = real
            u = {"up": [4, 0, 8, 4], "down": [8, 0, 12, 4], "north": [4, 4, 8, 5], "south": [12, 4, 16, 5],
                 "west": [0, 4, 4, 5], "east": [8, 4, 12, 5]}
            model(n, {"parent": "block/block", "textures": {"particle": t, "pad": t},
                      "elements": [box([0, 0, 0], [16, 4, 16], {
                          k: face("#pad", uv, "down" if k == "down" else None) for k, uv in u.items()})]})
        else:
            t = "blocks/wool_colored_" + name
            model(n, {"parent": "block/block", "textures": {"particle": t, "wool": t},
                      "elements": [
                          box([0, 0, 0], [16, 4, 16], {
                              "up": face("#wool"), "down": face("#wool", cull="down"),
                              "north": face("#wool", [0, 12, 16, 16]), "south": face("#wool", [0, 12, 16, 16]),
                              "east": face("#wool", [0, 12, 16, 16]), "west": face("#wool", [0, 12, 16, 16])})]})
        cv["color=" + name] = {"model": n}
        if tex_exists("items/" + n):
            item_generated(n, "items/" + n)
        else:
            item_from_block(n)
    blockstate("cushion", {"variants": cv})


def make_archaeology():
    # Suspicious sand / gravel: DUSTED 0-3, Mojang's models
    for b in ("suspicious_sand", "suspicious_gravel"):
        import_modern_blockstate(b)
        item_from_block(b, b + "_0")
    # Decorated pot: drawn by its block entity renderer; the block model only gives the
    # breaking particles (terracotta, like 1.20). The item is drawn by the same renderer.
    model("decorated_pot", {"textures": {"particle": "blocks/hardened_clay"}, "elements": [INVISIBLE_ELEMENT]})
    blockstate("decorated_pot", {"variants": {"facing=" + f: {"model": "decorated_pot"}
                                              for f in ("north", "south", "east", "west")}})
    item_model("decorated_pot", {
        "parent": "builtin/entity",
        "display": {
            "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 2, 0.5], "scale": [0.375] * 3},
            "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 2, 0.5], "scale": [0.375] * 3},
            "firstperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.375] * 3},
            "firstperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.375] * 3},
            "gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [0.6] * 3},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 1, 0], "scale": [0.25] * 3},
            "head": {"rotation": [0, 180, 0], "translation": [0, 16, 0], "scale": [1.5] * 3},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.5] * 3}}})
    # Torchflower + its crop, pitcher plant + its crop: Mojang's models
    for b in ("torchflower", "torchflower_crop", "pitcher_crop", "pitcher_plant"):
        import_modern_blockstate(b)
    item_generated("torchflower", "blocks/torchflower")
    item_generated("pitcher_plant", "items/pitcher_plant")
    # Items
    # Brush: Mojang's models; the "brushing" item property picks one of three poses
    # while brushing (the third-person wiggle), like 1.20
    def brush_display(tp_rot, tp_tr):
        return {"firstperson_lefthand": {"rotation": [55, -85, 0], "translation": [8.0, 0.5, -5.5], "scale": [1, 1, 1]},
                "thirdperson_righthand": {"rotation": [0, 0, tp_rot], "translation": tp_tr, "scale": [0.9] * 3},
                "thirdperson_lefthand": {"rotation": [0, 0, -tp_rot], "translation": [-tp_tr[0], tp_tr[1], 0],
                                         "scale": [0.9] * 3}}
    poses = [(0, [4, 2, 0]), (45, [0, 4, 0]), (90, [-4, 2, 0])]
    for i, (rot, tr) in enumerate(poses):
        item_model("brush_brushing_%d" % i, {"parent": "item/generated", "textures": {"layer0": "items/brush"},
                                             "display": brush_display(rot, tr)})
    item_model("brush", {"parent": "item/generated", "textures": {"layer0": "items/brush"},
                         "display": brush_display(45, [0, 4, 0]),
                         "overrides": [{"predicate": {"brushing": v}, "model": "item/brush_brushing_%d" % i}
                                       for i, v in enumerate((0.25, 0.5, 0.75))]})
    for i in ["torchflower_seeds", "pitcher_pod"] + [sh + "_pottery_sherd" for sh in SHERDS]:
        item_generated(i, "items/" + i)


def make_bookshelf_and_signs():
    # Chiseled bookshelf: Mojang's multipart model (6 slots x 4 directions)
    import_modern_blockstate("chiseled_bookshelf")
    item_from_block("chiseled_bookshelf", import_modern_model("chiseled_bookshelf_inventory"))
    # Hanging signs: 26.3 made them block models (1.20.1 drew them with a renderer);
    # the look is the same. Their -67.5 degree chains are converted by fit_rotation().
    for w in HANGING_WOODS:
        import_modern_blockstate(w + "_hanging_sign", force_263=True)
        import_modern_blockstate(w + "_wall_hanging_sign", force_263=True)
        item_generated(w + "_hanging_sign", "items/%s_hanging_sign" % w)


TRIM_PATTERNS = ["coast", "dune", "eye", "host", "raiser", "rib", "sentry", "shaper", "silence", "snout", "spire",
                 "tide", "vex", "ward", "wayfinder", "wild"]
# (material, 1.20 item model index)
TRIM_MATERIALS = [("quartz", 0.1), ("iron", 0.2), ("netherite", 0.3), ("redstone", 0.4), ("copper", 0.5),
                  ("gold", 0.6), ("emerald", 0.7), ("diamond", 0.8), ("lapis", 0.9), ("amethyst", 1.0)]
TRIM_PALETTES = [m for m, _ in TRIM_MATERIALS] + ["iron_darker", "gold_darker", "diamond_darker", "netherite_darker"]
ARMOR_SETS = [("leather", None), ("chainmail", None), ("iron", "iron"), ("golden", "gold"), ("diamond", "diamond"),
              ("netherite", "netherite")]
ARMOR_PIECES = ["helmet", "chestplate", "leggings", "boots"]


def make_trim_textures():
    """1.20 colors its gray trim patterns with a material palette when the game
    starts (paletted_permutations). 1.12 can't, so do the same here once: every
    pattern x palette for worn armor, every armor piece x palette for item icons."""
    if not REAL120_DIR:
        return 0
    base = os.path.join(REAL120_DIR, "textures", "trims")
    key = Image.open(os.path.join(base, "color_palettes", "trim_palette.png")).convert("RGBA")
    keyc = [key.getpixel((x, 0))[:3] for x in range(key.size[0])]
    maps = {}
    for pal in TRIM_PALETTES:
        im = Image.open(os.path.join(base, "color_palettes", pal + ".png")).convert("RGBA")
        maps[pal] = {keyc[i]: im.getpixel((i, 0))[:3] for i in range(len(keyc))}

    def recolor(src, pal, dst):
        im = Image.open(src).convert("RGBA")
        px = im.load()
        for y in range(im.size[1]):
            for x in range(im.size[0]):
                r, g, b, a = px[x, y]
                if a:
                    c = maps[pal].get((r, g, b))
                    if c is None:
                        raise SystemExit("%s has a color %r that is not in the trim palette" % (src, (r, g, b)))
                    px[x, y] = c + (a,)
        dp = path(dst)
        os.makedirs(os.path.dirname(dp), exist_ok=True)
        im.save(dp, optimize=True)

    n = 0
    for pattern in TRIM_PATTERNS:
        for layer in ("", "_leggings"):
            src = os.path.join(base, "models", "armor", pattern + layer + ".png")
            for pal in TRIM_PALETTES:
                recolor(src, pal, "textures/trims/models/armor/%s%s_%s.png" % (pattern, layer, pal))
                n += 1
    for piece in ARMOR_PIECES:
        src = os.path.join(base, "items", piece + "_trim.png")
        for pal in TRIM_PALETTES:
            recolor(src, pal, "textures/items/trim_%s_%s.png" % (piece, pal))
            n += 1
    return n


def make_trims():
    for p in TRIM_PATTERNS:
        item_generated(p + "_armor_trim_smithing_template", "items/%s_armor_trim_smithing_template" % p)
    # trimmed armor icons: the armor's own layers + the colored trim on top, chosen
    # by the "trim_type" item property (same values as 1.20's item models)
    for armor, own in ARMOR_SETS:
        for piece in ARMOR_PIECES:
            name = "%s_%s" % (armor, piece)
            js = read_json("models/item/%s.json" % name)
            layers = [js["textures"][k] for k in ("layer0", "layer1", "layer2") if k in js.get("textures", {})]
            overrides = []
            for mat, index in TRIM_MATERIALS:
                pal = mat + "_darker" if mat == own else mat
                tex = {"layer%d" % i: t for i, t in enumerate(layers)}
                tex["layer%d" % len(layers)] = "items/trim_%s_%s" % (piece, pal)
                item_model("%s_%s_trim" % (name, mat), {"parent": "item/generated", "textures": tex})
                overrides.append({"predicate": {"trim_type": index}, "model": "item/%s_%s_trim" % (name, mat)})
            js["overrides"] = overrides
            item_model(name, js)


def import_modern_item_model(name, dst=None, overrides=False):
    """A Mojang 1.20.1 item model (and its item-model parents) converted to 1.12.
    With overrides=True its "overrides" (predicate -> model) are kept too."""
    cp = os.path.join(MODEL_CACHE, "modern_items", name + ".json")
    if REAL120_DIR:
        with open(os.path.join(REAL120_DIR, "models", "item", name + ".json")) as f:
            raw = json.load(f)
            js = convert_modern_model(raw)
        if overrides and "overrides" in raw:
            js["overrides"] = [{"predicate": o["predicate"], "model": o["model"].replace("minecraft:", "")}
                               for o in raw["overrides"]]
        os.makedirs(os.path.dirname(cp), exist_ok=True)
        with open(cp, "w") as f:
            json.dump(js, f, indent=2)
            f.write("\n")
    with open(cp) as f:
        js = json.load(f)
    parent = js.get("parent", "")
    if parent.startswith("item/") and parent[5:] not in ("generated", "handheld", "handheld_rod"):
        if not os.path.exists(path("models/%s.json" % parent)) or parent[5:] in ("amethyst_bud",):
            import_modern_item_model(parent[5:])
    elif parent.startswith("block/"):
        # point at the 1.12 name the block model was imported as
        pn = parent[len("block/"):]
        if pn in vanilla_models():
            js["parent"] = "block/aero_modern/" + pn
    item_model(dst or name, js)


def make_smithing_copper_amethyst():
    """Minecraft 1.20: Smithing Table, Chain, stripped vanilla logs, the attached
    hanging sign blocks, copper and amethyst (Mojang's 1.20.1 models)."""
    import_modern_blockstate("smithing_table")
    import_modern_item_model("smithing_table")
    import_modern_blockstate("chain")
    import_modern_item_model("chain")
    # stripped oak..dark oak logs; 1.12 logs also have axis=none (stripped wood look)
    for w in VANILLA_WOODS:
        log_with_none("stripped_%s_log" % w, "stripped_%s_wood" % w)
        item_from_block("stripped_%s_log" % w)
    # attached hanging signs: a second block per wood, same blockstate as the hanging sign
    for w in HANGING_WOODS:
        blockstate(w + "_attached_hanging_sign", read_json("blockstates/%s_hanging_sign.json" % w))
    # copper
    for b in ["copper_ore", "raw_copper_block"] + [st + "copper" if st else "copper_block" for st in COPPER_STAGES]:
        import_modern_blockstate(b)
        import_modern_item_model(b)
    for st in COPPER_STAGES:
        import_modern_blockstate(st + "cut_copper")
        import_modern_item_model(st + "cut_copper")
        import_modern_blockstate(st + "cut_copper_stairs")
        import_modern_item_model(st + "cut_copper_stairs")
        half = import_modern_model(st + "cut_copper_slab")
        top = import_modern_model(st + "cut_copper_slab_top")
        slab_blockstates(st + "cut_copper", half, top, st + "cut_copper")
    # amethyst
    for b in ("amethyst_block", "budding_amethyst", "calcite", "smooth_basalt", "tinted_glass"):
        import_modern_blockstate(b)
        import_modern_item_model(b)
    for b in AMETHYST_BUDS:
        import_modern_blockstate(b)
        import_modern_item_model(b)
    for i in ("raw_copper", "copper_ingot", "amethyst_shard", "netherite_upgrade_smithing_template"):
        import_modern_item_model(i)


def make_deepslate_bees():
    """Minecraft 1.20 batch 3: the deepslate set and its ores, waxed copper (the
    unwaxed models), the lightning rod, bee nest, beehive, honey and honeycomb
    blocks, cornflower, lily of the valley, honeycomb, honey bottle, spyglass."""
    simple = ["deepslate", "cobbled_deepslate", "polished_deepslate", "deepslate_bricks", "cracked_deepslate_bricks",
              "deepslate_tiles", "cracked_deepslate_tiles", "chiseled_deepslate", "tuff",
              "lightning_rod", "bee_nest", "beehive", "honeycomb_block", "honey_block", "cornflower",
              "lily_of_the_valley"] + ["deepslate_%s_ore" % o for o in DEEPSLATE_ORE_NAMES]
    for b in simple:
        import_modern_blockstate(b)
        import_modern_item_model(b)
    # 1.20's redstone ore has lit=true/false; 1.12 has a separate lit block
    lit = read_json("blockstates/deepslate_redstone_ore.json")
    v = lit["variants"]
    first = v.get("lit=false") or v.get("normal") or list(v.values())[0]
    blockstate("deepslate_redstone_ore", {"variants": {"normal": first}})
    blockstate("lit_deepslate_redstone_ore", {"variants": {"normal": first}})
    for prefix, full in DEEPSLATE_SHAPED:
        import_modern_blockstate(prefix + "_stairs")
        import_modern_item_model(prefix + "_stairs")
        half = import_modern_model(prefix + "_slab")
        top = import_modern_model(prefix + "_slab_top")
        slab_blockstates(prefix, half, top, full)
    # waxed copper looks exactly like the unwaxed block (1.20 uses the same models)
    for st in COPPER_STAGES:
        full = st + "copper" if st else "copper_block"
        waxed_full = "waxed_" + st + "copper" if st else "waxed_copper_block"
        for src, dst in ((full, waxed_full), (st + "cut_copper", "waxed_" + st + "cut_copper"),
                         (st + "cut_copper_stairs", "waxed_" + st + "cut_copper_stairs")):
            blockstate(dst, read_json("blockstates/%s.json" % src))
            item_model(dst, read_json("models/item/%s.json" % src))
        for kind in ("", "double_"):
            blockstate(kind + "waxed_" + st + "cut_copper_slab",
                       read_json("blockstates/%s%scut_copper_slab.json" % (kind, st)))
        item_model("waxed_" + st + "cut_copper_slab", read_json("models/item/%scut_copper_slab.json" % st))
    for i in ("honeycomb", "honey_bottle", "spyglass", "spyglass_in_hand", "blue_dye", "white_dye", "black_dye",
              "brown_dye"):
        import_modern_item_model(i)
    # campfires: 1.20's blockstate has facing + lit; 1.12's block also has signal_fire (looks the same)
    for c in ("campfire", "soul_campfire"):
        js = import_modern_blockstate(c)
        variants = {}
        for key, v in js["variants"].items():
            for sig in ("false", "true"):
                variants[key + ",signal_fire=" + sig] = v
        blockstate(c, {"variants": variants})
        import_modern_item_model(c)
    # deepslate walls: BlockAeroWall has 1.20's none/low/tall sides, so 1.20's blockstate fits as it is
    for w in DEEPSLATE_WALLS:
        import_modern_blockstate(w + "_wall")
        import_modern_model(w + "_wall_inventory")
        import_modern_item_model(w + "_wall")


def make_batch5():
    """Minecraft 1.20 batch 5: candles and candle cakes, scaffolding, the blackstone
    family, basalt, the lantern, the sniffer egg, the glow item frame, glow ink sac,
    bamboo rafts."""
    for c in CANDLES:
        import_modern_blockstate(c)
        import_modern_item_model(c)
        import_modern_blockstate(c + "_cake")
    for b in ("scaffolding", "blackstone", "polished_blackstone", "polished_blackstone_bricks",
              "cracked_polished_blackstone_bricks", "chiseled_polished_blackstone", "gilded_blackstone", "basalt",
              "polished_basalt", "lantern", "sniffer_egg", "polished_blackstone_pressure_plate"):
        import_modern_blockstate(b)
        import_modern_item_model(b)
    for prefix, full in BLACKSTONE_SHAPED:
        import_modern_blockstate(prefix + "_stairs")
        import_modern_item_model(prefix + "_stairs")
        half = import_modern_model(prefix + "_slab")
        top = import_modern_model(prefix + "_slab_top")
        slab_blockstates(prefix, half, top, full)
        import_modern_blockstate(prefix + "_wall")
        import_modern_model(prefix + "_wall_inventory")
        import_modern_item_model(prefix + "_wall")
    # the button: 1.12's stone button blockstate (facing up/down/sides) with 1.20's texture
    for m in ("stone_button", "stone_button_pressed", "stone_button_inventory"):
        retexture(m, m.replace("stone", "polished_blackstone"), {"blocks/stone": "blocks/polished_blackstone"})
    rename_models_in_blockstate("stone_button", "polished_blackstone_button",
                                {"stone_button": "polished_blackstone_button",
                                 "stone_button_pressed": "polished_blackstone_button_pressed"})
    item_from_block("polished_blackstone_button", "polished_blackstone_button_inventory")
    # the glow item frame: 1.12's item frame models with 1.20's glowing back (RenderItemFrame draws them)
    for m in ("item_frame", "item_frame_map"):
        retexture(m, "glow_" + m, {"blocks/itemframe_background": "blocks/glow_item_frame"})
    blockstate("glow_item_frame", {"variants": {"normal": {"model": "glow_item_frame"},
                                                "map": {"model": "glow_item_frame_map"}}})
    for i in ("glow_ink_sac", "glow_item_frame", "bamboo_raft", "bamboo_chest_raft"):
        import_modern_item_model(i)


def make_batch6():
    """Minecraft 1.20 batch 6: crimson and warped wood and plants, nylium, soul soil,
    soul fire, soul torch and lantern, crying obsidian, lodestone, nether gold ore,
    shroomlight, warped wart block, lush cave blocks, 1.20's cobblestone walls,
    the crossbow and the other new items."""
    for w in NETHER_WOODS:
        log_with_none(w + "_stem", w + "_hyphae")
        log_with_none("stripped_%s_stem" % w, "stripped_%s_hyphae" % w)
        log_with_none(w + "_hyphae", w + "_hyphae")
        log_with_none("stripped_%s_hyphae" % w, "stripped_%s_hyphae" % w)
        for b in (w + "_stem", "stripped_%s_stem" % w, w + "_hyphae", "stripped_%s_hyphae" % w):
            import_modern_item_model(b)
        for b in ("planks", "stairs", "fence", "fence_gate", "door", "trapdoor", "pressure_plate", "nylium",
                  "fungus", "roots"):
            import_modern_blockstate("%s_%s" % (w, b))
        import_modern_model(w + "_slab")
        import_modern_model(w + "_slab_top")
        slab_blockstates(w, w + "_slab", w + "_slab_top", w + "_planks")
        button_models(w, "blocks/%s_planks" % w)
        import_modern_model(w + "_fence_inventory")
        for b in ("planks", "stairs", "fence", "fence_gate", "trapdoor", "pressure_plate", "nylium", "fungus",
                  "roots", "door"):
            import_modern_item_model("%s_%s" % (w, b))
    for b in ("weeping_vines", "weeping_vines_plant", "twisting_vines", "twisting_vines_plant", "nether_sprouts",
              "warped_wart_block", "soul_soil", "soul_fire", "soul_lantern", "crying_obsidian", "lodestone",
              "nether_gold_ore", "shroomlight", "moss_block", "moss_carpet", "azalea", "flowering_azalea",
              "azalea_leaves", "flowering_azalea_leaves", "cave_vines", "cave_vines_plant", "spore_blossom",
              "rooted_dirt", "hanging_roots"):
        import_modern_blockstate(b)
    for i in ("weeping_vines", "twisting_vines", "nether_sprouts", "warped_wart_block", "soul_soil", "soul_lantern",
              "soul_torch", "crying_obsidian", "lodestone", "nether_gold_ore", "shroomlight", "moss_block",
              "moss_carpet", "azalea", "flowering_azalea", "azalea_leaves", "flowering_azalea_leaves",
              "spore_blossom", "rooted_dirt", "hanging_roots", "glow_berries", "warped_fungus_on_a_stick",
              "music_disc_pigstep", "piglin_banner_pattern"):
        import_modern_item_model(i)
    # the soul torch: 1.12's torch is one block with facing up/north/south/west/east
    wall = import_modern_blockstate("soul_wall_torch", dst="aero_tmp_soul_wall_torch")
    os.remove(path("blockstates/aero_tmp_soul_wall_torch.json"))
    written["blockstates"] -= 1
    variants = dict(wall["variants"])
    variants["facing=up"] = {"model": import_modern_model("soul_torch")}
    blockstate("soul_torch", {"variants": variants})
    # the crossbow, with its pulling / loaded models
    for m in ("crossbow_pulling_0", "crossbow_pulling_1", "crossbow_pulling_2", "crossbow_arrow",
              "crossbow_firework"):
        import_modern_item_model(m)
    import_modern_item_model("crossbow", overrides=True)
    # 1.20's walls for cobblestone and mossy cobblestone (low and tall sides)
    for w in ("cobblestone", "mossy_cobblestone"):
        import_modern_blockstate(w + "_wall")
        import_modern_model(w + "_wall_inventory")
        import_modern_item_model(w + "_wall")


# 26.3's sign block texture -> 1.20's sign entity texture (64x32): (entity box, block box, flip vertically).
# Worked out by matching the woods both have: every region is an exact copy.
SIGN_ENTITY_FROM_BLOCK = [((2, 2, 26, 14), (0, 2, 24, 14), False), ((28, 2, 52, 14), (0, 16, 24, 28), False),
                          ((2, 0, 26, 2), (0, 0, 24, 2), False), ((26, 0, 50, 2), (0, 28, 24, 30), True),
                          ((0, 2, 2, 14), (24, 16, 26, 28), False), ((26, 2, 28, 14), (24, 2, 26, 14), False),
                          ((4, 14, 6, 16), (28, 30, 30, 32), True), ((2, 14, 4, 16), (28, 30, 30, 32), True),
                          ((0, 16, 2, 30), (30, 16, 32, 30), False), ((2, 16, 4, 30), (28, 0, 30, 14), False),
                          ((4, 16, 6, 30), (30, 0, 32, 14), False), ((6, 16, 8, 30), (28, 16, 30, 30), False)]


def poplar_sign_entity_texture():
    """1.20 has no poplar: its sign's entity texture is made from 26.3's poplar sign block texture."""
    if not REAL_DIR:
        return
    from PIL import ImageOps
    src = Image.open(os.path.join(REAL_DIR, "textures", "block", "poplar_sign.png")).convert("RGBA")
    out = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    for ebox, bbox, flip in SIGN_ENTITY_FROM_BLOCK:
        part = src.crop(bbox)
        out.paste(ImageOps.flip(part) if flip else part, ebox[:2])
    p = path("textures/entity/signs/poplar.png")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    out.save(p)


def make_batch7():
    """Minecraft 1.20 batch 7: standing and wall signs of every 1.20 wood, glow lichen,
    big and small dripleaves, the respawn anchor and the plants 1.12 can't pot."""
    # Signs: 26.3's block models (they look like 1.20.1's renderer); the text is drawn by the game
    for w in SIGN_WOODS:
        import_modern_blockstate(w + "_sign", force_263=True)
        import_modern_blockstate(w + "_wall_sign", force_263=True)
        item_generated(w + "_sign", "items/%s_sign" % w)
    # Glow lichen: 4 blocks (floor/ceiling faces) share 1.20's multipart blockstate
    js = import_modern_blockstate("glow_lichen")
    for name in ("floor_glow_lichen", "ceiling_glow_lichen", "floor_ceiling_glow_lichen"):
        blockstate(name, js)
    import_modern_item_model("glow_lichen")
    for b in ("big_dripleaf", "big_dripleaf_stem", "small_dripleaf", "respawn_anchor"):
        import_modern_blockstate(b)
    for i in ("big_dripleaf", "small_dripleaf", "respawn_anchor"):
        import_modern_item_model(i)
    poplar_sign_entity_texture()
    # Flower pots: 1.20's potted plants added to 1.12's flower pot blockstate
    pot = read_json("blockstates/flower_pot.json")
    for contents, mdl in POTTED_120:
        pot["variants"]["contents=" + contents] = {"model": import_modern_model(mdl)}
    blockstate("flower_pot", pot)


def make_batch8():
    """Minecraft 1.20 batch 8: the waterlogged big dripleaf (a block of its own here), infested and
    reinforced deepslate, the axolotl and tropical fish buckets and the Relic disc."""
    # the big dripleaf holding water looks the same (the water is drawn by the game)
    blockstate("waterlogged_big_dripleaf", read_json("blockstates/big_dripleaf.json"))
    for b in ("infested_deepslate", "reinforced_deepslate"):
        import_modern_blockstate(b)
        import_modern_item_model(b)
    for i in ("axolotl_bucket", "tropical_fish_bucket", "music_disc_relic"):
        import_modern_item_model(i)


def make_batch9():
    """Minecraft 1.20 batch 9: the cod, salmon and pufferfish buckets, the trident (flat in the
    inventory, 3D in hand, turned round while charging), the nautilus shell, the drowned's loot."""
    for i in ("cod_bucket", "salmon_bucket", "pufferfish_bucket", "nautilus_shell", "trident", "trident_throwing"):
        import_modern_item_model(i)
    import_modern_item_model("trident_in_hand", overrides=True)
    # the ocean blocks (water in them is drawn by the game; a sea pickle out of water is the dead one)
    for b in OCEAN_BLOCKS:
        import_modern_blockstate(b)
        if "wall_fan" not in b and b not in ("tall_seagrass", "kelp_plant"):
            import_modern_item_model(b)
    import_modern_item_model("dried_kelp")
    # ---- mangrove wood ----
    for b in ("mangrove_log", "stripped_mangrove_log", "mangrove_wood", "stripped_mangrove_wood"):
        log_with_none(b, b.replace("_log", "_wood"))
        import_modern_item_model(b)
    for b in ("mangrove_planks", "mangrove_stairs", "mangrove_fence", "mangrove_fence_gate", "mangrove_door",
              "mangrove_trapdoor", "mangrove_pressure_plate", "mangrove_leaves", "mangrove_propagule",
              "mangrove_roots", "muddy_mangrove_roots", "mud", "packed_mud", "mud_bricks", "mud_brick_stairs",
              "mud_brick_wall", "frogspawn", "ochre_froglight", "verdant_froglight", "pearlescent_froglight"):
        import_modern_blockstate(b)
    import_modern_model("mangrove_slab")
    import_modern_model("mangrove_slab_top")
    slab_blockstates("mangrove", "mangrove_slab", "mangrove_slab_top", "mangrove_planks")
    import_modern_model("mud_bricks")  # the double slab and the item (the placed block is mirrored)
    import_modern_model("mud_brick_slab")
    import_modern_model("mud_brick_slab_top")
    slab_blockstates("mud_brick", "mud_brick_slab", "mud_brick_slab_top", "mud_bricks")
    button_models("mangrove", "blocks/mangrove_planks")
    import_modern_model("mangrove_fence_inventory")
    import_modern_model("mud_brick_wall_inventory")
    for i in ("mangrove_planks", "mangrove_stairs", "mangrove_slab", "mangrove_fence", "mangrove_fence_gate",
              "mangrove_trapdoor", "mangrove_pressure_plate", "mangrove_button", "mangrove_door",
              "mangrove_leaves", "mangrove_propagule", "mangrove_roots", "muddy_mangrove_roots", "mud", "packed_mud",
              "mud_bricks", "mud_brick_stairs", "mud_brick_slab", "mud_brick_wall", "frogspawn", "ochre_froglight",
              "verdant_froglight", "pearlescent_froglight", "tadpole_bucket"):
        import_modern_item_model(i)
    # cauldron water is tinted by the biome's water color, as in 1.20 (the texture is grey now)
    for lvl in (1, 2, 3):
        rel = "models/block/cauldron_level%d.json" % lvl
        js = read_json(rel)
        for el in js.get("elements", []):
            for face in el.get("faces", {}).values():
                if face.get("texture") == "#water":
                    face["tintindex"] = 0
        model("cauldron_level%d" % lvl, js)
    write_json("loot_tables/entities/drowned.json", {"pools": [
        {"rolls": 1, "entries": [{"type": "item", "name": "minecraft:rotten_flesh", "weight": 1, "functions": [
            {"function": "set_count", "count": {"min": 0, "max": 2}},
            {"function": "looting_enchant", "count": {"min": 0, "max": 1}}]}]},
        {"rolls": 1, "conditions": [{"condition": "killed_by_player"},
                                    {"condition": "random_chance_with_looting", "chance": 0.11,
                                     "looting_multiplier": 0.02}],
         "entries": [{"type": "item", "name": "minecraft:copper_ingot", "weight": 1}]}]}, "recipes")


def aero_sound_names():
    """Every sound event AeroSounds.java registers."""
    import re
    with open(os.path.join(HERE, "..", "src", "game", "java", "net", "minecraft", "init", "AeroSounds.java")) as f:
        src = f.read()
    names = [n for n in re.findall(r'sound\("([^"]+)"\)', src) if "..." not in n]
    for t in re.findall(r'type\("([^"]+)"\)', src):
        if "..." not in t:
            names += ["block.%s.%s" % (t, k) for k in ("break", "step", "place", "hit", "fall")]
    return names


SOUND_SUBTITLES = {}
MAX_SOUND_VARIANTS = 6  # keeps the download small; 1.20 has up to 14 of some
# The Nether's music and ambience are long (1.20.1 ships 150 MB of them, some at 400 kbit/s):
# they are made smaller (Ogg Vorbis quality 0, about 50-60 kbit/s) to keep the download small.
SMALLER_SOUNDS = ("music/", "ambient/nether/", "records/relic", "records/5", "records/otherside")


# Minecraft 1.20 batch 18: the overworld, menu, creative, End and underwater music and the old music discs, smaller
# still (mono, 22 kHz, quality 0: about 23 kbit/s) so the 4 hours of them add about 40 MB, not 350
LOW_SOUNDS = ("music/game/", "music/menu/", "records/")
KEEP_SOUNDS = ("music/game/nether/", "records/relic", "records/5", "records/otherside", "records/pigstep")
# 1.12's own music and disc events, filled from 1.20.1's (1.12 name, 1.20 name)
DISCS112 = ["13", "cat", "blocks", "chirp", "far", "mall", "mellohi", "stal", "strad", "ward", "11", "wait"]
LEGACY_MUSIC = [(n, n) for n in ("music.game", "music.menu", "music.creative", "music.end", "music.credits", "music.dragon")] + [
    ("record." + d, "music_disc." + d) for d in DISCS112] + [
    # (the bug sweep: 1.12's small slimes jumped and landed without a sound; 1.20's do)
    ("entity.small_slime.jump", "entity.slime.jump_small"), ("entity.small_slime.squish", "entity.slime.squish_small")]


def low_ogg(src, dst):
    import subprocess
    if os.path.exists(dst) and os.path.getsize(dst) < os.path.getsize(src):
        return  # (already made smaller, or the base build's own, smaller file)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", src, "-map_metadata", "-1", "-ac", "1", "-ar", "22050", "-c:a", "libvorbis",
                    "-q:a", "0", dst], check=True)


def smaller_ogg(src, dst):
    import subprocess
    if os.path.exists(dst) and os.path.getmtime(dst) >= os.path.getmtime(src) and os.path.getsize(dst) < os.path.getsize(src):
        return
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", src, "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", "0",
                    dst], check=True)


def make_batch10():
    """Minecraft 1.20 batch 10: mangrove and cherry boats, chest boats; turtles (eggs, scute, the
    turtle shell with its trims), the heart of the sea and the conduit."""
    for i in BATCH10_ITEM_TEXTURES:
        import_modern_item_model(i)
    import_modern_blockstate("turtle_egg")
    # the turtle shell's trimmed icons (no darker palette: no trim material is turtle)
    js = read_json("models/item/turtle_helmet.json")
    overrides = []
    for mat, index in TRIM_MATERIALS:
        item_model("turtle_helmet_%s_trim" % mat, {"parent": "item/generated", "textures": {
            "layer0": "items/turtle_helmet", "layer1": "items/trim_helmet_%s" % mat}})
        overrides.append({"predicate": {"trim_type": index}, "model": "item/turtle_helmet_%s_trim" % mat})
    js["overrides"] = overrides
    item_model("turtle_helmet", js)
    # the conduit: drawn by its block entity renderer (the item too, like 1.20); the block model
    # only gives the breaking particles
    model("conduit", {"textures": {"particle": "blocks/conduit"}, "elements": [INVISIBLE_ELEMENT]})
    blockstate("conduit", {"variants": {"normal": {"model": "conduit"}}})
    with open(os.path.join(REAL120_DIR or "", "models", "item", "conduit.json")) if REAL120_DIR else open(
            os.path.join(MODEL_CACHE, "conduit_item.json")) as f:
        conduit = json.load(f)
    if REAL120_DIR:
        os.makedirs(MODEL_CACHE, exist_ok=True)
        with open(os.path.join(MODEL_CACHE, "conduit_item.json"), "w") as f:
            json.dump(conduit, f, indent=2)
    item_model("conduit", {"parent": "builtin/entity", "textures": {"particle": "blocks/conduit"},
                           "display": conduit["display"]})
    # the vanilla woods' bark and stripped bark blocks, and the trapdoors, buttons and pressure plates
    # 1.12 only had in oak (1.13+)
    planks_tex = {"oak": "planks_oak", "spruce": "planks_spruce", "birch": "planks_birch", "jungle": "planks_jungle",
                  "acacia": "planks_acacia", "dark_oak": "planks_big_oak"}
    bark = {"oak": "log_oak", "spruce": "log_spruce", "birch": "log_birch", "jungle": "log_jungle",
            "acacia": "log_acacia", "dark_oak": "log_big_oak"}
    for w in BOAT_WOODS_120[:6]:
        for b, tex in ((w + "_wood", "blocks/" + bark[w]), ("stripped_%s_wood" % w, "blocks/stripped_%s_log" % w)):
            # (bark on every side: one model for every axis, like 1.20's)
            model(b, {"parent": "block/cube_all", "textures": {"all": tex}})
            blockstate(b, {"variants": {"axis=" + a: {"model": b} for a in ("x", "y", "z", "none")}})
            item_from_block(b)
        if w == "oak":
            continue
        for b in (w + "_trapdoor", w + "_pressure_plate"):
            import_modern_blockstate(b)
        button_models(w, "blocks/" + planks_tex[w])
        item_from_block(w + "_trapdoor", w + "_trapdoor_bottom")
        item_from_block(w + "_pressure_plate")


def make_sounds():
    """1.20.1's sound files and sounds.json entries for the AeroSounds events (+ subtitles)."""
    import shutil
    from collections import OrderedDict
    names = aero_sound_names()
    cache = os.path.join(HERE, "aero_sounds.json")
    if REAL120_DIR:
        with open(os.path.join(REAL120_DIR, "sounds.json")) as f:
            sj = json.load(f)
        with open(os.path.join(REAL120_DIR, "lang", "en_us.json"), encoding="utf-8") as f:
            lang120 = json.load(f)
        entries = OrderedDict()
        for n, n120 in [(x, x) for x in names] + LEGACY_MUSIC:
            e = sj[n120]
            out = {"sounds": []}
            variants = []
            for snd in e["sounds"]:
                if isinstance(snd, str):
                    snd = {"name": snd}
                if snd.get("type") == "event":
                    # (1.12 can't point at another event: use that event's sounds)
                    for sub in sj[snd["name"]]["sounds"]:
                        sub = {"name": sub} if isinstance(sub, str) else dict(sub)
                        if sub.get("type") == "event":
                            raise SystemExit("sound event %s refers to another event twice" % n)
                        variants.append(sub)
                else:
                    variants.append(snd)
            if not variants:
                # 1.20 leaves some events silent (no sounds: fungus hit/fall). 1.12 can't
                # play an event with no sounds, and refuses the whole sounds.json for a
                # volume of 0, so it gets one sound at an inaudible volume.
                step = n.rsplit(".", 1)[0] + ".step"
                first = sj[step]["sounds"][0]
                variants = [{"name": first if isinstance(first, str) else first["name"], "volume": 0.001}]
            if n.startswith("music") or n.startswith("record."):
                picked = variants  # (every song)
            elif n.startswith("ambient.") and len(variants) > MAX_SOUND_VARIANTS:
                # (the Nether's extra sounds come in kinds: take some of each kind)
                step = len(variants) / float(MAX_SOUND_VARIANTS)
                picked = [variants[int(i * step)] for i in range(MAX_SOUND_VARIANTS)]
            else:
                picked = variants[:MAX_SOUND_VARIANTS]
            for snd in picked:
                out["sounds"].append({k: snd[k] for k in ("name", "volume", "pitch", "weight", "stream") if k in snd})
                src = os.path.join(REAL120_DIR, "sounds", snd["name"] + ".ogg")
                dst = path("sounds/%s.ogg" % snd["name"])
                os.makedirs(os.path.dirname(dst), exist_ok=True)
                if snd["name"].startswith("random/") and os.path.exists(dst):
                    continue  # 1.12's own sound (e.g. random/click): keep it
                if snd["name"].startswith(LOW_SOUNDS) and not snd["name"].startswith(KEEP_SOUNDS):
                    low_ogg(src, dst)
                elif snd["name"].startswith(SMALLER_SOUNDS):
                    smaller_ogg(src, dst)
                else:
                    shutil.copyfile(src, dst)
            if "subtitle" in e:
                out["subtitle"] = e["subtitle"]
                out["subtitle_text"] = lang120.get(e["subtitle"], "")
            entries[n] = out
        with open(cache, "w") as f:
            json.dump(entries, f, indent=2)
            f.write("\n")
    with open(cache) as f:
        entries = json.load(f, object_pairs_hook=OrderedDict)
    with open(path("sounds.json")) as f:
        ours = json.load(f, object_pairs_hook=OrderedDict)
    subtitles = {}
    for n, e in entries.items():
        e = OrderedDict(e)
        if "subtitle_text" in e:
            subtitles[e["subtitle"]] = e.pop("subtitle_text")
        for snd in e["sounds"]:
            if not os.path.exists(path("sounds/%s.ogg" % snd["name"])):
                raise SystemExit("missing sound file sounds/%s.ogg" % snd["name"])
        ours[n] = e
    with open(path("sounds.json"), "w") as f:
        json.dump(ours, f, indent=2)
        f.write("\n")
    return len(entries), subtitles


def add_loot(table, item, weight):
    """An extra loot pool (1 roll: the item with weight/100, otherwise nothing). Added
    after the vanilla pools, so what vanilla puts in the chest stays the same."""
    rel = "loot_tables/%s.json" % table
    js = read_json(rel)
    name = "minecraft:" + item
    pools = [p for p in js.get("pools", []) if not any(e.get("name") == name for e in p.get("entries", []))]
    pools.append({"rolls": 1, "entries": [{"type": "item", "name": name, "weight": weight},
                                          {"type": "empty", "weight": 100 - weight}]})
    js["pools"] = pools
    write_json(rel, js, "recipes")


def patch_trim_loot():
    # where 1.20 hides each template, mapped onto 1.12 structures (the four trail
    # ruins templates come from suspicious gravel instead, see TileEntityBrushable)
    for table, pattern, weight in (
            ("chests/desert_pyramid", "dune", 14), ("chests/jungle_temple", "wild", 33),
            ("chests/woodland_mansion", "vex", 50), ("chests/stronghold_corridor", "eye", 10),
            ("chests/stronghold_crossing", "eye", 10), ("chests/stronghold_library", "eye", 50),
            ("chests/stronghold_library", "ward", 10), ("chests/stronghold_library", "silence", 3),
            ("chests/nether_bridge", "rib", 7),
            ("chests/end_city_treasure", "spire", 7), ("chests/simple_dungeon", "sentry", 10),
            ("chests/village_blacksmith", "coast", 15), ("entities/elder_guardian", "tide", 20)):
        add_loot(table, pattern + "_armor_trim_smithing_template", weight)
    # the Netherite Upgrade and the snout template come from bastions now, like 1.20
    # (loot_tables/chests/bastion_*.json, made by convert_bastions.py)
    remove_loot("chests/nether_bridge", "netherite_upgrade_smithing_template")
    remove_loot("chests/nether_bridge", "snout_armor_trim_smithing_template")


def remove_loot(table, item):
    """Takes out the extra pool add_loot once added for this item."""
    rel = "loot_tables/%s.json" % table
    js = read_json(rel)
    name = "minecraft:" + item
    js["pools"] = [p for p in js.get("pools", []) if not any(e.get("name") == name for e in p.get("entries", []))]
    write_json(rel, js, "recipes")


def make_bamboo_plant():
    # Mojang's models: 4 random stalk shapes per thickness + leaves, and the shoot
    import_modern_blockstate("bamboo")
    import_modern_blockstate("bamboo_sapling")
    item_model("bamboo", {"parent": "item/handheld", "textures": {"layer0": "items/bamboo"}})


def make_colored_stairs_and_slabs():
    stairs_bs = read_json("blockstates/oak_stairs.json")
    for material, tex_prefix, full_model in (("wool", "blocks/wool_colored_", "%s_wool"),
                                             ("concrete", "blocks/concrete_", "%s_concrete")):
        for meta, name, unloc, english in COLORS:
            t = tex_prefix + name
            base = "%s_%s" % (name, material)
            for kind, parent in (("stairs", "block/stairs"), ("inner_stairs", "block/inner_stairs"),
                                 ("outer_stairs", "block/outer_stairs")):
                model("%s_%s" % (base, kind), {"parent": parent, "textures": {"bottom": t, "top": t, "side": t}})
            js = copy.deepcopy(stairs_bs)
            for v in js["variants"].values():
                v["model"] = v["model"].replace("oak_", base + "_")
            blockstate(base + "_stairs", js)
            item_from_block(base + "_stairs")
            model(base + "_slab", {"parent": "block/half_slab", "textures": {"bottom": t, "top": t, "side": t}})
            model(base + "_upper_slab",
                  {"parent": "block/upper_slab", "textures": {"bottom": t, "top": t, "side": t}})
            item_from_block(base + "_slab")

        for suffix, colors in (("", COLORS[:8]), ("2", COLORS[8:])):
            half, double = {}, {}
            for meta, name, unloc, english in colors:
                base = "%s_%s" % (name, material)
                half["color=%s,half=bottom" % name] = {"model": base + "_slab"}
                half["color=%s,half=top" % name] = {"model": base + "_upper_slab"}
                double["color=%s" % name] = {"model": full_model % name}
            blockstate("%s_slab%s" % (material, suffix), {"variants": half})
            blockstate("double_%s_slab%s" % (material, suffix), {"variants": double})


# ----------------------------------------------------------------------------
# recipes
# ----------------------------------------------------------------------------

RECIPES = {}


def shaped(name, pattern, key, result, count=1, data=None, group=None):
    r = {"type": "crafting_shaped", "pattern": pattern, "key": key,
         "result": {"item": "minecraft:" + result, "count": count, "data": data or 0}}
    if group:
        r["group"] = group
    RECIPES[name] = r


def shapeless(name, ingredients, result, count=1, data=None, group=None):
    r = {"type": "crafting_shapeless", "ingredients": ingredients,
         "result": {"item": "minecraft:" + result, "count": count, "data": data or 0}}
    if group:
        r["group"] = group
    RECIPES[name] = r


def it(name, data=0):
    # Always give "data": 1.12 refuses a recipe that leaves it out for an item
    # with variants (e.g. any slab item), and one bad recipe stops all of them loading.
    return {"item": "minecraft:" + name, "data": data}


def make_recipes():
    P = it("poplar_planks")
    shapeless("netherite_ingot", [it("netherite_scrap")] * 4 + [it("gold_ingot")] * 4, "netherite_ingot")
    shaped("netherite_block", ["###", "###", "###"], {"#": it("netherite_ingot")}, "netherite_block")
    shapeless("netherite_ingot_from_netherite_block", [it("netherite_block")], "netherite_ingot", 9)

    shapeless("poplar_planks", [it("poplar_log")], "poplar_planks", 4, group="planks")
    shapeless("poplar_planks_from_stripped_log", [it("stripped_poplar_log")], "poplar_planks", 4,
              group="planks")
    shaped("poplar_stairs", ["#  ", "## ", "###"], {"#": P}, "poplar_stairs", 4, group="wooden_stairs")
    shaped("poplar_slab", ["###"], {"#": P}, "poplar_slab", 6, group="wooden_slab")
    shaped("poplar_fence", ["W#W", "W#W"], {"#": it("stick"), "W": P}, "poplar_fence", 3,
           group="wooden_fence")
    shaped("poplar_fence_gate", ["#W#", "#W#"], {"#": it("stick"), "W": P}, "poplar_fence_gate", 1,
           group="wooden_fence_gate")
    shaped("poplar_door", ["##", "##", "##"], {"#": P}, "poplar_door", 3, group="wooden_door")
    shaped("poplar_trapdoor", ["###", "###"], {"#": P}, "poplar_trapdoor", 2)
    shapeless("poplar_button", [P], "poplar_button")
    shaped("poplar_pressure_plate", ["##"], {"#": P}, "poplar_pressure_plate")

    shaped("straw_bed", ["###"], {"#": it("hay_block")}, "straw_bed", 4)
    shapeless("mushroom_stew_from_shelf_mushroom", [it("shelf_mushroom"), it("shelf_mushroom"), it("bowl")],
              "mushroom_stew")

    # Poplar wood
    shaped("poplar_wood", ["##", "##"], {"#": it("poplar_log")}, "poplar_wood", 3, group="bark")
    shaped("stripped_poplar_wood", ["##", "##"], {"#": it("stripped_poplar_log")}, "stripped_poplar_wood", 3,
           group="bark")
    shapeless("poplar_planks_from_wood", [it("poplar_wood")], "poplar_planks", 4, group="planks")
    shapeless("poplar_planks_from_stripped_wood", [it("stripped_poplar_wood")], "poplar_planks", 4, group="planks")

    # Cherry + Bamboo (Minecraft 1.20), crimson + warped (batch 6)
    for w in ("cherry", "bamboo", "crimson", "warped", "mangrove"):
        Pw = it(w + "_planks")
        shaped(w + "_stairs", ["#  ", "## ", "###"], {"#": Pw}, w + "_stairs", 4, group="wooden_stairs")
        shaped(w + "_slab", ["###"], {"#": Pw}, w + "_slab", 6, group="wooden_slab")
        shaped(w + "_fence", ["W#W", "W#W"], {"#": it("stick"), "W": Pw}, w + "_fence", 3, group="wooden_fence")
        shaped(w + "_fence_gate", ["#W#", "#W#"], {"#": it("stick"), "W": Pw}, w + "_fence_gate", 1,
               group="wooden_fence_gate")
        shaped(w + "_door", ["##", "##", "##"], {"#": Pw}, w + "_door", 3, group="wooden_door")
        shaped(w + "_trapdoor", ["###", "###"], {"#": Pw}, w + "_trapdoor", 2, group="wooden_trapdoor")
        shapeless(w + "_button", [Pw], w + "_button", group="wooden_button")
        shaped(w + "_pressure_plate", ["##"], {"#": Pw}, w + "_pressure_plate", group="wooden_pressure_plate")
    for src in ("cherry_log", "stripped_cherry_log", "cherry_wood", "stripped_cherry_wood"):
        shapeless("cherry_planks_from_" + src, [it(src)], "cherry_planks", 4, group="planks")
    shaped("cherry_wood", ["##", "##"], {"#": it("cherry_log")}, "cherry_wood", 3, group="bark")
    shaped("stripped_cherry_wood", ["##", "##"], {"#": it("stripped_cherry_log")}, "stripped_cherry_wood", 3,
           group="bark")
    # 1.12 has no bamboo plant: a bamboo block is made from 9 sugar cane instead of 9 bamboo
    shaped("bamboo_block", ["###", "###", "###"], {"#": it("bamboo")}, "bamboo_block", 1)
    shaped("stick_from_bamboo_item", ["#", "#"], {"#": it("bamboo")}, "stick", 1, group="sticks")
    shapeless("bamboo_planks_from_block", [it("bamboo_block")], "bamboo_planks", 2, group="planks")
    shapeless("bamboo_planks_from_stripped_block", [it("stripped_bamboo_block")], "bamboo_planks", 2,
              group="planks")
    shaped("bamboo_mosaic", ["#", "#"], {"#": it("bamboo_slab")}, "bamboo_mosaic", 1)
    shaped("bamboo_mosaic_stairs", ["#  ", "## ", "###"], {"#": it("bamboo_mosaic")}, "bamboo_mosaic_stairs", 4)
    shaped("bamboo_mosaic_slab", ["###"], {"#": it("bamboo_mosaic")}, "bamboo_mosaic_slab", 6)

    # Armor trim templates: copy one with 7 diamonds + its block (as in 1.20)
    dup = {"coast": it("cobblestone"), "dune": it("sandstone"), "eye": it("end_stone"), "host": it("hardened_clay"),
           "raiser": it("hardened_clay"), "rib": it("netherrack"), "sentry": it("cobblestone"),
           "shaper": it("hardened_clay"), "silence": it("cobbled_deepslate"), "snout": it("blackstone"),
           "spire": it("purpur_block"), "tide": it("prismarine"), "vex": it("cobblestone"),
           "ward": it("cobbled_deepslate"), "wayfinder": it("hardened_clay"), "wild": it("mossy_cobblestone")}
    for p in TRIM_PATTERNS:
        t = p + "_armor_trim_smithing_template"
        shaped(t, ["DTD", "DMD", "DDD"], {"D": it("diamond"), "T": it(t), "M": dup[p]}, t, 2)
    # Chiseled bookshelf: 6 planks + 3 wooden slabs (any wood)
    planks_any = [it("planks", d) for d in range(6)] + [it(w + "_planks") for w in ("poplar", "cherry", "bamboo",
                                                                                     "crimson", "warped", "mangrove")]
    slabs_any = [it("wooden_slab", d) for d in range(6)] + [it(w + "_slab") for w in ("poplar", "cherry", "bamboo",
                                                                                      "crimson", "warped", "mangrove")]
    shaped("chiseled_bookshelf", ["###", "XXX", "###"], {"#": planks_any, "X": slabs_any}, "chiseled_bookshelf")
    # Hanging signs: 2 chains + 6 stripped logs, like 1.20
    logs = {w: it("stripped_%s_log" % w) for w in VANILLA_WOODS}
    logs.update({"poplar": it("stripped_poplar_log"), "cherry": it("stripped_cherry_log"),
                 "bamboo": it("stripped_bamboo_block"), "crimson": it("stripped_crimson_stem"),
                 "warped": it("stripped_warped_stem"), "mangrove": it("stripped_mangrove_log")})
    for w in HANGING_WOODS:
        shaped(w + "_hanging_sign", ["C C", "###", "###"], {"C": it("chain"), "#": logs[w]},
               w + "_hanging_sign", 6, group="hanging_sign")
    # Archaeology (Minecraft 1.20)
    shaped("brush", ["F", "C", "S"], {"F": it("feather"), "C": it("copper_ingot"), "S": it("stick")}, "brush")
    # Smithing table, chain, stripped logs (Minecraft 1.20)
    shaped("smithing_table", ["@@", "##", "##"], {"@": it("iron_ingot"), "#": planks_any}, "smithing_table")
    shaped("chain", ["N", "I", "N"], {"N": it("iron_nugget"), "I": it("iron_ingot")}, "chain")
    for i, w in enumerate(VANILLA_WOODS):
        shapeless("%s_planks_from_stripped_log" % w, [it("stripped_%s_log" % w)], "planks", 4, data=i,
                  group="planks")
    shaped("netherite_upgrade_smithing_template", ["DTD", "DND", "DDD"],
           {"D": it("diamond"), "T": it("netherite_upgrade_smithing_template"), "N": it("netherrack")},
           "netherite_upgrade_smithing_template", 2)
    # Copper (Minecraft 1.20; no stonecutter or waxing in 1.12)
    shaped("copper_block", ["###", "###", "###"], {"#": it("copper_ingot")}, "copper_block")
    shapeless("copper_ingot_from_copper_block", [it("copper_block")], "copper_ingot", 9)
    shaped("raw_copper_block", ["###", "###", "###"], {"#": it("raw_copper")}, "raw_copper_block")
    shapeless("raw_copper", [it("raw_copper_block")], "raw_copper", 9)
    for st in COPPER_STAGES:
        full = st + "copper" if st else "copper_block"
        cut = st + "cut_copper"
        shaped(cut, ["##", "##"], {"#": it(full)}, cut, 4)
        shaped(cut + "_stairs", ["#  ", "## ", "###"], {"#": it(cut)}, cut + "_stairs", 4)
        shaped(cut + "_slab", ["###"], {"#": it(cut)}, cut + "_slab", 6)
    # Amethyst (Minecraft 1.20)
    shaped("amethyst_block", ["##", "##"], {"#": it("amethyst_shard")}, "amethyst_block")
    shaped("tinted_glass", [" A ", "AGA", " A "], {"A": it("amethyst_shard"), "G": it("glass")}, "tinted_glass", 2)
    shaped("decorated_pot_simple", [" # ", "# #", " # "], {"#": it("brick")}, "decorated_pot")
    shapeless("orange_dye_from_torchflower", [it("torchflower")], "dye", 1, data=14, group="orange_dye")
    shapeless("cyan_dye_from_pitcher_plant", [it("pitcher_plant")], "dye", 2, data=6, group="cyan_dye")

    any_slab = [it("wooden_slab", d) for d in range(6)] + [it("poplar_slab"), it("cherry_slab"),
                                                           it("bamboo_slab"), it("crimson_slab"), it("warped_slab")]
    for meta, name, unloc, english in COLORS:
        wool = it("wool", meta)
        concrete = it("concrete", meta)
        shaped(name + "_cushion", ["W", "S"], {"W": wool, "S": any_slab}, "cushion", 1, data=meta,
               group="cushion")
        shaped(name + "_wool_stairs", ["#  ", "## ", "###"], {"#": wool}, name + "_wool_stairs", 4,
               group="wool_stairs")
        shaped(name + "_concrete_stairs", ["#  ", "## ", "###"], {"#": concrete}, name + "_concrete_stairs", 4,
               group="concrete_stairs")
        slab = "wool_slab" if meta < 8 else "wool_slab2"
        cslab = "concrete_slab" if meta < 8 else "concrete_slab2"
        shaped(name + "_wool_slab", ["###"], {"#": wool}, slab, 6, data=meta & 7, group="wool_slab")
        shaped(name + "_concrete_slab", ["###"], {"#": concrete}, cslab, 6, data=meta & 7, group="concrete_slab")

    # Minecraft 1.20 batch 3: deepslate (no stonecutter in 1.12)
    shaped("polished_deepslate", ["##", "##"], {"#": it("cobbled_deepslate")}, "polished_deepslate", 4)
    shaped("deepslate_bricks", ["##", "##"], {"#": it("polished_deepslate")}, "deepslate_bricks", 4)
    shaped("deepslate_tiles", ["##", "##"], {"#": it("deepslate_bricks")}, "deepslate_tiles", 4)
    shaped("chiseled_deepslate", ["#", "#"], {"#": it("cobbled_deepslate_slab")}, "chiseled_deepslate")
    for prefix, full in DEEPSLATE_SHAPED:
        shaped(prefix + "_stairs", ["#  ", "## ", "###"], {"#": it(full)}, prefix + "_stairs", 4)
        shaped(prefix + "_slab", ["###"], {"#": it(full)}, prefix + "_slab", 6)
    # waxing: honeycomb + copper (1.20 also waxes by using honeycomb on a placed block)
    for st in COPPER_STAGES:
        full = st + "copper" if st else "copper_block"
        waxed_full = "waxed_" + st + "copper" if st else "waxed_copper_block"
        wcut = "waxed_" + st + "cut_copper"
        for src, dst in ((full, waxed_full), (st + "cut_copper", wcut), (st + "cut_copper_stairs", wcut + "_stairs"),
                         (st + "cut_copper_slab", wcut + "_slab")):
            shapeless(dst + "_from_honeycomb", [it(src), it("honeycomb")], dst, group=dst)
        shaped(wcut, ["##", "##"], {"#": it(waxed_full)}, wcut, 4)
        shaped(wcut + "_stairs", ["#  ", "## ", "###"], {"#": it(wcut)}, wcut + "_stairs", 4)
        shaped(wcut + "_slab", ["###"], {"#": it(wcut)}, wcut + "_slab", 6)
    shaped("lightning_rod", ["#", "#", "#"], {"#": it("copper_ingot")}, "lightning_rod")
    shaped("spyglass", ["#", "X", "X"], {"#": it("amethyst_shard"), "X": it("copper_ingot")}, "spyglass")
    # bees and honey
    shaped("beehive", ["PPP", "HHH", "PPP"], {"P": planks_any, "H": it("honeycomb")}, "beehive")
    shaped("honeycomb_block", ["HH", "HH"], {"H": it("honeycomb")}, "honeycomb_block")
    shaped("honey_block", ["HH", "HH"], {"H": it("honey_bottle")}, "honey_block")
    shapeless("honey_bottle", [it("honey_block")] + [it("glass_bottle")] * 4, "honey_bottle", 4)
    shapeless("sugar_from_honey_bottle", [it("honey_bottle")], "sugar", 3, group="sugar")
    # campfires: 3 sticks, coal or charcoal (soul sand for the soul campfire) and 3 logs
    logs = ([it("log", d) for d in range(4)] + [it("log2", d) for d in range(2)]
            + [it(n) for n in ("poplar_log", "stripped_poplar_log", "poplar_wood", "stripped_poplar_wood",
                               "cherry_log", "stripped_cherry_log", "cherry_wood", "stripped_cherry_wood",
                               "mangrove_log", "stripped_mangrove_log", "mangrove_wood", "stripped_mangrove_wood")]
            + [it("stripped_%s_log" % w) for w in ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak")])
    shaped("campfire", [" S ", "SCS", "LLL"], {"S": it("stick"), "C": [it("coal", 0), it("coal", 1)], "L": logs},
           "campfire")
    shaped("soul_campfire", [" S ", "SCS", "LLL"], {"S": it("stick"), "C": [it("soul_sand"), it("soul_soil")],
                                                    "L": logs}, "soul_campfire")
    for w in DEEPSLATE_WALLS:
        full = "cobbled_deepslate" if w == "cobbled_deepslate" else (
            "polished_deepslate" if w == "polished_deepslate" else w + "s")
        shaped(w + "_wall", ["###", "###"], {"#": it(full)}, w + "_wall", 6)
    # 1.20's separate dyes
    shapeless("blue_dye", [it("dye", 4)], "blue_dye", group="blue_dye")
    shapeless("blue_dye_from_cornflower", [it("cornflower")], "blue_dye", group="blue_dye")
    shapeless("white_dye", [it("dye", 15)], "white_dye", group="white_dye")
    shapeless("white_dye_from_lily_of_the_valley", [it("lily_of_the_valley")], "white_dye", group="white_dye")
    shapeless("black_dye", [it("dye", 0)], "black_dye", group="black_dye")
    shapeless("brown_dye", [it("dye", 3)], "brown_dye", group="brown_dye")

    # Minecraft 1.20 batch 5
    shaped("candle", ["S", "H"], {"S": it("string"), "H": it("honeycomb")}, "candle")
    for meta, color in enumerate(CANDLE_COLORS):
        dye = it("dye", 15 - meta)
        if 15 - meta in AERO_DYE_FOR:
            dye = [dye, it(AERO_DYE_FOR[15 - meta])]
        shapeless(color + "_candle", [it("candle"), dye], color + "_candle", group="dyed_candle")
    shaped("scaffolding", ["I~I", "I I", "I I"], {"I": it("bamboo"), "~": it("string")}, "scaffolding", 6)
    shaped("polished_blackstone", ["##", "##"], {"#": it("blackstone")}, "polished_blackstone", 4)
    shaped("polished_blackstone_bricks", ["##", "##"], {"#": it("polished_blackstone")},
           "polished_blackstone_bricks", 4)
    shaped("chiseled_polished_blackstone", ["#", "#"], {"#": it("polished_blackstone_slab")},
           "chiseled_polished_blackstone")
    for prefix, full in BLACKSTONE_SHAPED:
        shaped(prefix + "_stairs", ["#  ", "## ", "###"], {"#": it(full)}, prefix + "_stairs", 4)
        shaped(prefix + "_slab", ["###"], {"#": it(full)}, prefix + "_slab", 6)
        shaped(prefix + "_wall", ["###", "###"], {"#": it(full)}, prefix + "_wall", 6)
    shaped("polished_blackstone_pressure_plate", ["##"], {"#": it("polished_blackstone")},
           "polished_blackstone_pressure_plate")
    shapeless("polished_blackstone_button", [it("polished_blackstone")], "polished_blackstone_button")
    shaped("polished_basalt", ["##", "##"], {"#": it("basalt")}, "polished_basalt", 4)
    shaped("lantern", ["NNN", "NTN", "NNN"], {"N": it("iron_nugget"), "T": it("torch")}, "lantern")
    shapeless("glow_item_frame", [it("item_frame"), it("glow_ink_sac")], "glow_item_frame")
    shaped("bamboo_raft", ["# #", "###"], {"#": it("bamboo_planks")}, "bamboo_raft")
    shapeless("bamboo_chest_raft", [it("chest"), it("bamboo_raft")], "bamboo_chest_raft")
    # Minecraft 1.20 batch 10: mangrove and cherry boats, and a boat with a chest for every wood
    for w in ("mangrove", "cherry"):
        shaped(w + "_boat", ["# #", "###"], {"#": it(w + "_planks")}, w + "_boat", group="boat")
    boat_items = {"oak": it("boat"), "spruce": it("spruce_boat"), "birch": it("birch_boat"), "jungle": it("jungle_boat"),
                  "acacia": it("acacia_boat"), "dark_oak": it("dark_oak_boat"), "mangrove": it("mangrove_boat"),
                  "cherry": it("cherry_boat")}
    for w in BOAT_WOODS_120:
        shapeless(w + "_chest_boat", [it("chest"), boat_items[w]], w + "_chest_boat", group="chest_boat")
    shaped("turtle_helmet", ["XXX", "X X"], {"X": it("scute")}, "turtle_helmet")
    vanilla_logs = {"oak": it("log", 0), "spruce": it("log", 1), "birch": it("log", 2), "jungle": it("log", 3),
                    "acacia": it("log2", 0), "dark_oak": it("log2", 1)}
    vanilla_planks = {w: it("planks", i) for i, w in enumerate(BOAT_WOODS_120[:6])}
    for w in BOAT_WOODS_120[:6]:
        shaped(w + "_wood", ["##", "##"], {"#": vanilla_logs[w]}, w + "_wood", 3, group="bark")
        shaped("stripped_%s_wood" % w, ["##", "##"], {"#": it("stripped_%s_log" % w)}, "stripped_%s_wood" % w, 3,
               group="bark")
        for src in (w + "_wood", "stripped_%s_wood" % w):
            shapeless("%s_planks_from_%s" % (w, src), [it(src)], "planks", 4, data=BOAT_WOODS_120.index(w),
                      group="planks")
        if w != "oak":
            Pw = vanilla_planks[w]
            shaped(w + "_trapdoor", ["###", "###"], {"#": Pw}, w + "_trapdoor", 2, group="wooden_trapdoor")
            shapeless(w + "_button", [Pw], w + "_button", group="wooden_button")
            shaped(w + "_pressure_plate", ["##"], {"#": Pw}, w + "_pressure_plate", group="wooden_pressure_plate")
    shaped("conduit", ["###", "#X#", "###"], {"#": it("nautilus_shell"), "X": it("heart_of_the_sea")}, "conduit")

    # Minecraft 1.20 batch 6
    for w in NETHER_WOODS:
        stems = [it(w + "_stem"), it("stripped_%s_stem" % w), it(w + "_hyphae"), it("stripped_%s_hyphae" % w)]
        shapeless(w + "_planks", [stems], w + "_planks", 4, group="planks")
        shaped(w + "_hyphae", ["##", "##"], {"#": it(w + "_stem")}, w + "_hyphae", 3, group="bark")
        shaped("stripped_%s_hyphae" % w, ["##", "##"], {"#": it("stripped_%s_stem" % w)},
               "stripped_%s_hyphae" % w, 3, group="bark")
    soul_base = [it("soul_sand"), it("soul_soil")]
    shaped("soul_torch", ["X", "#", "S"], {"X": [it("coal", 0), it("coal", 1)], "#": it("stick"), "S": soul_base},
           "soul_torch", 4)
    shaped("soul_lantern", ["XXX", "X#X", "XXX"], {"X": it("iron_nugget"), "#": it("soul_torch")}, "soul_lantern")
    shaped("lodestone", ["SSS", "S#S", "SSS"], {"S": it("stonebrick", 3), "#": it("netherite_ingot")}, "lodestone")
    shaped("crossbow", ["#&#", "~$~", " # "], {"#": it("stick"), "&": it("iron_ingot"), "~": it("string"),
                                              "$": it("tripwire_hook")}, "crossbow")
    shaped("moss_carpet", ["##"], {"#": it("moss_block")}, "moss_carpet", 3)
    shaped("warped_fungus_on_a_stick", ["# ", " X"], {"#": it("fishing_rod"), "X": it("warped_fungus")},
           "warped_fungus_on_a_stick")
    shapeless("mossy_cobblestone_from_moss_block", [it("cobblestone"), it("moss_block")], "mossy_cobblestone",
              group="mossy_cobblestone")
    shapeless("mossy_stone_bricks_from_moss_block", [it("stonebrick", 0), it("moss_block")], "stonebrick",
              data=1, group="mossy_stone_bricks")
    # Minecraft 1.20 batch 7: each wood's own sign (vanilla's sign recipe is oak only now), the respawn anchor
    sign_planks = {w: it("planks", i) for i, w in enumerate(VANILLA_WOODS)}
    sign_planks.update({w: it(w + "_planks") for w in ("poplar", "cherry", "bamboo", "crimson", "warped",
                                                        "mangrove")})
    for w in SIGN_WOODS:
        shaped(w + "_sign", ["###", "###", " X "], {"#": sign_planks[w], "X": it("stick")}, w + "_sign", 3,
               group="wooden_sign")
    # Minecraft 1.20 batch 9: the ocean
    shaped("dried_kelp_block", ["###", "###", "###"], {"#": it("dried_kelp")}, "dried_kelp_block")
    shapeless("dried_kelp", [it("dried_kelp_block")], "dried_kelp", 9)
    shaped("blue_ice", ["###", "###", "###"], {"#": it("packed_ice")}, "blue_ice")
    shaped("packed_ice", ["###", "###", "###"], {"#": it("ice")}, "packed_ice")
    # Minecraft 1.20 batch 9: mangroves and mud
    for src in ("mangrove_log", "stripped_mangrove_log", "mangrove_wood", "stripped_mangrove_wood"):
        shapeless("mangrove_planks_from_" + src, [it(src)], "mangrove_planks", 4, group="planks")
    shaped("mangrove_wood", ["##", "##"], {"#": it("mangrove_log")}, "mangrove_wood", 3, group="bark")
    shaped("stripped_mangrove_wood", ["##", "##"], {"#": it("stripped_mangrove_log")}, "stripped_mangrove_wood", 3,
           group="bark")
    shapeless("packed_mud", [it("mud"), it("wheat")], "packed_mud")
    shaped("mud_bricks", ["##", "##"], {"#": it("packed_mud")}, "mud_bricks", 4)
    shaped("mud_brick_stairs", ["#  ", "## ", "###"], {"#": it("mud_bricks")}, "mud_brick_stairs", 4)
    shaped("mud_brick_slab", ["###"], {"#": it("mud_bricks")}, "mud_brick_slab", 6)
    shaped("mud_brick_wall", ["###", "###"], {"#": it("mud_bricks")}, "mud_brick_wall", 6)
    shapeless("muddy_mangrove_roots", [it("mud"), it("mangrove_roots")], "muddy_mangrove_roots")
    shaped("respawn_anchor", ["OOO", "GGG", "OOO"], {"O": it("crying_obsidian"), "G": it("glowstone")},
           "respawn_anchor")
    # ---- batch 11 (part 1) ----
    for m in ("iron", "gold"):
        shaped("raw_%s_block" % m, ["###", "###", "###"], {"#": it("raw_" + m)}, "raw_%s_block" % m)
        shapeless("raw_%s" % m, [it("raw_%s_block" % m)], "raw_" + m, 9)
    stone_data = {"andesite": 5, "polished_andesite": 6, "diorite": 3, "polished_diorite": 4, "granite": 1,
                  "polished_granite": 2}
    for st, d in stone_data.items():
        shaped(st + "_stairs", ["#  ", "## ", "###"], {"#": it("stone", d)}, st + "_stairs", 4)
        shaped(st + "_slab", ["###"], {"#": it("stone", d)}, st + "_slab", 6)
        if not st.startswith("polished"):
            shaped(st + "_wall", ["###", "###"], {"#": it("stone", d)}, st + "_wall", 6)
    shapeless("black_dye_from_wither_rose", [it("wither_rose")], "black_dye", group="black_dye")
    shaped("barrel", ["PSP", "P P", "PSP"], {"P": planks_any, "S": slabs_any}, "barrel")
    shaped("smoker", [" # ", "#X#", " # "], {"#": logs, "X": it("furnace")}, "smoker")
    shaped("blast_furnace", ["III", "IXI", "###"], {"#": it("smooth_stone"), "X": it("furnace"),
                                                     "I": it("iron_ingot")}, "blast_furnace")
    shaped("composter", ["# #", "# #", "###"], {"#": slabs_any}, "composter")
    shaped("fletching_table", ["@@", "##", "##"], {"#": planks_any, "@": it("flint")}, "fletching_table")
    shaped("stone_slab_from_smooth_stone", ["###"], {"#": it("smooth_stone")}, "stone_slab", 6, group="stone_slab")
    shaped("stonecutter", [" I ", "###"], {"I": it("iron_ingot"), "#": it("stone", 0)}, "stonecutter")
    shaped("grindstone", ["I-I", "# #"], {"I": it("stick"), "-": it("stone_slab", 0), "#": planks_any},
           "grindstone")
    shaped("loom", ["@@", "##"], {"@": it("string"), "#": planks_any}, "loom")
    shaped("cartography_table", ["@@", "##", "##"], {"@": it("paper"), "#": planks_any}, "cartography_table")
    shaped("lectern", ["SSS", " B ", " S "], {"S": slabs_any, "B": it("bookshelf")}, "lectern")
    shaped("dripstone_block", ["##", "##"], {"#": it("pointed_dripstone")}, "dripstone_block")
    # ---- batch 11 (part 3) ----
    shaped("recovery_compass", ["SSS", "SCS", "SSS"], {"S": it("echo_shard"), "C": it("compass")},
           "recovery_compass")
    shapeless("music_disc_5", [it("disc_fragment_5")] * 9, "music_disc_5")
    shaped("target", [" R ", "RHR", " R "], {"R": it("redstone"), "H": it("hay_block")}, "target")
    # ---- batch 11 (part 4) ----
    shaped("mossy_cobblestone_stairs", ["#  ", "## ", "###"], {"#": it("mossy_cobblestone")},
           "mossy_cobblestone_stairs", 4)
    shaped("mossy_cobblestone_slab", ["###"], {"#": it("mossy_cobblestone")}, "mossy_cobblestone_slab", 6)
    # ---- batch 12 ----
    shaped("smooth_sandstone_stairs", ["#  ", "## ", "###"], {"#": it("smooth_sandstone")}, "smooth_sandstone_stairs", 4)
    shaped("smooth_sandstone_slab", ["###"], {"#": it("smooth_sandstone")}, "smooth_sandstone_slab", 6)
    shaped("sandstone_wall", ["###", "###"], {"#": it("sandstone", 0)}, "sandstone_wall", 6)
    # ---- batch 14 ----
    wall_of = {"brick": it("brick_block"), "stone_brick": it("stonebrick", 0), "mossy_stone_brick": it("stonebrick", 1),
               "nether_brick": it("nether_brick"), "red_nether_brick": it("red_nether_brick"),
               "end_stone_brick": it("end_bricks"), "prismarine": it("prismarine", 0),
               "red_sandstone": it("red_sandstone", 0)}
    for w, src in wall_of.items():
        shaped(w + "_wall", ["###", "###"], {"#": src}, w + "_wall", 6)
    shape_of = {"mossy_stone_brick": it("stonebrick", 1), "end_stone_brick": it("end_bricks"),
                "red_nether_brick": it("red_nether_brick"), "prismarine": it("prismarine", 0),
                "prismarine_brick": it("prismarine", 1), "dark_prismarine": it("prismarine", 2),
                "smooth_quartz": it("smooth_quartz"), "smooth_red_sandstone": it("smooth_red_sandstone"),
                "cut_sandstone": it("sandstone", 2), "cut_red_sandstone": it("red_sandstone", 2)}
    for sh, src in shape_of.items():
        if sh in BATCH14_STAIRS:
            shaped(sh + "_stairs", ["#  ", "## ", "###"], {"#": src}, sh + "_stairs", 4)
        shaped(sh + "_slab", ["###"], {"#": src}, sh + "_slab", 6)
    shaped("quartz_bricks", ["##", "##"], {"#": it("quartz_block", 0)}, "quartz_bricks", 4)
    shaped("aero_stone_stairs", ["#  ", "## ", "###"], {"#": it("stone", 0)}, "aero_stone_stairs", 4)
    shaped("chiseled_nether_bricks", ["#", "#"], {"#": it("stone_slab", 6)}, "chiseled_nether_bricks")
    shaped("calibrated_sculk_sensor", [" # ", "#X#"], {"#": it("amethyst_shard"), "X": it("sculk_sensor")},
           "calibrated_sculk_sensor")
    # batch 16: 1.14's leather horse armor
    shaped("leather_horse_armor", ["X X", "XXX", "X X"], {"X": it("leather")}, "leather_horse_armor")
    for pat, extra in (("flower", it("red_flower", 8)), ("creeper", it("skull", 4)), ("skull", it("skull", 1)),
                       ("mojang", it("golden_apple", 1))):
        shapeless(pat + "_banner_pattern", [it("paper"), extra], pat + "_banner_pattern")

    vanilla = set(n[:-5] for n in os.listdir(path("recipes")) if n.endswith(".json"))
    for name, r in RECIPES.items():
        if name in vanilla:
            sys.exit("Recipe name %s clashes with a vanilla recipe" % name)
        write_json("recipes/aero/%s.json" % name, r, "recipes")
    write_json("recipes/eagler_recipe_loader/aero_recipes.json",
               {"recipes/aero/%s.json" % n: {} for n in sorted(RECIPES)}, "recipes")


# Vanilla recipes whose "any planks" list should also accept poplar planks.
# NOT the trapdoor/button/pressure plate: poplar has its own, and vanilla's would win.
NO_POPLAR = {"trapdoor", "wooden_button", "wooden_pressure_plate", "wooden_door", "wooden_slab", "sign"}


def oak_sign_recipe():
    """1.20: each wood makes its own sign, so vanilla's sign (oak) only takes oak planks."""
    write_json("recipes/sign.json", {"type": "crafting_shaped", "pattern": ["###", "###", " X "],
                                     "key": {"#": {"item": "minecraft:planks", "data": 0},
                                             "X": {"item": "minecraft:stick"}},
                                     "group": "wooden_sign", "result": {"item": "minecraft:sign", "count": 3}},
               "recipes")


def patch_vanilla_plank_recipes():
    extra_planks = [{"item": "minecraft:%s_planks" % w} for w in ("poplar", "cherry", "bamboo", "crimson", "warped",
                                                                  "mangrove")]
    patched = []
    for fn in sorted(os.listdir(path("recipes"))):
        if not fn.endswith(".json") or fn[:-5] in NO_POPLAR:
            continue
        rel = "recipes/" + fn
        js = read_json(rel)
        changed = False
        lists = []
        for v in (js.get("key") or {}).values():
            lists.append(v)
        lists += js.get("ingredients") or []
        for lst in lists:
            if isinstance(lst, list):
                datas = {e.get("data") for e in lst if isinstance(e, dict) and e.get("item") == "minecraft:planks"}
                if datas >= {0, 1, 2, 3, 4, 5}:
                    for extra in extra_planks:
                        if extra not in lst:
                            lst.append(dict(extra))
                            changed = True
        if changed:
            with open(path(rel), "w") as f:
                json.dump(js, f, indent=2)
                f.write("\n")
            patched.append(fn[:-5])
    return patched


# 1.20's separate dyes work where 1.12's ink sac, cocoa beans, lapis lazuli and
# bone meal work as dyes (wool, glass, terracotta, concrete, beds, mixing...),
# but not where those are used as themselves (blocks of lapis and bone,
# cookies, book and quill), so they can't turn into lapis or bone meal.
AERO_DYE_FOR = {0: "black_dye", 3: "brown_dye", 4: "blue_dye", 15: "white_dye"}
NOT_A_DYE_RECIPE = ("lapis_block", "bone_block", "cookie", "writable_book")


def patch_dye_recipes():
    patched = []

    def fix(ing):
        if isinstance(ing, dict):
            if ing.get("item") == "minecraft:dye" and ing.get("data") in AERO_DYE_FOR:
                return [ing, {"item": "minecraft:" + AERO_DYE_FOR[ing["data"]], "data": 0}], True
            return ing, False
        if isinstance(ing, list):
            out, changed = [], False
            for e in ing:
                out.append(e)
                if isinstance(e, dict) and e.get("item") == "minecraft:dye" and e.get("data") in AERO_DYE_FOR:
                    extra = {"item": "minecraft:" + AERO_DYE_FOR[e["data"]], "data": 0}
                    if extra not in ing:
                        out.append(extra)
                        changed = True
            return out, changed
        return ing, False

    for fn in sorted(os.listdir(path("recipes"))):
        if not fn.endswith(".json") or fn[:-5] in NOT_A_DYE_RECIPE or fn[:-5] in AERO_DYE_FOR.values():
            continue
        rel = "recipes/" + fn
        js = read_json(rel)
        changed = False
        if isinstance(js.get("key"), dict):
            for k in list(js["key"]):
                js["key"][k], c = fix(js["key"][k])
                changed |= c
        if isinstance(js.get("ingredients"), list):
            new = []
            for ing in js["ingredients"]:
                ing, c = fix(ing)
                new.append(ing)
                changed |= c
            js["ingredients"] = new
        if changed:
            with open(path(rel), "w") as f:
                json.dump(js, f, indent=2)
                f.write("\n")
            patched.append(fn[:-5])
    return patched


# Vanilla recipes that 1.20 lets use cobbled deepslate as well as cobblestone
# (#stone_tool_materials and #stone_crafting_materials).
COBBLED_DEEPSLATE_TOO = ("stone_axe", "stone_pickaxe", "stone_shovel", "stone_hoe", "stone_sword", "furnace",
                         "brewing_stand")


def patch_vanilla_cobblestone_recipes():
    """1.20's stone_tool_materials / stone_crafting_materials tags: cobbled deepslate
    and blackstone work wherever cobblestone does in these recipes."""
    patched = []
    for name in COBBLED_DEEPSLATE_TOO:
        rel = "recipes/%s.json" % name
        js = read_json(rel)
        changed = False
        for alt in ("cobbled_deepslate", "blackstone"):
            other = {"item": "minecraft:" + alt}
            for k, v in list((js.get("key") or {}).items()):
                if isinstance(v, dict) and v.get("item") == "minecraft:cobblestone":
                    js["key"][k] = [v, other]
                    changed = True
                elif isinstance(v, list) and other not in v and any(
                        isinstance(e, dict) and e.get("item") == "minecraft:cobblestone" for e in v):
                    v.append(other)
                    changed = True
        if changed:
            with open(path(rel), "w") as f:
                json.dump(js, f, indent=2)
                f.write("\n")
        patched.append(name)
    return patched


def patch_vanilla_recipes_14():
    """1.20's versions of the 1.12 recipes the batch 14 blocks would clash with: the nether brick fence (now
    nether bricks and nether brick items, so 6 nether bricks make the wall), and the stone brick, sandstone and
    red sandstone slabs (no longer from mossy stone bricks or cut sandstone, which have their own slabs)."""
    fixed = {
        "nether_brick_fence": {"type": "crafting_shaped", "pattern": ["W#W", "W#W"],
                               "key": {"W": {"item": "minecraft:nether_brick"}, "#": {"item": "minecraft:netherbrick"}},
                               "result": {"item": "minecraft:nether_brick_fence", "count": 6}},
        "stone_brick_slab": {"type": "crafting_shaped", "pattern": ["###"],
                             "key": {"#": {"item": "minecraft:stonebrick", "data": 0}},
                             "result": {"item": "minecraft:stone_slab", "data": 5, "count": 6}},
        "sandstone_slab": {"type": "crafting_shaped", "pattern": ["###"],
                           "key": {"#": [{"item": "minecraft:sandstone", "data": 0},
                                         {"item": "minecraft:sandstone", "data": 1}]},
                           "result": {"item": "minecraft:stone_slab", "data": 1, "count": 6}},
        # (1.20: stone makes the stone slab; smooth stone the smooth stone slab, a recipe of batch 11)
        "stone_slab": {"type": "crafting_shaped", "pattern": ["###"],
                       "key": {"#": {"item": "minecraft:stone", "data": 0}},
                       "result": {"item": "minecraft:aero_stone_slab", "data": 0, "count": 6}},
        "red_sandstone_slab": {"type": "crafting_shaped", "pattern": ["###"],
                               "key": {"#": [{"item": "minecraft:red_sandstone", "data": 0},
                                             {"item": "minecraft:red_sandstone", "data": 1}]},
                               "result": {"item": "minecraft:stone_slab2", "data": 0, "count": 6}}}
    # batch 16: shulker shells and a chest make 1.13's plain shulker box; pumpkin pie and seeds take the plain pumpkin
    fixed["purple_shulker_box"] = {"type": "crafting_shaped", "pattern": ["-", "#", "-"],
                                   "key": {"#": {"item": "minecraft:chest"}, "-": {"item": "minecraft:shulker_shell"}},
                                   "result": {"item": "minecraft:shulker_box"}}
    fixed["pumpkin_pie"] = {"type": "crafting_shapeless",
                            "ingredients": [{"item": "minecraft:aero_pumpkin"}, {"item": "minecraft:sugar"},
                                            {"item": "minecraft:egg"}],
                            "result": {"item": "minecraft:pumpkin_pie"}}
    fixed["pumpkin_seeds"] = {"type": "crafting_shapeless", "ingredients": [{"item": "minecraft:aero_pumpkin"}],
                              "result": {"item": "minecraft:pumpkin_seeds", "count": 4}}
    for name, js in fixed.items():
        old = read_json("recipes/%s.json" % name)
        js = dict(js)
        if "group" in old:
            js["group"] = old["group"]
        with open(path("recipes/%s.json" % name), "w") as f:
            json.dump(js, f, indent=2)
            f.write("\n")
    return sorted(fixed)


# ----------------------------------------------------------------------------
# lang
# ----------------------------------------------------------------------------

BEGIN = "# --- AERO CLIENT: Netherite + Minecraft 26.3 (generated by tools/generate_aero_assets.py) ---"
END = "# --- END AERO CLIENT ---"


# 1.20's names of the 22 common tropical fish (entity.minecraft.tropical_fish.predefined.N)
TROPICAL_FISH_NAMES = ["Anemone", "Black Tang", "Blue Tang", "Butterflyfish", "Cichlid", "Clownfish",
                       "Cotton Candy Betta", "Dottyback", "Emperor Red Snapper", "Goatfish", "Moorish Idol",
                       "Ornate Butterflyfish", "Parrotfish", "Queen Angelfish", "Red Cichlid", "Red Lipped Blenny",
                       "Red Snapper", "Threadfin", "Tomato Clownfish", "Triggerfish", "Yellowtail Parrotfish",
                       "Yellow Tang"]


def make_lang():
    L = [
        "tile.ancientDebris.name=Ancient Debris", "tile.netheriteBlock.name=Block of Netherite",
        "item.netheriteIngot.name=Netherite Ingot", "item.netheriteScrap.name=Netherite Scrap",
        "item.swordNetherite.name=Netherite Sword", "item.shovelNetherite.name=Netherite Shovel",
        "item.pickaxeNetherite.name=Netherite Pickaxe", "item.hatchetNetherite.name=Netherite Axe",
        "item.hoeNetherite.name=Netherite Hoe", "item.helmetNetherite.name=Netherite Helmet",
        "item.chestplateNetherite.name=Netherite Chestplate", "item.leggingsNetherite.name=Netherite Leggings",
        "item.bootsNetherite.name=Netherite Boots",
        "tile.poplarLog.name=Poplar Log", "tile.strippedPoplarLog.name=Stripped Poplar Log",
        "tile.poplarPlanks.name=Poplar Planks", "tile.stairsPoplar.name=Poplar Stairs",
        "tile.poplarSlab.name=Poplar Slab", "tile.poplarFence.name=Poplar Fence",
        "tile.poplarFenceGate.name=Poplar Fence Gate", "tile.doorPoplar.name=Poplar Door",
        "item.doorPoplar.name=Poplar Door", "tile.poplarTrapdoor.name=Poplar Trapdoor",
        "tile.poplarButton.name=Poplar Button", "tile.poplarPressurePlate.name=Poplar Pressure Plate",
        "tile.poplarSapling.name=Poplar Sapling", "tile.redPoplarLeaves.name=Red Poplar Leaves",
        "tile.orangePoplarLeaves.name=Orange Poplar Leaves", "tile.yellowPoplarLeaves.name=Yellow Poplar Leaves",
        "tile.redShrub.name=Red Shrub", "tile.shelfMushroom.name=Shelf Mushroom",
        "tile.strawBed.name=Straw Bed", "item.strawBed.name=Straw Bed",
        "tile.strawBed.noSleepHere=You can't sleep here",
        "entity.CushionSeat.name=Cushion",
        "tile.poplarWood.name=Poplar Wood", "tile.strippedPoplarWood.name=Stripped Poplar Wood",
        "tile.pinkPetals.name=Pink Petals",
        "tile.bambooBlock.name=Block of Bamboo", "tile.strippedBambooBlock.name=Block of Stripped Bamboo",
        "tile.bambooMosaic.name=Bamboo Mosaic", "tile.stairsBambooMosaic.name=Bamboo Mosaic Stairs",
        "tile.bambooMosaicSlab.name=Bamboo Mosaic Slab",
    ]
    for w, W in (("cherry", "Cherry"), ("bamboo", "Bamboo")):
        for key, name in (("%sPlanks", "%s Planks"), ("stairs%s", "%s Stairs"), ("%sSlab", "%s Slab"),
                          ("%sFence", "%s Fence"), ("%sFenceGate", "%s Fence Gate"), ("door%s", "%s Door"),
                          ("%sTrapdoor", "%s Trapdoor"), ("%sButton", "%s Button"),
                          ("%sPressurePlate", "%s Pressure Plate")):
            k = key % (W if key.startswith(("stairs", "door")) else w)
            L.append("tile.%s.name=%s" % (k, name % W))
        L.append("item.door%s.name=%s Door" % (W, W))
    L += ["tile.cherryLog.name=Cherry Log", "tile.strippedCherryLog.name=Stripped Cherry Log",
          "tile.cherryWood.name=Cherry Wood", "tile.strippedCherryWood.name=Stripped Cherry Wood",
          "tile.cherrySapling.name=Cherry Sapling", "tile.cherryLeaves.name=Cherry Leaves"]
    L += ["item.smithingTemplate.name=Smithing Template"]
    # Minecraft 1.20: smithing table, chain, stripped logs, copper, amethyst
    L += ["tile.smithingTable.name=Smithing Table", "tile.chain.name=Chain",
          "container.upgrade=Upgrade Gear", "container.upgrade.error_tooltip=Item can't be upgraded this way",
          "container.upgrade.missing_template_tooltip=Add Smithing Template",
          "tile.copperOre.name=Copper Ore", "tile.rawCopperBlock.name=Block of Raw Copper",
          "item.rawCopper.name=Raw Copper", "item.copperIngot.name=Copper Ingot",
          "tile.copper.block.name=Block of Copper", "tile.copper.exposed.name=Exposed Copper",
          "tile.copper.weathered.name=Weathered Copper", "tile.copper.oxidized.name=Oxidized Copper",
          "tile.amethystBlock.name=Block of Amethyst", "tile.buddingAmethyst.name=Budding Amethyst",
          "tile.smallAmethystBud.name=Small Amethyst Bud", "tile.mediumAmethystBud.name=Medium Amethyst Bud",
          "tile.largeAmethystBud.name=Large Amethyst Bud", "tile.amethystCluster.name=Amethyst Cluster",
          "item.amethystShard.name=Amethyst Shard", "tile.calcite.name=Calcite",
          "tile.smoothBasalt.name=Smooth Basalt", "tile.tintedGlass.name=Tinted Glass"]
    for w in VANILLA_WOODS:
        L.append("tile.strippedLog.%s.name=Stripped %s Log" % (w, " ".join(x.capitalize() for x in w.split("_"))))
    for key, stage in (("unaffected", ""), ("exposed", "Exposed "), ("weathered", "Weathered "),
                       ("oxidized", "Oxidized ")):
        L += ["tile.cutCopper.%s.name=%sCut Copper" % (key, stage),
              "tile.cutCopperStairs.%s.name=%sCut Copper Stairs" % (key, stage),
              "tile.cutCopperSlab.%s.name=%sCut Copper Slab" % (key, stage)]
    # subtitles of the 1.20 sounds that 1.12's language file doesn't have
    with open(path("lang/en_us.lang"), encoding="utf-8") as f:
        vanilla_text = f.read()
    if BEGIN in vanilla_text:  # only vanilla's lines count, not the ones this script added
        vanilla_text = vanilla_text[:vanilla_text.index(BEGIN)] + (
            vanilla_text[vanilla_text.index(END) + len(END):] if END in vanilla_text else "")
    have = set(l.split("=", 1)[0] for l in vanilla_text.splitlines() if "=" in l and not l.startswith("#"))
    for k, v in sorted(SOUND_SUBTITLES.items()):
        if k not in have and v:
            L.append("%s=%s" % (k, v))
    L += ["tile.bamboo.name=Bamboo", "tile.bambooSapling.name=Bamboo Shoot",
          "tile.chiseledBookshelf.name=Chiseled Bookshelf"]
    for w in HANGING_WOODS:
        L.append("tile.hangingSign.%s.name=%s Hanging Sign" % (w, " ".join(x.capitalize() for x in w.split("_"))))
    L += ["tile.suspiciousSand.name=Suspicious Sand", "tile.suspiciousGravel.name=Suspicious Gravel",
          "tile.decoratedPot.name=Decorated Pot", "tile.torchflower.name=Torchflower",
          "tile.torchflowerCrop.name=Torchflower Crop", "tile.pitcherPlant.name=Pitcher Plant",
          "tile.pitcherCrop.name=Pitcher Crop", "item.brush.name=Brush",
          "item.torchflowerSeeds.name=Torchflower Seeds", "item.pitcherPod.name=Pitcher Pod"]
    for sh in SHERDS:
        L.append("item.potterySherd.%s.name=%s Pottery Sherd" % (sh, " ".join(w.capitalize() for w in sh.split("_"))))
    # Minecraft 1.20 batch 3
    L += ["tile.deepslate.name=Deepslate", "tile.cobbledDeepslate.name=Cobbled Deepslate",
          "tile.polishedDeepslate.name=Polished Deepslate", "tile.deepslateBricks.name=Deepslate Bricks",
          "tile.crackedDeepslateBricks.name=Cracked Deepslate Bricks", "tile.deepslateTiles.name=Deepslate Tiles",
          "tile.crackedDeepslateTiles.name=Cracked Deepslate Tiles",
          "tile.chiseledDeepslate.name=Chiseled Deepslate", "tile.tuff.name=Tuff",
          "tile.cobbledDeepslateStairs.name=Cobbled Deepslate Stairs",
          "tile.polishedDeepslateStairs.name=Polished Deepslate Stairs",
          "tile.deepslateBrickStairs.name=Deepslate Brick Stairs",
          "tile.deepslateTileStairs.name=Deepslate Tile Stairs",
          "tile.cobbledDeepslateSlab.name=Cobbled Deepslate Slab",
          "tile.polishedDeepslateSlab.name=Polished Deepslate Slab",
          "tile.deepslateBrickSlab.name=Deepslate Brick Slab", "tile.deepslateTileSlab.name=Deepslate Tile Slab",
          "tile.lightningRod.name=Lightning Rod", "tile.beeNest.name=Bee Nest", "tile.beehive.name=Beehive",
          "tile.honeycombBlock.name=Honeycomb Block", "tile.honeyBlock.name=Honey Block",
          "tile.cornflower.name=Cornflower", "tile.lilyOfTheValley.name=Lily of the Valley",
          "item.honeycomb.name=Honeycomb", "item.honeyBottle.name=Honey Bottle", "item.spyglass.name=Spyglass",
          "entity.Bee.name=Bee", "tile.campfire.name=Campfire", "tile.soulCampfire.name=Soul Campfire",
          "tile.cobbledDeepslateWall.name=Cobbled Deepslate Wall",
          "tile.polishedDeepslateWall.name=Polished Deepslate Wall",
          "tile.deepslateBrickWall.name=Deepslate Brick Wall", "tile.deepslateTileWall.name=Deepslate Tile Wall",
          "item.aeroDye.blue.name=Blue Dye", "item.aeroDye.white.name=White Dye",
          "item.aeroDye.black.name=Black Dye", "item.aeroDye.brown.name=Brown Dye"]
    # Minecraft 1.20 batch 5
    L += ["tile.candle.name=Candle", "tile.candleCake.name=Cake with Candle", "tile.scaffolding.name=Scaffolding",
          "tile.blackstone.name=Blackstone", "tile.polishedBlackstone.name=Polished Blackstone",
          "tile.polishedBlackstoneBricks.name=Polished Blackstone Bricks",
          "tile.crackedPolishedBlackstoneBricks.name=Cracked Polished Blackstone Bricks",
          "tile.chiseledPolishedBlackstone.name=Chiseled Polished Blackstone",
          "tile.gildedBlackstone.name=Gilded Blackstone", "tile.blackstoneStairs.name=Blackstone Stairs",
          "tile.polishedBlackstoneStairs.name=Polished Blackstone Stairs",
          "tile.polishedBlackstoneBrickStairs.name=Polished Blackstone Brick Stairs",
          "tile.blackstoneSlab.name=Blackstone Slab", "tile.polishedBlackstoneSlab.name=Polished Blackstone Slab",
          "tile.polishedBlackstoneBrickSlab.name=Polished Blackstone Brick Slab",
          "tile.blackstoneWall.name=Blackstone Wall", "tile.polishedBlackstoneWall.name=Polished Blackstone Wall",
          "tile.polishedBlackstoneBrickWall.name=Polished Blackstone Brick Wall",
          "tile.polishedBlackstonePressurePlate.name=Polished Blackstone Pressure Plate",
          "tile.polishedBlackstoneButton.name=Polished Blackstone Button", "tile.basalt.name=Basalt",
          "tile.polishedBasalt.name=Polished Basalt", "tile.lantern.name=Lantern",
          "tile.snifferEgg.name=Sniffer Egg", "item.glowInkSac.name=Glow Ink Sac",
          "tile.bubbleColumn.name=Bubble Column",
          "item.boat.mangrove.name=Mangrove Boat", "item.boat.cherry.name=Cherry Boat",
          "item.chestBoat.oak.name=Oak Boat with Chest", "item.chestBoat.spruce.name=Spruce Boat with Chest",
          "item.chestBoat.birch.name=Birch Boat with Chest", "item.chestBoat.jungle.name=Jungle Boat with Chest",
          "item.chestBoat.acacia.name=Acacia Boat with Chest", "item.chestBoat.dark_oak.name=Dark Oak Boat with Chest",
          "item.chestBoat.mangrove.name=Mangrove Boat with Chest", "item.chestBoat.cherry.name=Cherry Boat with Chest",
          "entity.ChestBoat.name=Boat with Chest",
          "tile.turtleEgg.name=Turtle Egg", "tile.conduit.name=Conduit", "item.turtleHelmet.name=Turtle Shell",
          "item.scute.name=Scute", "item.heartOfTheSea.name=Heart of the Sea", "entity.Turtle.name=Turtle",
          "entity.Dolphin.name=Dolphin", "effect.conduitPower=Conduit Power", "effect.dolphinsGrace=Dolphin's Grace",
          "potion.effect.turtle_master=Potion of the Turtle Master",
          "splash_potion.effect.turtle_master=Splash Potion of the Turtle Master",
          "lingering_potion.effect.turtle_master=Lingering Potion of the Turtle Master",
          "tipped_arrow.effect.turtle_master=Arrow of the Turtle Master",
          "item.suspiciousStew.name=Suspicious Stew", "filled_map.buried_treasure=Buried Treasure Map",
          # batch 11 (part 1)
          "tile.rawIronBlock.name=Block of Raw Iron", "tile.rawGoldBlock.name=Block of Raw Gold",
          "item.rawIron.name=Raw Iron", "item.rawGold.name=Raw Gold", "item.sweetBerries.name=Sweet Berries",
          "tile.andesiteStairs.name=Andesite Stairs", "tile.polishedAndesiteStairs.name=Polished Andesite Stairs",
          "tile.dioriteStairs.name=Diorite Stairs", "tile.polishedDioriteStairs.name=Polished Diorite Stairs",
          "tile.graniteStairs.name=Granite Stairs", "tile.polishedGraniteStairs.name=Polished Granite Stairs",
          "tile.andesiteSlab.name=Andesite Slab", "tile.polishedAndesiteSlab.name=Polished Andesite Slab",
          "tile.dioriteSlab.name=Diorite Slab", "tile.polishedDioriteSlab.name=Polished Diorite Slab",
          "tile.graniteSlab.name=Granite Slab", "tile.polishedGraniteSlab.name=Polished Granite Slab",
          "tile.andesiteWall.name=Andesite Wall", "tile.dioriteWall.name=Diorite Wall",
          "tile.graniteWall.name=Granite Wall", "tile.witherRose.name=Wither Rose",
          "tile.sweetBerryBush.name=Sweet Berry Bush", "tile.barrel.name=Barrel", "tile.smoker.name=Smoker",
          "tile.blastFurnace.name=Blast Furnace", "tile.composter.name=Composter",
          "tile.fletchingTable.name=Fletching Table", "tile.smoothStone.name=Smooth Stone",
          "container.barrel=Barrel", "container.smoker=Smoker", "container.blast_furnace=Blast Furnace",
          "tile.stonecutter.name=Stonecutter", "tile.grindstone.name=Grindstone", "tile.loom.name=Loom",
          "tile.cartographyTable.name=Cartography Table", "tile.lectern.name=Lectern", "tile.bell.name=Bell",
          "container.stonecutter=Stonecutter", "container.grindstone_title=Repair & Disenchant",
          "container.loom=Loom", "container.cartography_table=Cartography Table", "container.lectern=Lectern",
          "lectern.take_book=Take Book", "item.bannerPattern.flower.desc=Flower Charge",
          "item.bannerPattern.creeper.desc=Creeper Charge", "item.bannerPattern.skull.desc=Skull Charge",
          "item.bannerPattern.mojang.desc=Thing", "item.bannerPattern.globe.desc=Globe",
          "tile.dripstoneBlock.name=Dripstone Block", "tile.pointedDripstone.name=Pointed Dripstone",
          "tile.powderSnow.name=Powder Snow", "item.powderSnowBucket.name=Powder Snow Bucket",
          "item.goatHorn.name=Goat Horn", "entity.Goat.name=Goat",
          "tile.sculk.name=Sculk", "tile.sculkVein.name=Sculk Vein", "tile.sculkSensor.name=Sculk Sensor",
          "tile.sculkShrieker.name=Sculk Shrieker", "tile.sculkCatalyst.name=Sculk Catalyst",
          "tile.target.name=Target", "entity.Warden.name=Warden", "item.echoShard.name=Echo Shard",
          "item.recoveryCompass.name=Recovery Compass", "item.discFragment5.name=Disc Fragment",
          "item.discFragment5.desc=Music Disc - 5", "item.record.5.desc=Samuel \u00c5berg - 5",
          "item.record.otherside.desc=Lena Raine - otherside", "effect.darkness=Darkness",
          "enchantment.swiftSneak=Swift Sneak",
          "entity.Phantom.name=Phantom", "entity.Fox.name=Fox", "entity.Panda.name=Panda",
          "entity.Pillager.name=Pillager", "entity.Ravager.name=Ravager", "item.phantomMembrane.name=Phantom Membrane",
          "tile.mossyCobblestoneStairs.name=Mossy Cobblestone Stairs",
          "tile.mossyCobblestoneSlab.name=Mossy Cobblestone Slab", "effect.slowFalling=Slow Falling",
          "effect.badOmen=Bad Omen", "effect.heroOfTheVillage=Hero of the Village",
          "potion.effect.slow_falling=Potion of Slow Falling",
          "splash_potion.effect.slow_falling=Splash Potion of Slow Falling",
          "lingering_potion.effect.slow_falling=Lingering Potion of Slow Falling",
          "tipped_arrow.effect.slow_falling=Arrow of Slow Falling",
          "event.minecraft.raid=Raid", "event.minecraft.raid.raiders_remaining=Raiders Remaining: %s",
          "event.minecraft.raid.victory=Victory", "event.minecraft.raid.defeat=Defeat",
          "block.minecraft.ominous_banner=\u00a76Ominous Banner", "entity.Villager.mason=Mason", "entity.Allay.name=Allay",
          "tile.smoothSandstoneStairs.name=Smooth Sandstone Stairs", "tile.smoothSandstoneSlab.name=Smooth Sandstone Slab",
          "tile.sandstoneWall.name=Sandstone Wall", "tile.smoothSandstone.name=Smooth Sandstone",
          # batch 16: the plain pumpkin (1.12's has a face: the carved pumpkin), plain shulker box, light, leather
          # horse armor, the zombified piglin, and 1.20's names for the things 1.12 calls something else
          "tile.aeroPumpkin.name=Pumpkin", "tile.pumpkin.name=Carved Pumpkin", "tile.shulkerBox.name=Shulker Box",
          "tile.light.name=Light", "item.horsearmorleather.name=Leather Horse Armor",
          "entity.PigZombie.name=Zombified Piglin", "item.monsterPlacer.name=Spawn Egg",
          "item.monsterPlacer.named=%s Spawn Egg", "stat.cleanShulkerBox=Shulker Boxes Cleaned",
          "tile.wood.oak.name=Oak Planks", "tile.wood.spruce.name=Spruce Planks", "tile.wood.birch.name=Birch Planks",
          "tile.wood.jungle.name=Jungle Planks", "tile.wood.acacia.name=Acacia Planks",
          "tile.wood.big_oak.name=Dark Oak Planks", "tile.tallgrass.shrub.name=Dead Bush",
          "tile.doublePlant.grass.name=Tall Grass", "tile.stoneSlab.wood.name=Petrified Oak Slab",
          "tile.stoneSlab.brick.name=Brick Slab", "tile.stoneSlab.smoothStoneBrick.name=Stone Brick Slab",
          "tile.woodSlab.oak.name=Oak Slab", "tile.woodSlab.spruce.name=Spruce Slab", "tile.woodSlab.birch.name=Birch Slab",
          "tile.woodSlab.jungle.name=Jungle Slab", "tile.woodSlab.acacia.name=Acacia Slab",
          "tile.woodSlab.big_oak.name=Dark Oak Slab", "tile.stoneMoss.name=Mossy Cobblestone",
          "tile.stairsWood.name=Oak Stairs", "tile.stairsWoodSpruce.name=Spruce Stairs",
          "tile.stairsWoodBirch.name=Birch Stairs", "tile.stairsWoodJungle.name=Jungle Stairs",
          "tile.stairsWoodAcacia.name=Acacia Stairs", "tile.stairsWoodDarkOak.name=Dark Oak Stairs",
          "tile.doorWood.name=Oak Door", "tile.pressurePlateWood.name=Oak Pressure Plate",
          "tile.weightedPlate_light.name=Light Weighted Pressure Plate",
          "tile.weightedPlate_heavy.name=Heavy Weighted Pressure Plate", "tile.buttonStone.name=Stone Button",
          "tile.buttonOak.name=Oak Button", "tile.reeds.name=Sugar Cane", "item.reeds.name=Sugar Cane",
          "tile.portal.name=Nether Portal", "tile.blockLapis.name=Block of Lapis Lazuli",
          "tile.trapdoor.name=Oak Trapdoor", "tile.monsterStoneEgg.stone.name=Infested Stone",
          "tile.monsterStoneEgg.cobble.name=Infested Cobblestone", "tile.monsterStoneEgg.brick.name=Infested Stone Bricks",
          "tile.monsterStoneEgg.mossybrick.name=Infested Mossy Stone Bricks",
          "tile.monsterStoneEgg.crackedbrick.name=Infested Cracked Stone Bricks",
          "tile.monsterStoneEgg.chiseledbrick.name=Infested Chiseled Stone Bricks",
          "tile.enchantmentTable.name=Enchanting Table", "tile.anvil.slightlyDamaged.name=Chipped Anvil",
          "tile.anvil.veryDamaged.name=Damaged Anvil", "tile.daylightDetector.name=Daylight Detector",
          "tile.quartzBlock.lines.name=Quartz Pillar", "tile.grassPath.name=Dirt Path",
          "tile.redNetherBrick.name=Red Nether Bricks", "tile.netherBrick.name=Nether Bricks",
          "tile.snowBlock.name=Snow Block", "tile.mushroomBrown.name=Brown Mushroom", "tile.mushroomRed.name=Red Mushroom",
          "tile.mushroomBlockBrown.name=Brown Mushroom Block", "tile.mushroomBlockRed.name=Red Mushroom Block",
          "item.seeds.name=Wheat Seeds", "item.helmetChain.name=Chainmail Helmet",
          "item.chestplateChain.name=Chainmail Chestplate", "item.leggingsChain.name=Chainmail Leggings",
          "item.bootsChain.name=Chainmail Boots", "item.redstone.name=Redstone Dust", "item.milk.name=Milk Bucket",
          "item.dyePowder.red.name=Red Dye", "item.dyePowder.green.name=Green Dye",
          "item.dyePowder.yellow.name=Yellow Dye", "item.speckledMelon.name=Glistering Melon Slice",
          "item.melon.name=Melon Slice", "item.clay.name=Clay Ball", "item.skull.char.name=Player Head",
          "item.horsearmorgold.name=Golden Horse Armor", "item.appleGoldEnchanted.name=Enchanted Golden Apple",
          "entity.PrimedTnt.name=Primed TNT",
          # batch 14 (and 1.12's "smooth" sandstones are 1.20's cut sandstones)
          "tile.sandStone.smooth.name=Cut Sandstone", "tile.redSandStone.smooth.name=Cut Red Sandstone",
          "tile.brickWall.name=Brick Wall", "tile.stoneBrickWall.name=Stone Brick Wall",
          "tile.mossyStoneBrickWall.name=Mossy Stone Brick Wall", "tile.netherBrickWall.name=Nether Brick Wall",
          "tile.redNetherBrickWall.name=Red Nether Brick Wall", "tile.endStoneBrickWall.name=End Stone Brick Wall",
          "tile.prismarineWall.name=Prismarine Wall", "tile.redSandstoneWall.name=Red Sandstone Wall",
          "tile.mossyStoneBrickStairs.name=Mossy Stone Brick Stairs", "tile.endStoneBrickStairs.name=End Stone Brick Stairs",
          "tile.redNetherBrickStairs.name=Red Nether Brick Stairs", "tile.prismarineStairs.name=Prismarine Stairs",
          "tile.prismarineBrickStairs.name=Prismarine Brick Stairs", "tile.darkPrismarineStairs.name=Dark Prismarine Stairs",
          "tile.smoothQuartzStairs.name=Smooth Quartz Stairs",
          "tile.smoothRedSandstoneStairs.name=Smooth Red Sandstone Stairs",
          "tile.mossyStoneBrickSlab.name=Mossy Stone Brick Slab", "tile.endStoneBrickSlab.name=End Stone Brick Slab",
          "tile.redNetherBrickSlab.name=Red Nether Brick Slab", "tile.prismarineSlab.name=Prismarine Slab",
          "tile.prismarineBrickSlab.name=Prismarine Brick Slab", "tile.darkPrismarineSlab.name=Dark Prismarine Slab",
          "tile.smoothQuartzSlab.name=Smooth Quartz Slab", "tile.smoothRedSandstoneSlab.name=Smooth Red Sandstone Slab",
          "tile.cutSandstoneSlab.name=Cut Sandstone Slab", "tile.cutRedSandstoneSlab.name=Cut Red Sandstone Slab",
          "tile.smoothQuartz.name=Smooth Quartz Block", "tile.smoothRedSandstone.name=Smooth Red Sandstone",
          "tile.quartzBricks.name=Quartz Bricks", "tile.crackedNetherBricks.name=Cracked Nether Bricks",
          "tile.chiseledNetherBricks.name=Chiseled Nether Bricks", "item.skull.piglin.name=Piglin Head",
          "tile.calibratedSculkSensor.name=Calibrated Sculk Sensor",
          "tile.aeroStoneStairs.name=Stone Stairs", "tile.aeroStoneSlab.name=Stone Slab",
          "tile.stoneSlab.stone.name=Smooth Stone Slab",
          "entity.WanderingTrader.name=Wandering Trader", "entity.TraderLlama.name=Trader Llama",
          "gameRule.doTraderSpawning=Spawn Wandering Traders",
          "death.attack.sonic_boom=%1$s was obliterated by a sonically-charged shriek",
          "death.attack.sonic_boom.player=%1$s was obliterated by a sonically-charged shriek while trying to escape %2$s",
          "instrument.minecraft.ponder_goat_horn=Ponder", "instrument.minecraft.sing_goat_horn=Sing",
          "instrument.minecraft.seek_goat_horn=Seek", "instrument.minecraft.feel_goat_horn=Feel",
          "instrument.minecraft.admire_goat_horn=Admire", "instrument.minecraft.call_goat_horn=Call",
          "instrument.minecraft.yearn_goat_horn=Yearn", "instrument.minecraft.dream_goat_horn=Dream",
          "death.attack.freeze=%1$s froze to death",
          "death.attack.freeze.player=%1$s was frozen to death by %2$s",
          "death.attack.fallingStalactite=%1$s was skewered by a falling stalactite",
          "death.attack.fallingStalactite.player=%1$s was skewered by a falling stalactite while fighting %2$s",
          "death.attack.stalagmite=%1$s was impaled on a stalagmite",
          "death.attack.stalagmite.player=%1$s was impaled on a stalagmite while fighting %2$s",
          "death.attack.sweetBerryBush=%1$s was poked to death by a sweet berry bush",
          "death.attack.sweetBerryBush.player=%1$s was poked to death by a sweet berry bush while trying to escape %2$s",
          "tile.oakWood.name=Oak Wood", "tile.strippedOakWood.name=Stripped Oak Wood", "tile.spruceWood.name=Spruce Wood", "tile.strippedSpruceWood.name=Stripped Spruce Wood", "tile.spruceTrapdoor.name=Spruce Trapdoor", "tile.spruceButton.name=Spruce Button", "tile.sprucePressurePlate.name=Spruce Pressure Plate", "tile.birchWood.name=Birch Wood", "tile.strippedBirchWood.name=Stripped Birch Wood", "tile.birchTrapdoor.name=Birch Trapdoor", "tile.birchButton.name=Birch Button", "tile.birchPressurePlate.name=Birch Pressure Plate", "tile.jungleWood.name=Jungle Wood", "tile.strippedJungleWood.name=Stripped Jungle Wood", "tile.jungleTrapdoor.name=Jungle Trapdoor", "tile.jungleButton.name=Jungle Button", "tile.junglePressurePlate.name=Jungle Pressure Plate", "tile.acaciaWood.name=Acacia Wood", "tile.strippedAcaciaWood.name=Stripped Acacia Wood", "tile.acaciaTrapdoor.name=Acacia Trapdoor", "tile.acaciaButton.name=Acacia Button", "tile.acaciaPressurePlate.name=Acacia Pressure Plate", "tile.darkOakWood.name=Dark Oak Wood", "tile.strippedDarkOakWood.name=Stripped Dark Oak Wood", "tile.darkOakTrapdoor.name=Dark Oak Trapdoor", "tile.darkOakButton.name=Dark Oak Button", "tile.darkOakPressurePlate.name=Dark Oak Pressure Plate",
          "item.glowItemFrame.name=Glow Item Frame", "item.bambooRaft.name=Bamboo Raft",
          "item.bambooChestRaft.name=Bamboo Raft with Chest", "entity.GlowSquid.name=Glow Squid",
          "entity.GlowItemFrame.name=Glow Item Frame", "entity.Camel.name=Camel", "entity.Sniffer.name=Sniffer",
          "entity.BambooRaft.name=Bamboo Raft", "entity.Piglin.name=Piglin", "entity.PiglinBrute.name=Piglin Brute",
          "entity.Hoglin.name=Hoglin",
          # Minecraft 1.20 batch 16 part 4: display entities, interaction, marker
          "entity.BlockDisplay.name=Block Display", "entity.ItemDisplay.name=Item Display",
          "entity.TextDisplay.name=Text Display", "entity.Interaction.name=Interaction", "entity.Marker.name=Marker"]
    # Minecraft 1.20 batch 6
    for w, W in (("crimson", "Crimson"), ("warped", "Warped")):
        L += ["tile.%sStem.name=%s Stem" % (w, W), "tile.stripped%sStem.name=Stripped %s Stem" % (W, W),
              "tile.%sHyphae.name=%s Hyphae" % (w, W), "tile.stripped%sHyphae.name=Stripped %s Hyphae" % (W, W),
              "tile.%sPlanks.name=%s Planks" % (w, W), "tile.stairs%s.name=%s Stairs" % (W, W),
              "tile.%sSlab.name=%s Slab" % (w, W), "tile.%sFence.name=%s Fence" % (w, W),
              "tile.%sFenceGate.name=%s Fence Gate" % (w, W), "tile.door%s.name=%s Door" % (W, W),
              "item.door%s.name=%s Door" % (W, W), "tile.%sTrapdoor.name=%s Trapdoor" % (w, W),
              "tile.%sButton.name=%s Button" % (w, W), "tile.%sPressurePlate.name=%s Pressure Plate" % (w, W),
              "tile.%sNylium.name=%s Nylium" % (w, W), "tile.%sFungus.name=%s Fungus" % (w, W),
              "tile.%sRoots.name=%s Roots" % (w, W)]
    L += ["tile.soulSoil.name=Soul Soil", "tile.soulFire.name=Soul Fire", "tile.soulTorch.name=Soul Torch",
          "tile.soulLantern.name=Soul Lantern", "tile.cryingObsidian.name=Crying Obsidian",
          "tile.lodestone.name=Lodestone", "tile.netherGoldOre.name=Nether Gold Ore",
          "tile.shroomlight.name=Shroomlight", "tile.warpedWartBlock.name=Warped Wart Block",
          "tile.weepingVines.name=Weeping Vines", "tile.twistingVines.name=Twisting Vines",
          "tile.netherSprouts.name=Nether Sprouts", "tile.mossBlock.name=Moss Block",
          "tile.mossCarpet.name=Moss Carpet", "tile.azalea.name=Azalea", "tile.floweringAzalea.name=Flowering Azalea",
          "tile.azaleaLeaves.name=Azalea Leaves", "tile.floweringAzaleaLeaves.name=Flowering Azalea Leaves",
          "tile.caveVines.name=Cave Vines", "tile.sporeBlossom.name=Spore Blossom",
          "tile.rootedDirt.name=Rooted Dirt", "tile.hangingRoots.name=Hanging Roots",
          "item.crossbow.name=Crossbow", "item.crossbow.projectile=Projectile:", "item.glowBerries.name=Glow Berries",
          "item.record.pigstep.desc=Lena Raine - Pigstep", "item.bannerPattern.name=Banner Pattern",
          "item.bannerPattern.piglin.desc=Snout", "item.warpedFungusOnAStick.name=Warped Fungus on a Stick",
          "item.lodestoneCompass.name=Lodestone Compass", "enchantment.soulSpeed=Soul Speed",
          "enchantment.multishot=Multishot", "enchantment.quickCharge=Quick Charge",
          "enchantment.piercing=Piercing", "entity.Strider.name=Strider"]
    # Minecraft 1.20 batch 7
    for w in SIGN_WOODS:
        W = " ".join(x.capitalize() for x in w.split("_"))
        L += ["item.sign.%s.name=%s Sign" % (w, W), "tile.sign.%s.name=%s Sign" % (w, W)]
    L += ["tile.glowLichen.name=Glow Lichen", "tile.bigDripleaf.name=Big Dripleaf",
          "tile.smallDripleaf.name=Small Dripleaf", "tile.respawnAnchor.name=Respawn Anchor",
          "entity.Zoglin.name=Zoglin", "block.minecraft.set_spawn=Respawn point set",
          "tile.bed.notValid=You have no home bed or charged respawn anchor, or it was obstructed"]
    # Minecraft 1.20 batch 8
    L += ["entity.Axolotl.name=Axolotl", "entity.TropicalFish.name=Tropical Fish",
          "item.axolotlBucket.name=Bucket of Axolotl", "item.tropicalFishBucket.name=Bucket of Tropical Fish",
          "item.record.relic.desc=Aaron Cherof - Relic", "tile.infestedDeepslate.name=Infested Deepslate",
          "tile.reinforcedDeepslate.name=Reinforced Deepslate", "item.fish.clownfish.raw.name=Tropical Fish",
          "death.attack.dryout=%1$s died from dehydration",
          "death.attack.dryout.player=%1$s died from dehydration whilst trying to escape %2$s"]
    # Minecraft 1.20 batch 9
    L += ["entity.Cod.name=Cod", "entity.Salmon.name=Salmon", "entity.Pufferfish.name=Pufferfish",
          "entity.Drowned.name=Drowned", "entity.ThrownTrident.name=Trident",
          "item.codBucket.name=Bucket of Cod", "item.salmonBucket.name=Bucket of Salmon",
          "item.pufferfishBucket.name=Bucket of Pufferfish", "item.trident.name=Trident",
          "item.nautilusShell.name=Nautilus Shell", "enchantment.loyalty=Loyalty", "enchantment.impaling=Impaling",
          "enchantment.riptide=Riptide", "enchantment.channeling=Channeling",
          "item.fish.cod.raw.name=Raw Cod", "item.fish.cod.cooked.name=Cooked Cod",
          "death.attack.trident=%1$s was impaled by %2$s",
          "death.attack.trident.item=%1$s was impaled by %2$s with %3$s"]
    for c in CORAL_KINDS:
        C = c.capitalize()
        for d, D in (("", ""), ("dead_", "Dead ")):
            for suf, S in (("_coral_block", " Coral Block"), ("_coral", " Coral"), ("_coral_fan", " Coral Fan")):
                key = "".join(w.capitalize() if i else w for i, w in enumerate((d + c + suf).split("_")))
                L.append("tile.%s.name=%s%s%s" % (key, D, C, S))
    L += ["tile.mangroveLog.name=Mangrove Log", "tile.strippedMangroveLog.name=Stripped Mangrove Log",
          "tile.mangroveWood.name=Mangrove Wood", "tile.strippedMangroveWood.name=Stripped Mangrove Wood",
          "tile.mangrovePlanks.name=Mangrove Planks", "tile.stairsMangrove.name=Mangrove Stairs",
          "tile.mangroveSlab.name=Mangrove Slab", "tile.mangroveFence.name=Mangrove Fence",
          "tile.mangroveFenceGate.name=Mangrove Fence Gate", "tile.doorMangrove.name=Mangrove Door",
          "item.doorMangrove.name=Mangrove Door", "tile.mangroveTrapdoor.name=Mangrove Trapdoor",
          "tile.mangroveButton.name=Mangrove Button", "tile.mangrovePressurePlate.name=Mangrove Pressure Plate",
          "tile.mangroveLeaves.name=Mangrove Leaves", "tile.mangrovePropagule.name=Mangrove Propagule",
          "tile.mangroveRoots.name=Mangrove Roots", "tile.muddyMangroveRoots.name=Muddy Mangrove Roots",
          "tile.mud.name=Mud", "tile.packedMud.name=Packed Mud", "tile.mudBricks.name=Mud Bricks",
          "tile.mudBrickStairs.name=Mud Brick Stairs", "tile.mudBrickSlab.name=Mud Brick Slab",
          "tile.mudBrickWall.name=Mud Brick Wall", "tile.frogspawn.name=Frogspawn",
          "tile.ochreFroglight.name=Ochre Froglight", "tile.verdantFroglight.name=Verdant Froglight",
          "tile.pearlescentFroglight.name=Pearlescent Froglight", "item.tadpoleBucket.name=Bucket of Tadpole",
          "entity.Frog.name=Frog", "entity.Tadpole.name=Tadpole"]
    L += ["tile.seaPickle.name=Sea Pickle", "tile.seagrass.name=Seagrass", "tile.tallSeagrass.name=Tall Seagrass",
          "tile.kelp.name=Kelp", "tile.driedKelpBlock.name=Dried Kelp Block", "tile.blueIce.name=Blue Ice",
          "item.driedKelp.name=Dried Kelp"]
    for i, name in enumerate(TROPICAL_FISH_NAMES):
        L.append("entity.minecraft.tropical_fish.predefined.%d=%s" % (i, name))
    for t in ("kob", "sunstreak", "snooper", "dasher", "brinely", "spotty", "flopper", "stripey", "glitter",
              "blockfish", "betty", "clayfish"):
        L.append("entity.minecraft.tropical_fish.type.%s=%s" % (t, t.capitalize()))
    for color, english in zip(CANDLE_COLORS, ["White", "Orange", "Magenta", "Light Blue", "Yellow", "Lime", "Pink",
                                              "Gray", "Light Gray", "Cyan", "Purple", "Blue", "Brown", "Green",
                                              "Red", "Black"]):
        L.append("color.minecraft.%s=%s" % (color, english))
    for unloc, english in (("white", "White"), ("orange", "Orange"), ("magenta", "Magenta"),
                           ("lightBlue", "Light Blue"), ("yellow", "Yellow"), ("lime", "Lime"), ("pink", "Pink"),
                           ("gray", "Gray"), ("silver", "Light Gray"), ("cyan", "Cyan"), ("purple", "Purple"),
                           ("blue", "Blue"), ("brown", "Brown"), ("green", "Green"), ("red", "Red"),
                           ("black", "Black")):
        L.append("item.banner.piglin.%s=%s Snout" % (unloc, english))
        L.append("item.banner.globe.%s=%s Globe" % (unloc, english))
    for color, english in zip(CANDLE_COLORS, ["White", "Orange", "Magenta", "Light Blue", "Yellow", "Lime", "Pink",
                                              "Gray", "Light Gray", "Cyan", "Purple", "Blue", "Brown", "Green",
                                              "Red", "Black"]):
        unloc = {"light_blue": "lightBlue", "light_gray": "silver"}.get(color, color)
        L.append("tile.candle.%s.name=%s Candle" % (unloc, english))
    for o, O in (("Coal", "Coal"), ("Iron", "Iron"), ("Gold", "Gold"), ("Redstone", "Redstone"),
                 ("Lapis", "Lapis Lazuli"), ("Diamond", "Diamond"), ("Emerald", "Emerald"), ("Copper", "Copper")):
        L.append("tile.deepslate%sOre.name=Deepslate %s Ore" % (o, O))
    for key, stage in (("unaffected", ""), ("exposed", "Exposed "), ("weathered", "Weathered "),
                       ("oxidized", "Oxidized ")):
        L += ["tile.waxedCopper.%s.name=Waxed %s" % (key, (stage + "Copper") if stage else "Block of Copper"),
              "tile.waxedCutCopper.%s.name=Waxed %sCut Copper" % (key, stage),
              "tile.waxedCutCopperStairs.%s.name=Waxed %sCut Copper Stairs" % (key, stage),
              "tile.waxedCutCopperSlab.%s.name=Waxed %sCut Copper Slab" % (key, stage)]
    for meta, name, unloc, english in COLORS:
        L += ["tile.cushion.%s.name=%s Cushion" % (unloc, english),
              "tile.woolStairs.%s.name=%s Wool Stairs" % (unloc, english),
              "tile.concreteStairs.%s.name=%s Concrete Stairs" % (unloc, english),
              "tile.woolSlab.%s.name=%s Wool Slab" % (unloc, english),
              "tile.concreteSlab.%s.name=%s Concrete Slab" % (unloc, english)]
    # (the bug sweep: names for blocks whose name is by color, as "Can be placed on" lists and /testforblock show them)
    L += ["tile.concrete.name=Concrete", "tile.concretePowder.name=Concrete Powder", "tile.cushion.name=Cushion",
          "tile.woolSlab.name=Wool Slab", "tile.concreteSlab.name=Concrete Slab"]
    # batch 16 (part 3): 1.20's advancement titles and descriptions, and its sleep messages
    L += ["sleep.players_sleeping=%s/%s players sleeping", "sleep.skipping_night=Sleeping through this night"]
    if REAL120_DIR and os.path.exists(os.path.join(REAL120_DIR, "lang", "en_us.json")):
        with open(os.path.join(REAL120_DIR, "lang", "en_us.json"), encoding="utf-8") as f:
            lang120 = json.load(f)
        L += ["%s=%s" % (k, v.replace("\n", " ")) for k, v in sorted(lang120.items()) if k.startswith("advancements.")]
        # batch 17: the trade screen (level names, "Trades", restocking)
        L += ["%s=%s" % (k, v) for k, v in sorted(lang120.items()) if k.startswith("merchant.")]
        # batch 17 (part 2): 1.13+'s command messages, the ones 1.12 doesn't have (its own keep their meaning)
        with open(path("lang/en_us.lang"), encoding="utf-8") as f:
            old112 = f.read()
        if BEGIN in old112:
            old112 = old112[:old112.index(BEGIN)]
        have = set(line.split("=", 1)[0] for line in old112.splitlines() if "=" in line)
        have |= set(line.split("=", 1)[0] for line in L if "=" in line)
        prefixes = ("commands.", "argument.", "arguments.", "chat.type.team.", "team.", "slot.")
        L += ["%s=%s" % (k, v.replace("\n", " ")) for k, v in sorted(lang120.items())
              if k.startswith(prefixes) and k not in have]
        # batch 17 (part 3): 1.20's creative tab names and the Operator Items Tab option
        # batch 18: the Select Data Packs screen, and unknown predicates and item modifiers
        L += ["%s=%s" % (k, lang120[k]) for k in ("dataPack.title", "pack.available.title", "pack.selected.title", "pack.incompatible",
                                                  "selectWorld.dataPacks", "predicate.unknown", "item_modifier.unknown")
              if k in lang120]
        L += ["%s=%s" % (k, v) for k, v in sorted(lang120.items()) if k.startswith("itemGroup.") or k == "options.operatorItemsTab"
              or k.startswith("gui.recipebook.")]
        # batch 17 (part 4): 1.20's Controls and Accessibility options, the debug stick and the jigsaw block
        L += ["%s=%s" % (k, v) for k, v in sorted(lang120.items())
              if k.startswith("jigsaw_block.") or k.startswith("item.minecraft.debug_stick.")
              or k in ("options.accessibility.title", "options.key.hold", "options.key.toggle", "options.screenEffectScale",
                       "options.fovEffectScale", "options.damageTiltStrength", "options.glintSpeed", "options.glintStrength",
                       "options.hideLightningFlashes")]
        L += ["tile.jigsaw.name=" + lang120.get("block.minecraft.jigsaw", "Jigsaw Block"),
              "item.debugStick.name=" + lang120.get("item.minecraft.debug_stick", "Debug Stick")]
    L += COMMAND_LANG_117
    p = path("lang/en_us.lang")
    with open(p, encoding="utf-8") as f:
        text = f.read()
    if BEGIN in text:
        before = text[:text.index(BEGIN)]
        after = text[text.index(END) + len(END):] if END in text else ""
        text = before.rstrip("\n") + "\n" + after.lstrip("\n")
    block = "\n" + BEGIN + "\n" + "\n".join(L) + "\n" + END + "\n"
    with open(p, "w", encoding="utf-8") as f:
        f.write(text.rstrip("\n") + "\n" + block)
    return len(L)


def main():
    global FORCE
    ap = argparse.ArgumentParser(description="Generate Aero Client Netherite + 26.3 assets")
    ap.add_argument("--force-textures", action="store_true", help="remake stand-in textures even if they exist")
    ap.add_argument("--real120", help="Minecraft 1.20.1 assets/minecraft folder: 1.20 content uses its files")
    ap.add_argument("--real", help="a modern Minecraft assets/minecraft folder (e.g. 26.3) to take the official "
                                   "textures and models from")
    ap.add_argument("--data120", default="/home/claude/misode/mcmeta/data/minecraft",
                    help="Minecraft 1.20.1's data/minecraft folder (misode's mcmeta): its advancements are converted")
    args = ap.parse_args()
    FORCE = args.force_textures
    global REAL_DIR, REAL
    REAL_DIR = os.path.abspath(args.real) if args.real else None
    global REAL120_DIR
    REAL120_DIR = os.path.abspath(args.real120) if args.real120 else None
    REAL = load_manifest()
    if REAL_DIR:
        REAL, missing = import_real_textures()
        print("Official textures copied: %d%s" % (len(REAL), (" (not found: %s)" % ", ".join(missing)) if missing else ""))

    make_textures()
    make_netherite()
    make_poplar()
    make_1_20_wood()
    make_flora_and_functional()
    make_archaeology()
    make_bamboo_plant()
    make_bookshelf_and_signs()
    make_smithing_copper_amethyst()
    make_deepslate_bees()
    make_batch5()
    make_batch6()
    make_batch7()
    make_batch8()
    make_batch9()
    make_batch10()
    make_batch11()
    make_batch11b()
    make_batch11c()
    make_batch11d()
    make_batch12()
    make_batch14()
    make_batch16()
    make_batch17()
    if os.path.isdir(os.path.join(args.data120, "advancements")):
        import convert_advancements
        adv, rep = convert_advancements.convert(args.data120, path(""))
        print("1.20 advancements: %d (%d criteria by event)" % (len(adv), len(rep["events"])))
    if args.real120:
        import make_flattening  # 1.20 block names for block displays (batch 16 part 4)
        make_flattening.main(args.real120)
        if os.path.isdir(os.path.join(args.data120, "tags")):
            import make_command_names  # 1.20 names, tags and properties for commands (batch 17 part 2)
            make_command_names.main(args.real120, args.data120)
        import make_creative_tabs  # 1.20's creative inventory tabs and their items (batch 17 part 3)
        make_creative_tabs.main(os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "desktopRuntime",
                                                             "resources", "assets", "minecraft")))
    global SOUND_SUBTITLES
    n_sounds, SOUND_SUBTITLES = make_sounds()
    print("1.20 sound events: %d" % n_sounds)
    print("Armor trim textures colored: %d" % make_trim_textures())
    make_trims()
    patch_trim_loot()
    make_colored_stairs_and_slabs()
    make_recipes()
    oak_sign_recipe()
    patched = patch_vanilla_plank_recipes()
    print("Vanilla recipes that now also take cobbled deepslate: %s" % ", ".join(patch_vanilla_cobblestone_recipes()))
    print("Vanilla recipes changed to 1.20's (batch 14): %s" % ", ".join(patch_vanilla_recipes_14()))
    dyed = patch_dye_recipes()
    print("Recipes that now also take 1.20's blue/white/black/brown dye: %d (%s)" % (len(dyed), ", ".join(dyed)))
    n = make_lang()
    print("Wrote %(blockstates)d blockstates, %(models)d models, %(recipes)d recipe files, "
          "%(textures)d stand-in textures." % written)
    print("Lang entries: %d. Vanilla recipes that now also take poplar planks: %s" % (n, ", ".join(patched)))


if __name__ == "__main__":
    main()
