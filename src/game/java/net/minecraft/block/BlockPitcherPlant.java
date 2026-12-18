package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Pitcher Plant, a two-block-tall flower (what a
 * fully grown Pitcher Crop gives). Works like vanilla's tall flowers: needs
 * room for its top half, and breaking either half removes both.
 */
public class BlockPitcherPlant extends BlockBush {
	public static final PropertyEnum<BlockDoublePlant.EnumBlockHalf> HALF = PropertyEnum
			.<BlockDoublePlant.EnumBlockHalf>create("half", BlockDoublePlant.EnumBlockHalf.class);

	public BlockPitcherPlant() {
		super(net.minecraft.block.material.Material.VINE);
		this.setDefaultState(this.blockState.getBaseState().withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public static boolean isUpper(IBlockState state) {
		return state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER;
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos) && worldIn.isAirBlock(pos.up());
	}

	protected void checkAndDropBlock(World worldIn, BlockPos pos, IBlockState state) {
		if (!this.canBlockStay(worldIn, pos, state)) {
			boolean upper = isUpper(state);
			BlockPos top = upper ? pos : pos.up();
			BlockPos bottom = upper ? pos.down() : pos;

			if (worldIn.getBlockState(top).getBlock() == this) {
				worldIn.setBlockState(top, Blocks.AIR.getDefaultState(), 2);
			}

			if (worldIn.getBlockState(bottom).getBlock() == this) {
				worldIn.setBlockState(bottom, Blocks.AIR.getDefaultState(), 3);

				if (!upper) {
					this.dropBlockAsItem(worldIn, bottom, state, 0);
				}
			}
		}
	}

	public boolean canBlockStay(World worldIn, BlockPos pos, IBlockState state) {
		if (state.getBlock() != this) {
			return super.canBlockStay(worldIn, pos, state);
		} else if (isUpper(state)) {
			return worldIn.getBlockState(pos.down()).getBlock() == this;
		} else {
			IBlockState up = worldIn.getBlockState(pos.up());
			return up.getBlock() == this && super.canBlockStay(worldIn, pos, up);
		}
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return isUpper(state) ? Items.AIR : Item.getItemFromBlock(this);
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this);
	}

	public void onBlockPlacedBy(World worldIn, BlockPos pos, IBlockState state, EntityLivingBase placer,
			ItemStack stack) {
		worldIn.setBlockState(pos.up(), this.getDefaultState().withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER),
				2);
	}

	/** Places both halves (world generation, tests). */
	public void placeAt(World worldIn, BlockPos lowerPos, int flags) {
		worldIn.setBlockState(lowerPos, this.getDefaultState(), flags);
		worldIn.setBlockState(lowerPos.up(),
				this.getDefaultState().withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER), flags);
	}

	public void onBlockHarvested(World worldIn, BlockPos pos, IBlockState state, EntityPlayer player) {
		if (isUpper(state)) {
			if (worldIn.getBlockState(pos.down()).getBlock() == this) {
				if (player.capabilities.isCreativeMode) {
					worldIn.setBlockToAir(pos.down());
				} else {
					worldIn.destroyBlock(pos.down(), true);
				}
			}
		} else if (worldIn.getBlockState(pos.up()).getBlock() == this) {
			worldIn.setBlockState(pos.up(), Blocks.AIR.getDefaultState(), 2);
		}

		super.onBlockHarvested(worldIn, pos, state, player);
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(HALF,
				(meta & 8) != 0 ? BlockDoublePlant.EnumBlockHalf.UPPER : BlockDoublePlant.EnumBlockHalf.LOWER);
	}

	public int getMetaFromState(IBlockState state) {
		return isUpper(state) ? 8 : 0;
	}

	public Block.EnumOffsetType getOffsetType() {
		return Block.EnumOffsetType.XZ;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { HALF });
	}
}
