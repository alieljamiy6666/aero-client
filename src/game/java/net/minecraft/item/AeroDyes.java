package net.minecraft.item;

import javax.annotation.Nullable;

import net.minecraft.init.Items;

/**
 * Aero Client (Minecraft 1.20): one place that answers "is this a dye, and
 * which color?" for vanilla's dyes (Items.DYE with its 16 metadata colors)
 * and 1.20's separate Blue, White, Black and Brown Dye. Recipes and mobs that
 * take dyes ask here, so both kinds work everywhere.
 */
public final class AeroDyes {
	private AeroDyes() {
	}

	public static boolean isDye(ItemStack stack) {
		return stack.getItem() == Items.DYE || stack.getItem() instanceof ItemAeroDye;
	}

	/** The dye's color, or null if it isn't a dye. */
	@Nullable
	public static EnumDyeColor colorOf(ItemStack stack) {
		if (stack.getItem() instanceof ItemAeroDye) {
			return ((ItemAeroDye) stack.getItem()).color;
		} else if (stack.getItem() == Items.DYE) {
			return EnumDyeColor.byDyeDamage(stack.getMetadata());
		}

		return null;
	}

	/** The dye's color as 1.12's dye damage value (what ItemDye.DYE_COLORS and banners index by). */
	public static int dyeDamage(ItemStack stack) {
		EnumDyeColor c = colorOf(stack);
		return c == null ? 0 : c.getDyeDamage();
	}
}
