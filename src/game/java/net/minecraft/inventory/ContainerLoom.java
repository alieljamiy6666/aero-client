package net.minecraft.inventory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.block.AeroBlocks11;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAeroDye;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.BannerPattern;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the loom. Banner (slot 0), dye (1), banner
 * pattern (2), result (3); inventory 4-30, hotbar 31-39. Without a banner
 * pattern it offers 1.20's 34 plain patterns; a banner pattern item offers its
 * own (and isn't used up). A banner takes 6 patterns at most.
 */
public class ContainerLoom extends Container {
	/** 1.20's #no_item_required patterns, in the loom's order. */
	public static final BannerPattern[] PLAIN = { BannerPattern.SQUARE_BOTTOM_LEFT, BannerPattern.SQUARE_BOTTOM_RIGHT,
			BannerPattern.SQUARE_TOP_LEFT, BannerPattern.SQUARE_TOP_RIGHT, BannerPattern.STRIPE_BOTTOM,
			BannerPattern.STRIPE_TOP, BannerPattern.STRIPE_LEFT, BannerPattern.STRIPE_RIGHT, BannerPattern.STRIPE_CENTER,
			BannerPattern.STRIPE_MIDDLE, BannerPattern.STRIPE_DOWNRIGHT, BannerPattern.STRIPE_DOWNLEFT,
			BannerPattern.STRIPE_SMALL, BannerPattern.CROSS, BannerPattern.STRAIGHT_CROSS, BannerPattern.TRIANGLE_BOTTOM,
			BannerPattern.TRIANGLE_TOP, BannerPattern.TRIANGLES_BOTTOM, BannerPattern.TRIANGLES_TOP,
			BannerPattern.DIAGONAL_LEFT, BannerPattern.DIAGONAL_RIGHT, BannerPattern.DIAGONAL_LEFT_MIRROR,
			BannerPattern.DIAGONAL_RIGHT_MIRROR, BannerPattern.CIRCLE_MIDDLE, BannerPattern.RHOMBUS_MIDDLE,
			BannerPattern.HALF_VERTICAL, BannerPattern.HALF_HORIZONTAL, BannerPattern.HALF_VERTICAL_MIRROR,
			BannerPattern.HALF_HORIZONTAL_MIRROR, BannerPattern.BORDER, BannerPattern.CURLY_BORDER,
			BannerPattern.GRADIENT, BannerPattern.GRADIENT_UP, BannerPattern.BRICKS };

	private final World world;
	private final BlockPos pos;
	public final IInventory inputs;
	private final InventoryCraftResult output = new InventoryCraftResult();
	private List<BannerPattern> selectable = new ArrayList<BannerPattern>();
	private int selected = -1, sentSelected = -2;
	private long lastSound;

	public ContainerLoom(InventoryPlayer inv, World world) {
		this(inv, world, BlockPos.ORIGIN);
	}

	public ContainerLoom(InventoryPlayer inv, World world, BlockPos pos) {
		this.world = world;
		this.pos = pos;
		this.inputs = new InventoryBasic("Loom", true, 3) {
			public void markDirty() {
				super.markDirty();
				ContainerLoom.this.onCraftMatrixChanged(this);
			}
		};
		this.addSlotToContainer(new Slot(this.inputs, 0, 13, 26) {
			public boolean isItemValid(ItemStack stack) {
				return stack.getItem() instanceof ItemBanner;
			}
		});
		this.addSlotToContainer(new Slot(this.inputs, 1, 33, 26) {
			public boolean isItemValid(ItemStack stack) {
				return dyeColor(stack) != null;
			}
		});
		this.addSlotToContainer(new Slot(this.inputs, 2, 23, 45) {
			public boolean isItemValid(ItemStack stack) {
				return patternOf(stack) != null;
			}
		});
		this.addSlotToContainer(new Slot(this.output, 0, 143, 58) {
			public boolean isItemValid(ItemStack stack) {
				return false;
			}

			public ItemStack func_190901_a(EntityPlayer player, ItemStack stack) {
				ContainerLoom.this.inputs.decrStackSize(0, 1);
				ContainerLoom.this.inputs.decrStackSize(1, 1);

				if (ContainerLoom.this.inputs.getStackInSlot(0).func_190926_b()
						|| ContainerLoom.this.inputs.getStackInSlot(1).func_190926_b()) {
					ContainerLoom.this.selected = -1;
				}

				long t = player.world.getTotalWorldTime();

				if (!player.world.isRemote && ContainerLoom.this.lastSound != t) {
					player.world.playSound((EntityPlayer) null, ContainerLoom.this.pos, AeroSounds.LOOM_TAKE_RESULT,
							SoundCategory.BLOCKS, 1.0F, 1.0F);
					ContainerLoom.this.lastSound = t;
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

	/** The color of a dye item (1.12's dyes and 1.20's separate ones), or null. */
	public static EnumDyeColor dyeColor(ItemStack stack) {
		if (stack.getItem() == Items.DYE) {
			return EnumDyeColor.byDyeDamage(stack.getMetadata());
		}

		return stack.getItem() instanceof ItemAeroDye ? ((ItemAeroDye) stack.getItem()).color : null;
	}

	/** The pattern a banner pattern item gives, or null. */
	public static BannerPattern patternOf(ItemStack stack) {
		Item i = stack.getItem();

		if (i == null || stack.func_190926_b()) {
			return null;
		} else if (i == AeroItems.FLOWER_BANNER_PATTERN) {
			return BannerPattern.FLOWER;
		} else if (i == AeroItems.CREEPER_BANNER_PATTERN) {
			return BannerPattern.CREEPER;
		} else if (i == AeroItems.SKULL_BANNER_PATTERN) {
			return BannerPattern.SKULL;
		} else if (i == AeroItems.MOJANG_BANNER_PATTERN) {
			return BannerPattern.MOJANG;
		} else if (i == AeroItems.GLOBE_BANNER_PATTERN) {
			return BannerPattern.GLOBE;
		} else if (i == AeroItems.PIGLIN_BANNER_PATTERN) {
			return BannerPattern.PIGLIN;
		}

		return null;
	}

	public List<BannerPattern> getSelectable() {
		return this.selectable;
	}

	public int getSelected() {
		return this.selected;
	}

	public ItemStack getResult() {
		return this.output.getStackInSlot(0);
	}

	/** 1.20's "the banner has 6 patterns already" warning. */
	public boolean hasMaxPatterns() {
		ItemStack b = this.inputs.getStackInSlot(0);
		return !b.func_190926_b() && TileEntityBanner.getPatterns(b) >= 6;
	}

	public void onCraftMatrixChanged(IInventory inventoryIn) {
		super.onCraftMatrixChanged(inventoryIn);

		if (inventoryIn == this.inputs) {
			this.update();
		}
	}

	private void update() {
		ItemStack banner = this.inputs.getStackInSlot(0), dye = this.inputs.getStackInSlot(1),
				pattern = this.inputs.getStackInSlot(2);

		if (banner.func_190926_b() || dye.func_190926_b()) {
			this.output.setInventorySlotContents(0, ItemStack.field_190927_a);
			this.selectable = new ArrayList<BannerPattern>();
			this.selected = -1;
			return;
		}

		BannerPattern old = this.selected >= 0 && this.selected < this.selectable.size() ? this.selectable.get(this.selected)
				: null;
		BannerPattern item = patternOf(pattern);
		this.selectable = item != null ? Collections.singletonList(item) : java.util.Arrays.asList(PLAIN);
		BannerPattern use;

		if (this.selectable.size() == 1) {
			use = this.selectable.get(0);
			this.selected = 0;
		} else if (old == null) {
			use = null;
			this.selected = -1;
		} else {
			int j = this.selectable.indexOf(old);
			this.selected = j;
			use = j >= 0 ? old : null;
		}

		if (use != null && !this.hasMaxPatterns()) {
			this.output.setInventorySlotContents(0, result(banner, dye, use));
		} else {
			if (use != null) {
				this.selected = -1;
			}

			this.output.setInventorySlotContents(0, ItemStack.field_190927_a);
		}

		this.detectAndSendChanges();
	}

	private static ItemStack result(ItemStack banner, ItemStack dye, BannerPattern pattern) {
		ItemStack r = banner.copy();
		r.func_190920_e(1);
		NBTTagCompound be = r.func_190925_c("BlockEntityTag");
		NBTTagList list = be.hasKey("Patterns", 9) ? be.getTagList("Patterns", 10) : new NBTTagList();
		NBTTagCompound p = new NBTTagCompound();
		p.setString("Pattern", pattern.func_190993_b());
		p.setInteger("Color", dyeColor(dye).getDyeDamage());
		list.appendTag(p);
		be.setTag("Patterns", list);
		return r;
	}

	public boolean enchantItem(EntityPlayer playerIn, int id) {
		if (id >= 0 && id < this.selectable.size()) {
			this.selected = id;
			ItemStack banner = this.inputs.getStackInSlot(0), dye = this.inputs.getStackInSlot(1);

			if (!banner.func_190926_b() && !dye.func_190926_b() && !this.hasMaxPatterns()) {
				this.output.setInventorySlotContents(0, result(banner, dye, this.selectable.get(id)));
			}

			this.detectAndSendChanges();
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

		if (!this.world.isRemote) {
			this.func_193327_a(playerIn, this.world, this.inputs);
		}
	}

	public boolean canInteractWith(EntityPlayer playerIn) {
		return this.world.getBlockState(this.pos).getBlock() == AeroBlocks11.LOOM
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

			if (index == 3) {
				if (!this.mergeItemStack(stack, 4, 40, true)) {
					return ItemStack.field_190927_a;
				}

				slot.onSlotChange(stack, copy);
			} else if (index < 3) {
				if (!this.mergeItemStack(stack, 4, 40, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (stack.getItem() instanceof ItemBanner) {
				if (!this.mergeItemStack(stack, 0, 1, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (dyeColor(stack) != null) {
				if (!this.mergeItemStack(stack, 1, 2, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (patternOf(stack) != null) {
				if (!this.mergeItemStack(stack, 2, 3, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (index < 31) {
				if (!this.mergeItemStack(stack, 31, 40, false)) {
					return ItemStack.field_190927_a;
				}
			} else if (!this.mergeItemStack(stack, 4, 31, false)) {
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
