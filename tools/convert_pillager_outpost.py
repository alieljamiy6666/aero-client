#!/usr/bin/env python3
"""Aero Client: turn Minecraft 1.20.1's pillager outpost (and the raid-related
loot) into something the 1.12 game can use (see
net.minecraft.world.gen.structure.MapGenPillagerOutpost and
net.minecraft.entity.ai.EntityAIAeroHeroGift).

Input: the 1.20.1 data folder (data/minecraft, e.g. misode/mcmeta's 1.20.1-data
tag): structures/pillager_outpost, worldgen/template_pool/pillager_outpost,
loot_tables/chests/pillager_outpost.json and
loot_tables/gameplay/hero_of_the_village/*.json.

Output (in desktopRuntime/resources/assets/minecraft):
  structures/aero_pillager_outpost/<piece>.nbt  the outpost's pieces as 1.12
      structure templates (1.20 blocks changed to their 1.12/Aero equivalents,
      jigsaw blocks left out, the ominous wall banners with their patterns,
      the caged iron golem as a 1.12 villager_golem and the allays of the
      third cage as Aero's allays);
  structures/aero_pillager_outpost/jigsaw.nbt  every piece's size and jigsaw
      connectors, and the template pools;
  loot_tables/chests/pillager_outpost.json and
  loot_tables/gameplay/hero_of_the_village/<job>_gift.json in 1.12's format
      (the mason's too: Aero has 1.20's masons).

Usage: python3 convert_pillager_outpost.py /path/to/1.20.1/data/minecraft
"""
import json
import os
import sys

import convert_ocean_structures as co
from convert_bastions import ASSETS, C, I, L, S, load_nbt, plain, save_nbt
from convert_ancient_city import FRONT_TOP, num

OUT = "aero_pillager_outpost"
COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
          "purple", "blue", "brown", "green", "red", "black"]


def convert_state(name, props):
    """A 1.20 block state -> (1.12 name, props); raises KeyError for one we can't make."""
    n = name.replace("minecraft:", "")
    p = dict(props or {})
    p.pop("waterlogged", None)
    if n in ("cobblestone_stairs", "mossy_cobblestone_stairs"):
        return "minecraft:" + ("stone_stairs" if n == "cobblestone_stairs" else n), \
            {k: p[k] for k in ("facing", "half", "shape") if k in p}
    if n == "cobblestone_slab":
        t = p.get("type", "bottom")
        if t == "double":
            return "minecraft:double_stone_slab", {"variant": "cobblestone", "seamless": "false"}
        return "minecraft:stone_slab", {"variant": "cobblestone", "half": t}
    if n == "mossy_cobblestone_slab":
        t = p.get("type", "bottom")
        if t == "double":
            return "minecraft:double_mossy_cobblestone_slab", {"variant": "default"}
        return "minecraft:mossy_cobblestone_slab", {"half": t, "variant": "default"}
    if n in ("cobblestone_wall", "mossy_cobblestone_wall"):
        return "minecraft:cobblestone_wall", {"variant": "mossy_cobblestone" if n.startswith("mossy") else "cobblestone"}
    if n == "dark_oak_fence":
        return "minecraft:dark_oak_fence", {}
    if n == "vine":
        return "minecraft:vine", {k: p.get(k, "false") for k in ("east", "north", "south", "up", "west")}
    if n.endswith("_wool") and n[:-5] in COLORS:
        c = n[:-5]
        return "minecraft:wool", {"color": "silver" if c == "light_gray" else c}
    if n == "torch":
        return "minecraft:torch", {"facing": "up"}
    if n == "wall_torch":
        return "minecraft:torch", {"facing": p.get("facing", "north")}
    if n == "pumpkin":
        # (1.12's only pumpkin has a face: turned away from the middle of the camp)
        return "minecraft:pumpkin", {"facing": "south"}
    if n == "carved_pumpkin":
        return "minecraft:pumpkin", {"facing": p.get("facing", "north")}
    if n == "hay_block":
        return "minecraft:hay_block", {"axis": p.get("axis", "y")}
    if n == "crafting_table":
        return "minecraft:crafting_table", {}
    if n.endswith("_wall_banner"):
        return "minecraft:wall_banner", {"facing": p.get("facing", "north")}
    return co.convert_state(name, props)


