package net.minecraft.world.biome;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.NoiseGeneratorPerlin;

/**
 * Aero Client (Minecraft 1.20): the oceans added in 1.13 (warm, lukewarm and
 * cold, the deep lukewarm, cold and frozen oceans), 1.20's water and
 * under-water fog colors for every biome, 1.20's "frozen" temperature (patchy
 * sea ice) and the sandy floors of the warmer oceans.
 */
public final class AeroOceans {
	public static Biome MANGROVE_SWAMP;
	public static Biome WARM_OCEAN, LUKEWARM_OCEAN, COLD_OCEAN, DEEP_LUKEWARM_OCEAN, DEEP_COLD_OCEAN, DEEP_FROZEN_OCEAN;
	/** 1.20's FROZEN_TEMPERATURE_NOISE (3 octaves; 1.20 divides it by 7). */
	private static final NoiseGeneratorPerlin FROZEN_NOISE = new NoiseGeneratorPerlin(new EaglercraftRandom(3456L), 3);

	private AeroOceans() {
	}

	private static Biome.BiomeProperties ocean(String name, boolean deep, float temperature) {
		return new Biome.BiomeProperties(name).setBaseHeight(deep ? -1.8F : -1.0F).setHeightVariation(0.1F)
				.setTemperature(temperature).setRainfall(0.5F);
	}

	static void register() {
		// (1.12's ocean, deep ocean and frozen ocean are 1.20's)
		((BiomeOcean) Biome.getBiome(24)).aeroKind = BiomeOcean.Kind.DEEP_OCEAN;
		((BiomeOcean) Biome.getBiome(10)).aeroKind = BiomeOcean.Kind.FROZEN;
		Biome.registerBiome(44, "warm_ocean", new BiomeOcean(BiomeOcean.Kind.WARM, ocean("Warm Ocean", false, 0.5F)));
		Biome.registerBiome(45, "lukewarm_ocean",
				new BiomeOcean(BiomeOcean.Kind.LUKEWARM, ocean("Lukewarm Ocean", false, 0.5F)));
		Biome.registerBiome(46, "cold_ocean", new BiomeOcean(BiomeOcean.Kind.COLD, ocean("Cold Ocean", false, 0.5F)));
		Biome.registerBiome(48, "deep_lukewarm_ocean",
				new BiomeOcean(BiomeOcean.Kind.DEEP_LUKEWARM, ocean("Deep Lukewarm Ocean", true, 0.5F)));
		Biome.registerBiome(49, "deep_cold_ocean",
				new BiomeOcean(BiomeOcean.Kind.DEEP_COLD, ocean("Deep Cold Ocean", true, 0.5F)));
		Biome.registerBiome(50, "deep_frozen_ocean",
				new BiomeOcean(BiomeOcean.Kind.DEEP_FROZEN, ocean("Deep Frozen Ocean", true, 0.5F)));
		WARM_OCEAN = Biome.getBiome(44);
		LUKEWARM_OCEAN = Biome.getBiome(45);
		COLD_OCEAN = Biome.getBiome(46);
		DEEP_LUKEWARM_OCEAN = Biome.getBiome(48);
		DEEP_COLD_OCEAN = Biome.getBiome(49);
		DEEP_FROZEN_OCEAN = Biome.getBiome(50);
		AeroWaterSpawns.warm(WARM_OCEAN);
		AeroWaterSpawns.lukewarm(LUKEWARM_OCEAN, false);
		AeroWaterSpawns.lukewarm(DEEP_LUKEWARM_OCEAN, true);
		AeroWaterSpawns.cold(COLD_OCEAN);
		AeroWaterSpawns.cold(DEEP_COLD_OCEAN);
		AeroWaterSpawns.frozen(DEEP_FROZEN_OCEAN);
		// the mangrove swamp (swamps in warm places: see GenLayerAeroMixOceans)
		Biome.registerBiome(51, "mangrove_swamp", new BiomeMangroveSwamp(new Biome.BiomeProperties("Mangrove Swamp")
				.setBaseHeight(-0.2F).setHeightVariation(0.1F).setTemperature(0.8F).setRainfall(0.9F)));
		MANGROVE_SWAMP = Biome.getBiome(51);
	}

