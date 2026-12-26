#!/usr/bin/env python3
"""Aero Client: turn Minecraft 1.20.1's shipwrecks, ocean ruins and buried
treasure data into something the 1.12 game can build (see
net.minecraft.world.gen.structure.AeroOceanStructures).

Input: the 1.20.1 data folder (data/minecraft from the official game, e.g.
misode/mcmeta's 1.20.1-data tag).

Output (in desktopRuntime/resources/assets/minecraft):
  structures/aero_shipwreck/<name>.nbt and structures/aero_ocean_ruin/<name>.nbt:
      every shipwreck and underwater ruin template as a 1.12 structure template
      (1.20 block names and properties changed to their 1.12 / Aero Client
      equivalents; the structure blocks that mark chests and drowned kept as
      data markers);
  loot_tables/chests/{shipwreck_map,shipwreck_supply,shipwreck_treasure,
      underwater_ruin_big,underwater_ruin_small,buried_treasure}.json and
      loot_tables/archaeology/ocean_ruin_{warm,cold}.json in 1.12's format
      (with Aero Client's exploration_map, set_name and set_stew_effect
      functions, like 1.20's).

Usage: python3 convert_ocean_structures.py /path/to/1.20.1/data/minecraft
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import convert_bastions as cb  # noqa: E402  (NBT reading/writing, loot numbers)

ASSETS = cb.ASSETS
C, S, I, L = cb.C, cb.S, cb.I, cb.L

# ---------------------------------------------------------------- blocks

OLD_WOODS = {"oak": ("planks", "log", "oak"), "spruce": ("planks", "log", "spruce"),
             "birch": ("planks", "log", "birch"), "jungle": ("planks", "log", "jungle"),
             "acacia": ("planks", "log2", "acacia"), "dark_oak": ("planks", "log2", "dark_oak")}
FENCE_112 = {"oak": "fence", "spruce": "spruce_fence", "birch": "birch_fence", "jungle": "jungle_fence",
             "acacia": "acacia_fence", "dark_oak": "dark_oak_fence"}
DOOR_112 = {"oak": "wooden_door", "spruce": "spruce_door", "birch": "birch_door", "jungle": "jungle_door",
            "acacia": "acacia_door", "dark_oak": "dark_oak_door"}
SAME = {"cobblestone", "mossy_cobblestone", "gravel", "obsidian", "sea_lantern", "chest", "air",
        "sandstone_stairs", "stone_brick_stairs", "purple_glazed_terracotta", "structure_block"}
STAIRS = {"facing", "half", "shape"}


def convert_state(name, props):
    """A 1.20 block state -> (1.12 name, props); raises KeyError for one we can't make."""
    n = name.replace("minecraft:", "")
    p = dict(props or {})
    p.pop("waterlogged", None)  # (blocks placed in water hold it by themselves, like 1.20's keepLiquids)
    if n in ("cave_air", "void_air", "structure_void"):
        return "minecraft:air", {}
    for wood, (planks, log, variant) in OLD_WOODS.items():
        if n == wood + "_planks":
            return "minecraft:planks", {"variant": variant}
        if n == wood + "_log":
            return "minecraft:" + log, {"variant": variant, "axis": p.get("axis", "y")}
        if n == wood + "_slab":
            t = p.get("type", "bottom")
            if t == "double":
                return "minecraft:double_wooden_slab", {"variant": variant}
            return "minecraft:wooden_slab", {"variant": variant, "half": t}
        if n == wood + "_stairs":
            return "minecraft:" + n, {k: v for k, v in p.items() if k in STAIRS}
        if n == wood + "_fence":
            return "minecraft:" + FENCE_112[wood], {}
        if n == wood + "_door":
            return "minecraft:" + DOOR_112[wood], {k: v for k, v in p.items() if k in ("facing", "half", "hinge", "open")}
        if n == wood + "_trapdoor":
            # (1.12 had only the oak trapdoor; Aero Client adds the others with their 1.20 names)
            return "minecraft:" + ("trapdoor" if wood == "oak" else n), {
                k: v for k, v in p.items() if k in ("facing", "half", "open")}
    if n == "stone_bricks":
        return "minecraft:stonebrick", {"variant": "stonebrick"}
    if n in ("mossy_stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks"):
        return "minecraft:stonebrick", {"variant": n.split("_")[0] + "_stonebrick"}
    if n == "sandstone":
        return "minecraft:sandstone", {"type": "sandstone"}
    if n == "chiseled_sandstone":
        return "minecraft:sandstone", {"type": "chiseled_sandstone"}
    if n == "cut_sandstone":
        return "minecraft:sandstone", {"type": "smooth_sandstone"}
    if n == "sand":
        return "minecraft:sand", {"variant": "sand"}
    if n == "bricks":
        return "minecraft:brick_block", {}
    if n == "magma_block":
        return "minecraft:magma", {}
    if n == "prismarine":
        return "minecraft:prismarine", {"variant": "prismarine"}
    if n == "polished_diorite":
        return "minecraft:stone", {"variant": "smooth_diorite"}
    if n == "polished_granite":
        return "minecraft:stone", {"variant": "smooth_granite"}
    if n == "light_blue_terracotta":
        return "minecraft:stained_hardened_clay", {"color": "light_blue"}
    if n == "chest":
        return "minecraft:chest", {"facing": p.get("facing", "north")}
    if n == "structure_block":
        return "minecraft:structure_block", {"mode": p.get("mode", "data")}
    if n in SAME:
        if n.endswith("_stairs"):
            return "minecraft:" + n, {k: v for k, v in p.items() if k in STAIRS}
        if n == "purple_glazed_terracotta":
            return "minecraft:" + n, {"facing": p["facing"]}
        return "minecraft:" + n, {}
    raise KeyError(n)


