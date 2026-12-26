package net.minecraft.item.crafting;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSuspiciousStew;
import net.minecraft.potion.Potion;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20's SuspiciousStewRecipe): a bowl, a red and a
 * brown mushroom and a flower make a suspicious stew with that flower's effect.
 */
public class RecipeSuspiciousStew implements IRecipe {
	private static Object[] parts(InventoryCrafting inv) {
		boolean bowl = false, red = false, brown = false;
		ItemStack flower = ItemStack.field_190927_a;

		for (int i = 0; i < inv.getSizeInventory(); ++i) {
			ItemStack s = inv.getStackInSlot(i);

			if (s.func_190926_b()) {
				continue;
			}

			Item it = s.getItem();

			if (it == Item.getItemFromBlock(Blocks.RED_MUSHROOM) && !red) {
				red = true;
			} else if (it == Item.getItemFromBlock(Blocks.BROWN_MUSHROOM) && !brown) {
				brown = true;
			} else if (it == Items.BOWL && !bowl) {
				bowl = true;
			} else if (flower.func_190926_b() && ItemSuspiciousStew.flowerEffect(s) != null) {
				flower = s;
			} else {
				return null;
			}
		}

		return bowl && red && brown && !flower.func_190926_b() ? ItemSuspiciousStew.flowerEffect(flower) : null;
	}

	public boolean matches(InventoryCrafting inv, World worldIn) {
		return parts(inv) != null;
	}

	public ItemStack getCraftingResult(InventoryCrafting inv) {
		Object[] e = parts(inv);
		ItemStack out = new ItemStack(AeroItems.SUSPICIOUS_STEW);

		if (e != null) {
			ItemSuspiciousStew.addEffect(out, (Potion) e[0], ((Integer) e[1]).intValue());
		}

		return out;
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

	public boolean func_194133_a(int w, int h) {
		return w >= 2 && h >= 2;
	}
}