def convert_block_nbt(n112, name120, nbt):
    if nbt is None:
        return None
    d = plain(nbt)
    if n112 == "minecraft:chest":
        out = {"id": S("minecraft:chest")}
        if "LootTable" in d:
            out["LootTable"] = S(d["LootTable"])
        return C(out)
    if n112 == "minecraft:wall_banner":
        # 1.20 colours are dye ids (white 0 .. black 15); 1.12 banners use dye damage (black 0 .. white 15)
        base = name120.replace("minecraft:", "").replace("_wall_banner", "")
        pats = [C({"Pattern": S(pt["Pattern"]), "Color": I(15 - int(pt["Color"]))}) for pt in d.get("Patterns", [])]
        return C({"id": S("minecraft:banner"), "Base": I(15 - COLORS.index(base)), "Patterns": L(pats)})
    return None


def convert_entity(e):
    """A template entity -> 1.12 (the caged iron golem and allays; None to leave it out)."""
    nbt = e["nbt"]
    pos, bpos = e["pos"], e["blockPos"]
    rot = nbt.get("Rotation", [0.0, 0.0])
    if nbt.get("id") == "minecraft:iron_golem":
        data = C({"id": S("minecraft:villager_golem"), "Rotation": L([("f", float(r)) for r in rot]),
                  "Health": ("f", 100.0), "PlayerCreated": ("b", 0)})
    elif nbt.get("id") == "minecraft:allay":
        data = C({"id": S("minecraft:allay"), "Rotation": L([("f", float(r)) for r in rot]), "Health": ("f", float(nbt.get("Health", 20.0))),
                  "PersistenceRequired": ("b", 1)})
    else:
        return None
    return C({"pos": L([("d", float(x)) for x in pos]), "blockPos": L([I(x) for x in bpos]), "nbt": data})


def convert_piece(src, rel, stats):
    d = load_nbt(src)[1]
    size = plain(d["size"])
    palette = d["palette"][1]
    new_palette, new_index = [], {}
    jigsaws = []

    def idx(name, props):
        key = (name, tuple(sorted(props.items())))
        if key not in new_index:
            new_index[key] = len(new_palette)
            new_palette.append(C({"Name": S(name), **({"Properties": C({k: S(v) for k, v in props.items()})} if props else {})}))
        return new_index[key]

    blocks = []
    for b in d["blocks"][1]:
        bd = b[1]
        st = plain(palette[bd["state"][1]])
        pos = plain(bd["pos"])
        name, props = st["Name"], st.get("Properties", {})
        nbt = bd.get("nbt")
        if name == "minecraft:jigsaw":
            j = plain(nbt)
            ori = props["orientation"]
            assert ori in FRONT_TOP, ori
            front, top = ori.split("_")
            jigsaws.append({"pos": pos, "front": front, "top": top, "name": j.get("name", "minecraft:empty"),
                            "target": j.get("target", "minecraft:empty"), "pool": j.get("pool", "minecraft:empty"),
                            "joint": j.get("joint", "")})
            continue  # (1.20's legacy elements leave out air: the jigsaw's final state is air)
        if name == "minecraft:air":
            continue  # (likewise: these pieces never place air)
        try:
            n112, p112 = convert_state(name, props)
        except KeyError as e:
            stats.setdefault("unknown", set()).add(str(e))
            continue
        out = {"pos": L([I(x) for x in pos]), "state": I(idx(n112, p112))}
        bn = convert_block_nbt(n112, name, nbt)
        if bn is not None:
            out["nbt"] = bn
        blocks.append(C(out))
        stats["blocks"] = stats.get("blocks", 0) + 1
    ents = []
    for e in d.get("entities", ("list", []))[1]:
        ce = convert_entity(plain(e))
        if ce is not None:
            ents.append(ce)
    tag = C({"size": L([I(x) for x in size]), "palette": L(new_palette), "blocks": L(blocks), "entities": L(ents),
             "author": S("Mojang (converted by Aero Client)"), "DataVersion": I(1139)})
    save_nbt(os.path.join(ASSETS, "structures", OUT, rel + ".nbt"), tag)
    return {"size": size, "jigsaws": jigsaws, "entities": len(ents)}


# ---------------------------------------------------------------- loot

ITEM_MAP = {"lapis_lazuli": ("dye", 4), "cod": ("fish", 0), "salmon": ("fish", 1), "map": ("map", None),
            "experience_bottle": ("experience_bottle", None), "dark_oak_log": ("log2", 1)}
