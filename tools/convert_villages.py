"""Minecraft 1.20.1's villages (plains, desert, savanna, snowy and taiga, and their zombie versions) for Aero
Client (Eaglercraft 1.12).

Usage: python3 convert_villages.py [path to 1.20.1 data/minecraft] [path to 1.20.1 data with worldgen]

Reads the village structure templates, template pools and processor lists, and the village chests' loot tables
(misode's mcmeta 1.20.1 data), and writes into desktopRuntime/resources/assets/minecraft:
  structures/aero_village/<type>/<...>.nbt  every piece as a 1.12 structure template: 1.20 blocks changed to
      their 1.12/Aero equivalents (checked against Aero's block registry, tools/data/aero_blocks.json), air left
      out (1.20's legacy pool elements don't place it), jigsaw blocks left out (their final state put in their
      place when it is a block), block entities (chests and their loot tables, beds and their colours, banners,
      flower pots, signs, furnaces...) and entities (villagers of their village's type, zombie villagers, cats,
      iron golems, cows, pigs, sheep, horses, armor stands and the desert village's camel);
  structures/aero_village/jigsaw.nbt  every piece's size and jigsaw connectors, the template pools (with their
      feature elements and processor lists) and the processor lists' rules in 1.12 blocks;
  loot_tables/chests/village/village_*.json  in 1.12's format.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convert_bastions import ASSETS, C, I, L, S, load_nbt, num, parse_state, plain, save_nbt  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = "aero_village"
REG = json.load(open(os.path.join(HERE, "data", "aero_blocks.json")))
ITEMS = set(json.load(open(os.path.join(HERE, "data", "aero_items.json"))))

COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
          "purple", "blue", "brown", "green", "red", "black"]
COLOR_112 = {"light_gray": "silver"}
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak"]
TYPES = ["plains", "desert", "savanna", "snowy", "taiga"]
# 1.20 villager types -> Aero's (EntityVillager.AERO_TYPES)
VILLAGER_TYPES = ["plains", "desert", "jungle", "savanna", "snow", "swamp", "taiga"]


def col(c):
    return COLOR_112.get(c, c)


def wood_log(w):
    return ("minecraft:log", w) if w in ("oak", "spruce", "birch", "jungle") else ("minecraft:log2", w)


BAD_VALUES = set()


def valid(name, props):
    """Only the properties Aero's block has; raises KeyError for an unknown block. A value the block doesn't
    allow is a conversion mistake: it is noted (and printed at the end)."""
    n = name.replace("minecraft:", "")
    if n not in REG:
        raise KeyError(n)
    r = REG[n]
    for k, v in props.items():
        if k in r and v not in r[k]:
            BAD_VALUES.add("%s %s=%s" % (n, k, v))
    return {k: v for k, v in props.items() if k in r and v in r[k]}


def slab(name112, props, variant=None, double=None):
    t = props.get("type", "bottom")
    if t == "double":
        out = {"variant": variant} if variant else {}
        if double == "minecraft:double_stone_slab":
            out["seamless"] = "false"
        return double or name112.replace("minecraft:", "minecraft:double_"), out
    out = {"half": t}
    if variant:
        out["variant"] = variant
    return name112, out


def convert_state(name, props):
    """A 1.20 block state -> (1.12 name, props); raises KeyError for one we can't make."""
    n = name.replace("minecraft:", "")
    p = dict(props or {})
    wl = p.get("waterlogged")
    out = convert_state_dry(n, p)
    if out is None:
        raise KeyError(n)
    n112, p112 = out
    if wl == "true":
        p112 = dict(p112)
        p112["waterlogged"] = "true"
    return n112, valid(n112, p112)


