package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockShelfMushroom;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (26.3 backport): a tall, narrow Poplar tree.
 *
 * Trunk: 7-10 poplar logs. Crown: a slim spindle of leaves around the top of
 * the trunk, mixing red, orange and yellow poplar leaves so every tree looks
 * a little different. Shelf mushrooms sometimes grow on the trunk.
 */
public class WorldGenPoplarTree extends WorldGenAbstractTree {

	public WorldGenPoplarTree(boolean notify) {
		super(notify);
	}

	/**
	 * Forest decoration: up to {@code trees} Poplar trees and up to
	 * {@code shrubs} Red Shrubs on the grass of one chunk.
	 */
	public static void decorateForest(World worldIn, EaglercraftRandom rand, BlockPos chunkCorner, int trees,
			int shrubs) {
		WorldGenPoplarTree gen = new WorldGenPoplarTree(false);

		for (int i = 0; i < trees; ++i) {
			BlockPos p = worldIn.getTopSolidOrLiquidBlock(chunkCorner.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
			gen.generate(worldIn, rand, p);
		}

		IBlockState shrub = Blocks.RED_SHRUB.getDefaultState();

		for (int i = 0; i < shrubs; ++i) {
			BlockPos p = worldIn.getTopSolidOrLiquidBlock(chunkCorner.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));

			if (worldIn.isAirBlock(p) && worldIn.getBlockState(p.down()).getBlock() == Blocks.GRASS) {
				worldIn.setBlockState(p, shrub, 2);
			}
		}
	}

	private static IBlockState leafFor(EaglercraftRandom rand, int mainColor) {
		int c = rand.nextInt(10) < 6 ? mainColor : rand.nextInt(3);
		Block leaves = c == 0 ? Blocks.RED_POPLAR_LEAVES : (c == 1 ? Blocks.ORANGE_POPLAR_LEAVES : Blocks.YELLOW_POPLAR_LEAVES);
		return leaves.getDefaultState().withProperty(BlockLeaves.CHECK_DECAY, Boolean.valueOf(false));
	}

	public boolean generate(World worldIn, EaglercraftRandom rand, BlockPos position) {
		int height = 7 + rand.nextInt(4);

		if (position.getY() < 1 || position.getY() + height + 2 > 256) {
			return false;
		}

		Block soil = worldIn.getBlockState(position.down()).getBlock();

		if (soil != Blocks.GRASS && soil != Blocks.DIRT && soil != Blocks.FARMLAND) {
			return false;
		}

		// Room check: trunk column plus a radius-1 ring around the crown
		for (int y = position.getY(); y <= position.getY() + height + 1; ++y) {
			int r = y >= position.getY() + 3 ? 1 : 0;

			for (int x = position.getX() - r; x <= position.getX() + r; ++x) {
				for (int z = position.getZ() - r; z <= position.getZ() + r; ++z) {
					BlockPos p = new BlockPos(x, y, z);

					if (!worldIn.isBlockLoaded(p) || !this.canGrowInto(worldIn.getBlockState(p).getBlock())) {
						return false;
					}
				}
			}
		}

		this.setDirtAt(worldIn, position.down());
		int mainColor = rand.nextInt(3);
		int crownBottom = 3 + rand.nextInt(2);

		// Crown: radius 2 in the middle, radius 1 near the bottom and the tip
		for (int dy = crownBottom; dy <= height + 1; ++dy) {
			int fromTop = height + 1 - dy;
			int radius = (fromTop <= 1 || dy == crownBottom) ? 1 : 2;

			for (int dx = -radius; dx <= radius; ++dx) {
				for (int dz = -radius; dz <= radius; ++dz) {
					if (Math.abs(dx) == radius && Math.abs(dz) == radius && (radius == 1 || rand.nextInt(3) != 0)) {
						continue; // round off the corners
					}

					BlockPos p = position.add(dx, dy, dz);
					Material m = worldIn.getBlockState(p).getMaterial();

					if (m == Material.AIR || m == Material.LEAVES || m == Material.VINE) {
						this.setBlockAndNotifyAdequately(worldIn, p, leafFor(rand, mainColor));
					}
				}
			}
		}

		// Trunk
		for (int dy = 0; dy < height; ++dy) {
			BlockPos p = position.up(dy);
			Material m = worldIn.getBlockState(p).getMaterial();

			if (m == Material.AIR || m == Material.LEAVES || m == Material.VINE || m == Material.PLANTS) {
				this.setBlockAndNotifyAdequately(worldIn, p, Blocks.POPLAR_LOG.getDefaultState());
			}
		}

		// Shelf mushrooms on the lower trunk
		if (rand.nextInt(3) == 0) {
			for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
				if (rand.nextInt(2) == 0) {
					BlockPos p = position.up(1 + rand.nextInt(Math.max(1, crownBottom - 1))).offset(facing);

					if (worldIn.isAirBlock(p) && BlockShelfMushroom.canHangAt(worldIn, p, facing)) {
						this.setBlockAndNotifyAdequately(worldIn, p,
								Blocks.SHELF_MUSHROOM.getDefaultState().withProperty(BlockShelfMushroom.FACING, facing)
										.withProperty(BlockShelfMushroom.AGE, Integer.valueOf(rand.nextInt(2))));
					}
				}
			}
		}

		return true;
	}
}
