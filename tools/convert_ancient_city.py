#!/usr/bin/env python3
"""Aero Client: turn Minecraft 1.20.1's ancient city data into something the
1.12 game can build (see net.minecraft.world.gen.structure.MapGenAncientCity).

Input: the 1.20.1 data folder (data/minecraft from the official game, e.g.
misode/mcmeta's 1.20.1-data tag).

Output (in desktopRuntime/resources/assets/minecraft):
  structures/aero_ancient_city/<piece>.nbt  every ancient city piece as a 1.12
      structure template: 1.20 block names/properties changed to their 1.12
      (Aero) equivalents, jigsaw blocks replaced by what they turn into, chests
      pointing at the converted loot tables;
  structures/aero_ancient_city/jigsaw.nbt  the template pools (single, list,
      feature and empty elements), the processors (random block decay: rules
      and block rot) and every piece's size and jigsaw connectors;
  loot_tables/chests/ancient_city*.json  1.20's ancient city chest loot in
      1.12's format.

Usage: python3 convert_ancient_city.py /path/to/1.20.1/data/minecraft
"""
import json
import os
import sys

from convert_bastions import ASSETS, C, I, L, S, load_nbt, num, parse_state, plain, save_nbt

OUT = "aero_ancient_city"

# 1.20 blocks Aero has under the same name (with these properties kept)
SAME = {"deepslate": {"axis"}, "deepslate_bricks": set(), "deepslate_tiles": set(), "cobbled_deepslate": set(),
        "polished_deepslate": set(), "chiseled_deepslate": set(), "cracked_deepslate_bricks": set(),
        "cracked_deepslate_tiles": set(), "reinforced_deepslate": set(), "polished_basalt": {"axis"},
        "smooth_basalt": set(), "soul_sand": set(), "soul_fire": set(), "soul_lantern": {"hanging"},
        "packed_ice": set(), "ice": set(), "blue_ice": set(), "glass": set(), "glass_pane": set(),
        "ladder": {"facing"}, "redstone_block": set(), "dark_oak_fence": set(), "sticky_piston": {"facing", "extended"},
        "stone_pressure_plate": {"powered"}, "redstone_wire": {"power"}, "chest": {"facing"},
        "sculk_sensor": {"sculk_sensor_phase"}, "target": {"power"}, "lectern": {"facing", "has_book", "powered"},
        "campfire": {"facing", "lit", "signal_fire"}, "candle": {"candles", "lit"},
        "white_candle": {"candles", "lit"}, "air": set(), "water": {"level"}, "iron_trapdoor": {"facing", "half", "open"},
        "furnace": {"facing"}}
STAIRS = {"deepslate_tile_stairs", "deepslate_brick_stairs", "cobbled_deepslate_stairs", "polished_deepslate_stairs"}
SLABS = {"deepslate_tile_slab", "deepslate_brick_slab", "polished_deepslate_slab", "cobbled_deepslate_slab"}
WALLS = {"deepslate_tile_wall", "polished_deepslate_wall", "cobbled_deepslate_wall", "deepslate_brick_wall"}
COLORS = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
          "purple", "blue", "brown", "green", "red", "black"}
COLOR_112 = {"light_gray": "silver"}


def lever_facing(face, facing):
    if face == "wall":
        return facing
    axis = "z" if facing in ("north", "south") else "x"
    return ("up_" if face == "floor" else "down_") + axis


def convert_state(name, props):
    """A 1.20 block state -> (1.12 name, props) or raises KeyError. Waterlogged blocks stay waterlogged (Aero's
    blocks that can be keep the property; the others ignore it)."""
    n112, p112 = convert_state_dry(name, props)
    if (props or {}).get("waterlogged") == "true":
        p112 = dict(p112)
        p112["waterlogged"] = "true"
    return n112, p112


