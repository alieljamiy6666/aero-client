package net.minecraft.block;

import javax.annotation.Nullable;

import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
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
 * water; 1.20's dripleaves do. A waterlogged block here is drawn with water in
 * it, counts as a water source (entities swim in it, water around it doesn't
 * flow away, it spreads water to open space next to it), stops flowing water,
 * and leaves its water behind when it's broken. Placing one in water, or
 * emptying a water bucket on one, waterlogs it; an empty bucket takes the
 * water out again.
 */
public final class AeroWaterlogging {
	public static final PropertyBool WATERLOGGED = PropertyBool.create("waterlogged");

	private AeroWaterlogging() {
	}

	/** A block that can hold water. */
	public interface Waterloggable {
		boolean isWaterlogged(IBlockState state);

		/** {@code state} with or without water (it may be another block). */
		IBlockState withWaterlogged(IBlockState state, boolean wet);
	}

	public static boolean isWaterlogged(IBlockState state) {
		Block b = state.getBlock();
		return b instanceof Waterloggable && ((Waterloggable) b).isWaterlogged(state);
	}

	public static boolean canHoldWater(IBlockState state) {
		return state.getBlock() instanceof Waterloggable;
	}

	@Nullable
	public static IBlockState withWaterlogged(IBlockState state, boolean wet) {
		return state.getBlock() instanceof Waterloggable ? ((Waterloggable) state.getBlock()).withWaterlogged(state, wet)
				: null;
	}

	/** What liquid physics and the water renderer see: water for a waterlogged block. */
	public static IBlockState asFluid(IBlockState state) {
		return isWaterlogged(state) ? Blocks.WATER.getDefaultState() : state;
	}

	/** Whether there is a water source at {@code pos} (to place a waterloggable block in it, 1.20). */
	public static boolean isWaterSource(IBlockAccess world, BlockPos pos) {
		IBlockState s = world.getBlockState(pos);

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
				&& !(s.getBlock() instanceof BlockGlowLichen) && !(s.getBlock() instanceof BlockDoor)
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
