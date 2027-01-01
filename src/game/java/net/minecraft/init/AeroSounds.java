package net.minecraft.init;

import net.minecraft.block.SoundType;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;

/**
 * Aero Client (Minecraft 1.20): the 1.20 block and item sounds of the new
 * content. The sound files and their sounds.json entries are Mojang's 1.20.1
 * ones, copied by tools/generate_aero_assets.py, which reads the sound names
 * from the {@code sound("...")} calls in this file (keep them one per call).
 *
 * The events are registered after every vanilla 1.12 sound, so vanilla sound
 * IDs (the numbers servers send) stay the same.
 */
public final class AeroSounds {

	public static SoundType AMETHYST, AMETHYST_CLUSTER, SMALL_AMETHYST_BUD, MEDIUM_AMETHYST_BUD, LARGE_AMETHYST_BUD,
			CALCITE, COPPER, CHAIN, BASALT, BAMBOO, BAMBOO_SAPLING, BAMBOO_WOOD, CHERRY_WOOD, CHERRY_LEAVES,
			CHERRY_SAPLING, PINK_PETALS, HANGING_SIGN, BAMBOO_WOOD_HANGING_SIGN, CHERRY_WOOD_HANGING_SIGN,
			CHISELED_BOOKSHELF, DECORATED_POT, SUSPICIOUS_SAND, SUSPICIOUS_GRAVEL, DEEPSLATE, POLISHED_DEEPSLATE,
			DEEPSLATE_BRICKS, DEEPSLATE_TILES, TUFF, HONEY_BLOCK, CORAL_BLOCK, CANDLE, SCAFFOLDING, GILDED_BLACKSTONE,
			LANTERN, SOUL_SOIL, SOUL_SAND, LODESTONE, NETHER_GOLD_ORE, SHROOMLIGHT, WART_BLOCK, NYLIUM, FUNGUS, ROOTS,
			WEEPING_VINES, NETHER_SPROUTS, MOSS, MOSS_CARPET, AZALEA, FLOWERING_AZALEA, AZALEA_LEAVES, CAVE_VINES,
			SPORE_BLOSSOM, ROOTED_DIRT, HANGING_ROOTS, NETHER_WOOD, STEM, NETHER_WOOD_HANGING_SIGN, NETHERRACK,
			NETHER_BRICKS, BONE_BLOCK, NETHER_ORE, GLOW_LICHEN, BIG_DRIPLEAF, SMALL_DRIPLEAF, WET_GRASS,
			// batch 9: mangroves, mud, frogs
			MUD, PACKED_MUD, MUD_BRICKS, MANGROVE_ROOTS, MUDDY_MANGROVE_ROOTS, FROGSPAWN, FROGLIGHT;

	public static SoundEvent AMETHYST_BLOCK_CHIME, CHISELED_BOOKSHELF_INSERT, CHISELED_BOOKSHELF_INSERT_ENCHANTED,
			CHISELED_BOOKSHELF_PICKUP, CHISELED_BOOKSHELF_PICKUP_ENCHANTED, DECORATED_POT_SHATTER, SMITHING_TABLE_USE,
			AXE_STRIP, AXE_SCRAPE, BRUSH_GENERIC, BRUSH_SAND, BRUSH_GRAVEL, BRUSH_SAND_COMPLETE, BRUSH_GRAVEL_COMPLETE,
			HONEYCOMB_WAX_ON, AXE_WAX_OFF, SPYGLASS_USE, SPYGLASS_STOP_USING, HONEY_BOTTLE_DRINK, BEE_LOOP,
			BEE_LOOP_AGGRESSIVE, BEE_HURT, BEE_DEATH, BEE_STING, BEE_POLLINATE, BEEHIVE_DRIP, BEEHIVE_ENTER,
			BEEHIVE_EXIT, BEEHIVE_SHEAR, BEEHIVE_WORK, HONEY_BLOCK_SLIDE, CAMPFIRE_CRACKLE, DYE_USE,
			SIGN_WAXED_INTERACT_FAIL, GLOW_INK_SAC_USE, INK_SAC_USE, CANDLE_AMBIENT, CANDLE_EXTINGUISH,
			CAKE_ADD_CANDLE, SNIFFER_EGG_CRACK, SNIFFER_EGG_HATCH, SNIFFER_EGG_PLOP, GLOW_SQUID_AMBIENT,
			GLOW_SQUID_HURT, GLOW_SQUID_DEATH, GLOW_SQUID_SQUIRT, GLOW_ITEM_FRAME_ADD_ITEM, GLOW_ITEM_FRAME_BREAK,
			GLOW_ITEM_FRAME_PLACE, GLOW_ITEM_FRAME_REMOVE_ITEM, GLOW_ITEM_FRAME_ROTATE_ITEM, CAMEL_AMBIENT,
			CAMEL_DASH, CAMEL_DASH_READY, CAMEL_DEATH, CAMEL_EAT, CAMEL_HURT, CAMEL_SADDLE, CAMEL_SIT, CAMEL_STAND,
			CAMEL_STEP, CAMEL_STEP_SAND, SNIFFER_DEATH, SNIFFER_DIGGING, SNIFFER_DIGGING_STOP, SNIFFER_DROP_SEED,
			SNIFFER_EAT, SNIFFER_HAPPY, SNIFFER_HURT, SNIFFER_IDLE, SNIFFER_SCENTING, SNIFFER_SEARCHING,
			SNIFFER_SNIFFING, SNIFFER_STEP, SQUID_SQUIRT, PIGLIN_ADMIRING_ITEM, PIGLIN_AMBIENT, PIGLIN_ANGRY,
			PIGLIN_CONVERTED_TO_ZOMBIFIED, PIGLIN_DEATH, PIGLIN_HURT, PIGLIN_STEP, PIGLIN_BRUTE_AMBIENT,
			PIGLIN_BRUTE_ANGRY, PIGLIN_BRUTE_CONVERTED_TO_ZOMBIFIED, PIGLIN_BRUTE_DEATH, PIGLIN_BRUTE_HURT,
			PIGLIN_BRUTE_STEP, HOGLIN_AMBIENT, HOGLIN_ANGRY, HOGLIN_ATTACK, HOGLIN_DEATH, HOGLIN_HURT, HOGLIN_STEP,
			CAVE_VINES_PICK_BERRIES, STRIDER_AMBIENT, STRIDER_DEATH, STRIDER_EAT, STRIDER_HAPPY, STRIDER_HURT,
			STRIDER_RETREAT, STRIDER_SADDLE, STRIDER_STEP, STRIDER_STEP_LAVA, CROSSBOW_HIT, CROSSBOW_LOADING_END,
			CROSSBOW_LOADING_MIDDLE, CROSSBOW_LOADING_START, CROSSBOW_QUICK_CHARGE_1, CROSSBOW_QUICK_CHARGE_2,
			CROSSBOW_QUICK_CHARGE_3, CROSSBOW_SHOOT, LODESTONE_COMPASS_LOCK, MUSIC_DISC_PIGSTEP, MUSIC_DISC_RELIC, SOUL_ESCAPE,
			BIG_DRIPLEAF_TILT_DOWN, BIG_DRIPLEAF_TILT_UP, RESPAWN_ANCHOR_AMBIENT, RESPAWN_ANCHOR_CHARGE,
			RESPAWN_ANCHOR_DEPLETE, RESPAWN_ANCHOR_SET_SPAWN, ZOGLIN_AMBIENT, ZOGLIN_ANGRY, ZOGLIN_ATTACK, ZOGLIN_DEATH,
			ZOGLIN_HURT, ZOGLIN_STEP, HOGLIN_CONVERTED_TO_ZOMBIFIED, AXOLOTL_ATTACK, AXOLOTL_DEATH, AXOLOTL_HURT,
			AXOLOTL_IDLE_AIR, AXOLOTL_IDLE_WATER, AXOLOTL_SPLASH, AXOLOTL_SWIM, TROPICAL_FISH_DEATH, TROPICAL_FISH_FLOP,
			TROPICAL_FISH_HURT, FISH_SWIM, BUCKET_EMPTY_AXOLOTL, BUCKET_EMPTY_FISH, BUCKET_FILL_AXOLOTL, BUCKET_FILL_FISH,
			COD_DEATH, COD_FLOP, COD_HURT, SALMON_DEATH, SALMON_FLOP, SALMON_HURT, PUFFER_FISH_BLOW_OUT,
			PUFFER_FISH_BLOW_UP, PUFFER_FISH_DEATH, PUFFER_FISH_FLOP, PUFFER_FISH_HURT, PUFFER_FISH_STING,
			DROWNED_AMBIENT, DROWNED_AMBIENT_WATER, DROWNED_DEATH, DROWNED_DEATH_WATER, DROWNED_HURT,
			DROWNED_HURT_WATER, DROWNED_SHOOT, DROWNED_STEP, DROWNED_SWIM, ZOMBIE_CONVERTED_TO_DROWNED, TRIDENT_HIT,
			TRIDENT_HIT_GROUND, TRIDENT_RETURN, TRIDENT_RIPTIDE_1, TRIDENT_RIPTIDE_2, TRIDENT_RIPTIDE_3, TRIDENT_THROW,
			TRIDENT_THUNDER, HUSK_CONVERTED_TO_ZOMBIE, FROG_AMBIENT, FROG_DEATH, FROG_EAT, FROG_HURT, FROG_LAY_SPAWN,
			FROG_LONG_JUMP, FROG_STEP, FROG_TONGUE, TADPOLE_DEATH, TADPOLE_FLOP, TADPOLE_GROW_UP, TADPOLE_HURT,
			BUCKET_EMPTY_TADPOLE, BUCKET_FILL_TADPOLE, FROGSPAWN_HATCH, BUBBLE_COLUMN_UPWARDS_AMBIENT,
			BUBBLE_COLUMN_UPWARDS_INSIDE, BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, BUBBLE_COLUMN_WHIRLPOOL_INSIDE,
			BUBBLE_COLUMN_BUBBLE_POP;
	/** Batch 10 (part 2): turtles, dolphins, the conduit. */
	public static SoundEvent CONDUIT_ACTIVATE, CONDUIT_AMBIENT, CONDUIT_AMBIENT_SHORT, CONDUIT_ATTACK_TARGET, CONDUIT_DEACTIVATE, DOLPHIN_AMBIENT, DOLPHIN_AMBIENT_WATER, DOLPHIN_ATTACK, DOLPHIN_DEATH, DOLPHIN_EAT, DOLPHIN_HURT, DOLPHIN_JUMP, DOLPHIN_PLAY, DOLPHIN_SPLASH, DOLPHIN_SWIM, TURTLE_AMBIENT_LAND, TURTLE_DEATH, TURTLE_DEATH_BABY, TURTLE_EGG_BREAK, TURTLE_EGG_CRACK, TURTLE_EGG_HATCH, TURTLE_HURT, TURTLE_HURT_BABY, TURTLE_LAY_EGG, TURTLE_SHAMBLE, TURTLE_SHAMBLE_BABY, TURTLE_SWIM, ARMOR_EQUIP_TURTLE, ZOMBIE_DESTROY_EGG;

