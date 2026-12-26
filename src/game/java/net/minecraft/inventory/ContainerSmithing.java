package net.minecraft.inventory;

import net.minecraft.block.AeroBlocks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.item.AeroSmithing;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Smithing Table's menu, laid out like 1.20's
 * SmithingMenu: template (slot 0), base item (1), addition (2), result (3),
 * then the player's inventory (4-30) and hotbar (31-39).
 */
public class ContainerSmithing extends Container {
	public static final int TEMPLATE = 0, BASE = 1, ADDITION = 2, RESULT = 3;
	private static final int INV_START = 4, INV_END = 31, HOTBAR_END = 40;

	public final IInventory inputs;
	private final InventoryCraftResult output = new InventoryCraftResult();
	private final World world;
	private final BlockPos pos;

	public ContainerSmithing(InventoryPlayer playerInventory, World worldIn) {
		this(playerInventory, worldIn, BlockPos.ORIGIN);
	}

	public ContainerSmithing(InventoryPlayer playerInventory, World worldIn, BlockPos posIn) {
		this.world = worldIn;
		this.pos = posIn;
		this.inputs = new InventoryBasic("Smithing", true, 3) {
			public void markDirty() {
				super.markDirty();
				ContainerSmithing.this.onCraftMatrixChanged(this);
			}
		};
		this.addSlotToContainer(new Slot(this.inputs, TEMPLATE, 8, 48) {
			public boolean isItemValid(ItemStack stack) {
				return AeroSmithing.isTemplate(stack);
			}
		});
		this.addSlotToContainer(new Slot(this.inputs, BASE, 26, 48) {
			public boolean isItemValid(ItemStack stack) {
				return AeroSmithing.isBase(stack);
			}
		});
		this.addSlotToContainer(new Slot(this.inputs, ADDITION, 44, 48) {
			public boolean isItemValid(ItemStack stack) {
				return AeroSmithing.isAddition(stack);
			}
		});
		this.addSlotToContainer(new Slot(this.output, 0, 98, 48) {
			public boolean isItemValid(ItemStack stack) {
				return false;
			}

			public boolean canTakeStack(EntityPlayer playerIn) {
				return this.getHasStack();
			}

			public ItemStack func_190901_a(EntityPlayer player, ItemStack stack) {
				stack.onCrafting(player.world, player, stack.func_190916_E());
				// Aero Client (Minecraft 1.20): recipe_crafted, for the trim advancements
				ItemStack template = ContainerSmithing.this.inputs.getStackInSlot(TEMPLATE);
				String tn = template.func_190926_b() ? "" : net.minecraft.item.Item.REGISTRY.getNameForObject(template.getItem()).getResourcePath();

				if (tn.endsWith("_armor_trim_smithing_template")) {
					net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "crafted:" + tn + "_smithing_trim");
				}

				ContainerSmithing.this.useUpInputs();

				if (!player.world.isRemote) {
					player.world.playSound((EntityPlayer) null, ContainerSmithing.this.pos,
							AeroSounds.SMITHING_TABLE_USE, SoundCategory.BLOCKS, 1.0F,
							player.world.rand.nextFloat() * 0.1F + 0.9F);
				}

				return stack;
			}
		});

		for (int i = 0; i < 3; ++i) {
			for (int j = 0; j < 9; ++j) {
				this.addSlotToContainer(new Slot(playerInventory, j + i * 9 + 9, 8 + j * 18, 84 + i * 18));
			}
		}

		for (int k = 0; k < 9; ++k) {
			this.addSlotToContainer(new Slot(playerInventory, k, 8 + k * 18, 142));
		}
	}

	private void useUpInputs() {
		for (int i = 0; i < 3; ++i) {
			ItemStack s = this.inputs.getStackInSlot(i);

			if (!s.func_190926_b()) {
				s.func_190918_g(1);
				this.inputs.setInventorySlotContents(i, s.func_190926_b() ? ItemStack.field_190927_a : s);
			}
		}
	}

	public void onCraftMatrixChanged(IInventory inventoryIn) {
		super.onCraftMatrixChanged(inventoryIn);

		if (inventoryIn == this.inputs) {
			this.output.setInventorySlotContents(0, AeroSmithing.result(this.inputs.getStackInSlot(TEMPLATE),
					this.inputs.getStackInSlot(BASE), this.inputs.getStackInSlot(ADDITION)));
		}
	}

	/** 1.20's red "X" over the arrow: all three inputs are there, but they make nothing. */
	public boolean hasRecipeError() {
		return !this.inputs.getStackInSlot(TEMPLATE).func_190926_b()
				&& !this.inputs.getStackInSlot(BASE).func_190926_b()
				&& !this.inputs.getStackInSlot(ADDITION).func_190926_b()
				&& this.output.getStackInSlot(0).func_190926_b();
	}

	public ItemStack getResult() {
		return this.output.getStackInSlot(0);
	}

	public void onContainerClosed(EntityPlayer playerIn) {
		super.onContainerClosed(playerIn);

		if (!this.world.isRemote) {
			this.func_193327_a(playerIn, this.world, this.inputs);
		}
	}

	public boolean canInteractWith(EntityPlayer playerIn) {
		if (this.world.getBlockState(this.pos).getBlock() != AeroBlocks.SMITHING_TABLE) {
			return false;
		}

		return playerIn.getDistanceSq((double) this.pos.getX() + 0.5D, (double) this.pos.getY() + 0.5D,
				(double) this.pos.getZ() + 0.5D) <= 64.0D;
	}

	/** Where shift-clicking an inventory item sends it: the first input slot that takes it. */
	private int inputSlotFor(ItemStack stack) {
		if (AeroSmithing.isTemplate(stack)) {
			return TEMPLATE;
		} else if (AeroSmithing.isBase(stack)) {
			return BASE;
		} else if (AeroSmithing.isAddition(stack)) {
			return ADDITION;
		}

		return -1;
	}

	public ItemStack transferStackInSlot(EntityPlayer playerIn, int index) {
		ItemStack copy = ItemStack.field_190927_a;
		Slot slot = this.inventorySlots.get(index);

		if (slot != null && slot.getHasStack()) {
			ItemStack stack = slot.getStack();
			copy = stack.copy();

			if (index == RESULT) {
				if (!this.mergeItemStack(stack, INV_START, HOTBAR_END, true)) {
					return ItemStack.field_190927_a;
				}

				slot.onSlotChange(stack, copy);
			} else if (index < RESULT) {
				if (!this.mergeItemStack(stack, INV_START, HOTBAR_END, false)) {
					return ItemStack.field_190927_a;
				}
			} else {
				int target = this.inputSlotFor(stack);

				if (target >= 0 && this.mergeItemStack(stack, target, target + 1, false)) {
					// moved into the smithing slots
				} else if (index < INV_END) {
					if (!this.mergeItemStack(stack, INV_END, HOTBAR_END, false)) {
						return ItemStack.field_190927_a;
					}
				} else if (!this.mergeItemStack(stack, INV_START, INV_END, false)) {
					return ItemStack.field_190927_a;
				}
			}

			if (stack.func_190926_b()) {
				slot.putStack(ItemStack.field_190927_a);
			} else {
				slot.onSlotChanged();
			}

			if (stack.func_190916_E() == copy.func_190916_E()) {
				return ItemStack.field_190927_a;
			}

			slot.func_190901_a(playerIn, stack);
		}

		return copy;
	}

	public boolean canMergeSlot(ItemStack stack, Slot slotIn) {
		return slotIn.inventory != this.output && super.canMergeSlot(stack, slotIn);
	}
}
