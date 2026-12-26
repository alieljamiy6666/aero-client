package net.minecraft.block;

import com.google.common.collect.ImmutableSet;
import java.util.Collection;
import javax.annotation.Nullable;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;

/**
 * Aero Client (Minecraft 1.20): waterlogging. 1.12 has no blocks that hold
 * water; in 1.20 slabs, stairs, fences, walls, panes, signs, trapdoors,
 * ladders, chests, rails, lanterns, chains, campfires, candles, leaves, glow
 * lichen, dripleaves and more do. A waterlogged block here is drawn with water
 * in it, counts as a water source (entities swim in it, water around it doesn't
 * flow away, it spreads water to open space next to it), stops flowing water,
 * and leaves its water behind when it's broken. Placing one in water, or
 * emptying a water bucket on one, waterlogs it; an empty bucket takes the
 * water out again.
 *
 * <p>Most of these blocks keep the {@link #WATERLOGGED} property outside their
 * 4 bits of metadata (they have no room for it): its state id carries
 * {@link #WET_ID} instead, which chunk saves keep in the top bit of the "Add"
 * nibble and chunk packets keep in the palette. Dripleaves (batch 8) keep it
 * in their metadata or swap to a waterlogged twin block.
 */
public final class AeroWaterlogging {
	/** Like {@link PropertyBool} but with {@code false} first, so a block's base state is dry. */
	private static final class Prop extends PropertyBool {
		private final ImmutableSet<Boolean> values = ImmutableSet.of(Boolean.FALSE, Boolean.TRUE);

		Prop(String name) {
			super(name);
		}

		public Collection<Boolean> getAllowedValues() {
			return this.values;
		}
	}

	public static final PropertyBool WATERLOGGED = new Prop("waterlogged");

	/** State id bit of a waterlogged state whose metadata can't say so (block ids stay below 2048). */
	public static final int WET_ID = 1 << 15;

	/** {@link Block#aeroWetMode}: can't hold water. */
	public static final int NONE = 0;
	/** {@link Block#aeroWetMode}: a {@link Waterloggable}. */
	public static final int INTERFACE = 1;
	/** {@link Block#aeroWetMode}: has the {@link #WATERLOGGED} property. */
	public static final int PROPERTY = 2;

	private AeroWaterlogging() {
	}

	/** A block that can hold water. */
	public interface Waterloggable {
		boolean isWaterlogged(IBlockState state);

		/** {@code state} with or without water (it may be another block). */
		IBlockState withWaterlogged(IBlockState state, boolean wet);
	}

	/** A block that is always full of water (seagrass, kelp): buckets can't take it out. */
	public interface AlwaysWet {
	}

	/** Which way {@code block} holds water (see {@link #NONE}). */
	static int wetMode(Block block, BlockStateContainer container) {
		if (block instanceof Waterloggable) {
			return INTERFACE;
		}

		return container.getProperties().contains(WATERLOGGED) ? PROPERTY : NONE;
	}

	/** A block state container with {@code props} and {@link #WATERLOGGED}. */
	public static BlockStateContainer container(Block block, IProperty<?>... props) {
		IProperty<?>[] all = new IProperty<?>[props.length + 1];
		System.arraycopy(props, 0, all, 0, props.length);
		all[props.length] = WATERLOGGED;
		return new BlockStateContainer(block, all);
	}

	/**
	 * Whether {@code block} keeps {@link #WATERLOGGED} outside its metadata, so
	 * its waterlogged states need {@link #WET_ID}.
	 */
	public static boolean isVirtual(Block block) {
		if (block.aeroWetMode != PROPERTY) {
			return false;
		}

		IBlockState wet = block.getDefaultState().withProperty(WATERLOGGED, Boolean.TRUE);
		IBlockState back = block.getStateFromMeta(block.getMetaFromState(wet));
		return back.getBlock() != block || !back.getPropertyNames().contains(WATERLOGGED)
				|| !((Boolean) back.getValue(WATERLOGGED)).booleanValue();
	}

