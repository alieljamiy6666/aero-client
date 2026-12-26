#!/usr/bin/env python3
"""Aero Client (Minecraft 1.20 batch 16): 1.20.1's advancements in 1.12's format.

Reads 1.20.1's advancement JSONs (data/minecraft/advancements, from misode's mcmeta) and its tags, and writes
every advancement (but the recipe ones) as 1.12 reads them, into assets/minecraft/advancements, with the index
(advancements.json) Eaglercraft needs. 1.12's triggers and predicates take what they can: items, entities,
biomes, structures, effects, damage. A 1.20 "any of a tag" or "any of these items" becomes one criterion per
item, any of which counts (the criterion's place in the requirements). The criteria 1.12 can't express (1.20's
item_used_on_block, target_hit, using_item, killed_by_crossbow, ...) use the client's "aero:event" trigger,
which the game fires by name where 1.20 fires its trigger (see AeroEventTrigger).

    python3 convert_advancements.py <1.20 data/minecraft> <assets/minecraft>
"""
import json
import os
import sys

# 1.20 item ids 1.12 calls something else (id, data)
ITEMS = {"carved_pumpkin": ("pumpkin", 0), "cod": ("fish", 0), "salmon": ("fish", 1), "tropical_fish": ("fish", 2),
         "pufferfish": ("fish", 3), "cooked_cod": ("cooked_fish", 0), "cooked_salmon": ("cooked_fish", 1),
         "dragon_head": ("skull", 5), "enchanted_golden_apple": ("golden_apple", 1), "golden_apple": ("golden_apple", 0), "grass_block": ("grass", 0),
         "melon_slice": ("melon", 0), "nether_bricks": ("nether_brick", 0), "note_block": ("noteblock", 0),
         "oak_boat": ("boat", 0), "red_bed": ("bed", 14), "red_nether_bricks": ("red_nether_brick", 0),
         "white_banner": ("banner", 15), "wither_skeleton_skull": ("skull", 1), "cobblestone": ("cobblestone", 0)}
# 1.20 entity ids 1.12 calls something else
ENTITIES = {"zombified_piglin": "zombie_pigman", "iron_golem": "villager_golem", "snow_golem": "snowman",
            "evoker": "evocation_illager", "vindicator": "vindication_illager", "illusioner": "illusion_illager"}
# 1.20 biomes -> the biomes that are them here (any of which counts)
BIOMES = {
    "plains": ["plains"], "sunflower_plains": ["mutated_plains"], "desert": ["desert", "desert_hills", "mutated_desert"],
    "windswept_hills": ["extreme_hills", "smaller_extreme_hills"],
    "windswept_gravelly_hills": ["mutated_extreme_hills", "mutated_extreme_hills_with_trees"],
    "windswept_forest": ["extreme_hills_with_trees"], "forest": ["forest", "forest_hills"], "flower_forest": ["mutated_forest"],
    "taiga": ["taiga", "taiga_hills", "mutated_taiga"], "snowy_taiga": ["taiga_cold", "taiga_cold_hills", "mutated_taiga_cold"],
    "old_growth_pine_taiga": ["redwood_taiga", "redwood_taiga_hills"],
    "old_growth_spruce_taiga": ["mutated_redwood_taiga", "mutated_redwood_taiga_hills"],
    "swamp": ["swampland", "mutated_swampland"], "mangrove_swamp": ["mangrove_swamp"], "river": ["river"],
    "frozen_river": ["frozen_river"], "snowy_plains": ["ice_flats", "ice_mountains"], "ice_spikes": ["mutated_ice_flats"],
    "beach": ["beaches"], "snowy_beach": ["cold_beach"], "stony_shore": ["stone_beach"],
    "mushroom_fields": ["mushroom_island", "mushroom_island_shore"], "jungle": ["jungle", "jungle_hills", "mutated_jungle"],
    "sparse_jungle": ["jungle_edge", "mutated_jungle_edge"], "bamboo_jungle": ["bamboo_jungle", "bamboo_jungle_hills"],
    "birch_forest": ["birch_forest", "birch_forest_hills"],
    "old_growth_birch_forest": ["mutated_birch_forest", "mutated_birch_forest_hills"],
    "dark_forest": ["roofed_forest", "mutated_roofed_forest"], "savanna": ["savanna"], "savanna_plateau": ["savanna_rock"],
    "windswept_savanna": ["mutated_savanna", "mutated_savanna_rock"],
    "badlands": ["mesa", "mesa_clear_rock", "mutated_mesa_clear_rock"], "wooded_badlands": ["mesa_rock", "mutated_mesa_rock"],
    "eroded_badlands": ["mutated_mesa"], "ocean": ["ocean"], "deep_ocean": ["deep_ocean"], "frozen_ocean": ["frozen_ocean"],
    "nether_wastes": ["hell"], "the_end": ["sky"]}
