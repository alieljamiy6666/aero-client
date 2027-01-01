package net.minecraft.world.gen.feature;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBeehive;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.passive.EntityBee;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeehive;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * Aero Client (Minecraft 1.20): bee nests and the flowers bees like.
 * <ul>
 * <li>Bee nests hang under the leaves on the trunk of oak and birch trees,
 * facing south, with 2-3 bees inside (1.20's BeehiveDecorator): on 5% of the
 * trees in plains and sunflower plains, 2% in flower forests and 0.2% in
 * forests and birch forests.</li>
 * <li>An oak or birch sapling that grows with a flower within 2 blocks gets a
 * nest 5% of the time, so you can find bees in worlds made before this.</li>
 * <li>Cornflowers in plains and flower forests, Lily of the Valley in forests,
 * birch forests and flower forests.</li>
 * </ul>
 * Uses its own random numbers, so the vanilla world for a seed is unchanged.
 */
public final class AeroBees {
	private AeroBees() {
	}

	/** After the decorator grew a tree at {@code base}: maybe give it a nest. */
	public static void afterTree(World world, Biome biome, BlockPos base) {
		if (AeroBlocks.BEE_NEST == null) {
			return;
		}

		float chance;

		if (biome == net.minecraft.world.biome.AeroBiomes16.MEADOW) {
			chance = 1.0F; // (1.20's meadow trees: fancy oak and birch with bees)
		} else if (biome == Biomes.PLAINS || biome == Biomes.MUTATED_PLAINS) {
			chance = 0.05F;
		} else if (biome == Biomes.MUTATED_FOREST) {
			chance = 0.02F;
		} else if (biome == Biomes.FOREST || biome == Biomes.FOREST_HILLS || biome == Biomes.BIRCH_FOREST
				|| biome == Biomes.BIRCH_FOREST_HILLS || biome == Biomes.MUTATED_BIRCH_FOREST
				|| biome == Biomes.MUTATED_BIRCH_FOREST_HILLS) {
			chance = 0.002F;
		} else {
			return;
		}

		EaglercraftRandom r = new EaglercraftRandom(world.getSeed() ^ base.toLong() * 0x9E3779B97F4A7C15L ^ 0xBEE5L);

		if (r.nextFloat() < chance) {
			placeNest(world, r, base);
		}
	}

	/** 1.20's TreeGrower: a flower within 2 blocks (and 1 up or down) of the sapling. */
	public static boolean hasFlowersNear(World world, BlockPos sapling) {
		if (AeroBlocks.BEE_NEST == null) {
			return false;
		}

		for (int dx = -2; dx <= 2; ++dx) {
			for (int dy = -1; dy <= 1; ++dy) {
				for (int dz = -2; dz <= 2; ++dz) {
					if (EntityBee.isFlower(world.getBlockState(sapling.add(dx, dy, dz)))) {
						return true;
					}
				}
			}
		}

		return false;
	}

	/** A sapling near flowers grew into a tree: a nest 5% of the time (1.20's oak_bees_005). */
	public static void afterSaplingTree(World world, BlockPos base, EaglercraftRandom rand) {
		if (rand.nextFloat() < 0.05F) {
			placeNest(world, rand, base);
		}
	}

	private static boolean isNestLog(IBlockState s) {
		if (s.getBlock() != Blocks.LOG) {
			return false;
		}

		BlockPlanks.EnumType t = (BlockPlanks.EnumType) s.getValue(BlockOldLog.VARIANT);
		return (t == BlockPlanks.EnumType.OAK || t == BlockPlanks.EnumType.BIRCH)
				&& s.getValue(BlockLog.LOG_AXIS) == BlockLog.EnumAxis.Y;
	}

	/** 1.20's BeehiveDecorator.place for the tree whose trunk starts at {@code base}. */
	public static boolean placeNest(World world, EaglercraftRandom r, BlockPos base) {
		List<BlockPos> logs = new ArrayList<BlockPos>();
		BlockPos p = base;

		while (logs.size() < 32 && isNestLog(world.getBlockState(p))) {
			logs.add(p);
			p = p.up();
		}

		if (logs.size() < 2) {
			return false;
		}

		BlockPos top = logs.get(logs.size() - 1);
		int lowestLeaf = -1;

		search: for (int y = base.getY() + 1; y <= top.getY() + 2; ++y) {
			for (int dx = -3; dx <= 3; ++dx) {
				for (int dz = -3; dz <= 3; ++dz) {
					if (world.getBlockState(new BlockPos(base.getX() + dx, y, base.getZ() + dz))
							.getBlock() instanceof BlockLeaves) {
						lowestLeaf = y;
						break search;
					}
				}
			}
		}

		int y = lowestLeaf >= 0 ? Math.max(lowestLeaf - 1, base.getY() + 1)
				: Math.min(base.getY() + 1 + r.nextInt(3), top.getY());
		List<BlockPos> spots = new ArrayList<BlockPos>();

		for (BlockPos log : logs) {
			if (log.getY() != y) {
				continue;
			}

			for (EnumFacing d : new EnumFacing[] { EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST }) {
				BlockPos at = log.offset(d);

				if (world.isAirBlock(at) && world.isAirBlock(at.south())) {
					spots.add(at);
				}
			}
		}

		if (spots.isEmpty()) {
			return false;
		}

		return putNest(world, r, spots.get(r.nextInt(spots.size())));
	}

	/**
	 * 1.20's BeehiveDecorator for a tree that knows its logs and leaves (the
	 * mangrove): a nest facing south beside a log just below the lowest leaves.
	 */
	public static boolean placeNestOn(World world, EaglercraftRandom r, List<BlockPos> treeLogs, List<BlockPos> treeLeaves) {
		if (AeroBlocks.BEE_NEST == null || treeLogs.isEmpty()) {
			return false;
		}

		int lowLog = Integer.MAX_VALUE, highLog = Integer.MIN_VALUE, lowLeaf = Integer.MAX_VALUE;

		for (BlockPos l : treeLogs) {
			lowLog = Math.min(lowLog, l.getY());
			highLog = Math.max(highLog, l.getY());
		}

		for (BlockPos l : treeLeaves) {
			lowLeaf = Math.min(lowLeaf, l.getY());
		}

		int y = lowLeaf != Integer.MAX_VALUE ? Math.max(lowLeaf - 1, lowLog + 1) : Math.min(lowLog + 1 + r.nextInt(3), highLog);
		AeroBees.lastNestY = y;
		List<BlockPos> spots = new ArrayList<BlockPos>();

		for (BlockPos log : treeLogs) {
			if (log.getY() == y) {
				for (EnumFacing d : new EnumFacing[] { EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST }) {
					spots.add(log.offset(d));
				}
			}
		}

		for (int i = spots.size() - 1; i > 0; --i) {
			java.util.Collections.swap(spots, i, r.nextInt(i + 1));
		}

		for (BlockPos at : spots) {
			if (world.isAirBlock(at) && world.isAirBlock(at.south())) {
				return putNest(world, r, at);
			}
		}

		return false;
	}

	/** (for tests: the height the last mangrove nest was looked for at) */
	public static int lastNestY;

	/** A bee nest facing south at {@code at}, with 2-3 bees inside. */
	public static boolean putNest(World world, EaglercraftRandom r, BlockPos at) {
		world.setBlockState(at,
				AeroBlocks.BEE_NEST.getDefaultState().withProperty(BlockBeehive.FACING, EnumFacing.SOUTH), 2);
		TileEntity te = world.getTileEntity(at);

		if (te instanceof TileEntityBeehive) {
			int bees = 2 + r.nextInt(2);

			for (int i = 0; i < bees; ++i) {
				NBTTagCompound tag = new NBTTagCompound();

				if (new EntityBee(world).writeToNBTAtomically(tag)) {
					((TileEntityBeehive) te).storeBee(tag, r.nextInt(599), false);
				}
			}
		}

		return true;
	}

	/** Cornflower and Lily of the Valley patches, after the rest of the chunk's decoration. */
	public static void decorate(World world, Biome biome, BlockPos corner) {
		if (AeroBlocks.CORNFLOWER == null || world.provider.getDimensionType() != DimensionType.OVERWORLD) {
			return;
		}

		boolean plains = biome == Biomes.PLAINS || biome == Biomes.MUTATED_PLAINS;
		boolean flowerForest = biome == Biomes.MUTATED_FOREST;
		boolean forest = biome == Biomes.FOREST || biome == Biomes.FOREST_HILLS || biome == Biomes.BIRCH_FOREST
				|| biome == Biomes.BIRCH_FOREST_HILLS || biome == Biomes.MUTATED_BIRCH_FOREST
				|| biome == Biomes.MUTATED_BIRCH_FOREST_HILLS;

		if (!plains && !flowerForest && !forest) {
			return;
		}

		EaglercraftRandom r = new EaglercraftRandom(
				world.getSeed() ^ (corner.getX() * 341873128712L + corner.getZ() * 132897987541L) ^ 0xF10E5L);

		if ((plains && r.nextInt(3) == 0) || flowerForest) {
			patch(world, r, corner, AeroBlocks.CORNFLOWER);
		}

		if ((forest && r.nextInt(4) == 0) || flowerForest) {
			patch(world, r, corner, AeroBlocks.LILY_OF_THE_VALLEY);
		}
	}

	/** Like 1.12's WorldGenFlowers: 32 tries around one spot, kept inside the chunks being decorated. */
	private static void patch(World world, EaglercraftRandom r, BlockPos corner, Block flower) {
		int cx = corner.getX() + 12 + r.nextInt(8);
		int cz = corner.getZ() + 12 + r.nextInt(8);
		BlockPos center = world.getHeight(new BlockPos(cx, 0, cz));

		for (int i = 0; i < 32; ++i) {
			BlockPos at = center.add(r.nextInt(5) - r.nextInt(5), r.nextInt(3) - r.nextInt(3),
					r.nextInt(5) - r.nextInt(5));

			if (world.isAirBlock(at) && at.getY() < 255 && world.getBlockState(at.down()).getBlock() == Blocks.GRASS
					&& flower.canPlaceBlockAt(world, at)) {
				world.setBlockState(at, flower.getDefaultState(), 2);
			}
		}
	}
}
