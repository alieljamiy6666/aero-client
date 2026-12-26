package net.minecraft.world.gen.layer;

/**
 * Aero Client (Minecraft 1.20 batch 16): bamboo jungles. Jungles (and jungle
 * hills) in 3 of every 10 of {@link Regions}' areas (each about 256 blocks
 * across) become bamboo jungles (and their hills), as 1.20 makes a part of
 * its jungles bamboo jungles. Of the same height, so the land doesn't move.
 */
public class GenLayerAeroBamboo extends GenLayer {
	public static final int JUNGLE = 21, JUNGLE_HILLS = 22, BAMBOO_JUNGLE = 168, BAMBOO_JUNGLE_HILLS = 169;
	private final GenLayer biomes, regions;

	public GenLayerAeroBamboo(long seed, GenLayer biomes, GenLayer regions) {
		super(seed);
		this.biomes = biomes;
		this.regions = regions;
	}

	public void initWorldGenSeed(long seed) {
		this.biomes.initWorldGenSeed(seed);
		this.regions.initWorldGenSeed(seed);
		super.initWorldGenSeed(seed);
	}

	public int[] getInts(int areaX, int areaY, int areaWidth, int areaHeight) {
		int[] b = this.biomes.getInts(areaX, areaY, areaWidth, areaHeight);
		int[] copy = new int[b.length];
		System.arraycopy(b, 0, copy, 0, b.length);
		int[] r = this.regions.getInts(areaX, areaY, areaWidth, areaHeight);
		int[] out = IntCache.getIntCache(areaWidth * areaHeight);

		for (int i = 0; i < areaWidth * areaHeight; ++i) {
			int id = copy[i];
			boolean bamboo = r[i] < 3;
			out[i] = bamboo && id == JUNGLE ? BAMBOO_JUNGLE : bamboo && id == JUNGLE_HILLS ? BAMBOO_JUNGLE_HILLS : id;
		}

		return out;
	}

	/** Big areas, each a number 0-9. */
	public static class Regions extends GenLayer {
		public Regions(long seed) {
			super(seed);
		}

		public int[] getInts(int areaX, int areaY, int areaWidth, int areaHeight) {
			int[] out = IntCache.getIntCache(areaWidth * areaHeight);

			for (int j = 0; j < areaHeight; ++j) {
				for (int i = 0; i < areaWidth; ++i) {
					this.initChunkSeed((long) (areaX + i), (long) (areaY + j));
					out[i + j * areaWidth] = this.nextInt(10);
				}
			}

			return out;
		}
	}
}
