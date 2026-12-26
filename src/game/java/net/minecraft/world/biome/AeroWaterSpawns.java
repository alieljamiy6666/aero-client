package net.minecraft.world.biome;

import net.minecraft.entity.monster.EntityDrowned;
import net.minecraft.entity.passive.EntityCod;
import net.minecraft.entity.passive.EntityPufferfish;
import net.minecraft.entity.passive.EntitySalmon;
import net.minecraft.entity.passive.EntityTropicalFish;

/**
 * Aero Client (Minecraft 1.20): the fish and drowned of the oceans and rivers,
 * with 1.20's weights and group sizes (data/minecraft/worldgen/biome/*.json).
 */
public final class AeroWaterSpawns {
	private AeroWaterSpawns() {
	}

	static void fish(Biome b, Class<? extends net.minecraft.entity.EntityLiving> c, int weight, int min, int max) {
		b.aeroWaterAmbientList.add(new Biome.SpawnListEntry(c, weight, min, max));
	}

	/** 1.20's dolphins (water creatures, groups of 1-2). */
	static void dolphins(Biome b, int weight) {
		b.spawnableWaterCreatureList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityDolphin.class, weight, 1, 2));
	}

	static void drowned(Biome b, int weight) {
		b.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityDrowned.class, weight, 1, 1));
	}

	/** The oceans and rivers 1.12 has. */
	static void apply() {
		for (int id : new int[] { 0, 24 }) { // ocean, deep ocean
			Biome b = Biome.getBiome(id);
			fish(b, EntityCod.class, 10, 3, 6);
			dolphins(b, 1);
			drowned(b, 5);
		}

		// batch 11: goats (groups of 1-3) in the mountains (1.20: snowy slopes, jagged and frozen peaks)
		for (int id : new int[] { 3, 13, 34, 131, 162 }) { // extreme hills (+, M), ice mountains
			Biome b = Biome.getBiome(id);

			if (b != null) {
				b.spawnableCreatureList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityGoat.class, 5, 1, 3));
			}
		}

		// batch 11 (part 4): foxes (groups of 2-4) in the taigas, and pandas in the jungles (with their bamboo)
		for (int id : new int[] { 5, 19, 30, 31, 32, 33, 133, 158, 160, 161 }) {
			Biome b = Biome.getBiome(id);

			if (b != null) {
				b.spawnableCreatureList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityFox.class, 8, 2, 4));
			}
		}

		for (int id : new int[] { 21, 22, 149 }) {
			Biome b = Biome.getBiome(id);

			if (b != null) {
				b.spawnableCreatureList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityPanda.class, 3, 1, 2));
			}
		}

		// 1.20's beach: sea turtles (groups of 2-5) on the sand
		Biome.getBiome(16).spawnableCreatureList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityTurtle.class, 5, 2, 5));

		Biome frozen = Biome.getBiome(10); // frozen ocean
		fish(frozen, EntitySalmon.class, 15, 1, 5);
		drowned(frozen, 5);
		Biome river = Biome.getBiome(7);
		fish(river, EntitySalmon.class, 5, 1, 5);
		drowned(river, 100);
		Biome frozenRiver = Biome.getBiome(11);
		fish(frozenRiver, EntitySalmon.class, 5, 1, 5);
		drowned(frozenRiver, 1);

		// 1.20's squids: only in oceans and rivers, as many as 1.20 has there (1.12 put 10 in every
		// biome's water, which also made dolphins far rarer than in 1.20)
		for (Biome b : Biome.REGISTRY) {
			b.spawnableWaterCreatureList.removeIf(e -> e.entityClass == net.minecraft.entity.passive.EntitySquid.class);
		}

		int[][] squids = { { 0, 1, 1, 4 }, { 24, 1, 1, 4 }, { 44, 10, 4, 4 }, { 45, 10, 1, 2 }, { 48, 8, 1, 4 },
				{ 46, 3, 1, 4 }, { 49, 3, 1, 4 }, { 10, 1, 1, 4 }, { 50, 1, 1, 4 }, { 7, 2, 1, 4 }, { 11, 2, 1, 4 } };

		for (int[] q : squids) {
			Biome.getBiome(q[0]).spawnableWaterCreatureList.add(0,
					new Biome.SpawnListEntry(net.minecraft.entity.passive.EntitySquid.class, q[1], q[2], q[3]));
		}
	}

	/** 1.20's warm ocean. */
	static void warm(Biome b) {
		fish(b, EntityPufferfish.class, 15, 1, 3);
		fish(b, EntityTropicalFish.class, 25, 8, 8);
		dolphins(b, 2);
		drowned(b, 5);
	}

	/** 1.20's lukewarm ocean (deep: fewer cod). */
	static void lukewarm(Biome b, boolean deep) {
		fish(b, EntityCod.class, deep ? 8 : 15, 3, 6);
		fish(b, EntityPufferfish.class, 5, 1, 3);
		fish(b, EntityTropicalFish.class, 25, 8, 8);
		dolphins(b, 2);
		drowned(b, 5);
	}

	/** 1.20's cold ocean. */
	static void cold(Biome b) {
		fish(b, EntityCod.class, 15, 3, 6);
		fish(b, EntitySalmon.class, 15, 1, 5);
		drowned(b, 5);
	}

	/** 1.20's frozen oceans. */
	static void frozen(Biome b) {
		fish(b, EntitySalmon.class, 15, 1, 5);
		drowned(b, 5);
	}
}
