package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockGrowingPlant;
import net.minecraft.block.BlockNylium;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the features of the 1.20 Nether biomes, ported
 * from 1.20's HugeFungusFeature, NetherForestVegetationFeature,
 * TwistingVinesFeature, WeepingVinesFeature, BasaltPillarFeature,
 * DeltaFeature, BasaltColumnsFeature and ReplaceBlobsFeature. Bone meal on
 * nylium and fungi uses the same code.
 */
public final class WorldGenNether120 {
	private WorldGenNether120() {
	}

	private static final int FLAGS = 2;

	private static boolean isAir(World w, BlockPos p) {
		return w.isAirBlock(p);
	}

	private static void set(World w, BlockPos p, IBlockState s) {
		w.setBlockState(p, s, FLAGS);
	}

	// ---------------------------------------------------------------- huge fungi

	/** 1.20's HugeFungusFeature. {@code planted}: grown from a fungus with bone meal. */
	public static boolean hugeFungus(World w, EaglercraftRandom rand, BlockPos origin, boolean warped, boolean planted) {
		Block base = warped ? AeroBlocks.WARPED_NYLIUM : AeroBlocks.CRIMSON_NYLIUM;

		if (w.getBlockState(origin.down()).getBlock() != base) {
			return false;
		}

		IBlockState stem = (warped ? AeroBlocks.WARPED.log : AeroBlocks.CRIMSON.log).getDefaultState();
		IBlockState hat = (warped ? AeroBlocks.WARPED_WART_BLOCK : Blocks.NETHER_WART_BLOCK).getDefaultState();
		IBlockState decor = AeroBlocks.SHROOMLIGHT.getDefaultState();
		int height = MathHelper.getInt(rand, 4, 13);

		if (rand.nextInt(12) == 0) {
			height *= 2;
		}

		if (!planted && origin.getY() + height + 1 >= 128) {
			return false;
		}

		boolean big = !planted && rand.nextFloat() < 0.06F;
		w.setBlockState(origin, Blocks.AIR.getDefaultState(), 4);
		placeStem(w, rand, origin, stem, height, big, planted);
		placeHat(w, rand, origin, hat, decor, height, big, planted, !warped);
		return true;
	}

	private static boolean replaceable(World w, BlockPos p, boolean planted) {
		IBlockState s = w.getBlockState(p);

		if (s.getMaterial() == Material.AIR || s.getBlock().isReplaceable(w, p)) {
			return true;
		}

		// a planted fungus may grow through plants and its own wart and shroomlights
		return planted && (s.getMaterial() == Material.PLANTS || s.getBlock() == AeroBlocks.SHROOMLIGHT
				|| s.getBlock() == AeroBlocks.WARPED_WART_BLOCK || s.getBlock() == Blocks.NETHER_WART_BLOCK);
	}

	private static void placeStem(World w, EaglercraftRandom rand, BlockPos origin, IBlockState stem, int height,
			boolean big, boolean planted) {
		int r = big ? 1 : 0;

		for (int x = -r; x <= r; ++x) {
			for (int z = -r; z <= r; ++z) {
				boolean corner = big && Math.abs(x) == r && Math.abs(z) == r;

				for (int y = 0; y < height; ++y) {
					BlockPos p = origin.add(x, y, z);

					if (replaceable(w, p, true)) {
						if (planted) {
							if (!isAir(w, p.down()) && !isAir(w, p)) {
								w.destroyBlock(p, true);
							}

							w.setBlockState(p, stem, 3);
						} else if (corner) {
							if (rand.nextFloat() < 0.1F) {
								set(w, p, stem);
							}
						} else {
							set(w, p, stem);
						}
					}
				}
			}
		}
	}

	private static void placeHat(World w, EaglercraftRandom rand, BlockPos origin, IBlockState hat, IBlockState decor,
			int height, boolean big, boolean planted, boolean crimson) {
		int i = Math.min(rand.nextInt(1 + height / 3) + 5, height);
		int j = height - i;

		for (int k = j; k <= height; ++k) {
			int l = k < height - rand.nextInt(3) ? 2 : 1;

			if (i > 8 && k < j + 4) {
				l = 3;
			}

			if (big) {
				++l;
			}

			for (int x = -l; x <= l; ++x) {
				for (int z = -l; z <= l; ++z) {
					boolean edgeX = x == -l || x == l;
					boolean edgeZ = z == -l || z == l;
					boolean inner = !edgeX && !edgeZ && k != height;
					boolean corner = edgeX && edgeZ;
					boolean low = k < j + 3;
					BlockPos p = origin.add(x, k, z);

					if (replaceable(w, p, false)) {
						if (planted && !isAir(w, p.down()) && !isAir(w, p)) {
							w.destroyBlock(p, true);
						}

						if (low) {
							if (!inner) {
								hatDrop(w, rand, p, hat, crimson);
							}
						} else if (inner) {
							hatBlock(w, rand, p, hat, decor, 0.1F, 0.2F, crimson ? 0.1F : 0.0F);
						} else if (corner) {
							hatBlock(w, rand, p, hat, decor, 0.01F, 0.7F, crimson ? 0.083F : 0.0F);
						} else {
							hatBlock(w, rand, p, hat, decor, 5.0E-4F, 0.98F, crimson ? 0.07F : 0.0F);
						}
					}
				}
			}
		}
	}

