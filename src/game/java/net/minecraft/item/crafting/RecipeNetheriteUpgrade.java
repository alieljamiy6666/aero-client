package net.minecraft.item.crafting;

import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;

/**
 * Aero Client: "smithing" in a crafting grid. Put any one Diamond tool or
 * armor piece plus one Netherite Ingot anywhere in the grid to get the
 * Netherite version. Enchantments, custom names and all other NBT are kept,
 * and so is the damage already taken (Netherite just has more durability).
 */
public class RecipeNetheriteUpgrade implements IRecipe {

	private static ItemStack findDiamondPiece(InventoryCrafting inv) {
		ItemStack diamond = ItemStack.field_190927_a;
		int ingots = 0;
		int others = 0;

		for (int i = 0; i < inv.getSizeInventory(); ++i) {
			ItemStack stack = inv.getStackInSlot(i);

			if (stack.func_190926_b()) {
				continue;
			}

			if (stack.getItem() == Items.NETHERITE_INGOT) {
				++ingots;
			} else if (AeroItems.netheriteUpgradeOf(stack.getItem()) != null && diamond.func_190926_b()) {
				diamond = stack;
			} else {
				++others;
			}
		}

		return ingots == 1 && others == 0 ? diamond : ItemStack.field_190927_a;
	}

	public boolean matches(InventoryCrafting inv, World worldIn) {
		return !findDiamondPiece(inv).func_190926_b();
	}

	public ItemStack getCraftingResult(InventoryCrafting inv) {
		ItemStack diamond = findDiamondPiece(inv);

		if (diamond.func_190926_b()) {
			return ItemStack.field_190927_a;
		}

		Item netherite = AeroItems.netheriteUpgradeOf(diamond.getItem());
		ItemStack result = new ItemStack(netherite, 1, diamond.getItemDamage());

		if (diamond.hasTagCompound()) {
			result.setTagCompound(diamond.getTagCompound().copy());
		}

		return result;
	}

	public boolean func_194133_a(int width, int height) {
		return width * height >= 2;
	}

	public ItemStack getRecipeOutput() {
		return ItemStack.field_190927_a;
	}

	public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
		NonNullList<ItemStack> nonnulllist = NonNullList.<ItemStack>func_191197_a(inv.getSizeInventory(),
				ItemStack.field_190927_a);

		for (int i = 0; i < nonnulllist.size(); ++i) {
			ItemStack itemstack = inv.getStackInSlot(i);

			if (itemstack.getItem().hasContainerItem()) {
				nonnulllist.set(i, new ItemStack(itemstack.getItem().getContainerItem()));
			}
		}

		return nonnulllist;
	}

	/** Hidden from the recipe book, like vanilla's other special recipes. */
	public boolean func_192399_d() {
		return true;
	}
}
