package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockPinkPetals;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a Cherry tree.
 *
 * A short trunk with one or two branches that bend outwards and up, each topped
 * with a wide, flat canopy of pink cherry leaves that hang down at the edges.
 * Trees grown in the wild also scatter Pink Petals on the grass around them.
 */
public class WorldGenCherryTree extends WorldGenAbstractTree {

	/** Grown from a sapling (true) or generated with the world (false). */
	private final boolean fromSapling;

	public WorldGenCherryTree(boolean notify) {
		super(notify);
		this.fromSapling = notify;
	}

	private IBlockState log(EnumFacing.Axis axis) {
		BlockLog.EnumAxis a = axis == EnumFacing.Axis.X ? BlockLog.EnumAxis.X
				: (axis == EnumFacing.Axis.Z ? BlockLog.EnumAxis.Z : BlockLog.EnumAxis.Y);
		return AeroBlocks.CHERRY.log.getDefaultState().withProperty(BlockLog.LOG_AXIS, a);
	}

	private IBlockState leaf() {
		return AeroBlocks.CHERRY.leaves.getDefaultState().withProperty(BlockLeaves.CHECK_DECAY, Boolean.valueOf(false));
	}

	private boolean replaceable(World w, BlockPos p) {
		Material m = w.getBlockState(p).getMaterial();
		return m == Material.AIR || m == Material.LEAVES || m == Material.VINE || m == Material.PLANTS;
	}

	public boolean generate(World worldIn, EaglercraftRandom rand, BlockPos position) {
		int height = 5 + rand.nextInt(3);

		if (position.getY() < 1 || position.getY() + height + 4 > 256) {
			return false;
		}

		Block soil = worldIn.getBlockState(position.down()).getBlock();

		if (soil != Blocks.GRASS && soil != Blocks.DIRT && soil != Blocks.FARMLAND) {
			return false;
		}

		for (int dy = 0; dy <= height + 2; ++dy) {
			BlockPos p = position.up(dy);
			if (!worldIn.isBlockLoaded(p) || !this.canGrowInto(worldIn.getBlockState(p).getBlock())) {
				return false;
			}
		}

		this.setDirtAt(worldIn, position.down());

		// Trunk
		for (int dy = 0; dy < height; ++dy) {
			BlockPos p = position.up(dy);
			if (replaceable(worldIn, p)) {
				this.setBlockAndNotifyAdequately(worldIn, p, this.log(EnumFacing.Axis.Y));
			}
		}

		this.canopy(worldIn, rand, position.up(height - 1), 3 + rand.nextInt(2));

		// Branches: out sideways 2-3 blocks, rising as they go, each with its own canopy
		int branches = 1 + rand.nextInt(2);
		EnumFacing first = EnumFacing.Plane.HORIZONTAL.random(rand);

		for (int b = 0; b < branches; ++b) {
			EnumFacing dir = b == 0 ? first : first.getOpposite();
			BlockPos p = position.up(height - 3 + rand.nextInt(2));
			int len = 2 + rand.nextInt(2);

			for (int i = 0; i < len; ++i) {
				p = p.offset(dir);
				if (i > 0 && rand.nextBoolean()) {
					p = p.up();
				}
				if (!replaceable(worldIn, p)) {
					break;
				}
				this.setBlockAndNotifyAdequately(worldIn, p, this.log(dir.getAxis()));
			}

			BlockPos top = p.up();
			if (replaceable(worldIn, top)) {
				this.setBlockAndNotifyAdequately(worldIn, top, this.log(EnumFacing.Axis.Y));
			}
			this.canopy(worldIn, rand, top, 3);
		}

		if (!this.fromSapling) {
			this.petals(worldIn, rand, position);
		}

		return true;
	}

	/** A wide, flat blob of leaves with some leaves hanging below its edge. */
	private void canopy(World worldIn, EaglercraftRandom rand, BlockPos center, int radius) {
		for (int dx = -radius; dx <= radius; ++dx) {
			for (int dz = -radius; dz <= radius; ++dz) {
				for (int dy = -1; dy <= 2; ++dy) {
					double r = radius + 0.5D - (dy == 2 ? 1.5D : (dy == -1 ? 1.0D : 0.0D));
					double d = Math.sqrt(dx * dx + dz * dz);

					if (d > r || (d > r - 1.0D && rand.nextInt(3) == 0)) {
						continue;
					}

					BlockPos p = center.add(dx, dy, dz);

					if (worldIn.getBlockState(p).getMaterial() == Material.AIR) {
						this.setBlockAndNotifyAdequately(worldIn, p, this.leaf());

						if (dy == -1 && d > radius - 1.5D && rand.nextInt(3) == 0) {
							for (int h = 1; h <= 1 + rand.nextInt(2); ++h) {
								BlockPos hang = p.down(h);
								if (worldIn.getBlockState(hang).getMaterial() != Material.AIR) {
									break;
								}
								this.setBlockAndNotifyAdequately(worldIn, hang, this.leaf());
							}
						}
					}
				}
			}
		}
	}

	/** Pink petals on the grass around a wild cherry tree. */
	private void petals(World worldIn, EaglercraftRandom rand, BlockPos base) {
		for (int i = 0; i < 10; ++i) {
			BlockPos p = worldIn.getTopSolidOrLiquidBlock(base.add(rand.nextInt(9) - 4, 0, rand.nextInt(9) - 4));

			if (worldIn.isAirBlock(p) && worldIn.getBlockState(p.down()).getBlock() == Blocks.GRASS) {
				worldIn.setBlockState(p, AeroBlocks.PINK_PETALS.getDefaultState()
						.withProperty(BlockHorizontal.FACING, EnumFacing.Plane.HORIZONTAL.random(rand))
						.withProperty(BlockPinkPetals.FLOWER_AMOUNT, Integer.valueOf(1 + rand.nextInt(4))), 2);
			}
		}
	}

	/** Cherry groves for mountain biomes: a few trees close together on grass. */
	public static void decorateGrove(World worldIn, EaglercraftRandom rand, BlockPos chunkCorner) {
		WorldGenCherryTree gen = new WorldGenCherryTree(false);
		int trees = 1 + rand.nextInt(3);

		for (int i = 0; i < trees; ++i) {
			BlockPos p = worldIn.getTopSolidOrLiquidBlock(chunkCorner.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
			gen.generate(worldIn, rand, p);
		}
	}
}