	private static void hatBlock(World w, EaglercraftRandom rand, BlockPos p, IBlockState hat, IBlockState decor,
			float decorChance, float hatChance, float vineChance) {
		if (rand.nextFloat() < decorChance) {
			set(w, p, decor);
		} else if (rand.nextFloat() < hatChance) {
			set(w, p, hat);

			if (rand.nextFloat() < vineChance) {
				vinesUnderHat(w, rand, p);
			}
		}
	}

	private static void hatDrop(World w, EaglercraftRandom rand, BlockPos p, IBlockState hat, boolean crimson) {
		if (w.getBlockState(p.down()).getBlock() == hat.getBlock()) {
			set(w, p, hat);
		} else if ((double) rand.nextFloat() < 0.15D) {
			set(w, p, hat);

			if (crimson && rand.nextInt(11) == 0) {
				vinesUnderHat(w, rand, p);
			}
		}
	}

	private static void vinesUnderHat(World w, EaglercraftRandom rand, BlockPos p) {
		BlockPos below = p.down();

		if (isAir(w, below)) {
			int n = MathHelper.getInt(rand, 1, 5);

			if (rand.nextInt(7) == 0) {
				n *= 2;
			}

			vineColumn(w, rand, below, n, false, 14, 15);
		}
	}

	// ---------------------------------------------------------------- vines

	/**
	 * 1.20's placeWeepingVinesColumn (and the twisting one, upwards): {@code len}
	 * blocks of vine, the last one the head, with an age from minAge to maxAge.
	 */
	public static void vineColumn(World w, EaglercraftRandom rand, BlockPos start, int len, boolean twisting,
			int minAge, int maxAge) {
		Block head = twisting ? AeroBlocks.TWISTING_VINES : AeroBlocks.WEEPING_VINES;
		Block body = twisting ? AeroBlocks.TWISTING_VINES_PLANT : AeroBlocks.WEEPING_VINES_PLANT;
		EnumFacing dir = twisting ? EnumFacing.UP : EnumFacing.DOWN;
		BlockPos p = start;

		for (int i = 1; i <= len; ++i) {
			if (isAir(w, p)) {
				if (i == len || !isAir(w, p.offset(dir))) {
					set(w, p, head.getDefaultState().withProperty(BlockGrowingPlant.AGE,
							Integer.valueOf(MathHelper.getInt(rand, minAge, maxAge))));
					break;
				}

				set(w, p, body.getDefaultState());
			}

			p = p.offset(dir);
		}
	}

	/** 1.20's TwistingVinesFeature (worldgen 8, 4, 8; bone meal 3, 1, 2). */
	public static boolean twistingVines(World w, EaglercraftRandom rand, BlockPos origin, int spreadWidth,
			int spreadHeight, int maxHeight) {
		if (badTwistingSpot(w, origin)) {
			return false;
		}

		for (int i = 0; i < spreadWidth * spreadWidth; ++i) {
			BlockPos p = origin.add(MathHelper.getInt(rand, -spreadWidth, spreadWidth),
					MathHelper.getInt(rand, -spreadHeight, spreadHeight),
					MathHelper.getInt(rand, -spreadWidth, spreadWidth));
			p = firstAirAboveGround(w, p);

			if (p != null && !badTwistingSpot(w, p)) {
				int len = MathHelper.getInt(rand, 1, maxHeight);

				if (rand.nextInt(6) == 0) {
					len *= 2;
				}

				if (rand.nextInt(5) == 0) {
					len = 1;
				}

				vineColumn(w, rand, p, len, true, 10, 15);
			}
		}

		return true;
	}