def convert_state_dry(name, props):
    n = name.replace("minecraft:", "")
    props = dict(props or {})
    props.pop("waterlogged", None)
    if n in ("cave_air", "void_air", "structure_void"):
        return "minecraft:air", {}
    if n in SAME:
        return "minecraft:" + n, {k: v for k, v in props.items() if k in SAME[n]}
    if n in STAIRS:
        return "minecraft:" + n, {k: props[k] for k in ("facing", "half", "shape") if k in props}
    if n in SLABS:
        t = props.get("type", "bottom")
        if t == "double":
            return "minecraft:double_" + n, {"variant": "default"}
        return "minecraft:" + n, {"half": t, "variant": "default"}
    if n in WALLS:
        return "minecraft:" + n, {}
    for suffix, block in (("_wool", "wool"), ("_carpet", "carpet")):
        if n.endswith(suffix) and n[:-len(suffix)] in COLORS:
            c = n[:-len(suffix)]
            return "minecraft:" + block, {"color": COLOR_112.get(c, c)}
    if n == "dark_oak_planks":
        return "minecraft:planks", {"variant": "dark_oak"}
    if n == "dark_oak_log":
        return "minecraft:log2", {"variant": "dark_oak", "axis": props.get("axis", "y")}
    if n == "grass_block":
        return "minecraft:grass", {"snowy": "false"}
    if n == "dirt":
        return "minecraft:dirt", {"variant": "dirt"}
    if n == "snow":
        return "minecraft:snow_layer", {"layers": props.get("layers", "1")}
    if n == "torch":
        return "minecraft:torch", {"facing": "up"}
    if n == "redstone_torch":
        return ("minecraft:redstone_torch" if props.get("lit", "true") == "true" else "minecraft:unlit_redstone_torch"), \
            {"facing": "up"}
    if n == "redstone_wall_torch":
        return ("minecraft:redstone_torch" if props.get("lit", "true") == "true" else "minecraft:unlit_redstone_torch"), \
            {"facing": props.get("facing", "north")}
    if n == "repeater":
        return ("minecraft:powered_repeater" if props.get("powered") == "true" else "minecraft:unpowered_repeater"), \
            {k: props[k] for k in ("facing", "delay", "locked") if k in props}
    if n == "comparator":
        return ("minecraft:powered_comparator" if props.get("powered") == "true" else "minecraft:unpowered_comparator"), \
            {"facing": props.get("facing", "north"), "mode": props.get("mode", "compare"), "powered": props.get("powered", "false")}
    if n == "redstone_lamp":
        return ("minecraft:lit_redstone_lamp" if props.get("lit") == "true" else "minecraft:redstone_lamp"), {}
    if n == "piston_head":
        return "minecraft:piston_head", {"facing": props.get("facing", "north"), "short": props.get("short", "false"),
                                         "type": props.get("type", "normal")}
    if n == "lever":
        return "minecraft:lever", {"facing": lever_facing(props.get("face", "wall"), props.get("facing", "north")),
                                   "powered": props.get("powered", "false")}
    if n == "skeleton_skull":
        return "minecraft:skull", {"facing": "up", "nodrop": "false"}
    if n == "note_block":
        return "minecraft:noteblock", {}
    raise KeyError(n)


def convert_block_nbt(n112, p120name, props120, nbt):
    """Block entity data for 1.12 (None for none)."""
    d = plain(nbt) if nbt is not None else {}
    if n112 == "minecraft:chest":
        out = {"id": S("minecraft:chest")}
        if "LootTable" in d:
            out["LootTable"] = S(d["LootTable"])
        if d.get("Items"):
            out["Items"] = L([C({"Slot": ("b", it["Slot"]), "Count": ("b", it["Count"]),
                                 "id": S(it["id"]), "Damage": ("s", 0)}) for it in d["Items"]])
        return C(out)
    if n112 in ("minecraft:unpowered_comparator", "minecraft:powered_comparator"):
        return C({"id": S("minecraft:comparator"), "OutputSignal": I(d.get("OutputSignal", 0))})
    if n112 == "minecraft:sculk_sensor":
        return C({"id": S("minecraft:sculk_sensor")})
    if n112 == "minecraft:lectern":
        return C({"id": S("minecraft:lectern")})
    if n112 == "minecraft:campfire":
        return C({"id": S("minecraft:campfire")})
    if n112 == "minecraft:skull":
        rot = int(props120.get("rotation", "0"))
        return C({"id": S("minecraft:skull"), "SkullType": ("b", 0), "Rot": ("b", rot)})
    if n112 == "minecraft:furnace":
        items = []
        for it in d.get("Items", []):
            iid = it["id"].replace("minecraft:", "")
            items.append(C({"Slot": ("b", it["Slot"]), "Count": ("b", it["Count"]), "id": S("minecraft:" + iid),
                            "Damage": ("s", 0)}))
        return C({"id": S("minecraft:furnace"), "Items": L(items), "BurnTime": ("s", 0), "CookTime": ("s", 0),
                  "CookTimeTotal": ("s", 200)})
    if n112 == "minecraft:noteblock":
        return C({"id": S("minecraft:noteblock"), "note": ("b", 0), "powered": ("b", 0)})
    return None


FRONT_TOP = {"down_east", "down_north", "down_south", "down_west", "up_east", "up_north", "up_south", "up_west",
             "west_up", "east_up", "north_up", "south_up"}


