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
			DEEPSLATE_BRICKS, DEEPSLATE_TILES, TUFF, HONEY_BLOCK, CORAL_BLOCK;

	public static SoundEvent AMETHYST_BLOCK_CHIME, CHISELED_BOOKSHELF_INSERT, CHISELED_BOOKSHELF_INSERT_ENCHANTED,
			CHISELED_BOOKSHELF_PICKUP, CHISELED_BOOKSHELF_PICKUP_ENCHANTED, DECORATED_POT_SHATTER, SMITHING_TABLE_USE,
			AXE_STRIP, AXE_SCRAPE, BRUSH_GENERIC, BRUSH_SAND, BRUSH_GRAVEL, BRUSH_SAND_COMPLETE, BRUSH_GRAVEL_COMPLETE,
			HONEYCOMB_WAX_ON, AXE_WAX_OFF, SPYGLASS_USE, SPYGLASS_STOP_USING, HONEY_BOTTLE_DRINK, BEE_LOOP,
			BEE_LOOP_AGGRESSIVE, BEE_HURT, BEE_DEATH, BEE_STING, BEE_POLLINATE, BEEHIVE_DRIP, BEEHIVE_ENTER,
			BEEHIVE_EXIT, BEEHIVE_SHEAR, BEEHIVE_WORK, HONEY_BLOCK_SLIDE, CAMPFIRE_CRACKLE, DYE_USE,
			SIGN_WAXED_INTERACT_FAIL;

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
	}

	/** The hanging sign sounds for a wood ("bamboo" and "cherry" have their own, like 1.20). */
	public static SoundType hangingSign(String wood) {
		if ("bamboo".equals(wood)) {
			return BAMBOO_WOOD_HANGING_SIGN;
		} else if ("cherry".equals(wood)) {
			return CHERRY_WOOD_HANGING_SIGN;
		}
		return HANGING_SIGN;
	}
}
