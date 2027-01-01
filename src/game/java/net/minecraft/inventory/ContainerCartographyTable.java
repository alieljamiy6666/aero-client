package net.minecraft.inventory;

import net.minecraft.block.AeroBlocks11;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapData;

/**
 * Aero Client (Minecraft 1.20): the cartography table. A map (slot 0) and
 * paper (zoom out), an empty map (a copy) or a glass pane (lock) in slot 1
 * make the result (2); inventory 3-29, hotbar 30-38.
 */
public class ContainerCartographyTable extends Container {
	private final World world;
	private final BlockPos pos;
	public final IInventory inputs;
	private final InventoryCraftResult output = new InventoryCraftResult();
	private long lastSound;

	public ContainerCartographyTable(InventoryPlayer inv, World world) {
		this(inv, world, BlockPos.ORIGIN);
	}

	public ContainerCartographyTable(InventoryPlayer inv, World world, BlockPos pos) {
		this.world = world;
		this.pos = pos;
		this.inputs = new InventoryBasic("Cartography", true, 2) {
			public void markDirty() {
				super.markDirty();
				ContainerCartographyTable.this.onCraftMatrixChanged(this);
			}
		};
		this.addSlotToContainer(new Slot(this.inputs, 0, 15, 15) {
			public boolean isItemValid(ItemStack stack) {
				return stack.getItem() == Items.FILLED_MAP;
			}
		});
		this.addSlotToContainer(new Slot(this.inputs, 1, 15, 52) {
			public boolean isItemValid(ItemStack stack) {
				return isAddition(stack);
			}
		});
		this.addSlotToContainer(new Slot(this.output, 0, 145, 39) {
			public boolean isItemValid(ItemStack stack) {
				return false;
			}

			public ItemStack func_190901_a(EntityPlayer player, ItemStack stack) {
				ContainerCartographyTable.this.inputs.decrStackSize(0, 1);
				ContainerCartographyTable.this.inputs.decrStackSize(1, 1);
				stack.getItem().onCreated(stack, player.world, player);
				long t = player.world.getTotalWorldTime();

				if (!player.world.isRemote && ContainerCartographyTable.this.lastSound != t) {
					player.world.playSound((EntityPlayer) null, ContainerCartographyTable.this.pos,
							AeroSounds.CARTOGRAPHY_TABLE_TAKE_RESULT, SoundCategory.BLOCKS, 1.0F, 1.0F);
					ContainerCartographyTable.this.lastSound = t;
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

	public static boolean isAddition(ItemStack stack) {
		Item i = stack.getItem();
		return i == Items.PAPER || i == Items.MAP || i == Item.getItemFromBlock(Blocks.GLASS_PANE);
	}

	public void onCraftMatrixChanged(IInventory inventoryIn) {
		super.onCraftMatrixChanged(inventoryIn);

		if (inventoryIn == this.inputs) {
			this.output.setInventorySlotContents(0, this.result());
			this.detectAndSendChanges();
		}
	}

	/** 1.20's CartographyTableMenu.setupResultSlot. */
	private ItemStack result() {
		ItemStack map = this.inputs.getStackInSlot(0), add = this.inputs.getStackInSlot(1);

		if (map.getItem() != Items.FILLED_MAP || add.func_190926_b()) {
			return ItemStack.field_190927_a;
		}

		MapData data = Items.FILLED_MAP.getMapData(map, this.world);

		if (data == null) {
			return ItemStack.field_190927_a;
		}

		ItemStack out;
		Item a = add.getItem();

		if (a == Items.PAPER && !data.locked && data.scale < 4) {
			out = map.copy();
			out.func_190920_e(1);
			out.setTagInfo("map_scale_direction", new net.minecraft.nbt.NBTTagInt(1));
		} else if (a == Item.getItemFromBlock(Blocks.GLASS_PANE) && !data.locked) {
			out = map.copy();
			out.func_190920_e(1);
			out.setTagInfo("map_to_lock", new net.minecraft.nbt.NBTTagByte((byte) 1));
		} else if (a == Items.MAP) {
			out = map.copy();
			out.func_190920_e(2);
		} else {
			return ItemStack.field_190927_a;
		}

		return out;
	}

	public void onContainerClosed(EntityPlayer playerIn) {
		super.onContainerClosed(playerIn);
		this.output.removeStackFromSlot(0);

		if (!this.world.isRemote) {
			this.func_193327_a(playerIn, this.world, this.inputs);
		}
	}

	public boolean canInteractWith(EntityPlayer playerIn) {
		return this.world.getBlockState(this.pos).getBlock() == AeroBlocks11.CARTOGRAPHY_TABLE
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

			if (index == 2) {
				stack.getItem().onCreated(stack, playerIn.world, playerIn);

				if (!this.mergeItemStack(stack, 3, 39, true)) {
					return ItemStack.field_190927_a;
				}

				slot.onSlotChange(stack, copy);
			} else if (index < 2) {
				if (!this.mergeItemStack(stack, 3, 39, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (stack.getItem() == Items.FILLED_MAP) {
				if (!this.mergeItemStack(stack, 0, 1, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (isAddition(stack)) {
				if (!this.mergeItemStack(stack, 1, 2, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (index < 30) {
				if (!this.mergeItemStack(stack, 30, 39, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (!this.mergeItemStack(stack, 3, 30, false)) {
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
