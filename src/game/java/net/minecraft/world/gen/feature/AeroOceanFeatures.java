package net.minecraft.world.gen.feature;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroOceanBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAeroOcean;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockGrowingPlant;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeOcean;
import net.minecraft.world.gen.NoiseGeneratorPerlin;

/**
 * Aero Client (Minecraft 1.20): what grows in 1.20's oceans, as its features
 * place it (SeagrassFeature, KelpFeature, CoralTree/Claw/MushroomFeature,
 * SeaPickleFeature, IcebergFeature, BlueIceFeature), with each ocean's counts
 * from data/minecraft/worldgen/placed_feature.
 */
public final class AeroOceanFeatures {
	/** 1.20's BIOME_INFO_NOISE (also 1.12's grass color noise: the same seed). */
	private static final NoiseGeneratorPerlin INFO_NOISE = new NoiseGeneratorPerlin(new EaglercraftRandom(2345L), 1);
	private static final EnumFacing[] HORIZONTALS = { EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH,
			EnumFacing.WEST };

	private AeroOceanFeatures() {
	}

	/** {@code pos}: the chunk's corner, as 1.12 decorates (features go 8 to 23 blocks in). */
	public static void decorate(World world, EaglercraftRandom rand, BlockPos pos, BiomeOcean ocean) {
		Biome b = ocean;

		switch (ocean.aeroKind) {
		case OCEAN:
			seagrass(world, rand, pos, b, 48, 0.3F);
			kelp(world, rand, pos, b, 120);
			break;
		case DEEP_OCEAN:
			seagrass(world, rand, pos, b, 48, 0.8F);
			kelp(world, rand, pos, b, 120);
			break;
		case WARM:
			warmVegetation(world, rand, pos, b);
			seagrass(world, rand, pos, b, 80, 0.3F);
			seaPickles(world, rand, pos, b);
			break;
		case LUKEWARM:
			seagrass(world, rand, pos, b, 80, 0.3F);
			kelp(world, rand, pos, b, 80);
			break;
		case DEEP_LUKEWARM:
			seagrass(world, rand, pos, b, 80, 0.8F);
			kelp(world, rand, pos, b, 80);
			break;
		case COLD:
			seagrass(world, rand, pos, b, 32, 0.3F);
			kelp(world, rand, pos, b, 120);
			break;
		case DEEP_COLD:
			seagrass(world, rand, pos, b, 40, 0.8F);
			kelp(world, rand, pos, b, 120);
			break;
		case FROZEN:
		case DEEP_FROZEN:
			icebergs(world, rand, pos, b);
			blueIce(world, rand, pos, b);
			break;
		default:
			break;
		}
	}

	// ------------------------------------------------------------------ helpers