def convert_state_dry(n, p):
    if n == "cave_air":
        return "minecraft:air", {}
    if n == "air":
        return "minecraft:air", {}
    if n == "grass_block":
        return "minecraft:grass", {"snowy": p.get("snowy", "false")}
    if n == "grass":
        return "minecraft:tallgrass", {"type": "tall_grass"}
    if n == "fern":
        return "minecraft:tallgrass", {"type": "fern"}
    if n in ("tall_grass", "large_fern"):
        return "minecraft:double_plant", {"variant": "double_grass" if n == "tall_grass" else "double_fern",
                                          "half": p.get("half", "lower"), "facing": "north"}
    if n == "dirt_path":
        return "minecraft:grass_path", {}
    if n == "dirt":
        return "minecraft:dirt", {"variant": "dirt", "snowy": "false"}
    if n == "snow_block":
        return "minecraft:snow", {}
    if n == "snow":
        return "minecraft:snow_layer", {"layers": p.get("layers", "1")}
    if n == "cobweb":
        return "minecraft:web", {}
    if n == "melon":
        return "minecraft:melon_block", {}
    if n == "jack_o_lantern":
        return "minecraft:lit_pumpkin", {"facing": p.get("facing", "north")}
    if n == "pumpkin":
        return "minecraft:aero_pumpkin", {}  # (batch 16: 1.13's plain pumpkin; 1.12's has a face)
    if n == "carved_pumpkin":
        return "minecraft:pumpkin", {"facing": p.get("facing", "north")}
    if n in ("cauldron", "water_cauldron"):
        return "minecraft:cauldron", {"level": p.get("level", "0") if n == "water_cauldron" else "0"}
    if n == "dandelion":
        return "minecraft:yellow_flower", {"type": "dandelion"}
    if n in ("poppy", "oxeye_daisy", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip",
             "allium", "blue_orchid"):
        return "minecraft:red_flower", {"type": {"poppy": "poppy", "azure_bluet": "houstonia"}.get(n, n)}
    if n == "dead_bush":
        return "minecraft:deadbush", {}
    if n.endswith("_sapling") and n[:-8] in WOODS:
        return "minecraft:sapling", {"type": n[:-8], "stage": p.get("stage", "0")}
    if n == "wall_torch":
        return "minecraft:torch", {"facing": p.get("facing", "north")}
    if n == "torch":
        return "minecraft:torch", {"facing": "up"}
    if n == "stone_bricks":
        return "minecraft:stonebrick", {"variant": "stonebrick"}
    if n == "bricks":
        return "minecraft:brick_block", {}
    if n in ("granite", "diorite", "andesite", "polished_granite", "polished_diorite", "polished_andesite"):
        v = ("smooth_" if n.startswith("polished") else "") + n.replace("polished_", "")
        return "minecraft:stone", {"variant": v}
    if n == "cut_sandstone":
        return "minecraft:sandstone", {"type": "smooth_sandstone"}
    if n == "chiseled_sandstone":
        return "minecraft:sandstone", {"type": "chiseled_sandstone"}
    if n == "sandstone":
        return "minecraft:sandstone", {"type": "sandstone"}
    if n == "sand":
        return "minecraft:sand", {"variant": "sand"}
    if n == "sandstone_slab":
        return slab("minecraft:stone_slab", p, "sandstone", "minecraft:double_stone_slab")
    if n == "smooth_stone_slab":
        return slab("minecraft:stone_slab", p, "stone", "minecraft:double_stone_slab")
    if n == "cobblestone_slab":
        return slab("minecraft:stone_slab", p, "cobblestone", "minecraft:double_stone_slab")
    if n == "smooth_sandstone_slab":
        return slab("minecraft:smooth_sandstone_slab", p, "default")
    if n == "diorite_slab":
        return slab("minecraft:diorite_slab", p, "default")
    if n == "cobblestone_stairs":
        return "minecraft:stone_stairs", {k: p[k] for k in ("facing", "half", "shape") if k in p}
    if n == "cobblestone_wall":
        return "minecraft:cobblestone_wall", {"variant": "cobblestone"}
    if n in ("stone_button", "jungle_button", "oak_button", "spruce_button", "birch_button", "acacia_button",
             "dark_oak_button"):
        face = p.get("face", "wall")
        facing = p.get("facing", "north") if face == "wall" else ("up" if face == "floor" else "down")
        return "minecraft:" + ("wooden_button" if n == "oak_button" else n), {"facing": facing, "powered": "false"}
    if n == "furnace":
        return "minecraft:" + ("lit_furnace" if p.get("lit") == "true" else "furnace"), {"facing": p.get("facing", "north")}
    if n == "chest":
        return "minecraft:chest", {"facing": p.get("facing", "north")}
    if n == "lever":
        face, facing = p.get("face", "wall"), p.get("facing", "north")
        if face != "wall":
            facing = ("up_" if face == "floor" else "down_") + ("z" if facing in ("north", "south") else "x")
        return "minecraft:lever", {"facing": facing, "powered": p.get("powered", "false")}
    if n == "terracotta":
        return "minecraft:hardened_clay", {}
    for suffix, block in (("_terracotta", "stained_hardened_clay"), ("_stained_glass_pane", "stained_glass_pane"),
                          ("_wool", "wool"), ("_carpet", "carpet")):
        if n.endswith(suffix) and n[:-len(suffix)] in COLORS and not n.endswith("_glazed_terracotta"):
            return "minecraft:" + block, {"color": col(n[:-len(suffix)])}
    if n.endswith("_bed") and n[:-4] in COLORS:
        return "minecraft:bed", {"facing": p.get("facing", "north"), "part": p.get("part", "foot"), "occupied": "false"}
    if n.endswith("_wall_banner") and n[:-12] in COLORS:
        return "minecraft:wall_banner", {"facing": p.get("facing", "north")}
    if n.startswith("potted_"):
        return "minecraft:flower_pot", {}
    for w in WOODS:
        if n == w + "_planks":
            return "minecraft:planks", {"variant": w}
        if n == w + "_log":
            b, v = wood_log(w)
            return b, {"variant": v, "axis": p.get("axis", "y")}
        if n == w + "_leaves":
            b = "minecraft:leaves" if w in ("oak", "spruce", "birch", "jungle") else "minecraft:leaves2"
            return b, {"variant": w, "decayable": "false" if p.get("persistent") == "true" else "true",
                       "check_decay": "false"}
        if n == w + "_slab":
            return slab("minecraft:wooden_slab", p, w, "minecraft:double_wooden_slab")
        if w == "oak":
            if n == "oak_fence":
                return "minecraft:fence", {}
            if n == "oak_fence_gate":
                return "minecraft:fence_gate", {k: p[k] for k in ("facing", "in_wall", "open", "powered") if k in p}
            if n == "oak_door":
                return "minecraft:wooden_door", {k: p[k] for k in ("facing", "half", "hinge", "open", "powered") if k in p}
            if n == "oak_trapdoor":
                return "minecraft:trapdoor", {k: p[k] for k in ("facing", "half", "open") if k in p}
            if n == "oak_pressure_plate":
                return "minecraft:wooden_pressure_plate", {"powered": p.get("powered", "false")}
    # the same name in Aero (1.12's blocks, or Aero's 1.13+ ones)
    if n in REG and n not in ("stone_slab", "stone_stairs"):
        return "minecraft:" + n, p
    return None


