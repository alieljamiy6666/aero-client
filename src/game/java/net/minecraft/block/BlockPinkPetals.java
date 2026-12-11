package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Pink Petals. A flat carpet of 1-4 petal clusters
 * (FLOWER_AMOUNT) facing one way. Right-click with more pink petals to add one
 * (up to 4). Breaking it drops one per cluster. Bone meal pops out an extra one.
 * The little stems use the grass color of the biome (see BlockColors).
 */
public class BlockPinkPetals extends BlockBush implements IGrowable {
	public static final PropertyInteger FLOWER_AMOUNT = PropertyInteger.create("flower_amount", 1, 4);
	protected static final AxisAlignedBB PETALS_AABB = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.1875D, 1.0D);

	public BlockPinkPetals() {
		super(Material.PLANTS, MapColor.PINK);
		this.setDefaultState(this.blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH)
				.withProperty(FLOWER_AMOUNT, Integer.valueOf(1)));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return PETALS_AABB;
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(BlockHorizontal.FACING,
				placer.getHorizontalFacing().getOpposite());
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		ItemStack held = playerIn.getHeldItem(hand);
		int amount = ((Integer) state.getValue(FLOWER_AMOUNT)).intValue();

		if (held.getItem() != Item.getItemFromBlock(this) || amount >= 4) {
			return false;
		}

		if (!worldIn.isRemote) {
			worldIn.setBlockState(pos, state.withProperty(FLOWER_AMOUNT, Integer.valueOf(amount + 1)), 3);

			if (!playerIn.capabilities.isCreativeMode) {
				held.func_190918_g(1);
			}
		}

		worldIn.playSound(playerIn, pos, SoundEvents.BLOCK_GRASS_PLACE, SoundCategory.BLOCKS, 1.0F, 1.0F);
		return true;
	}

	/** One item per flower in the block, like 1.20's loot table (1.12 has no state-aware drop count). */
	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		if (!worldIn.isRemote) {
			int n = ((Integer) state.getValue(FLOWER_AMOUNT)).intValue();

			for (int i = 0; i < n; ++i) {
				if (worldIn.rand.nextFloat() <= chance) {
					spawnAsEntity(worldIn, pos, new ItemStack(this));
				}
			}
		}
	}

	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		return true;
	}

	public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		spawnAsEntity(worldIn, pos, new ItemStack(this));
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(meta & 3))
				.withProperty(FLOWER_AMOUNT, Integer.valueOf(((meta >> 2) & 3) + 1));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(BlockHorizontal.FACING)).getHorizontalIndex()
				| (((Integer) state.getValue(FLOWER_AMOUNT)).intValue() - 1) << 2;
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(BlockHorizontal.FACING,
				rot.rotate((EnumFacing) state.getValue(BlockHorizontal.FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(BlockHorizontal.FACING)));
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { BlockHorizontal.FACING, FLOWER_AMOUNT });
	}
}