	private static BlockPos inSquare(EaglercraftRandom rand, BlockPos chunk) {
		return chunk.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8);
	}

	/**
	 * 1.20's "biome" placement filter: a feature only goes where its biome is
	 * (1.12 decorates a whole chunk as the biome at its middle).
	 */
	static boolean inBiome(World world, BlockPos p, Biome b) {
		return b == null || world.getBiome(p) == b;
	}

	/** (the same, for other features) */
	public static BlockPos floorAt(World world, int x, int z) {
		return floor(world, x, z);
	}

	/** 1.20's OCEAN_FLOOR heightmap: just above the highest block that stops movement. */
	static BlockPos floor(World world, int x, int z) {
		return world.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z));
	}

	/** 1.20's noise_based_count. */
	private static int noiseCount(BlockPos chunk, double factor, int ratio) {
		double d = INFO_NOISE.getValue((double) chunk.getX() / factor, (double) chunk.getZ() / factor);
		return (int) Math.ceil(d * (double) ratio);
	}

	/** Water (still or flowing), as 1.20's {@code is(Blocks.WATER)}. */
	static boolean isWater(IBlockState s) {
		return s.getBlock() instanceof BlockLiquid && s.getMaterial() == Material.WATER;
	}

	private static boolean isWaterSource(IBlockState s) {
		return isWater(s) && ((Integer) s.getValue(BlockLiquid.LEVEL)).intValue() == 0;
	}

	// ------------------------------------------------------------------ seagrass

	/** {@code count} seagrass around one spot of the chunk; {@code tall}: the chance of tall seagrass. */
	public static void seagrass(World world, EaglercraftRandom rand, BlockPos chunk, Biome biome, int count, float tall) {
		BlockPos origin = inSquare(rand, chunk);

		if (!inBiome(world, origin, biome)) {
			return;
		}

		for (int n = 0; n < count; ++n) {
			int x = origin.getX() + rand.nextInt(8) - rand.nextInt(8);
			int z = origin.getZ() + rand.nextInt(8) - rand.nextInt(8);
			BlockPos p = floor(world, x, z);

			if (!isWater(world.getBlockState(p))) {
				continue;
			}

			boolean isTall = rand.nextDouble() < (double) tall;

			if (!AeroOceanBlocks.SEAGRASS.canPlaceBlockAt(world, p)) {
				continue;
			}

			if (isTall) {
				if (isWater(world.getBlockState(p.up()))) {
					world.setBlockState(p, AeroOceanBlocks.TALL_SEAGRASS.getDefaultState()
							.withProperty(BlockAeroOcean.TallSeagrass.HALF, BlockDoublePlant.EnumBlockHalf.LOWER), 2);
					world.setBlockState(p.up(), AeroOceanBlocks.TALL_SEAGRASS.getDefaultState()
							.withProperty(BlockAeroOcean.TallSeagrass.HALF, BlockDoublePlant.EnumBlockHalf.UPPER), 2);
				}
			} else {
				world.setBlockState(p, AeroOceanBlocks.SEAGRASS.getDefaultState(), 2);
			}
		}
	}

	// ------------------------------------------------------------------ kelp

	private static void kelp(World world, EaglercraftRandom rand, BlockPos chunk, Biome biome, int ratio) {
		int count = noiseCount(chunk, 80.0D, ratio);

		for (int n = 0; n < count; ++n) {
			BlockPos o = inSquare(rand, chunk);

			if (inBiome(world, o, biome))
				kelpAt(world, rand, floor(world, o.getX(), o.getZ()));
		}
	}

	/** 1.20's KelpFeature: a stalk 1 to 10 blocks tall, ending in a head (that can still grow a little). */
	public static void kelpAt(World world, EaglercraftRandom rand, BlockPos p) {
		if (!isWater(world.getBlockState(p))) {
			return;
		}

		// (1.20: age 20-23 of 25; here 0-15)
		int k = 1 + rand.nextInt(10);

		for (int l = 0; l <= k; ++l) {
			if (isWaterSource(world.getBlockState(p)) && isWater(world.getBlockState(p.up()))
					&& AeroOceanBlocks.KELP_PLANT.canStay(world, p)) {
				if (l == k) {
					world.setBlockState(p, AeroOceanBlocks.KELP.getDefaultState().withProperty(BlockGrowingPlant.AGE,
							Integer.valueOf(rand.nextInt(3) + 12)), 2);
				} else {
					world.setBlockState(p, AeroOceanBlocks.KELP_PLANT.getDefaultState(), 2);
				}
			} else if (l > 0) {
				BlockPos below = p.down();

				if (AeroOceanBlocks.KELP.canStay(world, below)
						&& world.getBlockState(below.down()).getBlock() != AeroOceanBlocks.KELP) {
					world.setBlockState(below, AeroOceanBlocks.KELP.getDefaultState().withProperty(BlockGrowingPlant.AGE,
							Integer.valueOf(rand.nextInt(3) + 12)), 2);
				}

				break;
			}

			p = p.up();
		}
	}

	// ------------------------------------------------------------------ sea pickles

	private static void seaPickles(World world, EaglercraftRandom rand, BlockPos chunk, Biome biome) {
		if (rand.nextInt(16) != 0) {
			return;
		}

		BlockPos origin = inSquare(rand, chunk);

		if (!inBiome(world, origin, biome)) {
			return;
		}

		for (int n = 0; n < 20; ++n) {
			int x = origin.getX() + rand.nextInt(8) - rand.nextInt(8);
			int z = origin.getZ() + rand.nextInt(8) - rand.nextInt(8);
			BlockPos p = floor(world, x, z);
			IBlockState pickles = AeroOceanBlocks.SEA_PICKLE.getDefaultState()
					.withProperty(BlockAeroOcean.SeaPickle.PICKLES, Integer.valueOf(rand.nextInt(4) + 1));

			if (isWater(world.getBlockState(p)) && AeroOceanBlocks.SEA_PICKLE.canPlaceBlockAt(world, p)) {
				world.setBlockState(p, pickles, 2);
			}
		}
	}

	// ------------------------------------------------------------------ coral reefs

	private static void warmVegetation(World world, EaglercraftRandom rand, BlockPos chunk, Biome biome) {
		int count = noiseCount(chunk, 400.0D, 20);

		for (int n = 0; n < count; ++n) {
			BlockPos o = inSquare(rand, chunk);
			BlockPos p = floor(world, o.getX(), o.getZ());
			IBlockState block = AeroOceanBlocks.CORAL_BLOCKS[rand.nextInt(5)].getDefaultState();

			if (!inBiome(world, o, biome)) {
				continue;
			}

			switch (rand.nextInt(3)) {
			case 0:
				coralTree(world, rand, p, block);
				break;
			case 1:
				coralClaw(world, rand, p, block);
				break;
			default:
				coralMushroom(world, rand, p, block);
				break;
			}
		}
	}

	private static boolean isCoral(IBlockState s) {
		Block b = s.getBlock();
		return b instanceof BlockAeroOcean.CoralPlant && !(b instanceof BlockAeroOcean.CoralWallFan)
				&& !BlockAeroOcean.isDead(b);
	}

	/** 1.20's CoralFeature.placeCoralBlock: a coral block, maybe coral or pickles on it and fans on its sides. */
	public static boolean placeCoralBlock(World world, EaglercraftRandom rand, BlockPos pos, IBlockState block) {
		BlockPos up = pos.up();
		IBlockState here = world.getBlockState(pos);

		if ((isWater(here) || isCoral(here)) && isWater(world.getBlockState(up))) {
			world.setBlockState(pos, block, 3);

			if (rand.nextFloat() < 0.25F) {
				int i = rand.nextInt(10);
				Block coral = i < 5 ? AeroOceanBlocks.CORALS[i] : AeroOceanBlocks.CORAL_FANS[i - 5];
				world.setBlockState(up, coral.getDefaultState(), 2);
			} else if (rand.nextFloat() < 0.05F) {
				world.setBlockState(up, AeroOceanBlocks.SEA_PICKLE.getDefaultState()
						.withProperty(BlockAeroOcean.SeaPickle.PICKLES, Integer.valueOf(rand.nextInt(4) + 1)), 2);
			}

			for (EnumFacing f : HORIZONTALS) {
				if (rand.nextFloat() < 0.2F) {
					BlockPos side = pos.offset(f);

					if (isWater(world.getBlockState(side))) {
						world.setBlockState(side, AeroOceanBlocks.CORAL_WALL_FANS[rand.nextInt(5)].getDefaultState()
								.withProperty(BlockAeroOcean.CoralWallFan.FACING, f), 2);
					}
				}
			}

			return true;
		}

		return false;
	}

	private static List<EnumFacing> shuffledHorizontals(EaglercraftRandom rand) {
		List<EnumFacing> list = new ArrayList<EnumFacing>();
		Collections.addAll(list, HORIZONTALS);

		for (int i = list.size() - 1; i > 0; --i) {
			Collections.swap(list, i, rand.nextInt(i + 1));
		}

		return list;
	}

	/** 1.20's CoralTreeFeature: a trunk 1-3 high, then 2-4 branches climbing outwards. */
	static void coralTree(World world, EaglercraftRandom rand, BlockPos pos, IBlockState block) {
		BlockPos p = pos;
		int trunk = rand.nextInt(3) + 1;

		for (int j = 0; j < trunk; ++j) {
			if (!placeCoralBlock(world, rand, p, block)) {
				return;
			}

			p = p.up();
		}

		BlockPos top = p;
		int branches = rand.nextInt(3) + 2;
		List<EnumFacing> dirs = shuffledHorizontals(rand);

		for (EnumFacing d : dirs.subList(0, branches)) {
			BlockPos m = top.offset(d);
			int length = rand.nextInt(5) + 2;
			int sinceTurn = 0;

			for (int j = 0; j < length && placeCoralBlock(world, rand, m, block); ++j) {
				++sinceTurn;
				m = m.up();

				if (j == 0 || sinceTurn >= 2 && rand.nextFloat() < 0.25F) {
					m = m.offset(d);
					sinceTurn = 0;
				}
			}
		}
	}

	/** 1.20's CoralClawFeature: a block, then 2-3 arms reaching out and up. */
	static void coralClaw(World world, EaglercraftRandom rand, BlockPos pos, IBlockState block) {
		if (!placeCoralBlock(world, rand, pos, block)) {
			return;
		}

		EnumFacing dir = HORIZONTALS[rand.nextInt(4)];
		int arms = rand.nextInt(2) + 2;
		List<EnumFacing> list = new ArrayList<EnumFacing>();
		list.add(dir);
		list.add(dir.rotateY());
		list.add(dir.rotateYCCW());

		for (int i = list.size() - 1; i > 0; --i) {
			Collections.swap(list, i, rand.nextInt(i + 1));
		}

		for (EnumFacing d : list.subList(0, arms)) {
			BlockPos m = pos;
			int first = rand.nextInt(2) + 1;
			m = m.offset(d);
			int length;
			EnumFacing d2;

			if (d == dir) {
				d2 = dir;
				length = rand.nextInt(3) + 2;
			} else {
				m = m.up();
				d2 = rand.nextBoolean() ? d : EnumFacing.UP;
				length = rand.nextInt(3) + 3;
			}

			for (int l = 0; l < first && placeCoralBlock(world, rand, m, block); ++l) {
				m = m.offset(d2);
			}

			m = m.offset(d2.getOpposite());
			m = m.up();

			for (int l = 0; l < length; ++l) {
				m = m.offset(dir);

				if (!placeCoralBlock(world, rand, m, block)) {
					break;
				}

				if (rand.nextFloat() < 0.25F) {
					m = m.up();
				}
			}
		}
	}

	/** 1.20's CoralMushroomFeature: a hollow box of coral, sunk 1-3 blocks into the floor, with holes. */
	static void coralMushroom(World world, EaglercraftRandom rand, BlockPos pos, IBlockState block) {
		int ySize = rand.nextInt(3) + 3;
		int xSize = rand.nextInt(3) + 3;
		int zSize = rand.nextInt(3) + 3;
		int sink = rand.nextInt(3) + 1;

		for (int x = 0; x <= xSize; ++x) {
			for (int y = 0; y <= ySize; ++y) {
				for (int z = 0; z <= zSize; ++z) {
					boolean xEdge = x == 0 || x == xSize, yEdge = y == 0 || y == ySize, zEdge = z == 0 || z == zSize;

					if ((!xEdge || !yEdge) && (!zEdge || !yEdge) && (!xEdge || !zEdge) && (xEdge || yEdge || zEdge)
							&& !(rand.nextFloat() < 0.1F)) {
						placeCoralBlock(world, rand, pos.add(x, y - sink, z), block);
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ frozen oceans

	private static void icebergs(World world, EaglercraftRandom rand, BlockPos chunk, Biome biome) {
		if (rand.nextInt(16) == 0) {
			BlockPos o = inSquare(rand, chunk);

			if (inBiome(world, o, biome))
				new Iceberg(world, Blocks.PACKED_ICE.getDefaultState()).place(rand, new BlockPos(o.getX(), world.getSeaLevel(), o.getZ()));
		}

		if (rand.nextInt(200) == 0) {
			BlockPos o = inSquare(rand, chunk);

			if (inBiome(world, o, biome))
				new Iceberg(world, AeroOceanBlocks.BLUE_ICE.getDefaultState()).place(rand,
					new BlockPos(o.getX(), world.getSeaLevel(), o.getZ()));
		}
	}

	/** An iceberg at {@code pos} (at sea level), packed or blue ice (for tests and commands). */
	public static void icebergAt(World world, EaglercraftRandom rand, BlockPos pos, boolean blue) {
		new Iceberg(world, blue ? AeroOceanBlocks.BLUE_ICE.getDefaultState() : Blocks.PACKED_ICE.getDefaultState()).place(rand, pos);
	}

	private static void blueIce(World world, EaglercraftRandom rand, BlockPos chunk, Biome biome) {
		int count = rand.nextInt(20);

		for (int n = 0; n < count; ++n) {
			BlockPos o = inSquare(rand, chunk);

			if (inBiome(world, o, biome))
				blueIceAt(world, rand, new BlockPos(o.getX(), 30 + rand.nextInt(32), o.getZ()));
		}
	}

	/** 1.20's BlueIceFeature: under packed ice in the water, a clump of blue ice. */
	static void blueIceAt(World world, EaglercraftRandom rand, BlockPos origin) {
		if (origin.getY() > world.getSeaLevel() - 1) {
			return;
		}

		if (!isWater(world.getBlockState(origin)) && !isWater(world.getBlockState(origin.down()))) {
			return;
		}

		boolean touching = false;

		for (EnumFacing f : EnumFacing.values()) {
			if (f != EnumFacing.DOWN && world.getBlockState(origin.offset(f)).getBlock() == Blocks.PACKED_ICE) {
				touching = true;
				break;
			}
		}

		if (!touching) {
			return;
		}

		IBlockState blue = AeroOceanBlocks.BLUE_ICE.getDefaultState();
		world.setBlockState(origin, blue, 2);

		for (int i = 0; i < 200; ++i) {
			int dy = rand.nextInt(5) - rand.nextInt(6);
			int r = 3;

			if (dy < 2) {
				r += dy / 2;
			}

			if (r >= 1) {
				BlockPos p = origin.add(rand.nextInt(r) - rand.nextInt(r), dy, rand.nextInt(r) - rand.nextInt(r));
				IBlockState s = world.getBlockState(p);

				if (s.getMaterial() == Material.AIR || isWater(s) || s.getBlock() == Blocks.PACKED_ICE
						|| s.getBlock() == Blocks.ICE) {
					for (EnumFacing f : EnumFacing.values()) {
						if (world.getBlockState(p.offset(f)).getBlock() == AeroOceanBlocks.BLUE_ICE) {
							world.setBlockState(p, blue, 2);
							break;
						}
					}
				}
			}
		}
	}

	/**
	 * 1.20's IcebergFeature: a round or long iceberg of packed (or blue) ice,
	 * snow on top, reaching as far under the water as above it, sometimes cut
	 * through. Only touches chunks that are already loaded (1.12 would
	 * otherwise generate more chunks for it).
	 */
	static final class Iceberg {
		private final World world;
		private final IBlockState ice;

		Iceberg(World world, IBlockState ice) {
			this.world = world;
			this.ice = ice;
		}

		private IBlockState get(BlockPos p) {
			return this.world.isBlockLoaded(p) ? this.world.getBlockState(p) : Blocks.BEDROCK.getDefaultState();
		}

		private void set(BlockPos p, IBlockState s) {
			if (this.world.isBlockLoaded(p) && p.getY() >= 0 && p.getY() < 256) {
				this.world.setBlockState(p, s, 2);
			}
		}

		private static boolean isIceberg(IBlockState s) {
			Block b = s.getBlock();
			return b == Blocks.PACKED_ICE || b == Blocks.SNOW || b == AeroOceanBlocks.BLUE_ICE;
		}

		void place(EaglercraftRandom random, BlockPos pos) {
			boolean snow = random.nextDouble() > 0.7D;
			double angle = random.nextDouble() * 2.0D * Math.PI;
			int ellipseC = 11 - random.nextInt(5);
			int minor = 3 + random.nextInt(3);
			boolean elliptical = random.nextDouble() > 0.7D;
			int height = elliptical ? random.nextInt(6) + 6 : random.nextInt(15) + 3;

			if (!elliptical && random.nextDouble() > 0.9D) {
				height += random.nextInt(19) + 7;
			}

			int depth = Math.min(height + random.nextInt(11), 18);
			int major = Math.min(height + random.nextInt(7) - random.nextInt(5), 11);
			int r = elliptical ? ellipseC : 11;

			for (int x = -r; x < r; ++x) {
				for (int z = -r; z < r; ++z) {
					for (int y = 0; y < height; ++y) {
						int radius = elliptical ? radiusEllipse(y, height, major) : radiusRound(random, y, height, major);

						if (elliptical || x < radius) {
							this.block(random, pos, height, x, y, z, radius, r, elliptical, minor, angle, snow);
						}
					}
				}
			}

			this.smooth(pos, major, height, elliptical, ellipseC);

			for (int x = -r; x < r; ++x) {
				for (int z = -r; z < r; ++z) {
					for (int y = -1; y > -depth; --y) {
						int rr = elliptical
								? MathHelper.ceil((float) r * (1.0F - (float) Math.pow((double) y, 2.0D) / ((float) depth * 8.0F)))
								: r;
						int radius = radiusSteep(random, -y, depth, major);

						if (x < radius) {
							this.block(random, pos, depth, x, y, z, radius, rr, elliptical, minor, angle, snow);
						}
					}
				}
			}

			boolean cut = elliptical ? random.nextDouble() > 0.1D : random.nextDouble() > 0.7D;

			if (cut) {
				this.cutOut(random, major, height, pos, elliptical, ellipseC, angle, minor);
			}
		}

		private void cutOut(EaglercraftRandom random, int major, int height, BlockPos pos, boolean elliptical, int ellipseC,
				double angle, int minor) {
			int sx = random.nextBoolean() ? -1 : 1;
			int sz = random.nextBoolean() ? -1 : 1;
			int k = random.nextInt(Math.max(major / 2 - 2, 1));

			if (random.nextBoolean()) {
				k = major / 2 + 1 - random.nextInt(Math.max(major - major / 2 - 1, 1));
			}

			int l = random.nextInt(Math.max(major / 2 - 2, 1));

			if (random.nextBoolean()) {
				l = major / 2 + 1 - random.nextInt(Math.max(major - major / 2 - 1, 1));
			}

			if (elliptical) {
				k = l = random.nextInt(Math.max(ellipseC - 5, 1));
			}

			BlockPos center = new BlockPos(sx * k, 0, sz * l);
			double a = elliptical ? angle + Math.PI / 2.0D : random.nextDouble() * 2.0D * Math.PI;

			for (int y = 0; y < height - 3; ++y) {
				this.carve(radiusRound(random, y, height, major), y, pos, false, a, center, ellipseC, minor);
			}

			for (int y = -1; y > -height + random.nextInt(5); --y) {
				this.carve(radiusSteep(random, -y, height, major), y, pos, true, a, center, ellipseC, minor);
			}
		}

		private void carve(int radius, int y, BlockPos pos, boolean water, double angle, BlockPos center, int majorR,
				int minorR) {
			int i = radius + 1 + majorR / 3;
			int j = Math.min(radius - 3, 3) + minorR / 2 - 1;

			for (int x = -i; x < i; ++x) {
				for (int z = -i; z < i; ++z) {
					if (ellipse(x, z, center, i, j, angle) < 0.0D) {
						BlockPos p = pos.add(x, y, z);
						IBlockState s = this.get(p);

						if (isIceberg(s) || s.getBlock() == Blocks.SNOW) {
							if (water) {
								this.set(p, Blocks.WATER.getDefaultState());
							} else {
								this.set(p, Blocks.AIR.getDefaultState());

								if (this.get(p.up()).getBlock() == Blocks.SNOW_LAYER) {
									this.set(p.up(), Blocks.AIR.getDefaultState());
								}
							}
						}
					}
				}
			}
		}

		private void block(EaglercraftRandom random, BlockPos pos, int height, int x, int y, int z, int radius, int r,
				boolean elliptical, int ellipseC, double angle, boolean snow) {
			double d = elliptical ? ellipse(x, z, BlockPos.ORIGIN, r, ellipseC(y, height, ellipseC), angle)
					: circle(x, z, radius, random);

			if (d < 0.0D) {
				BlockPos p = pos.add(x, y, z);
				double edge = elliptical ? -0.5D : (double) (-6 - random.nextInt(3));

				if (d > edge && random.nextDouble() > 0.9D) {
					return;
				}

				this.setIce(p, random, height - y, height, elliptical, snow);
			}
		}

		private void setIce(BlockPos p, EaglercraftRandom random, int left, int height, boolean elliptical, boolean snow) {
			IBlockState s = this.get(p);

			if (s.getMaterial() == Material.AIR || s.getBlock() == Blocks.SNOW || s.getBlock() == Blocks.ICE || isWater(s)) {
				boolean flag = !elliptical || random.nextDouble() > 0.05D;
				int i = elliptical ? 3 : 2;

				if (snow && !isWater(s) && (double) left <= (double) random.nextInt(Math.max(1, height / i)) + (double) height * 0.6D
						&& flag) {
					this.set(p, Blocks.SNOW.getDefaultState());
				} else {
					this.set(p, this.ice);
				}
			}
		}

		private static int ellipseC(int y, int height, int value) {
			return y > 0 && height - y <= 3 ? value - (4 - (height - y)) : value;
		}

		private static double circle(int x, int z, int radius, EaglercraftRandom random) {
			float f = 10.0F * MathHelper.clamp(random.nextFloat(), 0.2F, 0.8F) / (float) radius;
			return (double) f + Math.pow((double) x, 2.0D) + Math.pow((double) z, 2.0D) - Math.pow((double) radius, 2.0D);
		}

		private static double ellipse(int x, int z, BlockPos c, int major, int minor, double angle) {
			double dx = (double) (x - c.getX()), dz = (double) (z - c.getZ());
			return Math.pow((dx * Math.cos(angle) - dz * Math.sin(angle)) / (double) major, 2.0D)
					+ Math.pow((dx * Math.sin(angle) + dz * Math.cos(angle)) / (double) minor, 2.0D) - 1.0D;
		}

		private static int radiusRound(EaglercraftRandom random, int y, int height, int value) {
			float f = 3.5F - random.nextFloat();
			float f1 = (1.0F - (float) Math.pow((double) y, 2.0D) / ((float) height * f)) * (float) value;

			if (height > 15 + random.nextInt(5)) {
				int i = y < 3 + random.nextInt(6) ? y / 2 : y;
				f1 = (1.0F - (float) i / ((float) height * f * 0.4F)) * (float) value;
			}

			return MathHelper.ceil(f1 / 2.0F);
		}

		private static int radiusEllipse(int y, int height, int value) {
			float f1 = (1.0F - (float) Math.pow((double) y, 2.0D) / (float) height) * (float) value;
			return MathHelper.ceil(f1 / 2.0F);
		}

		private static int radiusSteep(EaglercraftRandom random, int y, int height, int value) {
			float f = 1.0F + random.nextFloat() / 2.0F;
			float f1 = (1.0F - (float) y / ((float) height * f)) * (float) value;
			return MathHelper.ceil(f1 / 2.0F);
		}

		private void smooth(BlockPos pos, int major, int height, boolean elliptical, int minor) {
			int i = elliptical ? minor : major / 2;

			for (int x = -i; x <= i; ++x) {
				for (int z = -i; z <= i; ++z) {
					for (int y = 0; y <= height; ++y) {
						BlockPos p = pos.add(x, y, z);
						IBlockState s = this.get(p);

						if (isIceberg(s) || s.getBlock() == Blocks.SNOW_LAYER) {
							if (this.get(p.down()).getMaterial() == Material.AIR) {
								this.set(p, Blocks.AIR.getDefaultState());
								this.set(p.up(), Blocks.AIR.getDefaultState());
							} else if (isIceberg(s)) {
								int open = 0;

								for (IBlockState n : new IBlockState[] { this.get(p.west()), this.get(p.east()),
										this.get(p.north()), this.get(p.south()) }) {
									if (!isIceberg(n)) {
										++open;
									}
								}

								if (open >= 3) {
									this.set(p, Blocks.AIR.getDefaultState());
								}
							}
						}
					}
				}
			}
		}
	}
}