def convert_piece(src, rel, stats):
    d = load_nbt(src)[1]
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
            if name == "minecraft:structure_void":
                continue  # (keeps what's there)
        try:
            n112, p112 = convert_state(name, props)
        except KeyError as e:
            stats.setdefault("unknown", set()).add(str(e))
            n112, p112 = "minecraft:air", {}
        out = {"pos": L([I(x) for x in pos]), "state": I(idx(n112, p112))}
        bn = convert_block_nbt(n112, name, props, nbt)
        if bn is not None:
            out["nbt"] = bn
        blocks.append(C(out))
    tag = C({"size": L([I(x) for x in size]), "palette": L(new_palette), "blocks": L(blocks), "entities": L([]),
             "author": S("Mojang (converted by Aero Client)"), "DataVersion": I(1139)})
    save_nbt(os.path.join(ASSETS, "structures", OUT, rel + ".nbt"), tag)
    return {"size": size, "jigsaws": jigsaws}


# ---------------------------------------------------------------- loot

ITEM_MAP = {"enchanted_golden_apple": ("golden_apple", 1), "music_disc_13": "record_13",
            "music_disc_cat": "record_cat"}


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
                m = ITEM_MAP[n]
                n, data = (m if isinstance(m, tuple) else (m, None))
            fns = []
            if data is not None:
                fns.append({"function": "set_data", "data": data})
            stews = None
            for fn in e.get("functions", []):
                name = fn["function"].replace("minecraft:", "")
                if name == "set_count":
                    fns.append({"function": "set_count", "count": num(fn["count"])})
                elif name == "set_damage":
                    fns.append({"function": "set_damage", "damage": num(fn["damage"])})
                elif name == "enchant_randomly":
                    out = {"function": "enchant_randomly"}
                    if "enchantments" in fn:
                        out["enchantments"] = list(fn["enchantments"])
                    fns.append(out)
                elif name == "enchant_with_levels":
                    fns.append({"function": "enchant_with_levels", "levels": num(fn["levels"]),
                                "treasure": fn.get("treasure", False)})
                elif name == "set_potion":
                    fns.append({"function": "set_nbt", "tag": "{Potion:\"%s\"}" % fn["id"]})
                elif name == "set_stew_effect":
                    # 1.12 has no such function: one entry per effect (with its shortest duration)
                    stews = fn["effects"]
                else:
                    raise ValueError(name)
            w = e.get("weight", 1)
            if stews:
                ids = {"minecraft:blindness": 15, "minecraft:night_vision": 16}
                for eff in stews:
                    dur = int(num(eff["duration"])["min"] if isinstance(num(eff["duration"]), dict) else num(eff["duration"])) * 20
                    tag = "{Effects:[{EffectId:%db,EffectDuration:%d}]}" % (ids[eff["type"]], dur)
                    entries.append({"type": "item", "name": "minecraft:" + n, "weight": w,
                                    "functions": fns + [{"function": "set_nbt", "tag": tag}]})
                continue
            ent = {"type": "item", "name": "minecraft:" + n, "weight": w * (2 if p.get("_double") else 1)}
            if fns:
                ent["functions"] = fns
            entries.append(ent)
        pools.append({"rolls": num(p["rolls"]), "entries": entries})
    return {"pools": pools}


# ---------------------------------------------------------------- main


def element(el):
    """A pool element -> (kind, value, processors) as the game reads them."""
    t = el["element_type"]
    if t == "minecraft:empty_pool_element":
        return "empty", "", ""
    if t == "minecraft:feature_pool_element":
        return "feature", el["feature"].replace("minecraft:", ""), ""
    if t == "minecraft:list_pool_element":
        subs = [element(e) for e in el["elements"]]
        assert all(s[0] == "single" for s in subs), subs
        procs = {s[2] for s in subs}
        assert len(procs) == 1, procs
        return "list", ",".join(s[1] for s in subs), procs.pop()
    assert t == "minecraft:single_pool_element", t
    pr = el.get("processors")
    pname = pr.replace("minecraft:", "") if isinstance(pr, str) else ""
    if not isinstance(pr, str) and pr and pr.get("processors"):
        raise ValueError("inline processors")
    return "single", el["location"].replace("minecraft:", ""), pname


