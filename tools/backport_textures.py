#!/usr/bin/env python3
"""
Aero Client texture backporter
==============================

Applies a resource pack to Aero Client's built-in 1.12.2 textures
(desktopRuntime/resources/assets/minecraft), or builds a standalone 1.12.2
resource pack .zip from it.

It understands two kinds of input pack:

1. A pack that is already in 1.12 format (pack_format 3, folders
   textures/blocks + textures/items), e.g. "Backport Everything 1.12".
2. A modern pack (1.13 ... 26.x: textures/block + textures/item, or an
   extracted 26.x client jar). Modern file names are mapped back to their
   1.12.2 names (oak_planks.png -> planks_oak.png, cod.png -> fish_cod_raw.png,
   totem_of_undying.png -> totem.png, ...).

The #1 rule is: NEVER create a purple-and-black ("missing") texture. Every
file is checked the same way the 1.12 game checks it before it is copied:

* Block/item textures must be square, OR be a vertical strip of square frames
  with a valid .mcmeta animation (every frame index < number of frames).
  A tall strip with no .mcmeta is cut down to its first frame.
* An animated vanilla texture is only replaced by something whose frames
  still work with its .mcmeta (or that brings its own valid .mcmeta).
* Every other texture (mobs, GUI, armor layers, sky, ...) must keep the same
  shape (width:height ratio) as the 1.12 file it replaces, because the 1.12
  models and screens read pixels at fixed spots. Higher resolution is fine.
* Mob/chest/GUI textures whose LAYOUT changed after 1.12 are not taken from
  modern packs at all (chests, villagers, horses, furnace arrows, ...).
* JSON models/blockstates from a 1.12 pack are only copied when every model
  and texture they point at exists.
* Anything that fails a check keeps its existing 1.12 texture, and is listed
  in the report.

Usage
-----
    # apply a pack to the client (what the repo uses)
    python3 tools/backport_textures.py path/to/pack.zip

    # preview only, change nothing
    python3 tools/backport_textures.py path/to/pack.zip --dry-run

    # build a standalone 1.12.2 resource pack zip instead
    python3 tools/backport_textures.py path/to/26.3.jar --zip out_1.12.2_pack.zip

Needs Python 3.8+ and Pillow (pip install pillow).
"""

import argparse
import io
import json
import os
import re
import sys
import zipfile

try:
    from PIL import Image
except ImportError:
    sys.exit("This script needs Pillow: pip install pillow")

HERE = os.path.dirname(os.path.abspath(__file__))
DEFAULT_ASSETS = os.path.join(HERE, "..", "desktopRuntime", "resources", "assets", "minecraft")

# --------------------------------------------------------------------------
# Modern (1.13+) -> 1.12.2 file names
# --------------------------------------------------------------------------

COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
          "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"]


def c12(color):
    """1.12 calls light gray 'silver'."""
    return "silver" if color == "light_gray" else color


WOODS = {"oak": "oak", "spruce": "spruce", "birch": "birch", "jungle": "jungle",
         "acacia": "acacia", "dark_oak": "big_oak"}
SAPLINGS = {"oak": "oak", "spruce": "spruce", "birch": "birch", "jungle": "jungle",
            "acacia": "acacia", "dark_oak": "roofed_oak"}
DOORS = {"oak": "wood", "spruce": "spruce", "birch": "birch", "jungle": "jungle",
         "acacia": "acacia", "dark_oak": "dark_oak", "iron": "iron"}


