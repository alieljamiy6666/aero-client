package net.minecraft.block;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a 1.20 wall (the deepslate walls). Each side
 * is none, low or tall: a side is tall when the block above covers it (another
 * wall, a full block, a bottom slab...), and the post rises only where 1.20
 * raises it (corners, ends, crossings, or something like a torch or a sign on
 * top). It connects to walls, panes and solid blocks the way 1.20 does, and
 * 1.12's cobblestone walls connect to it.
 */
public class BlockAeroWall extends Block {
	public static final PropertyBool UP = PropertyBool.create("up");
	public static final PropertyEnum<Side> NORTH = PropertyEnum.<Side>create("north", Side.class);
	public static final PropertyEnum<Side> EAST = PropertyEnum.<Side>create("east", Side.class);
	public static final PropertyEnum<Side> SOUTH = PropertyEnum.<Side>create("south", Side.class);
	public static final PropertyEnum<Side> WEST = PropertyEnum.<Side>create("west", Side.class);

	/** 1.20's WallSide. */
	public static enum Side implements IStringSerializable {
		NONE("none"), LOW("low"), TALL("tall");

		private final String name;

		private Side(String name) {
			this.name = name;
		}

		public String getName() {
			return this.name;
		}

		public String toString() {
			return this.name;
		}
	}

	/** 1.20's test shapes: what the block above has to cover for a tall side or a raised post. */
	private static final AxisAlignedBB TEST_POST = box(7, 7, 9, 9);
	private static final AxisAlignedBB TEST_NORTH = box(7, 0, 9, 9);
	private static final AxisAlignedBB TEST_SOUTH = box(7, 7, 9, 16);
	private static final AxisAlignedBB TEST_WEST = box(0, 7, 9, 9);
	private static final AxisAlignedBB TEST_EAST = box(7, 7, 16, 9);

	private static AxisAlignedBB box(double x1, double z1, double x2, double z2) {
		return new AxisAlignedBB(x1 / 16.0D, 0.0D, z1 / 16.0D, x2 / 16.0D, 1.0D, z2 / 16.0D);
	}

	public BlockAeroWall(Block modelBlock) {
		super(modelBlock.blockMaterial, MapColor.GRAY);
		this.setDefaultState(this.blockState.getBaseState().withProperty(UP, Boolean.valueOf(true))
				.withProperty(NORTH, Side.NONE).withProperty(EAST, Side.NONE).withProperty(SOUTH, Side.NONE)
				.withProperty(WEST, Side.NONE));
		this.setHardness(modelBlock.blockHardness);
		this.setResistance(modelBlock.blockResistance / 3.0F);
		this.setSoundType(modelBlock.blockSoundType);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
		return false;
	}

	public boolean shouldSideBeRendered(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos,
			EnumFacing side) {
		return side == EnumFacing.DOWN ? super.shouldSideBeRendered(blockState, blockAccess, pos, side) : true;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return face != EnumFacing.UP && face != EnumFacing.DOWN ? BlockFaceShape.MIDDLE_POLE_THICK
				: BlockFaceShape.CENTER_BIG;
	}

	// ---------------------------------------------------------------- shape

