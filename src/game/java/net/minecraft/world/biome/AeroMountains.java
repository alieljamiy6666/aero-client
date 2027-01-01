package net.minecraft.world.biome;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.NoiseGeneratorSimplex;

/**
 * Aero Client (Minecraft 1.20 batch 16): 1.18's mountain biomes and 1.20's
 * cherry grove on 1.12's hills. 1.20 picks these by height (peaks at the top,
 * then slopes, then plateaus) and by its temperature, humidity and
 * "weirdness" noises; here each column of 1.12's windswept hills (and its
 * snowy mountains) gets one by its height in the bare terrain and three slow
 * noises of its own, once the land is made: so the land itself is 1.12's,
 * and doesn't move. Lower parts stay windswept hills, as in 1.20.
 *
 * <p>Peaks: frozen (cold, weirdness above 0) or jagged peaks, stony peaks
 * where it's warm. Slopes (not where it's warm): snowy slopes (dry) or grove.
 * Plateaus (temperate): meadow, or cherry grove (weirdness above 0 and dry);
 * wet ones stay hills, as 1.20 makes forests there.
 */
public final class AeroMountains {
	/** The heights (top of the bare terrain) where the peaks, slopes and plateaus start. */
	public static final int PEAK = 112, SLOPE = 100, PLATEAU = 88;

	private static long seed = Long.MIN_VALUE;
	private static NoiseGeneratorSimplex temperature, humidity, weirdness, edge;

	private AeroMountains() {
	}

	private static synchronized void ensure(long worldSeed) {
		if (temperature == null || worldSeed != seed) {
			EaglercraftRandom r = new EaglercraftRandom(worldSeed ^ 0x3A4E6D0C1F2B5L);
			temperature = new NoiseGeneratorSimplex(r);
			humidity = new NoiseGeneratorSimplex(r);
			weirdness = new NoiseGeneratorSimplex(r);
			edge = new NoiseGeneratorSimplex(r);
			seed = worldSeed;
		}
	}

	/** Which biomes get mountain biomes on their heights: windswept hills (all kinds) and snowy mountains. */
	public static boolean isHills(Biome b) {
		switch (Biome.getIdForBiome(b)) {
		case 3: case 20: case 34: case 131: case 162: case 13:
			return true;
		default:
			return false;
		}
	}

	/** 1.20's five temperature bands (0 frozen .. 4 hot) from a slow noise; snowy mountains are always 0. */
	static int temperatureIndex(Biome base, double x, double z) {
		if (Biome.getIdForBiome(base) == 13) {
			return 0;
		}

		double t = temperature.getValue(x / 1100.0D, z / 1100.0D) * 0.8D + temperature.getValue(x / 260.0D, z / 260.0D) * 0.2D;
		return t < -0.45D ? 0 : t < -0.15D ? 1 : t < 0.2D ? 2 : t < 0.55D ? 3 : 4;
	}

	/** The mountain biome for a column of {@code base} whose bare terrain is {@code height} high (or base). */
	public static Biome pick(long worldSeed, Biome base, int x, int z, int height) {
		if (AeroBiomes16.MEADOW == null || !isHills(base)) {
			return base;
		}

		ensure(worldSeed);
		// (the bands' edges wander by a few blocks, so they don't follow one height exactly)
		int wobble = (int) Math.round(edge.getValue(x / 40.0D, z / 40.0D) * 4.0D);
		int t = temperatureIndex(base, x, z);
		double w = weirdness.getValue(x / 700.0D, z / 700.0D);
		double hum = humidity.getValue(x / 900.0D, z / 900.0D);

		// 1.20's OverworldBiomeBuilder: peaks, then slopes, then plateaus
		if (height >= PEAK + wobble) {
			return t <= 2 ? (w < 0.0D ? AeroBiomes16.JAGGED_PEAKS : AeroBiomes16.FROZEN_PEAKS) : AeroBiomes16.STONY_PEAKS;
		}

		if (height >= SLOPE + wobble && t <= 2) {
			return hum < 0.0D ? AeroBiomes16.SNOWY_SLOPES : AeroBiomes16.GROVE;
		}

		if (height >= PLATEAU + wobble && (t == 1 || t == 2)) {
			// (temperate plateaus: meadow, or cherry grove where it's weird and dry; forests where it's wet)
			if (hum < (t == 1 ? -0.1D : 0.45D)) {
				return w > 0.0D && hum < (t == 1 ? -0.35D : 0.0D) ? AeroBiomes16.CHERRY_GROVE : AeroBiomes16.MEADOW;
			}
		}

		return base;
	}

	/**
	 * The biome a spot of a chunk that isn't made yet will have: the
	 * provider's, or on the hills the mountain biome of its bare land's height
	 * (for structures, which 1.20 places by the biome at their start).
	 */
	public static Biome beforeChunk(long worldSeed, net.minecraft.world.gen.ChunkGeneratorOverworld gen, int x, int z, Biome base) {
		if (gen == null || !isHills(base)) {
			return base;
		}

		return pick(worldSeed, base, x, z, gen.aeroSurfaceHeights(x >> 4, z >> 4)[(z & 15) << 4 | (x & 15)] - 1);
	}

	/**
	 * A new chunk's columns (biomes indexed x + z * 16): the mountain biomes on
	 * its hills, by the height of its bare terrain in {@code primer}.
	 */
	public static void zone(long worldSeed, int chunkX, int chunkZ, ChunkPrimer primer, Biome[] biomes) {
		int[] tops = null;

		for (int x = 0; x < 16; ++x) {
			for (int z = 0; z < 16; ++z) {
				Biome b = biomes[x + z * 16];

				if (isHills(b)) {
					if (tops == null) {
						tops = AeroBiomes16.tops(primer);
					}

					biomes[x + z * 16] = pick(worldSeed, b, chunkX * 16 + x, chunkZ * 16 + z, tops[x + z * 16]);
				}
			}
		}
	}
}