for same in ["deep_frozen_ocean", "cold_ocean", "deep_cold_ocean", "lukewarm_ocean", "deep_lukewarm_ocean", "warm_ocean",
             "meadow", "grove", "snowy_slopes", "jagged_peaks", "frozen_peaks", "stony_peaks", "cherry_grove", "lush_caves",
             "dripstone_caves", "deep_dark", "soul_sand_valley", "crimson_forest", "warped_forest", "basalt_deltas",
             "small_end_islands", "end_midlands", "end_highlands", "end_barrens"]:
    BIOMES[same] = [same]
# 1.20 structures -> 1.12's structure names (LocationPredicate "feature")
STRUCTURES = {"fortress": "Fortress", "end_city": "EndCity", "bastion_remnant": "Bastion", "stronghold": "Stronghold",
              "monument": "Monument", "mansion": "Mansion"}
DIMENSIONS = {"overworld": "overworld", "the_nether": "the_nether", "the_end": "the_end"}


def strip(i):
    return i[10:] if i.startswith("minecraft:") else i


class Unhandled(Exception):
    pass


class Converter:
    def __init__(self, data):
        self.data = data
        self.tags = {}

    def tag(self, kind, name):
        """A 1.20 tag's ids (nested tags expanded)."""
        key = (kind, strip(name))
        if key not in self.tags:
            p = os.path.join(self.data, "tags", kind, strip(name) + ".json")
            out = []
            for v in json.load(open(p))["values"]:
                v = v if isinstance(v, str) else v["id"]
                out += self.tag(kind, v[1:]) if v.startswith("#") else [strip(v)]
            self.tags[key] = out
        return self.tags[key]

    # ---- items
    def item112(self, i):
        i = strip(i)
        if i in ITEMS:
            n, d = ITEMS[i]
            return {"item": "minecraft:" + n, "data": d}
        return {"item": "minecraft:" + i}

    def item_alternatives(self, pred):
        """A 1.20 item predicate -> 1.12 item predicates, any of which matches."""
        pred = dict(pred)
        ids = []
        if "items" in pred:
            ids = pred.pop("items")
        elif "tag" in pred:
            ids = self.tag("items", pred.pop("tag"))
        extra = {}
        for k in list(pred):
            if k in ("count", "durability", "potion", "nbt", "enchantments"):
                extra[k] = pred.pop(k)
        if pred:
            raise Unhandled("item predicate " + json.dumps(pred))
        if not ids:
            return [extra] if extra else [{}]
        return [dict(self.item112(i), **extra) for i in ids]

    # ---- entities
    def entity_list(self, conds):
        """A 1.20 entity condition list -> the predicate dict inside (one entity_properties, 'this')."""
        if isinstance(conds, dict):
            return conds
        if len(conds) != 1 or conds[0].get("condition") != "minecraft:entity_properties":
            raise Unhandled("entity conditions " + json.dumps(conds)[:200])
        return conds[0]["predicate"]

    def entity_alternatives(self, pred):
        """A 1.20 entity predicate -> 1.12 entity predicates, any of which matches."""
        pred = dict(pred)
        out = {}
        types = [None]
        if "type" in pred:
            t = pred.pop("type")
            types = self.tag("entity_types", t[1:]) if t.startswith("#") else [strip(t)]
        if "distance" in pred:
            out["distance"] = pred.pop("distance")
        if "location" in pred:
            alts = self.location_alternatives(pred.pop("location"))
            if len(alts) != 1:
                raise Unhandled("entity location with alternatives")
            out["location"] = alts[0]
        if "effects" in pred:
            out["effects"] = {"minecraft:" + strip(k): v for k, v in pred.pop("effects").items()}
        if "nbt" in pred:
            out["nbt"] = pred.pop("nbt")
        if pred:
            raise Unhandled("entity predicate " + json.dumps(pred)[:200])
        res = []
        for t in types:
            e = dict(out)
            if t is not None:
                e["type"] = "minecraft:" + ENTITIES.get(t, t)
            res.append(e)
        return res

    # ---- locations
    def location_alternatives(self, loc):
        loc = dict(loc)
        out = {}
        biomes = [None]
        if "biome" in loc:
            biomes = BIOMES[strip(loc.pop("biome"))]
        if "structure" in loc:
            out["feature"] = STRUCTURES[strip(loc.pop("structure"))]
        if "dimension" in loc:
            out["dimension"] = DIMENSIONS[strip(loc.pop("dimension"))]
        if "position" in loc:
            out["position"] = loc.pop("position")
        if loc:
            raise Unhandled("location " + json.dumps(loc))
        res = []
        for b in biomes:
            l = dict(out)
            if b:
                l["biome"] = "minecraft:" + b
            res.append(l)
        return res

    # ---- damage
    def damage_source(self, t):
        t = dict(t)
        out = {}
        for tag in t.pop("tags", []):
            key = {"minecraft:is_projectile": "is_projectile", "minecraft:is_explosion": "is_explosion",
                   "minecraft:is_fire": "is_fire", "minecraft:bypasses_armor": "bypasses_armor"}.get(tag["id"])
            if not key:
                raise Unhandled("damage tag " + tag["id"])
            out[key] = tag["expected"]
        alts = [out]
        for k in ("direct_entity", "source_entity"):
            if k in t:
                es = self.entity_alternatives(t.pop(k))
                alts = [dict(a, **{k: e}) for a in alts for e in es]
        if t:
            raise Unhandled("damage source " + json.dumps(t))
        return alts

    def damage_alternatives(self, d):
        d = dict(d)
        out = {}
        for k in ("blocked", "dealt", "taken"):
            if k in d:
                out[k] = d.pop(k)
        alts = [out]
        if "type" in d:
            alts = [dict(out, type=s) for s in self.damage_source(d.pop("type"))]
        if d:
            raise Unhandled("damage " + json.dumps(d))
        return alts

    # ---- criteria
    def criterion(self, c):
        """A 1.20 criterion -> 1.12 criteria, any of which counts."""
        t = strip(c["trigger"])
        cond = dict(c.get("conditions", {}))
        if "player" in cond and t != "location":
            raise Unhandled("player conditions on " + t)

        def one(trigger, conditions=None):
            j = {"trigger": "minecraft:" + trigger}
            if conditions:
                j["conditions"] = conditions
            return j

        if t in ("impossible", "tick", "enchanted_item", "slept_in_bed", "cured_zombie_villager", "brewed_potion",
                 "used_ender_eye", "levitation", "nether_travel", "construct_beacon", "recipe_unlocked") and not (
                set(cond) - {"distance", "level", "duration"}):
            return [one(t, cond)]
        if t == "inventory_changed":
            preds = cond.pop("items")
            if cond:
                raise Unhandled("inventory conditions " + json.dumps(cond))
            combos = [[]]
            for p in preds:
                combos = [c0 + [a] for c0 in combos for a in self.item_alternatives(p)]
            if len(combos) > 40:
                raise Unhandled("too many inventory combinations")
            return [one(t, {"items": c0}) for c0 in combos]
        if t in ("consume_item", "used_totem", "villager_trade", "item_durability_changed"):
            if t == "villager_trade" and not cond:
                return [one(t)]
            extra = {k: cond.pop(k) for k in ("delta", "durability") if k in cond}
            if not cond:
                return [one(t, extra or None)]
            if set(cond) != {"item"}:
                raise Unhandled(t + " " + json.dumps(cond))
            return [one(t, dict(extra, item=a)) for a in self.item_alternatives(cond["item"])]
        if t in ("player_killed_entity", "entity_killed_player", "summoned_entity", "tame_animal"):
            if not cond:
                return [one(t)]
            killing = cond.pop("killing_blow", None)
            alts = [{}]
            if "entity" in cond:
                alts = [{"entity": e} for e in self.entity_alternatives(self.entity_list(cond.pop("entity")))]
            if killing:
                alts = [dict(a, killing_blow=k) for a in alts for k in self.damage_source(killing)]
            if cond:
                raise Unhandled(t + " " + json.dumps(cond))
            return [one(t, a or None) for a in alts]
        if t == "bred_animals":
            if not cond or set(cond) - {"child", "parent", "partner"}:
                if cond:
                    raise Unhandled("bred " + json.dumps(cond))
                return [one(t)]
            alts = [{}]
            for k in ("parent", "partner", "child"):
                if k in cond:
                    es = self.entity_alternatives(self.entity_list(cond[k]))
                    alts = [dict(a, **{k: e}) for a in alts for e in es]
            return [one(t, a) for a in alts]
        if t in ("player_hurt_entity", "entity_hurt_player"):
            if not cond:
                return [one(t)]
            alts = [{}]
            if "damage" in cond:
                alts = [{"damage": d} for d in self.damage_alternatives(cond.pop("damage"))]
            if "entity" in cond:
                es = self.entity_alternatives(self.entity_list(cond.pop("entity")))
                alts = [dict(a, entity=e) for a in alts for e in es]
            if cond:
                raise Unhandled(t + " " + json.dumps(cond))
            return [one(t, a) for a in alts]
        if t == "location":
            if not cond:
                return [one(t)]
            pred = self.entity_list(cond.pop("player"))
            if cond or set(pred) != {"location"}:
                raise Unhandled("location " + json.dumps(pred))
            return [one(t, l) for l in self.location_alternatives(pred["location"])]
        if t == "changed_dimension":
            return [one(t, {k: DIMENSIONS[strip(v)] for k, v in cond.items()} or None)]
        if t == "enter_block":
            if set(cond) != {"block"}:
                raise Unhandled("enter_block " + json.dumps(cond))
            return [one(t, {"block": cond["block"]})]
        if t == "placed_block":
            loc = cond.pop("location", [])
            if cond or len(loc) != 1 or loc[0].get("condition") != "minecraft:block_state_property" or set(loc[0]) != {
                    "condition", "block"}:
                raise Unhandled("placed_block " + json.dumps(loc))
            return [one(t, {"block": loc[0]["block"]})]
        if t == "effects_changed":
            if set(cond) != {"effects"}:
                raise Unhandled("effects " + json.dumps(cond))
            return [one(t, {"effects": {"minecraft:" + strip(k): v for k, v in cond["effects"].items()}})]
        # 1.20 triggers 1.12 hasn't: by name
        if t == "player_generates_container_loot" and set(cond) == {"loot_table"}:
            return [event("loot:" + strip(cond["loot_table"]))]
        if t == "filled_bucket" and set(cond) == {"item"}:
            return [event("filled_bucket:" + strip(a["item"])) for a in self.item_alternatives(cond["item"])]
        if t == "fishing_rod_hooked" and set(cond) == {"item"}:
            return [event("fished:" + strip(i)) for i in cond["item"]["items"]]
        if t == "recipe_crafted" and set(cond) == {"recipe_id"}:
            return [event("crafted:" + strip(cond["recipe_id"]))]
        if t == "tame_animal":
            pass
        raise Unhandled("trigger " + t + " " + json.dumps(cond)[:200])