# 1.20 flower pot contents -> 1.12's flower pot block entity (Item, Data)
POTS = {"cactus": ("minecraft:cactus", 0), "dead_bush": ("minecraft:deadbush", 0), "dandelion": ("minecraft:yellow_flower", 0),
        "poppy": ("minecraft:red_flower", 0), "spruce_sapling": ("minecraft:sapling", 1), "oak_sapling": ("minecraft:sapling", 0),
        "fern": ("minecraft:tallgrass", 2)}


def text112(js):
    return js if js else '{"text":""}'


def convert_block_nbt(n112, name120, d):
    """Block entity data for 1.12 (None for none)."""
    n120 = name120.replace("minecraft:", "")
    if n112 == "minecraft:chest":
        out = {"id": S("minecraft:chest")}
        if "LootTable" in d:
            out["LootTable"] = S(d["LootTable"])
        return C(out)
    if n112 == "minecraft:bed":
        return C({"id": S("minecraft:bed"), "color": I(COLORS.index(n120[:-4]))})
    if n112 == "minecraft:wall_banner":
        # 1.20 colours are dye ids (white 0 .. black 15); 1.12 banners use dye damage (black 0 .. white 15)
        base = n120.replace("_wall_banner", "")
        pats = [C({"Pattern": S(pt["Pattern"]), "Color": I(15 - int(pt["Color"]))}) for pt in d.get("Patterns", [])]
        return C({"id": S("minecraft:banner"), "Base": I(15 - COLORS.index(base)), "Patterns": L(pats)})
    if n112 == "minecraft:flower_pot":
        item, data = POTS[n120[len("potted_"):]]
        return C({"id": S("minecraft:flower_pot"), "Item": S(item), "Data": I(data)})
    if n112 in ("minecraft:furnace", "minecraft:lit_furnace"):
        return C({"id": S("minecraft:furnace"), "BurnTime": ("s", 0), "CookTime": ("s", 0), "CookTimeTotal": ("s", 200)})
    if n112 in ("minecraft:smoker", "minecraft:blast_furnace", "minecraft:barrel", "minecraft:brewing_stand",
                "minecraft:bell", "minecraft:lectern", "minecraft:campfire"):
        out = {"id": S(n112)}
        if "LootTable" in d:
            out["LootTable"] = S(d["LootTable"])
        return C(out)
    if n112.endswith("_wall_sign") or n112 == "minecraft:wall_sign":
        out = {"id": S("minecraft:sign")}
        for k in ("Text1", "Text2", "Text3", "Text4"):
            out[k] = S(text112(d.get(k)))
        return C(out)
    return None


