package net.minecraft.inventory;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.block.AeroBlocks11;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the grindstone. Takes the enchantments (but
 * not curses) off an item and gives some experience back, or joins two of
 * the same item with 1.20's 5% repair bonus. Slots: inputs 0-1, result 2,
 * inventory 3-29, hotbar 30-38.
 */
public class ContainerGrindstone extends Container {
	private final World world;
	private final BlockPos pos;
	public final IInventory inputs;
	private final InventoryCraftResult output = new InventoryCraftResult();

	public ContainerGrindstone(InventoryPlayer inv, World world) {
		this(inv, world, BlockPos.ORIGIN);
	}

	public ContainerGrindstone(InventoryPlayer inv, World world, BlockPos pos) {
		this.world = world;
		this.pos = pos;
		this.inputs = new InventoryBasic("Grindstone", true, 2) {
			public void markDirty() {
				super.markDirty();
				ContainerGrindstone.this.onCraftMatrixChanged(this);
			}
		};
		this.addSlotToContainer(new Slot(this.inputs, 0, 49, 19) {
			public boolean isItemValid(ItemStack stack) {
				return ContainerGrindstone.accepts(stack);
			}
		});
		this.addSlotToContainer(new Slot(this.inputs, 1, 49, 40) {
			public boolean isItemValid(ItemStack stack) {
				return ContainerGrindstone.accepts(stack);
			}
		});
		this.addSlotToContainer(new Slot(this.output, 0, 129, 34) {
			public boolean isItemValid(ItemStack stack) {
				return false;
			}

			public ItemStack func_190901_a(EntityPlayer player, ItemStack stack) {
				if (!player.world.isRemote) {
					int xp = ContainerGrindstone.this.experience(player.world);

					while (xp > 0) {
						int orb = EntityXPOrb.getXPSplit(xp);
						xp -= orb;
						player.world.spawnEntityInWorld(new EntityXPOrb(player.world, ContainerGrindstone.this.pos.getX() + 0.5D,
								ContainerGrindstone.this.pos.getY() + 0.5D, ContainerGrindstone.this.pos.getZ() + 0.5D, orb));
					}

					player.world.playSound((EntityPlayer) null, ContainerGrindstone.this.pos, AeroSounds.GRINDSTONE_USE,
							SoundCategory.BLOCKS, 1.0F, 1.0F);
				}

				ContainerGrindstone.this.inputs.setInventorySlotContents(0, ItemStack.field_190927_a);
				ContainerGrindstone.this.inputs.setInventorySlotContents(1, ItemStack.field_190927_a);
				return stack;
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

	public static boolean accepts(ItemStack stack) {
		return stack.isItemStackDamageable() || stack.getItem() == Items.ENCHANTED_BOOK || stack.isItemEnchanted();
	}

	/** 1.20: half to all of the non-curse enchantments' minimum costs. */
	private int experience(World world) {
		int i = xpOf(this.inputs.getStackInSlot(0)) + xpOf(this.inputs.getStackInSlot(1));

		if (i > 0) {
			int j = (int) Math.ceil(i / 2.0D);
			return j + world.rand.nextInt(j);
		}

		return 0;
	}

	private static int xpOf(ItemStack stack) {
		int i = 0;

		for (Map.Entry<Enchantment, Integer> e : EnchantmentHelper.getEnchantments(stack).entrySet()) {
			if (!e.getKey().func_190936_d()) {
				i += e.getKey().getMinEnchantability(e.getValue().intValue());
			}
		}

		return i;
	}

	public void onCraftMatrixChanged(IInventory inventoryIn) {
		super.onCraftMatrixChanged(inventoryIn);

		if (inventoryIn == this.inputs) {
			this.output.setInventorySlotContents(0, this.result());
			this.detectAndSendChanges();
		}
	}

	/** 1.20's GrindstoneMenu.createResult. */
	private ItemStack result() {
		ItemStack a = this.inputs.getStackInSlot(0), b = this.inputs.getStackInSlot(1);
		boolean any = !a.func_190926_b() || !b.func_190926_b();
		boolean both = !a.func_190926_b() && !b.func_190926_b();

		if (!any) {
			return ItemStack.field_190927_a;
		}

		boolean plain = !a.func_190926_b() && a.getItem() != Items.ENCHANTED_BOOK && !a.isItemEnchanted()
				|| !b.func_190926_b() && b.getItem() != Items.ENCHANTED_BOOK && !b.isItemEnchanted();

		if (a.func_190916_E() > 1 || b.func_190916_E() > 1 || !both && plain) {
			return ItemStack.field_190927_a;
		}

		int count = 1;
		int damage;
		ItemStack base;

		if (both) {
			if (a.getItem() != b.getItem()) {
				return ItemStack.field_190927_a;
			}

			int max = a.getMaxDamage();
			int sum = (max - a.getItemDamage()) + (max - b.getItemDamage()) + max * 5 / 100;
			damage = Math.max(max - sum, 0);
			base = mergeCurses(a, b);

			if (!base.isItemStackDamageable()) {
				if (!ItemStack.areItemStacksEqual(a, b)) {
					return ItemStack.field_190927_a;
				}

				count = 2;
			}
		} else {
			base = a.func_190926_b() ? b : a;
			damage = base.getItemDamage();
		}

		return removeNonCurses(base, damage, count);
	}

	private static ItemStack mergeCurses(ItemStack a, ItemStack b) {
		ItemStack c = a.copy();
		Map<Enchantment, Integer> map = EnchantmentHelper.getEnchantments(c);

		for (Map.Entry<Enchantment, Integer> e : EnchantmentHelper.getEnchantments(b).entrySet()) {
			if (!e.getKey().func_190936_d() || !map.containsKey(e.getKey())) {
				map.put(e.getKey(), e.getValue());
			}
		}

		setEnchantments(map, c);
		return c;
	}

	private static ItemStack removeNonCurses(ItemStack stack, int damage, int count) {
		ItemStack c = stack.copy();
		c.func_190920_e(count);
		Map<Enchantment, Integer> curses = new LinkedHashMap<Enchantment, Integer>();

		for (Map.Entry<Enchantment, Integer> e : EnchantmentHelper.getEnchantments(stack).entrySet()) {
			if (e.getKey().func_190936_d()) {
				curses.put(e.getKey(), e.getValue());
			}
		}

		if (c.isItemStackDamageable()) {
			c.setItemDamage(damage);
		}

		setEnchantments(curses, c);
		c.setRepairCost(0);

		if (c.getItem() == Items.ENCHANTED_BOOK && curses.isEmpty()) {
			ItemStack book = new ItemStack(Items.BOOK);

			if (stack.hasDisplayName()) {
				book.setStackDisplayName(stack.getDisplayName());
			}

			return book;
		}

		for (int k = 0; k < curses.size(); ++k) {
			c.setRepairCost(c.getRepairCost() * 2 + 1);
		}

		return c;
	}

	private static void setEnchantments(Map<Enchantment, Integer> map, ItemStack c) {
		if (c.hasTagCompound()) {
			c.getTagCompound().removeTag("ench");
			c.getTagCompound().removeTag("StoredEnchantments");
		}

		if (!map.isEmpty()) {
			EnchantmentHelper.setEnchantments(map, c);
		}
	}

	public void onContainerClosed(EntityPlayer playerIn) {
		super.onContainerClosed(playerIn);

		if (!this.world.isRemote) {
			this.func_193327_a(playerIn, this.world, this.inputs);
		}
	}

	public boolean canInteractWith(EntityPlayer playerIn) {
		return this.world.getBlockState(this.pos).getBlock() == AeroBlocks11.GRINDSTONE
				&& playerIn.getDistanceSq(this.pos.getX() + 0.5D, this.pos.getY() + 0.5D, this.pos.getZ() + 0.5D) <= 64.0D;
	}

	public boolean hasError() {
		return (this.getSlot(0).getHasStack() || this.getSlot(1).getHasStack()) && !this.getSlot(2).getHasStack();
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
				if (!this.mergeItemStack(stack, 3, 39, true)) {
					return ItemStack.field_190927_a;
				}

				slot.onSlotChange(stack, copy);
			} else if (index < 2) {
				if (!this.mergeItemStack(stack, 3, 39, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (accepts(stack) && (!this.getSlot(0).getHasStack() || !this.getSlot(1).getHasStack())) {
				if (!this.mergeItemStack(stack, 0, 2, false)) {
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
}
