package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.AeroBlocks11b;
import net.minecraft.block.AeroWaterlogging;
import net.minecraft.block.BlockPointedDripstone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.AeroCaveBiomes;

/**
 * Aero Client (Minecraft 1.20): the Dripstone Caves' features, in the caves
 * under the dripstone areas (see {@link AeroCaveBiomes}): dripstone clusters
 * (patches of dripstone blocks on the floor and ceiling with stalactites and
 * stalagmites, some meeting as columns), large dripstone (thick tapering
 * spikes), and single pointed dripstone. 1.12's caves are smaller than 1.20's,
 * so the tries look for cave floors and ceilings instead of landing at random.
 */
public final class WorldGenDripstone {
	private WorldGenDripstone() {
	}

	/** Stone that dripstone can replace (1.20's BASE_STONE_OVERWORLD, plus dirt and gravel). */
	private static boolean replaceable(IBlockState s) {
		return s.getBlock() == Blocks.STONE || s.getBlock() == AeroBlocks.DEEPSLATE || s.getBlock() == AeroBlocks.TUFF
				|| s.getBlock() == Blocks.DIRT || s.getBlock() == Blocks.GRAVEL || s.getBlock() == AeroBlocks11b.DRIPSTONE_BLOCK;
	}

	private static boolean open(World w, BlockPos p) {
		IBlockState s = w.getBlockState(p);
		return s.getBlock() == Blocks.AIR || AeroWaterlogging.isWaterSource(s) && s.getBlock() == Blocks.WATER;
	}

	private static boolean inCaves(World w, BlockPos p) {
		return AeroCaveBiomes.dripstoneArea(w, p.getX(), p.getZ())
				&& p.getY() < AeroCaveBiomes.groundHeight(w, p.getX(), p.getZ()) - AeroCaveBiomes.DEPTH;
	}

	public static void decorate(World w, EaglercraftRandom rand, int chunkX, int chunkZ) {
		int bx = chunkX * 16 + 8, bz = chunkZ * 16 + 8;

		if (!AeroCaveBiomes.dripstoneArea(w, bx + 8, bz + 8)) {
			return;
		}

		int surface = AeroCaveBiomes.groundHeight(w, bx + 8, bz + 8);

		if (surface < 24) {
			return;
		}

		int maxY = surface - AeroCaveBiomes.DEPTH;

		// dripstone clusters (1.20: 48-96 tries a chunk)
		int clusters = 48 + rand.nextInt(49);

		for (int i = 0; i < clusters; i++) {
			BlockPos p = new BlockPos(bx + rand.nextInt(16), 4 + rand.nextInt(maxY - 4), bz + rand.nextInt(16));

			if (open(w, p) && inCaves(w, p)) {
				cluster(w, rand, p, bx, bz);
			}
		}

		// large dripstone (1.20: 10-48 tries)
		int large = 10 + rand.nextInt(39);

		for (int i = 0; i < large; i++) {
			BlockPos p = new BlockPos(bx + 3 + rand.nextInt(10), 4 + rand.nextInt(maxY - 4), bz + 3 + rand.nextInt(10));

			if (open(w, p) && inCaves(w, p)) {
				largeDripstone(w, rand, p);
			}
		}

		// single pointed dripstone (1.20: 192-256 tries)
		int singles = 192 + rand.nextInt(65);

		for (int i = 0; i < singles; i++) {
			BlockPos p = new BlockPos(bx + rand.nextInt(16), 4 + rand.nextInt(maxY - 4), bz + rand.nextInt(16));

			if (!open(w, p) || !inCaves(w, p)) {
				continue;
			}

			boolean up = rand.nextBoolean();
			BlockPos s = surface(w, p, up ? EnumFacing.DOWN : EnumFacing.UP, 12);

			if (s != null) {
				EnumFacing tip = up ? EnumFacing.UP : EnumFacing.DOWN;
				column(w, s.offset(tip), tip, 1 + rand.nextInt(rand.nextFloat() < 0.2F ? 3 : 2), false);
			}
		}
	}

	/** The solid block found going from {@code p} in {@code dir} (within {@code max}), or null. */
	private static BlockPos surface(World w, BlockPos p, EnumFacing dir, int max) {
		BlockPos q = p;

		for (int i = 0; i < max; i++) {
			q = q.offset(dir);

			if (!open(w, q)) {
				return replaceable(w.getBlockState(q)) ? q : null;
			}
		}

		return null;
	}

	/** Free space from {@code p} (open) in {@code dir}, up to {@code max}. */
	private static int space(World w, BlockPos p, EnumFacing dir, int max) {
		int n = 0;
		BlockPos q = p;

		while (n < max && open(w, q)) {
			++n;
			q = q.offset(dir);
		}

		return n;
	}

