package net.minecraft.tileentity;

import net.minecraft.block.BlockSculkSensor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.AeroVibrations;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): what a sculk sensor keeps: its redstone power,
 * the frequency of the last vibration it heard, and the vibration on its way to
 * it.
 */
public class TileEntitySculkSensor extends TileEntity implements ITickable, AeroVibrations.Listener {
	public static final int RANGE = 8;
	public int power;
	public int lastFrequency;
	private AeroVibrations.Travelling travelling;

	public void update() {
		if (this.world != null && !this.world.isRemote) {
			this.travelling = AeroVibrations.tick(this.world, this, this.travelling);
		}
	}

	/** Aero Client (Minecraft 1.20): Sneak 100. */
	public boolean aeroCanTriggerAvoidVibration() {
		return true;
	}

	public Vec3d aeroListenPos() {
		return new Vec3d(this.pos.getX() + 0.5D, this.pos.getY() + 0.5D, this.pos.getZ() + 0.5D);
	}

	public int aeroListenRange() {
		IBlockState s = this.world == null ? null : this.world.getBlockState(this.pos);
		return s != null && s.getBlock() instanceof BlockSculkSensor ? ((BlockSculkSensor) s.getBlock()).listenRange() : RANGE;
	}

	public boolean aeroCanHear(World world, AeroVibrations.Event e) {
		if (e.frequency <= 0) {
			return false;
		}

		// (not its own placing or breaking)
		if (e.pos.equals(this.pos)
				&& (e.frequency == AeroVibrations.BLOCK_DESTROY || e.frequency == AeroVibrations.BLOCK_PLACE)) {
			return false;
		}

		IBlockState s = world.getBlockState(this.pos);
		return BlockSculkSensor.phase(s) == BlockSculkSensor.Phase.INACTIVE && s.getBlock() instanceof BlockSculkSensor
				&& ((BlockSculkSensor) s.getBlock()).hearsFrequency(world, this.pos, s, e.frequency);
	}

	public void aeroHear(World world, AeroVibrations.Event e, float distance) {
		IBlockState s = world.getBlockState(this.pos);

		if (s.getBlock() instanceof BlockSculkSensor && BlockSculkSensor.phase(s) == BlockSculkSensor.Phase.INACTIVE) {
			((BlockSculkSensor) s.getBlock()).activate(e.source, world, this.pos, s,
					AeroVibrations.power(distance, ((BlockSculkSensor) s.getBlock()).listenRange()), e.frequency);
		}
	}

	/** Something stepped on it: a step vibration on its way at once. */
	public void forceStep(World world, Entity entity) {
		IBlockState s = world.getBlockState(this.pos);

		if (s.getBlock() instanceof BlockSculkSensor
				&& !((BlockSculkSensor) s.getBlock()).hearsFrequency(world, this.pos, s, AeroVibrations.STEP)) {
			return; // (a calibrated sensor tuned to another frequency)
		}

		if (this.travelling == null) {
			this.travelling = AeroVibrations.force(world, this, entity.posX, entity.posY, entity.posZ,
					AeroVibrations.STEP, entity);
		}
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.power = compound.getInteger("AeroPower");
		this.lastFrequency = compound.getInteger("last_vibration_frequency");
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		compound.setInteger("AeroPower", this.power);
		compound.setInteger("last_vibration_frequency", this.lastFrequency);
		return compound;
	}
}
