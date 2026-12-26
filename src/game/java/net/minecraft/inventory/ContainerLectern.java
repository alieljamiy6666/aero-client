package net.minecraft.inventory;

import net.minecraft.block.BlockLectern;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityLectern;

/**
 * Aero Client (Minecraft 1.20): the lectern's menu. One hidden slot shows the
 * book to the client, and field 0 is the page. Buttons: 1 previous page, 2
 * next page, 3 take the book, 100 + n go to page n.
 */
public class ContainerLectern extends Container {
	private final TileEntityLectern lectern;
	private final IInventory book;
	private int page, sentPage = -1;

	/** The client's copy. */
	public ContainerLectern(InventoryPlayer inv) {
		this.lectern = null;
		this.book = new InventoryBasic("Lectern", false, 1);
		this.addBookSlot();
	}

	public ContainerLectern(InventoryPlayer inv, TileEntityLectern lectern) {
		this.lectern = lectern;
		this.book = lectern.inventory;
		this.page = lectern.getPage();
		this.addBookSlot();
	}

	private void addBookSlot() {
		this.addSlotToContainer(new Slot(this.book, 0, -10000, -10000) {
			public boolean isItemValid(ItemStack stack) {
				return false;
			}

			public boolean canTakeStack(EntityPlayer playerIn) {
				return false;
			}
		});
	}

	public ItemStack getBook() {
		return this.getSlot(0).getStack();
	}

	public int getPage() {
		return this.page;
	}

	public boolean enchantItem(EntityPlayer playerIn, int id) {
		if (this.lectern == null) {
			return true;
		}

		if (id >= 100) {
			this.lectern.setPage(id - 100);
		} else if (id == 1) {
			this.lectern.setPage(this.lectern.getPage() - 1);
		} else if (id == 2) {
			this.lectern.setPage(this.lectern.getPage() + 1);
		} else if (id == 3) {
			if (!playerIn.isAllowEdit()) {
				return false;
			}

			BlockLectern.takeBook(this.lectern.getWorld(), this.lectern.getPos(), playerIn);
		} else {
			return false;
		}

		this.page = this.lectern.getPage();
		this.detectAndSendChanges();
		return true;
	}

	public void detectAndSendChanges() {
		super.detectAndSendChanges();

		if (this.lectern != null) {
			this.page = this.lectern.getPage();
		}

		if (this.page != this.sentPage) {
			for (IContainerListener l : this.listeners) {
				l.sendProgressBarUpdate(this, 0, this.page);
			}

			this.sentPage = this.page;
		}
	}

	public void updateProgressBar(int id, int data) {
		if (id == 0) {
			this.page = data;
		}
	}

	public boolean canInteractWith(EntityPlayer playerIn) {
		return this.lectern == null || this.lectern.inventory.isUsableByPlayer(playerIn);
	}

	public ItemStack transferStackInSlot(EntityPlayer playerIn, int index) {
		return ItemStack.field_190927_a;
	}
}
