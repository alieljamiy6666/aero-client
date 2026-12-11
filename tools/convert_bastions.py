#!/usr/bin/env python3
"""Aero Client: turn Minecraft 1.20.1's bastion remnant data into something the
1.12 game can build (see net.minecraft.world.gen.structure.MapGenBastion).

Input: the 1.20.1 data folder (data/minecraft from the official game, e.g.
misode/mcmeta's 1.20.1-data tag).

Output (in desktopRuntime/resources/assets/minecraft):
  structures/aero_bastion/<piece>.nbt  every bastion piece as a 1.12 structure
      template: 1.20 block names/properties changed to their 1.12 (Aero)
      equivalents, jigsaw blocks replaced by what they turn into, mobs left out
      (the game spawns them itself), chests pointing at 1.12 loot tables;
  structures/aero_bastion/jigsaw.nbt  the template pools, the processors (random
      block decay) and every piece's size and jigsaw connectors, for the jigsaw
      assembler in MapGenBastion;
  loot_tables/chests/bastion_*.json  1.20's bastion chest loot in 1.12's format.

Usage: python3 convert_bastions.py /path/to/1.20.1/data/minecraft
"""
import gzip
import io
import json
import os
import re
import struct
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "desktopRuntime", "resources", "assets", "minecraft")

# ---------------------------------------------------------------- NBT


def _read(f, t):
    if t == 1:
        return ("b", struct.unpack(">b", f.read(1))[0])
    if t == 2:
        return ("s", struct.unpack(">h", f.read(2))[0])
    if t == 3:
        return ("i", struct.unpack(">i", f.read(4))[0])
    if t == 4:
        return ("l", struct.unpack(">q", f.read(8))[0])
    if t == 5:
        return ("f", struct.unpack(">f", f.read(4))[0])
    if t == 6:
        return ("d", struct.unpack(">d", f.read(8))[0])
    if t == 7:
        n = struct.unpack(">i", f.read(4))[0]
        return ("ba", f.read(n))
    if t == 8:
        n = struct.unpack(">H", f.read(2))[0]
        return ("str", f.read(n).decode("utf-8"))
    if t == 9:
        et = f.read(1)[0]
        n = struct.unpack(">i", f.read(4))[0]
        return ("list", [_read(f, et) for _ in range(n)])
    if t == 10:
        d = {}
        while True:
            tt = f.read(1)[0]
            if tt == 0:
                return ("c", d)
            n = struct.unpack(">H", f.read(2))[0]
            key = f.read(n).decode("utf-8")  # (read before the value: Python evaluates the right side first)
            d[key] = _read(f, tt)
    if t == 11:
        n = struct.unpack(">i", f.read(4))[0]
        return ("ia", list(struct.unpack(">%di" % n, f.read(4 * n))))
    if t == 12:
        n = struct.unpack(">i", f.read(4))[0]
        return ("la", list(struct.unpack(">%dq" % n, f.read(8 * n))))
    raise ValueError(t)


def load_nbt(path):
    f = io.BytesIO(gzip.open(path).read())
    t = f.read(1)[0]
    n = struct.unpack(">H", f.read(2))[0]
    f.read(n)
    return _read(f, t)


TYPE_ID = {"b": 1, "s": 2, "i": 3, "l": 4, "f": 5, "d": 6, "ba": 7, "str": 8, "list": 9, "c": 10, "ia": 11, "la": 12}


def _write(out, tag):
    k, v = tag
    if k == "b":
        out.write(struct.pack(">b", v))
    elif k == "s":
        out.write(struct.pack(">h", v))
    elif k == "i":
        out.write(struct.pack(">i", v))
    elif k == "l":
        out.write(struct.pack(">q", v))
    elif k == "f":
        out.write(struct.pack(">f", v))
    elif k == "d":
        out.write(struct.pack(">d", v))
    elif k == "ba":
        out.write(struct.pack(">i", len(v)) + v)
    elif k == "str":
        b = v.encode("utf-8")
        out.write(struct.pack(">H", len(b)) + b)
    elif k == "list":
        et = TYPE_ID[v[0][0]] if v else 0
        out.write(bytes([et]) + struct.pack(">i", len(v)))
        for e in v:
            _write(out, e)
    elif k == "c":
        for name, e in v.items():
            b = name.encode("utf-8")
            out.write(bytes([TYPE_ID[e[0]]]) + struct.pack(">H", len(b)) + b)
            _write(out, e)
        out.write(b"\0")
    elif k == "ia":
        out.write(struct.pack(">i", len(v)) + struct.pack(">%di" % len(v), *v))
    elif k == "la":
        out.write(struct.pack(">i", len(v)) + struct.pack(">%dq" % len(v), *v))