def villager_type(t):
    t = t.replace("minecraft:", "")
    return VILLAGER_TYPES.index(t) if t in VILLAGER_TYPES else 0


def item112(it):
    """A 1.20 item stack (an armor stand's) -> 1.12's, or None."""
    if not it or "id" not in it:
        return C({})
    n = it["id"].replace("minecraft:", "")
    if n not in ITEMS:
        return C({})
    return C({"id": S("minecraft:" + n), "Count": ("b", int(it.get("Count", 1))), "Damage": ("s", 0)})


def convert_entity(e, stats):
    """A template entity -> 1.12 ({pos, blockPos, nbt}), or None to leave it out."""
    nbt = e["nbt"]
    eid = nbt.get("id", "").replace("minecraft:", "")
    rot = nbt.get("Rotation", [0.0, 0.0])
    base = {"Rotation": L([("f", float(r)) for r in rot])}
    if "Health" in nbt:
        base["Health"] = ("f", float(nbt["Health"]))
    if nbt.get("PersistenceRequired"):
        base["PersistenceRequired"] = ("b", 1)
    if nbt.get("Age"):
        base["Age"] = I(int(nbt["Age"]))
    if eid in ("villager", "zombie_villager"):
        vd = nbt.get("VillagerData", {})
        prof = vd.get("profession", "minecraft:none").replace("minecraft:", "")
        data = dict(base, id=S("minecraft:" + eid), AeroType=I(villager_type(vd.get("type", "plains"))))
        if prof == "nitwit":
            data.update(Profession=I(5), Career=I(1), CareerLevel=I(1))
        else:
            assert prof == "none", prof
            data.update(Profession=I(6), Career=I(0), CareerLevel=I(0))
        if eid == "zombie_villager":
            data["PersistenceRequired"] = ("b", 1)
    elif eid == "cat":
        data = dict(base, id=S("minecraft:cat"), variant=S(nbt.get("variant", "minecraft:tabby")),
                    CollarColor=("b", int(nbt.get("CollarColor", 14))), PersistenceRequired=("b", 1))
    elif eid == "iron_golem":
        data = dict(base, id=S("minecraft:villager_golem"), PlayerCreated=("b", 0))
    elif eid in ("cow", "pig", "sheep"):
        data = dict(base, id=S("minecraft:" + eid))
        if eid == "sheep":
            data["Color"] = ("b", int(nbt.get("Color", 0)))
    elif eid == "camel":
        data = dict(base, id=S("minecraft:camel"), PersistenceRequired=("b", 1))
    elif eid == "horse":
        data = dict(base, id=S("minecraft:horse"), Variant=I(int(nbt.get("Variant", 0))))
    elif eid == "armor_stand":
        data = dict(base, id=S("minecraft:armor_stand"))
        for k in ("ShowArms", "Small", "NoBasePlate", "Invisible"):
            if nbt.get(k):
                data[k] = ("b", 1)
        if "Pose" in nbt:
            data["Pose"] = C({part: L([("f", float(v)) for v in vals]) for part, vals in nbt["Pose"].items()})
        data["ArmorItems"] = L([item112(i) for i in nbt.get("ArmorItems", [{}] * 4)])
        data["HandItems"] = L([item112(i) for i in nbt.get("HandItems", [{}] * 2)])
    else:
        stats.setdefault("entities left out", set()).add(eid)
        return None
    stats.setdefault("entities", {}).setdefault(eid, 0)
    stats["entities"][eid] += 1
    return C({"pos": L([("d", float(x)) for x in e["pos"]]), "blockPos": L([I(x) for x in e["blockPos"]]),
              "nbt": C(data)})


