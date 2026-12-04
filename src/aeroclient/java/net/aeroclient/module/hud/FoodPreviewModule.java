package net.aeroclient.module.hud;

import java.util.List;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;

/**
 * Adds how much hunger and saturation a food gives to its tooltip, so you can
 * compare foods in your inventory or a chest (inspired by the AppleSkin mod).
 */
public class FoodPreviewModule extends Module {

	private static FoodPreviewModule instance;

	public FoodPreviewModule() {
		super("Food Preview", "Shows how much hunger and saturation food gives in its tooltip.", Category.HUD, 0);
		instance = this;
	}

	/** Adds the food line to a tooltip, after the item's name. */
	public static void addLines(ItemStack stack, List<String> lines) {
		if (instance == null || !instance.isEnabled() || stack.func_190926_b() || !(stack.getItem() instanceof ItemFood)
				|| lines.isEmpty()) {
			return;
		}
		ItemFood food = (ItemFood) stack.getItem();
		int hunger = food.getHealAmount(stack);
		float saturation = hunger * food.getSaturationModifier(stack) * 2.0F;
		lines.add(1, TextFormatting.GOLD + "Hunger +" + hunger + TextFormatting.GRAY + "  " + TextFormatting.YELLOW
				+ "Saturation +" + format(saturation));
	}

	private static String format(float value) {
		int tenths = Math.round(value * 10.0F);
		return tenths % 10 == 0 ? String.valueOf(tenths / 10) : (tenths / 10) + "." + (tenths % 10);
	}
}
