package net.minecraft.inventory;

import net.minecraft.entity.IMerchant;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public class ContainerMerchant extends Container {
	/** Instance of Merchant. */
	private final IMerchant theMerchant;
	private final InventoryMerchant merchantInventory;

	/** Instance of World. */
	private final World theWorld;

	public ContainerMerchant(InventoryPlayer playerInventory, IMerchant merchant, World worldIn) {
		this.theMerchant = merchant;
		this.theWorld = worldIn;
		this.merchantInventory = new InventoryMerchant(playerInventory.player, merchant);
		// (Aero Client: 1.20's trade screen, with the list of trades on the left)
		this.addSlotToContainer(new Slot(this.merchantInventory, 0, 136, 37));
		this.addSlotToContainer(new Slot(this.merchantInventory, 1, 162, 37));
		this.addSlotToContainer(
				new SlotMerchantResult(playerInventory.player, merchant, this.merchantInventory, 2, 220, 37));

		for (int i = 0; i < 3; ++i) {
			for (int j = 0; j < 9; ++j) {
				this.addSlotToContainer(new Slot(playerInventory, j + i * 9 + 9, 108 + j * 18, 84 + i * 18));
			}
		}

		for (int k = 0; k < 9; ++k) {
			this.addSlotToContainer(new Slot(playerInventory, k, 108 + k * 18, 142));
		}
	}

	public InventoryMerchant getMerchantInventory() {
		return this.merchantInventory;
	}

	/**
	 * Callback for when the crafting matrix is changed.
	 */
	public void onCraftMatrixChanged(IInventory inventoryIn) {
		this.merchantInventory.resetRecipeAndSlots();
		super.onCraftMatrixChanged(inventoryIn);
	}

	public void setCurrentRecipeIndex(int currentRecipeIndex) {
		this.merchantInventory.setCurrentRecipeIndex(currentRecipeIndex);
	}

	/**
	 * Determines whether supplied player can use this container
	 */
	/**
	 * 1.20's MerchantMenu.tryMoveItems: picking a trade puts what's in the payment slots back, then fills them
	 * from the inventory with what the trade costs (as much as fits in a stack).
	 */
	public void aeroTryMoveItems(int index) {
		net.minecraft.village.MerchantRecipeList offers = this.theMerchant.getRecipes(this.merchantInventory.aeroPlayer());

		if (offers == null || index < 0 || index >= offers.size()) {
			return;
		}

		ItemStack a = this.merchantInventory.getStackInSlot(0);

		if (!a.func_190926_b()) {
			if (!this.mergeItemStack(a, 3, 39, true)) {
				return;
			}

			this.merchantInventory.setInventorySlotContents(0, a);
		}

		ItemStack b = this.merchantInventory.getStackInSlot(1);

		if (!b.func_190926_b()) {
			if (!this.mergeItemStack(b, 3, 39, true)) {
				return;
			}

			this.merchantInventory.setInventorySlotContents(1, b);
		}

		if (this.merchantInventory.getStackInSlot(0).func_190926_b() && this.merchantInventory.getStackInSlot(1).func_190926_b()) {
			net.minecraft.village.MerchantRecipe r = offers.get(index);
			this.aeroMoveToPayment(0, r.getItemToBuy());
			this.aeroMoveToPayment(1, r.getSecondItemToBuy());
		}

		this.detectAndSendChanges();
	}

	private void aeroMoveToPayment(int slot, ItemStack cost) {
		if (cost.func_190926_b()) {
			return;
		}

		for (int i = 3; i < 39; ++i) {
			ItemStack stack = this.inventorySlots.get(i).getStack();

			if (!stack.func_190926_b() && ItemStack.areItemsEqual(cost, stack) && ItemStack.areItemStackTagsEqual(cost, stack)) {
				ItemStack inSlot = this.merchantInventory.getStackInSlot(slot);
				int have = inSlot.func_190926_b() ? 0 : inSlot.func_190916_E();
				int move = Math.min(cost.getMaxStackSize() - have, stack.func_190916_E());
				ItemStack moved = stack.copy();
				int total = have + move;
				stack.func_190918_g(move);
				moved.func_190920_e(total);
				this.merchantInventory.setInventorySlotContents(slot, moved);

				if (total >= cost.getMaxStackSize()) {
					break;
				}
			}
		}
	}

	public boolean canInteractWith(EntityPlayer playerIn) {
		return this.theMerchant.getCustomer() == playerIn;
	}

	/**
	 * Take a stack from the specified inventory slot.
	 */
	public ItemStack transferStackInSlot(EntityPlayer playerIn, int index) {
		ItemStack itemstack = ItemStack.field_190927_a;
		Slot slot = this.inventorySlots.get(index);

		if (slot != null && slot.getHasStack()) {
			ItemStack itemstack1 = slot.getStack();
			itemstack = itemstack1.copy();

			if (index == 2) {
				if (!this.mergeItemStack(itemstack1, 3, 39, true)) {
					return ItemStack.field_190927_a;
				}

				slot.onSlotChange(itemstack1, itemstack);
			} else if (index != 0 && index != 1) {
				if (index >= 3 && index < 30) {
					if (!this.mergeItemStack(itemstack1, 30, 39, false)) {
						return ItemStack.field_190927_a;
					}
				} else if (index >= 30 && index < 39 && !this.mergeItemStack(itemstack1, 3, 30, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (!this.mergeItemStack(itemstack1, 3, 39, false)) {
				return ItemStack.field_190927_a;
			}

			if (itemstack1.func_190926_b()) {
				slot.putStack(ItemStack.field_190927_a);
			} else {
				slot.onSlotChanged();
			}

			if (itemstack1.func_190916_E() == itemstack.func_190916_E()) {
				return ItemStack.field_190927_a;
			}

			slot.func_190901_a(playerIn, itemstack1);
		}

		return itemstack;
	}

	/**
	 * Called when the container is closed.
	 */
	public void onContainerClosed(EntityPlayer playerIn) {
		super.onContainerClosed(playerIn);
		this.theMerchant.setCustomer((EntityPlayer) null);
		super.onContainerClosed(playerIn);

		if (!this.theWorld.isRemote) {
			ItemStack itemstack = this.merchantInventory.removeStackFromSlot(0);

			if (!itemstack.func_190926_b()) {
				playerIn.dropItem(itemstack, false);
			}

			itemstack = this.merchantInventory.removeStackFromSlot(1);

			if (!itemstack.func_190926_b()) {
				playerIn.dropItem(itemstack, false);
			}
		}
	}
}