	private static BlockPos firstAirAboveGround(World w, BlockPos p) {
		do {
			p = p.up();

			if (p.getY() >= 127) {
				return null;
			}
		} while (!isAir(w, p) || isAir(w, p.down()) && p.getY() > 0 && !isAir(w, p.down()));

		while (p.getY() > 1 && isAir(w, p.down())) {
			p = p.down();
		}

		return isAir(w, p) ? p : null;
	}

	private static boolean badTwistingSpot(World w, BlockPos p) {
		if (!isAir(w, p)) {
			return true;
		}

		Block b = w.getBlockState(p.down()).getBlock();
		return b != Blocks.NETHERRACK && b != AeroBlocks.WARPED_NYLIUM && b != AeroBlocks.WARPED_WART_BLOCK;
	}

	/** 1.20's WeepingVinesFeature: wart on the roof, and weeping vines hanging from it. */
	public static boolean weepingVines(World w, EaglercraftRandom rand, BlockPos origin) {
		if (!isAir(w, origin)) {
			return false;
		}

		Block above = w.getBlockState(origin.up()).getBlock();

		if (above != Blocks.NETHERRACK && above != Blocks.NETHER_WART_BLOCK) {
			return false;
		}

		IBlockState wart = Blocks.NETHER_WART_BLOCK.getDefaultState();
		set(w, origin, wart);

		for (int i = 0; i < 200; ++i) {
			BlockPos p = origin.add(rand.nextInt(6) - rand.nextInt(6), rand.nextInt(2) - rand.nextInt(5),
					rand.nextInt(6) - rand.nextInt(6));

			if (isAir(w, p)) {
				int touching = 0;

				for (EnumFacing f : EnumFacing.values()) {
					Block b = w.getBlockState(p.offset(f)).getBlock();

					if (b == Blocks.NETHERRACK || b == Blocks.NETHER_WART_BLOCK) {
						++touching;
					}

					if (touching > 1) {
						break;
					}
				}

				if (touching == 1) {
					set(w, p, wart);
				}
			}
		}

		for (int i = 0; i < 100; ++i) {
			BlockPos p = origin.add(rand.nextInt(8) - rand.nextInt(8), rand.nextInt(2) - rand.nextInt(7),
					rand.nextInt(8) - rand.nextInt(8));

			if (isAir(w, p)) {
				Block b = w.getBlockState(p.up()).getBlock();

				if (b == Blocks.NETHERRACK || b == Blocks.NETHER_WART_BLOCK) {
					int len = MathHelper.getInt(rand, 1, 8);

					if (rand.nextInt(6) == 0) {
						len *= 2;
					}

					if (rand.nextInt(5) == 0) {
						len = 1;
					}

					vineColumn(w, rand, p, len, false, 10, 15);
				}
			}
		}

		return true;
	}

	// ---------------------------------------------------------------- plants

	/**
	 * 1.20's NetherForestVegetationFeature with the crimson (roots 87, crimson
	 * fungus 11, warped fungus 1) or warped (roots 85, crimson roots 1, warped
	 * fungus 13, crimson fungus 1) plant mix, on nylium.
	 */
	public static boolean forestVegetation(World w, EaglercraftRandom rand, BlockPos origin, boolean warped,
			int spreadWidth, int spreadHeight) {
		if (!(w.getBlockState(origin.down()).getBlock() instanceof BlockNylium)) {
			return false;
		}

		int placed = 0;

		for (int k = 0; k < spreadWidth * spreadWidth; ++k) {
			BlockPos p = origin.add(rand.nextInt(spreadWidth) - rand.nextInt(spreadWidth),
					rand.nextInt(spreadHeight) - rand.nextInt(spreadHeight),
					rand.nextInt(spreadWidth) - rand.nextInt(spreadWidth));
			Block plant = forestPlant(rand, warped);

			if (isAir(w, p) && p.getY() > 0 && plant.canPlaceBlockAt(w, p)) {
				set(w, p, plant.getDefaultState());
				++placed;
			}
		}

		return placed > 0;
	}

	private static Block forestPlant(EaglercraftRandom rand, boolean warped) {
		if (warped) {
			int r = rand.nextInt(100);
			return r < 85 ? AeroBlocks.WARPED_ROOTS
					: r < 86 ? AeroBlocks.CRIMSON_ROOTS : r < 99 ? AeroBlocks.WARPED_FUNGUS : AeroBlocks.CRIMSON_FUNGUS;
		}

		int r = rand.nextInt(99);
		return r < 87 ? AeroBlocks.CRIMSON_ROOTS : r < 98 ? AeroBlocks.CRIMSON_FUNGUS : AeroBlocks.WARPED_FUNGUS;
	}