def event(name):
    return {"trigger": "aero:event", "conditions": {"event": name}}


def ev(path, *names):
    """Criteria for an advancement whose criteria are all events: name -> event '<path>' or '<path>:<name>'."""
    if len(names) == 0:
        return {path.split("/")[1]: event(path)}
    return {n: event(path + ":" + n) for n in names}


# The criteria 1.12 can't express: fired by name by the game (where 1.20 fires its trigger)
OVERRIDES = {
    "adventure/arbalistic": ev("adventure/arbalistic"),
    "adventure/avoid_vibration": ev("adventure/avoid_vibration"),
    "adventure/bullseye": ev("adventure/bullseye"),
    "adventure/craft_decorated_pot_using_only_sherds": ev("adventure/craft_decorated_pot_using_only_sherds"),
    "adventure/fall_from_world_height": ev("adventure/fall_from_world_height"),
    "adventure/hero_of_the_village": ev("adventure/hero_of_the_village"),
    "adventure/honey_block_slide": ev("adventure/honey_block_slide"),
    "adventure/kill_mob_near_sculk_catalyst": ev("adventure/kill_mob_near_sculk_catalyst"),
    "adventure/lightning_rod_with_villager_no_fire": ev("adventure/lightning_rod_with_villager_no_fire"),
    "adventure/ol_betsy": ev("adventure/ol_betsy"),
    "adventure/play_jukebox_in_meadows": ev("adventure/play_jukebox_in_meadows"),
    "adventure/read_power_of_chiseled_bookshelf": ev("adventure/read_power_of_chiseled_bookshelf", "chiseled_bookshelf", "comparator"),
    "adventure/spyglass_at_dragon": ev("adventure/spyglass_at_dragon"),
    "adventure/spyglass_at_ghast": ev("adventure/spyglass_at_ghast"),
    "adventure/spyglass_at_parrot": ev("adventure/spyglass_at_parrot"),
    "adventure/trade_at_world_height": ev("adventure/trade_at_world_height"),
    "adventure/two_birds_one_arrow": ev("adventure/two_birds_one_arrow"),
    "adventure/very_very_frightening": ev("adventure/very_very_frightening"),
    "adventure/voluntary_exile": ev("adventure/voluntary_exile"),
    "adventure/walk_on_powder_snow_with_leather_boots": ev("adventure/walk_on_powder_snow_with_leather_boots"),
    "adventure/whos_the_pillager_now": ev("adventure/whos_the_pillager_now"),
    "husbandry/allay_deliver_cake_to_note_block": ev("husbandry/allay_deliver_cake_to_note_block"),
    "husbandry/allay_deliver_item_to_player": ev("husbandry/allay_deliver_item_to_player"),
    "husbandry/feed_snifflet": ev("husbandry/feed_snifflet"),
    "husbandry/kill_axolotl_target": ev("husbandry/kill_axolotl_target"),
    "husbandry/make_a_sign_glow": ev("husbandry/make_a_sign_glow"),
    "husbandry/ride_a_boat_with_a_goat": ev("husbandry/ride_a_boat_with_a_goat"),
    "husbandry/safely_harvest_honey": ev("husbandry/safely_harvest_honey"),
    "husbandry/silk_touch_nest": ev("husbandry/silk_touch_nest"),
    "husbandry/wax_off": ev("husbandry/wax_off"),
    "husbandry/wax_on": ev("husbandry/wax_on"),
    "nether/charge_respawn_anchor": ev("nether/charge_respawn_anchor"),
    "nether/distract_piglin": ev("nether/distract_piglin", "distract_piglin", "distract_piglin_directly"),
    "nether/ride_strider_in_overworld_lava": ev("nether/ride_strider_in_overworld_lava"),
    "nether/use_lodestone": ev("nether/use_lodestone"),
    # 1.12's item_durability_changed (the fungus on a stick only wears while riding a strider)
    "nether/ride_strider": {"used_warped_fungus_on_a_stick": {"trigger": "minecraft:item_durability_changed", "conditions": {
        "item": {"item": "minecraft:warped_fungus_on_a_stick"}}}},
}


