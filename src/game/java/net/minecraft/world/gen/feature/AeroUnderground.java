package net.minecraft.world.gen.feature;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAmethystCluster;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): underground generation for the overworld.
 * <ul>
 * <li>Copper Ore: 16 veins of up to 10 blocks per chunk, most common around
 * y 48 (1.20's ore_copper, fitted to 1.12's height).</li>
 * <li>Amethyst geodes: 1 chunk in 24, between y 6 and 30. Built like 1.20's
 * GeodeFeature: smooth basalt outside, calcite, then amethyst with some budding
 * amethyst (buds and clusters growing into the hollow middle), usually with a
 * crack in the side.</li>
 * </ul>
 * Uses its own random numbers, so the vanilla terrain for a seed is unchanged,
 * and stays inside the 2x2 chunks being decorated (no runaway chunk loading).
 */
public final class AeroUnderground {
	private static final EnumFacing[] DIRECTIONS = EnumFacing.values();

	private AeroUnderground() {
	}

	/** {@code corner} is the decorated chunk's corner (chunk * 16). */
	public static void decorate(World world, BlockPos corner) {
		if (world.provider.getDimensionType() != DimensionType.OVERWORLD || AeroBlocks.COPPER_ORE == null) {
			return;
		}

		EaglercraftRandom r = new EaglercraftRandom(
				world.getSeed() ^ (corner.getX() * 341873128712L + corner.getZ() * 132897987541L) ^ 0xC0FFE7L);
		WorldGenMinable copper = new WorldGenMinable(AeroBlocks.COPPER_ORE.getDefaultState(), 10);

		for (int i = 0; i < 16; ++i) {
			BlockPos at = corner.add(r.nextInt(16), r.nextInt(48) + r.nextInt(48), r.nextInt(16));
			copper.generate(world, r, at);
		}

		if (r.nextInt(24) == 0) {
			geode(world, r, corner);
		}
	}

	// ------------------------------------------------------------------ geodes

	/** 1.20's GeodeFeature with the amethyst geode settings. */
	public static boolean geode(World world, EaglercraftRandom r, BlockPos corner) {
		// the 2x2 chunk area being decorated: corner .. corner + 31
		int minX = corner.getX(), minZ = corner.getZ(), maxX = minX + 31, maxZ = minZ + 31;
		BlockPos origin = corner.add(8 + r.nextInt(4), 6 + r.nextInt(25), 8 + r.nextInt(4));
		int points = 3 + r.nextInt(2);
		List<BlockPos> centers = new ArrayList<BlockPos>();
		List<Integer> offsets = new ArrayList<Integer>();
		int invalid = 0;

		for (int i = 0; i < points; ++i) {
			BlockPos p = origin.add(4 + r.nextInt(3), 4 + r.nextInt(3), 4 + r.nextInt(3));
			IBlockState s = world.getBlockState(p);

			if (s.getMaterial() == Material.AIR || s.getMaterial().isLiquid() || s.getBlock() == Blocks.BEDROCK
					|| s.getBlock() == Blocks.ICE || s.getBlock() == Blocks.PACKED_ICE) {
				if (++invalid > 1) {
					return false;
				}
			}

			centers.add(p);
			offsets.add(Integer.valueOf(1 + r.nextInt(2)));
		}

		double d0 = (double) points / 6.0D;
		double filling = 1.0D / Math.sqrt(1.7D);
		double inner = 1.0D / Math.sqrt(2.2D + d0);
		double middle = 1.0D / Math.sqrt(3.2D + d0);
		double outer = 1.0D / Math.sqrt(4.2D + d0);
		double crackSize = 1.0D / Math.sqrt(2.0D + r.nextDouble() / 2.0D + (points > 3 ? d0 : 0.0D));
		boolean crack = r.nextFloat() < 0.95F;
		List<BlockPos> crackPoints = new ArrayList<BlockPos>();

		if (crack) {
			int side = r.nextInt(4);
			int k = points * 2 + 1;

			if (side == 0) {
				crackPoints.add(origin.add(k, 7, 0));
				crackPoints.add(origin.add(k, 5, 0));
				crackPoints.add(origin.add(k, 1, 0));
			} else if (side == 1) {
				crackPoints.add(origin.add(0, 7, k));
				crackPoints.add(origin.add(0, 5, k));
				crackPoints.add(origin.add(0, 1, k));
			} else if (side == 2) {
				crackPoints.add(origin.add(k, 7, k));
				crackPoints.add(origin.add(k, 5, k));
				crackPoints.add(origin.add(k, 1, k));
			} else {
				crackPoints.add(origin.add(0, 7, 0));
				crackPoints.add(origin.add(0, 5, 0));
				crackPoints.add(origin.add(0, 1, 0));
			}
		}

		Noise3 noise = new Noise3(r.nextLong());
		List<BlockPos> budding = new ArrayList<BlockPos>();
		IBlockState basalt = AeroBlocks.SMOOTH_BASALT.getDefaultState();
		IBlockState calcite = AeroBlocks.CALCITE.getDefaultState();
		IBlockState amethyst = AeroBlocks.AMETHYST_BLOCK.getDefaultState();
		IBlockState buddingState = AeroBlocks.BUDDING_AMETHYST.getDefaultState();
		IBlockState air = Blocks.AIR.getDefaultState();

		for (int x = -16; x <= 16; ++x) {
			for (int y = -16; y <= 16; ++y) {
				for (int z = -16; z <= 16; ++z) {
					int px = origin.getX() + x, py = origin.getY() + y, pz = origin.getZ() + z;

					if (px < minX || px > maxX || pz < minZ || pz > maxZ || py < 1 || py > 250) {
						continue;
					}

					double n = noise.get(px, py, pz) * 0.05D;
					double sum = 0.0D;
					double crackSum = 0.0D;

					for (int i = 0; i < centers.size(); ++i) {
						BlockPos c = centers.get(i);
						sum += 1.0D / Math.sqrt(distSq(px, py, pz, c) + offsets.get(i).intValue()) + n;
					}

					for (BlockPos c : crackPoints) {
						crackSum += 1.0D / Math.sqrt(distSq(px, py, pz, c) + 2.0D) + n;
					}

					if (sum < outer) {
						continue;
					}

					BlockPos pos = new BlockPos(px, py, pz);

					if (crack && crackSum >= crackSize && sum < filling) {
						set(world, pos, air);
					} else if (sum >= filling) {
						set(world, pos, air);
					} else if (sum >= inner) {
						boolean bud = r.nextFloat() < 0.083F;

						if (set(world, pos, bud ? buddingState : amethyst) && bud && r.nextFloat() < 0.35F) {
							budding.add(pos);
						}
					} else if (sum >= middle) {
						set(world, pos, calcite);
					} else {
						set(world, pos, basalt);
					}
				}
			}
		}

		Block[] buds = { AeroBlocks.SMALL_AMETHYST_BUD, AeroBlocks.MEDIUM_AMETHYST_BUD, AeroBlocks.LARGE_AMETHYST_BUD,
				AeroBlocks.AMETHYST_CLUSTER };

		for (BlockPos b : budding) {
			Block bud = buds[r.nextInt(buds.length)];

			for (EnumFacing face : DIRECTIONS) {
				BlockPos at = b.offset(face);

				if (at.getX() < minX || at.getX() > maxX || at.getZ() < minZ || at.getZ() > maxZ) {
					continue;
				}

				IBlockState there = world.getBlockState(at);

				if (there.getMaterial() == Material.AIR
						|| (there.getMaterial() == Material.WATER && there.getBlock() == Blocks.WATER)) {
					world.setBlockState(at, bud.getDefaultState().withProperty(BlockAmethystCluster.FACING, face), 2);
					break;
				}
			}
		}

		return true;
	}

