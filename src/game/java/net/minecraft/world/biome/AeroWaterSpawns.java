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

	static void drowned(Biome b, int weight) {
		b.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityDrowned.class, weight, 1, 1));
	}

	/** The oceans and rivers 1.12 has. */
	static void apply() {
		for (int id : new int[] { 0, 24 }) { // ocean, deep ocean
			Biome b = Biome.getBiome(id);
			fish(b, EntityCod.class, 10, 3, 6);
			drowned(b, 5);
		}

		Biome frozen = Biome.getBiome(10); // frozen ocean
		fish(frozen, EntitySalmon.class, 15, 1, 5);
		drowned(frozen, 5);
		Biome river = Biome.getBiome(7);
		fish(river, EntitySalmon.class, 5, 1, 5);
		drowned(river, 100);
		Biome frozenRiver = Biome.getBiome(11);
		fish(frozenRiver, EntitySalmon.class, 5, 1, 5);
		drowned(frozenRiver, 1);
	}

	/** 1.20's warm ocean. */
	static void warm(Biome b) {
		fish(b, EntityPufferfish.class, 15, 1, 3);
		fish(b, EntityTropicalFish.class, 25, 8, 8);
		drowned(b, 5);
	}

	/** 1.20's lukewarm ocean (deep: fewer cod). */
	static void lukewarm(Biome b, boolean deep) {
		fish(b, EntityCod.class, deep ? 8 : 15, 3, 6);
		fish(b, EntityPufferfish.class, 5, 1, 3);
		fish(b, EntityTropicalFish.class, 25, 8, 8);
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
