package net.minecraft.block;

import com.google.common.base.Predicate;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (26.3 backport): Wool and Concrete slabs in all 16 colors.
 *
 * A 1.12 block only has 4 bits of metadata, and a slab needs 1 of them for
 * top/bottom, so each material uses two slab blocks (like vanilla's
 * stone_slab and stone_slab2): "low" holds colors 0-7 (white..gray) and
 * "high" holds colors 8-15 (light gray..black). That is 8 block IDs for all
 * 32 colored slabs plus their double versions.
 */
public abstract class BlockColoredSlab extends BlockSlab {
	public static final PropertyEnum<EnumDyeColor> COLOR_LOW = PropertyEnum.<EnumDyeColor>create("color",
			EnumDyeColor.class, new Predicate<EnumDyeColor>() {
				public boolean apply(EnumDyeColor c) {
					return c.getMetadata() < 8;
				}
			});
	public static final PropertyEnum<EnumDyeColor> COLOR_HIGH = PropertyEnum.<EnumDyeColor>create("color",
			EnumDyeColor.class, new Predicate<EnumDyeColor>() {
				public boolean apply(EnumDyeColor c) {
					return c.getMetadata() >= 8;
				}
			});

	/** The half-slab block that drops/picks for this slab (set during registration). */
	private BlockSlab halfSlab = this;

	protected BlockColoredSlab(Material materialIn) {
		super(materialIn);
		IBlockState iblockstate = this.blockState.getBaseState();

		if (!this.isDouble()) {
			iblockstate = iblockstate.withProperty(HALF, BlockSlab.EnumBlockHalf.BOTTOM);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		this.setDefaultState(iblockstate.withProperty(this.colorProperty(), this.colorFor(0)));
	}

	/** true = colors 8-15, false = colors 0-7. */
	public abstract boolean isHighColors();

	public void setHalfSlab(BlockSlab half) {
		this.halfSlab = half;
	}

	public final PropertyEnum<EnumDyeColor> colorProperty() {
		return this.isHighColors() ? COLOR_HIGH : COLOR_LOW;
	}

	public final EnumDyeColor colorFor(int meta) {
		return EnumDyeColor.byMetadata((meta & 7) + (this.isHighColors() ? 8 : 0));
	}

	public MapColor getMapColor(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return MapColor.func_193558_a((EnumDyeColor) state.getValue(this.colorProperty()));
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this.halfSlab);
	}

	public int damageDropped(IBlockState state) {
		return ((EnumDyeColor) state.getValue(this.colorProperty())).getMetadata() & 7;
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this.halfSlab, 1, this.damageDropped(state));
	}

	public void getSubBlocks(CreativeTabs itemIn, NonNullList<ItemStack> tab) {
		if (!this.isDouble()) {
			for (int i = 0; i < 8; ++i) {
				tab.add(new ItemStack(this, 1, i));
			}
		}
	}

	public IBlockState getStateFromMeta(int meta) {
		IBlockState iblockstate = this.getDefaultState().withProperty(this.colorProperty(), this.colorFor(meta));

		if (!this.isDouble()) {
			iblockstate = iblockstate.withProperty(HALF,
					(meta & 8) == 0 ? BlockSlab.EnumBlockHalf.BOTTOM : BlockSlab.EnumBlockHalf.TOP);
		}

		return iblockstate;
	}

	public int getMetaFromState(IBlockState state) {
		int i = ((EnumDyeColor) state.getValue(this.colorProperty())).getMetadata() & 7;

		if (!this.isDouble() && state.getValue(HALF) == BlockSlab.EnumBlockHalf.TOP) {
			i |= 8;
		}

		return i;
	}

	protected BlockStateContainer createBlockState() {
		return this.isDouble() ? new BlockStateContainer(this, new IProperty[] { this.colorProperty() })
				: new BlockStateContainer(this, new IProperty[] { HALF, this.colorProperty() });
	}

	public String getUnlocalizedName(int meta) {
		return super.getUnlocalizedName() + "." + this.colorFor(meta).getUnlocalizedName();
	}

	public IProperty<?> getVariantProperty() {
		return this.colorProperty();
	}

	public Comparable<?> getTypeForItem(ItemStack stack) {
		return this.colorFor(stack.getMetadata());
	}

	public static class LowHalf extends BlockColoredSlab {
		public LowHalf(Material m) {
			super(m);
		}

		public boolean isDouble() {
			return false;
		}

		public boolean isHighColors() {
			return false;
		}
	}

	public static class LowDouble extends BlockColoredSlab {
		public LowDouble(Material m) {
			super(m);
		}

		public boolean isDouble() {
			return true;
		}

		public boolean isHighColors() {
			return false;
		}
	}

	public static class HighHalf extends BlockColoredSlab {
		public HighHalf(Material m) {
			super(m);
		}

		public boolean isDouble() {
			return false;
		}

		public boolean isHighColors() {
			return true;
		}
	}

	public static class HighDouble extends BlockColoredSlab {
		public HighDouble(Material m) {
			super(m);
		}

		public boolean isDouble() {
			return true;
		}

		public boolean isHighColors() {
			return true;
		}
	}
}
