package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client: a slab with no variants (Poplar, Cherry, Bamboo, Bamboo Mosaic).
 * Built like vanilla's purpur slab (one "default" variant) so it works with
 * {@link net.minecraft.item.ItemSlab}. The double slab is a separate block.
 */
public abstract class BlockAeroSlab extends BlockSlab {
	public static final PropertyEnum<BlockAeroSlab.Variant> VARIANT = PropertyEnum
			.<BlockAeroSlab.Variant>create("variant", BlockAeroSlab.Variant.class);

	/** The half slab this drops (a double slab drops two). Set during registration. */
	private BlockSlab halfSlab = this;

	public BlockAeroSlab(Material material, MapColor color) {
		super(material, color);
		IBlockState iblockstate = this.blockState.getBaseState();

		if (!this.isDouble()) {
			iblockstate = iblockstate.withProperty(HALF, BlockSlab.EnumBlockHalf.BOTTOM);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		this.setDefaultState(iblockstate.withProperty(VARIANT, BlockAeroSlab.Variant.DEFAULT));
	}

	public BlockAeroSlab setHalfSlab(BlockSlab half) {
		this.halfSlab = half;
		return this;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this.halfSlab);
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this.halfSlab);
	}

	public IBlockState getStateFromMeta(int meta) {
		IBlockState iblockstate = this.getDefaultState().withProperty(VARIANT, BlockAeroSlab.Variant.DEFAULT);

		if (!this.isDouble()) {
			iblockstate = iblockstate.withProperty(HALF,
					(meta & 8) == 0 ? BlockSlab.EnumBlockHalf.BOTTOM : BlockSlab.EnumBlockHalf.TOP);
		}

		return iblockstate;
	}

	public int getMetaFromState(IBlockState state) {
		return !this.isDouble() && state.getValue(HALF) == BlockSlab.EnumBlockHalf.TOP ? 8 : 0;
	}

	protected BlockStateContainer createBlockState() {
		return this.isDouble() ? new BlockStateContainer(this, new IProperty[] { VARIANT })
				: new BlockStateContainer(this, new IProperty[] { HALF, VARIANT });
	}

	public String getUnlocalizedName(int meta) {
		return super.getUnlocalizedName();
	}

	public IProperty<?> getVariantProperty() {
		return VARIANT;
	}

	public Comparable<?> getTypeForItem(ItemStack stack) {
		return BlockAeroSlab.Variant.DEFAULT;
	}

	public static class Double extends BlockAeroSlab {
		public Double(Material material, MapColor color) {
			super(material, color);
		}

		public boolean isDouble() {
			return true;
		}
	}

	public static class Half extends BlockAeroSlab {
		public Half(Material material, MapColor color) {
			super(material, color);
		}

		public boolean isDouble() {
			return false;
		}
	}

	public static enum Variant implements IStringSerializable {
		DEFAULT;

		public String getName() {
			return "default";
		}
	}
}