def build_block_map():
    m = {}
    for w, w12 in WOODS.items():
        m[w + "_planks"] = "planks_" + w12
        m[w + "_log"] = "log_" + w12
        m[w + "_log_top"] = "log_" + w12 + "_top"
        m[w + "_leaves"] = "leaves_" + w12
    for w, w12 in SAPLINGS.items():
        m[w + "_sapling"] = "sapling_" + w12
    for w, w12 in DOORS.items():
        m[w + "_door_bottom"] = "door_" + w12 + "_lower"
        m[w + "_door_top"] = "door_" + w12 + "_upper"
    m["oak_trapdoor"] = "trapdoor"
    for c in COLORS:
        m[c + "_wool"] = "wool_colored_" + c12(c)
        m[c + "_terracotta"] = "hardened_clay_stained_" + c12(c)
        m[c + "_glazed_terracotta"] = "glazed_terracotta_" + c12(c)
        m[c + "_concrete"] = "concrete_" + c12(c)
        m[c + "_concrete_powder"] = "concrete_powder_" + c12(c)
        m[c + "_stained_glass"] = "glass_" + c12(c)
        m[c + "_stained_glass_pane_top"] = "glass_pane_top_" + c12(c)
        m[c + "_shulker_box"] = "shulker_top_" + c12(c)
    for i in range(8):
        m["wheat_stage%d" % i] = "wheat_stage_%d" % i
    for i in range(4):
        m["carrots_stage%d" % i] = "carrots_stage_%d" % i
        m["potatoes_stage%d" % i] = "potatoes_stage_%d" % i
        m["beetroots_stage%d" % i] = "beetroots_stage_%d" % i
    for i in range(3):
        m["nether_wart_stage%d" % i] = "nether_wart_stage_%d" % i
        m["cocoa_stage%d" % i] = "cocoa_stage_%d" % i
    for part in ("top", "bottom"):
        m["sunflower_" + part] = "double_plant_sunflower_" + part
        m["lilac_" + part] = "double_plant_syringa_" + part
        m["tall_grass_" + part] = "double_plant_grass_" + part
        m["large_fern_" + part] = "double_plant_fern_" + part
        m["rose_bush_" + part] = "double_plant_rose_" + part
        m["peony_" + part] = "double_plant_paeonia_" + part
    m.update({
        "sunflower_front": "double_plant_sunflower_front", "sunflower_back": "double_plant_sunflower_back",
        "granite": "stone_granite", "polished_granite": "stone_granite_smooth",
        "diorite": "stone_diorite", "polished_diorite": "stone_diorite_smooth",
        "andesite": "stone_andesite", "polished_andesite": "stone_andesite_smooth",
        "mossy_cobblestone": "cobblestone_mossy", "stone_bricks": "stonebrick",
        "mossy_stone_bricks": "stonebrick_mossy", "cracked_stone_bricks": "stonebrick_cracked",
        "chiseled_stone_bricks": "stonebrick_carved", "smooth_stone": "stone_slab_top",
        "smooth_stone_slab_side": "stone_slab_side", "bricks": "brick",
        "grass_block_top": "grass_top", "grass_block_side": "grass_side",
        "grass_block_side_overlay": "grass_side_overlay", "grass_block_snow": "grass_side_snowed",
        "podzol_top": "dirt_podzol_top", "podzol_side": "dirt_podzol_side",
        "farmland": "farmland_dry", "farmland_moist": "farmland_wet",
        "dirt_path_top": "grass_path_top", "dirt_path_side": "grass_path_side",
        "sandstone": "sandstone_normal", "chiseled_sandstone": "sandstone_carved",
        "cut_sandstone": "sandstone_smooth", "red_sandstone": "red_sandstone_normal",
        "chiseled_red_sandstone": "red_sandstone_carved", "cut_red_sandstone": "red_sandstone_smooth",
        "nether_quartz_ore": "quartz_ore", "chiseled_quartz_block": "quartz_block_chiseled",
        "chiseled_quartz_block_top": "quartz_block_chiseled_top", "quartz_pillar": "quartz_block_lines",
        "quartz_pillar_top": "quartz_block_lines_top", "terracotta": "hardened_clay",
        "poppy": "flower_rose", "dandelion": "flower_dandelion", "blue_orchid": "flower_blue_orchid",
        "allium": "flower_allium", "azure_bluet": "flower_houstonia", "red_tulip": "flower_tulip_red",
        "orange_tulip": "flower_tulip_orange", "white_tulip": "flower_tulip_white",
        "pink_tulip": "flower_tulip_pink", "oxeye_daisy": "flower_oxeye_daisy",
        "short_grass": "tallgrass", "grass": "tallgrass", "dead_bush": "deadbush",
        "sugar_cane": "reeds", "lily_pad": "waterlily", "brown_mushroom": "mushroom_brown",
        "red_mushroom": "mushroom_red", "brown_mushroom_block": "mushroom_block_skin_brown",
        "red_mushroom_block": "mushroom_block_skin_red", "mushroom_stem": "mushroom_block_skin_stem",
        "melon_stem": "melon_stem_disconnected", "attached_melon_stem": "melon_stem_connected",
        "pumpkin_stem": "pumpkin_stem_disconnected", "attached_pumpkin_stem": "pumpkin_stem_connected",
        "carved_pumpkin": "pumpkin_face_off", "jack_o_lantern": "pumpkin_face_on",
        "redstone_torch": "redstone_torch_on", "repeater": "repeater_off", "comparator": "comparator_off",
        "redstone_lamp": "redstone_lamp_off", "piston_top": "piston_top_normal",
        "observer_back_on": "observer_back_lit", "dispenser_front": "dispenser_front_horizontal",
        "dropper_front": "dropper_front_horizontal", "furnace_front": "furnace_front_off",
        "note_block": "noteblock", "rail": "rail_normal", "rail_corner": "rail_normal_turned",
        "powered_rail": "rail_golden", "powered_rail_on": "rail_golden_powered",
        "detector_rail": "rail_detector", "detector_rail_on": "rail_detector_powered",
        "activator_rail": "rail_activator", "activator_rail_on": "rail_activator_powered",
        "torch": "torch_on", "end_stone_bricks": "end_bricks", "nether_bricks": "nether_brick",
        "red_nether_bricks": "red_nether_brick", "magma_block": "magma", "wet_sponge": "sponge_wet",
        "packed_ice": "ice_packed", "prismarine": "prismarine_rough", "dark_prismarine": "prismarine_dark",
        "slime_block": "slime", "cobweb": "web", "anvil": "anvil_base", "anvil_top": "anvil_top_damaged_0",
        "chipped_anvil_top": "anvil_top_damaged_1", "damaged_anvil_top": "anvil_top_damaged_2",
        "spawner": "mob_spawner", "end_portal_frame_top": "endframe_top",
        "end_portal_frame_side": "endframe_side", "end_portal_frame_eye": "endframe_eye",
        "fire_0": "fire_layer_0", "fire_1": "fire_layer_1", "item_frame": "itemframe_background",
        "enchanting_table_top": "enchanting_table_top", "chorus_flower_dead": "chorus_flower_dead",
        "purple_shulker_box": "shulker_top_purple",
        "nether_portal": "portal", "tripwire": "trip_wire", "tripwire_hook": "trip_wire_source",
    })
    return m


