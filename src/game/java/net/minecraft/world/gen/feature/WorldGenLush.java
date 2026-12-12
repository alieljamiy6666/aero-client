package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCaveVines;
import net.minecraft.block.BlockGrowingPlant;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.gen.NoiseGeneratorPerlin;

/**
 * Aero Client (Minecraft 1.20): lush caves, moss and azalea trees.
 * <ul>
 * <li>moss patches (1.20's VegetationPatchFeature with MOSS_VEGETATION): moss
 * over the stone and dirt, with moss carpets, grass, tall grass and azaleas on
 * it; also what bone meal on moss does</li>
 * <li>the azalea tree (1.20's AZALEA_TREE): an oak trunk that bends at the top,
 * azalea leaves (a quarter of them flowering), rooted dirt under it</li>
 * <li>lush caves: under some parts of the overworld (1.20 puts them where the
 * vegetation noise is high), cave floors are mossy, ceilings carry moss,
 * cave vines with glow berries and spore blossoms, and an azalea tree on the
 * surface above has roots growing down to them</li>
 * </ul>
 */
public final class WorldGenLush {
	private WorldGenLush() {
	}

	private static NoiseGeneratorPerlin lushNoise;
	private static long lushSeed;

	/** Whether the caves under this column are lush (1.20: about one cave biome in eight). */
	public static boolean isLush(World world, int x, int z) {
		long seed = world.getSeed();

		if (lushNoise == null || lushSeed != seed) {
			lushNoise = new NoiseGeneratorPerlin(new EaglercraftRandom(seed ^ 0x6c757368L), 1);
			lushSeed = seed;
		}

		return lushNoise.getValue((double) x / 320.0D, (double) z / 320.0D) > 0.55D;
	}

	private static boolean isAir(World w, BlockPos p) {
		return w.isAirBlock(p);
	}

	/** 1.20's BlockTags.MOSS_REPLACEABLE: the overworld stones, dirt, and cave vines. */
	private static boolean mossReplaceable(IBlockState s) {
		Block b = s.getBlock();
		return b == Blocks.STONE || b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.MYCELIUM
				|| b == AeroBlocks.DEEPSLATE || b == AeroBlocks.TUFF || b == AeroBlocks.ROOTED_DIRT
				|| b instanceof BlockCaveVines;
	}

	private static boolean sturdy(World w, BlockPos p, EnumFacing face) {
		return w.getBlockState(p).func_193401_d(w, p, face) == BlockFaceShape.SOLID;
	}

	// ---------------------------------------------------------------- moss

	/**
	 * A patch of moss around {@code origin} (the air above the ground). Bone meal
	 * uses radius 1-2 and 60% vegetation, lush caves 4-7 and 80%.
	 */
	public static boolean mossPatch(World w, EaglercraftRandom rand, BlockPos origin, int radius, float vegChance,
			boolean bonemeal) {
		int r = radius + 1;
		float extraEdge = bonemeal ? 0.75F : 0.3F;
		boolean any = false;

		for (int x = -r; x <= r; ++x) {
			for (int z = -r; z <= r; ++z) {
				boolean ex = Math.abs(x) == r, ez = Math.abs(z) == r;
				boolean edge = ex || ez, corner = ex && ez;

				if (corner || edge && rand.nextFloat() > extraEdge) {
					continue;
				}

				BlockPos p = origin.add(x, 0, z);

				for (int k = 0; isAir(w, p) && k < 5 && p.getY() > 1; ++k) {
					p = p.down();
				}

				for (int k = 0; !isAir(w, p) && k < 5 && p.getY() < 255; ++k) {
					p = p.up();
				}

				BlockPos ground = p.down();

				if (!isAir(w, p) || !sturdy(w, ground, EnumFacing.UP) || !mossReplaceable(w.getBlockState(ground))) {
					continue;
				}

				w.setBlockState(ground, AeroBlocks.MOSS_BLOCK.getDefaultState(), 2);
				any = true;

				if (rand.nextFloat() < vegChance) {
					mossVegetation(w, rand, p);
				}
			}
		}

		return any;
	}

