package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.ChunkPrimer;

/**
 * Aero Client (Minecraft 1.20): water in the caves, like 1.18's aquifers.
 * 1.12's caves are dry above the lava at the bottom; in 1.20 the world is
 * split into areas that each have a water level of their own, and cave air
 * below an area's level is water, so many caves (lush caves too) end in
 * underground lakes and flooded tunnels.
 *
 * Here the world is split into 32x32-block areas; about 45% are flooded, to a
 * level between y 16 and 51 (deeper than the sea, under the ground). Where a
 * flooded block would touch air it can't flood (an area with a lower level, the
 * open air outside, or lava), it is a stone (or deepslate) wall instead, like
 * 1.18's aquifer barriers, so the water stays put. It runs on the raw chunk
 * right after the caves and ravines are carved, with its own random numbers,
 * so the rest of the world generates exactly as before for the same seed.
 */
public final class AeroAquifers {
	private AeroAquifers() {
	}

	public static final int AREA = 32, MIN_LEVEL = 16, MAX_LEVEL = 51, BOTTOM = 10;

	/** The water level of the area holding block column (x, z): water below it, or -1 for a dry area. */
	public static int level(long seed, int x, int z) {
		int ax = Math.floorDiv(x, AREA), az = Math.floorDiv(z, AREA);
		EaglercraftRandom r = new EaglercraftRandom(seed ^ ((long) ax * 0x5DEECE66DL + (long) az * 0x2B992DDFA23249D6L)
				^ 0x6171756966657273L);
		r.nextInt();

		if (r.nextFloat() >= 0.45F) {
			return -1;
		}

		return MIN_LEVEL + r.nextInt(MAX_LEVEL - MIN_LEVEL + 1);
	}

	public static void flood(long seed, int chunkX, int chunkZ, ChunkPrimer primer, int seaLevel) {
		int x0 = chunkX << 4, z0 = chunkZ << 4;
		int[] levels = new int[256];
		int[] tops = new int[256];
		boolean any = false;

		for (int i = 0; i < 16; ++i) {
			for (int j = 0; j < 16; ++j) {
				int l = Math.min(level(seed, x0 + i, z0 + j), seaLevel - 4);
				levels[i << 4 | j] = l;
				any |= l > BOTTOM;
				int y = 255;

				while (y > 0 && primer.getBlockState(i, y, j).getMaterial() == Material.AIR) {
					--y;
				}

				tops[i << 4 | j] = y;
			}
		}

		if (!any) {
			return;
		}

		IBlockState water = Blocks.WATER.getDefaultState();

		// cave air under the level (and under the column's ground) is water
		for (int i = 0; i < 16; ++i) {
			for (int j = 0; j < 16; ++j) {
				int l = levels[i << 4 | j];
				int top = tops[i << 4 | j] - 4;

				for (int y = BOTTOM; y < l && y < top; ++y) {
					if (primer.getBlockState(i, y, j).getMaterial() == Material.AIR) {
						primer.setBlockState(i, y, j, water);
					}
				}
			}
		}

		// walls where the water would run out (a lower area, air it can't flood, lava, the chunk's edge
		// next to an area with a lower level)
		IBlockState stone = Blocks.STONE.getDefaultState();
		IBlockState deep = AeroBlocks.DEEPSLATE != null ? AeroBlocks.DEEPSLATE.getDefaultState() : stone;
		boolean changed = true;

		for (int pass = 0; pass < 4 && changed; ++pass) {
			changed = false;

			for (int i = 0; i < 16; ++i) {
				for (int j = 0; j < 16; ++j) {
					int l = levels[i << 4 | j];

					for (int y = BOTTOM; y < l; ++y) {
						if (primer.getBlockState(i, y, j) != water) {
							continue;
						}

						if (leaks(seed, primer, x0, z0, i, y, j, water)) {
							primer.setBlockState(i, y, j, y < AeroDeepslate.FADE_TO ? deep : stone);
							changed = true;
						}
					}
				}
			}
		}
	}

	private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

	private static boolean leaks(long seed, ChunkPrimer primer, int x0, int z0, int i, int y, int j, IBlockState water) {
		Material below = primer.getBlockState(i, y - 1, j).getMaterial();

		if (below == Material.AIR || below == Material.LAVA) {
			return true;
		}

		for (int[] d : SIDES) {
			int ni = i + d[0], nj = j + d[1];

			if (ni < 0 || ni > 15 || nj < 0 || nj > 15) {
				// the next chunk: it floods its own air at this height only if its area is as high
				if (level(seed, x0 + ni, z0 + nj) <= y) {
					return true;
				}
			} else {
				Material m = primer.getBlockState(ni, y, nj).getMaterial();

				if (m == Material.AIR || m == Material.LAVA) {
					return true;
				}
			}
		}

		return false;
	}
}
