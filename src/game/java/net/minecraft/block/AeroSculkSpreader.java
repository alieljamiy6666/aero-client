package net.minecraft.block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): how sculk spreads (1.20's SculkSpreader and
 * the sculk behaviours of sculk, sculk veins and everything else).
 * <p>
 * Charge cursors carry experience over sculk and sculk veins. A vein uses a
 * charge to turn the block it's on into sculk (which grows veins around it);
 * sculk far enough from the catalyst may use 10 to grow a sculk sensor or
 * (1 in 11) a shrieker on top; charges die out as they go. World generation
 * uses a spreader of its own (cheaper growths, shriekers that can summon, kept
 * within 15 blocks and inside the chunks being decorated).
 */
public class AeroSculkSpreader {
	private static final int SCULK = 1, VEIN = 2, OTHER = 0;
	private static final Vec3i[] NON_CORNER_NEIGHBOURS;

	static {
		List<Vec3i> l = new ArrayList<Vec3i>();

		for (int x = -1; x <= 1; x++) {
			for (int y = -1; y <= 1; y++) {
				for (int z = -1; z <= 1; z++) {
					int n = Math.abs(x) + Math.abs(y) + Math.abs(z);

					if (n == 1 || n == 2) {
						l.add(new Vec3i(x, y, z));
					}
				}
			}
		}

		NON_CORNER_NEIGHBOURS = l.toArray(new Vec3i[0]);
	}

	public final boolean worldGen;
	final int growthSpawnCost, noGrowthRadius, chargeDecayRate, additionalDecayRate;
	private List<Cursor> cursors = new ArrayList<Cursor>();
	/** World generation: the blocks it may change ({@code minX..maxX}, {@code minZ..maxZ}). */
	int minX = Integer.MIN_VALUE, maxX = Integer.MAX_VALUE, minZ = Integer.MIN_VALUE, maxZ = Integer.MAX_VALUE;

	AeroSculkSpreader(boolean worldGen, int growthSpawnCost, int noGrowthRadius, int chargeDecayRate,
			int additionalDecayRate) {
		this.worldGen = worldGen;
		this.growthSpawnCost = growthSpawnCost;
		this.noGrowthRadius = noGrowthRadius;
		this.chargeDecayRate = chargeDecayRate;
		this.additionalDecayRate = additionalDecayRate;
	}

	public static AeroSculkSpreader level() {
		return new AeroSculkSpreader(false, 10, 4, 10, 5);
	}

	public static AeroSculkSpreader worldGen(int minX, int minZ, int maxX, int maxZ) {
		AeroSculkSpreader s = new AeroSculkSpreader(true, 50, 1, 5, 10);
		s.minX = minX;
		s.minZ = minZ;
		s.maxX = maxX;
		s.maxZ = maxZ;
		return s;
	}

	static final class Cursor {
		BlockPos pos;
		int charge;
		int updateDelay;
		int decayDelay = 1;
		/** The faces of the vein it was last on (-1: never on one; 0: on sculk). */
		int facings = -1;

		Cursor(BlockPos pos, int charge) {
			this.pos = pos;
			this.charge = charge;
		}
	}

	public boolean isEmpty() {
		return this.cursors.isEmpty();
	}

	public void clear() {
		this.cursors.clear();
	}

	public void addCursors(BlockPos pos, int charge) {
		while (charge > 0) {
			int i = Math.min(charge, 1000);

			if (this.cursors.size() < 32) {
				this.cursors.add(new Cursor(pos, i));
			}

			charge -= i;
		}
	}

	boolean inBounds(BlockPos p) {
		return p.getX() >= this.minX && p.getX() <= this.maxX && p.getZ() >= this.minZ && p.getZ() <= this.maxZ
				&& p.getY() > 0 && p.getY() < 255;
	}

	// ---------------------------------------------------------------- what's replaceable

	boolean replaceable(IBlockState s) {
		if (BlockSculk.replaceable(s)) {
			return true;
		}

		if (!this.worldGen) {
			return false;
		}

		// 1.20's sculk_replaceable_world_gen adds the deepslate of ancient cities
		Block b = s.getBlock();
		return b == AeroBlocks.DEEPSLATE_BRICKS || b == AeroBlocks.DEEPSLATE_TILES || b == AeroBlocks.COBBLED_DEEPSLATE
				|| b == AeroBlocks.CRACKED_DEEPSLATE_BRICKS || b == AeroBlocks.CRACKED_DEEPSLATE_TILES
				|| b == AeroBlocks.POLISHED_DEEPSLATE;
	}

