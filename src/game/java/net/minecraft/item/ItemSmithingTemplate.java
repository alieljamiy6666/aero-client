package net.minecraft.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a Smithing Template, used in the Smithing
 * Table (see {@link AeroSmithing}). Either an Armor Trim template (one per
 * pattern) or the Netherite Upgrade template ({@link #pattern} is null). The
 * template is used up, like in 1.20; copy it with 7 diamonds and its block.
 */
public class ItemSmithingTemplate extends Item {
	/** The armor trim pattern ("coast", ...), or null for the Netherite Upgrade. */
	@Nullable
	public final String pattern;

	public ItemSmithingTemplate(@Nullable String pattern) {
		this.pattern = pattern;
		this.setCreativeTab(CreativeTabs.MATERIALS);
	}

	public boolean isNetheriteUpgrade() {
		return this.pattern == null;
	}

	public void addInformation(ItemStack stack, @Nullable World playerIn, List<String> tooltip,
			ITooltipFlag advanced) {
		boolean upgrade = this.isNetheriteUpgrade();
		tooltip.add(TextFormatting.GRAY
				+ (upgrade ? "Netherite Upgrade" : AeroTrims.patternTitle(this.pattern) + " Armor Trim"));
		tooltip.add("");
		tooltip.add(TextFormatting.GRAY + "Applies to:");
		tooltip.add(" " + TextFormatting.BLUE + (upgrade ? "Diamond Equipment" : "Armor"));
		tooltip.add(TextFormatting.GRAY + "Ingredients:");
		tooltip.add(" " + TextFormatting.BLUE + (upgrade ? "Netherite Ingot" : "Ingot & Crystals"));
	}

	/** The smithing screen's hint for the base slot (1.20's base_slot_description). */
	public String baseSlotDescription() {
		return this.isNetheriteUpgrade() ? "Add diamond armor, weapon, or tool" : "Add a piece of armor";
	}

	/** The smithing screen's hint for the addition slot (1.20's additions_slot_description). */
	public String additionSlotDescription() {
		return this.isNetheriteUpgrade() ? "Add Netherite Ingot" : "Add ingot or crystal";
	}
}
