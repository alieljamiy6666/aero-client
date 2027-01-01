package net.minecraft.tileentity;

import javax.annotation.Nullable;

import net.minecraft.block.BlockCampfire;
import net.minecraft.block.state.IBlockState;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ITickable;
import net.minecraft.util.NonNullList;

/**
 * Aero Client (Minecraft 1.20): what's cooking on a campfire (1.20's
 * CampfireBlockEntity). Up to 4 raw foods, each cooked in 30 seconds while
 * the campfire burns, then dropped; an unlit campfire slowly loses the
 * progress. The client draws the food (TileEntityCampfireRenderer) and the
 * smoke.
 */
public class TileEntityCampfire extends TileEntityAero implements ITickable {
	public static final int COOK_TIME = 600;
	private final NonNullList<ItemStack> items = NonNullList.<ItemStack>func_191197_a(4, ItemStack.field_190927_a);
	private final int[] cookingProgress = new int[4];
	private final int[] cookingTime = new int[4];

	public NonNullList<ItemStack> getItems() {
		return this.items;
	}

	/** What a raw food cooks into on a campfire (1.20 cooks the same foods as the furnace), or empty. */
	public static ItemStack cookResult(ItemStack raw) {
		// Aero Client (Minecraft 1.20 batch 18): the world's data pack campfire recipes first (any item)
		net.minecraft.item.crafting.AeroPackRecipes.Cooking pack = net.minecraft.item.crafting.AeroPackRecipes.cooking("campfire_cooking", raw);

		if (pack != null) {
			return pack.out;
		}

		if (raw.func_190926_b() || !(raw.getItem() instanceof ItemFood)) {
			return ItemStack.field_190927_a;
		}

		ItemStack out = FurnaceRecipes.instance().aeroOwnResult(raw);
		return out.getItem() instanceof ItemFood ? out : ItemStack.field_190927_a;
	}

	/** How long an item cooks here: a data pack recipe's time, or 1.20's 30 seconds (batch 18). */
	public static int cookTime(ItemStack raw) {
		net.minecraft.item.crafting.AeroPackRecipes.Cooking pack = net.minecraft.item.crafting.AeroPackRecipes.cooking("campfire_cooking", raw);
		return pack != null ? pack.time : COOK_TIME;
	}

	/** Puts one of the food on a free spot; false if it's full. */
	public boolean placeFood(ItemStack food, int time) {
		for (int i = 0; i < this.items.size(); ++i) {
			if (this.items.get(i).func_190926_b()) {
				this.cookingTime[i] = time;
				this.cookingProgress[i] = 0;
				this.items.set(i, food.splitStack(1));
				this.sync();
				return true;
			}
		}

		return false;
	}

	public void update() {
		if (this.world == null) {
			return;
		}

		IBlockState state = this.world.getBlockState(this.pos);

		if (!(state.getBlock() instanceof BlockCampfire)) {
			return;
		}

		boolean lit = ((Boolean) state.getValue(BlockCampfire.LIT)).booleanValue();

		if (this.world.isRemote) {
			if (lit) {
				this.particleTick(state);
			}

			return;
		}

		boolean changed = false;

		for (int i = 0; i < this.items.size(); ++i) {
			ItemStack stack = this.items.get(i);

			if (stack.func_190926_b()) {
				continue;
			}

			if (lit) {
				changed = true;
				++this.cookingProgress[i];

				if (this.cookingProgress[i] >= this.cookingTime[i]) {
					ItemStack cooked = cookResult(stack);
					ItemStack drop = cooked.func_190926_b() ? stack : cooked.copy();
					drop.func_190920_e(1);
					InventoryHelper.spawnItemStack(this.world, this.pos.getX(), this.pos.getY(), this.pos.getZ(), drop);
					this.items.set(i, ItemStack.field_190927_a);
					this.sync();
				}
			} else if (this.cookingProgress[i] > 0) {
				changed = true;
				this.cookingProgress[i] = Math.max(0, this.cookingProgress[i] - 2);
			}
		}

		if (changed) {
			this.markDirty();
		}
	}

	/** 1.20's CampfireBlockEntity.particleTick: the smoke column, and smoke from the food. */
	private void particleTick(IBlockState state) {
		if (this.world.rand.nextFloat() < 0.11F) {
			for (int j = 0; j < this.world.rand.nextInt(2) + 2; ++j) {
				BlockCampfire.makeSmoke(this.world, this.pos,
						((Boolean) state.getValue(BlockCampfire.SIGNAL_FIRE)).booleanValue(), false);
			}
		}

		int facing = ((EnumFacing) state.getValue(BlockCampfire.FACING)).getHorizontalIndex();

		for (int i = 0; i < this.items.size(); ++i) {
			if (!this.items.get(i).func_190926_b() && this.world.rand.nextFloat() < 0.2F) {
				EnumFacing d = EnumFacing.getHorizontal((i + facing) & 3);
				EnumFacing cw = d.rotateY();
				double x = this.pos.getX() + 0.5D - d.getFrontOffsetX() * 0.3125D + cw.getFrontOffsetX() * 0.3125D;
				double y = this.pos.getY() + 0.5D;
				double z = this.pos.getZ() + 0.5D - d.getFrontOffsetZ() * 0.3125D + cw.getFrontOffsetZ() * 0.3125D;

				for (int k = 0; k < 4; ++k) {
					this.world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0.0D, 5.0E-4D, 0.0D, new int[0]);
				}
			}
		}
	}

	/** Drops whatever is on it (when it's broken). */
	public void dropAll() {
		for (int i = 0; i < this.items.size(); ++i) {
			if (!this.items.get(i).func_190926_b()) {
				InventoryHelper.spawnItemStack(this.world, this.pos.getX(), this.pos.getY(), this.pos.getZ(),
						this.items.get(i));
				this.items.set(i, ItemStack.field_190927_a);
			}
		}
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);

		for (int i = 0; i < this.items.size(); ++i) {
			this.items.set(i, ItemStack.field_190927_a);
		}

		NBTTagList list = compound.getTagList("Items", 10);

		for (int i = 0; i < list.tagCount(); ++i) {
			NBTTagCompound t = list.getCompoundTagAt(i);
			int slot = t.getByte("Slot") & 255;

			if (slot < this.items.size()) {
				this.items.set(slot, new ItemStack(t));
			}
		}

		int[] progress = compound.getIntArray("CookingTimes");
		int[] total = compound.getIntArray("CookingTotalTimes");

		for (int i = 0; i < 4; ++i) {
			this.cookingProgress[i] = i < progress.length ? progress[i] : 0;
			this.cookingTime[i] = i < total.length ? total[i] : COOK_TIME;
		}
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		NBTTagList list = new NBTTagList();

		for (int i = 0; i < this.items.size(); ++i) {
			if (!this.items.get(i).func_190926_b()) {
				NBTTagCompound t = new NBTTagCompound();
				t.setByte("Slot", (byte) i);
				this.items.get(i).writeToNBT(t);
				list.appendTag(t);
			}
		}

		compound.setTag("Items", list);
		compound.setIntArray("CookingTimes", this.cookingProgress.clone());
		compound.setIntArray("CookingTotalTimes", this.cookingTime.clone());
		return compound;
	}

	@Nullable
	public ItemStack getItem(int slot) {
		return this.items.get(slot);
	}
}