	private static int kind(IBlockState s) {
		Block b = s.getBlock();
		return b == AeroBlocks11c.SCULK ? SCULK : b instanceof BlockSculk.Vein ? VEIN : OTHER;
	}

	static boolean sturdy(World w, BlockPos p, EnumFacing face) {
		return w.getBlockState(p).func_193401_d(w, p, face) == BlockFaceShape.SOLID;
	}

	// ---------------------------------------------------------------- the cursors

	public void update(World world, BlockPos catalyst, EaglercraftRandom rand, boolean convert) {
		if (this.cursors.isEmpty()) {
			return;
		}

		List<Cursor> kept = new ArrayList<Cursor>();
		Map<BlockPos, Cursor> at = new HashMap<BlockPos, Cursor>();
		Map<BlockPos, Integer> charges = new LinkedHashMap<BlockPos, Integer>();

		for (Cursor c : this.cursors) {
			this.updateCursor(c, world, catalyst, rand, convert);

			if (c.charge <= 0) {
				if (!this.worldGen) {
					world.playEvent(3006, c.pos, 0);
				}
			} else {
				Integer had = charges.get(c.pos);
				charges.put(c.pos, Integer.valueOf((had == null ? 0 : had.intValue()) + c.charge));
				Cursor other = at.get(c.pos);

				if (other == null) {
					at.put(c.pos, c);
					kept.add(c);
				} else if (!this.worldGen && c.charge + other.charge <= 1000) {
					other.charge += c.charge;
				} else {
					kept.add(c);

					if (c.charge < other.charge) {
						at.put(c.pos, c);
					}
				}
			}
		}

		if (!this.worldGen) {
			for (Map.Entry<BlockPos, Integer> e : charges.entrySet()) {
				Cursor c = at.get(e.getKey());
				int total = e.getValue().intValue();

				if (total > 0 && c != null && c.facings >= 0) {
					int i = (int) (Math.log1p(total) / 2.3F) + 1;
					world.playEvent(3006, e.getKey(), (i << 6) + (c.facings & 63));
				}
			}
		}

		this.cursors = kept;
	}

	private void updateCursor(Cursor c, World w, BlockPos catalyst, EaglercraftRandom rand, boolean convert) {
		if (c.charge <= 0 || !this.worldGen && !w.isBlockLoaded(c.pos)) {
			return;
		}

		if (c.updateDelay > 0) {
			--c.updateDelay;
			return;
		}

		IBlockState bs = w.getBlockState(c.pos);
		int k = kind(bs);

		if (convert && this.attemptSpreadVein(w, c.pos, bs, k, c.facings)) {
			bs = w.getBlockState(c.pos);
			k = kind(bs);

			if (!this.worldGen) {
				w.playSound(null, c.pos, AeroSounds.SCULK_SPREAD, SoundCategory.BLOCKS, 1.0F, 1.0F);
			}
		}

		c.charge = this.attemptUseCharge(c, k, w, catalyst, rand, convert);

		if (c.charge <= 0) {
			this.onDischarged(w, bs, c.pos, k);
			return;
		}

		BlockPos next = this.validMovementPos(w, c.pos, rand);

		if (next != null) {
			this.onDischarged(w, bs, c.pos, k);
			c.pos = next;

			if (this.worldGen) {
				double dx = next.getX() - catalyst.getX(), dz = next.getZ() - catalyst.getZ();

				if (dx * dx + dz * dz >= 225.0D) {
					c.charge = 0;
					return;
				}
			}

			bs = w.getBlockState(next);
		}

		int nk = kind(bs);

		if (nk != OTHER) {
			c.facings = nk == VEIN ? BlockGlowLichen.mask(bs) : 0;
		}

		// sculk and veins: 1; others count down
		c.decayDelay = nk != OTHER ? 1 : Math.max(c.decayDelay - 1, 0);
		c.updateDelay = 1;
	}

	private BlockPos validMovementPos(World w, BlockPos pos, EaglercraftRandom rand) {
		Vec3i[] order = NON_CORNER_NEIGHBOURS.clone();

		for (int i = order.length - 1; i > 0; i--) {
			int j = rand.nextInt(i + 1);
			Vec3i t = order[i];
			order[i] = order[j];
			order[j] = t;
		}

		BlockPos found = null;

		for (Vec3i v : order) {
			BlockPos p = pos.add(v);

			if (this.worldGen && !this.inBounds(p)) {
				continue;
			}

			IBlockState s = w.getBlockState(p);

			if (kind(s) != OTHER && movementUnobstructed(w, pos, p)) {
				found = p;

				if (this.hasSubstrateAccess(w, s, p)) {
					break;
				}
			}
		}

		return found;
	}