	public static boolean isWaterlogged(IBlockState state) {
		Block b = state.getBlock();

		switch (b.aeroWetMode) {
		case PROPERTY:
			return ((Boolean) state.getValue(WATERLOGGED)).booleanValue();
		case INTERFACE:
			return ((Waterloggable) b).isWaterlogged(state);
		default:
			return false;
		}
	}

	/** Whether a bucket of water can fill this block (or it's already full). */
	public static boolean canHoldWater(IBlockState state) {
		Block b = state.getBlock();
		return b.aeroWetMode != NONE && !(b instanceof AlwaysWet);
	}

	@Nullable
	public static IBlockState withWaterlogged(IBlockState state, boolean wet) {
		Block b = state.getBlock();

		switch (b.aeroWetMode) {
		case PROPERTY:
			IBlockState s = state.withProperty(WATERLOGGED, Boolean.valueOf(wet));

			// (1.20: water puts out a campfire or candles)
			if (wet && b instanceof BlockCampfire) {
				s = s.withProperty(BlockCampfire.LIT, Boolean.FALSE);
			} else if (wet && b instanceof BlockCandle) {
				s = s.withProperty(BlockCandle.LIT, Boolean.FALSE);
			}

			return s;
		case INTERFACE:
			return ((Waterloggable) b).withWaterlogged(state, wet);
		default:
			return null;
		}
	}

	/** {@code state} without water, if it has any (a block moved by a piston or falling, 1.20). */
	public static IBlockState dry(IBlockState state) {
		if (isWaterlogged(state) && !(state.getBlock() instanceof AlwaysWet)) {
			IBlockState d = withWaterlogged(state, false);
			return d == null ? state : d;
		}

		return state;
	}

	/**
	 * Whether {@code state} can be waterlogged by being placed where water is
	 * (so {@code World.setBlockState} does it, like 1.20 placement, growth and
	 * world generation).
	 */
	public static boolean waterlogsWhenPlaced(IBlockState state) {
		return canHoldWater(state) && !isWaterlogged(state);
	}

	/**
	 * After water filled {@code before}'s block: a campfire or candles that were
	 * lit go out with their hiss and smoke (1.20's placeLiquid).
	 */
	public static void onFilled(World world, BlockPos pos, IBlockState before) {
		Block b = before.getBlock();

		if (b instanceof BlockCampfire && ((Boolean) before.getValue(BlockCampfire.LIT)).booleanValue()) {
			world.playSound((EntityPlayer) null, pos, SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, SoundCategory.BLOCKS,
					1.0F, 1.0F);

			if (world.isRemote) {
				for (int i = 0; i < 20; ++i) {
					BlockCampfire.makeSmoke(world, pos, ((Boolean) before.getValue(BlockCampfire.SIGNAL_FIRE)).booleanValue(),
							true);
				}
			}
		} else if (b instanceof BlockCandle && ((Boolean) before.getValue(BlockCandle.LIT)).booleanValue()) {
			if (world.isRemote) {
				for (net.minecraft.util.math.Vec3d w : BlockCandle.WICKS[((Integer) before.getValue(BlockCandle.CANDLES))
						.intValue() - 1]) {
					world.spawnParticle(net.minecraft.util.EnumParticleTypes.SMOKE_NORMAL, (double) pos.getX() + w.xCoord,
							(double) pos.getY() + w.yCoord, (double) pos.getZ() + w.zCoord, 0.0D, 0.1D, 0.0D);
				}
			}

			world.playSound((EntityPlayer) null, pos, net.minecraft.init.AeroSounds.CANDLE_EXTINGUISH,
					SoundCategory.BLOCKS, 1.0F, 1.0F);
		}
	}

	/**
	 * Has water flow out of a waterlogged block after water's tick delay (1.20
	 * schedules a fluid tick; {@code WorldServer} runs it as {@link #flowOut}).
	 */
	public static void scheduleFlow(World world, BlockPos pos) {
		if (!world.isRemote) {
			world.scheduleUpdate(pos, Blocks.FLOWING_WATER, Blocks.FLOWING_WATER.tickRate(world));
		}
	}

