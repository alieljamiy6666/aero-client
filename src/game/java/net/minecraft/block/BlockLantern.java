package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the lantern (bastions are lit by them).
 * Stands on a block or hangs from the one above (from a chain, a fence...),
 * light 15. Meta bit 0 = hanging.
 */
public class BlockLantern extends Block {
	public static final PropertyBool HANGING = PropertyBool.create("hanging");

	private static final AxisAlignedBB STANDING = new AxisAlignedBB(0.3125D, 0.0D, 0.3125D, 0.6875D, 0.5625D,
			0.6875D);
	private static final AxisAlignedBB HANGING_AABB = new AxisAlignedBB(0.3125D, 0.0625D, 0.3125D, 0.6875D, 0.625D,
			0.6875D);

	public BlockLantern(boolean soul) {
		super(Material.IRON, MapColor.IRON);
		this.setDefaultState(this.blockState.getBaseState().withProperty(HANGING, Boolean.valueOf(false)));
		this.setHardness(3.5F);
		this.setResistance(3.5F);
		this.setLightLevel(soul ? 10.0F / 15.0F : 1.0F);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return ((Boolean) state.getValue(HANGING)).booleanValue() ? HANGING_AABB : STANDING;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	/** 1.20: hanging needs something under the middle of the block above; standing needs it below. */
	private static boolean supported(IBlockAccess world, BlockPos pos, boolean hanging) {
		if (!hanging) {
			return BlockCandle.supportsCenter(world, pos.down());
		}

		BlockPos up = pos.up();
		IBlockState above = world.getBlockState(up);
		BlockFaceShape shape = above.func_193401_d(world, up, EnumFacing.DOWN);
		return shape != BlockFaceShape.UNDEFINED && shape != BlockFaceShape.BOWL || above.getBlock() instanceof BlockChain
				|| above.getBlock() instanceof BlockFence || above.getBlock() instanceof BlockWall
				|| above.getBlock() instanceof BlockAeroWall;
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos) && (supported(worldIn, pos, false) || supported(worldIn, pos, true));
	}

	/** 1.20's getStateForPlacement: hangs when placed on a ceiling (or when it can't stand). */
	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		boolean hanging = facing == EnumFacing.DOWN ? supported(worldIn, pos, true) : !supported(worldIn, pos, false);
		return this.getDefaultState().withProperty(HANGING, Boolean.valueOf(hanging));
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!supported(worldIn, pos, ((Boolean) state.getValue(HANGING)).booleanValue())) {
			this.dropBlockAsItem(worldIn, pos, state, 0);
			worldIn.setBlockToAir(pos);
		}
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this);
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(HANGING, Boolean.valueOf((meta & 1) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Boolean) state.getValue(HANGING)).booleanValue() ? 1 : 0;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { HANGING });
	}
}