def build_item_map():
    m = {}
    for t in ("sword", "pickaxe", "axe", "shovel", "hoe"):
        m["wooden_" + t] = "wood_" + t
        m["golden_" + t] = "gold_" + t
    for a in ("helmet", "chestplate", "leggings", "boots"):
        m["golden_" + a] = "gold_" + a
    dyes = {"ink_sac": "black", "red_dye": "red", "green_dye": "green", "cocoa_beans": "brown",
            "lapis_lazuli": "blue", "purple_dye": "purple", "cyan_dye": "cyan", "light_gray_dye": "silver",
            "gray_dye": "gray", "pink_dye": "pink", "lime_dye": "lime", "yellow_dye": "yellow",
            "light_blue_dye": "light_blue", "magenta_dye": "magenta", "orange_dye": "orange",
            "bone_meal": "white"}
    for k, v in dyes.items():
        m[k] = "dye_powder_" + v
    for d in ("13", "cat", "blocks", "chirp", "far", "mall", "mellohi", "stal", "strad", "ward", "11", "wait"):
        m["music_disc_" + d] = "record_" + d
    # boats: 1.12 already uses the modern names (oak_boat.png ...)
    for w, w12 in DOORS.items():
        m[w + "_door"] = "door_" + w12
    m.update({
        "beef": "beef_raw", "cooked_beef": "beef_cooked", "porkchop": "porkchop_raw",
        "cooked_porkchop": "porkchop_cooked", "chicken": "chicken_raw", "cooked_chicken": "chicken_cooked",
        "mutton": "mutton_raw", "cooked_mutton": "mutton_cooked", "rabbit": "rabbit_raw",
        "cooked_rabbit": "rabbit_cooked", "cod": "fish_cod_raw", "cooked_cod": "fish_cod_cooked",
        "salmon": "fish_salmon_raw", "cooked_salmon": "fish_salmon_cooked",
        "tropical_fish": "fish_clownfish_raw", "pufferfish": "fish_pufferfish_raw",
        "baked_potato": "potato_baked", "poisonous_potato": "potato_poisonous",
        "golden_carrot": "carrot_golden", "golden_apple": "apple_golden", "melon_slice": "melon",
        "glistering_melon_slice": "melon_speckled", "wheat_seeds": "seeds_wheat",
        "pumpkin_seeds": "seeds_pumpkin", "melon_seeds": "seeds_melon",
        "fermented_spider_eye": "spider_eye_fermented", "popped_chorus_fruit": "chorus_fruit_popped",
        "potion": "potion_bottle_drinkable", "splash_potion": "potion_bottle_splash",
        "lingering_potion": "potion_bottle_lingering", "glass_bottle": "potion_bottle_empty",
        "bucket": "bucket_empty", "water_bucket": "bucket_water", "lava_bucket": "bucket_lava",
        "milk_bucket": "bucket_milk", "totem_of_undying": "totem", "fishing_rod": "fishing_rod_uncast",
        "bow": "bow_standby", "map": "map_empty", "filled_map": "map_filled",
        "filled_map_markings": "map_filled_markings", "book": "book_normal",
        "writable_book": "book_writable", "written_book": "book_written", "enchanted_book": "book_enchanted",
        "slime_ball": "slimeball", "redstone": "redstone_dust", "nether_brick": "netherbrick",
        "armor_stand": "wooden_armorstand", "minecart": "minecart_normal", "chest_minecart": "minecart_chest",
        "furnace_minecart": "minecart_furnace", "hopper_minecart": "minecart_hopper",
        "tnt_minecart": "minecart_tnt", "command_block_minecart": "minecart_command_block",
        "oak_sign": "sign", "fire_charge": "fireball", "firework_rocket": "fireworks",
        "firework_star": "fireworks_charge", "firework_star_overlay": "fireworks_charge_overlay",
        "golden_horse_armor": "gold_horse_armor", "sugar_cane": "reeds", "experience_bottle": "experience_bottle",
        "clock": "clock_00", "compass": "compass_00",
    })
    return m


BLOCK_MAP = build_block_map()
ITEM_MAP = build_item_map()

ARMOR_MATERIALS = {"leather": "leather", "chainmail": "chainmail", "iron": "iron", "gold": "gold",
                   "diamond": "diamond", "netherite": "netherite"}

