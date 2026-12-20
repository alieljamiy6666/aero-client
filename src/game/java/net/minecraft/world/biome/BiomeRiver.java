package net.minecraft.world.biome;

public class BiomeRiver extends Biome {
	public BiomeRiver(Biome.BiomeProperties properties) {
		super(properties);
		this.spawnableCreatureList.clear();
	}

	public void decorate(net.minecraft.world.World worldIn, net.lax1dude.eaglercraft.EaglercraftRandom rand,
			net.minecraft.util.math.BlockPos pos) {
		super.decorate(worldIn, rand, pos);
		// Aero Client (Minecraft 1.20): suspicious gravel in the river floor (own random numbers)
		net.minecraft.world.gen.feature.AeroArchaeology.seafloor(worldIn, pos, 2, 6);

		// Aero Client (Minecraft 1.20): seagrass (not in frozen rivers)
		if (!this.isSnowyBiome()) {
			net.minecraft.world.gen.feature.AeroOceanFeatures.seagrass(worldIn, rand, pos, this, 48, 0.4F);
		}
	}
}
