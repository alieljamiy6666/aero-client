package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Chain. A thin iron chain along one axis
 * (placed along the face you click, like logs), mined with a pickaxe. Hanging
 * signs hang from its bottom end.
 */
public class BlockChain extends BlockRotatedPillar {
	private static final AxisAlignedBB Y_AABB = new AxisAlignedBB(0.40625D, 0.0D, 0.40625D, 0.59375D, 1.0D, 0.59375D);
	private static final AxisAlignedBB Z_AABB = new AxisAlignedBB(0.40625D, 0.40625D, 0.0D, 0.59375D, 0.59375D, 1.0D);
	private static final AxisAlignedBB X_AABB = new AxisAlignedBB(0.0D, 0.40625D, 0.40625D, 1.0D, 0.59375D, 0.59375D);

	public BlockChain() {
		super(Material.IRON, MapColor.AIR);
		this.setDefaultState(this.blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		switch ((EnumFacing.Axis) state.getValue(AXIS)) {
		case X:
			return X_AABB;
		case Z:
			return Z_AABB;
		default:
			return Y_AABB;
		}
	}

	public IBlockState getStateFromMeta(int meta) {
		EnumFacing.Axis axis = EnumFacing.Axis.Y;
		int i = meta & 3;

		if (i == 1) {
			axis = EnumFacing.Axis.X;
		} else if (i == 2) {
			axis = EnumFacing.Axis.Z;
		}

		return this.getDefaultState().withProperty(AXIS, axis);
	}

	public int getMetaFromState(IBlockState state) {
		EnumFacing.Axis axis = (EnumFacing.Axis) state.getValue(AXIS);
		return axis == EnumFacing.Axis.X ? 1 : (axis == EnumFacing.Axis.Z ? 2 : 0);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { AXIS });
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
		return face.getAxis() == state.getValue(AXIS) ? BlockFaceShape.CENTER_SMALL : BlockFaceShape.UNDEFINED;
	}
}