	/** What liquid physics and the water renderer see: water for a waterlogged block. */
	public static IBlockState asFluid(IBlockState state) {
		return isWaterlogged(state) ? Blocks.WATER.getDefaultState() : state;
	}

	/** Whether there is a water source at {@code pos} (to place a waterloggable block in it, 1.20). */
	public static boolean isWaterSource(IBlockAccess world, BlockPos pos) {
		return isWaterSource(world.getBlockState(pos));
	}

	/** Whether {@code s} is a water source block or a waterlogged block. */
	public static boolean isWaterSource(IBlockState s) {
		if (s.getBlock() instanceof BlockLiquid) {
			return s.getMaterial() == Material.WATER && ((Integer) s.getValue(BlockLiquid.LEVEL)).intValue() == 0;
		}

		return isWaterlogged(s);
	}

	/** A view of the world where waterlogged blocks are water (for the water renderer). */
	public static IBlockAccess fluidView(IBlockAccess access) {
		return access instanceof View ? access : new View(access);
	}

	private static final class View implements IBlockAccess {
		private final IBlockAccess inner;

		View(IBlockAccess inner) {
			this.inner = inner;
		}

		public TileEntity getTileEntity(BlockPos pos) {
			return this.inner.getTileEntity(pos);
		}

		public int getCombinedLight(BlockPos pos, int lightValue) {
			return this.inner.getCombinedLight(pos, lightValue);
		}

		public IBlockState getBlockState(BlockPos pos) {
			return asFluid(this.inner.getBlockState(pos));
		}

		public boolean isAirBlock(BlockPos pos) {
			return this.inner.isAirBlock(pos);
		}

		public Biome getBiome(BlockPos pos) {
			return this.inner.getBiome(pos);
		}

		public int getStrongPower(BlockPos pos, EnumFacing direction) {
			return this.inner.getStrongPower(pos, direction);
		}

		public WorldType getWorldType() {
			return this.inner.getWorldType();
		}

		public int getLightFor(EnumSkyBlock lightType, BlockPos blockPos) {
			return this.inner.getLightFor(lightType, blockPos);
		}
	}

	/**
	 * A waterlogged block is a water source: water flows out of it into open
	 * space below it, or else beside it (like a source of 1.12 water).
	 */
	public static void flowOut(World world, BlockPos pos) {
		if (world.isRemote || !isWaterlogged(world.getBlockState(pos))) {
			return;
		}

		BlockPos down = pos.down();

		if (canFlowInto(world, down)) {
			flowInto(world, down, 8);
			return;
		}

		for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
			BlockPos p = pos.offset(f);

			if (canFlowInto(world, p)) {
				flowInto(world, p, 1);
			}
		}
	}

	private static boolean canFlowInto(World world, BlockPos p) {
		if (p.getY() < 0) {
			return false;
		}

		IBlockState s = world.getBlockState(p);
		Material m = s.getMaterial();

		if (m == Material.AIR) {
			return true;
		}

		// (what flowing water can wash away in 1.12, like BlockDynamicLiquid)
		return !m.isLiquid() && !m.blocksMovement() && !(s.getBlock() instanceof Waterloggable)
				&& !canHoldWater(s) && !(s.getBlock() instanceof BlockDoor)
				&& !(s.getBlock() instanceof BlockSign) && s.getBlock() != Blocks.LADDER && s.getBlock() != Blocks.REEDS
				&& m != Material.PORTAL && m != Material.STRUCTURE_VOID;
	}

	private static void flowInto(World world, BlockPos p, int level) {
		IBlockState s = world.getBlockState(p);

		if (s.getMaterial() != Material.AIR) {
			s.getBlock().dropBlockAsItem(world, p, s, 0);
		}

		world.setBlockState(p, Blocks.FLOWING_WATER.getDefaultState().withProperty(BlockLiquid.LEVEL,
				Integer.valueOf(level)), 3);
	}
}
