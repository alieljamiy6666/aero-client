package net.minecraft.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.tileentity.TileEntityDecoratedPot;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/** Aero Client (Minecraft 1.20): the Decorated Pot item lists its sherds, like 1.20. */
public class ItemDecoratedPot extends ItemBlock {
	public ItemDecoratedPot(Block block) {
		super(block);
	}

	public void addInformation(ItemStack stack, @Nullable World playerIn, List<String> tooltip,
			ITooltipFlag advanced) {
		TileEntityDecoratedPot pot = new TileEntityDecoratedPot();
		pot.readFromItem(stack);

		if (pot.isPlain()) {
			return;
		}

		tooltip.add("");

		for (int i = 0; i < 4; ++i) {
			tooltip.add(TextFormatting.GRAY + new ItemStack(pot.getSide(i)).getDisplayName());
		}
	}
}
