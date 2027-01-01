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


	/** Whether the caves under this column are lush (1.20: about one cave biome in eight). */
	public static boolean isLush(World world, int x, int z) {
		return net.minecraft.world.biome.AeroCaveBiomes.lushArea(world, x, z);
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

		int surface = net.minecraft.world.biome.AeroCaveBiomes.groundHeight(w, bx, bz);

		if (surface < 20) {
			return;
		}

		// (the Lush Caves biome starts 12 blocks under the ground)
		int maxY = Math.max(10, surface - net.minecraft.world.biome.AeroCaveBiomes.DEPTH);

		// (1.20's placed feature counts, in 1.20's order: each try only works where it lands in a cave)
		// clay in the walls (1.20's ore_clay: 46 tries in 320 blocks of height)
		WorldGenMinable clayOre = new WorldGenMinable(Blocks.CLAY.getDefaultState(), 33, s -> s != null && mossReplaceable(s)
				&& s.getBlock() != Blocks.DIRT && s.getBlock() != Blocks.GRASS && s.getBlock() != Blocks.MYCELIUM);

		for (int i = 0; i < 37; ++i) {
			BlockPos p = new BlockPos(bx + rand.nextInt(16), rand.nextInt(256), bz + rand.nextInt(16));

			if (inLushCaves(w, p)) {
				clayOre.generate(w, rand, p);
			}
		}

		// water in low parts of the caves (1.20's aquifers flood lush caves; see caveLake): as deep as
		// 2-7 blocks where the cave holds it (1.12's caves are small: most tries land in rock). Batch 9: twice the
		// tries and deeper lakes, for more of 1.20's flooded caves
		for (int i = 0; i < 96; ++i) {
			BlockPos p = floorBelow(w, new BlockPos(bx + rand.nextInt(16), 4 + rand.nextInt(maxY - 4), bz + rand.nextInt(16)));

			if (p != null && inLushCaves(w, p)) {
				p = lowestFloor(w, p, bx, bz);

				for (int level = p.getY() + 1 + rand.nextInt(6); level >= p.getY() + 1; --level) {
					if (caveLake(w, p, level, bx, bz)) {
						break;
					}
				}
			}
		}

		// moss on the ceilings, cave vines hanging from them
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

		// clay with dripleaves, half of it pools of water (1.20's lush_caves_clay: 62 tries; like the moss,
		// they are tried at cave heights only, since 1.12's caves are much smaller than 1.20's)
		for (int i = 0; i < 62; ++i) {
			BlockPos p = solidBelow(w, new BlockPos(bx + rand.nextInt(16), 4 + rand.nextInt(maxY - 4), bz + rand.nextInt(16)));

			if (p != null) {
				p = p.up(rand.nextInt(3) - 1);

				if (inLushCaves(w, p)) {
					clayPatch(w, rand, p, !rand.nextBoolean());
				}
			}
		}

		// moss over the cave floors, with azaleas, moss carpets and grass on it
		for (int i = 0; i < 125; ++i) {
			BlockPos p = floorBelow(w, new BlockPos(bx + rand.nextInt(16), 4 + rand.nextInt(maxY - 4), bz + rand.nextInt(16)));

			if (p != null) {
				mossPatch(w, rand, p, 4 + rand.nextInt(4), 0.8F, false);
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

		// spore blossoms
		for (int i = 0; i < 25; ++i) {
			BlockPos p = ceilingAbove(w, new BlockPos(bx + rand.nextInt(16), 4 + rand.nextInt(maxY - 4), bz + rand.nextInt(16)));

			if (p != null && AeroBlocks.SPORE_BLOSSOM.canPlaceBlockAt(w, p)) {
				w.setBlockState(p, AeroBlocks.SPORE_BLOSSOM.getDefaultState(), 2);
			}
		}

		// vines on the cave walls (1.20's classic_vines_cave_feature: 256 tries in 320 blocks of height)
		for (int i = 0; i < 205; ++i) {
			BlockPos p = new BlockPos(bx + rand.nextInt(16), rand.nextInt(256), bz + rand.nextInt(16));

			if (w.isAirBlock(p) && inLushCaves(w, p)) {
				wallVine(w, p);
			}
		}
	}

	/**
	 * A lake in a low part of a lush cave, up to {@code level}. 1.20's lush
	 * caves have water because its aquifers flood the caves below a water
	 * level; 1.12's caves have none. This floods the cave air connected to
	 * {@code start} (the air on the cave floor) up to {@code level}, only when
	 * all of it is 12 or more blocks under the ground, inside the chunks being
	 * decorated (the 2x2 chunks around {@code bx, bz}, less a block), and held
	 * in by solid blocks (so no water spills out), and not too big. It is where tropical
	 * fish can live (they need water above and below them).
	 */
	/**
	 * Down the slope of the cave floor from {@code p} (the air on the floor) to
	 * the bottom of a dip, where water would collect.
	 */
	private static BlockPos lowestFloor(World w, BlockPos p, int bx, int bz) {
		for (int step = 0; step < 64; ++step) {
			BlockPos best = null;

			for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
				BlockPos n = p.offset(f);

				if (n.getX() < bx - 7 || n.getX() > bx + 22 || n.getZ() < bz - 7 || n.getZ() > bz + 22 || !isAir(w, n)) {
					continue;
				}

				for (int k = 0; k < 8 && n.getY() > 1 && isAir(w, n.down()); ++k) {
					n = n.down();
				}

				if (n.getY() < p.getY() && sturdy(w, n.down(), EnumFacing.UP) && (best == null || n.getY() < best.getY())) {
					best = n;
				}
			}

			if (best == null) {
				return p;
			}

			p = best;
		}

		return p;
	}

	static boolean caveLake(World w, BlockPos start, int level, int bx, int bz) {
		java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<BlockPos>();
		java.util.Set<BlockPos> lake = new java.util.HashSet<BlockPos>();
		// (the top of the lush caves in each column, or -1 where it isn't lush)
		java.util.Map<Long, Integer> top = new java.util.HashMap<Long, Integer>();
		todo.add(start);
		lake.add(start);

		while (!todo.isEmpty()) {
			BlockPos p = todo.poll();

			for (EnumFacing f : EnumFacing.values()) {
				if (f == EnumFacing.UP) {
					continue;
				}

				BlockPos n = p.offset(f);

				if (lake.contains(n)) {
					continue;
				}

				IBlockState s = w.getBlockState(n);
				Material m = s.getMaterial();

				if (m == Material.WATER || (m.blocksMovement() && m != Material.LEAVES && m.isSolid())) {
					continue; // holds the water in
				}

				if (m != Material.AIR) {
					return false; // (it would wash something away, or meet lava)
				}

				// it would spill out of the chunks, or be too near the surface
				if (n.getX() < bx - 7 || n.getX() > bx + 22 || n.getZ() < bz - 7 || n.getZ() > bz + 22 || n.getY() < 1) {
					return false;
				}

				if (!deepUnderground(w, n, top) || w.canSeeSky(n)) {
					return false;
				}

				lake.add(n);

				if (lake.size() > 2000) {
					return false;
				}

				todo.add(n);
			}

			// up, as long as it is under the water level
			BlockPos up = p.up();

			if (up.getY() <= level && !lake.contains(up)) {
				IBlockState s = w.getBlockState(up);

				if (s.getMaterial() == Material.AIR) {
					if (!deepUnderground(w, up, top)) {
						return false;
					}

					lake.add(up);
					todo.add(up);
				} else if (!s.getMaterial().blocksMovement() && s.getMaterial() != Material.WATER) {
					return false;
				}
			}
		}

		if (lake.size() < 4) {
			return false;
		}

		for (BlockPos p : lake) {
			w.setBlockState(p, Blocks.WATER.getDefaultState(), 2);
		}

		return true;
	}

	/** 1.20's VinesFeature: a vine on the first full side (or ceiling) next to {@code p}. */
	private static void wallVine(World w, BlockPos p) {
		for (EnumFacing f : EnumFacing.values()) {
			if (f == EnumFacing.DOWN || !sturdy(w, p.offset(f), f.getOpposite())) {
				continue;
			}

			IBlockState vine = Blocks.VINE.getDefaultState();

			switch (f) {
			case UP:
				vine = vine.withProperty(net.minecraft.block.BlockVine.UP, Boolean.TRUE);
				break;
			case NORTH:
				vine = vine.withProperty(net.minecraft.block.BlockVine.NORTH, Boolean.TRUE);
				break;
			case SOUTH:
				vine = vine.withProperty(net.minecraft.block.BlockVine.SOUTH, Boolean.TRUE);
				break;
			case WEST:
				vine = vine.withProperty(net.minecraft.block.BlockVine.WEST, Boolean.TRUE);
				break;
			default:
				vine = vine.withProperty(net.minecraft.block.BlockVine.EAST, Boolean.TRUE);
				break;
			}

			w.setBlockState(p, vine, 2);
			return;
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

	/** Whether {@code p} is in the Lush Caves biome (a lush column, 12 or more blocks under the ground). */
	private static boolean inLushCaves(World w, BlockPos p) {
		return p.getY() >= 1 && isLush(w, p.getX(), p.getZ())
				&& p.getY() < net.minecraft.world.biome.AeroCaveBiomes.groundHeight(w, p.getX(), p.getZ())
						- net.minecraft.world.biome.AeroCaveBiomes.DEPTH;
	}

	/**
	 * Whether {@code p} is as deep as the lush caves (12 blocks under the
	 * ground): a lake may reach a bit past the edge of a lush area, like 1.20's
	 * aquifers, but never near the surface.
	 */
	private static boolean deepUnderground(World w, BlockPos p, java.util.Map<Long, Integer> cache) {
		long key = ((long) p.getX() << 32) ^ (p.getZ() & 0xFFFFFFFFL);
		Integer t = cache.get(key);

		if (t == null) {
			t = net.minecraft.world.biome.AeroCaveBiomes.groundHeight(w, p.getX(), p.getZ())
					- net.minecraft.world.biome.AeroCaveBiomes.DEPTH;
			cache.put(key, t);
		}

		return p.getY() >= 1 && p.getY() < t.intValue();
	}

	/** 1.20's environment_scan down 12 blocks through air to a solid block (that block, or null). */
	private static BlockPos solidBelow(World w, BlockPos p) {
		if (!isAir(w, p)) {
			return null;
		}

		for (int i = 0; i < 12; ++i) {
			if (w.getBlockState(p).getMaterial().isSolid()) {
				return p;
			}

			p = p.down();

			if (p.getY() < 0) {
				return null;
			}

			if (!isAir(w, p)) {
				break;
			}
		}

		return w.getBlockState(p).getMaterial().isSolid() ? p : null;
	}

	/** 1.20's lush_ground_replaceable: what moss replaces, and clay, gravel and sand. */
	private static boolean lushGroundReplaceable(IBlockState s) {
		Block b = s.getBlock();
		return mossReplaceable(s) || b == AeroBlocks.MOSS_BLOCK || b == Blocks.CLAY || b == Blocks.GRAVEL
				|| b == Blocks.SAND;
	}

	/**
	 * 1.20's clay_with_dripleaves / clay_pool_with_dripleaves (VegetationPatchFeature
	 * and its waterlogged version): a patch of clay 3-4 deep over the floor, the
	 * pool kind filled with water where it is closed in, and dripleaves on it.
	 */
	public static void clayPatch(World w, EaglercraftRandom rand, BlockPos origin, boolean pool) {
		int rx = 4 + rand.nextInt(4) + 1, rz = 4 + rand.nextInt(4) + 1;
		int range = pool ? 5 : 2;
		java.util.List<BlockPos> ground = new java.util.ArrayList<BlockPos>();

		for (int x = -rx; x <= rx; ++x) {
			for (int z = -rz; z <= rz; ++z) {
				boolean ex = x == -rx || x == rx, ez = z == -rz || z == rz;

				if (ex && ez || (ex || ez) && rand.nextFloat() > 0.7F) {
					continue;
				}

				BlockPos m = origin.add(x, 0, z);

				for (int k = 0; isAir(w, m) && k < range && m.getY() > 1; ++k) {
					m = m.down();
				}

				for (int k = 0; !isAir(w, m) && k < range && m.getY() < 255; ++k) {
					m = m.up();
				}

				BlockPos g = m.down();

				if (isAir(w, m) && sturdy(w, g, EnumFacing.UP)) {
					int depth = 3 + (rand.nextFloat() < 0.8F ? 1 : 0);

					if (clayGround(w, g, depth)) {
						ground.add(g);
					}
				}
			}
		}

		java.util.List<BlockPos> plantOn = new java.util.ArrayList<BlockPos>();

		if (pool) {
			// water where the clay is closed in on four sides and below
			java.util.List<BlockPos> water = new java.util.ArrayList<BlockPos>();

			for (BlockPos g : ground) {
				boolean exposed = false;

				for (EnumFacing f : new EnumFacing[] { EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH,
						EnumFacing.WEST, EnumFacing.DOWN }) {
					if (!sturdy(w, g.offset(f), f.getOpposite())) {
						exposed = true;
						break;
					}
				}

				if (!exposed) {
					water.add(g);
				}
			}

			for (BlockPos g : water) {
				w.setBlockState(g, Blocks.WATER.getDefaultState(), 2);
			}

			plantOn = water;
		} else {
			for (BlockPos g : ground) {
				plantOn.add(g.up());
			}
		}

		float chance = pool ? 0.1F : 0.05F;

		for (BlockPos p : plantOn) {
			if (rand.nextFloat() < chance) {
				net.minecraft.block.BlockDripleaf.generate(w, rand, p);
			}
		}
	}

	private static boolean clayGround(World w, BlockPos g, int depth) {
		BlockPos m = g;

		for (int i = 0; i < depth; ++i) {
			IBlockState cur = w.getBlockState(m);

			if (cur.getBlock() != Blocks.CLAY) {
				if (!lushGroundReplaceable(cur)) {
					return i != 0;
				}

				w.setBlockState(m, Blocks.CLAY.getDefaultState(), 2);
				m = m.down();
			}
		}

		return true;
	}

	// ---------------------------------------------------------------- glow lichen

	/**
	 * 1.20's glow_lichen placed feature, in every overworld chunk: 104-157 tries
	 * over 320 blocks of height (83-125 over 1.12's 256), 13 or more blocks
	 * under the ocean floor or ground.
	 */
	public static void glowLichen(World w, EaglercraftRandom rand, int chunkX, int chunkZ) {
		int bx = chunkX * 16 + 8, bz = chunkZ * 16 + 8;

		for (int n = 83 + rand.nextInt(43), i = 0; i < n; ++i) {
			int x = bx + rand.nextInt(16), z = bz + rand.nextInt(16), y = rand.nextInt(256);

			if (y <= floorHeight(w, x, z) - 13) {
				net.minecraft.block.BlockGlowLichen.generate(w, rand, new BlockPos(x, y, z));
			}
		}
	}

	/** 1.20's OCEAN_FLOOR heightmap: the top block that blocks movement. */
	private static int floorHeight(World w, int x, int z) {
		BlockPos p = new BlockPos(x, w.getHeight(x, z), z);

		while (p.getY() > 0) {
			Material m = w.getBlockState(p.down()).getMaterial();

			if (m.blocksMovement() && m != Material.LEAVES) {
				break;
			}

			p = p.down();
		}

		return p.getY();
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