def per_criterion_event(path, name, c):
    """Criteria of 1.20 kinds converted by name, criterion by criterion."""
    t = strip(c["trigger"])
    cond = c.get("conditions", {})
    if t == "tame_animal" and "entity" in cond:
        p = Converter.entity_list(None, cond["entity"])
        if "type_specific" in p and p["type_specific"].get("type") == "cat":
            return [event("tame_cat:" + strip(p["type_specific"]["variant"]))]
    if t == "player_interacted_with_entity" and path == "husbandry/leash_all_frog_variants":
        p = Converter.entity_list(None, cond["entity"])
        return [event("leash_frog:" + strip(p["type_specific"]["variant"]))]
    return None


def convert(data, out_dir):
    src = os.path.join(data, "advancements")
    conv = Converter(data)
    written = []
    report = {"events": set()}
    for d, _, fs in os.walk(src):
        rel_dir = os.path.relpath(d, src)
        if rel_dir.startswith("recipes"):
            continue
        for f in sorted(fs):
            path = (rel_dir + "/" + f[:-5]).lstrip("./")
            j = json.load(open(os.path.join(d, f)))
            out = {}
            if "display" in j:
                disp = dict(j["display"])
                icon = dict(disp["icon"])
                icon112 = conv.item112(icon.pop("item"))
                if "nbt" in icon:
                    nbt = icon.pop("nbt")
                    if "BlockEntityTag:" in nbt:
                        # (1.12 banners: just the patterns; 1.20's display name is JSON 1.12's NBT reader can't read)
                        i0 = nbt.index("BlockEntityTag:") + len("BlockEntityTag:")
                        depth, i1 = 0, i0
                        while True:
                            depth += {"{": 1, "}": -1}.get(nbt[i1], 0)
                            i1 += 1
                            if depth == 0:
                                break
                        nbt = "{BlockEntityTag:" + nbt[i0:i1] + "}"
                    icon112["nbt"] = nbt
                disp["icon"] = icon112
                out["display"] = disp
            if "parent" in j:
                out["parent"] = j["parent"]
            if j.get("rewards"):
                r = {k: v for k, v in j["rewards"].items() if k in ("experience", "loot", "function")}
                if r:
                    out["rewards"] = r
            reqs = j.get("requirements") or [[n] for n in j["criteria"]]
            criteria = {}
            if path in OVERRIDES:
                criteria = OVERRIDES[path]
                new_reqs = [[n for n in criteria]] if len(criteria) > 1 and path in (
                    "adventure/read_power_of_chiseled_bookshelf", "nether/distract_piglin") else [[n] for n in criteria]
                reqs = new_reqs
            else:
                for name, c in j["criteria"].items():
                    alts = per_criterion_event(path, name, c) or conv.criterion(c)
                    names = [name] + ["%s#%d" % (name, i) for i in range(1, len(alts))]
                    for n, a in zip(names, alts):
                        criteria[n] = a
                    reqs = [[x for r in group for x in (names if r == name else [r])] for group in reqs]
            for c in criteria.values():
                if c["trigger"] == "aero:event":
                    report["events"].add(c["conditions"]["event"])
            out["criteria"] = criteria
            out["requirements"] = reqs
            p = os.path.join(out_dir, "advancements", path + ".json")
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, "w") as fo:
                json.dump(out, fo, indent=2)
            written.append(path)
    # 1.16 turned "break a diamond hoe" into "obtain a netherite hoe"
    old = os.path.join(out_dir, "advancements", "husbandry", "break_diamond_hoe.json")
    if os.path.exists(old):
        os.remove(old)
    # the index Eaglercraft loads them by: its recipe advancements kept, the others 1.20's
    ip = os.path.join(out_dir, "advancements", "advancements.json")
    old_idx = json.load(open(ip)) if os.path.exists(ip) else {}
    idx = {k: v for k, v in old_idx.items() if k.startswith("advancements/recipes/")}
    idx.update({"advancements/%s.json" % p: {} for p in written})
    with open(ip, "w") as fo:
        json.dump(dict(sorted(idx.items())), fo, indent=2)
    return written, report


if __name__ == "__main__":
    w, rep = convert(sys.argv[1], sys.argv[2])
    print(len(w), "advancements;", len(rep["events"]), "events")
    for e in sorted(rep["events"]):
        print("  " + e)
