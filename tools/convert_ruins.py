#!/usr/bin/env python3
"""Aero Client: Minecraft 1.20.1's ruined portals and trail ruins, made into
something the 1.12 game can build (see MapGenRuinedPortal and
MapGenTrailRuins in net.minecraft.world.gen.structure).

Input: the 1.20.1 data folders (misode/mcmeta's 1.20.1-data: structures and
template pools; the official data pack: processor lists).

Output (in desktopRuntime/resources/assets/minecraft):
  structures/aero_ruined_portal/<name>.nbt: the 13 portals (10 small, 3
      giant), in 1.12 blocks (their air kept: the "air pocket" setups place it);
  structures/aero_trail_ruins/<rel>.nbt: the 84 trail ruins pieces, and
      jigsaw.nbt: their sizes, jigsaw blocks and pools (the same layout as
      aero_village/jigsaw.nbt);
  loot_tables/chests/ruined_portal.json and
      loot_tables/archaeology/trail_ruins_{common,rare}.json in 1.12's format.

Usage: python3 convert_ruins.py [mcmeta data/minecraft] [data pack data/minecraft]
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import convert_villages as cv  # noqa: E402  (1.12 block states, NBT, loot)
import convert_ocean_structures as co  # noqa: E402  (loot functions)

C, S, I, L = cv.C, cv.S, cv.I, cv.L
ASSETS = cv.ASSETS


def extra_state(n, p):
    """1.20 blocks these ruins use that the village converter doesn't know."""
    slab_variants = {"stone_brick_slab": "stone_brick", "brick_slab": "brick"}
    if n in slab_variants:
        return cv.slab("minecraft:stone_slab", p, slab_variants[n], "minecraft:double_stone_slab")
    if n == "stone_slab":  # (1.14's plain stone slab: Aero's aero_stone_slab)
        return cv.slab("minecraft:aero_stone_slab", p, "default")
    if n in ("chiseled_stone_bricks", "cracked_stone_bricks", "mossy_stone_bricks"):
        return "minecraft:stonebrick", {"variant": n.split("_")[0] + "_stonebrick"}
    if n == "magma_block":
        return "minecraft:magma", {}
    if n == "lava":
        return "minecraft:lava", {"level": p.get("level", "0")}
    if n == "light_gray_glazed_terracotta":
        return "minecraft:silver_glazed_terracotta", {"facing": p.get("facing", "north")}
    if n == "coarse_dirt":
        return "minecraft:dirt", {"variant": "coarse_dirt", "snowy": "false"}
    if n in ("anvil", "chipped_anvil", "damaged_anvil"):
        return "minecraft:anvil", {"facing": p.get("facing", "north"),
                                   "damage": {"anvil": "0", "chipped_anvil": "1", "damaged_anvil": "2"}[n]}
    if n.endswith("_stained_glass") and n[:-14] in cv.COLORS:
        return "minecraft:stained_glass", {"color": cv.col(n[:-14])}
    if n == "stone":
        return "minecraft:stone", {"variant": "stone"}
    return None


def convert_state(name, props):
    n = name.replace("minecraft:", "")
    p = dict(props or {})
    out = extra_state(n, p)
    if out is None:
        return cv.convert_state(name, props)
    n112, p112 = out
    if p.get("waterlogged") == "true":
        p112 = dict(p112)
        p112["waterlogged"] = "true"
    return n112, cv.valid(n112, p112)


def convert_template(src, dest, stats, keep_air):
    d = cv.load_nbt(src)[1]
    size = cv.plain(d["size"])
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
        st = cv.plain(palette[bd["state"][1]])
        pos = cv.plain(bd["pos"])
        name, props = st["Name"], st.get("Properties", {})
        nbt = cv.plain(bd["nbt"]) if "nbt" in bd else {}
        if name == "minecraft:jigsaw":
            ori = props["orientation"]
            front, top = ori.split("_")
            jigsaws.append({"pos": pos, "front": front, "top": top, "name": nbt.get("name", "minecraft:empty"),
                            "target": nbt.get("target", "minecraft:empty"), "pool": nbt.get("pool", "minecraft:empty"),
                            "joint": nbt.get("joint", "")})
            fs = nbt.get("final_state", "minecraft:air")
            name, props = cv.parse_state(fs[:-1] if fs.endswith("]]") else fs)
            nbt = {}
        if name == "minecraft:structure_void":
            continue
        if name in ("minecraft:air", "minecraft:cave_air") and not keep_air:
            continue
        try:
            n112, p112 = convert_state(name, props)
        except KeyError as e:
            stats.setdefault("unknown", set()).add(str(e))
            continue
        out = {"pos": L([I(x) for x in pos]), "state": I(idx(n112, p112))}
        bn = cv.convert_block_nbt(n112, name, nbt)
        if bn is not None:
            out["nbt"] = bn
        blocks.append(C(out))
        stats["blocks"] = stats.get("blocks", 0) + 1
    tag = C({"size": L([I(x) for x in size]), "palette": L(new_palette), "blocks": L(blocks), "entities": L([]),
             "author": S("Mojang (converted by Aero Client)"), "DataVersion": I(1139)})
    cv.save_nbt(dest, tag)
    return {"size": size, "jigsaws": jigsaws}


