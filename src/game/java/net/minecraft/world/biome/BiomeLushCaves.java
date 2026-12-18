package net.minecraft.world.biome;

/**
 * Aero Client (Minecraft 1.20): the Lush Caves biome. Like 1.20 it is an
 * underground biome: it's what {@link AeroCaveBiomes} returns below the surface
 * of the areas that get lush caves (the surface keeps its own biome). 1.20's
 * mob lists: the usual cave monsters and bats, glow squids, axolotls (above
 * clay) and tropical fish in the water, no land animals.
 */
public class BiomeLushCaves extends Biome {
	public BiomeLushCaves(Biome.BiomeProperties properties) {
		super(properties);
		this.spawnableCreatureList.clear();
		this.spawnableWaterCreatureList.clear();
		this.spawnableWaterCreatureList
				.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityGlowSquid.class, 10, 4, 6));
		this.aeroAxolotlList.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityAxolotl.class, 10, 4, 6));
		this.aeroWaterAmbientList
				.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityTropicalFish.class, 25, 8, 8));
		this.theBiomeDecorator.treesPerChunk = -999;
		this.theBiomeDecorator.flowersPerChunk = 0;
		this.theBiomeDecorator.grassPerChunk = 0;
	}

	/** 1.20's sky_color 8103167. */
	public int getSkyColorByTemp(float currentTemperature) {
		return 0x7BA4FF;
	}
}
