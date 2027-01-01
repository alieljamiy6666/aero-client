package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBamboo;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client: bamboo in jungles. 1.12 has no Bamboo Jungle biome, so every
 * jungle gets groves of bamboo (stalks built like 1.20's BambooFeature, some
 * with podzol under them). Runs after vanilla decoration with its own random
 * numbers, so vanilla generation for a seed is unchanged.
 */
public final class AeroBamboo {

	private AeroBamboo() {
	}

	public static void decorateJungle(World world, BlockPos chunkCorner) {
		EaglercraftRandom r = new EaglercraftRandom(
				world.getSeed() ^ (chunkCorner.getX() * 341873128712L + chunkCorner.getZ() * 132897987541L) ^ 0xBA3B00L);

		if (r.nextInt(3) == 0) {
			return; // about 2 chunks in 3 get a grove
		}

		BlockPos center = chunkCorner.add(r.nextInt(16) + 8, 0, r.nextInt(16) + 8);
		boolean podzol = r.nextInt(3) == 0;
		int stalks = 4 + r.nextInt(10);

		for (int i = 0; i < stalks; ++i) {
			BlockPos column = center.add(r.nextInt(9) - 4, 0, r.nextInt(9) - 4);
			BlockPos base = world.getTopSolidOrLiquidBlock(column);
			stalk(world, base, r, podzol);
		}
	}

	private static boolean replaceable(IBlockState state) {
		Material m = state.getMaterial();
		return m == Material.AIR || m == Material.PLANTS || m == Material.VINE && state.getBlock() != Blocks.VINE;
	}

	/** One stalk standing at {@code base} (the first free block above the ground). */
	public static boolean stalk(World world, BlockPos base, EaglercraftRandom r, boolean podzol) {
		IBlockState ground = world.getBlockState(base.down());
		Block g = ground.getBlock();

		if ((g != Blocks.GRASS && g != Blocks.DIRT) || !replaceable(world.getBlockState(base))) {
			return false;
		}

		if (podzol) {
			world.setBlockState(base.down(),
					Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.PODZOL), 2);
		}

		IBlockState trunk = AeroBlocks.BAMBOO_STALK.getDefaultState().withProperty(BlockBamboo.AGE, Integer.valueOf(1));
		int height = r.nextInt(12) + 5;
		BlockPos pos = base;

		for (int i = 0; i < height && (i == 0 ? replaceable(world.getBlockState(pos)) : world.isAirBlock(pos)); ++i) {
			world.setBlockState(pos, trunk, 2);
			pos = pos.up();
		}

		if (pos.getY() - base.getY() >= 3 && world.isAirBlock(pos)) {
			world.setBlockState(pos, trunk.withProperty(BlockBamboo.LEAVES, BlockBamboo.Leaves.LARGE)
					.withProperty(BlockBamboo.STAGE, Integer.valueOf(1)), 2);
			world.setBlockState(pos.down(), trunk.withProperty(BlockBamboo.LEAVES, BlockBamboo.Leaves.LARGE), 2);
			world.setBlockState(pos.down(2), trunk.withProperty(BlockBamboo.LEAVES, BlockBamboo.Leaves.SMALL), 2);
		}

		return true;
	}
}
