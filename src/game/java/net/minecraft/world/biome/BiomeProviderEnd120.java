package net.minecraft.world.biome;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.gen.NoiseGeneratorSimplex;

/**
 * Aero Client (Minecraft 1.20 batch 16): 1.20's TheEndBiomeSource. The End
 * within 64 chunks of the middle; beyond, each chunk by the End islands'
 * height at its middle (1.20's EndIslandDensityFunction, with the island
 * noise made from the seed as 1.20 makes it, which is 1.12's End terrain's): End
 * Highlands above 0.25, End Midlands down to -0.0625, Small End Islands below
 * -0.21875, End Barrens between. So a seed's End biomes are 1.20's.
 */
public class BiomeProviderEnd120 extends BiomeProviderSingle {
	private final NoiseGeneratorSimplex islandNoise;
	private final Map<Long, Biome> cache = new java.util.LinkedHashMap<Long, Biome>(64, 0.75F, true) {
		protected boolean removeEldestEntry(Map.Entry<Long, Biome> eldest) {
			return this.size() > 1024;
		}
	};

	public BiomeProviderEnd120(World world) {
		super(Biomes.SKY);
		// 1.20's EndIslandDensityFunction: the seed's random, 17292 numbers on (what 1.12's End
		// generator's five octave noises take before its island noise), then the island noise
		EaglercraftRandom r = new EaglercraftRandom(world.getSeed(), !world.getWorldInfo().isOldEaglercraftRandom());

		for (int i = 0; i < 17292; ++i) {
			r.nextInt();
		}

		this.islandNoise = new NoiseGeneratorSimplex(r);
	}

	/** 1.20's EndIslandDensityFunction.getHeightValue (x, z in 8-block units). */
	public static float heightValue(NoiseGeneratorSimplex noise, int x, int z) {
		int i = x / 2;
		int j = z / 2;
		int k = x % 2;
		int l = z % 2;
		float f = 100.0F - MathHelper.sqrt((float) (x * x + z * z)) * 8.0F;
		f = MathHelper.clamp(f, -100.0F, 80.0F);

		for (int i1 = -12; i1 <= 12; ++i1) {
			for (int j1 = -12; j1 <= 12; ++j1) {
				long k1 = (long) (i + i1);
				long l1 = (long) (j + j1);

				if (k1 * k1 + l1 * l1 > 4096L && noise.getValue((double) k1, (double) l1) < (double) -0.9F) {
					float f1 = (MathHelper.abs((float) k1) * 3439.0F + MathHelper.abs((float) l1) * 147.0F) % 13.0F + 9.0F;
					float f2 = (float) (k - i1 * 2);
					float f3 = (float) (l - j1 * 2);
					float f4 = 100.0F - MathHelper.sqrt(f2 * f2 + f3 * f3) * f1;
					f4 = MathHelper.clamp(f4, -100.0F, 80.0F);
					f = Math.max(f, f4);
				}
			}
		}

		return f;
	}

	/** The biome of a chunk (all of it). */
	public Biome chunkBiome(int chunkX, int chunkZ) {
		if ((long) chunkX * (long) chunkX + (long) chunkZ * (long) chunkZ <= 4096L) {
			return Biomes.SKY;
		}

		Long key = Long.valueOf((long) chunkX << 32 ^ (chunkZ & 0xffffffffL));
		Biome b = this.cache.get(key);

		if (b == null) {
			// (its middle block, in 8-block units)
			int bx = (chunkX * 2 + 1) * 8, bz = (chunkZ * 2 + 1) * 8;
			double d = ((double) heightValue(this.islandNoise, bx / 8, bz / 8) - 8.0D) / 128.0D;
			b = d > 0.25D ? AeroBiomes16.END_HIGHLANDS
					: d >= -0.0625D ? AeroBiomes16.END_MIDLANDS
							: d < -0.21875D ? AeroBiomes16.SMALL_END_ISLANDS : AeroBiomes16.END_BARRENS;
			this.cache.put(key, b);
		}

		return b;
	}

	public Biome getBiome(BlockPos pos) {
		return this.chunkBiome(pos.getX() >> 4, pos.getZ() >> 4);
	}

	public Biome getBiome(BlockPos pos, Biome defaultBiome) {
		return this.getBiome(pos);
	}

	public Biome[] getBiomesForGeneration(Biome[] biomes, int x, int z, int width, int height) {
		if (biomes == null || biomes.length < width * height) {
			biomes = new Biome[width * height];
		}

		// (4-block cells)
		for (int j = 0; j < height; ++j) {
			for (int i = 0; i < width; ++i) {
				biomes[i + j * width] = this.chunkBiome((x + i) >> 2, (z + j) >> 2);
			}
		}

		return biomes;
	}

	public Biome[] getBiomes(@Nullable Biome[] list, int x, int z, int width, int depth) {
		if (list == null || list.length < width * depth) {
			list = new Biome[width * depth];
		}

		if ((x & 15) == 0 && (z & 15) == 0 && width == 16 && depth == 16) {
			Arrays.fill(list, 0, 256, this.chunkBiome(x >> 4, z >> 4));
			return list;
		}

		for (int j = 0; j < depth; ++j) {
			for (int i = 0; i < width; ++i) {
				list[i + j * width] = this.chunkBiome((x + i) >> 4, (z + j) >> 4);
			}
		}

		return list;
	}

	public Biome[] getBiomes(@Nullable Biome[] list, int x, int z, int width, int length, boolean cacheFlag) {
		return this.getBiomes(list, x, z, width, length);
	}

	@Nullable
	public BlockPos findBiomePosition(int x, int z, int range, List<Biome> biomes, EaglercraftRandom random) {
		for (int i = 0; i < 64; ++i) {
			int px = x - range + random.nextInt(range * 2 + 1), pz = z - range + random.nextInt(range * 2 + 1);

			if (biomes.contains(this.chunkBiome(px >> 4, pz >> 4))) {
				return new BlockPos(px, 0, pz);
			}
		}

		return null;
	}

	public boolean areBiomesViable(int x, int z, int radius, List<Biome> allowed) {
		for (int cx = (x - radius) >> 4; cx <= (x + radius) >> 4; ++cx) {
			for (int cz = (z - radius) >> 4; cz <= (z + radius) >> 4; ++cz) {
				if (!allowed.contains(this.chunkBiome(cx, cz))) {
					return false;
				}
			}
		}

		return true;
	}

	public boolean func_190944_c() {
		return false;
	}
}
