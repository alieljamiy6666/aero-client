package net.minecraft.world.biome;

/**
 * Aero Client (Minecraft 1.20): the Deep Dark biome, deep underground (see
 * {@link AeroCaveBiomes}): sculk everywhere (see
 * net.minecraft.world.gen.feature.WorldGenSculk), ancient cities, and no mobs
 * spawn at all.
 */
public class BiomeDeepDark extends Biome {
	public BiomeDeepDark(Biome.BiomeProperties properties) {
		super(properties);
		this.spawnableCreatureList.clear();
		this.spawnableWaterCreatureList.clear();
		this.spawnableMonsterList.clear();
		this.spawnableCaveCreatureList.clear();
		this.theBiomeDecorator.treesPerChunk = -999;
		this.theBiomeDecorator.flowersPerChunk = 0;
		this.theBiomeDecorator.grassPerChunk = 0;
	}

	/** 1.20's sky_color 7907327. */
	public int getSkyColorByTemp(float currentTemperature) {
		return 0x78A7FF;
	}
}
