package net.minecraft.world.gen.feature;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.AeroMangroveBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockMangrove;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the mangrove and tall mangrove trees, built
 * the way 1.20's configured features "mangrove" and "tall_mangrove" are: the
 * trunk lifted on roots (MangroveRootPlacer: arms reaching down and out to
 * the ground, muddy where they go through mud, moss carpet on some), an
 * upwards-branching trunk (UpwardsBranchingTrunkPlacer), leaves scattered
 * around each branch (RandomSpreadFoliagePlacer), vines on the leaves and
 * propagules hanging under them.
 */
public class WorldGenMangroveTree extends WorldGenAbstractTree {
	private static final EnumFacing[] HORIZONTALS = { EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST };
	private final boolean tall;
	private World world;
	private EaglercraftRandom rand;
	private final Map<BlockPos, IBlockState> placed = new LinkedHashMap<BlockPos, IBlockState>();
	private final List<BlockPos> leaves = new ArrayList<BlockPos>();
	private final List<BlockPos> logs = new ArrayList<BlockPos>();

	public WorldGenMangroveTree(boolean notify, boolean tall) {
		super(notify);
		this.tall = tall;
	}

	// ------------------------------------------------------------------ what's free

	private IBlockState at(BlockPos p) {
		IBlockState s = this.placed.get(p);
		return s != null ? s : this.world.getBlockState(p);
	}

	/** 1.20's TreeFeature.validTreePos: air, water, or something trees replace (plants, leaves, vines...). */
	private boolean validTreePos(BlockPos p) {
		if (p.getY() < 1 || p.getY() > 254) {
			return false;
		}

		IBlockState s = this.at(p);
		Material m = s.getMaterial();
		Block b = s.getBlock();
		return m == Material.AIR || m == Material.WATER || m == Material.LEAVES || m == Material.VINE || b == Blocks.TALLGRASS
				|| b == Blocks.DOUBLE_PLANT || b == Blocks.DEADBUSH || b == AeroBlocks.HANGING_ROOTS
				|| b == net.minecraft.block.AeroOceanBlocks.SEAGRASS || b == net.minecraft.block.AeroOceanBlocks.TALL_SEAGRASS;
	}

	private static boolean isMud(Block b) {
		return b == AeroMangroveBlocks.MUD || b == AeroMangroveBlocks.MUDDY_MANGROVE_ROOTS;
	}

	/** mangrove_roots_can_grow_through. */
	private boolean rootsGrowThrough(BlockPos p) {
		Block b = this.at(p).getBlock();
		return isMud(b) || b == AeroMangroveBlocks.MANGROVE_ROOTS || b == AeroBlocks.MOSS_CARPET || b == Blocks.VINE
				|| b == AeroMangroveBlocks.MANGROVE_PROPAGULE || b == Blocks.SNOW_LAYER;
	}

	/** mangrove_logs_can_grow_through. */
	private boolean logsGrowThrough(BlockPos p) {
		Block b = this.at(p).getBlock();
		return isMud(b) || b == AeroMangroveBlocks.MANGROVE_ROOTS || b == AeroBlocks.MANGROVE.leaves || b == AeroBlocks.MANGROVE.log
				|| b == AeroMangroveBlocks.MANGROVE_PROPAGULE || b == AeroBlocks.MOSS_CARPET || b == Blocks.VINE;
	}

	private boolean canPlaceRoot(BlockPos p) {
		return this.validTreePos(p) || this.rootsGrowThrough(p);
	}

	private void set(BlockPos p, IBlockState s) {
		this.placed.put(p, s);
	}

	// ------------------------------------------------------------------ generate

