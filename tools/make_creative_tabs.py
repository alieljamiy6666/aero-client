#!/usr/bin/env python3
"""Aero Client (Minecraft 1.20 batch 17, part 3): 1.20's creative inventory tabs.

Writes assets/minecraft/aero/creative_tabs.json: each tab's id, icon and its items in 1.20's order, by their 1.20
names. Words that start with "#" are groups the game fills in itself (potions, enchanted books, spawn eggs...).
Items this version doesn't have are skipped by the game; items no tab names go to the tab their 1.12 tab maps to.
"""
import json
import os
import sys

COLORS = ["white", "light_gray", "gray", "black", "brown", "red", "orange", "yellow", "lime", "green", "cyan",
          "light_blue", "blue", "purple", "magenta", "pink"]
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry"]


def wood_building(w):
    return [w + "_log", w + "_wood", "stripped_" + w + "_log", "stripped_" + w + "_wood", w + "_planks", w + "_stairs",
            w + "_slab", w + "_fence", w + "_fence_gate", w + "_door", w + "_trapdoor", w + "_pressure_plate",
            w + "_button"]


def nether_wood_building(w):
    return [w + "_stem", w + "_hyphae", "stripped_" + w + "_stem", "stripped_" + w + "_hyphae", w + "_planks",
            w + "_stairs", w + "_slab", w + "_fence", w + "_fence_gate", w + "_door", w + "_trapdoor",
            w + "_pressure_plate", w + "_button"]


def stone_set(b, walls=True, plate=False):
    l = [b, b + "_stairs", b + "_slab"]
    if walls:
        l.append(b + "_wall")
    return l


def bricks(b):
    return [b + "_stairs", b + "_slab", b + "_wall"]


def copper():
    l = []
    for waxed in ("", "waxed_"):
        for st in ("", "exposed_", "weathered_", "oxidized_"):
            block = waxed + (st + "copper" if st else "copper_block")
            l += [block, waxed + st + "cut_copper", waxed + st + "cut_copper_stairs", waxed + st + "cut_copper_slab"]
    return l


BUILDING = []
for w in WOODS:
    BUILDING += wood_building(w)
BUILDING += ["bamboo_block", "stripped_bamboo_block", "bamboo_planks", "bamboo_mosaic", "bamboo_stairs",
             "bamboo_mosaic_stairs", "bamboo_slab", "bamboo_mosaic_slab", "bamboo_fence", "bamboo_fence_gate",
             "bamboo_door", "bamboo_trapdoor", "bamboo_pressure_plate", "bamboo_button"]
