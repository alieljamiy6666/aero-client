#!/usr/bin/env python3
"""Aero Client (Minecraft 1.20 batch 17): what commands need to read 1.20 names.

Writes desktopRuntime/resources/assets/minecraft/aero/command_names.json:
  props:       1.20 block -> its own 1.20 properties (a block predicate leaves those free)
  block_tags:  1.20 block tag -> 1.20 block names (nested tags resolved)
  item_tags:   1.20 item tag -> 1.20 item names
  entity_tags: 1.20 entity type tag -> 1.20 entity names
  biome_tags:  1.20 biome tag -> 1.20 biome names (batch 18)
  items:       1.20 item name -> [1.12 item, metadata, NBT or ""] for items 1.13 renamed or split
               (block items come from flattening.json; names this client already has are left out)

    python3 make_command_names.py <1.20.1 assets/minecraft> <1.20.1 data/minecraft>
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ITEMS112 = set(json.load(open(os.path.join(HERE, "data", "aero_items.json"))))
COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue",
          "brown", "green", "red", "black"]
# 1.12's dye metadata by 1.20 dye name (15 - color index)
DYES = {"ink_sac": 0, "red_dye": 1, "green_dye": 2, "cocoa_beans": 3, "lapis_lazuli": 4, "purple_dye": 5, "cyan_dye": 6,
        "light_gray_dye": 7, "gray_dye": 8, "pink_dye": 9, "lime_dye": 10, "yellow_dye": 11, "light_blue_dye": 12,
        "magenta_dye": 13, "orange_dye": 14, "bone_meal": 15}
RENAMED = {"charcoal": ["coal", 1], "enchanted_golden_apple": ["golden_apple", 1], "cod": ["fish", 0], "salmon": ["fish", 1],
           "tropical_fish": ["fish", 2], "pufferfish": ["fish", 3], "cooked_cod": ["cooked_fish", 0],
           "cooked_salmon": ["cooked_fish", 1], "oak_boat": ["boat", 0], "glistering_melon_slice": ["speckled_melon", 0],
           "melon_slice": ["melon", 0], "sugar_cane": ["reeds", 0], "firework_rocket": ["fireworks", 0],
           "firework_star": ["firework_charge", 0], "nether_brick": ["netherbrick", 0],
           "popped_chorus_fruit": ["chorus_fruit_popped", 0], "oak_door": ["wooden_door", 0], "oak_sign": ["sign", 0],
           "skeleton_skull": ["skull", 0], "wither_skeleton_skull": ["skull", 1], "zombie_head": ["skull", 2],
           "player_head": ["skull", 3], "creeper_head": ["skull", 4], "dragon_head": ["skull", 5], "piglin_head": ["skull", 6],
           "totem_of_undying": ["totem_of_undying", 0], "experience_bottle": ["experience_bottle", 0]}
DISCS = ["13", "cat", "blocks", "chirp", "far", "mall", "mellohi", "stal", "strad", "ward", "11", "wait"]
# 1.20 mob -> 1.12 id (EntityList.aeroModernName)
MOBS112 = {"zombified_piglin": "zombie_pigman", "iron_golem": "villager_golem", "snow_golem": "snowman",
           "evoker": "evocation_illager", "vindicator": "vindication_illager", "illusioner": "illusion_illager"}


def tags(data120, kind):
    base = os.path.join(data120, "tags", kind)
    raw = {}
    for root, _, files in os.walk(base):
        for f in files:
            if f.endswith(".json"):
                rel = os.path.relpath(os.path.join(root, f), base)[:-5].replace(os.sep, "/")
                raw[rel] = json.load(open(os.path.join(root, f))).get("values", [])

    def resolve(name, seen):
        out = []
        for v in raw.get(name, []):
            if isinstance(v, dict):
                v = v.get("id", "")
            v = v.replace("minecraft:", "")
            if v.startswith("#"):
                if v[1:] not in seen:
                    out += resolve(v[1:], seen | {v[1:]})
            else:
                out.append(v)
        return sorted(set(out))

    return {k: resolve(k, {k}) for k in raw}


def main(assets120, data120):
    props = {}
    for f in sorted(os.listdir(os.path.join(assets120, "blockstates"))):
        if not f.endswith(".json"):
            continue
        j = json.load(open(os.path.join(assets120, "blockstates", f)))
        names = set()
        for key in j.get("variants", {}):
            for kv in key.split(","):
                if "=" in kv:
                    names.add(kv.split("=")[0])
        for part in j.get("multipart", []):
            when = part.get("when", {})
            for cond in when.get("OR", [when]) if "OR" in when else [when]:
                for k in cond:
                    names.add(k)
        if names:
            props[f[:-5]] = sorted(names)
    items = {}
    for n, v in RENAMED.items():
        if v[0] != n:
            items[n] = [v[0], v[1], ""]  # (the 1.20 meaning, even where 1.12 has the name for something else)
    for n, meta in DYES.items():
        if n not in ITEMS112:
            items[n] = ["dye", meta, ""]
    for i, c in enumerate(COLORS):
        if c + "_bed" not in ITEMS112:
            items[c + "_bed"] = ["bed", i, ""]
        if c + "_banner" not in ITEMS112:
            items[c + "_banner"] = ["banner", 15 - i, ""]
    for d in DISCS:
        items["music_disc_" + d] = ["record_" + d, 0, ""]
    for f in sorted(os.listdir(os.path.join(assets120, "models", "item"))):
        if f.endswith("_spawn_egg.json"):
            mob = f[:-len("_spawn_egg.json")]
            if mob + "_spawn_egg" not in ITEMS112:
                items[mob + "_spawn_egg"] = ["spawn_egg", 0, '{EntityTag:{id:"minecraft:%s"}}' % MOBS112.get(mob, mob)]
    out = {"props": props, "block_tags": tags(data120, "blocks"), "item_tags": tags(data120, "items"),
           "entity_tags": tags(data120, "entity_types"), "biome_tags": tags(data120, os.path.join("worldgen", "biome")),
           "items": items}
    path = os.path.join(HERE, "..", "desktopRuntime", "resources", "assets", "minecraft", "aero", "command_names.json")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as fp:
        json.dump(out, fp, sort_keys=True, separators=(",", ":"))
    print("command names: %d blocks with properties, %d block tags, %d item tags, %d entity tags, %d biome tags, "
          "%d renamed items" % (len(props), len(out["block_tags"]), len(out["item_tags"]), len(out["entity_tags"]),
                                len(out["biome_tags"]), len(items)))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/home/claude/packs/mc_1201/assets/minecraft",
         sys.argv[2] if len(sys.argv) > 2 else "/home/claude/misode/mcmeta/data/minecraft")