	/** 1.20's MOSS_VEGETATION: flowering azalea 4, azalea 7, moss carpet 25, grass 50, tall grass 10. */
	private static void mossVegetation(World w, EaglercraftRandom rand, BlockPos p) {
		int r = rand.nextInt(96);

		if (r < 4) {
			w.setBlockState(p, AeroBlocks.FLOWERING_AZALEA.getDefaultState(), 2);
		} else if (r < 11) {
			w.setBlockState(p, AeroBlocks.AZALEA.getDefaultState(), 2);
		} else if (r < 36) {
			w.setBlockState(p, AeroBlocks.MOSS_CARPET.getDefaultState(), 2);
		} else if (r < 86) {
			w.setBlockState(p, Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE,
					BlockTallGrass.EnumType.GRASS), 2);
		} else if (isAir(w, p.up())) {
			Blocks.DOUBLE_PLANT.placeAt(w, p, net.minecraft.block.BlockDoublePlant.EnumPlantType.GRASS, 2);
		}
	}

	/** A patch of moss on a ceiling, with cave vines hanging from some of it (1.20's MOSS_PATCH_CEILING). */
	private static void mossCeiling(World w, EaglercraftRandom rand, BlockPos origin) {
		int r = 4 + rand.nextInt(4) + 1;

		for (int x = -r; x <= r; ++x) {
			for (int z = -r; z <= r; ++z) {
				boolean ex = Math.abs(x) == r, ez = Math.abs(z) == r;

				if (ex && ez || (ex || ez) && rand.nextFloat() > 0.3F) {
					continue;
				}

				BlockPos p = origin.add(x, 0, z);

				for (int k = 0; isAir(w, p) && k < 5 && p.getY() < 255; ++k) {
					p = p.up();
				}

				for (int k = 0; !isAir(w, p) && k < 5 && p.getY() > 1; ++k) {
					p = p.down();
				}

				BlockPos roof = p.up();

				if (!isAir(w, p) || !sturdy(w, roof, EnumFacing.DOWN) || !mossReplaceable(w.getBlockState(roof))) {
					continue;
				}

				int depth = 1 + rand.nextInt(2);
				BlockPos q = roof;

				for (int d = 0; d < depth && mossReplaceable(w.getBlockState(q)); ++d) {
					w.setBlockState(q, AeroBlocks.MOSS_BLOCK.getDefaultState(), 2);
					q = q.up();
				}

				if (rand.nextFloat() < 0.08F) {
					caveVines(w, rand, p, 1 + rand.nextInt(4));
				}
			}
		}
	}

	/** Cave vines hanging down from {@code top}, a fifth of them with glow berries. */
	public static void caveVines(World w, EaglercraftRandom rand, BlockPos top, int len) {
		BlockPos p = top;

		for (int i = 1; i <= len; ++i) {
			if (!isAir(w, p)) {
				break;
			}

			boolean berries = rand.nextInt(5) == 0;

			if (i == len || !isAir(w, p.down())) {
				w.setBlockState(p, AeroBlocks.CAVE_VINES.getDefaultState()
						.withProperty(BlockGrowingPlant.AGE, Integer.valueOf(MathHelper.getInt(rand, 4, 7)))
						.withProperty(BlockCaveVines.BERRIES, Boolean.valueOf(berries)), 2);
				break;
			}

			w.setBlockState(p, AeroBlocks.CAVE_VINES_PLANT.getDefaultState().withProperty(BlockCaveVines.BERRIES,
					Boolean.valueOf(berries)), 2);
			p = p.down();
		}
	}

	// ---------------------------------------------------------------- azalea tree

	/** 1.20's AZALEA_TREE: {@code planted} when it grows from an azalea bush. */
	public static boolean azaleaTree(World w, EaglercraftRandom rand, BlockPos origin, boolean planted) {
		Block ground = w.getBlockState(origin.down()).getBlock();

		if (!net.minecraft.block.BlockLush.isDirt(ground) && ground != Blocks.CLAY && ground != Blocks.FARMLAND) {
			return false;
		}

		int height = 4 + rand.nextInt(3);

		for (int y = 1; y <= height + 2; ++y) {
			IBlockState s = w.getBlockState(origin.up(y));

			if (!isAir(w, origin.up(y)) && s.getMaterial() != Material.LEAVES
					&& !(y == 0 || s.getBlock() instanceof net.minecraft.block.BlockLush.Azalea)) {
				return false;
			}
		}

		IBlockState log = Blocks.LOG.getDefaultState();
		w.setBlockState(origin.down(), AeroBlocks.ROOTED_DIRT.getDefaultState(), 2);
		BlockPos p = origin;

		// the trunk goes straight up, then bends to one side for its last block or two (BendingTrunkPlacer)
		int straight = height - 1 - rand.nextInt(2);
		EnumFacing bend = EnumFacing.Plane.HORIZONTAL.random(rand);

		for (int y = 0; y < height; ++y) {
			if (y >= straight) {
				p = p.offset(bend);
			}

			if (y == 0 || isAir(w, p) || w.getBlockState(p).getMaterial() == Material.LEAVES
					|| w.getBlockState(p).getBlock() instanceof net.minecraft.block.BlockLush.Azalea) {
				w.setBlockState(p, y >= straight ? log.withProperty(BlockLog.LOG_AXIS,
						bend.getAxis() == EnumFacing.Axis.X ? BlockLog.EnumAxis.X : BlockLog.EnumAxis.Z) : log, 3);
			}

			if (y < straight) {
				p = p.up();
			}
		}

		// RandomSpreadFoliagePlacer: radius 3, height 2, 50 tries around the top
		BlockPos top = p.up();

		for (int i = 0; i < 50; ++i) {
			BlockPos q = top.add(rand.nextInt(4) - rand.nextInt(4), rand.nextInt(2) - rand.nextInt(2),
					rand.nextInt(4) - rand.nextInt(4));

			if (isAir(w, q)) {
				Block leaves = rand.nextInt(4) == 0 ? AeroBlocks.FLOWERING_AZALEA_LEAVES : AeroBlocks.AZALEA_LEAVES;
				w.setBlockState(q, leaves.getDefaultState().withProperty(BlockLeaves.CHECK_DECAY, Boolean.valueOf(false)),
						2);
			}
		}

		return true;
	}

	// ---------------------------------------------------------------- lush caves

	/** Decorates the caves of a chunk when it is lush (from ChunkGeneratorOverworld.populate). */
	public static void decorate(World w, EaglercraftRandom rand, int chunkX, int chunkZ) {
		int bx = chunkX * 16 + 8, bz = chunkZ * 16 + 8;

		if (!isLush(w, bx, bz)) {
			return;
		}

		int surface = w.getHeight(bx, bz);

		if (surface < 20) {
			return;
		}

		int maxY = Math.max(10, surface - 10);

		// (1.20's placed feature counts: each try only works where it lands in a cave)
		// moss over the cave floors
		for (int i = 0; i < 125; ++i) {
			BlockPos p = floorBelow(w, new BlockPos(bx + rand.nextInt(16), 4 + rand.nextInt(maxY - 4), bz + rand.nextInt(16)));

			if (p != null) {
				mossPatch(w, rand, p, 4 + rand.nextInt(4), 0.8F, false);
			}
		}

		// moss on the ceilings, cave vines and spore blossoms hanging from them
		for (int i = 0; i < 125; ++i) {
			BlockPos p = ceilingAbove(w, new BlockPos(bx + rand.nextInt(16), 4 + rand.nextInt(maxY - 4), bz + rand.nextInt(16)));

			if (p != null) {
				mossCeiling(w, rand, p);
			}
		}

		for (int i = 0; i < 188; ++i) {
			BlockPos p = ceilingAbove(w, new BlockPos(bx + rand.nextInt(16), 4 + rand.nextInt(maxY - 4), bz + rand.nextInt(16)));

			if (p != null) {
				caveVines(w, rand, p, 1 + rand.nextInt(rand.nextInt(4) == 0 ? 12 : 5));
			}
		}

		for (int i = 0; i < 25; ++i) {
			BlockPos p = ceilingAbove(w, new BlockPos(bx + rand.nextInt(16), 4 + rand.nextInt(maxY - 4), bz + rand.nextInt(16)));

			if (p != null && AeroBlocks.SPORE_BLOSSOM.canPlaceBlockAt(w, p)) {
				w.setBlockState(p, AeroBlocks.SPORE_BLOSSOM.getDefaultState(), 2);
			}
		}

		// azalea trees on the surface (1.20: 1-2 per chunk), with roots going down towards the cave
		for (int n = 1 + rand.nextInt(2), t = 0; t < n; ++t) {
			int x = bx + rand.nextInt(16), z = bz + rand.nextInt(16);
			BlockPos top = w.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z));
			Block g = w.getBlockState(top.down()).getBlock();

			if ((g == Blocks.GRASS || g == Blocks.DIRT) && azaleaTree(w, rand, top, false)) {
				rootSystem(w, rand, top.down(2));
			}
		}
	}

	/** 1.20's RootSystemFeature: rooted dirt down from a tree, and hanging roots under it where it meets a cave. */
	private static void rootSystem(World w, EaglercraftRandom rand, BlockPos start) {
		BlockPos p = start;

		for (int i = 0; i < 20 && p.getY() > 2; ++i) {
			IBlockState s = w.getBlockState(p);

			if (isAir(w, p)) {
				// a cave: roots hang from its ceiling
				for (int j = 0; j < 12; ++j) {
					BlockPos q = p.add(rand.nextInt(5) - rand.nextInt(5), 0, rand.nextInt(5) - rand.nextInt(5));

					if (isAir(w, q) && sturdy(w, q.up(), EnumFacing.DOWN)) {
						w.setBlockState(q, AeroBlocks.HANGING_ROOTS.getDefaultState(), 2);
					}
				}

				return;
			}

			if (!mossReplaceable(s)) {
				return;
			}

			w.setBlockState(p, AeroBlocks.ROOTED_DIRT.getDefaultState(), 2);

			if (rand.nextInt(3) == 0) {
				BlockPos side = p.offset(EnumFacing.Plane.HORIZONTAL.random(rand));

				if (mossReplaceable(w.getBlockState(side))) {
					w.setBlockState(side, AeroBlocks.ROOTED_DIRT.getDefaultState(), 2);
				}
			}

			p = p.down();
		}
	}

	/** The air block above the first floor found going down from {@code p} through air (or null). */
	private static BlockPos floorBelow(World w, BlockPos p) {
		if (!isAir(w, p)) {
			return null;
		}

		for (int i = 0; i < 12 && p.getY() > 2; ++i) {
			if (!isAir(w, p.down())) {
				return sturdy(w, p.down(), EnumFacing.UP) ? p : null;
			}

			p = p.down();
		}

		return null;
	}

	/** The air block under the first ceiling found going up from {@code p} through air (or null). */
	private static BlockPos ceilingAbove(World w, BlockPos p) {
		if (!isAir(w, p)) {
			return null;
		}

		for (int i = 0; i < 12 && p.getY() < 250; ++i) {
			if (!isAir(w, p.up())) {
				return sturdy(w, p.up(), EnumFacing.DOWN) && w.canSeeSky(p) == false ? p : null;
			}

			p = p.up();
		}

		return null;
	}
}