# Mob/chest textures whose UV layout changed after 1.12. From MODERN packs these
# are never copied (the 1.12 model would read the wrong pixels).
MODERN_ENTITY_DENY = ("entity/chest/", "entity/villager/", "entity/zombie_villager/", "entity/horse/",
                      "entity/cow/", "entity/pig/", "entity/chicken/", "entity/cat/",
                      "entity/wolf/", "entity/llama/", "entity/equipment/", "entity/shield", "entity/banner",
                      "entity/signs/", "entity/conduit", "entity/trident", "entity/turtle")

# Places in 1.12 that are atlas sprites (must be square or animated strips).
ATLAS_DIRS = ("textures/blocks/", "textures/items/")

# Top-level folders in a 1.12 pack that are safe to take (after checks).
ALLOWED_PREFIXES = ("textures/", "blockstates/", "models/block/", "models/item/", "texts/")

WATER_TINT = (0x3F, 0x76, 0xE4)  # modern water is gray + tinted in code; 1.12 needs blue pixels


# --------------------------------------------------------------------------
# Reading packs
# --------------------------------------------------------------------------

def read_pack(path):
    """Returns {path inside assets/minecraft: bytes} plus pack.mcmeta json (or None)."""
    files = {}
    meta = None
    if os.path.isdir(path):
        for root, _, names in os.walk(path):
            for n in names:
                full = os.path.join(root, n)
                rel = os.path.relpath(full, path).replace(os.sep, "/")
                with open(full, "rb") as f:
                    data = f.read()
                _collect(files, rel, data)
                if rel == "pack.mcmeta":
                    meta = _json(data)
    else:
        with zipfile.ZipFile(path) as z:
            for info in z.infolist():
                if info.is_dir():
                    continue
                data = z.read(info)
                _collect(files, info.filename, data)
                if info.filename == "pack.mcmeta":
                    meta = _json(data)
    return files, meta


def _collect(files, rel, data):
    prefix = "assets/minecraft/"
    if rel.startswith(prefix):
        files[rel[len(prefix):]] = data


def _json(data):
    try:
        return json.loads(data.decode("utf-8-sig"))
    except Exception:
        return None


def is_modern(files, meta):
    if any(k.startswith("textures/block/") or k.startswith("textures/item/") for k in files):
        return True
    try:
        return int(meta["pack"]["pack_format"]) > 3
    except Exception:
        return False


# --------------------------------------------------------------------------
# Modern -> 1.12 path conversion
# --------------------------------------------------------------------------

def convert_modern_path(rel):
    """Returns the 1.12 path for a modern path, or None to skip it."""
    if not (rel.endswith(".png") or rel.endswith(".png.mcmeta")):
        return None
    ext = ".png.mcmeta" if rel.endswith(".png.mcmeta") else ".png"
    base = rel[:-len(ext)]

    m = re.match(r"textures/block/([^/]+)$", base)
    if m:
        return "textures/blocks/" + BLOCK_MAP.get(m.group(1), m.group(1)) + ext
    m = re.match(r"textures/item/([^/]+)$", base)
    if m:
        return "textures/items/" + ITEM_MAP.get(m.group(1), m.group(1)) + ext

    m = re.match(r"textures/entity/equipment/humanoid(_leggings)?/([a-z_]+?)(_overlay)?$", base)
    if m and m.group(2) in ARMOR_MATERIALS:
        layer = "2" if m.group(1) else "1"
        return "textures/models/armor/%s_layer_%s%s%s" % (ARMOR_MATERIALS[m.group(2)], layer,
                                                          "_overlay" if m.group(3) else "", ext)
    if base.startswith("textures/models/armor/"):
        return rel

    # Block entities whose layout is the same as 1.12's (only the file names changed):
    # beds and shulker boxes ("light_gray" was "silver"), and the oak sign.
    m = re.match(r"textures/entity/(bed|shulker)/(.+)$", base)
    if m:
        return "textures/entity/%s/%s%s" % (m.group(1), m.group(2).replace("light_gray", "silver"), ext)
    if base == "textures/entity/signs/oak":
        return "textures/entity/sign" + ext

    if base.startswith("textures/entity/"):
        if any(base.startswith("textures/" + d) for d in MODERN_ENTITY_DENY):
            return None
        return rel

    # Modern GUI: screens were split into small sprites in 1.20.2; the 1.12 game
    # needs the old combined sheets, so only a few plain textures are taken.
    if base.startswith("textures/gui/"):
        if base.startswith("textures/gui/sprites/") or base.startswith("textures/gui/container/"):
            return None
        return rel

    for ok in ("textures/environment/", "textures/colormap/", "textures/particle/", "textures/misc/",
               "textures/painting/", "textures/map/", "textures/font/"):
        if base.startswith(ok):
            return rel
    return None


# Misspelled / modern names that some 1.12 packs ship by mistake
TYPO_FIXES = {"carrot_stage_0": "carrots_stage_0", "red_standstone_smooth": "red_sandstone_smooth"}