	/** The outline: the post (8 wide) and each side (6 wide), 14 high when low, 16 when tall. */
	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		state = this.getActualState(state, source, pos);
		return outline(state, 1.0D);
	}

	static AxisAlignedBB outline(IBlockState state, double tallHeight) {
		Side n = (Side) state.getValue(NORTH), e = (Side) state.getValue(EAST), s = (Side) state.getValue(SOUTH),
				w = (Side) state.getValue(WEST);
		boolean up = ((Boolean) state.getValue(UP)).booleanValue();
		double inset = up ? 0.25D : 0.3125D;
		double minX = w != Side.NONE ? 0.0D : inset, maxX = e != Side.NONE ? 1.0D : 1.0D - inset;
		double minZ = n != Side.NONE ? 0.0D : inset, maxZ = s != Side.NONE ? 1.0D : 1.0D - inset;

		if (!up) {
			// a straight wall without a post is only as wide as its sides
			if (n != Side.NONE && s != Side.NONE && e == Side.NONE && w == Side.NONE) {
				minX = 0.3125D;
				maxX = 0.6875D;
			} else if (e != Side.NONE && w != Side.NONE && n == Side.NONE && s == Side.NONE) {
				minZ = 0.3125D;
				maxZ = 0.6875D;
			}
		}

		boolean tall = up || n == Side.TALL || e == Side.TALL || s == Side.TALL || w == Side.TALL;
		return new AxisAlignedBB(minX, 0.0D, minZ, maxX, tall ? tallHeight : 0.875D, maxZ);
	}

	/** Mobs can't jump over it: 1.5 blocks high, like every wall. */
	public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos, AxisAlignedBB entityBox,
			List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn, boolean p_185477_7_) {
		if (!p_185477_7_) {
			state = this.getActualState(state, worldIn, pos);
		}

		AxisAlignedBB b = outline(state, 1.5D);
		addCollisionBoxToList(pos, entityBox, collidingBoxes, new AxisAlignedBB(b.minX, 0.0D, b.minZ, b.maxX, 1.5D, b.maxZ));
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
		AxisAlignedBB b = outline(this.getActualState(blockState, worldIn, pos), 1.5D);
		return new AxisAlignedBB(b.minX, 0.0D, b.minZ, b.maxX, 1.5D, b.maxZ);
	}

	// ---------------------------------------------------------------- connections

	/** 1.20's WallBlock.connectsTo. */
	private static boolean connectsTo(IBlockAccess world, BlockPos pos, EnumFacing towardsUs) {
		IBlockState s = world.getBlockState(pos);
		Block b = s.getBlock();
		BlockFaceShape shape = s.func_193401_d(world, pos, towardsUs);

		if (shape == BlockFaceShape.MIDDLE_POLE_THICK || b instanceof BlockWall || b instanceof BlockAeroWall
				|| b instanceof BlockPane) {
			return true;
		}

		if (b instanceof BlockFenceGate) {
			return ((EnumFacing) s.getValue(BlockFenceGate.FACING)).getAxis() == towardsUs.rotateY().getAxis();
		}

		return !isExceptBlockForAttaching(b) && shape == BlockFaceShape.SOLID;
	}

	private static boolean isExceptBlockForAttaching(Block b) {
		return BlockWall.func_194143_e(b) || b == Blocks.BARRIER || b == Blocks.MELON_BLOCK || b == Blocks.PUMPKIN
				|| b == Blocks.LIT_PUMPKIN;
	}

	/** Whether the block above covers this area of its bottom (1.20's isCovered on the face shape). */
	private static boolean covered(IBlockState above, IBlockAccess world, BlockPos abovePos, AxisAlignedBB test) {
		if (above.getMaterial() == net.minecraft.block.material.Material.AIR) {
			return false;
		}

		AxisAlignedBB b = above.getCollisionBoundingBox(world, abovePos);
		return b != null && b.minY <= 1.0E-6D && b.minX <= test.minX + 1.0E-6D && b.maxX >= test.maxX - 1.0E-6D
				&& b.minZ <= test.minZ + 1.0E-6D && b.maxZ >= test.maxZ - 1.0E-6D;
	}

	/** 1.20's WALL_POST_OVERRIDE tag: things on top that always raise the post. */
	private static boolean raisesPost(Block b) {
		return b instanceof BlockTorch || b instanceof BlockSign || b instanceof BlockHangingSignBase
				|| b instanceof BlockBanner || b instanceof BlockBasePressurePlate || b == Blocks.TRIPWIRE;
	}

	public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
		return shape(state, world, pos);
	}

	/** 1.20's wall shape for this wall or a 1.12 cobblestone wall (both use these properties). */
	static IBlockState shape(IBlockState state, IBlockAccess world, BlockPos pos) {
		BlockPos upPos = pos.up();
		IBlockState above = world.getBlockState(upPos);
		Side n = side(world, pos, EnumFacing.NORTH, above, upPos, TEST_NORTH);
		Side e = side(world, pos, EnumFacing.EAST, above, upPos, TEST_EAST);
		Side s = side(world, pos, EnumFacing.SOUTH, above, upPos, TEST_SOUTH);
		Side w = side(world, pos, EnumFacing.WEST, above, upPos, TEST_WEST);
		return state.withProperty(NORTH, n).withProperty(EAST, e).withProperty(SOUTH, s).withProperty(WEST, w)
				.withProperty(UP, Boolean.valueOf(shouldRaisePost(n, e, s, w, above, world, upPos)));
	}

	static boolean isWall(Block b) {
		return b instanceof BlockAeroWall || b instanceof BlockWall;
	}

	private static Side side(IBlockAccess world, BlockPos pos, EnumFacing dir, IBlockState above, BlockPos upPos,
			AxisAlignedBB test) {
		if (!connectsTo(world, pos.offset(dir), dir.getOpposite())) {
			return Side.NONE;
		}

		return covered(above, world, upPos, test) ? Side.TALL : Side.LOW;
	}

	/** 1.20's WallBlock.shouldRaisePost. */
	private static boolean shouldRaisePost(Side n, Side e, Side s, Side w, IBlockState above, IBlockAccess world,
			BlockPos upPos) {
		if (isWall(above.getBlock()) && ((Boolean) above.getActualState(world, upPos).getValue(UP)).booleanValue()) {
			return true;
		}

		boolean noN = n == Side.NONE, noS = s == Side.NONE, noE = e == Side.NONE, noW = w == Side.NONE;

		if (noN && noS && noE && noW || noN != noS || noE != noW) {
			return true;
		}

		if (n == Side.TALL && s == Side.TALL || e == Side.TALL && w == Side.TALL) {
			return false;
		}

		return raisesPost(above.getBlock()) || covered(above, world, upPos, TEST_POST);
	}

	// ---------------------------------------------------------------- state

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState();
	}

	public int getMetaFromState(IBlockState state) {
		return 0;
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state;
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { UP, NORTH, EAST, WEST, SOUTH });
	}
}
