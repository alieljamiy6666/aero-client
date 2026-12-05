package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.ChunkPrimer;

/**
 * Aero Client (Minecraft 1.20): the deepslate layer. 1.20 has deepslate below
 * y 0, fading into stone up to y 8. 1.12's world starts at 0, so here the
 * stone below y 8 becomes deepslate and it fades into stone up to y 16 -
 * the height where 1.12's diamonds, redstone and most lapis are, which are
 * in deepslate in 1.20 too.
 *
 * Ore veins that reach into deepslate become the deepslate ores there; the
 * andesite blobs (1 in 4 of them) become tuff (granite and diorite stay out of deepslate, like
 * 1.20); dirt and gravel blobs are the same in both. Caves, ravines, springs
 * and lava lakes treat deepslate like stone.
 *
 * New chunks only: the world you already explored keeps its stone.
 */
public final class AeroDeepslate {
	/** Everything below this is deepslate. */
	public static final int SOLID_BELOW = 8;
	/** From {@link #SOLID_BELOW} up to here, less and less deepslate. */
	public static final int FADE_TO = 16;

	private AeroDeepslate() {
	}

	public static boolean isDeepslate(Block block) {
		return block != null && block == AeroBlocks.DEEPSLATE;
	}

	/**
	 * Turns the stone at the bottom of a freshly shaped chunk into deepslate.
	 * Called right after the biome surface is placed, before caves are carved.
	 */
	public static void convertChunk(long seed, int chunkX, int chunkZ, ChunkPrimer primer) {
		if (AeroBlocks.DEEPSLATE == null) {
			return;
		}

		IBlockState stone = Blocks.STONE.getDefaultState();
		IBlockState deepslate = AeroBlocks.DEEPSLATE.getDefaultState();
		EaglercraftRandom r = new EaglercraftRandom(seed ^ (chunkX * 341873128712L + chunkZ * 132897987541L) ^ 0xDEE95L);

		for (int x = 0; x < 16; ++x) {
			for (int z = 0; z < 16; ++z) {
				for (int y = 1; y < FADE_TO; ++y) {
					boolean deep = y < SOLID_BELOW
							|| r.nextInt(FADE_TO - SOLID_BELOW) < FADE_TO - y; // 1.20's vertical gradient

					if (deep && primer.getBlockState(x, y, z) == stone) {
						primer.setBlockState(x, y, z, deepslate);
					}
				}
			}
		}
	}

	/**
	 * What an ore vein of {@code ore} (that normally replaces stone) puts where
	 * it meets deepslate, or null to leave the deepslate alone.
	 */
	public static IBlockState inDeepslate(IBlockState ore) {
		if (AeroBlocks.DEEPSLATE == null || ore == null) {
			return null;
		}

		Block b = ore.getBlock();
		Block deep = AeroBlocks.DEEPSLATE_ORES.get(b);

		if (deep != null) {
			return deep.getDefaultState();
		}

		if (b == Blocks.STONE && ore.getValue(BlockStone.VARIANT) == BlockStone.EnumType.ANDESITE) {
			return AeroBlocks.TUFF.getDefaultState();
		}

		if (b == Blocks.DIRT || b == Blocks.GRAVEL) {
			return ore;
		}

		return null;
	}
}
