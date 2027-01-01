package net.minecraft.item.crafting;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityDecoratedPot;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Decorated Pot recipe. Four bricks or pottery
 * sherds in a diamond in the 3x3 grid:
 *
 * <pre>
 *  . B .      B = back
 *  L . R      L = left, R = right
 *  . F .      F = front
 * </pre>
 *
 * Each sherd's picture goes on its side of the pot.
 */
public class RecipeDecoratedPot implements IRecipe {

	private static boolean isSide(ItemStack stack) {
		return !stack.func_190926_b() && AeroItems.sherdName(stack.getItem()) != null;
	}

	public boolean matches(InventoryCrafting inv, World worldIn) {
		if (inv.getWidth() != 3 || inv.getHeight() != 3) {
			return false;
		}

		for (int i = 0; i < 9; ++i) {
			ItemStack stack = inv.getStackInSlot(i);
			boolean wanted = i == 1 || i == 3 || i == 5 || i == 7;

			if (wanted ? !isSide(stack) : !stack.func_190926_b()) {
				return false;
			}
		}

		return true;
	}

	public ItemStack getCraftingResult(InventoryCrafting inv) {
		return TileEntityDecoratedPot.makeItem(inv.getStackInSlot(1).getItem(), inv.getStackInSlot(3).getItem(),
				inv.getStackInSlot(5).getItem(), inv.getStackInSlot(7).getItem());
	}

	public boolean func_194133_a(int width, int height) {
		return width == 3 && height == 3;
	}

	public ItemStack getRecipeOutput() {
		return ItemStack.field_190927_a;
	}

	public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
		return NonNullList.<ItemStack>func_191197_a(inv.getSizeInventory(), ItemStack.field_190927_a);
	}

	/** Hidden from the recipe book, like vanilla's other special recipes. */
	public boolean func_192399_d() {
		return true;
	}
}