FRONT_TOP = {"down_east", "down_north", "down_south", "down_west", "up_east", "up_north", "up_south", "up_west",
             "west_up", "east_up", "north_up", "south_up"}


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
        nbt = plain(bd["nbt"]) if "nbt" in bd else {}
        if name == "minecraft:jigsaw":
            ori = props["orientation"]
            assert ori in FRONT_TOP, ori
            front, top = ori.split("_")
            jigsaws.append({"pos": pos, "front": front, "top": top, "name": nbt.get("name", "minecraft:empty"),
                            "target": nbt.get("target", "minecraft:empty"), "pool": nbt.get("pool", "minecraft:empty"),
                            "joint": nbt.get("joint", "")})
            # its final state goes in its place (nothing for structure void, and air: legacy elements skip air)
            fs = nbt.get("final_state", "minecraft:air")
            fname, fprops = parse_state(fs[:-1] if fs.endswith("]]") else fs)  # (one of 1.20's has a stray "]")
            if fname in ("minecraft:structure_void", "minecraft:air"):
                continue
            name, props, nbt = fname, fprops, {}
        if name == "minecraft:air" or name == "minecraft:structure_void":
            continue  # (1.20's legacy elements never place air)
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
        ce = convert_entity(plain(e), stats)
        if ce is not None:
            ents.append(ce)
    tag = C({"size": L([I(x) for x in size]), "palette": L(new_palette), "blocks": L(blocks), "entities": L(ents),
             "author": S("Mojang (converted by Aero Client)"), "DataVersion": I(1139)})
    save_nbt(os.path.join(ASSETS, "structures", OUT, rel + ".nbt"), tag)
    return {"size": size, "jigsaws": jigsaws}


# ---------------------------------------------------------------- processors


def rule_input(pred):
    """A rule's input predicate -> {kind, block, props (identity), probability}."""
    t = pred["predicate_type"].replace("minecraft:", "")
    if t == "tag_match":
        assert pred["tag"] == "minecraft:doors", pred
        return {"kind": "doors"}
    if t == "blockstate_match":
        n, pr = pred["block_state"]["Name"], pred["block_state"].get("Properties", {})
    else:
        n, pr = pred["block"], {}
    n112, p112 = convert_state(n, pr)
    # (only what tells the block apart: wood, colour, stone kind)
    ident = {k: v for k, v in p112.items() if k in ("variant", "color", "type")}
    out = {"kind": "random" if t == "random_block_match" else "block", "block": n112, "props": ident}
    if t == "random_block_match":
        out["probability"] = pred["probability"]
    return out


def convert_processors(path):
    with open(path) as f:
        js = json.load(f)
    rules = []
    for p in js["processors"]:
        assert p["processor_type"] == "minecraft:rule", p["processor_type"]
        for r in p["rules"]:
            assert "position_predicate" not in r and "block_entity_modifier" not in r, r
            inp = rule_input(r["input_predicate"])
            loc = r["location_predicate"]
            lt = loc["predicate_type"].replace("minecraft:", "")
            locb = ""
            if lt == "block_match":
                locb = convert_state(loc["block"], {})[0]
            else:
                assert lt == "always_true", lt
            o = r["output_state"]
            on, op = convert_state(o["Name"], o.get("Properties", {}))
            rule = {"in": S(inp["kind"]), "block": S(inp.get("block", "")), "props": C({k: S(v) for k, v in inp.get("props", {}).items()}),
                    "probability": ("f", float(inp.get("probability", 1.0))), "location": S(locb), "out": S(on),
                    "outProps": C({k: S(v) for k, v in op.items()})}
            rules.append(C(rule))
    return rules


# ---------------------------------------------------------------- loot

ITEM_MAP = {"pumpkin": ("aero_pumpkin", None), "carved_pumpkin": ("pumpkin", None), "lapis_lazuli": ("dye", 4), "green_dye": ("dye", 2), "yellow_dye": ("dye", 11), "cod": ("fish", 0),
            "salmon": ("fish", 1), "dandelion": ("yellow_flower", 0), "poppy": ("red_flower", 0),
            "dead_bush": ("deadbush", 0), "grass": ("tallgrass", 1), "fern": ("tallgrass", 2),
            "tall_grass": ("double_plant", 2), "large_fern": ("double_plant", 3), "snow_block": ("snow", 0),
            "stone_bricks": ("stonebrick", 0), "oak_sapling": ("sapling", 0), "spruce_sapling": ("sapling", 1),
            "acacia_sapling": ("sapling", 4), "spruce_log": ("log", 1), "stone": ("stone", 0)}