	/** 1.20's water_color and water_fog_color (data/minecraft/worldgen/biome/*.json); the rest are 4159204 / 329011. */
	static void waterColors() {
		for (Biome b : Biome.REGISTRY) {
			ResourceLocation id = Biome.REGISTRY.getNameForObject(b);
			String n = id == null ? "" : id.getResourcePath();

			if (n.equals("swampland") || n.equals("mutated_swampland")) {
				set(b, 6388580, 2302743);
				b.aeroCloserWaterFog = true;
			} else if (n.equals("frozen_ocean") || n.equals("deep_frozen_ocean") || n.equals("frozen_river")) {
				set(b, 3750089, 329011);
			} else if (n.equals("cold_ocean") || n.equals("deep_cold_ocean") || n.equals("cold_beach")
					|| n.equals("taiga_cold") || n.equals("taiga_cold_hills") || n.equals("mutated_taiga_cold")) {
				set(b, 4020182, 329011);
			} else if (n.equals("warm_ocean")) {
				set(b, 4445678, 270131);
			} else if (n.equals("lukewarm_ocean") || n.equals("deep_lukewarm_ocean")) {
				set(b, 4566514, 267827);
			} else if (n.equals("mangrove_swamp")) {
				set(b, 3832426, 5077600);
				b.aeroCloserWaterFog = true;
			}
		}
	}

	private static void set(Biome b, int water, int fog) {
		b.aeroWaterColor = water;
		b.aeroWaterFogColor = fog;
	}

	/**
	 * 1.20's FROZEN temperature modifier: most of a frozen ocean is 0.2
	 * (above freezing), so its sea ice comes in patches.
	 */
	static float frozen(BlockPos pos, float temperature) {
		// (1.20 scales its noise down by 7, then multiplies it by 7)
		double d0 = FROZEN_NOISE.getValue((double) pos.getX() * 0.05D, (double) pos.getZ() * 0.05D);
		double d1 = Biome.GRASS_COLOR_NOISE.getValue((double) pos.getX() * 0.2D, (double) pos.getZ() * 0.2D);

		if (d0 + d1 < 0.3D && Biome.GRASS_COLOR_NOISE.getValue((double) pos.getX() * 0.09D,
				(double) pos.getZ() * 0.09D) < 0.8D) {
			return 0.2F;
		}

		return temperature;
	}

	/**
	 * The warm and lukewarm oceans' floors are sand all over (1.13's sand
	 * "under water" material; 1.12 puts gravel in deep water).
	 */
	static void sandFloor(ChunkPrimer primer, int x, int z) {
		floor(primer, x, z, Blocks.SAND.getDefaultState());
	}

	/** The top 4 blocks of an under-water floor become {@code state} (sand, or mud in mangrove swamps). */
	static void floor(ChunkPrimer primer, int x, int z, net.minecraft.block.state.IBlockState state) {
		// (1.12's generateBiomeTerrain swaps x and z in the primer)
		int px = z & 15, pz = x & 15;
		int top = -1;

		for (int y = 255; y > 0; --y) {
			net.minecraft.block.state.IBlockState s = primer.getBlockState(px, y, pz);

			if (s.getMaterial() != net.minecraft.block.material.Material.AIR
					&& s.getMaterial() != net.minecraft.block.material.Material.WATER && s.getBlock() != Blocks.ICE) {
				top = y;
				break;
			}
		}

		if (top < 1 || primer.getBlockState(px, top + 1, pz).getMaterial() != net.minecraft.block.material.Material.WATER) {
			return; // (not under water)
		}

		for (int y = top; y > top - 4 && y > 0; --y) {
			net.minecraft.block.Block b = primer.getBlockState(px, y, pz).getBlock();

			if (b != Blocks.GRAVEL && b != Blocks.DIRT && b != Blocks.GRASS && b != Blocks.STONE && b != Blocks.SAND) {
				break;
			}

			primer.setBlockState(px, y, pz, state);
		}
	}
}