	/** Nether sprouts on nylium (1.20's NETHER_SPROUTS feature). */
	public static boolean netherSprouts(World w, EaglercraftRandom rand, BlockPos origin, int spreadWidth,
			int spreadHeight) {
		if (!(w.getBlockState(origin.down()).getBlock() instanceof BlockNylium)) {
			return false;
		}

		for (int k = 0; k < spreadWidth * spreadWidth; ++k) {
			BlockPos p = origin.add(rand.nextInt(spreadWidth) - rand.nextInt(spreadWidth),
					rand.nextInt(spreadHeight) - rand.nextInt(spreadHeight),
					rand.nextInt(spreadWidth) - rand.nextInt(spreadWidth));

			if (isAir(w, p) && AeroBlocks.NETHER_SPROUTS.canPlaceBlockAt(w, p)) {
				set(w, p, AeroBlocks.NETHER_SPROUTS.getDefaultState());
			}
		}

		return true;
	}

	/** A random patch of one plant on the floor (1.20's random_patch, e.g. patch_crimson_roots). */
	public static void patch(World w, EaglercraftRandom rand, BlockPos origin, IBlockState plant, int tries) {
		for (int i = 0; i < tries; ++i) {
			BlockPos p = origin.add(rand.nextInt(8) - rand.nextInt(8), rand.nextInt(4) - rand.nextInt(4),
					rand.nextInt(8) - rand.nextInt(8));

			if (isAir(w, p) && plant.getBlock().canPlaceBlockAt(w, p)) {
				set(w, p, plant);
			}
		}
	}

	// ---------------------------------------------------------------- soul sand valley, basalt deltas

	/** 1.20's BasaltPillarFeature: a basalt column from the ceiling down to the floor. */
	public static boolean basaltPillar(World w, EaglercraftRandom rand, BlockPos origin) {
		if (!isAir(w, origin) || isAir(w, origin.up())) {
			return false;
		}

		IBlockState basalt = AeroBlocks.BASALT.getDefaultState();
		BlockPos p = origin;
		boolean n = true, s = true, we = true, e = true;

		while (isAir(w, p)) {
			if (p.getY() <= 1) {
				return true;
			}

			set(w, p, basalt);
			n = n && hangOff(w, rand, p.north());
			s = s && hangOff(w, rand, p.south());
			we = we && hangOff(w, rand, p.west());
			e = e && hangOff(w, rand, p.east());
			p = p.down();
		}

		p = p.up();
		baseHangOff(w, rand, p.north());
		baseHangOff(w, rand, p.south());
		baseHangOff(w, rand, p.west());
		baseHangOff(w, rand, p.east());
		p = p.down();

		for (int i = -3; i < 4; ++i) {
			for (int j = -3; j < 4; ++j) {
				int k = Math.abs(i) * Math.abs(j);

				if (rand.nextInt(10) < 10 - k) {
					BlockPos q = p.add(i, 0, j);
					int l = 3;

					while (isAir(w, q.down())) {
						q = q.down();
						--l;

						if (l <= 0) {
							break;
						}
					}

					if (!isAir(w, q.down())) {
						set(w, q, basalt);
					}
				}
			}
		}

		return true;
	}

	private static boolean hangOff(World w, EaglercraftRandom rand, BlockPos p) {
		if (rand.nextInt(10) != 0) {
			set(w, p, AeroBlocks.BASALT.getDefaultState());
			return true;
		}

		return false;
	}

	private static void baseHangOff(World w, EaglercraftRandom rand, BlockPos p) {
		if (rand.nextBoolean()) {
			set(w, p, AeroBlocks.BASALT.getDefaultState());
		}
	}

	/** 1.20's DeltaFeature: a lava pool rimmed with magma, on an open floor. */
	public static boolean delta(World w, EaglercraftRandom rand, BlockPos origin) {
		boolean placed = false;
		boolean rims = rand.nextDouble() < 0.9D;
		int rx = rims ? rand.nextInt(3) : 0;
		int rz = rims ? rand.nextInt(3) : 0;
		boolean rim = rims && rx != 0 && rz != 0;
		int sx = 3 + rand.nextInt(5);
		int sz = 3 + rand.nextInt(5);
		int max = Math.max(sx, sz);

		for (int x = -sx; x <= sx; ++x) {
			for (int z = -sz; z <= sz; ++z) {
				if (Math.abs(x) + Math.abs(z) > max) {
					continue;
				}

				BlockPos p = origin.add(x, 0, z);

				if (deltaClear(w, p)) {
					if (rim) {
						placed = true;
						set(w, p, Blocks.MAGMA.getDefaultState());
					}

					BlockPos q = p.add(rx, 0, rz);

					if (deltaClear(w, q)) {
						placed = true;
						set(w, q, Blocks.LAVA.getDefaultState());
					}
				}
			}
		}

		return placed;
	}

