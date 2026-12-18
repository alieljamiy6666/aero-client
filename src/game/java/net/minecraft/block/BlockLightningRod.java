package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityLightningRod;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Lightning Rod. Lightning that would strike
 * within 128 blocks hits the highest-up rod instead (it must be the top block
 * of its column), so nothing nearby catches fire. A struck rod gives a
 * redstone pulse (strength 15, 8 ticks) and strips the rust off the copper it
 * stands on and some copper around. Unlike other copper, it doesn't weather
 * (1.20).
 *
 * It has an empty block entity only so it can be found quickly when lightning
 * strikes (1.20 uses a point-of-interest list for that).
 */
public class BlockLightningRod extends BlockDirectional implements ITileEntityProvider {
	public static final PropertyBool POWERED = PropertyBool.create("powered");
	public static final int RANGE = 128;
	private static final AxisAlignedBB Y_AABB = new AxisAlignedBB(0.375D, 0.0D, 0.375D, 0.625D, 1.0D, 0.625D);
	private static final AxisAlignedBB Z_AABB = new AxisAlignedBB(0.375D, 0.375D, 0.0D, 0.625D, 0.625D, 1.0D);
	private static final AxisAlignedBB X_AABB = new AxisAlignedBB(0.0D, 0.375D, 0.375D, 1.0D, 0.625D, 0.625D);

	public BlockLightningRod() {
		super(Material.IRON);
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.UP).withProperty(POWERED,
				Boolean.FALSE));
		this.setCreativeTab(CreativeTabs.REDSTONE);
	}

	public MapColor getMapColor(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return MapColor.ADOBE;
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityLightningRod();
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		switch (((EnumFacing) state.getValue(FACING)).getAxis()) {
		case X:
			return X_AABB;
		case Z:
			return Z_AABB;
		default:
			return Y_AABB;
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

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(FACING, facing);
	}

	// ---------------- lightning ----------------

	/**
	 * Where lightning striking near {@code pos} really goes: on top of the
	 * closest lightning rod within 128 blocks that is the highest block of its
	 * column, or null if there is none (1.20's findLightningRod).
	 */
	@Nullable
	public static BlockPos findRod(World world, BlockPos pos) {
		BlockPos best = null;
		double bestDist = (double) RANGE * RANGE;

		for (TileEntity te : world.loadedTileEntityList) {
			if (!(te instanceof TileEntityLightningRod) || te.isInvalid()) {
				continue;
			}

			BlockPos rod = te.getPos();
			double d = rod.distanceSq(pos.getX(), rod.getY(), pos.getZ());

			if (d < bestDist && world.getBlockState(rod).getBlock() instanceof BlockLightningRod
					&& world.getPrecipitationHeight(rod).getY() == rod.getY() + 1) {
				best = rod;
				bestDist = d;
			}
		}

		return best == null ? null : best.up();
	}

	/** A lightning bolt hit this rod (1.20's onLightningStrike). */
	public void onLightningStrike(World world, BlockPos pos, IBlockState state) {
		world.setBlockState(pos, state.withProperty(POWERED, Boolean.TRUE), 3);
		this.updateNeighbours(world, pos, state);
		world.scheduleUpdate(pos, this, 8);
		AeroCopper.clearOnLightning(world, pos);

		if (world instanceof net.minecraft.world.WorldServer) {
			EnumFacing.Axis axis = ((EnumFacing) state.getValue(FACING)).getAxis();
			((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.FIREWORKS_SPARK,
					pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 12,
					axis == EnumFacing.Axis.X ? 0.5D : 0.125D, axis == EnumFacing.Axis.Y ? 0.5D : 0.125D,
					axis == EnumFacing.Axis.Z ? 0.5D : 0.125D, 0.05D, new int[0]);
		}
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (((Boolean) state.getValue(POWERED)).booleanValue()) {
			worldIn.setBlockState(pos, state.withProperty(POWERED, Boolean.FALSE), 3);
			this.updateNeighbours(worldIn, pos, state);
		}
	}

	private void updateNeighbours(World world, BlockPos pos, IBlockState state) {
		world.notifyNeighborsOfStateChange(pos, this, false);
		world.notifyNeighborsOfStateChange(pos.offset(((EnumFacing) state.getValue(FACING)).getOpposite()), this,
				false);
	}

	public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
		if (((Boolean) state.getValue(POWERED)).booleanValue()) {
			this.updateNeighbours(worldIn, pos, state);
		}

		super.breakBlock(worldIn, pos, state);
		worldIn.removeTileEntity(pos);
	}

	public boolean canProvidePower(IBlockState state) {
		return true;
	}

	public int getWeakPower(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos, EnumFacing side) {
		return ((Boolean) blockState.getValue(POWERED)).booleanValue() ? 15 : 0;
	}

	public int getStrongPower(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos, EnumFacing side) {
		return ((Boolean) blockState.getValue(POWERED)).booleanValue() && blockState.getValue(FACING) == side ? 15
				: 0;
	}

	/** Sparks along the rod in a thunderstorm when it's the top block (1.20's animateTick). */
	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (worldIn.isThundering() && (long) rand.nextInt(200) <= worldIn.getTotalWorldTime() % 200L
				&& worldIn.getPrecipitationHeight(pos).getY() == pos.getY() + 1) {
			EnumFacing.Axis axis = ((EnumFacing) stateIn.getValue(FACING)).getAxis();
			double x = pos.getX() + 0.5D + (axis == EnumFacing.Axis.X ? rand.nextDouble() - 0.5D : 0.0D);
			double y = pos.getY() + 0.5D + (axis == EnumFacing.Axis.Y ? rand.nextDouble() - 0.5D : 0.0D);
			double z = pos.getZ() + 0.5D + (axis == EnumFacing.Axis.Z ? rand.nextDouble() - 0.5D : 0.0D);
			worldIn.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, x, y, z, 0.0D, 0.0D, 0.0D, new int[0]);
		}
	}

	public EnumPushReaction getMobilityFlag(IBlockState state) {
		return EnumPushReaction.NORMAL;
	}

	// ---------------- state ----------------

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getFront(meta & 7)).withProperty(POWERED,
				Boolean.valueOf((meta & 8) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(FACING)).getIndex()
				| (((Boolean) state.getValue(POWERED)).booleanValue() ? 8 : 0);
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate((EnumFacing) state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(FACING)));
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACING, POWERED });
	}
}