def fix_112_name(rel, assets, provided):
    """In a 1.12 pack, map a block/item texture with a wrong name onto the 1.12
    file it was meant for (only when that file exists and the pack has no
    correctly-named copy)."""
    m = re.match(r"textures/(blocks|items)/([^/]+?)(\.png(?:\.mcmeta)?)$", rel)
    if not m or os.path.exists(os.path.join(assets, "textures/%s/%s.png" % (m.group(1), m.group(2)))):
        return rel
    table = BLOCK_MAP if m.group(1) == "blocks" else ITEM_MAP
    name = TYPO_FIXES.get(m.group(2)) or table.get(m.group(2))
    if not name:
        mm = re.match(r"(.+_stage)(\d)$", m.group(2))
        name = mm.group(1) + "_" + mm.group(2) if mm else None
    if name:
        fixed = "textures/%s/%s%s" % (m.group(1), name, m.group(3))
        if os.path.exists(os.path.join(assets, "textures/%s/%s.png" % (m.group(1), name))) and fixed not in provided:
            return fixed
    return rel


# --------------------------------------------------------------------------
# Image + animation checks
# --------------------------------------------------------------------------

def load_png(data):
    try:
        img = Image.open(io.BytesIO(data))
        img.load()
        return img
    except Exception:
        return None


def png_size(path):
    try:
        with Image.open(path) as img:
            return img.size
    except Exception:
        return None


def frames_needed(meta_json):
    """Highest frame index the .mcmeta uses (or -1 if it lists no frames)."""
    anim = (meta_json or {}).get("animation")
    if not isinstance(anim, dict):
        return None
    hi = -1
    for f in anim.get("frames", []) or []:
        if isinstance(f, int):
            hi = max(hi, f)
        elif isinstance(f, dict) and isinstance(f.get("index"), int):
            hi = max(hi, f["index"])
        else:
            return None  # malformed
    return hi


def has_animation(meta_json):
    return isinstance(meta_json, dict) and isinstance(meta_json.get("animation"), dict)


def sprite_ok(w, h, meta_json):
    """Mirrors TextureAtlasSprite.loadSprite in 1.12: True if this loads without becoming 'missing'.
    A .mcmeta without an "animation" section (modern packs add "texture" settings
    1.12 doesn't use) counts as no animation."""
    if w <= 0 or h <= 0:
        return False
    if not has_animation(meta_json):
        return w == h
    hi = frames_needed(meta_json)
    if hi is None:
        return False
    if h % w != 0:
        return False
    return hi < h // w


def to_png_bytes(img):
    out = io.BytesIO()
    img.save(out, format="PNG", optimize=True)
    return out.getvalue()


