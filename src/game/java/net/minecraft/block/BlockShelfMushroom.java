package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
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
 * Aero Client (26.3 backport): Shelf Mushroom. A bracket fungus that grows on
 * the side of any log, in two stages (AGE 0 small, AGE 1 large; it grows by
 * itself over time or with bone meal). FACING is the direction it sticks out;
 * the log it hangs on is behind it. Landing on it bounces entities back up
 * (sneak to stand on it normally), and it never causes fall damage.
 */
public class BlockShelfMushroom extends BlockHorizontal implements IGrowable {
	public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 1);

	/** Hitboxes of Mojang's 26.3 models, for a mushroom sticking out to the north (in 1/16ths). */
	private static final AxisAlignedBB[] NORTH_BY_AGE = { box(3, 8, 9, 13, 11, 16), box(1, 6, 6, 15, 11, 16) };

	private static AxisAlignedBB box(double x1, double y1, double z1, double x2, double y2, double z2) {
		return new AxisAlignedBB(x1 / 16.0D, y1 / 16.0D, z1 / 16.0D, x2 / 16.0D, y2 / 16.0D, z2 / 16.0D);
	}

	/** Turns a north-facing box to face the given way (around the block's center). */
	private static AxisAlignedBB turn(AxisAlignedBB b, EnumFacing f) {
		switch (f) {
		case SOUTH:
			return new AxisAlignedBB(1 - b.maxX, b.minY, 1 - b.maxZ, 1 - b.minX, b.maxY, 1 - b.minZ);
		case EAST:
			return new AxisAlignedBB(1 - b.maxZ, b.minY, b.minX, 1 - b.minZ, b.maxY, b.maxX);
		case WEST:
			return new AxisAlignedBB(b.minZ, b.minY, 1 - b.maxX, b.maxZ, b.maxY, 1 - b.minX);
		default:
			return b;
		}
	}

	/** Upward speed given when an entity lands on the mushroom. */
	private static final double BOUNCE = 0.62D;

	public BlockShelfMushroom() {
		super(Material.WOOD, MapColor.ADOBE);
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
				.withProperty(AGE, Integer.valueOf(0)));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setTickRandomly(true);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return turn(NORTH_BY_AGE[((Integer) state.getValue(AGE)).intValue()], (EnumFacing) state.getValue(FACING));
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (!worldIn.isRemote && ((Integer) state.getValue(AGE)).intValue() == 0 && rand.nextInt(12) == 0
				&& canHangAt(worldIn, pos, (EnumFacing) state.getValue(FACING))) {
			worldIn.setBlockState(pos, state.withProperty(AGE, Integer.valueOf(1)), 2);
		}
	}

	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		return ((Integer) state.getValue(AGE)).intValue() == 0;
	}

	public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		worldIn.setBlockState(pos, state.withProperty(AGE, Integer.valueOf(1)), 2);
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
		return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
				.withProperty(AGE, Integer.valueOf((meta >> 2) & 1));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex()
				| ((Integer) state.getValue(AGE)).intValue() << 2;
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate((EnumFacing) state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(FACING)));
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACING, AGE });
	}
}
