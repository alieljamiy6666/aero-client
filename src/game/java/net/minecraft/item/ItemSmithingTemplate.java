package net.minecraft.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): an Armor Trim Smithing Template. 1.12 has no
 * smithing table, so trims are applied in the crafting table: template + armor
 * piece + trim material (iron, gold, diamond, netherite, emerald, redstone,
 * lapis or quartz). The template is used up, like in 1.20.
 */
public class ItemSmithingTemplate extends Item {
	public final String pattern;

	public ItemSmithingTemplate(String pattern) {
		this.pattern = pattern;
		this.setCreativeTab(CreativeTabs.MATERIALS);
	}

	public void addInformation(ItemStack stack, @Nullable World playerIn, List<String> tooltip,
			ITooltipFlag advanced) {
		tooltip.add(TextFormatting.GRAY + AeroTrims.patternTitle(this.pattern) + " Armor Trim");
		tooltip.add("");
		tooltip.add(TextFormatting.GRAY + "Applies to:");
		tooltip.add(" " + TextFormatting.BLUE + "Armor");
		tooltip.add(TextFormatting.GRAY + "Ingredients:");
		tooltip.add(" " + TextFormatting.BLUE + "Armor Trim Materials");
		tooltip.add(TextFormatting.DARK_GRAY + "Combine in a crafting table");
	}
}
