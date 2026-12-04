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
			CHISELED_BOOKSHELF, DECORATED_POT, SUSPICIOUS_SAND, SUSPICIOUS_GRAVEL;

	public static SoundEvent AMETHYST_BLOCK_CHIME, CHISELED_BOOKSHELF_INSERT, CHISELED_BOOKSHELF_INSERT_ENCHANTED,
			CHISELED_BOOKSHELF_PICKUP, CHISELED_BOOKSHELF_PICKUP_ENCHANTED, DECORATED_POT_SHATTER, SMITHING_TABLE_USE,
			AXE_STRIP, AXE_SCRAPE, BRUSH_GENERIC, BRUSH_SAND, BRUSH_GRAVEL, BRUSH_SAND_COMPLETE, BRUSH_GRAVEL_COMPLETE;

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