def save_nbt(path, tag):
    out = io.BytesIO()
    out.write(b"\x0a\x00\x00")
    _write(out, tag)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with gzip.GzipFile(path, "wb", mtime=0) as g:
        g.write(out.getvalue())


def S(v):
    return ("str", v)


def I(v):
    return ("i", v)


def C(d):
    return ("c", d)


def L(v):
    return ("list", v)


def plain(tag):
    """NBT tag -> plain python (for reading)."""
    k, v = tag
    if k == "c":
        return {a: plain(b) for a, b in v.items()}
    if k == "list":
        return [plain(e) for e in v]
    return v


# ---------------------------------------------------------------- blocks

SAME = {"polished_blackstone_bricks", "blackstone", "cracked_polished_blackstone_bricks", "chiseled_polished_blackstone",
        "gilded_blackstone", "polished_blackstone", "gold_block", "netherrack", "soul_sand", "glowstone", "basalt",
        "polished_basalt", "polished_blackstone_brick_stairs", "blackstone_stairs", "polished_blackstone_stairs",
        "blackstone_wall", "polished_blackstone_wall", "polished_blackstone_brick_wall", "lantern", "chain", "lava",
        "fire", "nether_wart", "chest", "air", "iron_block", "obsidian", "bone_block"}
KEEP_PROPS = {"facing", "half", "shape", "axis", "hanging", "level", "age", "up", "north", "east", "south", "west"}


def parse_state(s):
    """'minecraft:x[a=b,c=d]' -> (name, {props})"""
    m = re.match(r"^([a-z0-9_:]+)(?:\[(.*)\])?$", s)
    name = m.group(1)
    props = dict(p.split("=") for p in m.group(2).split(",")) if m.group(2) else {}
    return name, props


def convert_state(name, props):
    """A 1.20 block state -> (1.12 name, props) or raises."""
    n = name.replace("minecraft:", "")
    props = dict(props or {})
    if n in ("cave_air", "void_air", "structure_void"):
        n = "air"
    if n.endswith("_slab"):
        t = props.get("type", "bottom")
        if n == "smooth_quartz_slab":
            return ("minecraft:double_stone_slab" if t == "double" else "minecraft:stone_slab",
                    {"variant": "quartz", **({} if t == "double" else {"half": t})})
        if t == "double":
            return "minecraft:double_" + n, {"variant": "default"}
        return "minecraft:" + n, {"half": t, "variant": "default"}
    if n == "smooth_quartz" or n == "quartz_block":
        return "minecraft:quartz_block", {"variant": "default"}
    if n == "magma_block":
        return "minecraft:magma", {}
    if n == "spawner":
        return "minecraft:mob_spawner", {}
    if n not in SAME:
        raise KeyError(n)
    return "minecraft:" + n, {k: v for k, v in props.items() if k in KEEP_PROPS}


def convert_block_nbt(n112, nbt):
    """Block entity data for 1.12."""
    if nbt is None:
        return None
    d = plain(nbt)
    if n112 == "minecraft:chest":
        out = {"id": S("minecraft:chest")}
        if "LootTable" in d:
            out["LootTable"] = S(d["LootTable"])
        return C(out)
    if n112 == "minecraft:mob_spawner":
        ent = d.get("SpawnData", {}).get("entity", {}).get("id", "minecraft:magma_cube")
        return C({"id": S("minecraft:mob_spawner"), "SpawnData": C({"id": S(ent)}), "Delay": ("s", 20),
                  "MinSpawnDelay": ("s", 200), "MaxSpawnDelay": ("s", 800), "SpawnCount": ("s", 4),
                  "MaxNearbyEntities": ("s", 6), "RequiredPlayerRange": ("s", 16), "SpawnRange": ("s", 4)})
    return None


# ---------------------------------------------------------------- pieces

FRONT_TOP = {"down_east", "down_north", "down_south", "down_west", "up_east", "up_north", "up_south", "up_west",
             "west_up", "east_up", "north_up", "south_up"}