	private static double distSq(int x, int y, int z, BlockPos c) {
		double dx = x - c.getX(), dy = y - c.getY(), dz = z - c.getZ();
		return dx * dx + dy * dy + dz * dz;
	}

	/** Places a geode block unless the spot holds something geodes never replace. */
	private static boolean set(World world, BlockPos pos, IBlockState state) {
		Block there = world.getBlockState(pos).getBlock();

		if (there == Blocks.BEDROCK || there == Blocks.MOB_SPAWNER || there == Blocks.CHEST
				|| there == Blocks.END_PORTAL_FRAME) {
			return false;
		}

		world.setBlockState(pos, state, 2);
		return true;
	}

	/** Smooth 3D value noise in [-1, 1] (stands in for 1.20's geode noise). */
	static final class Noise3 {
		private final long seed;

		Noise3(long seed) {
			this.seed = seed;
		}

		private double lattice(int x, int y, int z) {
			long h = this.seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
			h ^= h >>> 33;
			h *= 0xFF51AFD7ED558CCDL;
			h ^= h >>> 33;
			return ((h >>> 11) * 0x1.0p-53) * 2.0D - 1.0D;
		}

		private static double smooth(double t) {
			return t * t * (3.0D - 2.0D * t);
		}

		double get(int bx, int by, int bz) {
			double fx = bx / 4.0D, fy = by / 4.0D, fz = bz / 4.0D;
			int x0 = (int) Math.floor(fx), y0 = (int) Math.floor(fy), z0 = (int) Math.floor(fz);
			double tx = smooth(fx - x0), ty = smooth(fy - y0), tz = smooth(fz - z0);
			double c00 = lerp(tx, lattice(x0, y0, z0), lattice(x0 + 1, y0, z0));
			double c10 = lerp(tx, lattice(x0, y0 + 1, z0), lattice(x0 + 1, y0 + 1, z0));
			double c01 = lerp(tx, lattice(x0, y0, z0 + 1), lattice(x0 + 1, y0, z0 + 1));
			double c11 = lerp(tx, lattice(x0, y0 + 1, z0 + 1), lattice(x0 + 1, y0 + 1, z0 + 1));
			return lerp(tz, lerp(ty, c00, c10), lerp(ty, c01, c11));
		}

		private static double lerp(double t, double a, double b) {
			return a + t * (b - a);
		}
	}
}
