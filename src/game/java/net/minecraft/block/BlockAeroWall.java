package net.minecraft.block;

import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.text.translation.I18n;

/**
 * Aero Client (Minecraft 1.20): a wall made of one block (the deepslate
 * walls). It is a 1.12 wall in every way (it connects to cobblestone walls,
 * fences gates and solid blocks the same way) but has one look instead of
 * the cobblestone/mossy variants, which its models ignore.
 */
public class BlockAeroWall extends BlockWall {
	public BlockAeroWall(Block modelBlock) {
		super(modelBlock);
	}

	public String getLocalizedName() {
		return I18n.translateToLocal(this.getUnlocalizedName() + ".name");
	}

	public void getSubBlocks(CreativeTabs itemIn, NonNullList<ItemStack> tab) {
		tab.add(new ItemStack(this));
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState();
	}

	public int getMetaFromState(IBlockState state) {
		return 0;
	}
}