def convert_piece(src, rel, stats):
    root = load_nbt(src)
    d = root[1]
    size = plain(d["size"])
    palettes = d["palettes"][1] if "palettes" in d else [d["palette"]]
    palette = palettes[0][1]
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
            name, props = parse_state(j.get("final_state", "minecraft:air"))
            nbt = None
        try:
            n112, p112 = convert_state(name, props)
        except KeyError as e:
            stats.setdefault("unknown", set()).add(str(e))
            n112, p112 = "minecraft:air", {}
        if n112 == "minecraft:air":
            stats["air"] = stats.get("air", 0) + 1
        out = {"pos": L([I(x) for x in pos]), "state": I(idx(n112, p112))}
        bn = convert_block_nbt(n112, nbt)
        if bn is not None:
            out["nbt"] = bn
        blocks.append(C(out))
    ents = [(plain(e[1]["nbt"]), plain(e[1]["pos"])) for e in d.get("entities", ("list", []))[1]]
    mobs = []
    for nbt_, pos_ in ents:
        hand = (nbt_.get("HandItems") or [{}])[0].get("id", "")
        mobs.append({"id": nbt_.get("id"), "hand": hand, "pos": pos_})
    tag = C({"size": L([I(x) for x in size]), "palette": L(new_palette), "blocks": L(blocks), "entities": L([]),
             "author": S("Mojang (converted by Aero Client)"), "DataVersion": I(1139)})
    save_nbt(os.path.join(ASSETS, "structures", "aero_bastion", rel + ".nbt"), tag)
    return {"size": size, "jigsaws": jigsaws, "mobs": mobs}


# ---------------------------------------------------------------- loot

ITEM_MAP = {"crossbow": "bow", "crying_obsidian": "obsidian", "enchanted_golden_apple": ("golden_apple", 1)}
ENCHANT_MAP = {"minecraft:soul_speed": "minecraft:depth_strider", "minecraft:quick_charge": "minecraft:power"}
ITEM_DROP = {"lodestone", "music_disc_pigstep", "piglin_banner_pattern", "crimson_fungus", "crimson_nylium",
             "crimson_roots"}


def num(v):
    if isinstance(v, dict):
        t = v.get("type", "minecraft:uniform")
        if t.endswith("uniform"):
            return {"min": v["min"], "max": v["max"]}
        if t.endswith("constant"):
            return v["value"]
        raise ValueError(v)
    return v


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
            if n in ITEM_DROP:
                entries.append({"type": "empty", "weight": e.get("weight", 1)})
                continue
            data = None
            if n in ITEM_MAP:
                m = ITEM_MAP[n]
                n, data = (m if isinstance(m, tuple) else (m, None))
            fns = []
            if data is not None:
                fns.append({"function": "set_data", "data": data})
            for fn in e.get("functions", []):
                name = fn["function"].replace("minecraft:", "")
                if name == "set_count":
                    fns.append({"function": "set_count", "count": num(fn["count"])})
                elif name == "set_damage":
                    fns.append({"function": "set_damage", "damage": num(fn["damage"])})
                elif name == "enchant_randomly":
                    out = {"function": "enchant_randomly"}
                    if "enchantments" in fn:
                        # 1.12 has no Soul Speed: boots get Depth Strider instead (as piglin bartering does)
                        out["enchantments"] = [ENCHANT_MAP.get(x, x) for x in fn["enchantments"]]
                    fns.append(out)
                elif name == "enchant_with_levels":
                    fns.append({"function": "enchant_with_levels", "levels": num(fn["levels"]),
                                "treasure": fn.get("treasure", False)})
                else:
                    raise ValueError(name)
            ent = {"type": "item", "name": "minecraft:" + n, "weight": e.get("weight", 1)}
            if fns:
                ent["functions"] = fns
            entries.append(ent)
        pools.append({"rolls": num(p["rolls"]), "entries": entries})
    return {"pools": pools}


# ---------------------------------------------------------------- main


