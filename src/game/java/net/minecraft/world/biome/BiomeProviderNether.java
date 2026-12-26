package net.minecraft.world.biome;

import java.util.Arrays;
import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.NoiseGeneratorPerlin;

/**
 * Aero Client: the Minecraft 1.20 Nether's biomes (1.20's MultiNoiseBiomeSource
 * with the "nether" preset). Two smooth noises, temperature and vegetation,
 * pick the nearest of five points: nether wastes (0, 0), soul sand valley
 * (0, -0.5), crimson forest (0.4, 0), warped forest (0, 0.5, offset 0.375) and
 * basalt deltas (-0.5, 0, offset 0.175); the noises are scaled to spread
 * about as wide as 1.20's (each biome then covers 12-25% of the Nether).
 * 1.12 keeps one biome per column, so
 * they don't change with height like in 1.20.
 */
public class BiomeProviderNether extends BiomeProvider {
	private static final double[][] POINTS = { { 0.0D, 0.0D, 0.0D }, { 0.0D, -0.5D, 0.0D }, { 0.4D, 0.0D, 0.0D },
			{ 0.0D, 0.5D, 0.375D }, { -0.5D, 0.0D, 0.175D } };

	private final NoiseGeneratorPerlin temperature1, temperature2, vegetation1, vegetation2;

	public BiomeProviderNether(long seed) {
		EaglercraftRandom r = new EaglercraftRandom(seed ^ 0x4e65746865724c4cL);
		this.temperature1 = new NoiseGeneratorPerlin(r, 1);
		this.temperature2 = new NoiseGeneratorPerlin(r, 1);
		this.vegetation1 = new NoiseGeneratorPerlin(r, 1);
		this.vegetation2 = new NoiseGeneratorPerlin(r, 1);
	}

	public static Biome byIndex(int i) {
		switch (i) {
		case 1:
			return Biome.getBiome(170);
		case 2:
			return Biome.getBiome(171);
		case 3:
			return Biome.getBiome(172);
		case 4:
			return Biome.getBiome(173);
		default:
			return Biomes.HELL;
		}
	}

	/** The biome at block column (x, z). */
	public Biome biomeAt(int x, int z) {
		double t = 0.8D * (this.temperature1.getValue((double) x / 384.0D, (double) z / 384.0D)
				+ 0.5D * this.temperature2.getValue((double) x / 128.0D, (double) z / 128.0D));
		double h = 0.8D * (this.vegetation1.getValue((double) x / 384.0D, (double) z / 384.0D)
				+ 0.5D * this.vegetation2.getValue((double) x / 128.0D, (double) z / 128.0D));
		int best = 0;
		double bestD = Double.MAX_VALUE;

		for (int i = 0; i < POINTS.length; ++i) {
			double dt = t - POINTS[i][0], dh = h - POINTS[i][1];
			double d = dt * dt + dh * dh + POINTS[i][2] * POINTS[i][2];

			if (d < bestD) {
				bestD = d;
				best = i;
			}
		}

		return byIndex(best);
	}

	public Biome getBiome(BlockPos pos) {
		return this.biomeAt(pos.getX(), pos.getZ());
	}

	public Biome getBiome(BlockPos pos, Biome defaultBiome) {
		return this.biomeAt(pos.getX(), pos.getZ());
	}

	/** At 1/4 scale, like 1.12's generation biomes. */
	public Biome[] getBiomesForGeneration(Biome[] biomes, int x, int z, int width, int height) {
		if (biomes == null || biomes.length < width * height) {
			biomes = new Biome[width * height];
		}

		for (int i = 0; i < height; ++i) {
			for (int j = 0; j < width; ++j) {
				biomes[i * width + j] = this.biomeAt((x + j) * 4, (z + i) * 4);
			}
		}

		return biomes;
	}

	public Biome[] getBiomes(@Nullable Biome[] list, int x, int z, int width, int depth) {
		if (list == null || list.length < width * depth) {
			list = new Biome[width * depth];
		}

		for (int i = 0; i < depth; ++i) {
			for (int j = 0; j < width; ++j) {
				list[i * width + j] = this.biomeAt(x + j, z + i);
			}
		}

		return list;
	}

	public Biome[] getBiomes(@Nullable Biome[] listToReuse, int x, int z, int width, int length, boolean cacheFlag) {
		return this.getBiomes(listToReuse, x, z, width, length);
	}

	public boolean areBiomesViable(int x, int z, int radius, List<Biome> allowed) {
		for (int dx = -radius; dx <= radius; dx += Math.max(1, radius)) {
			for (int dz = -radius; dz <= radius; dz += Math.max(1, radius)) {
				if (!allowed.contains(this.biomeAt(x + dx, z + dz))) {
					return false;
				}
			}
		}

		return true;
	}

	@Nullable
	public BlockPos findBiomePosition(int x, int z, int range, List<Biome> biomes, EaglercraftRandom random) {
		BlockPos found = null;
		int n = 0;

		for (int dx = -range; dx <= range; dx += 4) {
			for (int dz = -range; dz <= range; dz += 4) {
				if (biomes.contains(this.biomeAt(x + dx, z + dz)) && (found == null || random.nextInt(n + 1) == 0)) {
					found = new BlockPos(x + dx, 0, z + dz);
					++n;
				}
			}
		}

		return found;
	}

	public boolean func_190944_c() {
		return false;
	}

	public Biome func_190943_d() {
		return Biomes.HELL;
	}

	public void cleanupCache() {
	}

	public float getTemperatureAtHeight(float t, int h) {
		return t;
	}

}