for i, c in enumerate(COLORS):
    ITEM_MAP[c + "_wool"] = ("wool", i)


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
            w = e.get("weight", 1)
            data = None
            if n in ITEM_MAP:
                n, data = ITEM_MAP[n]
            fns = []
            if data is not None:
                fns.append({"function": "set_data", "data": data})
            for fn in e.get("functions", []):
                name = fn["function"].replace("minecraft:", "")
                if name == "set_count":
                    fns.append({"function": "set_count", "count": num(fn["count"])})
                elif name == "enchant_randomly":
                    fns.append({"function": "enchant_randomly"})
                elif name == "set_potion":
                    fns.append({"function": "set_nbt", "tag": "{Potion:\"%s\"}" % fn["id"]})
                elif name == "set_instrument":
                    pass  # (handled below)
                else:
                    raise ValueError(name)
            if n == "goat_horn":
                # 1.20 picks one of the four regular horns (Ponder, Sing, Seek, Feel)
                for inst in ("ponder", "sing", "seek", "feel"):
                    entries.append({"type": "item", "name": "minecraft:goat_horn", "weight": w,
                                    "functions": fns + [{"function": "set_nbt",
                                                         "tag": "{instrument:\"minecraft:%s_goat_horn\"}" % inst}]})
                continue
            ent = {"type": "item", "name": "minecraft:" + n, "weight": w}
            if fns:
                ent["functions"] = fns
            entries.append(ent)
        pools.append({"rolls": num(p["rolls"]), "entries": entries})
    return {"pools": pools}


def write_json(rel, js):
    dest = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    with open(dest, "w") as f:
        json.dump(js, f, indent=2)
        f.write("\n")


# ---------------------------------------------------------------- main


def element(el):
    t = el["element_type"]
    if t == "minecraft:empty_pool_element":
        return "empty", ""
    if t == "minecraft:list_pool_element":
        return "list", ",".join(e["location"].replace("minecraft:", "") for e in el["elements"])
    assert t in ("minecraft:legacy_single_pool_element", "minecraft:single_pool_element"), t
    return "single", el["location"].replace("minecraft:", "")


def main(data):
    stats = {}
    pieces = []
    sdir = os.path.join(data, "structures", "pillager_outpost")
    for f in sorted(os.listdir(sdir)):
        if not f.endswith(".nbt"):
            continue
        rel = f[:-4]
        info = convert_piece(os.path.join(sdir, f), rel, stats)
        pieces.append(("pillager_outpost/" + rel, info))
        print("  %-30s size %-14s jigsaws %d entities %d" % (rel, info["size"], len(info["jigsaws"]), info["entities"]))
    pools = []
    pdir = os.path.join(data, "worldgen", "template_pool", "pillager_outpost")
    for f in sorted(os.listdir(pdir)):
        with open(os.path.join(pdir, f)) as fh:
            pj = json.load(fh)
        els = []
        for e in pj["elements"]:
            kind, tmpl = element(e["element"])
            proj = e["element"].get("projection", "rigid")
            els.append(C({"kind": S(kind), "template": S(tmpl), "weight": I(e["weight"]), "projection": S(proj)}))
        pools.append(C({"name": S("minecraft:pillager_outpost/" + f[:-5]), "fallback": S(pj.get("fallback", "minecraft:empty")),
                        "elements": L(els)}))
    templates = []
    for name, info in pieces:
        js = [C({"pos": L([I(x) for x in j["pos"]]), "front": S(j["front"]), "top": S(j["top"]), "name": S(j["name"]),
                 "target": S(j["target"]), "pool": S(j["pool"]), "joint": S(j["joint"])}) for j in info["jigsaws"]]
        templates.append(C({"name": S(name), "size": L([I(x) for x in info["size"]]), "jigsaws": L(js)}))
    save_nbt(os.path.join(ASSETS, "structures", OUT, "jigsaw.nbt"),
             C({"templates": L(templates), "pools": L(pools)}))
    write_json("loot_tables/chests/pillager_outpost.json",
               convert_loot(os.path.join(data, "loot_tables", "chests", "pillager_outpost.json")))
    gdir = os.path.join(data, "loot_tables", "gameplay", "hero_of_the_village")
    if not os.path.isdir(gdir):  # (misode's sparse checkout may not have it)
        gdir = "/home/claude/packs/data1201/data/minecraft/loot_tables/gameplay/hero_of_the_village"
    n = 0
    for f in sorted(os.listdir(gdir)):
        write_json("loot_tables/gameplay/hero_of_the_village/" + f, convert_loot(os.path.join(gdir, f)))
        n += 1
    print("blocks: %d, unknown: %s, gift tables: %d" % (stats.get("blocks", 0), sorted(stats.get("unknown", [])), n))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/home/claude/misode/mcmeta/data/minecraft")
