package net.minecraft.world.biome;

/**
 * Aero Client (Minecraft 1.20): the Dripstone Caves biome, underground like
 * Lush Caves (see {@link AeroCaveBiomes}). 1.20's mobs: the cave monsters and
 * bats, and drowned (95) in the water; no land animals.
 */
public class BiomeDripstoneCaves extends Biome {
	public BiomeDripstoneCaves(Biome.BiomeProperties properties) {
		super(properties);
		this.spawnableCreatureList.clear();
		this.spawnableWaterCreatureList.clear();
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(net.minecraft.entity.monster.EntityDrowned.class, 95, 4, 4));
		this.theBiomeDecorator.treesPerChunk = -999;
		this.theBiomeDecorator.flowersPerChunk = 0;
		this.theBiomeDecorator.grassPerChunk = 0;
	}

	/** 1.20's sky_color 7907327. */
	public int getSkyColorByTemp(float currentTemperature) {
		return 0x78A7FF;
	}
}