BUILDING += nether_wood_building("crimson") + nether_wood_building("warped")
BUILDING += ["stone", "stone_stairs", "stone_slab", "stone_pressure_plate", "stone_button",
             "cobblestone", "cobblestone_stairs", "cobblestone_slab", "cobblestone_wall",
             "mossy_cobblestone", "mossy_cobblestone_stairs", "mossy_cobblestone_slab", "mossy_cobblestone_wall",
             "smooth_stone", "smooth_stone_slab",
             "stone_bricks", "cracked_stone_bricks", "stone_brick_stairs", "stone_brick_slab", "stone_brick_wall",
             "chiseled_stone_bricks",
             "mossy_stone_bricks", "mossy_stone_brick_stairs", "mossy_stone_brick_slab", "mossy_stone_brick_wall",
             "granite", "granite_stairs", "granite_slab", "granite_wall",
             "polished_granite", "polished_granite_stairs", "polished_granite_slab",
             "diorite", "diorite_stairs", "diorite_slab", "diorite_wall",
             "polished_diorite", "polished_diorite_stairs", "polished_diorite_slab",
             "andesite", "andesite_stairs", "andesite_slab", "andesite_wall",
             "polished_andesite", "polished_andesite_stairs", "polished_andesite_slab",
             "deepslate", "cobbled_deepslate", "cobbled_deepslate_stairs", "cobbled_deepslate_slab",
             "cobbled_deepslate_wall", "chiseled_deepslate",
             "polished_deepslate", "polished_deepslate_stairs", "polished_deepslate_slab", "polished_deepslate_wall",
             "deepslate_bricks", "cracked_deepslate_bricks", "deepslate_brick_stairs", "deepslate_brick_slab",
             "deepslate_brick_wall",
             "deepslate_tiles", "cracked_deepslate_tiles", "deepslate_tile_stairs", "deepslate_tile_slab",
             "deepslate_tile_wall", "reinforced_deepslate",
             "bricks", "brick_stairs", "brick_slab", "brick_wall",
             "packed_mud", "mud_bricks", "mud_brick_stairs", "mud_brick_slab", "mud_brick_wall",
             "sandstone", "sandstone_stairs", "sandstone_slab", "sandstone_wall", "chiseled_sandstone",
             "smooth_sandstone", "smooth_sandstone_stairs", "smooth_sandstone_slab", "cut_sandstone",
             "cut_sandstone_slab",
             "red_sandstone", "red_sandstone_stairs", "red_sandstone_slab", "red_sandstone_wall",
             "chiseled_red_sandstone", "smooth_red_sandstone", "smooth_red_sandstone_stairs",
             "smooth_red_sandstone_slab", "cut_red_sandstone", "cut_red_sandstone_slab",
             "sea_lantern",
             "prismarine", "prismarine_stairs", "prismarine_slab", "prismarine_wall",
             "prismarine_bricks", "prismarine_brick_stairs", "prismarine_brick_slab",
             "dark_prismarine", "dark_prismarine_stairs", "dark_prismarine_slab",
             "netherrack", "nether_bricks", "cracked_nether_bricks", "nether_brick_stairs", "nether_brick_slab",
             "nether_brick_wall", "nether_brick_fence", "chiseled_nether_bricks",
             "red_nether_bricks", "red_nether_brick_stairs", "red_nether_brick_slab", "red_nether_brick_wall",
             "basalt", "smooth_basalt", "polished_basalt",
             "blackstone", "gilded_blackstone", "blackstone_stairs", "blackstone_slab", "blackstone_wall",
             "chiseled_polished_blackstone", "polished_blackstone", "polished_blackstone_stairs",
             "polished_blackstone_slab", "polished_blackstone_wall", "polished_blackstone_pressure_plate",
             "polished_blackstone_button", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks",
             "polished_blackstone_brick_stairs", "polished_blackstone_brick_slab", "polished_blackstone_brick_wall",
             "end_stone", "end_stone_bricks", "end_stone_brick_stairs", "end_stone_brick_slab",
             "end_stone_brick_wall",
             "purpur_block", "purpur_pillar", "purpur_stairs", "purpur_slab",
             "coal_block", "iron_block", "iron_bars", "iron_door", "iron_trapdoor", "heavy_weighted_pressure_plate",
             "chain", "gold_block", "light_weighted_pressure_plate", "redstone_block", "emerald_block", "lapis_block",
             "diamond_block", "netherite_block",
             "quartz_block", "chiseled_quartz_block", "quartz_pillar", "quartz_stairs", "quartz_slab", "smooth_quartz",
             "smooth_quartz_stairs", "smooth_quartz_slab", "quartz_bricks",
             "amethyst_block"]
BUILDING += copper()

COLORED = ([c + "_wool" for c in COLORS] + [c + "_carpet" for c in COLORS] + ["terracotta"]
           + [c + "_terracotta" for c in COLORS] + [c + "_concrete" for c in COLORS]
           + [c + "_concrete_powder" for c in COLORS] + [c + "_glazed_terracotta" for c in COLORS]
           + ["glass", "tinted_glass"] + [c + "_stained_glass" for c in COLORS] + ["glass_pane"]
           + [c + "_stained_glass_pane" for c in COLORS] + ["shulker_box"] + [c + "_shulker_box" for c in COLORS]
           + [c + "_bed" for c in COLORS] + ["candle"] + [c + "_candle" for c in COLORS]
           + [c + "_banner" for c in COLORS])

