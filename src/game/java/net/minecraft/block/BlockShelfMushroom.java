package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (26.3 backport): Shelf Mushroom. A thin bracket fungus that
 * grows on the side of any log. FACING is the direction it sticks out; the log
 * it hangs on is behind it. Landing on it bounces entities back up (sneak to
 * stand on it normally), and it never causes fall damage.
 */
public class BlockShelfMushroom extends BlockHorizontal {
	private static final double LOW = 7.0D / 16.0D;
	private static final double HIGH = 10.0D / 16.0D;
	private static final double DEPTH = 7.0D / 16.0D;
	private static final double S = 1.0D / 16.0D;
	protected static final AxisAlignedBB SOUTH_AABB = new AxisAlignedBB(S, LOW, 0.0D, 1.0D - S, HIGH, DEPTH);
	protected static final AxisAlignedBB NORTH_AABB = new AxisAlignedBB(S, LOW, 1.0D - DEPTH, 1.0D - S, HIGH,
			1.0D);
	protected static final AxisAlignedBB EAST_AABB = new AxisAlignedBB(0.0D, LOW, S, DEPTH, HIGH, 1.0D - S);
	protected static final AxisAlignedBB WEST_AABB = new AxisAlignedBB(1.0D - DEPTH, LOW, S, 1.0D, HIGH, 1.0D - S);

	/** Upward speed given when an entity lands on the mushroom. */
	private static final double BOUNCE = 0.62D;

	public BlockShelfMushroom() {
		super(Material.WOOD, MapColor.ADOBE);
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		switch ((EnumFacing) state.getValue(FACING)) {
		case SOUTH:
			return SOUTH_AABB;
		case EAST:
			return EAST_AABB;
		case WEST:
			return WEST_AABB;
		default:
			return NORTH_AABB;
		}
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	private static boolean isLog(IBlockAccess worldIn, BlockPos pos) {
		return worldIn.getBlockState(pos).getBlock() instanceof BlockLog;
	}

	/** true if a log is directly behind a mushroom facing {@code facing} at {@code pos}. */
	public static boolean canHangAt(IBlockAccess worldIn, BlockPos pos, EnumFacing facing) {
		return facing.getAxis().isHorizontal() && isLog(worldIn, pos.offset(facing.getOpposite()));
	}

	public boolean canPlaceBlockOnSide(World worldIn, BlockPos pos, EnumFacing side) {
		return super.canPlaceBlockAt(worldIn, pos) && canHangAt(worldIn, pos, side);
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		if (!super.canPlaceBlockAt(worldIn, pos)) {
			return false;
		}
		for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
			if (canHangAt(worldIn, pos, f)) {
				return true;
			}
		}
		return false;
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		if (canHangAt(worldIn, pos, facing)) {
			return this.getDefaultState().withProperty(FACING, facing);
		}
		for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
			if (canHangAt(worldIn, pos, f)) {
				return this.getDefaultState().withProperty(FACING, f);
			}
		}
		return this.getDefaultState();
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!canHangAt(worldIn, pos, (EnumFacing) state.getValue(FACING))) {
			this.dropBlockAsItem(worldIn, pos, state, 0);
			worldIn.setBlockToAir(pos);
		}
	}

	public void onFallenUpon(World worldIn, BlockPos pos, Entity entityIn, float fallDistance) {
		if (entityIn.isSneaking()) {
			super.onFallenUpon(worldIn, pos, entityIn, fallDistance);
		} else {
			entityIn.fall(fallDistance, 0.0F);
		}
	}

	public void onLanded(World worldIn, Entity entityIn) {
		if (entityIn.isSneaking()) {
			super.onLanded(worldIn, entityIn);
		} else if (entityIn.motionY < 0.0D) {
			entityIn.motionY = Math.max(-entityIn.motionY * 0.8D, BOUNCE);
			if (!(entityIn instanceof EntityLivingBase)) {
				entityIn.motionY *= 0.8D;
			}
		}
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex();
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate((EnumFacing) state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(FACING)));
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACING });
	}
}