	/** Minecraft 1.20 batch 7: the Nether biomes' ambience (loop, mood, additions) and music, by biome kind. */
	public static SoundEvent[] NETHER_LOOP, NETHER_MOOD, NETHER_ADDITIONS, NETHER_MUSIC;
	/** Batch 11 (part 1): job blocks, the bell, sweet berries. */
	public static SoundEvent BARREL_OPEN, BARREL_CLOSE, SMOKER_SMOKE, BLASTFURNACE_FIRE_CRACKLE, COMPOSTER_EMPTY,
			COMPOSTER_FILL, COMPOSTER_FILL_SUCCESS, COMPOSTER_READY, BELL_USE, BELL_RESONATE, GRINDSTONE_USE,
			STONECUTTER_TAKE_RESULT, STONECUTTER_SELECT_RECIPE, LOOM_SELECT_PATTERN, LOOM_TAKE_RESULT,
			CARTOGRAPHY_TABLE_TAKE_RESULT, BOOK_PUT, BOOK_PAGE_TURN, SWEET_BERRY_BUSH_PICK;
	public static SoundType SWEET_BERRY_BUSH;
	/** Batch 11 (part 2): dripstone, powder snow, goats. */
	public static SoundType POINTED_DRIPSTONE, DRIPSTONE_BLOCK, POWDER_SNOW;
	public static SoundEvent POINTED_DRIPSTONE_LAND, POINTED_DRIPSTONE_DRIP_LAVA, POINTED_DRIPSTONE_DRIP_WATER,
			POINTED_DRIPSTONE_DRIP_LAVA_INTO_CAULDRON, POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON, BUCKET_EMPTY_POWDER_SNOW,
			BUCKET_FILL_POWDER_SNOW, PLAYER_HURT_FREEZE, SKELETON_CONVERTED_TO_STRAY, GOAT_AMBIENT, GOAT_DEATH, GOAT_EAT,
			GOAT_HORN_BREAK, GOAT_HURT, GOAT_LONG_JUMP, GOAT_MILK, GOAT_PREPARE_RAM, GOAT_RAM_IMPACT, GOAT_STEP,
			GOAT_SCREAMING_AMBIENT, GOAT_SCREAMING_DEATH, GOAT_SCREAMING_EAT, GOAT_SCREAMING_HURT,
			GOAT_SCREAMING_LONG_JUMP, GOAT_SCREAMING_MILK, GOAT_SCREAMING_PREPARE_RAM, GOAT_SCREAMING_RAM_IMPACT;
	/** Batch 11 (part 3): the Deep Dark. */
	public static SoundType SCULK, SCULK_VEIN, SCULK_SENSOR, SCULK_SHRIEKER, SCULK_CATALYST;
	public static SoundEvent SCULK_CHARGE, SCULK_SPREAD, SCULK_CATALYST_BLOOM, SCULK_SENSOR_CLICKING,
			SCULK_SENSOR_CLICKING_STOP, SCULK_SHRIEKER_SHRIEK, WARDEN_AGITATED, WARDEN_AMBIENT, WARDEN_ANGRY,
			WARDEN_ATTACK_IMPACT, WARDEN_DEATH, WARDEN_DIG, WARDEN_EMERGE, WARDEN_HEARTBEAT, WARDEN_HURT,
			WARDEN_LISTENING, WARDEN_LISTENING_ANGRY, WARDEN_NEARBY_CLOSE, WARDEN_NEARBY_CLOSER, WARDEN_NEARBY_CLOSEST,
			WARDEN_ROAR, WARDEN_SNIFF, WARDEN_SONIC_BOOM, WARDEN_SONIC_CHARGE, WARDEN_STEP, WARDEN_TENDRIL_CLICKS,
			MUSIC_DISC_5, MUSIC_DISC_OTHERSIDE;
	/** batch 11 (part 4): phantoms, foxes, pandas, pillagers, ravagers and raids. */
	public static SoundEvent PHANTOM_AMBIENT, PHANTOM_BITE, PHANTOM_DEATH, PHANTOM_FLAP, PHANTOM_HURT, PHANTOM_SWOOP, FOX_AGGRO,
			FOX_AMBIENT, FOX_BITE, FOX_DEATH, FOX_EAT, FOX_HURT, FOX_SCREECH, FOX_SLEEP, FOX_SNIFF, FOX_SPIT,
			FOX_TELEPORT, PANDA_AGGRESSIVE_AMBIENT, PANDA_AMBIENT, PANDA_BITE, PANDA_CANT_BREED, PANDA_DEATH,
			PANDA_EAT, PANDA_HURT, PANDA_PRE_SNEEZE, PANDA_SNEEZE, PANDA_STEP, PANDA_WORRIED_AMBIENT,
			PILLAGER_AMBIENT, PILLAGER_CELEBRATE, PILLAGER_DEATH, PILLAGER_HURT, RAVAGER_AMBIENT, RAVAGER_ATTACK,
			RAVAGER_CELEBRATE, RAVAGER_DEATH, RAVAGER_HURT, RAVAGER_ROAR, RAVAGER_STEP, RAVAGER_STUNNED,
			VINDICATOR_CELEBRATE, EVOKER_CELEBRATE, WITCH_CELEBRATE, RAID_HORN;
	/** item.goat_horn.sound.0-7: ponder, sing, seek, feel, admire, call, yearn, dream. */
	public static final SoundEvent[] GOAT_HORN = new SoundEvent[8];
	/** The sound a villager makes working at its job site, by job (see EntityAIAeroJobSite). */
	public static SoundEvent VILLAGER_WORK_FARMER, VILLAGER_WORK_FISHERMAN, VILLAGER_WORK_SHEPHERD,
			VILLAGER_WORK_FLETCHER, VILLAGER_WORK_LIBRARIAN, VILLAGER_WORK_CARTOGRAPHER, VILLAGER_WORK_CLERIC,
			VILLAGER_WORK_ARMORER, VILLAGER_WORK_WEAPONSMITH, VILLAGER_WORK_TOOLSMITH, VILLAGER_WORK_BUTCHER,
			VILLAGER_WORK_LEATHERWORKER, VILLAGER_WORK_MASON, VILLAGER_CELEBRATE;
	/** batch 12: cats, ocelots and allays */
	public static SoundEvent CAT_STRAY_AMBIENT, CAT_EAT, CAT_BEG_FOR_FOOD, OCELOT_AMBIENT, OCELOT_HURT, OCELOT_DEATH,
			ALLAY_AMBIENT_WITH_ITEM, ALLAY_AMBIENT_WITHOUT_ITEM, ALLAY_DEATH, ALLAY_HURT, ALLAY_ITEM_GIVEN, ALLAY_ITEM_TAKEN,
			ALLAY_ITEM_THROWN;
	/** batch 14: 1.14's note block instruments, and the mob heads' sounds on a note block (by skull type) */
	public static SoundEvent NOTE_IRON_XYLOPHONE, NOTE_COW_BELL, NOTE_DIDGERIDOO, NOTE_BIT, NOTE_BANJO;
	/** Minecraft 1.20 batch 16: carving a pumpkin, the zombified piglin. */
	public static SoundEvent PUMPKIN_CARVE, ZOMBIFIED_PIGLIN_AMBIENT, ZOMBIFIED_PIGLIN_ANGRY, ZOMBIFIED_PIGLIN_DEATH,
			ZOMBIFIED_PIGLIN_HURT;
	public static final SoundEvent[] NOTE_IMITATE = new SoundEvent[7];
	public static SoundEvent WANDERING_TRADER_AMBIENT, WANDERING_TRADER_DEATH, WANDERING_TRADER_HURT,
			WANDERING_TRADER_NO, WANDERING_TRADER_YES, WANDERING_TRADER_TRADE, WANDERING_TRADER_DISAPPEARED,
			WANDERING_TRADER_REAPPEARED, WANDERING_TRADER_DRINK_MILK, WANDERING_TRADER_DRINK_POTION;
	// Minecraft 1.20 batch 18: brown mooshrooms and iron golem cracks
	public static SoundEvent MOOSHROOM_CONVERT, MOOSHROOM_EAT, MOOSHROOM_MILK, MOOSHROOM_SUSPICIOUS_MILK, IRON_GOLEM_REPAIR,
			IRON_GOLEM_DAMAGE;
	// Minecraft 1.20 batch 18: the overworld biomes' music (OVERWORLD_MUSIC_NAMES' order) and the underwater music
	public static final String[] OVERWORLD_MUSIC_NAMES = { "badlands", "bamboo_jungle", "cherry_grove", "deep_dark", "desert", "dripstone_caves", "flower_forest", "forest", "frozen_peaks", "grove", "jagged_peaks", "jungle", "lush_caves", "meadow", "old_growth_taiga", "snowy_slopes", "sparse_jungle", "stony_peaks", "swamp" };
	public static SoundEvent[] OVERWORLD_MUSIC;
	public static SoundEvent UNDER_WATER_MUSIC;

