package net.minecraft.item.crafting;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.AeroTrims;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemSmithingTemplate;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): armor trimming in the crafting table (1.12 has
 * no smithing table). Exactly one Armor Trim Smithing Template, one armor
 * piece and one trim material, anywhere in the grid. The template is used up.
 */
public class RecipeArmorTrim implements IRecipe {

	private static ItemStack[] find(InventoryCrafting inv) {
		ItemStack template = ItemStack.field_190927_a, armor = ItemStack.field_190927_a,
				material = ItemStack.field_190927_a;

		for (int i = 0; i < inv.getSizeInventory(); ++i) {
			ItemStack s = inv.getStackInSlot(i);

			if (s.func_190926_b()) {
				continue;
			}

			if (s.getItem() instanceof ItemSmithingTemplate && template.func_190926_b()) {
				template = s;
			} else if (s.getItem() instanceof ItemArmor && armor.func_190926_b()) {
				armor = s;
			} else if (AeroTrims.materialOf(s) != null && material.func_190926_b()) {
				material = s;
			} else {
				return null;
			}
		}

		if (template.func_190926_b() || armor.func_190926_b() || material.func_190926_b()) {
			return null;
		}

		return new ItemStack[] { template, armor, material };
	}

	public boolean matches(InventoryCrafting inv, World worldIn) {
		ItemStack[] parts = find(inv);

		if (parts == null) {
			return false;
		}

		// trimming with the exact trim it already has does nothing (like 1.20)
		String pattern = ((ItemSmithingTemplate) parts[0].getItem()).pattern;
		String material = AeroTrims.materialOf(parts[2]);
		int had = AeroTrims.materialIndex(parts[1]);
		return !(pattern.equals(AeroTrims.pattern(parts[1])) && had >= 0
				&& AeroTrims.MATERIALS[had].equals(material));
	}

	public ItemStack getCraftingResult(InventoryCrafting inv) {
		ItemStack[] parts = find(inv);

		if (parts == null) {
			return ItemStack.field_190927_a;
		}

		return AeroTrims.withTrim(parts[1], ((ItemSmithingTemplate) parts[0].getItem()).pattern,
				AeroTrims.materialOf(parts[2]));
	}

	public boolean func_194133_a(int width, int height) {
		return width * height >= 3;
	}

	public ItemStack getRecipeOutput() {
		return ItemStack.field_190927_a;
	}

	public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
		return NonNullList.<ItemStack>func_191197_a(inv.getSizeInventory(), ItemStack.field_190927_a);
	}

	public boolean func_192399_d() {
		return true;
	}
}