for i, c in enumerate(COLORS):
    ITEM_MAP[c + "_wool"] = ("wool", i)


def convert_loot(src, stats):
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
            if n not in ITEMS:
                stats.setdefault("loot items left out", set()).add(n)
                continue
            fns = []
            if data:
                fns.append({"function": "set_data", "data": data})
            for fn in e.get("functions", []):
                name = fn["function"].replace("minecraft:", "")
                assert name == "set_count", name
                fns.append({"function": "set_count", "count": num(fn["count"])})
            ent = {"type": "item", "name": "minecraft:" + n, "weight": e.get("weight", 1)}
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
    """A pool element -> (kind, template or feature, projection, processors)."""
    t = el["element_type"].replace("minecraft:", "")
    if t == "empty_pool_element":
        return "empty", "", "rigid", ""
    if t == "feature_pool_element":
        return "feature", el["feature"].replace("minecraft:", ""), el.get("projection", "rigid"), ""
    assert t in ("legacy_single_pool_element", "single_pool_element"), t
    procs = el.get("processors", "minecraft:empty")
    if isinstance(procs, dict):
        assert not procs.get("processors"), procs
        procs = "minecraft:empty"
    return "single", el["location"].replace("minecraft:", ""), el.get("projection", "rigid"), procs


def main(data, worldgen):
    stats = {}
    pieces = []
    sdir = os.path.join(data, "structures", "village")
    for root, _, files in os.walk(sdir):
        for f in sorted(files):
            if not f.endswith(".nbt"):
                continue
            rel = os.path.relpath(os.path.join(root, f), sdir)[:-4]
            info = convert_piece(os.path.join(root, f), rel, stats)
            pieces.append(("village/" + rel, info))
    pieces.sort()
    pools, procs = [], set()
    pdir = os.path.join(data, "worldgen", "template_pool", "village")
    for root, _, files in os.walk(pdir):
        for f in sorted(files):
            with open(os.path.join(root, f)) as fh:
                pj = json.load(fh)
            name = "minecraft:village/" + os.path.relpath(os.path.join(root, f), pdir)[:-5]
            els = []
            for e in pj["elements"]:
                kind, tmpl, proj, pr = element(e["element"])
                if pr and pr != "minecraft:empty":
                    procs.add(pr)
                els.append(C({"kind": S(kind), "template": S(tmpl), "weight": I(e["weight"]), "projection": S(proj),
                              "processors": S(pr)}))
            pools.append(C({"name": S(name), "fallback": S(pj.get("fallback", "minecraft:empty")), "elements": L(els)}))
    proc_lists = []
    for pr in sorted(procs):
        path = os.path.join(data, "worldgen", "processor_list", pr.replace("minecraft:", "") + ".json")
        proc_lists.append(C({"name": S(pr), "rules": L(convert_processors(path))}))
    templates = []
    for name, info in pieces:
        js = [C({"pos": L([I(x) for x in j["pos"]]), "front": S(j["front"]), "top": S(j["top"]), "name": S(j["name"]),
                 "target": S(j["target"]), "pool": S(j["pool"]), "joint": S(j["joint"])}) for j in info["jigsaws"]]
        templates.append(C({"name": S(name), "size": L([I(x) for x in info["size"]]), "jigsaws": L(js)}))
    save_nbt(os.path.join(ASSETS, "structures", OUT, "jigsaw.nbt"),
             C({"templates": L(templates), "pools": L(pools), "processors": L(proc_lists)}))
    ldir = os.path.join(data, "loot_tables", "chests", "village")
    n = 0
    for f in sorted(os.listdir(ldir)):
        write_json("loot_tables/chests/village/" + f, convert_loot(os.path.join(ldir, f), stats))
        n += 1
    print("pieces: %d, pools: %d, processor lists: %d, loot tables: %d" % (len(pieces), len(pools), len(proc_lists), n))
    print("blocks: %d, unknown: %s" % (stats.get("blocks", 0), sorted(stats.get("unknown", []))))
    print("entities: %s; left out: %s" % (stats.get("entities"), sorted(stats.get("entities left out", []))))
    print("loot items left out: %s" % sorted(stats.get("loot items left out", [])))
    print("property values Aero's blocks don't have: %s" % sorted(BAD_VALUES))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/home/claude/misode/mcmeta/data/minecraft",
         sys.argv[2] if len(sys.argv) > 2 else "/home/claude/packs/data1201/data/minecraft")