	public boolean generate(World worldIn, EaglercraftRandom r, BlockPos pos) {
		this.world = worldIn;
		this.rand = r;
		this.placed.clear();
		this.leaves.clear();
		this.logs.clear();
		// (base_height + random(height_rand_a + 1) + random(height_rand_b + 1); trunk_offset_y)
		int height = this.tall ? 4 + r.nextInt(2) + r.nextInt(10) : 2 + r.nextInt(2) + r.nextInt(5);
		BlockPos origin = pos.up(this.tall ? 3 + r.nextInt(5) : 1 + r.nextInt(3));

		if (pos.getY() < 1 || origin.getY() + height + 1 > 255) {
			return false;
		}

		// TreeFeature.getMaxFreeTreeHeight (two_layers_feature_size: radius 0 below 2 (3 for tall), 2 above)
		int limit = this.tall ? 3 : 2;

		for (int i = 0; i <= height + 1; ++i) {
			int rr = i < limit ? 0 : 2;

			for (int dx = -rr; dx <= rr; ++dx) {
				for (int dz = -rr; dz <= rr; ++dz) {
					BlockPos p = origin.add(dx, i, dz);

					if (!this.validTreePos(p) && !this.logsGrowThrough(p)) {
						return false;
					}
				}
			}
		}

		if (!this.placeRoots(pos, origin)) {
			return false;
		}

		List<BlockPos> foliage = this.placeTrunk(height, origin);

		for (BlockPos f : foliage) {
			for (int i = 0; i < 70; ++i) {
				BlockPos p = f.add(r.nextInt(3) - r.nextInt(3), r.nextInt(2) - r.nextInt(2), r.nextInt(3) - r.nextInt(3));

				if (this.validTreePos(p) && !(this.at(p).getBlock() instanceof BlockLeaves)) {
					this.set(p, AeroBlocks.MANGROVE.leaves.getDefaultState().withProperty(BlockLeaves.CHECK_DECAY, Boolean.FALSE));
					this.leaves.add(p);
				}
			}
		}

		for (Map.Entry<BlockPos, IBlockState> e : this.placed.entrySet()) {
			this.setBlockAndNotifyAdequately(worldIn, e.getKey(), e.getValue());
		}

		this.placed.clear();
		this.decorate();
		return true;
	}

	// ------------------------------------------------------------------ roots

	private boolean placeRoots(BlockPos pos, BlockPos origin) {
		for (BlockPos p = pos; p.getY() < origin.getY(); p = p.up()) {
			if (!this.canPlaceRoot(p)) {
				return false;
			}
		}

		List<BlockPos> roots = new ArrayList<BlockPos>();
		roots.add(origin.down());

		for (EnumFacing d : HORIZONTALS) {
			List<BlockPos> arm = new ArrayList<BlockPos>();

			if (!this.simulateRoots(origin.offset(d), d, origin, arm, 0)) {
				return false;
			}

			roots.addAll(arm);
			roots.add(origin.offset(d));
		}

		for (BlockPos p : roots) {
			if (!this.canPlaceRoot(p)) {
				continue;
			}

			if (isMud(this.at(p).getBlock())) {
				this.set(p, AeroMangroveBlocks.MUDDY_MANGROVE_ROOTS.getDefaultState().withProperty(BlockRotatedPillar.AXIS,
						EnumFacing.Axis.Y));
			} else {
				this.set(p, AeroMangroveBlocks.MANGROVE_ROOTS.getDefaultState());

				// (above_root_placement: moss carpet on half the roots with air above)
				if (this.rand.nextFloat() < 0.5F && this.at(p.up()).getMaterial() == Material.AIR) {
					this.set(p.up(), AeroBlocks.MOSS_CARPET.getDefaultState());
				}
			}
		}

		return true;
	}

	private boolean simulateRoots(BlockPos pos, EnumFacing d, BlockPos origin, List<BlockPos> roots, int length) {
		if (length == 15 || roots.size() > 15) {
			return false;
		}

		for (BlockPos p : this.potentialRootPositions(pos, d, origin)) {
			if (this.canPlaceRoot(p)) {
				roots.add(p);

				if (!this.simulateRoots(p, d, origin, roots, length + 1)) {
					return false;
				}
			}
		}

		return true;
	}

	private List<BlockPos> potentialRootPositions(BlockPos pos, EnumFacing d, BlockPos origin) {
		BlockPos below = pos.down();
		BlockPos side = pos.offset(d);
		int i = Math.abs(pos.getX() - origin.getX()) + Math.abs(pos.getY() - origin.getY()) + Math.abs(pos.getZ() - origin.getZ());
		List<BlockPos> out = new ArrayList<BlockPos>();

		if (i > 5 && i <= 8) {
			out.add(below);

			if (this.rand.nextFloat() < 0.2F) {
				out.add(side.down());
			}
		} else if (i > 8) {
			out.add(below);
		} else if (this.rand.nextFloat() < 0.2F) {
			out.add(below);
		} else {
			out.add(this.rand.nextBoolean() ? side : below);
		}

		return out;
	}

	// ------------------------------------------------------------------ trunk

	private boolean placeLog(BlockPos p) {
		if (this.validTreePos(p) || this.logsGrowThrough(p)) {
			this.set(p, AeroBlocks.MANGROVE.log.getDefaultState().withProperty(BlockLog.LOG_AXIS, BlockLog.EnumAxis.Y));
			this.logs.add(p);
			return true;
		}

		return false;
	}

