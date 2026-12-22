package net.minecraft.world.gen.layer;

/**
 * Aero Client (Minecraft 1.20): 1.13's MixOceans layer. Every ocean takes the
 * temperature of {@link GenLayerAeroOceanTemp} (deep oceans their deep form);
 * oceans near land are never warm or frozen (lukewarm or cold instead), so
 * coasts don't jump from a desert to an iceberg.
 */
public class GenLayerAeroMixOceans extends GenLayer {
	public static final int OCEAN = 0, DEEP_OCEAN = 24, FROZEN = 10, WARM = 44, LUKEWARM = 45, COLD = 46,
			DEEP_LUKEWARM = 48, DEEP_COLD = 49, DEEP_FROZEN = 50, SWAMP = 6, MANGROVE_SWAMP = 51;
	/** From the temperature layer only: a normal ocean in the warmer half (not a biome id). */
	static final int WARMISH = 0x10000;
	private final GenLayer biomes;
	private final GenLayer temperatures;

	public GenLayerAeroMixOceans(long seed, GenLayer biomes, GenLayer temperatures) {
		super(seed);
		this.biomes = biomes;
		this.temperatures = temperatures;
	}

	public void initWorldGenSeed(long seed) {
		this.biomes.initWorldGenSeed(seed);
		this.temperatures.initWorldGenSeed(seed);
		super.initWorldGenSeed(seed);
	}

	public static boolean isOcean(int id) {
		return id == OCEAN || id == DEEP_OCEAN || id == FROZEN || id == WARM || id == LUKEWARM || id == COLD
				|| id == DEEP_LUKEWARM || id == DEEP_COLD || id == DEEP_FROZEN;
	}

	public int[] getInts(int areaX, int areaY, int areaWidth, int areaHeight) {
		int w = areaWidth + 16;
		int[] b = this.biomes.getInts(areaX - 8, areaY - 8, w, areaHeight + 16);
		int[] t = this.temperatures.getInts(areaX, areaY, areaWidth, areaHeight);
		int[] out = IntCache.getIntCache(areaWidth * areaHeight);

		for (int j = 0; j < areaHeight; ++j) {
			for (int i = 0; i < areaWidth; ++i) {
				int biome = b[i + 8 + (j + 8) * w];
				int temp = t[i + j * areaWidth];
				// 1.20 makes the swamps of the two warmest of its five temperatures mangrove swamps
				// (about 2 in 5 of them): here, where the ocean temperature noise is above 0.05
				boolean warm = temp == WARM || temp == LUKEWARM || temp == WARMISH;

				if (temp == WARMISH) {
					temp = OCEAN;
				}

				out[i + j * areaWidth] = isOcean(biome) ? mix(b, w, i + 8, j + 8, biome, temp)
						// (same height as a swamp, so the land doesn't change)
						: biome == SWAMP && warm ? MANGROVE_SWAMP : biome;
			}
		}

		return out;
	}

	private static int mix(int[] b, int w, int x, int z, int biome, int temp) {
		for (int dx = -8; dx <= 8; dx += 4) {
			for (int dz = -8; dz <= 8; dz += 4) {
				if (!isOcean(b[x + dx + (z + dz) * w])) {
					if (temp == WARM) {
						return LUKEWARM;
					}

					if (temp == FROZEN) {
						return COLD;
					}
				}
			}
		}

		if (biome == DEEP_OCEAN) {
			switch (temp) {
			case LUKEWARM:
				return DEEP_LUKEWARM;
			case OCEAN:
				return DEEP_OCEAN;
			case COLD:
				return DEEP_COLD;
			case FROZEN:
				return DEEP_FROZEN;
			default:
				break;
			}
		}

		return temp;
	}
}