NATURAL = ["grass_block", "podzol", "mycelium", "dirt_path", "dirt", "coarse_dirt", "rooted_dirt", "farmland", "mud",
           "clay", "gravel", "sand", "sandstone", "red_sand", "red_sandstone", "ice", "packed_ice", "blue_ice",
           "snow_block", "snow", "moss_block", "moss_carpet", "stone", "deepslate", "granite", "diorite", "andesite",
           "calcite", "tuff", "dripstone_block", "pointed_dripstone", "prismarine", "magma_block", "obsidian",
           "crying_obsidian", "netherrack", "crimson_nylium", "warped_nylium", "soul_sand", "soul_soil",
           "bone_block", "blackstone", "basalt", "smooth_basalt", "end_stone",
           "coal_ore", "deepslate_coal_ore", "iron_ore", "deepslate_iron_ore", "copper_ore", "deepslate_copper_ore",
           "gold_ore", "deepslate_gold_ore", "redstone_ore", "deepslate_redstone_ore", "emerald_ore",
           "deepslate_emerald_ore", "lapis_ore", "deepslate_lapis_ore", "diamond_ore", "deepslate_diamond_ore",
           "nether_gold_ore", "nether_quartz_ore", "ancient_debris", "raw_iron_block", "raw_copper_block",
           "raw_gold_block", "glowstone", "amethyst_block", "budding_amethyst", "small_amethyst_bud",
           "medium_amethyst_bud", "large_amethyst_bud", "amethyst_cluster",
           "oak_log", "spruce_log", "birch_log", "jungle_log", "acacia_log", "dark_oak_log", "mangrove_log",
           "mangrove_roots", "muddy_mangrove_roots", "cherry_log", "mushroom_stem", "crimson_stem", "warped_stem",
           "oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves", "acacia_leaves", "dark_oak_leaves",
           "mangrove_leaves", "cherry_leaves", "azalea_leaves", "flowering_azalea_leaves",
           "brown_mushroom_block", "red_mushroom_block", "nether_wart_block", "warped_wart_block", "shroomlight",
           "oak_sapling", "spruce_sapling", "birch_sapling", "jungle_sapling", "acacia_sapling", "dark_oak_sapling",
           "mangrove_propagule", "cherry_sapling", "azalea", "flowering_azalea", "brown_mushroom", "red_mushroom",
           "crimson_fungus", "warped_fungus", "grass", "fern", "dead_bush", "dandelion", "poppy", "blue_orchid",
           "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy",
           "cornflower", "lily_of_the_valley", "torchflower", "wither_rose", "pink_petals", "spore_blossom",
           "bamboo", "sugar_cane", "cactus", "crimson_roots", "warped_roots", "nether_sprouts", "weeping_vines",
           "twisting_vines", "vine", "tall_grass", "large_fern", "sunflower", "lilac", "rose_bush", "peony",
           "pitcher_plant", "big_dripleaf", "small_dripleaf", "chorus_plant", "chorus_flower", "glow_lichen",
           "hanging_roots", "frogspawn", "turtle_egg", "sniffer_egg",
           "wheat_seeds", "cocoa_beans", "pumpkin_seeds", "melon_seeds", "beetroot_seeds", "torchflower_seeds",
           "pitcher_pod", "glow_berries", "sweet_berries", "nether_wart", "lily_pad", "seagrass", "sea_pickle",
           "kelp", "dried_kelp_block",
           "tube_coral_block", "brain_coral_block", "bubble_coral_block", "fire_coral_block", "horn_coral_block",
           "dead_tube_coral_block", "dead_brain_coral_block", "dead_bubble_coral_block", "dead_fire_coral_block",
           "dead_horn_coral_block", "tube_coral", "brain_coral", "bubble_coral", "fire_coral", "horn_coral",
           "dead_tube_coral", "dead_brain_coral", "dead_bubble_coral", "dead_fire_coral", "dead_horn_coral",
           "tube_coral_fan", "brain_coral_fan", "bubble_coral_fan", "fire_coral_fan", "horn_coral_fan",
           "dead_tube_coral_fan", "dead_brain_coral_fan", "dead_bubble_coral_fan", "dead_fire_coral_fan",
           "dead_horn_coral_fan", "sponge", "wet_sponge", "melon", "pumpkin", "carved_pumpkin", "jack_o_lantern",
           "hay_block", "bee_nest", "honeycomb_block", "slime_block", "honey_block", "ochre_froglight",
           "verdant_froglight", "pearlescent_froglight", "sculk", "sculk_vein", "sculk_catalyst", "sculk_shrieker",
           "sculk_sensor", "cobweb", "bedrock"]

