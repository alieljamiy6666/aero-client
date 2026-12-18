package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): where Suspicious Sand and Suspicious Gravel
 * generate. Everything here runs AFTER vanilla generation and uses its own
 * random numbers (made from the world seed and the position), so vanilla
 * terrain, structures, loot and mob spawns for a seed stay exactly the same.
 */
public final class AeroArchaeology {

	private AeroArchaeology() {
	}

	private static EaglercraftRandom rand(World world, BlockPos pos, long salt) {
		return new EaglercraftRandom(
				world.getSeed() ^ (pos.getX() * 341873128712L + pos.getZ() * 132897987541L + pos.getY() * 31L) ^ salt);
	}

	/**
	 * Desert well (like 1.20): one block of suspicious sand right under the
	 * water, and one a block deeper, both under the water or next to it.
	 */
	public static void desertWell(World world, BlockPos water) {
		EaglercraftRandom r = rand(world, water, 0x5EA5AB1EL);
		BlockPos[] spots = { water, water.east(), water.south(), water.west(), water.north() };
		place(world, spots[r.nextInt(spots.length)].down(1), AeroBlocks.SUSPICIOUS_SAND.getDefaultState());
		place(world, spots[r.nextInt(spots.length)].down(2), AeroBlocks.SUSPICIOUS_SAND.getDefaultState());
	}

	/**
	 * Ocean and river floors: now and then a block of the gravel floor is
	 * Suspicious Gravel. {@code pos} is the corner of the chunk being decorated.
	 */
	public static void seafloor(World world, BlockPos chunkCorner, int tries, int chance) {
		EaglercraftRandom r = rand(world, chunkCorner, 0x6A7E1L);

		for (int i = 0; i < tries; ++i) {
			if (r.nextInt(chance) != 0) {
				continue;
			}

			BlockPos column = chunkCorner.add(r.nextInt(16) + 8, 0, r.nextInt(16) + 8);
			BlockPos floor = world.getTopSolidOrLiquidBlock(column).down();

			if (floor.getY() > 1 && world.getBlockState(floor).getBlock() == Blocks.GRAVEL
					&& world.getBlockState(floor.up()).getMaterial() == Material.WATER) {
				place(world, floor, AeroBlocks.SUSPICIOUS_GRAVEL.getDefaultState());
			}
		}
	}

	/** Replaces a block with suspicious sand/gravel; it picks its loot when first brushed. */
	public static void place(World world, BlockPos pos, IBlockState state) {
		if (pos.getY() > 0 && world.getBlockState(pos).getMaterial() != Material.AIR) {
			world.setBlockState(pos, state, 2);
		}
	}
}
