package net.minecraft.item;

import net.minecraft.init.Items;

/**
 * Aero Client (Minecraft 1.20): what the Smithing Table makes. Exactly 1.20's
 * two smithing recipes:
 * <ul>
 * <li>Armor trim: Armor Trim Smithing Template + any armor piece + a trim
 * material (iron, copper, gold, emerald, redstone, lapis, amethyst, diamond,
 * netherite or quartz). The piece keeps everything else.</li>
 * <li>Netherite upgrade: Netherite Upgrade Smithing Template + a diamond tool,
 * weapon or armor piece + a Netherite Ingot. Enchantments, name, trim and the
 * damage already taken are kept.</li>
 * </ul>
 * One of each input is used up when the result is taken.
 */
public final class AeroSmithing {

	private AeroSmithing() {
	}

	public static boolean isTemplate(ItemStack stack) {
		return stack.getItem() instanceof ItemSmithingTemplate;
	}

	/** Can go in the base slot of some recipe (armor to trim, or a diamond item to upgrade). */
	public static boolean isBase(ItemStack stack) {
		return stack.getItem() instanceof ItemArmor || AeroItems.netheriteUpgradeOf(stack.getItem()) != null;
	}

	/** Can go in the addition slot of some recipe (a trim material or a Netherite Ingot). */
	public static boolean isAddition(ItemStack stack) {
		return AeroTrims.materialOf(stack) != null || stack.getItem() == Items.NETHERITE_INGOT;
	}

	/** The result for these three inputs, or an empty stack if they don't make anything. */
	public static ItemStack result(ItemStack template, ItemStack base, ItemStack addition) {
		if (template.func_190926_b() || base.func_190926_b() || addition.func_190926_b()
				|| !(template.getItem() instanceof ItemSmithingTemplate)) {
			return ItemStack.field_190927_a;
		}

		ItemSmithingTemplate t = (ItemSmithingTemplate) template.getItem();

		if (t.isNetheriteUpgrade()) {
			Item netherite = AeroItems.netheriteUpgradeOf(base.getItem());

			if (netherite == null || addition.getItem() != Items.NETHERITE_INGOT) {
				return ItemStack.field_190927_a;
			}

			ItemStack result = new ItemStack(netherite, 1, base.getItemDamage());

			if (base.hasTagCompound()) {
				result.setTagCompound(base.getTagCompound().copy());
			}

			return result;
		}

		String material = AeroTrims.materialOf(addition);

		if (!(base.getItem() instanceof ItemArmor) || material == null) {
			return ItemStack.field_190927_a;
		}

		// trimming with the exact trim it already has makes nothing (like 1.20)
		int had = AeroTrims.materialIndex(base);

		if (t.pattern.equals(AeroTrims.pattern(base)) && had >= 0 && AeroTrims.MATERIALS[had].equals(material)) {
			return ItemStack.field_190927_a;
		}

		return AeroTrims.withTrim(base, t.pattern, material);
	}
}