FUNCTIONAL = ["torch", "soul_torch", "redstone_torch", "lantern", "soul_lantern", "chain", "end_rod", "sea_lantern",
              "redstone_lamp", "glowstone", "shroomlight", "ochre_froglight", "verdant_froglight",
              "pearlescent_froglight", "crying_obsidian", "glow_lichen", "magma_block", "crafting_table",
              "stonecutter", "cartography_table", "fletching_table", "smithing_table", "grindstone", "loom",
              "furnace", "smoker", "blast_furnace", "campfire", "soul_campfire", "anvil", "chipped_anvil",
              "damaged_anvil", "composter", "note_block", "jukebox", "enchanting_table", "end_crystal",
              "brewing_stand", "cauldron", "bell", "beacon", "conduit", "lodestone", "ladder", "scaffolding",
              "bee_nest", "beehive", "suspicious_sand", "suspicious_gravel", "lightning_rod", "flower_pot",
              "decorated_pot", "armor_stand", "item_frame", "glow_item_frame", "painting",
              "bookshelf", "chiseled_bookshelf", "lectern", "tinted_glass"]
for w in WOODS + ["bamboo", "crimson", "warped"]:
    FUNCTIONAL += [w + "_sign", w + "_hanging_sign"]
FUNCTIONAL += (["chest", "barrel", "ender_chest", "shulker_box"] + [c + "_shulker_box" for c in COLORS]
               + ["respawn_anchor"] + [c + "_bed" for c in COLORS] + ["candle"] + [c + "_candle" for c in COLORS]
               + [c + "_banner" for c in COLORS] + ["#ominous_banner"]
               + ["skeleton_skull", "wither_skeleton_skull", "player_head", "zombie_head", "creeper_head",
                  "piglin_head", "dragon_head", "dragon_egg", "end_portal_frame", "ender_eye", "infested_stone",
                  "infested_cobblestone", "infested_stone_bricks", "infested_mossy_stone_bricks",
                  "infested_cracked_stone_bricks", "infested_chiseled_stone_bricks", "infested_deepslate"])

REDSTONE = ["redstone", "redstone_torch", "redstone_block", "repeater", "comparator", "target", "waxed_copper_block",
            "lever", "oak_button", "stone_button", "oak_pressure_plate", "stone_pressure_plate",
            "light_weighted_pressure_plate", "heavy_weighted_pressure_plate", "sculk_sensor",
            "calibrated_sculk_sensor", "sculk_shrieker", "amethyst_block", "white_wool", "tripwire_hook", "string",
            "lectern", "daylight_detector", "lightning_rod", "piston", "sticky_piston", "slime_block", "honey_block",
            "dispenser", "dropper", "hopper", "chest", "barrel", "chiseled_bookshelf", "furnace", "trapped_chest",
            "jukebox", "decorated_pot", "observer", "note_block", "composter", "cauldron", "rail", "powered_rail",
            "detector_rail", "activator_rail", "minecart", "hopper_minecart", "chest_minecart", "furnace_minecart",
            "tnt_minecart", "oak_chest_boat", "bamboo_chest_raft", "oak_door", "iron_door", "oak_fence_gate",
            "oak_trapdoor", "iron_trapdoor", "tnt", "redstone_lamp", "bell", "big_dripleaf", "armor_stand",
            "redstone_ore"]