	private static boolean deltaClear(World w, BlockPos p) {
		Block b = w.getBlockState(p).getBlock();

		if (b == Blocks.LAVA || b == Blocks.FLOWING_LAVA || b == Blocks.BEDROCK || b == Blocks.CHEST
				|| b == Blocks.MOB_SPAWNER || b == Blocks.NETHER_BRICK || b == Blocks.NETHER_BRICK_FENCE
				|| b == Blocks.NETHER_BRICK_STAIRS || b == Blocks.NETHER_WART) {
			return false;
		}

		for (EnumFacing f : EnumFacing.values()) {
			boolean air = isAir(w, p.offset(f));

			if (air && f != EnumFacing.UP || !air && f == EnumFacing.UP) {
				return false;
			}
		}

		return true;
	}

	/** 1.20's BasaltColumnsFeature: a cluster of basalt columns standing on the floor. */
	public static boolean basaltColumns(World w, EaglercraftRandom rand, BlockPos origin, int reach, int minHeight,
			int maxHeight) {
		BlockPos floor = findFloor(w, origin);

		if (floor == null) {
			return false;
		}

		IBlockState basalt = AeroBlocks.BASALT.getDefaultState();
		boolean any = false;
		int n = reach == 1 ? 1 + rand.nextInt(3) : 4 + rand.nextInt(6);

		for (int c = 0; c < n; ++c) {
			BlockPos col = c == 0 ? floor : floor.add(rand.nextInt(reach * 2 + 1) - reach, 0,
					rand.nextInt(reach * 2 + 1) - reach);
			col = findFloor(w, col.up(2));

			if (col == null || Math.abs(col.getY() - floor.getY()) > 3) {
				continue;
			}

			int h = MathHelper.getInt(rand, minHeight, maxHeight) - (c == 0 ? 0 : rand.nextInt(Math.max(1, maxHeight / 2)));

			for (int y = 0; y < h; ++y) {
				BlockPos p = col.up(y);
				Block b = w.getBlockState(p).getBlock();

				if (b == Blocks.LAVA || b == Blocks.FLOWING_LAVA) {
					continue;
				}

				if (!isAir(w, p)) {
					break;
				}

				set(w, p, basalt);
				any = true;
			}
		}

		return any;
	}

	/** The first air block above a solid floor, going down from {@code p} (or null). */
	private static BlockPos findFloor(World w, BlockPos p) {
		for (int i = 0; i < 24 && p.getY() > 1; ++i) {
			if (isAir(w, p) && w.getBlockState(p.down()).isFullCube()) {
				return p;
			}

			p = p.down();
		}

		return null;
	}

	/** 1.20's ReplaceBlobsFeature: netherrack in a lumpy ball turned into another block. */
	public static void replaceBlob(World w, EaglercraftRandom rand, BlockPos origin, IBlockState with, int minR, int maxR) {
		Block target = Blocks.NETHERRACK;
		BlockPos p = origin;

		while (p.getY() > 5 && w.getBlockState(p).getBlock() != target) {
			p = p.down();
		}

		if (w.getBlockState(p).getBlock() != target) {
			return;
		}

		int rx = MathHelper.getInt(rand, minR, maxR), ry = MathHelper.getInt(rand, minR, maxR),
				rz = MathHelper.getInt(rand, minR, maxR);
		int max = Math.max(rx, Math.max(ry, rz));

		for (int x = -rx; x <= rx; ++x) {
			for (int y = -ry; y <= ry; ++y) {
				for (int z = -rz; z <= rz; ++z) {
					if (Math.abs(x) + Math.abs(y) + Math.abs(z) > max) {
						continue;
					}

					BlockPos q = p.add(x, y, z);

					if (q.getY() > 0 && q.getY() < 127 && w.getBlockState(q).getBlock() == target) {
						set(w, q, with);
					}
				}
			}
		}
	}

	/** An ore vein in netherrack (1.20's ore_* features in the Nether). */
	public static void ore(World w, EaglercraftRandom rand, BlockPos p, IBlockState ore, int size) {
		new WorldGenMinable(ore, size, net.minecraft.block.state.pattern.BlockMatcher.forBlock(Blocks.NETHERRACK))
				.generate(w, rand, p);
	}
}
