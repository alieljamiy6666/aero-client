package net.minecraft.world.biome;

import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.monster.EntityPigZombie;

public class BiomeHell extends Biome {
	public BiomeHell(Biome.BiomeProperties properties) {
		super(properties);
		this.spawnableMonsterList.clear();
		this.spawnableCreatureList.clear();
		this.spawnableWaterCreatureList.clear();
		this.spawnableCaveCreatureList.clear();
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityGhast.class, 50, 4, 4));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityPigZombie.class, 100, 4, 4));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityMagmaCube.class, 2, 4, 4));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityEnderman.class, 1, 4, 4));
		// Aero Client (Minecraft 1.20): piglins roam the Nether wastes
		this.spawnableMonsterList
				.add(new Biome.SpawnListEntry(net.minecraft.entity.monster.EntityPiglin.class, 15, 4, 4));
		// and striders walk its lava seas (every 1.20 Nether biome has them)
		this.spawnableCreatureList
				.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityStrider.class, 60, 1, 2));
		this.theBiomeDecorator = new BiomeHellDecorator();
	}
}