	private static boolean movementUnobstructed(World w, BlockPos from, BlockPos to) {
		int dx = to.getX() - from.getX(), dy = to.getY() - from.getY(), dz = to.getZ() - from.getZ();

		if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1) {
			return true;
		}

		EnumFacing fx = dx < 0 ? EnumFacing.WEST : EnumFacing.EAST, fy = dy < 0 ? EnumFacing.DOWN : EnumFacing.UP,
				fz = dz < 0 ? EnumFacing.NORTH : EnumFacing.SOUTH;

		if (dx == 0) {
			return unobstructed(w, from, fy) || unobstructed(w, from, fz);
		} else if (dy == 0) {
			return unobstructed(w, from, fx) || unobstructed(w, from, fz);
		} else {
			return unobstructed(w, from, fx) || unobstructed(w, from, fy);
		}
	}

	private static boolean unobstructed(World w, BlockPos pos, EnumFacing d) {
		BlockPos p = pos.offset(d);
		return !sturdy(w, p, d.getOpposite());
	}

	private boolean hasSubstrateAccess(World w, IBlockState s, BlockPos pos) {
		if (kind(s) != VEIN) {
			return false;
		}

		int m = BlockGlowLichen.mask(s);

		for (EnumFacing d : EnumFacing.values()) {
			if ((m & (1 << d.getIndex())) != 0 && BlockSculk.replaceable(w.getBlockState(pos.offset(d)))) {
				return true;
			}
		}

		return false;
	}

	// ---------------------------------------------------------------- spreading veins

	private boolean attemptSpreadVein(World w, BlockPos pos, IBlockState bs, int k, int facings) {
		if (k == OTHER) {
			if (facings < 0) {
				return this.spreadAll(w, pos, w.getBlockState(pos), true) > 0;
			} else if (facings != 0) {
				Material m = bs.getMaterial();
				return (m == Material.AIR || AeroWaterlogging.isWaterSource(bs)) && this.regrow(w, pos, bs, facings);
			}
		}

		return this.spreadAll(w, pos, bs, false) > 0;
	}

	/** 1.20's SculkVeinBlock.regrow: a vein back on the faces it had. */
	private boolean regrow(World w, BlockPos pos, IBlockState state, int facings) {
		int m = 0;

		for (EnumFacing d : EnumFacing.values()) {
			if ((facings & (1 << d.getIndex())) != 0 && BlockGlowLichen.canAttach(w, pos, d)) {
				m |= 1 << d.getIndex();
			}
		}

		if (m == 0) {
			return false;
		}

		IBlockState v = BlockSculk.Vein.VEINS[0].withMaskOf(state, m);

		if (v == null) {
			return false;
		}

		this.set(w, pos, v, 3);
		return true;
	}

	private void set(World w, BlockPos pos, IBlockState s, int flags) {
		if (!this.worldGen || this.inBounds(pos)) {
			w.setBlockState(pos, s, flags);
		}
	}

	/**
	 * 1.20's MultifaceSpreader.spreadAll for sculk veins: from a vein's faces
	 * (or from any other block, as if it had all of them) to the same block
	 * ({@code samePositionOnly}), the block beside it, or around the corner.
	 */
	int spreadAll(World w, BlockPos pos, IBlockState state, boolean samePositionOnly) {
		boolean other = kind(state) != VEIN;
		int m = other ? 0 : BlockGlowLichen.mask(state);
		int count = 0;

		for (EnumFacing s : EnumFacing.values()) {
			if (!other && (m & (1 << s.getIndex())) == 0) {
				continue;
			}

			for (EnumFacing f : EnumFacing.values()) {
				if (f.getAxis() == s.getAxis() || !other && (m & (1 << f.getIndex())) != 0) {
					continue;
				}

				BlockPos[] spots = samePositionOnly ? new BlockPos[] { pos }
						: new BlockPos[] { pos, pos.offset(f), pos.offset(f).offset(s) };
				EnumFacing[] faces = samePositionOnly ? new EnumFacing[] { f }
						: new EnumFacing[] { f, s, f.getOpposite() };

				for (int i = 0; i < spots.length; i++) {
					if (this.canSpreadInto(w, pos, spots[i], faces[i])) {
						IBlockState there = w.getBlockState(spots[i]);
						this.set(w, spots[i], BlockSculk.Vein.VEINS[0].addFaceTo(there, faces[i]), 2);
						++count;
						break;
					}
				}
			}
		}

		return count;
	}

	private boolean canSpreadInto(World w, BlockPos from, BlockPos spot, EnumFacing face) {
		if (this.worldGen && !this.inBounds(spot)) {
			return false;
		}

		BlockPos onto = spot.offset(face);
		Block ob = w.getBlockState(onto).getBlock();

		if (ob == AeroBlocks11c.SCULK || ob == AeroBlocks11c.SCULK_CATALYST || ob == Blocks.PISTON_EXTENSION) {
			return false;
		}

		if (Math.abs(from.getX() - spot.getX()) + Math.abs(from.getY() - spot.getY()) + Math.abs(from.getZ() - spot.getZ()) == 2) {
			BlockPos p = from.offset(face.getOpposite());

			if (sturdy(w, p, face)) {
				return false;
			}
		}

		IBlockState s = w.getBlockState(spot);
		Material m = s.getMaterial();

		if (m == Material.LAVA || m == Material.FIRE) {
			return false;
		}

		if (m.isLiquid() && !AeroWaterlogging.isWaterSource(s)) {
			return false;
		}

		boolean vein = kind(s) == VEIN;
		boolean replaceable = m == Material.AIR || vein || AeroWaterlogging.isWaterSource(s)
				|| !m.isLiquid() && s.getBlock().isReplaceable(w, spot) && !(s.getBlock() instanceof BlockGlowLichen);

		if (!replaceable || vein && BlockGlowLichen.hasFace(s, face)) {
			return false;
		}

		return BlockGlowLichen.canAttach(w, spot, face);
	}

	// ---------------------------------------------------------------- using charges

	private int attemptUseCharge(Cursor c, int k, World w, BlockPos catalyst, EaglercraftRandom rand, boolean convert) {
		if (k == SCULK) {
			return this.sculkUseCharge(c, w, catalyst, rand);
		} else if (k == VEIN) {
			if (convert && this.attemptPlaceSculk(w, c.pos, rand)) {
				return c.charge - 1;
			}

			return rand.nextInt(this.chargeDecayRate) == 0 ? MathHelper.floor(c.charge * 0.5F) : c.charge;
		}

		return c.decayDelay > 0 ? c.charge : 0;
	}

	private int sculkUseCharge(Cursor c, World w, BlockPos catalyst, EaglercraftRandom rand) {
		int i = c.charge;

		if (i == 0 || rand.nextInt(this.chargeDecayRate) != 0) {
			return i;
		}

		BlockPos pos = c.pos;
		boolean near = pos.distanceSq(catalyst) < (double) (this.noGrowthRadius * this.noGrowthRadius);

		if (!near && this.canPlaceGrowth(w, pos)) {
			int cost = this.growthSpawnCost;

			if (rand.nextInt(cost) < i) {
				BlockPos above = pos.up();
				IBlockState growth = rand.nextInt(11) == 0
						? AeroBlocks11c.SCULK_SHRIEKER.getDefaultState().withProperty(BlockSculkShrieker.CAN_SUMMON,
								Boolean.valueOf(this.worldGen))
						: AeroBlocks11c.SCULK_SENSOR.getDefaultState();
				this.set(w, above, growth, 3);

				if (!this.worldGen) {
					w.playSound(null, pos, growth.getBlock().getSoundType().getPlaceSound(), SoundCategory.BLOCKS, 1.0F,
							1.0F);
				}
			}

			return Math.max(0, i - cost);
		}

		if (rand.nextInt(this.additionalDecayRate) != 0) {
			return i;
		}

		return i - (near ? 1 : this.decayPenalty(pos, catalyst, i));
	}

	private int decayPenalty(BlockPos pos, BlockPos root, int charge) {
		int r = this.noGrowthRadius;
		float f = (float) Math.sqrt(pos.distanceSq(root)) - r;
		f = f * f;
		int j = (24 - r) * (24 - r);
		float f1 = Math.min(1.0F, f / (float) j);
		return Math.max(1, (int) (charge * f1 * 0.5F));
	}

	private boolean canPlaceGrowth(World w, BlockPos pos) {
		BlockPos above = pos.up();

		if (this.worldGen && !this.inBounds(above)) {
			return false;
		}

		IBlockState a = w.getBlockState(above);

		if (a.getMaterial() != Material.AIR && !(a.getBlock() == Blocks.WATER && AeroWaterlogging.isWaterSource(a))) {
			return false;
		}

		int n = 0;

		for (int x = -4; x <= 4; x++) {
			for (int y = 0; y <= 2; y++) {
				for (int z = -4; z <= 4; z++) {
					Block b = w.getBlockState(pos.add(x, y, z)).getBlock();

					if (b == AeroBlocks11c.SCULK_SENSOR || b == AeroBlocks11c.SCULK_SHRIEKER) {
						if (++n > 2) {
							return false;
						}
					}
				}
			}
		}

		return true;
	}

	/** A vein turns a block it's on into sculk (and the new sculk grows veins around it). */
	private boolean attemptPlaceSculk(World w, BlockPos pos, EaglercraftRandom rand) {
		IBlockState bs = w.getBlockState(pos);
		int m = BlockGlowLichen.mask(bs);
		EnumFacing[] dirs = EnumFacing.values().clone();

		for (int i = dirs.length - 1; i > 0; i--) {
			int j = rand.nextInt(i + 1);
			EnumFacing t = dirs[i];
			dirs[i] = dirs[j];
			dirs[j] = t;
		}

		for (EnumFacing d : dirs) {
			if ((m & (1 << d.getIndex())) == 0) {
				continue;
			}

			BlockPos p = pos.offset(d);

			if (this.worldGen && !this.inBounds(p)) {
				continue;
			}

			IBlockState s = w.getBlockState(p);

			if (this.replaceable(s)) {
				IBlockState sculk = AeroBlocks11c.SCULK.getDefaultState();
				this.set(w, p, sculk, 3);

				if (!this.worldGen) {
					w.playSound(null, p, AeroSounds.SCULK_SPREAD, SoundCategory.BLOCKS, 1.0F, 1.0F);
				}

				this.spreadAll(w, p, sculk, false);
				EnumFacing opp = d.getOpposite();

				for (EnumFacing d2 : EnumFacing.values()) {
					if (d2 != opp) {
						BlockPos p2 = p.offset(d2);
						IBlockState s2 = w.getBlockState(p2);

						if (kind(s2) == VEIN) {
							this.onDischarged(w, s2, p2, VEIN);
						}
					}
				}

				return true;
			}
		}

		return false;
	}

	/** A vein loses the faces that are now on sculk (and goes when none are left). */
	private void onDischarged(World w, IBlockState state, BlockPos pos, int k) {
		if (k != VEIN || kind(w.getBlockState(pos)) != VEIN) {
			return;
		}

		state = w.getBlockState(pos);
		int m = BlockGlowLichen.mask(state), kept = m;

		for (EnumFacing d : EnumFacing.values()) {
			if ((m & (1 << d.getIndex())) != 0 && w.getBlockState(pos.offset(d)).getBlock() == AeroBlocks11c.SCULK) {
				kept &= ~(1 << d.getIndex());
			}
		}

		if (kept == m) {
			return;
		}

		IBlockState next = BlockSculk.Vein.VEINS[0].withMaskOf(state, kept);

		if (next == null) {
			next = AeroWaterlogging.isWaterlogged(state) ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState();
		}

		this.set(w, pos, next, 3);
	}

	// ---------------------------------------------------------------- saving

	public NBTTagList save() {
		NBTTagList l = new NBTTagList();

		for (Cursor c : this.cursors) {
			NBTTagCompound t = new NBTTagCompound();
			t.setIntArray("pos", new int[] { c.pos.getX(), c.pos.getY(), c.pos.getZ() });
			t.setInteger("charge", c.charge);
			t.setInteger("decay_delay", c.decayDelay);
			t.setInteger("update_delay", c.updateDelay);
			t.setInteger("facings", c.facings);
			l.appendTag(t);
		}

		return l;
	}

	public void load(NBTTagList l) {
		this.cursors.clear();

		for (int i = 0; i < l.tagCount() && i < 32; i++) {
			NBTTagCompound t = l.getCompoundTagAt(i);
			int[] p = t.getIntArray("pos");

			if (p.length == 3) {
				Cursor c = new Cursor(new BlockPos(p[0], p[1], p[2]), t.getInteger("charge"));
				c.decayDelay = t.getInteger("decay_delay");
				c.updateDelay = t.getInteger("update_delay");
				c.facings = t.hasKey("facings") ? t.getInteger("facings") : -1;
				this.cursors.add(c);
			}
		}
	}
}
