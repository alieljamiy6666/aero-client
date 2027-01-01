package net.minecraft.tileentity;

import net.minecraft.block.BlockLectern;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/**
 * Aero Client (Minecraft 1.20): the lectern's book and the page it's open at.
 * Turning a page sends a short redstone pulse; comparators read how far
 * through the book it is.
 */
public class TileEntityLectern extends TileEntityAero {
	private ItemStack book = ItemStack.field_190927_a;
	private int page;
	/** The one (hidden) slot the lectern menu syncs to the client. */
	public final InventoryBasic inventory = new InventoryBasic("Lectern", false, 1) {
		public ItemStack getStackInSlot(int index) {
			return TileEntityLectern.this.book;
		}

		public void setInventorySlotContents(int index, ItemStack stack) {
		}

		public boolean isUsableByPlayer(EntityPlayer player) {
			return TileEntityLectern.this.world != null
					&& TileEntityLectern.this.world.getTileEntity(TileEntityLectern.this.pos) == TileEntityLectern.this
					&& player.getDistanceSq(TileEntityLectern.this.pos.getX() + 0.5D, TileEntityLectern.this.pos.getY() + 0.5D,
							TileEntityLectern.this.pos.getZ() + 0.5D) <= 64.0D
					&& TileEntityLectern.this.hasBook();
		}
	};

	public ItemStack getBook() {
		return this.book;
	}

	public boolean hasBook() {
		net.minecraft.item.Item i = this.book.getItem();
		return !this.book.func_190926_b() && (i == Items.WRITABLE_BOOK || i == Items.WRITTEN_BOOK);
	}

	public void setBook(ItemStack stack) {
		this.book = stack;
		this.page = 0;
		this.sync();
	}

	public int getPage() {
		return this.page;
	}

	public static int pageCount(ItemStack book) {
		NBTTagCompound tag = book.getTagCompound();
		NBTTagList pages = tag == null ? null : tag.getTagList("pages", 8);
		return pages == null ? 0 : pages.tagCount();
	}

	public int getPageCount() {
		return pageCount(this.book);
	}

	/** Turns to a page; a different page pulses redstone like 1.20. */
	public void setPage(int p) {
		int n = Math.max(0, Math.min(p, this.getPageCount() - 1));

		if (n != this.page) {
			this.page = n;
			this.sync();

			if (this.world != null && !this.world.isRemote) {
				IBlockState s = this.world.getBlockState(this.pos);

				if (s.getBlock() instanceof BlockLectern) {
					((BlockLectern) s.getBlock()).signalPageChange(this.world, this.pos, s);
				}
			}
		}
	}

	/** 1.20's analog output: 1-15 through the book. */
	public int getRedstoneSignal() {
		int n = this.getPageCount();
		float f = n > 1 ? (float) this.page / (n - 1.0F) : 1.0F;
		return (int) Math.floor(f * 14.0F) + (this.hasBook() ? 1 : 0);
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.book = compound.hasKey("Book", 10) ? new ItemStack(compound.getCompoundTag("Book")) : ItemStack.field_190927_a;
		this.page = compound.getInteger("Page");
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);

		if (!this.book.func_190926_b()) {
			compound.setTag("Book", this.book.writeToNBT(new NBTTagCompound()));
			compound.setInteger("Page", this.page);
		}

		return compound;
	}
}
