package net.minecraft.tileentity;

import net.minecraft.block.BlockBarrel;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;

/**
 * Aero Client (Minecraft 1.20): the barrel's 27 slots. It opens (its lid
 * shows open) while someone looks inside, with 1.20's sounds.
 */
public class TileEntityBarrel extends TileEntityLockableLoot {
	private NonNullList<ItemStack> stacks = NonNullList.<ItemStack>func_191197_a(27, ItemStack.field_190927_a);
	private int viewers;

	public int getSizeInventory() {
		return 27;
	}

	public boolean func_191420_l() {
		for (ItemStack s : this.stacks) {
			if (!s.func_190926_b()) {
				return false;
			}
		}

		return true;
	}

	public String getName() {
		return this.hasCustomName() ? this.field_190577_o : "container.barrel";
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.stacks = NonNullList.<ItemStack>func_191197_a(this.getSizeInventory(), ItemStack.field_190927_a);

		if (!this.checkLootAndRead(compound)) {
			ItemStackHelper.func_191283_b(compound, this.stacks);
		}

		if (compound.hasKey("CustomName", 8)) {
			this.field_190577_o = compound.getString("CustomName");
		}
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);

		if (!this.checkLootAndWrite(compound)) {
			ItemStackHelper.func_191282_a(compound, this.stacks);
		}

		if (this.hasCustomName()) {
			compound.setString("CustomName", this.field_190577_o);
		}

		return compound;
	}

	public int getInventoryStackLimit() {
		return 64;
	}

	public String getGuiID() {
		return "minecraft:chest";
	}

	public Container createContainer(InventoryPlayer playerInventory, EntityPlayer playerIn) {
		this.fillWithLoot(playerIn);
		return new ContainerChest(playerInventory, this, playerIn);
	}

	protected NonNullList<ItemStack> func_190576_q() {
		return this.stacks;
	}

	public void openInventory(EntityPlayer player) {
		if (player.isSpectator() || this.world == null || this.world.isRemote) {
			return;
		}

		if (this.viewers++ == 0) {
			net.minecraft.world.AeroVibrations.emit(this.world, this.pos, net.minecraft.world.AeroVibrations.CONTAINER_OPEN, player, null);
			this.setOpen(true);
		}
	}

	public void closeInventory(EntityPlayer player) {
		if (player.isSpectator() || this.world == null || this.world.isRemote) {
			return;
		}

		if (this.viewers > 0 && --this.viewers == 0) {
			net.minecraft.world.AeroVibrations.emit(this.world, this.pos, net.minecraft.world.AeroVibrations.CONTAINER_CLOSE, player, null);
			this.setOpen(false);
		}
	}

	private void setOpen(boolean open) {
		IBlockState state = this.world.getBlockState(this.pos);

		if (!(state.getBlock() instanceof BlockBarrel)) {
			return;
		}

		EnumFacing f = state.getValue(BlockBarrel.FACING);
		double x = this.pos.getX() + 0.5D + f.getFrontOffsetX() / 2.0D;
		double y = this.pos.getY() + 0.5D + f.getFrontOffsetY() / 2.0D;
		double z = this.pos.getZ() + 0.5D + f.getFrontOffsetZ() / 2.0D;
		this.world.playSound((EntityPlayer) null, x, y, z, open ? AeroSounds.BARREL_OPEN : AeroSounds.BARREL_CLOSE,
				SoundCategory.BLOCKS, 0.5F, this.world.rand.nextFloat() * 0.1F + 0.9F);
		this.world.setBlockState(this.pos, state.withProperty(BlockBarrel.OPEN, Boolean.valueOf(open)), 3);
	}
}
