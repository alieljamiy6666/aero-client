package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityConduit;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the conduit (made of a heart of the sea and 8
 * nautilus shells). It gives light 15, holds water, and its block entity
 * ({@link TileEntityConduit}) does the rest; it is drawn by
 * {@link net.minecraft.client.renderer.tileentity.TileEntityConduitRenderer}.
 */
public class BlockConduit extends BlockContainer {
	private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.3125D, 0.3125D, 0.3125D, 0.6875D, 0.6875D, 0.6875D);

	public BlockConduit() {
		super(Material.GLASS, MapColor.DIAMOND);
		this.setHardness(3.0F);
		this.setResistance(5.0F);
		this.setLightLevel(1.0F);
		this.setSoundType(SoundType.GLASS);
		this.setCreativeTab(CreativeTabs.MISC);
	}

	protected BlockStateContainer createBlockState() {
		return AeroWaterlogging.container(this);
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState();
	}

	public int getMetaFromState(IBlockState state) {
		return 0;
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityConduit();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHAPE;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	/** (mobs don't walk into it) */
	public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
		return false;
	}
}