TOOLS = []
for m in ("wooden", "stone", "iron", "golden", "diamond", "netherite"):
    TOOLS += [m + "_shovel", m + "_pickaxe", m + "_axe", m + "_hoe"]
TOOLS += ["bucket", "water_bucket", "cod_bucket", "salmon_bucket", "tropical_fish_bucket", "pufferfish_bucket",
          "axolotl_bucket", "tadpole_bucket", "lava_bucket", "powder_snow_bucket", "milk_bucket", "fishing_rod",
          "flint_and_steel", "fire_charge", "bone_meal", "shears", "brush", "name_tag", "lead", "compass",
          "recovery_compass", "clock", "spyglass", "map", "writable_book", "ender_pearl", "ender_eye", "elytra",
          "#fireworks", "saddle", "carrot_on_a_stick", "warped_fungus_on_a_stick"]
for w in WOODS:
    TOOLS += [w + "_boat", w + "_chest_boat"]
TOOLS += ["bamboo_raft", "bamboo_chest_raft", "rail", "powered_rail", "detector_rail", "activator_rail", "minecart",
          "hopper_minecart", "chest_minecart", "furnace_minecart", "tnt_minecart", "#music_discs", "#goat_horns",
          "#enchanted_books_tools"]

COMBAT = []
for m in ("wooden", "stone", "iron", "golden", "diamond", "netherite"):
    COMBAT.append(m + "_sword")
for m in ("wooden", "stone", "iron", "golden", "diamond", "netherite"):
    COMBAT.append(m + "_axe")
COMBAT += ["trident", "shield"]
for m in ("leather", "chainmail", "iron", "golden", "diamond", "netherite"):
    COMBAT += [m + "_helmet", m + "_chestplate", m + "_leggings", m + "_boots"]
COMBAT += ["turtle_helmet", "leather_horse_armor", "iron_horse_armor", "golden_horse_armor", "diamond_horse_armor",
           "totem_of_undying", "tnt", "end_crystal", "snowball", "egg", "bow", "crossbow", "#fireworks", "arrow",
           "spectral_arrow", "#tipped_arrows", "#enchanted_books_combat"]

FOOD = ["apple", "golden_apple", "enchanted_golden_apple", "melon_slice", "sweet_berries", "glow_berries",
        "chorus_fruit", "carrot", "golden_carrot", "potato", "baked_potato", "poisonous_potato", "beetroot",
        "dried_kelp", "beef", "cooked_beef", "porkchop", "cooked_porkchop", "mutton", "cooked_mutton", "chicken",
        "cooked_chicken", "rabbit", "cooked_rabbit", "cod", "cooked_cod", "salmon", "cooked_salmon", "tropical_fish",
        "pufferfish", "bread", "cookie", "cake", "pumpkin_pie", "rotten_flesh", "spider_eye", "mushroom_stew",
        "beetroot_soup", "rabbit_stew", "#suspicious_stews", "milk_bucket", "honey_bottle", "#potions",
        "#splash_potions", "#lingering_potions"]

INGREDIENTS = ["coal", "charcoal", "raw_iron", "raw_copper", "raw_gold", "emerald", "lapis_lazuli", "diamond",
               "ancient_debris", "quartz", "amethyst_shard", "iron_nugget", "gold_nugget", "iron_ingot",
               "copper_ingot", "gold_ingot", "netherite_scrap", "netherite_ingot", "stick", "flint", "wheat", "bone",
               "string", "feather", "snowball", "egg", "leather", "rabbit_hide", "honeycomb", "ink_sac",
               "glow_ink_sac", "scute", "slime_ball", "clay_ball", "prismarine_shard", "prismarine_crystals",
               "nautilus_shell", "heart_of_the_sea", "fire_charge", "blaze_rod", "nether_star", "ender_pearl",
               "ender_eye", "shulker_shell", "popped_chorus_fruit", "echo_shard", "disc_fragment_5"]