# 1.20 item names the loot tables use that 1.12 calls something else
ITEM_MAP = dict(co.ITEM_MAP)
ITEM_MAP.update(cv.ITEM_MAP)
ITEM_MAP.update({"light_blue_dye": ("dye", 12), "orange_dye": ("dye", 14), "yellow_dye": ("dye", 11),
                 "dead_bush": ("deadbush", 0), "glistering_melon_slice": ("speckled_melon", 0),
                 "light_weighted_pressure_plate": ("light_weighted_pressure_plate", 0)})
for i, c in enumerate(cv.COLORS):
    ITEM_MAP.setdefault(c + "_stained_glass_pane", ("stained_glass_pane", i))


def convert_loot(src, stats):
    co.ITEM_MAP.clear()
    co.ITEM_MAP.update(ITEM_MAP)
    js = co.convert_loot(src)
    for p in js["pools"]:
        kept = []
        for e in p["entries"]:
            if e["type"] == "item" and e["name"].replace("minecraft:", "") not in cv.ITEMS:
                stats.setdefault("loot items left out", set()).add(e["name"])
                continue
            kept.append(e)
        p["entries"] = kept
    return js


def main(data, pack):
    stats = {}
    # ruined portals
    sdir = os.path.join(data, "structures", "ruined_portal")
    n = 0
    for f in sorted(os.listdir(sdir)):
        if f.endswith(".nbt"):
            convert_template(os.path.join(sdir, f), os.path.join(ASSETS, "structures", "aero_ruined_portal", f), stats, True)
            n += 1
    # trail ruins: pieces, then their pools
    pieces = []
    sdir = os.path.join(data, "structures", "trail_ruins")
    for root, _, files in os.walk(sdir):
        for f in sorted(files):
            if f.endswith(".nbt"):
                rel = os.path.relpath(os.path.join(root, f), sdir)[:-4]
                info = convert_template(os.path.join(root, f), os.path.join(ASSETS, "structures", "aero_trail_ruins", rel + ".nbt"),
                                        stats, True)
                pieces.append(("trail_ruins/" + rel, info))
    pieces.sort()
    pools = []
    pdir = os.path.join(data, "worldgen", "template_pool", "trail_ruins")
    for root, _, files in os.walk(pdir):
        for f in sorted(files):
            with open(os.path.join(root, f)) as fh:
                pj = json.load(fh)
            name = "minecraft:trail_ruins/" + os.path.relpath(os.path.join(root, f), pdir)[:-5]
            els = []
            for e in pj["elements"]:
                kind, tmpl, proj, pr = cv.element(e["element"])
                els.append(C({"kind": S(kind), "template": S(tmpl), "weight": I(e["weight"]), "projection": S(proj),
                              "processors": S(pr)}))
            pools.append(C({"name": S(name), "fallback": S(pj.get("fallback", "minecraft:empty")), "elements": L(els)}))
    templates = []
    for name, info in pieces:
        js = [C({"pos": L([I(x) for x in j["pos"]]), "front": S(j["front"]), "top": S(j["top"]), "name": S(j["name"]),
                 "target": S(j["target"]), "pool": S(j["pool"]), "joint": S(j["joint"])}) for j in info["jigsaws"]]
        templates.append(C({"name": S(name), "size": L([I(x) for x in info["size"]]), "jigsaws": L(js)}))
    cv.save_nbt(os.path.join(ASSETS, "structures", "aero_trail_ruins", "jigsaw.nbt"),
                C({"templates": L(templates), "pools": L(pools), "processors": L([])}))
    for rel in ("chests/ruined_portal", "archaeology/trail_ruins_common", "archaeology/trail_ruins_rare"):
        cv.write_json("loot_tables/" + rel + ".json", convert_loot(os.path.join(data, "loot_tables", rel + ".json"), stats))
    print("ruined portals: %d; trail ruins pieces: %d, pools: %d" % (n, len(pieces), len(pools)))
    print("blocks: %d, unknown: %s" % (stats.get("blocks", 0), sorted(stats.get("unknown", []))))
    print("loot items left out: %s" % sorted(stats.get("loot items left out", [])))
    print("property values Aero's blocks don't have: %s" % sorted(cv.BAD_VALUES))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/home/claude/misode/mcmeta/data/minecraft",
         sys.argv[2] if len(sys.argv) > 2 else "/home/claude/packs/data1201/data/minecraft")
