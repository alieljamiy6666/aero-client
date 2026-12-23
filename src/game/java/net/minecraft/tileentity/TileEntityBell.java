package net.minecraft.tileentity;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;

/**
 * Aero Client (Minecraft 1.20): the bell's swing (50 ticks after a ring, in the
 * direction it was hit) and whether redstone is powering it (1.20 keeps that
 * in the block; 1.12's 16 states are taken by attachment and facing).
 */
public class TileEntityBell extends TileEntity implements ITickable {
	public int ticks;
	public boolean shaking;
	public EnumFacing clickDirection = EnumFacing.NORTH;
	public boolean powered;

	public void update() {
		if (this.shaking) {
			++this.ticks;
		}

		if (this.ticks >= 50) {
			this.shaking = false;
			this.ticks = 0;
		}
	}

	public boolean receiveClientEvent(int id, int type) {
		if (id == 1) {
			this.clickDirection = EnumFacing.getFront(type);

			if (this.shaking) {
				this.ticks = 0;
			} else {
				this.shaking = true;
			}

			return true;
		}

		return super.receiveClientEvent(id, type);
	}

	public void readFromNBT(net.minecraft.nbt.NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.powered = compound.getBoolean("AeroPowered");
	}

	public net.minecraft.nbt.NBTTagCompound writeToNBT(net.minecraft.nbt.NBTTagCompound compound) {
		super.writeToNBT(compound);
		compound.setBoolean("AeroPowered", this.powered);
		return compound;
	}
}
