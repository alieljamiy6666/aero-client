package net.minecraft.world.biome;

public class BiomeOcean extends Biome {
	public BiomeOcean(Biome.BiomeProperties properties) {
		super(properties);
		this.spawnableCreatureList.clear();
	}

	public Biome.TempCategory getTempCategory() {
		return Biome.TempCategory.OCEAN;
	}

	public void decorate(net.minecraft.world.World worldIn, net.lax1dude.eaglercraft.EaglercraftRandom rand,
			net.minecraft.util.math.BlockPos pos) {
		super.decorate(worldIn, rand, pos);
		// Aero Client (Minecraft 1.20): suspicious gravel in the ocean floor (own random numbers)
		net.minecraft.world.gen.feature.AeroArchaeology.seafloor(worldIn, pos, 3, 4);
	}
}