INGREDIENTS += [c + "_dye" for c in COLORS]
INGREDIENTS += ["bowl", "brick", "nether_brick", "paper", "book", "firework_star", "glass_bottle", "nether_wart",
                "redstone", "glowstone_dust", "gunpowder", "dragon_breath", "fermented_spider_eye", "blaze_powder",
                "sugar", "rabbit_foot", "glistering_melon_slice", "spider_eye", "pufferfish", "magma_cream",
                "golden_carrot", "ghast_tear", "turtle_helmet", "phantom_membrane", "flower_banner_pattern",
                "creeper_banner_pattern", "skull_banner_pattern", "mojang_banner_pattern", "globe_banner_pattern",
                "piglin_banner_pattern", "netherite_upgrade_smithing_template"]
INGREDIENTS += [t + "_armor_trim_smithing_template" for t in
                ("sentry", "vex", "wild", "coast", "dune", "wayfinder", "raiser", "shaper", "host", "ward", "silence",
                 "tide", "snout", "rib", "eye", "spire")]
INGREDIENTS += [s + "_pottery_sherd" for s in
                ("angler", "archer", "arms_up", "blade", "brewer", "burn", "danger", "explorer", "friend", "heart",
                 "heartbreak", "howl", "miner", "mourner", "plenty", "prize", "sheaf", "shelter", "skull", "snort")]
INGREDIENTS += ["experience_bottle", "#enchanted_books_all"]

SPAWN_EGGS = ["spawner", "#spawn_eggs"]

OP = ["command_block", "chain_command_block", "repeating_command_block", "command_block_minecart", "jigsaw",
      "structure_block", "structure_void", "barrier", "debug_stick", "#lights"]
# (1.20 also lists each painting variant: a 1.12 painting picks its own picture when it is hung, so there is one)

TABS = [
    # id, 1.20 lang key, icon, row (0 top, 1 bottom), column, right-aligned, items
    ("building_blocks", "itemGroup.buildingBlocks", "bricks", 0, 0, False, BUILDING),
    ("colored_blocks", "itemGroup.coloredBlocks", "cyan_wool", 0, 1, False, COLORED),
    ("natural_blocks", "itemGroup.natural", "grass_block", 0, 2, False, NATURAL),
    ("functional_blocks", "itemGroup.functional", "oak_sign", 0, 3, False, FUNCTIONAL),
    ("redstone_blocks", "itemGroup.redstone", "redstone", 0, 4, False, REDSTONE),
    ("hotbar", "itemGroup.hotbar", "bookshelf", 0, 5, True, None),
    ("search", "itemGroup.search", "compass", 0, 6, True, None),
    ("tools_and_utilities", "itemGroup.tools", "diamond_pickaxe", 1, 0, False, TOOLS),
    ("combat", "itemGroup.combat", "netherite_sword", 1, 1, False, COMBAT),
    ("food_and_drinks", "itemGroup.foodAndDrink", "golden_apple", 1, 2, False, FOOD),
    ("ingredients", "itemGroup.ingredients", "iron_ingot", 1, 3, False, INGREDIENTS),
    ("spawn_eggs", "itemGroup.spawnEggs", "pig_spawn_egg", 1, 4, False, SPAWN_EGGS),
    ("op_blocks", "itemGroup.op", "command_block", 1, 5, False, OP),
    ("inventory", "itemGroup.inventory", "chest", 1, 6, True, None),
]


def main(out_dir):
    data = []
    for tid, key, icon, row, col, right, items in TABS:
        data.append({"id": tid, "label": key, "icon": icon, "row": row, "column": col, "right": right,
                     "items": items or []})
    path = os.path.join(out_dir, "aero", "creative_tabs.json")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, separators=(",", ":"))
    print("creative tabs: %s" % ", ".join("%s %d" % (t["id"], len(t["items"])) for t in data))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..", "desktopRuntime",
                                                                         "resources", "assets", "minecraft"))