def main(data):
    structs = os.path.join(data, "structures", "ancient_city")
    pools_dir = os.path.join(data, "worldgen", "template_pool")
    procs_dir = os.path.join(data, "worldgen", "processor_list")
    stats = {}
    pieces = {}
    for dirpath, _, files in os.walk(structs):
        for fn in files:
            if fn.endswith(".nbt"):
                rel = os.path.relpath(os.path.join(dirpath, fn), structs)[:-4].replace(os.sep, "/")
                pieces["ancient_city/" + rel] = convert_piece(os.path.join(dirpath, fn), rel, stats)
    pools, processors = {}, {}
    todo = ["minecraft:ancient_city/city_center"]
    while todo:
        name = todo.pop()
        if name in pools or name == "minecraft:empty":
            continue
        with open(os.path.join(pools_dir, name.replace("minecraft:", "") + ".json")) as f:
            pj = json.load(f)
        els = []
        for e in pj["elements"]:
            kind, value, pname = element(e["element"])
            if kind in ("single", "list") and any(t not in pieces for t in value.split(",")):
                # (1.20.1's pools name a wall, intact_horizontal_wall_stairs_5, that the game doesn't have: it is
                # never placed there either)
                print("Missing template left out: %s" % value)
                continue
            if pname and pname not in processors:
                with open(os.path.join(procs_dir, pname + ".json")) as f:
                    processors[pname] = json.load(f)["processors"]
            els.append({"kind": kind, "template": value, "weight": e["weight"], "processors": pname})
            if kind in ("single", "list"):
                for j in pieces[value.split(",")[0]]["jigsaws"]:
                    todo.append(j["pool"])
        pools[name] = {"fallback": pj.get("fallback", "minecraft:empty"), "elements": els}
    with open(os.path.join(data, "tags", "blocks", "ancient_city_replaceable.json")) as f:
        rottable = [convert_state(n, {})[0] for n in json.load(f)["values"]]
    rules = {}
    for pname, plist in processors.items():
        out = []
        for p in plist:
            t = p["processor_type"]
            if t == "minecraft:block_rot":
                assert p["rottable_blocks"] == "#minecraft:ancient_city_replaceable", p
                out.append({"rot": p["integrity"], "blocks": sorted(set(rottable))})
            elif t == "minecraft:rule":
                for r in p["rules"]:
                    ip = r["input_predicate"]
                    assert ip["predicate_type"] == "minecraft:random_block_match", ip
                    assert r["location_predicate"]["predicate_type"] == "minecraft:always_true"
                    o = r["output_state"]
                    outn, outp = convert_state(o["Name"], o.get("Properties", {}))
                    out.append({"in": convert_state(ip["block"], {})[0], "p": ip["probability"], "out": outn,
                                "outProps": outp})
            elif t == "minecraft:protected_blocks":
                pass  # (chests and spawners, which the city never meets)
            else:
                raise ValueError(t)
        rules[pname] = out
    used = sorted({t for p in pools.values() for e in p["elements"] if e["kind"] in ("single", "list")
                   for t in e["template"].split(",")})
    tpl = []
    for t in used:
        pc = pieces[t]
        tpl.append(C({"name": S(t), "size": L([I(x) for x in pc["size"]]),
                      "jigsaws": L([C({"pos": L([I(x) for x in j["pos"]]), "front": S(j["front"]), "top": S(j["top"]),
                                       "name": S(j["name"]), "target": S(j["target"]), "pool": S(j["pool"]),
                                       "joint": S(j["joint"])}) for j in pc["jigsaws"]])}))
    pl = [C({"name": S(n), "fallback": S(p["fallback"]),
             "elements": L([C({"kind": S(e["kind"]), "template": S(e["template"]), "weight": I(e["weight"]),
                               "processors": S(e["processors"])}) for e in p["elements"]])})
          for n, p in sorted(pools.items())]
    pr = []
    for n, rs in sorted(rules.items()):
        rl = []
        for r in rs:
            if "rot" in r:
                rl.append(C({"rot": ("f", float(r["rot"])), "blocks": L([S(b) for b in r["blocks"]])}))
            else:
                rl.append(C({"in": S(r["in"]), "p": ("f", float(r["p"])), "out": S(r["out"]),
                             "outProps": C({k: S(v) for k, v in r["outProps"].items()})}))
        pr.append(C({"name": S(n), "rules": L(rl)}))
    save_nbt(os.path.join(ASSETS, "structures", OUT, "jigsaw.nbt"),
             C({"templates": L(tpl), "pools": L(pl), "processors": L(pr)}))
    for fn in ("ancient_city.json", "ancient_city_ice_box.json"):
        lt = convert_loot(os.path.join(data, "loot_tables", "chests", fn))
        with open(os.path.join(ASSETS, "loot_tables", "chests", fn), "w") as f:
            json.dump(lt, f, indent=2)
            f.write("\n")
    print("Ancient city pieces converted: %d (used by pools: %d), pools: %d, processors: %d" % (
        len(pieces), len(used), len(pools), len(rules)))
    if stats.get("unknown"):
        print("Unknown blocks (became air): %s" % ", ".join(sorted(stats["unknown"])))
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/home/claude/misode/mcmeta/data/minecraft")
