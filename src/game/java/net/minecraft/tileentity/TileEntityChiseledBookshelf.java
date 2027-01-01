package net.minecraft.tileentity;

import net.minecraft.init.Items;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;

/**
 * Aero Client (Minecraft 1.20): the six book slots of a Chiseled Bookshelf
 * (top row 0-2, bottom row 3-5, left to right as seen from the front), and the
 * last slot used (for the comparator signal).
 */
public class TileEntityChiseledBookshelf extends TileEntityAero {
	public static final int SLOTS = 6;

	private final NonNullList<ItemStack> books = NonNullList.<ItemStack>func_191197_a(SLOTS, ItemStack.field_190927_a);
	private int lastSlot = -1;

	/** Books, enchanted books, book and quill, written books and knowledge books (like 1.20's "bookshelf_books" tag). */
	public static boolean isBook(ItemStack stack) {
		Item item = stack.getItem();
		return item == Items.BOOK || item == Items.ENCHANTED_BOOK || item == Items.WRITABLE_BOOK
				|| item == Items.WRITTEN_BOOK || item == Items.KNOWLEDGE_BOOK;
	}

	public ItemStack getBook(int slot) {
		return this.books.get(slot);
	}

	public boolean isOccupied(int slot) {
		return !this.books.get(slot).func_190926_b();
	}

	public void setBook(int slot, ItemStack stack) {
		this.books.set(slot, stack);
		this.lastSlot = slot;
		this.sync();
	}

	public ItemStack takeBook(int slot) {
		ItemStack stack = this.books.get(slot);
		this.books.set(slot, ItemStack.field_190927_a);
		this.lastSlot = slot;
		this.sync();
		return stack;
	}

	public int getLastSlot() {
		return this.lastSlot;
	}

	public NonNullList<ItemStack> getBooks() {
		return this.books;
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		for (int i = 0; i < SLOTS; ++i) {
			this.books.set(i, ItemStack.field_190927_a);
		}
		ItemStackHelper.func_191283_b(compound, this.books);
		this.lastSlot = compound.getInteger("last_interacted_slot");
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		ItemStackHelper.func_191281_a(compound, this.books, true);
		compound.setInteger("last_interacted_slot", this.lastSlot);
		return compound;
	}
}