	private AeroSounds() {
	}

	private static SoundEvent sound(String name) {
		return SoundEvent.registerAeroSound(name);
	}

	/** break, step, place, hit and fall sounds of "block.NAME.*". */
	private static SoundType type(String name) {
		return new SoundType(1.0F, 1.0F, sound("block." + name + ".break"), sound("block." + name + ".step"),
				sound("block." + name + ".place"), sound("block." + name + ".hit"), sound("block." + name + ".fall"));
	}

	private static SoundEvent get(String name) {
		return SoundEvent.REGISTRY.getObject(new ResourceLocation(name));
	}

	/** Called at the end of {@link SoundEvent#registerSounds()}. */
	public static void register() {
		AMETHYST = type("amethyst_block");
		AMETHYST_CLUSTER = type("amethyst_cluster");
		// buds: their own break/place sounds, the cluster's step/hit/fall (like 1.20)
		SMALL_AMETHYST_BUD = new SoundType(1.0F, 1.0F, sound("block.small_amethyst_bud.break"),
				get("block.amethyst_cluster.step"), sound("block.small_amethyst_bud.place"),
				get("block.amethyst_cluster.hit"), get("block.amethyst_cluster.fall"));
		MEDIUM_AMETHYST_BUD = new SoundType(1.0F, 1.0F, sound("block.medium_amethyst_bud.break"),
				get("block.amethyst_cluster.step"), sound("block.medium_amethyst_bud.place"),
				get("block.amethyst_cluster.hit"), get("block.amethyst_cluster.fall"));
		LARGE_AMETHYST_BUD = new SoundType(1.0F, 1.0F, sound("block.large_amethyst_bud.break"),
				get("block.amethyst_cluster.step"), sound("block.large_amethyst_bud.place"),
				get("block.amethyst_cluster.hit"), get("block.amethyst_cluster.fall"));
		CALCITE = type("calcite");
		COPPER = type("copper");
		CHAIN = type("chain");
		BASALT = type("basalt");
		BAMBOO = type("bamboo");
		// the shoot: its own break/place/hit, the stalk's step/fall (like 1.20)
		BAMBOO_SAPLING = new SoundType(1.0F, 1.0F, sound("block.bamboo_sapling.break"), get("block.bamboo.step"),
				sound("block.bamboo_sapling.place"), sound("block.bamboo_sapling.hit"), get("block.bamboo.fall"));
		BAMBOO_WOOD = type("bamboo_wood");
		CHERRY_WOOD = type("cherry_wood");
		CHERRY_LEAVES = type("cherry_leaves");
		CHERRY_SAPLING = type("cherry_sapling");
		PINK_PETALS = type("pink_petals");
		HANGING_SIGN = type("hanging_sign");
		BAMBOO_WOOD_HANGING_SIGN = type("bamboo_wood_hanging_sign");
		CHERRY_WOOD_HANGING_SIGN = type("cherry_wood_hanging_sign");
		CHISELED_BOOKSHELF = type("chiseled_bookshelf");
		DECORATED_POT = type("decorated_pot");
		SUSPICIOUS_SAND = type("suspicious_sand");
		SUSPICIOUS_GRAVEL = type("suspicious_gravel");

		AMETHYST_BLOCK_CHIME = sound("block.amethyst_block.chime");
		CHISELED_BOOKSHELF_INSERT = sound("block.chiseled_bookshelf.insert");
		CHISELED_BOOKSHELF_INSERT_ENCHANTED = sound("block.chiseled_bookshelf.insert.enchanted");
		CHISELED_BOOKSHELF_PICKUP = sound("block.chiseled_bookshelf.pickup");
		CHISELED_BOOKSHELF_PICKUP_ENCHANTED = sound("block.chiseled_bookshelf.pickup.enchanted");
		DECORATED_POT_SHATTER = sound("block.decorated_pot.shatter");
		SMITHING_TABLE_USE = sound("block.smithing_table.use");
		AXE_STRIP = sound("item.axe.strip");
		AXE_SCRAPE = sound("item.axe.scrape");
		BRUSH_GENERIC = sound("item.brush.brushing.generic");
		BRUSH_SAND = sound("item.brush.brushing.sand");
		BRUSH_GRAVEL = sound("item.brush.brushing.gravel");
		BRUSH_SAND_COMPLETE = sound("item.brush.brushing.sand.complete");
		BRUSH_GRAVEL_COMPLETE = sound("item.brush.brushing.gravel.complete");

		// batch 3: deepslate, waxing, spyglass, bees and honey
		DEEPSLATE = type("deepslate");
		POLISHED_DEEPSLATE = type("polished_deepslate");
		DEEPSLATE_BRICKS = type("deepslate_bricks");
		DEEPSLATE_TILES = type("deepslate_tiles");
		TUFF = type("tuff");
		HONEY_BLOCK = type("honey_block");
		CORAL_BLOCK = type("coral_block");
		HONEYCOMB_WAX_ON = sound("item.honeycomb.wax_on");
		AXE_WAX_OFF = sound("item.axe.wax_off");
		SPYGLASS_USE = sound("item.spyglass.use");
		SPYGLASS_STOP_USING = sound("item.spyglass.stop_using");
		HONEY_BOTTLE_DRINK = sound("item.honey_bottle.drink");
		BEE_LOOP = sound("entity.bee.loop");
		BEE_LOOP_AGGRESSIVE = sound("entity.bee.loop_aggressive");
		BEE_HURT = sound("entity.bee.hurt");
		BEE_DEATH = sound("entity.bee.death");
		BEE_STING = sound("entity.bee.sting");
		BEE_POLLINATE = sound("entity.bee.pollinate");
		BEEHIVE_DRIP = sound("block.beehive.drip");
		BEEHIVE_ENTER = sound("block.beehive.enter");
		BEEHIVE_EXIT = sound("block.beehive.exit");
		BEEHIVE_SHEAR = sound("block.beehive.shear");
		BEEHIVE_WORK = sound("block.beehive.work");
		HONEY_BLOCK_SLIDE = sound("block.honey_block.slide");
		CAMPFIRE_CRACKLE = sound("block.campfire.crackle");
		DYE_USE = sound("item.dye.use");
		SIGN_WAXED_INTERACT_FAIL = sound("block.sign.waxed_interact_fail");
		GLOW_INK_SAC_USE = sound("item.glow_ink_sac.use");
		INK_SAC_USE = sound("item.ink_sac.use");

		// ---- batch 5: candles, scaffolding, blackstone, lanterns, glow squid, camel, sniffer ----
		CANDLE = type("candle");
		SCAFFOLDING = type("scaffolding");
		GILDED_BLACKSTONE = type("gilded_blackstone");
		LANTERN = type("lantern");
		CANDLE_AMBIENT = sound("block.candle.ambient");
		CANDLE_EXTINGUISH = sound("block.candle.extinguish");
		CAKE_ADD_CANDLE = sound("block.cake.add_candle");
		SNIFFER_EGG_CRACK = sound("block.sniffer_egg.crack");
		SNIFFER_EGG_HATCH = sound("block.sniffer_egg.hatch");
		SNIFFER_EGG_PLOP = sound("block.sniffer_egg.plop");
		GLOW_SQUID_AMBIENT = sound("entity.glow_squid.ambient");
		GLOW_SQUID_HURT = sound("entity.glow_squid.hurt");
		GLOW_SQUID_DEATH = sound("entity.glow_squid.death");
		GLOW_SQUID_SQUIRT = sound("entity.glow_squid.squirt");
		GLOW_ITEM_FRAME_ADD_ITEM = sound("entity.glow_item_frame.add_item");
		GLOW_ITEM_FRAME_BREAK = sound("entity.glow_item_frame.break");
		GLOW_ITEM_FRAME_PLACE = sound("entity.glow_item_frame.place");
		GLOW_ITEM_FRAME_REMOVE_ITEM = sound("entity.glow_item_frame.remove_item");
		GLOW_ITEM_FRAME_ROTATE_ITEM = sound("entity.glow_item_frame.rotate_item");
		CAMEL_AMBIENT = sound("entity.camel.ambient");
		CAMEL_DASH = sound("entity.camel.dash");
		CAMEL_DASH_READY = sound("entity.camel.dash_ready");
		CAMEL_DEATH = sound("entity.camel.death");
		CAMEL_EAT = sound("entity.camel.eat");
		CAMEL_HURT = sound("entity.camel.hurt");
		CAMEL_SADDLE = SoundEvents.ENTITY_HORSE_SADDLE; // 1.20's entity.camel.saddle plays the horse's sound
		CAMEL_SIT = sound("entity.camel.sit");
		CAMEL_STAND = sound("entity.camel.stand");
		CAMEL_STEP = sound("entity.camel.step");
		CAMEL_STEP_SAND = sound("entity.camel.step_sand");
		SNIFFER_DEATH = sound("entity.sniffer.death");
		SNIFFER_DIGGING = sound("entity.sniffer.digging");
		SNIFFER_DIGGING_STOP = sound("entity.sniffer.digging_stop");
		SNIFFER_DROP_SEED = sound("entity.sniffer.drop_seed");
		SNIFFER_EAT = sound("entity.sniffer.eat");
		SNIFFER_HAPPY = sound("entity.sniffer.happy");
		SNIFFER_HURT = sound("entity.sniffer.hurt");
		SNIFFER_IDLE = sound("entity.sniffer.idle");
		SNIFFER_SCENTING = sound("entity.sniffer.scenting");
		SNIFFER_SEARCHING = sound("entity.sniffer.searching");
		SNIFFER_SNIFFING = sound("entity.sniffer.sniffing");
		SNIFFER_STEP = sound("entity.sniffer.step");
		SQUID_SQUIRT = sound("entity.squid.squirt");
		PIGLIN_ADMIRING_ITEM = sound("entity.piglin.admiring_item");
		PIGLIN_AMBIENT = sound("entity.piglin.ambient");
		PIGLIN_ANGRY = sound("entity.piglin.angry");
		PIGLIN_CONVERTED_TO_ZOMBIFIED = sound("entity.piglin.converted_to_zombified");
		PIGLIN_DEATH = sound("entity.piglin.death");
		PIGLIN_HURT = sound("entity.piglin.hurt");
		PIGLIN_STEP = sound("entity.piglin.step");
		PIGLIN_BRUTE_AMBIENT = sound("entity.piglin_brute.ambient");
		PIGLIN_BRUTE_ANGRY = sound("entity.piglin_brute.angry");
		PIGLIN_BRUTE_CONVERTED_TO_ZOMBIFIED = sound("entity.piglin_brute.converted_to_zombified");
		PIGLIN_BRUTE_DEATH = sound("entity.piglin_brute.death");
		PIGLIN_BRUTE_HURT = sound("entity.piglin_brute.hurt");
		PIGLIN_BRUTE_STEP = sound("entity.piglin_brute.step");
		HOGLIN_AMBIENT = sound("entity.hoglin.ambient");
		HOGLIN_ANGRY = sound("entity.hoglin.angry");
		HOGLIN_ATTACK = sound("entity.hoglin.attack");
		HOGLIN_DEATH = sound("entity.hoglin.death");
		HOGLIN_HURT = sound("entity.hoglin.hurt");
		HOGLIN_STEP = sound("entity.hoglin.step");

		// ---- batch 6: the 1.20 Nether, lush caves, crossbow, lodestone, Pigstep, strider ----
		SOUL_SOIL = type("soul_soil");
		SOUL_SAND = type("soul_sand");
		LODESTONE = type("lodestone");
		NETHER_GOLD_ORE = type("nether_gold_ore");
		SHROOMLIGHT = type("shroomlight");
		WART_BLOCK = type("wart_block");
		NYLIUM = type("nylium");
		FUNGUS = type("fungus");
		ROOTS = type("roots");
		WEEPING_VINES = type("weeping_vines");
		NETHER_SPROUTS = type("nether_sprouts");
		MOSS = type("moss");
		MOSS_CARPET = type("moss_carpet");
		AZALEA = type("azalea");
		FLOWERING_AZALEA = type("flowering_azalea");
		AZALEA_LEAVES = type("azalea_leaves");
		CAVE_VINES = type("cave_vines");
		SPORE_BLOSSOM = type("spore_blossom");
		ROOTED_DIRT = type("rooted_dirt");
		HANGING_ROOTS = type("hanging_roots");
		NETHER_WOOD = type("nether_wood");
		STEM = type("stem");
		NETHER_WOOD_HANGING_SIGN = type("nether_wood_hanging_sign");
		NETHERRACK = type("netherrack");
		NETHER_BRICKS = type("nether_bricks");
		BONE_BLOCK = type("bone_block");
		NETHER_ORE = type("nether_ore");
		CAVE_VINES_PICK_BERRIES = sound("block.cave_vines.pick_berries");
		STRIDER_AMBIENT = sound("entity.strider.ambient");
		STRIDER_DEATH = sound("entity.strider.death");
		STRIDER_EAT = sound("entity.strider.eat");
		STRIDER_HAPPY = sound("entity.strider.happy");
		STRIDER_HURT = sound("entity.strider.hurt");
		STRIDER_RETREAT = sound("entity.strider.retreat");
		STRIDER_SADDLE = sound("entity.strider.saddle");
		STRIDER_STEP = sound("entity.strider.step");
		STRIDER_STEP_LAVA = sound("entity.strider.step_lava");
		CROSSBOW_HIT = sound("item.crossbow.hit");
		CROSSBOW_LOADING_END = sound("item.crossbow.loading_end");
		CROSSBOW_LOADING_MIDDLE = sound("item.crossbow.loading_middle");
		CROSSBOW_LOADING_START = sound("item.crossbow.loading_start");
		CROSSBOW_QUICK_CHARGE_1 = sound("item.crossbow.quick_charge_1");
		CROSSBOW_QUICK_CHARGE_2 = sound("item.crossbow.quick_charge_2");
		CROSSBOW_QUICK_CHARGE_3 = sound("item.crossbow.quick_charge_3");
		CROSSBOW_SHOOT = sound("item.crossbow.shoot");
		LODESTONE_COMPASS_LOCK = sound("item.lodestone_compass.lock");
		MUSIC_DISC_PIGSTEP = sound("music_disc.pigstep");
		MUSIC_DISC_RELIC = sound("music_disc.relic");
		SOUL_ESCAPE = sound("particle.soul_escape");
		// Minecraft 1.20 batch 7
		GLOW_LICHEN = type("sculk_vein");
		WET_GRASS = type("wet_grass");
		MUD = type("mud");
		PACKED_MUD = type("packed_mud");
		MUD_BRICKS = type("mud_bricks");
		MANGROVE_ROOTS = type("mangrove_roots");
		MUDDY_MANGROVE_ROOTS = type("muddy_mangrove_roots");
		FROGSPAWN = type("frogspawn");
		FROGLIGHT = type("froglight");
		BIG_DRIPLEAF = type("big_dripleaf");
		SMALL_DRIPLEAF = type("small_dripleaf");
		BIG_DRIPLEAF_TILT_DOWN = sound("block.big_dripleaf.tilt_down");
		BIG_DRIPLEAF_TILT_UP = sound("block.big_dripleaf.tilt_up");
		RESPAWN_ANCHOR_AMBIENT = sound("block.respawn_anchor.ambient");
		RESPAWN_ANCHOR_CHARGE = sound("block.respawn_anchor.charge");
		RESPAWN_ANCHOR_DEPLETE = sound("block.respawn_anchor.deplete");
		RESPAWN_ANCHOR_SET_SPAWN = sound("block.respawn_anchor.set_spawn");
		ZOGLIN_AMBIENT = sound("entity.zoglin.ambient");
		ZOGLIN_ANGRY = sound("entity.zoglin.angry");
		ZOGLIN_ATTACK = sound("entity.zoglin.attack");
		ZOGLIN_DEATH = sound("entity.zoglin.death");
		ZOGLIN_HURT = sound("entity.zoglin.hurt");
		ZOGLIN_STEP = sound("entity.zoglin.step");
		HOGLIN_CONVERTED_TO_ZOMBIFIED = sound("entity.hoglin.converted_to_zombified");
		// Minecraft 1.20 batch 8: axolotls, tropical fish, their buckets
		AXOLOTL_ATTACK = sound("entity.axolotl.attack");
		AXOLOTL_DEATH = sound("entity.axolotl.death");
		AXOLOTL_HURT = sound("entity.axolotl.hurt");
		AXOLOTL_IDLE_AIR = sound("entity.axolotl.idle_air");
		AXOLOTL_IDLE_WATER = sound("entity.axolotl.idle_water");
		AXOLOTL_SPLASH = sound("entity.axolotl.splash");
		AXOLOTL_SWIM = sound("entity.axolotl.swim");
		TROPICAL_FISH_DEATH = sound("entity.tropical_fish.death");
		TROPICAL_FISH_FLOP = sound("entity.tropical_fish.flop");
		TROPICAL_FISH_HURT = sound("entity.tropical_fish.hurt");
		FISH_SWIM = sound("entity.fish.swim");
		BUCKET_EMPTY_AXOLOTL = sound("item.bucket.empty_axolotl");
		BUCKET_EMPTY_FISH = sound("item.bucket.empty_fish");
		BUCKET_FILL_AXOLOTL = sound("item.bucket.fill_axolotl");
		BUCKET_FILL_FISH = sound("item.bucket.fill_fish");
		// Minecraft 1.20 batch 9: cod, salmon, pufferfish, drowned, the trident
		COD_DEATH = sound("entity.cod.death");
		COD_FLOP = sound("entity.cod.flop");
		COD_HURT = sound("entity.cod.hurt");
		SALMON_DEATH = sound("entity.salmon.death");
		SALMON_FLOP = sound("entity.salmon.flop");
		SALMON_HURT = sound("entity.salmon.hurt");
		PUFFER_FISH_BLOW_OUT = sound("entity.puffer_fish.blow_out");
		PUFFER_FISH_BLOW_UP = sound("entity.puffer_fish.blow_up");
		PUFFER_FISH_DEATH = sound("entity.puffer_fish.death");
		PUFFER_FISH_FLOP = sound("entity.puffer_fish.flop");
		PUFFER_FISH_HURT = sound("entity.puffer_fish.hurt");
		PUFFER_FISH_STING = sound("entity.puffer_fish.sting");
		DROWNED_AMBIENT = sound("entity.drowned.ambient");
		DROWNED_AMBIENT_WATER = sound("entity.drowned.ambient_water");
		DROWNED_DEATH = sound("entity.drowned.death");
		DROWNED_DEATH_WATER = sound("entity.drowned.death_water");
		DROWNED_HURT = sound("entity.drowned.hurt");
		DROWNED_HURT_WATER = sound("entity.drowned.hurt_water");
		DROWNED_SHOOT = sound("entity.drowned.shoot");
		DROWNED_STEP = sound("entity.drowned.step");
		DROWNED_SWIM = sound("entity.drowned.swim");
		ZOMBIE_CONVERTED_TO_DROWNED = sound("entity.zombie.converted_to_drowned");
		TRIDENT_HIT = sound("item.trident.hit");
		TRIDENT_HIT_GROUND = sound("item.trident.hit_ground");
		TRIDENT_RETURN = sound("item.trident.return");
		TRIDENT_RIPTIDE_1 = sound("item.trident.riptide_1");
		TRIDENT_RIPTIDE_2 = sound("item.trident.riptide_2");
		TRIDENT_RIPTIDE_3 = sound("item.trident.riptide_3");
		TRIDENT_THROW = sound("item.trident.throw");
		TRIDENT_THUNDER = sound("item.trident.thunder");
		HUSK_CONVERTED_TO_ZOMBIE = sound("entity.husk.converted_to_zombie");
		FROG_AMBIENT = sound("entity.frog.ambient");
		FROG_DEATH = sound("entity.frog.death");
		FROG_EAT = sound("entity.frog.eat");
		FROG_HURT = sound("entity.frog.hurt");
		FROG_LAY_SPAWN = sound("entity.frog.lay_spawn");
		FROG_LONG_JUMP = sound("entity.frog.long_jump");
		FROG_STEP = sound("entity.frog.step");
		FROG_TONGUE = sound("entity.frog.tongue");
		TADPOLE_DEATH = sound("entity.tadpole.death");
		TADPOLE_FLOP = sound("entity.tadpole.flop");
		TADPOLE_GROW_UP = sound("entity.tadpole.grow_up");
		TADPOLE_HURT = sound("entity.tadpole.hurt");
		BUCKET_EMPTY_TADPOLE = sound("item.bucket.empty_tadpole");
		BUCKET_FILL_TADPOLE = sound("item.bucket.fill_tadpole");
		FROGSPAWN_HATCH = sound("block.frogspawn.hatch");
		// ---- batch 10 ----
		BUBBLE_COLUMN_UPWARDS_AMBIENT = sound("block.bubble_column.upwards_ambient");
		BUBBLE_COLUMN_UPWARDS_INSIDE = sound("block.bubble_column.upwards_inside");
		BUBBLE_COLUMN_WHIRLPOOL_AMBIENT = sound("block.bubble_column.whirlpool_ambient");
		BUBBLE_COLUMN_WHIRLPOOL_INSIDE = sound("block.bubble_column.whirlpool_inside");
		BUBBLE_COLUMN_BUBBLE_POP = sound("block.bubble_column.bubble_pop");
		CONDUIT_ACTIVATE = sound("block.conduit.activate");
		CONDUIT_AMBIENT = sound("block.conduit.ambient");
		CONDUIT_AMBIENT_SHORT = sound("block.conduit.ambient.short");
		CONDUIT_ATTACK_TARGET = sound("block.conduit.attack.target");
		CONDUIT_DEACTIVATE = sound("block.conduit.deactivate");
		DOLPHIN_AMBIENT = sound("entity.dolphin.ambient");
		DOLPHIN_AMBIENT_WATER = sound("entity.dolphin.ambient_water");
		DOLPHIN_ATTACK = sound("entity.dolphin.attack");
		DOLPHIN_DEATH = sound("entity.dolphin.death");
		DOLPHIN_EAT = sound("entity.dolphin.eat");
		DOLPHIN_HURT = sound("entity.dolphin.hurt");
		DOLPHIN_JUMP = sound("entity.dolphin.jump");
		DOLPHIN_PLAY = sound("entity.dolphin.play");
		DOLPHIN_SPLASH = sound("entity.dolphin.splash");
		DOLPHIN_SWIM = sound("entity.dolphin.swim");
		TURTLE_AMBIENT_LAND = sound("entity.turtle.ambient_land");
		TURTLE_DEATH = sound("entity.turtle.death");
		TURTLE_DEATH_BABY = sound("entity.turtle.death_baby");
		TURTLE_EGG_BREAK = sound("entity.turtle.egg_break");
		TURTLE_EGG_CRACK = sound("entity.turtle.egg_crack");
		TURTLE_EGG_HATCH = sound("entity.turtle.egg_hatch");
		TURTLE_HURT = sound("entity.turtle.hurt");
		TURTLE_HURT_BABY = sound("entity.turtle.hurt_baby");
		TURTLE_LAY_EGG = sound("entity.turtle.lay_egg");
		TURTLE_SHAMBLE = sound("entity.turtle.shamble");
		TURTLE_SHAMBLE_BABY = sound("entity.turtle.shamble_baby");
		TURTLE_SWIM = sound("entity.turtle.swim");
		ARMOR_EQUIP_TURTLE = sound("item.armor.equip_turtle");
		ZOMBIE_DESTROY_EGG = sound("entity.zombie.destroy_egg");
		BARREL_OPEN = sound("block.barrel.open");
		BARREL_CLOSE = sound("block.barrel.close");
		SMOKER_SMOKE = sound("block.smoker.smoke");
		BLASTFURNACE_FIRE_CRACKLE = sound("block.blastfurnace.fire_crackle");
		COMPOSTER_EMPTY = sound("block.composter.empty");
		COMPOSTER_FILL = sound("block.composter.fill");
		COMPOSTER_FILL_SUCCESS = sound("block.composter.fill_success");
		COMPOSTER_READY = sound("block.composter.ready");
		BELL_USE = sound("block.bell.use");
		BELL_RESONATE = sound("block.bell.resonate");
		GRINDSTONE_USE = sound("block.grindstone.use");
		STONECUTTER_TAKE_RESULT = sound("ui.stonecutter.take_result");
		STONECUTTER_SELECT_RECIPE = sound("ui.stonecutter.select_recipe");
		LOOM_SELECT_PATTERN = sound("ui.loom.select_pattern");
		LOOM_TAKE_RESULT = sound("ui.loom.take_result");
		CARTOGRAPHY_TABLE_TAKE_RESULT = sound("ui.cartography_table.take_result");
		BOOK_PUT = sound("item.book.put");
		BOOK_PAGE_TURN = sound("item.book.page_turn");
		SWEET_BERRY_BUSH_PICK = sound("block.sweet_berry_bush.pick_berries");
		SCULK = type("sculk");
		SCULK_VEIN = type("sculk_vein");
		SCULK_SENSOR = type("sculk_sensor");
		SCULK_SHRIEKER = type("sculk_shrieker");
		SCULK_CATALYST = type("sculk_catalyst");
		SCULK_CHARGE = sound("block.sculk.charge");
		SCULK_SPREAD = sound("block.sculk.spread");
		SCULK_CATALYST_BLOOM = sound("block.sculk_catalyst.bloom");
		SCULK_SENSOR_CLICKING = sound("block.sculk_sensor.clicking");
		SCULK_SENSOR_CLICKING_STOP = sound("block.sculk_sensor.clicking_stop");
		SCULK_SHRIEKER_SHRIEK = sound("block.sculk_shrieker.shriek");
		WARDEN_AGITATED = sound("entity.warden.agitated");
		WARDEN_AMBIENT = sound("entity.warden.ambient");
		WARDEN_ANGRY = sound("entity.warden.angry");
		WARDEN_ATTACK_IMPACT = sound("entity.warden.attack_impact");
		WARDEN_DEATH = sound("entity.warden.death");
		WARDEN_DIG = sound("entity.warden.dig");
		WARDEN_EMERGE = sound("entity.warden.emerge");
		WARDEN_HEARTBEAT = sound("entity.warden.heartbeat");
		WARDEN_HURT = sound("entity.warden.hurt");
		WARDEN_LISTENING = sound("entity.warden.listening");
		WARDEN_LISTENING_ANGRY = sound("entity.warden.listening_angry");
		WARDEN_NEARBY_CLOSE = sound("entity.warden.nearby_close");
		WARDEN_NEARBY_CLOSER = sound("entity.warden.nearby_closer");
		WARDEN_NEARBY_CLOSEST = sound("entity.warden.nearby_closest");
		WARDEN_ROAR = sound("entity.warden.roar");
		WARDEN_SNIFF = sound("entity.warden.sniff");
		WARDEN_SONIC_BOOM = sound("entity.warden.sonic_boom");
		WARDEN_SONIC_CHARGE = sound("entity.warden.sonic_charge");
		WARDEN_STEP = sound("entity.warden.step");
		WARDEN_TENDRIL_CLICKS = sound("entity.warden.tendril_clicks");
		MUSIC_DISC_5 = sound("music_disc.5");
		MUSIC_DISC_OTHERSIDE = sound("music_disc.otherside");
		PHANTOM_AMBIENT = sound("entity.phantom.ambient");
		PHANTOM_BITE = sound("entity.phantom.bite");
		PHANTOM_DEATH = sound("entity.phantom.death");
		PHANTOM_FLAP = sound("entity.phantom.flap");
		PHANTOM_HURT = sound("entity.phantom.hurt");
		PHANTOM_SWOOP = sound("entity.phantom.swoop");
		FOX_AGGRO = sound("entity.fox.aggro");
		FOX_AMBIENT = sound("entity.fox.ambient");
		FOX_BITE = sound("entity.fox.bite");
		FOX_DEATH = sound("entity.fox.death");
		FOX_EAT = sound("entity.fox.eat");
		FOX_HURT = sound("entity.fox.hurt");
		FOX_SCREECH = sound("entity.fox.screech");
		FOX_SLEEP = sound("entity.fox.sleep");
		FOX_SNIFF = sound("entity.fox.sniff");
		FOX_SPIT = sound("entity.fox.spit");
		FOX_TELEPORT = sound("entity.fox.teleport");
		PANDA_AGGRESSIVE_AMBIENT = sound("entity.panda.aggressive_ambient");
		PANDA_AMBIENT = sound("entity.panda.ambient");
		PANDA_BITE = sound("entity.panda.bite");
		PANDA_CANT_BREED = sound("entity.panda.cant_breed");
		PANDA_DEATH = sound("entity.panda.death");
		PANDA_EAT = sound("entity.panda.eat");
		PANDA_HURT = sound("entity.panda.hurt");
		PANDA_PRE_SNEEZE = sound("entity.panda.pre_sneeze");
		PANDA_SNEEZE = sound("entity.panda.sneeze");
		PANDA_STEP = sound("entity.panda.step");
		PANDA_WORRIED_AMBIENT = sound("entity.panda.worried_ambient");
		PILLAGER_AMBIENT = sound("entity.pillager.ambient");
		PILLAGER_CELEBRATE = sound("entity.pillager.celebrate");
		PILLAGER_DEATH = sound("entity.pillager.death");
		PILLAGER_HURT = sound("entity.pillager.hurt");
		RAVAGER_AMBIENT = sound("entity.ravager.ambient");
		RAVAGER_ATTACK = sound("entity.ravager.attack");
		RAVAGER_CELEBRATE = sound("entity.ravager.celebrate");
		RAVAGER_DEATH = sound("entity.ravager.death");
		RAVAGER_HURT = sound("entity.ravager.hurt");
		RAVAGER_ROAR = sound("entity.ravager.roar");
		RAVAGER_STEP = sound("entity.ravager.step");
		RAVAGER_STUNNED = sound("entity.ravager.stunned");
		VINDICATOR_CELEBRATE = sound("entity.vindicator.celebrate");
		EVOKER_CELEBRATE = sound("entity.evoker.celebrate");
		WITCH_CELEBRATE = sound("entity.witch.celebrate");
		RAID_HORN = sound("event.raid.horn");
		POINTED_DRIPSTONE = type("pointed_dripstone");
		DRIPSTONE_BLOCK = type("dripstone_block");
		POWDER_SNOW = type("powder_snow");
		POINTED_DRIPSTONE_LAND = sound("block.pointed_dripstone.land");
		POINTED_DRIPSTONE_DRIP_LAVA = sound("block.pointed_dripstone.drip_lava");
		POINTED_DRIPSTONE_DRIP_WATER = sound("block.pointed_dripstone.drip_water");
		POINTED_DRIPSTONE_DRIP_LAVA_INTO_CAULDRON = sound("block.pointed_dripstone.drip_lava_into_cauldron");
		POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON = sound("block.pointed_dripstone.drip_water_into_cauldron");
		BUCKET_EMPTY_POWDER_SNOW = sound("item.bucket.empty_powder_snow");
		BUCKET_FILL_POWDER_SNOW = sound("item.bucket.fill_powder_snow");
		PLAYER_HURT_FREEZE = sound("entity.player.hurt_freeze");
		SKELETON_CONVERTED_TO_STRAY = sound("entity.skeleton.converted_to_stray");
		GOAT_AMBIENT = sound("entity.goat.ambient");
		GOAT_DEATH = sound("entity.goat.death");
		GOAT_EAT = sound("entity.goat.eat");
		GOAT_HORN_BREAK = sound("entity.goat.horn_break");
		GOAT_HURT = sound("entity.goat.hurt");
		GOAT_LONG_JUMP = sound("entity.goat.long_jump");
		GOAT_MILK = sound("entity.goat.milk");
		GOAT_PREPARE_RAM = sound("entity.goat.prepare_ram");
		GOAT_RAM_IMPACT = sound("entity.goat.ram_impact");
		GOAT_STEP = sound("entity.goat.step");
		GOAT_SCREAMING_AMBIENT = sound("entity.goat.screaming.ambient");
		GOAT_SCREAMING_DEATH = sound("entity.goat.screaming.death");
		GOAT_SCREAMING_EAT = sound("entity.goat.screaming.eat");
		GOAT_SCREAMING_HURT = sound("entity.goat.screaming.hurt");
		GOAT_SCREAMING_LONG_JUMP = sound("entity.goat.screaming.long_jump");
		GOAT_SCREAMING_MILK = sound("entity.goat.screaming.milk");
		GOAT_SCREAMING_PREPARE_RAM = sound("entity.goat.screaming.prepare_ram");
		GOAT_SCREAMING_RAM_IMPACT = sound("entity.goat.screaming.ram_impact");
		GOAT_HORN[0] = sound("item.goat_horn.sound.0");
		GOAT_HORN[1] = sound("item.goat_horn.sound.1");
		GOAT_HORN[2] = sound("item.goat_horn.sound.2");
		GOAT_HORN[3] = sound("item.goat_horn.sound.3");
		GOAT_HORN[4] = sound("item.goat_horn.sound.4");
		GOAT_HORN[5] = sound("item.goat_horn.sound.5");
		GOAT_HORN[6] = sound("item.goat_horn.sound.6");
		GOAT_HORN[7] = sound("item.goat_horn.sound.7");
		VILLAGER_WORK_FARMER = sound("entity.villager.work_farmer");
		VILLAGER_WORK_FISHERMAN = sound("entity.villager.work_fisherman");
		VILLAGER_WORK_SHEPHERD = sound("entity.villager.work_shepherd");
		VILLAGER_WORK_FLETCHER = sound("entity.villager.work_fletcher");
		VILLAGER_WORK_LIBRARIAN = sound("entity.villager.work_librarian");
		VILLAGER_WORK_CARTOGRAPHER = sound("entity.villager.work_cartographer");
		VILLAGER_WORK_CLERIC = sound("entity.villager.work_cleric");
		VILLAGER_WORK_ARMORER = sound("entity.villager.work_armorer");
		VILLAGER_WORK_WEAPONSMITH = sound("entity.villager.work_weaponsmith");
		VILLAGER_WORK_TOOLSMITH = sound("entity.villager.work_toolsmith");
		VILLAGER_WORK_BUTCHER = sound("entity.villager.work_butcher");
		VILLAGER_WORK_MASON = sound("entity.villager.work_mason");
		VILLAGER_CELEBRATE = sound("entity.villager.celebrate");
		CAT_STRAY_AMBIENT = sound("entity.cat.stray_ambient");
		CAT_EAT = sound("entity.cat.eat");
		CAT_BEG_FOR_FOOD = sound("entity.cat.beg_for_food");
		OCELOT_AMBIENT = sound("entity.ocelot.ambient");
		OCELOT_HURT = sound("entity.ocelot.hurt");
		OCELOT_DEATH = sound("entity.ocelot.death");
		ALLAY_AMBIENT_WITH_ITEM = sound("entity.allay.ambient_with_item");
		ALLAY_AMBIENT_WITHOUT_ITEM = sound("entity.allay.ambient_without_item");
		ALLAY_DEATH = sound("entity.allay.death");
		ALLAY_HURT = sound("entity.allay.hurt");
		ALLAY_ITEM_GIVEN = sound("entity.allay.item_given");
		ALLAY_ITEM_TAKEN = sound("entity.allay.item_taken");
		ALLAY_ITEM_THROWN = sound("entity.allay.item_thrown");
		VILLAGER_WORK_LEATHERWORKER = sound("entity.villager.work_leatherworker");
		SWEET_BERRY_BUSH = new SoundType(1.0F, 1.0F, sound("block.sweet_berry_bush.break"), get("block.grass.step"),
				sound("block.sweet_berry_bush.place"), get("block.grass.hit"), get("block.grass.fall"));
		// (by BiomeNether120.Kind: wastes, soul sand valley, crimson forest, warped forest, basalt deltas)
		NETHER_LOOP = new SoundEvent[5];
		NETHER_MOOD = new SoundEvent[5];
		NETHER_ADDITIONS = new SoundEvent[5];
		NETHER_MUSIC = new SoundEvent[5];
		NETHER_LOOP[0] = sound("ambient.nether_wastes.loop");
		NETHER_MOOD[0] = sound("ambient.nether_wastes.mood");
		NETHER_ADDITIONS[0] = sound("ambient.nether_wastes.additions");
		NETHER_LOOP[1] = sound("ambient.soul_sand_valley.loop");
		NETHER_MOOD[1] = sound("ambient.soul_sand_valley.mood");
		NETHER_ADDITIONS[1] = sound("ambient.soul_sand_valley.additions");
		NETHER_LOOP[2] = sound("ambient.crimson_forest.loop");
		NETHER_MOOD[2] = sound("ambient.crimson_forest.mood");
		NETHER_ADDITIONS[2] = sound("ambient.crimson_forest.additions");
		NETHER_LOOP[3] = sound("ambient.warped_forest.loop");
		NETHER_MOOD[3] = sound("ambient.warped_forest.mood");
		NETHER_ADDITIONS[3] = sound("ambient.warped_forest.additions");
		NETHER_LOOP[4] = sound("ambient.basalt_deltas.loop");
		NETHER_MOOD[4] = sound("ambient.basalt_deltas.mood");
		NETHER_ADDITIONS[4] = sound("ambient.basalt_deltas.additions");
		// (1.20 gives the warped forest no music of its own: it plays the overworld's)
		NETHER_MUSIC[0] = sound("music.nether.nether_wastes");
		NETHER_MUSIC[1] = sound("music.nether.soul_sand_valley");
		NETHER_MUSIC[2] = sound("music.nether.crimson_forest");
		NETHER_MUSIC[4] = sound("music.nether.basalt_deltas");
		// Minecraft 1.20 batch 14
		NOTE_IRON_XYLOPHONE = sound("block.note_block.iron_xylophone");
		NOTE_COW_BELL = sound("block.note_block.cow_bell");
		NOTE_DIDGERIDOO = sound("block.note_block.didgeridoo");
		NOTE_BIT = sound("block.note_block.bit");
		NOTE_BANJO = sound("block.note_block.banjo");
		NOTE_IMITATE[0] = sound("block.note_block.imitate.skeleton");
		NOTE_IMITATE[1] = sound("block.note_block.imitate.wither_skeleton");
		NOTE_IMITATE[2] = sound("block.note_block.imitate.zombie");
		NOTE_IMITATE[4] = sound("block.note_block.imitate.creeper");
		NOTE_IMITATE[5] = sound("block.note_block.imitate.ender_dragon");
		NOTE_IMITATE[6] = sound("block.note_block.imitate.piglin");
		// Minecraft 1.20 batch 16
		PUMPKIN_CARVE = sound("block.pumpkin.carve");
		ZOMBIFIED_PIGLIN_AMBIENT = sound("entity.zombified_piglin.ambient");
		ZOMBIFIED_PIGLIN_ANGRY = sound("entity.zombified_piglin.angry");
		ZOMBIFIED_PIGLIN_DEATH = sound("entity.zombified_piglin.death");
		ZOMBIFIED_PIGLIN_HURT = sound("entity.zombified_piglin.hurt");
		WANDERING_TRADER_AMBIENT = sound("entity.wandering_trader.ambient");
		WANDERING_TRADER_DEATH = sound("entity.wandering_trader.death");
		WANDERING_TRADER_HURT = sound("entity.wandering_trader.hurt");
		WANDERING_TRADER_NO = sound("entity.wandering_trader.no");
		WANDERING_TRADER_YES = sound("entity.wandering_trader.yes");
		WANDERING_TRADER_TRADE = sound("entity.wandering_trader.trade");
		WANDERING_TRADER_DISAPPEARED = sound("entity.wandering_trader.disappeared");
		WANDERING_TRADER_REAPPEARED = sound("entity.wandering_trader.reappeared");
		WANDERING_TRADER_DRINK_MILK = sound("entity.wandering_trader.drink_milk");
		WANDERING_TRADER_DRINK_POTION = sound("entity.wandering_trader.drink_potion");
		// Minecraft 1.20 batch 18
		MOOSHROOM_CONVERT = sound("entity.mooshroom.convert");
		MOOSHROOM_EAT = sound("entity.mooshroom.eat");
		MOOSHROOM_MILK = sound("entity.mooshroom.milk");
		MOOSHROOM_SUSPICIOUS_MILK = sound("entity.mooshroom.suspicious_milk");
		IRON_GOLEM_REPAIR = sound("entity.iron_golem.repair");
		IRON_GOLEM_DAMAGE = sound("entity.iron_golem.damage");
		OVERWORLD_MUSIC = new SoundEvent[19];
		OVERWORLD_MUSIC[0] = sound("music.overworld.badlands");
		OVERWORLD_MUSIC[1] = sound("music.overworld.bamboo_jungle");
		OVERWORLD_MUSIC[2] = sound("music.overworld.cherry_grove");
		OVERWORLD_MUSIC[3] = sound("music.overworld.deep_dark");
		OVERWORLD_MUSIC[4] = sound("music.overworld.desert");
		OVERWORLD_MUSIC[5] = sound("music.overworld.dripstone_caves");
		OVERWORLD_MUSIC[6] = sound("music.overworld.flower_forest");
		OVERWORLD_MUSIC[7] = sound("music.overworld.forest");
		OVERWORLD_MUSIC[8] = sound("music.overworld.frozen_peaks");
		OVERWORLD_MUSIC[9] = sound("music.overworld.grove");
		OVERWORLD_MUSIC[10] = sound("music.overworld.jagged_peaks");
		OVERWORLD_MUSIC[11] = sound("music.overworld.jungle");
		OVERWORLD_MUSIC[12] = sound("music.overworld.lush_caves");
		OVERWORLD_MUSIC[13] = sound("music.overworld.meadow");
		OVERWORLD_MUSIC[14] = sound("music.overworld.old_growth_taiga");
		OVERWORLD_MUSIC[15] = sound("music.overworld.snowy_slopes");
		OVERWORLD_MUSIC[16] = sound("music.overworld.sparse_jungle");
		OVERWORLD_MUSIC[17] = sound("music.overworld.stony_peaks");
		OVERWORLD_MUSIC[18] = sound("music.overworld.swamp");
		UNDER_WATER_MUSIC = sound("music.under_water");
	}

	/** The hanging sign sounds for a wood ("bamboo" and "cherry" have their own, like 1.20). */
	public static SoundType hangingSign(String wood) {
		if ("bamboo".equals(wood)) {
			return BAMBOO_WOOD_HANGING_SIGN;
		} else if ("cherry".equals(wood)) {
			return CHERRY_WOOD_HANGING_SIGN;
		} else if ("crimson".equals(wood) || "warped".equals(wood)) {
			return NETHER_WOOD_HANGING_SIGN;
		}
		return HANGING_SIGN;
	}
}