def tint(img, rgb):
    img = img.convert("RGBA")
    r, g, b, a = img.split()
    r = r.point(lambda v: v * rgb[0] // 255)
    g = g.point(lambda v: v * rgb[1] // 255)
    b = b.point(lambda v: v * rgb[2] // 255)
    return Image.merge("RGBA", (r, g, b, a))


# --------------------------------------------------------------------------
# JSON model checks (1.12 packs)
# --------------------------------------------------------------------------

BUILTIN_MODELS = {"builtin/generated", "builtin/entity", "builtin/missing", "block/block", "item/generated",
                  "item/handheld"}


def norm_model(name, kind="block"):
    name = name.replace("minecraft:", "")
    if "/" not in name:
        name = kind + "/" + name
    return name


def norm_tex(name):
    return name.replace("minecraft:", "")


class AssetView:
    """Looks up a file in the incoming changes first, then in the client's assets."""

    def __init__(self, assets_dir, pending):
        self.assets = assets_dir
        self.pending = pending

    def exists(self, rel):
        return rel in self.pending or os.path.exists(os.path.join(self.assets, rel))

    def read_json(self, rel):
        if rel in self.pending:
            return _json(self.pending[rel])
        p = os.path.join(self.assets, rel)
        if os.path.exists(p):
            with open(p, "rb") as f:
                return _json(f.read())
        return None


def model_ok(view, model, seen=None, textures=None):
    """True if this block/item model, its parents and all its textures exist."""
    seen = seen if seen is not None else set()
    textures = textures if textures is not None else {}
    if model in BUILTIN_MODELS or model.startswith("builtin/"):
        return all(_tex_ok(view, textures, v) for v in textures.values())
    if model in seen:
        return False
    seen.add(model)
    js = view.read_json("models/" + model + ".json")
    if not isinstance(js, dict):
        return False
    merged = dict(js.get("textures", {}) or {})
    merged.update(textures)
    parent = js.get("parent")
    if parent:
        return model_ok(view, norm_model(parent), seen, merged)
    return all(_tex_ok(view, merged, v) for v in merged.values())


def _tex_ok(view, textures, value, depth=0):
    if depth > 16:
        return False
    if value.startswith("#"):
        ref = value[1:]
        return ref in textures and _tex_ok(view, textures, textures[ref], depth + 1)
    return view.exists("textures/" + norm_tex(value) + ".png")


FACES = {"north", "south", "east", "west", "up", "down"}


def elements_problem(elements):
    """Why 1.12 would refuse these model elements (None if they're fine)."""
    if not isinstance(elements, list):
        return "elements is not a list"
    for e in elements:
        if not isinstance(e, dict):
            return "bad element"
        for key in ("from", "to"):
            v = e.get(key)
            if not (isinstance(v, list) and len(v) == 3 and all(-16 <= c <= 32 for c in v)):
                return "element %s %r is outside -16..32" % (key, v)
        r = e.get("rotation")
        if r is not None:
            if r.get("axis") not in ("x", "y", "z") or r.get("angle") not in (0, 22.5, -22.5, 45, -45, 0.0):
                return "element rotation %r (1.12 allows 0, 22.5, 45 on x/y/z)" % (r,)
            if not (isinstance(r.get("origin"), list) and len(r["origin"]) == 3):
                return "element rotation without origin"
        faces = e.get("faces")
        if not isinstance(faces, dict) or not faces:
            return "element without faces"
        for fname, f in faces.items():
            if fname not in FACES:
                return "unknown face %r" % fname
            if not isinstance(f, dict) or not isinstance(f.get("texture"), str):
                return "face without texture"
            if f.get("rotation", 0) not in (0, 90, 180, 270):
                return "face rotation %r" % f.get("rotation")
            if "cullface" in f and f["cullface"] not in FACES:
                return "bad cullface %r" % f["cullface"]
    return None


def model_chain(view, model, textures=None, chain=None, seen=None, elements=None, need_particle=False,
                block_model=False):
    """Returns (ok, files) for a model: files = every model file in its parent chain.

    Besides "does every file and texture exist", this checks what 1.12 would
    draw as the purple/black missing texture: an element face whose "#name"
    doesn't resolve, a "#name" pointing at the same model ("upward reference"),
    element coordinates or rotations 1.12 refuses, and (for block models used
    by a blockstate) a missing "particle" texture, which shows when breaking."""
    textures = dict(textures or {})
    chain = chain if chain is not None else []
    seen = seen if seen is not None else set()
    if model.startswith("builtin/") or model in BUILTIN_MODELS:
        if block_model and not elements:
            chain.append("(no elements: 1.12 draws a block model without elements as missing)")
            return False, chain
        return _final_ok(view, textures, elements, need_particle), chain
    rel = "models/" + model + ".json"
    chain.append(rel)
    if model in seen:
        return False, chain
    seen.add(model)
    js = view.read_json(rel)
    if not isinstance(js, dict):
        return False, chain
    own = js.get("textures", {}) or {}
    for k, v in own.items():
        # 1.12 can't resolve "#x" when x is defined in the same model ("upward reference")
        if isinstance(v, str) and v.startswith("#") and v[1:] in own and v[1:] != k:
            return False, chain
    merged = dict(own)
    merged.update(textures)
    if elements is None and js.get("elements"):
        elements = js["elements"]
        if elements_problem(elements):
            chain.append("(%s)" % elements_problem(elements))
            return False, chain
    if js.get("parent"):
        return model_chain(view, norm_model(js["parent"]), merged, chain, seen, elements, need_particle,
                           block_model)
    if block_model and not elements:
        # 1.12's ModelBakery logs "Missing elements" and uses the missing model
        chain.append("(no elements: 1.12 draws a block model without elements as missing)")
        return False, chain
    ok = _final_ok(view, merged, elements, need_particle)
    if not ok:
        chain.append("(a texture or element face texture doesn't resolve%s)" %
                     (", or no particle texture" if need_particle else ""))
    return ok, chain


def _final_ok(view, textures, elements, need_particle):
    if not all(_tex_ok(view, textures, v) for v in textures.values()):
        return False
    for e in elements or []:
        for f in e["faces"].values():
            t = f["texture"]
            if not _tex_ok(view, textures, t if t.startswith("#") else "#" + t if t in textures else t):
                return False
    if need_particle and elements and not ("particle" in textures and _tex_ok(view, textures, textures["particle"])):
        return False
    return True


def find_broken(assets, writes):
    """Every blockstate/item model in (client + writes) that would show as missing."""
    view = AssetView(assets, writes)
    names = set()
    for sub in ("blockstates", "models/item"):
        root = os.path.join(assets, sub)
        if os.path.isdir(root):
            names.update(sub + "/" + n for n in os.listdir(root) if n.endswith(".json"))
    names.update(r for r in writes if r.startswith("blockstates/") or r.startswith("models/item/"))
    bad = []
    for rel in sorted(names):
        js = view.read_json(rel)
        if rel.startswith("models/item/"):
            ok, chain = model_chain(view, "item/" + rel[len("models/item/"):-5])
            if not ok:
                bad.append((chain, "an item model it needs is broken"))
            continue
        if not isinstance(js, dict):
            bad.append(([rel], "blockstate is not valid JSON"))
            continue
        entries = []  # (entry, does its particle texture get used)
        for v in (js.get("variants") or {}).values():
            entries += [(x, True) for x in (v if isinstance(v, list) else [v])]
        for i, part in enumerate(js.get("multipart") or []):
            a = part.get("apply")
            # a multipart block's particles come from its FIRST part's model (MultipartBakedModel)
            entries += [(x, i == 0) for x in (a if isinstance(a, list) else [a])]
        for e, particle in entries:
            if not isinstance(e, dict) or "model" not in e:
                bad.append(([rel], "bad blockstate entry"))
                continue
            # (1.12's Variant always puts "block/" in front of a blockstate's model name)
            ok, chain = model_chain(view, "block/" + e["model"].replace("minecraft:", ""), need_particle=particle,
                                    block_model=True)
            if not ok:
                bad.append(([rel] + chain, "model %s can't find all its parts" % e["model"]))
    return bad


def blockstate_ok(view, rel, new_js):
    old = view.read_json(rel) if os.path.exists(os.path.join(view.assets, rel)) else None
    if not isinstance(new_js, dict):
        return False, "not valid JSON"
    if "variants" in new_js:
        if old and "variants" in old and not set(old["variants"]).issubset(set(new_js["variants"])):
            return False, "drops variants the game needs"
        if old and "multipart" in old:
            return False, "replaces a multipart blockstate"
        for v in new_js["variants"].values():
            for entry in (v if isinstance(v, list) else [v]):
                if not isinstance(entry, dict) or "model" not in entry:
                    return False, "bad variant"
                if not model_ok(view, norm_model(entry["model"])):
                    return False, "model %s is missing something" % entry["model"]
        return True, ""
    return False, "only 'variants' blockstates are taken from packs"


# --------------------------------------------------------------------------
# Main
# --------------------------------------------------------------------------

def plan(files, modern, assets):
    """Decides what to write. Returns (writes, deletes, skipped)."""
    writes, deletes, skipped = {}, [], []

    # 1. Collect candidate textures (+ their mcmeta) under 1.12 paths
    cand_png, cand_meta = {}, {}
    provided = set(files)
    for rel, data in files.items():
        tgt = convert_modern_path(rel) if modern else fix_112_name(rel, assets, provided)
        if tgt is None:
            if rel.endswith(".png"):
                skipped.append((rel, "not used by 1.12 (or its layout changed after 1.12)"))
            continue
        if not tgt.startswith("textures/"):
            continue
        if tgt.endswith(".png"):
            cand_png[tgt] = (rel, data)
        elif tgt.endswith(".png.mcmeta"):
            cand_meta[tgt[:-len(".mcmeta")]] = _json(data)

    # 2. JSON models/blockstates (1.12 packs only)
    json_writes = {}
    if not modern:
        for rel, data in files.items():
            if rel.endswith(".json") and (rel.startswith("models/block/") or rel.startswith("models/item/")
                                          or rel.startswith("blockstates/")):
                json_writes[rel] = data

    # 3. Check each texture
    for tgt, (src, data) in sorted(cand_png.items()):
        img = load_png(data)
        if img is None:
            skipped.append((src, "not a readable PNG"))
            continue
        w, h = img.size
        dest = os.path.join(assets, tgt)
        exists = os.path.exists(dest)
        old_meta_path = dest + ".mcmeta"
        old_meta = None
        if os.path.exists(old_meta_path):
            with open(old_meta_path, "rb") as f:
                old_meta = _json(f.read())
        new_meta = cand_meta.get(tgt)
        if new_meta is not None and not has_animation(new_meta):
            new_meta = None  # only "texture" settings: nothing 1.12 needs

        if modern and tgt in ("textures/blocks/water_still.png", "textures/blocks/water_flow.png",
                              "textures/blocks/water_overlay.png"):
            img = tint(img, WATER_TINT)
            data = to_png_bytes(img)

        if tgt.startswith(ATLAS_DIRS):
            meta = new_meta if new_meta is not None else old_meta
            if sprite_ok(w, h, meta):
                writes[tgt] = data
                if new_meta is not None:
                    writes[tgt + ".mcmeta"] = json.dumps(new_meta, indent=2).encode()
                continue
            if new_meta is None and old_meta is not None and sprite_ok(w, h, None):
                # still square, but the old animation needs more frames -> drop the old .mcmeta
                writes[tgt] = data
                deletes.append(tgt + ".mcmeta")
                continue
            if h > w and h % w == 0 and new_meta is None and old_meta is None:
                writes[tgt] = to_png_bytes(img.crop((0, 0, w, w)))
                skipped.append((src, "animated strip without .mcmeta: used its first frame only"))
                continue
            skipped.append((src, "%dx%d would load as a missing texture in 1.12" % (w, h)))
            continue

        # Not an atlas sprite: must match the shape of the 1.12 file it replaces
        if not exists:
            skipped.append((src, "1.12 has no texture here (nothing would use it)"))
            continue
        old = png_size(dest)
        if old is None:
            skipped.append((src, "existing 1.12 file unreadable"))
            continue
        ow, oh = old
        same_shape = w * oh == h * ow and (w % ow == 0 or ow % w == 0)
        if tgt.startswith("textures/colormap/") and (w, h) != (ow, oh):
            same_shape = False
        if not same_shape:
            skipped.append((src, "%dx%d does not match the 1.12 layout %dx%d" % (w, h, ow, oh)))
            continue
        writes[tgt] = data
        if new_meta is not None:
            writes[tgt + ".mcmeta"] = json.dumps(new_meta, indent=2).encode()

    # 4. Pack JSON. Take every model/blockstate that parses, then check EVERY
    #    blockstate and item model of the finished set (client + pack). If
    #    something can't resolve and a pack file is involved, that pack file is
    #    dropped (so the client's own version is used) and the check repeats.
    for rel, data in json_writes.items():
        if not isinstance(_json(data), dict):
            skipped.append((rel, "not valid JSON"))
        elif rel.startswith("blockstates/") and "variants" not in _json(data):
            skipped.append((rel, "only 'variants' blockstates are taken from packs"))
        else:
            writes[rel] = data
    while True:
        bad = find_broken(assets, writes)
        drop = set()
        for chain, why in bad:
            for f in chain:
                if f in writes and f.endswith(".json"):
                    drop.add((f, why))
        if not drop:
            break
        for f, why in drop:
            if f in writes:
                del writes[f]
                skipped.append((f, why))

    # 5. A texture brand new to 1.12 (no file before) is only worth copying if a model uses it
    used = set()
    for rel, data in writes.items():
        if rel.endswith(".json"):
            for v in re.findall(r'"((?:minecraft:)?(?:blocks|items)/[^"#]+)"', data.decode("utf-8", "ignore")):
                used.add("textures/" + norm_tex(v) + ".png")
    for tgt in list(writes):
        if tgt.startswith(ATLAS_DIRS) and tgt.endswith(".png") and not os.path.exists(os.path.join(assets, tgt)):
            if tgt not in used:
                del writes[tgt]
                writes.pop(tgt + ".mcmeta", None)
                skipped.append((tgt, "new texture nothing in 1.12 uses"))

    # 6. Splash texts are just text
    if not modern and "texts/splashes.txt" in files:
        writes["texts/splashes.txt"] = files["texts/splashes.txt"]

    return writes, deletes, skipped


def coverage(assets, writes):
    """Every 1.12 block/item/mob/GUI texture that still has its old picture."""
    left = []
    for sub in ("blocks", "items", "entity", "models/armor", "gui", "particle", "environment", "colormap"):
        root = os.path.join(assets, "textures", sub)
        for dirpath, _, names in os.walk(root):
            for n in names:
                if n.endswith(".png"):
                    rel = os.path.relpath(os.path.join(dirpath, n), assets).replace(os.sep, "/")
                    if rel not in writes:
                        left.append(rel)
    return sorted(left)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("pack", help="resource pack .zip, extracted folder, or a Minecraft client .jar")
    ap.add_argument("--assets", default=DEFAULT_ASSETS, help="client assets/minecraft folder to update")
    ap.add_argument("--dry-run", action="store_true", help="only print what would change")
    ap.add_argument("--zip", help="write a standalone 1.12.2 resource pack zip instead of changing the client")
    ap.add_argument("--report", help="write the full report to this file")
    args = ap.parse_args()

    assets = os.path.abspath(args.assets)
    files, meta = read_pack(args.pack)
    if not files:
        sys.exit("No assets/minecraft/ files found in " + args.pack)
    modern = is_modern(files, meta)
    writes, deletes, skipped = plan(files, modern, assets)

    lines = ["Pack: %s (%s format)" % (args.pack, "modern" if modern else "1.12"),
             "Will write %d files, remove %d stale .mcmeta files, skip %d files." % (
                 len(writes), len(deletes), len(skipped)), "", "SKIPPED (kept the 1.12 texture):"]
    lines += ["  %s  -- %s" % s for s in sorted(skipped)]
    left = coverage(assets, writes)
    lines += ["", "1.12 textures this pack does NOT replace (%d):" % len(left)]
    lines += ["  " + p for p in left]
    report = "\n".join(lines) + "\n"

    if args.report:
        with open(args.report, "w") as f:
            f.write(report)
    print("\n".join(lines[:2]))
    print("Not replaced by this pack: %d textures (they keep their current look)." % len(left))
    if args.report:
        print("Full report: " + args.report)

    if args.dry_run:
        return

    if args.zip:
        with zipfile.ZipFile(args.zip, "w", zipfile.ZIP_DEFLATED) as z:
            z.writestr("pack.mcmeta", json.dumps({"pack": {"pack_format": 3,
                                                            "description": "Backported to 1.12.2"}}, indent=2))
            for rel, data in sorted(writes.items()):
                z.writestr("assets/minecraft/" + rel, data)
        print("Wrote " + args.zip)
        return

    for rel, data in writes.items():
        dest = os.path.join(assets, rel)
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        with open(dest, "wb") as f:
            f.write(data)
    for rel in deletes:
        p = os.path.join(assets, rel)
        if os.path.exists(p) and rel not in writes:
            os.remove(p)
    print("Applied to " + assets)


if __name__ == "__main__":
    main()