	/** UpwardsBranchingTrunkPlacer: the foliage spots. */
	private List<BlockPos> placeTrunk(int height, BlockPos origin) {
		List<BlockPos> foliage = new ArrayList<BlockPos>();
		int maxSteps = this.tall ? 6 : 4;

		for (int i = 0; i < height; ++i) {
			int y = origin.getY() + i;

			if (this.placeLog(new BlockPos(origin.getX(), y, origin.getZ())) && i < height - 1
					&& this.rand.nextFloat() < 0.5F) {
				EnumFacing d = HORIZONTALS[this.rand.nextInt(4)];
				int k = this.rand.nextInt(2);
				int l = Math.max(0, k - this.rand.nextInt(2) - 1);
				int steps = 1 + this.rand.nextInt(maxSteps);
				this.placeBranch(height, foliage, origin.getX(), y, origin.getZ(), d, l, steps);
			}

			if (i == height - 1) {
				foliage.add(new BlockPos(origin.getX(), y + 1, origin.getZ()));
			}
		}

		return foliage;
	}

	private void placeBranch(int height, List<BlockPos> foliage, int x, int y, int z, EnumFacing d, int length, int steps) {
		int top = y + length;
		int j = x, k = z;

		for (int l = length; l < height && steps > 0; ++l, --steps) {
			if (l >= 1) {
				int y1 = y + l;
				j += d.getFrontOffsetX();
				k += d.getFrontOffsetZ();
				top = y1;
				BlockPos p = new BlockPos(j, y1, k);

				if (this.placeLog(p)) {
					top = y1 + 1;
				}

				foliage.add(p);
			}
		}

		if (top - y > 1) {
			BlockPos p = new BlockPos(j, top, k);
			foliage.add(p);
			foliage.add(p.down(2));
		}
	}

	// ------------------------------------------------------------------ decorators

	private void decorate() {
		// leave_vine (0.125): vines down to 4 blocks below the leaves' sides
		for (BlockPos leaf : this.leaves) {
			this.vine(leaf.west(), BlockVine.EAST);
			this.vine(leaf.east(), BlockVine.WEST);
			this.vine(leaf.north(), BlockVine.SOUTH);
			this.vine(leaf.south(), BlockVine.NORTH);
		}

		// attached_to_leaves (0.14): propagules of any age hanging under the leaves, not next to each other
		List<BlockPos> shuffled = new ArrayList<BlockPos>(this.leaves);

		for (int i = shuffled.size() - 1; i > 0; --i) {
			Collections.swap(shuffled, i, this.rand.nextInt(i + 1));
		}

		Set<BlockPos> taken = new HashSet<BlockPos>();

		for (BlockPos leaf : shuffled) {
			BlockPos p = leaf.down();

			if (!taken.contains(p) && this.rand.nextFloat() < 0.14F && this.world.isAirBlock(p) && this.world.isAirBlock(p.down())
					&& this.world.getBlockState(leaf).getBlock() == AeroBlocks.MANGROVE.leaves) {
				for (int dx = -1; dx <= 1; ++dx) {
					for (int dz = -1; dz <= 1; ++dz) {
						taken.add(p.add(dx, 0, dz));
					}
				}

				this.setBlockAndNotifyAdequately(this.world, p, AeroMangroveBlocks.MANGROVE_PROPAGULE.getDefaultState()
						.withProperty(BlockMangrove.Propagule.HANGING, Boolean.TRUE)
						.withProperty(BlockMangrove.Propagule.AGE, Integer.valueOf(this.rand.nextInt(5))));
			}
		}

		this.beehive();
	}

	/** beehive (0.01, batch 10): a bee nest beside the trunk just under the leaves (1.20's mangrove decorators). */
	private void beehive() {
		if (this.rand.nextFloat() < 0.01F) {
			AeroBees.placeNestOn(this.world, this.rand, this.logs, this.leaves);
		}
	}

	private void vine(BlockPos p, PropertyBool side) {
		if (this.rand.nextFloat() >= 0.125F || !this.world.isAirBlock(p)) {
			return;
		}

		IBlockState vine = Blocks.VINE.getDefaultState().withProperty(side, Boolean.TRUE);
		this.setBlockAndNotifyAdequately(this.world, p, vine);

		for (int i = 4; i > 0; --i) {
			p = p.down();

			if (!this.world.isAirBlock(p)) {
				break;
			}

			this.setBlockAndNotifyAdequately(this.world, p, vine);
		}
	}
}
