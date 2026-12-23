package net.minecraft.inventory;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.AeroBlocks11;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.AeroStonecutting;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the stonecutter's menu, laid out like 1.20's:
 * input (slot 0), result (1), inventory (2-28) and hotbar (29-37). Clicking a
 * recipe button sends its number like the enchanting table's buttons.
 */
public class ContainerStonecutter extends Container {
	private final World world;
	private final BlockPos pos;
	public final IInventory input;
	private final InventoryCraftResult output = new InventoryCraftResult();
	private List<AeroStonecutting.Recipe> recipes = new ArrayList<AeroStonecutting.Recipe>();
	private ItemStack lastInput = ItemStack.field_190927_a;
	private int selected = -1, sentSelected = -2;
	private long lastSound;
	/** The GUI's hook: called when the recipe list changes. */
	public Runnable listener;

	public ContainerStonecutter(InventoryPlayer inv, World world) {
		this(inv, world, BlockPos.ORIGIN);
	}

	public ContainerStonecutter(InventoryPlayer inv, World world, BlockPos pos) {
		this.world = world;
		this.pos = pos;
		this.input = new InventoryBasic("Stonecutter", true, 1) {
			public void markDirty() {
				super.markDirty();
				ContainerStonecutter.this.onCraftMatrixChanged(this);
			}
		};
		this.addSlotToContainer(new Slot(this.input, 0, 20, 33));
		this.addSlotToContainer(new Slot(this.output, 0, 143, 33) {
			public boolean isItemValid(ItemStack stack) {
				return false;
			}

			public ItemStack func_190901_a(EntityPlayer player, ItemStack stack) {
				stack.onCrafting(player.world, player, stack.func_190916_E());
				ItemStack in = ContainerStonecutter.this.input.decrStackSize(0, 1);

				if (!in.func_190926_b()) {
					ContainerStonecutter.this.setupResult();
				}

				long t = player.world.getTotalWorldTime();

				if (!player.world.isRemote && ContainerStonecutter.this.lastSound != t) {
					player.world.playSound((EntityPlayer) null, ContainerStonecutter.this.pos,
							AeroSounds.STONECUTTER_TAKE_RESULT, SoundCategory.BLOCKS, 1.0F, 1.0F);
					ContainerStonecutter.this.lastSound = t;
				}

				return super.func_190901_a(player, stack);
			}
		});

		for (int i = 0; i < 3; ++i) {
			for (int j = 0; j < 9; ++j) {
				this.addSlotToContainer(new Slot(inv, j + i * 9 + 9, 8 + j * 18, 84 + i * 18));
			}
		}

		for (int k = 0; k < 9; ++k) {
			this.addSlotToContainer(new Slot(inv, k, 8 + k * 18, 142));
		}
	}

	public List<AeroStonecutting.Recipe> getRecipes() {
		return this.recipes;
	}

	public int getSelected() {
		return this.selected;
	}

	public boolean hasInput() {
		return this.input.getStackInSlot(0).func_190916_E() > 0 && !this.recipes.isEmpty();
	}

	public void onCraftMatrixChanged(IInventory inventoryIn) {
		ItemStack in = this.input.getStackInSlot(0);

		if (in.getItem() != this.lastInput.getItem() || in.getMetadata() != this.lastInput.getMetadata()) {
			this.lastInput = in.copy();
			this.recipes = AeroStonecutting.recipesFor(in);
			this.selected = -1;
			this.output.setInventorySlotContents(0, ItemStack.field_190927_a);

			if (this.listener != null) {
				this.listener.run();
			}
		}

		super.onCraftMatrixChanged(inventoryIn);
	}

	private void setupResult() {
		if (!this.recipes.isEmpty() && this.selected >= 0 && this.selected < this.recipes.size()
				&& !this.input.getStackInSlot(0).func_190926_b()) {
			this.output.setInventorySlotContents(0, this.recipes.get(this.selected).result.copy());
		} else {
			this.output.setInventorySlotContents(0, ItemStack.field_190927_a);
		}

		this.detectAndSendChanges();
	}

	/** A recipe button: id = its index in the list. */
	public boolean enchantItem(EntityPlayer playerIn, int id) {
		if (id >= 0 && id < this.recipes.size()) {
			this.selected = id;
			this.setupResult();
			return true;
		}

		return false;
	}

	public void detectAndSendChanges() {
		super.detectAndSendChanges();

		if (this.sentSelected != this.selected) {
			for (IContainerListener l : this.listeners) {
				l.sendProgressBarUpdate(this, 0, this.selected);
			}

			this.sentSelected = this.selected;
		}
	}

	public void updateProgressBar(int id, int data) {
		if (id == 0) {
			this.selected = data;
		}
	}

	public void onContainerClosed(EntityPlayer playerIn) {
		super.onContainerClosed(playerIn);
		this.output.removeStackFromSlot(0);

		if (!this.world.isRemote) {
			this.func_193327_a(playerIn, this.world, this.input);
		}
	}

	public boolean canInteractWith(EntityPlayer playerIn) {
		return this.world.getBlockState(this.pos).getBlock() == AeroBlocks11.STONECUTTER
				&& playerIn.getDistanceSq(this.pos.getX() + 0.5D, this.pos.getY() + 0.5D, this.pos.getZ() + 0.5D) <= 64.0D;
	}

	public boolean canMergeSlot(ItemStack stack, Slot slotIn) {
		return slotIn.inventory != this.output && super.canMergeSlot(stack, slotIn);
	}

	public ItemStack transferStackInSlot(EntityPlayer playerIn, int index) {
		ItemStack copy = ItemStack.field_190927_a;
		Slot slot = this.inventorySlots.get(index);

		if (slot != null && slot.getHasStack()) {
			ItemStack stack = slot.getStack();
			copy = stack.copy();

			if (index == 1) {
				stack.getItem().onCreated(stack, playerIn.world, playerIn);

				if (!this.mergeItemStack(stack, 2, 38, true)) {
					return ItemStack.field_190927_a;
				}

				slot.onSlotChange(stack, copy);
			} else if (index == 0) {
				if (!this.mergeItemStack(stack, 2, 38, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (AeroStonecutting.hasRecipes(stack)) {
				if (!this.mergeItemStack(stack, 0, 1, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (index < 29) {
				if (!this.mergeItemStack(stack, 29, 38, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (!this.mergeItemStack(stack, 2, 29, false)) {
				return ItemStack.field_190927_a;
			}

			if (stack.func_190926_b()) {
				slot.putStack(ItemStack.field_190927_a);
			}

			slot.onSlotChanged();

			if (stack.func_190916_E() == copy.func_190916_E()) {
				return ItemStack.field_190927_a;
			}

			slot.func_190901_a(playerIn, stack);
			this.detectAndSendChanges();
		}

		return copy;
	}
}
