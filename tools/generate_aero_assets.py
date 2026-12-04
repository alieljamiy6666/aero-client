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


def tex_exists(rel):
    return os.path.exists(path("textures/%s.png" % rel))


def save_tex(rel, img):
    p = path("textures/%s.png" % rel)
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
    save_tex("blocks/shelf_mushroom_top", remap(load_tex("blocks/mushroom_block_skin_brown"), SHELF))
    save_tex("blocks/shelf_mushroom_bottom", remap(load_tex("blocks/mushroom_block_inside"),
                                                   stops_of("#a08f72", "#cfbf9f", "#e8dcc2")))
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


def make_flora_and_functional():
    # Red shrub: plain (untinted) cross
    blockstate("red_shrub", {"variants": {"normal": {"model": "red_shrub"}}})
    model("red_shrub", {"parent": "block/cross", "textures": {"cross": "blocks/red_shrub"}})
    item_generated("red_shrub", "blocks/red_shrub")

    # Shelf mushroom: modelled sticking out to the south (+Z), log behind it (north)
    model("shelf_mushroom", {
        "parent": "block/block", "ambientocclusion": False,
        "textures": {"particle": "blocks/shelf_mushroom_top", "top": "blocks/shelf_mushroom_top",
                     "bottom": "blocks/shelf_mushroom_bottom"},
        "elements": [box([1, 7, 0], [15, 10, 7], {
            "up": face("#top", [1, 0, 15, 7]), "down": face("#bottom", [1, 9, 15, 16]),
            "south": face("#top", [1, 6, 15, 9]), "east": face("#top", [9, 6, 16, 9]),
            "west": face("#top", [0, 6, 7, 9]), "north": face("#bottom", [1, 6, 15, 9])})]})
    blockstate("shelf_mushroom", {"variants": {"facing=south": {"model": "shelf_mushroom"},
                                               "facing=west": {"model": "shelf_mushroom", "y": 90},
                                               "facing=north": {"model": "shelf_mushroom", "y": 180},
                                               "facing=east": {"model": "shelf_mushroom", "y": 270}}})
    item_from_block("shelf_mushroom")

    # Straw bed: flat 3px mattress; head part has a small straw pillow. Modelled facing south.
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
    variants = {}
    for facing, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
        for part in ("foot", "head"):
            v = {"model": "straw_bed_" + part}
            if y:
                v["y"] = y
            variants["facing=%s,part=%s" % (facing, part)] = v
    blockstate("straw_bed", {"variants": variants})
    item_generated("straw_bed", "items/straw_bed")

    # Cushions: a soft 5px pad in each wool color, with a slightly raised middle
    cv = {}
    for meta, name, unloc, english in COLORS:
        n = name + "_cushion"
        t = "blocks/wool_colored_" + name
        model(n, {"parent": "block/block", "textures": {"particle": t, "wool": t},
                  "elements": [
                      box([1, 0, 1], [15, 4, 15], {
                          "up": face("#wool", [1, 1, 15, 15]), "down": face("#wool", [1, 1, 15, 15], "down"),
                          "north": face("#wool", [1, 12, 15, 16]), "south": face("#wool", [1, 12, 15, 16]),
                          "east": face("#wool", [1, 12, 15, 16]), "west": face("#wool", [1, 12, 15, 16])}),
                      box([3, 4, 3], [13, 5, 13], {
                          "up": face("#wool", [3, 3, 13, 13]), "north": face("#wool", [3, 11, 13, 12]),
                          "south": face("#wool", [3, 11, 13, 12]), "east": face("#wool", [3, 11, 13, 12]),
                          "west": face("#wool", [3, 11, 13, 12])})]})
        cv["color=" + name] = {"model": n}
        item_from_block(n)
    blockstate("cushion", {"variants": cv})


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

    any_slab = [it("wooden_slab", d) for d in range(6)] + [it("poplar_slab")]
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

    vanilla = set(n[:-5] for n in os.listdir(path("recipes")) if n.endswith(".json"))
    for name, r in RECIPES.items():
        if name in vanilla:
            sys.exit("Recipe name %s clashes with a vanilla recipe" % name)
        write_json("recipes/aero/%s.json" % name, r, "recipes")
    write_json("recipes/eagler_recipe_loader/aero_recipes.json",
               {"recipes/aero/%s.json" % n: {} for n in sorted(RECIPES)}, "recipes")


# Vanilla recipes whose "any planks" list should also accept poplar planks.
# NOT the trapdoor/button/pressure plate: poplar has its own, and vanilla's would win.
NO_POPLAR = {"trapdoor", "wooden_button", "wooden_pressure_plate"}


def patch_vanilla_plank_recipes():
    poplar = {"item": "minecraft:poplar_planks"}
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
                if datas >= {0, 1, 2, 3, 4, 5} and poplar not in lst:
                    lst.append(dict(poplar))
                    changed = True
        if changed:
            with open(path(rel), "w") as f:
                json.dump(js, f, indent=2)
                f.write("\n")
            patched.append(fn[:-5])
    return patched


# ----------------------------------------------------------------------------
# lang
# ----------------------------------------------------------------------------

BEGIN = "# --- AERO CLIENT: Netherite + Minecraft 26.3 (generated by tools/generate_aero_assets.py) ---"
END = "# --- END AERO CLIENT ---"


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
    ]
    for meta, name, unloc, english in COLORS:
        L += ["tile.cushion.%s.name=%s Cushion" % (unloc, english),
              "tile.woolStairs.%s.name=%s Wool Stairs" % (unloc, english),
              "tile.concreteStairs.%s.name=%s Concrete Stairs" % (unloc, english),
              "tile.woolSlab.%s.name=%s Wool Slab" % (unloc, english),
              "tile.concreteSlab.%s.name=%s Concrete Slab" % (unloc, english)]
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
    args = ap.parse_args()
    FORCE = args.force_textures

    make_textures()
    make_netherite()
    make_poplar()
    make_flora_and_functional()
    make_colored_stairs_and_slabs()
    make_recipes()
    patched = patch_vanilla_plank_recipes()
    n = make_lang()
    print("Wrote %(blockstates)d blockstates, %(models)d models, %(recipes)d recipe files, "
          "%(textures)d stand-in textures." % written)
    print("Lang entries: %d. Vanilla recipes that now also take poplar planks: %s" % (n, ", ".join(patched)))


if __name__ == "__main__":
    main()