def convert_block_nbt(n112, nbt):
    if nbt is None:
        return None
    d = cb.plain(nbt)
    if n112 == "minecraft:chest":
        out = {"id": S("minecraft:chest")}
        if "LootTable" in d:
            out["LootTable"] = S(d["LootTable"])
        return C(out)
    if n112 == "minecraft:structure_block":
        # a data marker: what the structure puts here (a chest's loot, a drowned)
        return C({"id": S("minecraft:structure_block"), "mode": S("DATA"), "metadata": S(d.get("metadata", "")),
                  "posX": I(0), "posY": I(1), "posZ": I(0), "sizeX": I(0), "sizeY": I(0), "sizeZ": I(0),
                  "name": S(""), "author": S(""), "rotation": S("NONE"), "mirror": S("NONE"),
                  "ignoreEntities": ("b", 1), "powered": ("b", 0), "showair": ("b", 0),
                  "showboundingbox": ("b", 1), "integrity": ("f", 1.0), "seed": ("l", 0)})
    return None


def convert_template(src, dest, stats):
    d = cb.load_nbt(src)[1]
    size = cb.plain(d["size"])
    palettes = d["palettes"][1] if "palettes" in d else [d["palette"]]
    palette = palettes[0][1]
    new_palette, new_index = [], {}

    def idx(name, props):
        key = (name, tuple(sorted(props.items())))
        if key not in new_index:
            new_index[key] = len(new_palette)
            new_palette.append(C({"Name": S(name), **({"Properties": C({k: S(v) for k, v in props.items()})} if props else {})}))
        return new_index[key]

    blocks = []
    for b in d["blocks"][1]:
        bd = b[1]
        st = cb.plain(palette[bd["state"][1]])
        name, props = st["Name"], st.get("Properties", {})
        try:
            n112, p112 = convert_state(name, props)
        except KeyError as e:
            stats.setdefault("unknown", set()).add(str(e))
            continue
        out = {"pos": L([I(x) for x in cb.plain(bd["pos"])]), "state": I(idx(n112, p112))}
        bn = convert_block_nbt(n112, bd.get("nbt"))
        if bn is not None:
            out["nbt"] = bn
        blocks.append(C(out))
        stats["blocks"] = stats.get("blocks", 0) + 1
    tag = C({"size": L([I(x) for x in size]), "palette": L(new_palette), "blocks": L(blocks), "entities": L([]),
             "author": S("Mojang (converted by Aero Client)"), "DataVersion": I(1139)})
    cb.save_nbt(dest, tag)
    return size