	/**
	 * A column of pointed dripstone from {@code start} (next to its support) in
	 * {@code tip} direction (1.20's buildBaseToTipColumn), as long as there is room.
	 */
	static void column(World w, BlockPos start, EnumFacing tip, int length, boolean merge) {
		int room = space(w, start, tip, length);

		if (room <= 0) {
			return;
		}

		length = Math.min(length, room);
		BlockPos p = start;

		for (int i = 0; i < length; i++) {
			BlockPointedDripstone.Thickness t;

			if (i == length - 1) {
				t = merge ? BlockPointedDripstone.Thickness.TIP_MERGE : BlockPointedDripstone.Thickness.TIP;
			} else if (i == length - 2) {
				t = BlockPointedDripstone.Thickness.FRUSTUM;
			} else if (i == 0) {
				t = BlockPointedDripstone.Thickness.BASE;
			} else {
				t = BlockPointedDripstone.Thickness.MIDDLE;
			}

			boolean wet = w.getBlockState(p).getBlock() == Blocks.WATER;
			IBlockState s = AeroBlocks11b.POINTED_DRIPSTONE.getDefaultState()
					.withProperty(BlockPointedDripstone.VERTICAL_DIRECTION, tip).withProperty(BlockPointedDripstone.THICKNESS, t)
					.withProperty(AeroWaterlogging.WATERLOGGED, Boolean.valueOf(wet));
			w.setBlockState(p, s, 2);
			p = p.offset(tip);
		}
	}

	/** 1.20's dripstone_cluster: a patch of dripstone blocks on the floor and ceiling, with spikes. */
	private static void cluster(World w, EaglercraftRandom rand, BlockPos p, int bx, int bz) {
		int radius = 2 + rand.nextInt(5);
		double chance = 0.3D + rand.nextDouble() * 0.4D;

		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int x = p.getX() + dx, z = p.getZ() + dz;

				if (dx * dx + dz * dz > radius * radius || x < bx || x >= bx + 16 || z < bz || z >= bz + 16) {
					continue;
				}

				BlockPos c = new BlockPos(x, p.getY(), z);

				if (!open(w, c)) {
					continue;
				}

				BlockPos floor = surface(w, c, EnumFacing.DOWN, 10);
				BlockPos ceil = surface(w, c, EnumFacing.UP, 10);
				// (thinner spikes and fewer at the edge, like 1.20)
				double edge = 1.0D - Math.sqrt(dx * dx + dz * dz) / (radius + 1.0D);

				if (floor != null) {
					w.setBlockState(floor, AeroBlocks11b.DRIPSTONE_BLOCK.getDefaultState(), 2);

					if (rand.nextFloat() < 0.6F && replaceable(w.getBlockState(floor.down()))) {
						w.setBlockState(floor.down(), AeroBlocks11b.DRIPSTONE_BLOCK.getDefaultState(), 2);
					}
				}

				if (ceil != null) {
					w.setBlockState(ceil, AeroBlocks11b.DRIPSTONE_BLOCK.getDefaultState(), 2);

					if (rand.nextFloat() < 0.6F && replaceable(w.getBlockState(ceil.up()))) {
						w.setBlockState(ceil.up(), AeroBlocks11b.DRIPSTONE_BLOCK.getDefaultState(), 2);
					}
				}

				if (floor != null && ceil != null && rand.nextDouble() < chance * edge) {
					int gap = ceil.getY() - floor.getY() - 1;
					int down = 1 + rand.nextInt(Math.max(1, (int) (edge * 6)));
					int up = 1 + rand.nextInt(Math.max(1, (int) (edge * 5)));

					if (down + up >= gap && gap >= 2 && rand.nextFloat() < 0.6F) {
						// they meet: a column
						down = gap / 2 + (gap % 2);
						up = gap - down;
						column(w, ceil.down(), EnumFacing.DOWN, down, true);
						column(w, floor.up(), EnumFacing.UP, up, true);
					} else {
						down = Math.min(down, Math.max(1, gap - up - 1));
						up = Math.min(up, Math.max(0, gap - down - 1));
						column(w, ceil.down(), EnumFacing.DOWN, down, false);

						if (up > 0) {
							column(w, floor.up(), EnumFacing.UP, up, false);
						}
					}
				}
			}
		}
	}

	/** 1.20's large_dripstone: a thick dripstone spike from the ceiling and one from the floor. */
	private static void largeDripstone(World w, EaglercraftRandom rand, BlockPos p) {
		BlockPos floor = surface(w, p, EnumFacing.DOWN, 16);
		BlockPos ceil = surface(w, p, EnumFacing.UP, 16);

		if (floor == null || ceil == null) {
			return;
		}

		int gap = ceil.getY() - floor.getY() - 1;

		if (gap < 6) {
			return;
		}

		int radius = 1 + rand.nextInt(gap > 10 ? 2 : 1);
		spike(w, rand, ceil, EnumFacing.DOWN, radius, Math.min(gap / 2, 3 + rand.nextInt(6)));
		spike(w, rand, floor, EnumFacing.UP, radius, Math.min(gap / 2 - 1, 2 + rand.nextInt(6)));
	}

	private static void spike(World w, EaglercraftRandom rand, BlockPos base, EnumFacing dir, int radius, int height) {
		BlockPos center = base;

		for (int h = 1; h <= height; h++) {
			center = center.offset(dir);
			double r = radius * (1.0D - (double) h / (height + 1));

			if (r < 0.5D) {
				column(w, center, dir, 1 + rand.nextInt(2), false);
				return;
			}

			int ri = (int) Math.ceil(r);

			for (int dx = -ri; dx <= ri; dx++) {
				for (int dz = -ri; dz <= ri; dz++) {
					if (dx * dx + dz * dz <= r * r + 0.5D) {
						BlockPos q = center.add(dx, 0, dz);

						if (open(w, q)) {
							w.setBlockState(q, AeroBlocks11b.DRIPSTONE_BLOCK.getDefaultState(), 2);
						}
					}
				}
			}
		}

		column(w, center.offset(dir), dir, 1 + rand.nextInt(3), false);
	}
}