def main(data):
    structs = os.path.join(data, "structures", "bastion")
    pools_dir = os.path.join(data, "worldgen", "template_pool")
    procs_dir = os.path.join(data, "worldgen", "processor_list")
    stats = {}
    pieces = {}
    for dirpath, _, files in os.walk(structs):
        for fn in files:
            if fn.endswith(".nbt"):
                rel = os.path.relpath(os.path.join(dirpath, fn), structs)[:-4].replace(os.sep, "/")
                pieces["bastion/" + rel] = convert_piece(os.path.join(dirpath, fn), rel, stats)
    # pools reachable from the start pool
    pools, processors = {}, {}
    todo = ["minecraft:bastion/starts"]
    while todo:
        name = todo.pop()
        if name in pools or name == "minecraft:empty":
            continue
        with open(os.path.join(pools_dir, name.replace("minecraft:", "") + ".json")) as f:
            pj = json.load(f)
        els = []
        for e in pj["elements"]:
            el = e["element"]
            assert el["element_type"] == "minecraft:single_pool_element", el
            loc = el["location"].replace("minecraft:", "")
            pr = el.get("processors")
            pname = ""
            if isinstance(pr, str):
                pname = pr.replace("minecraft:", "")
                if pname not in processors:
                    with open(os.path.join(procs_dir, pname + ".json")) as f:
                        processors[pname] = json.load(f)["processors"]
            elif pr and pr.get("processors"):
                raise ValueError("inline processors in %s" % name)
            els.append({"template": loc, "weight": e["weight"], "processors": pname})
            for j in pieces[loc]["jigsaws"]:
                todo.append(j["pool"])
        pools[name] = {"fallback": pj.get("fallback", "minecraft:empty"), "elements": els}
    # processors -> simple rules
    rules = {}
    for pname, plist in processors.items():
        out = []
        for p in plist:
            assert p["processor_type"] == "minecraft:rule", p
            for r in p["rules"]:
                ip = r["input_predicate"]
                assert ip["predicate_type"] in ("minecraft:random_block_match", "minecraft:block_match",
                                                "minecraft:always_true"), ip
                assert r["location_predicate"]["predicate_type"] == "minecraft:always_true"
                pos = r.get("position_predicate", {"predicate_type": "minecraft:always_true"})
                inp = convert_state(ip.get("block", "minecraft:air"), {})[0] if "block" in ip else "*"
                o = r["output_state"]
                outn, outp = convert_state(o["Name"], o.get("Properties", {}))
                rule = {"in": inp, "p": ip.get("probability", 1.0), "out": outn, "outProps": outp}
                if pos["predicate_type"] == "minecraft:axis_aligned_linear_pos":
                    rule["linear"] = [pos.get("axis", "y"), pos.get("min_chance", 0.0), pos.get("max_chance", 0.0),
                                      pos.get("min_dist", 0), pos.get("max_dist", 0)]
                out.append(rule)
        rules[pname] = out
    # jigsaw.nbt
    used = sorted({e["template"] for p in pools.values() for e in p["elements"]})
    tpl = []
    for t in used:
        pc = pieces[t]
        tpl.append(C({"name": S(t), "size": L([I(x) for x in pc["size"]]),
                      "mob": S(pc["mobs"][0]["id"] if pc["mobs"] else ""),
                      "mobHand": S(pc["mobs"][0]["hand"] if pc["mobs"] else ""),
                      "mobPos": L([("d", float(x)) for x in (pc["mobs"][0]["pos"] if pc["mobs"] else [0, 0, 0])]),
                      "jigsaws": L([C({"pos": L([I(x) for x in j["pos"]]), "front": S(j["front"]), "top": S(j["top"]),
                                       "name": S(j["name"]), "target": S(j["target"]), "pool": S(j["pool"]),
                                       "joint": S(j["joint"])}) for j in pc["jigsaws"]])}))
    pl = [C({"name": S(n), "fallback": S(p["fallback"]),
             "elements": L([C({"template": S(e["template"]), "weight": I(e["weight"]),
                               "processors": S(e["processors"])}) for e in p["elements"]])})
          for n, p in sorted(pools.items())]
    pr = []
    for n, rs in sorted(rules.items()):
        rl = []
        for r in rs:
            rt = {"in": S(r["in"]), "p": ("f", float(r["p"])), "out": S(r["out"]),
                  "outProps": C({k: S(v) for k, v in r["outProps"].items()})}
            if "linear" in r:
                ax, mn, mx, d0, d1 = r["linear"]
                rt["linear"] = C({"axis": S(ax), "min": ("f", float(mn)), "max": ("f", float(mx)), "from": I(d0),
                                  "to": I(d1)})
            rl.append(C(rt))
        pr.append(C({"name": S(n), "rules": L(rl)}))
    save_nbt(os.path.join(ASSETS, "structures", "aero_bastion", "jigsaw.nbt"),
             C({"templates": L(tpl), "pools": L(pl), "processors": L(pr)}))
    # loot tables
    for fn in sorted(os.listdir(os.path.join(data, "loot_tables", "chests"))):
        if fn.startswith("bastion_"):
            lt = convert_loot(os.path.join(data, "loot_tables", "chests", fn))
            with open(os.path.join(ASSETS, "loot_tables", "chests", fn), "w") as f:
                json.dump(lt, f, indent=2)
                f.write("\n")
    print("Bastion pieces converted: %d (used by pools: %d), pools: %d, processors: %d" % (
        len(pieces), len(used), len(pools), len(rules)))
    if stats.get("unknown"):
        print("Unknown blocks (became air): %s" % ", ".join(sorted(stats["unknown"])))
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/home/claude/packs/data1201/data/minecraft")