# ---------------------------------------------------------------- loot

ITEM_MAP = {"lapis_lazuli": ("dye", 4), "cooked_cod": ("cooked_fish", 0), "cooked_salmon": ("cooked_fish", 1),
            "enchanted_golden_apple": ("golden_apple", 1), "pumpkin": ("aero_pumpkin", None),
            "carved_pumpkin": ("pumpkin", None)}


def convert_loot(src):
    with open(src) as f:
        d = json.load(f)
    pools = []
    for p in d["pools"]:
        entries = []
        for e in p["entries"]:
            if e["type"] == "minecraft:empty":
                entries.append({"type": "empty", "weight": e.get("weight", 1)})
                continue
            n = e["name"].replace("minecraft:", "")
            data = None
            if n in ITEM_MAP:
                n, data = ITEM_MAP[n]
            fns = []
            if data is not None:
                fns.append({"function": "set_data", "data": data})
            for fn in e.get("functions", []):
                name = fn["function"].replace("minecraft:", "")
                if name == "set_count":
                    fns.append({"function": "set_count", "count": cb.num(fn["count"])})
                elif name == "enchant_randomly":
                    fns.append({"function": "enchant_randomly"})
                elif name == "exploration_map":
                    fns.append({"function": "exploration_map", "destination": fn.get("destination", "buried_treasure")
                                .replace("minecraft:", "").replace("on_treasure_maps", "buried_treasure"),
                                "decoration": fn.get("decoration", "red_x"), "zoom": fn.get("zoom", 1),
                                "skip_existing_chunks": fn.get("skip_existing_chunks", False)})
                elif name == "set_name":
                    fns.append({"function": "set_name", "name": fn["name"]})
                elif name == "set_stew_effect":
                    fns.append({"function": "set_stew_effect", "effects": [
                        {"type": x["type"].replace("minecraft:", ""), "duration": cb.num(x["duration"])}
                        for x in fn["effects"]]})
                else:
                    raise ValueError(name)
            ent = {"type": "item", "name": "minecraft:" + n, "weight": e.get("weight", 1)}
            if fns:
                ent["functions"] = fns
            entries.append(ent)
        pools.append({"rolls": cb.num(p["rolls"]), "entries": entries})
    return {"pools": pools}


# ---------------------------------------------------------------- main

LOOT = ["chests/shipwreck_map", "chests/shipwreck_supply", "chests/shipwreck_treasure", "chests/underwater_ruin_big",
        "chests/underwater_ruin_small", "chests/buried_treasure", "archaeology/ocean_ruin_warm",
        "archaeology/ocean_ruin_cold"]


def main(data):
    stats = {}
    sizes = {}
    for sub, out in (("shipwreck", "aero_shipwreck"), ("underwater_ruin", "aero_ocean_ruin")):
        folder = os.path.join(data, "structures", sub)
        for fn in sorted(os.listdir(folder)):
            if fn.endswith(".nbt"):
                sizes[sub + "/" + fn[:-4]] = convert_template(os.path.join(folder, fn),
                                                             os.path.join(ASSETS, "structures", out, fn), stats)
    for t in LOOT:
        lt = convert_loot(os.path.join(data, "loot_tables", t + ".json"))
        dest = os.path.join(ASSETS, "loot_tables", t + ".json")
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        with open(dest, "w") as f:
            json.dump(lt, f, indent=2)
            f.write("\n")
    print("Ocean structure templates converted: %d (%d blocks); loot tables: %d" % (len(sizes), stats.get("blocks", 0),
                                                                                    len(LOOT)))
    if stats.get("unknown"):
        print("Unknown blocks: %s" % ", ".join(sorted(stats["unknown"])))
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/home/claude/packs/mcmeta1201/data/minecraft")
