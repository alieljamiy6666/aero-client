package net.minecraft.entity.item;

import net.minecraft.block.BlockCushion;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (26.3 backport): the invisible seat a player rides while
 * sitting on a {@link BlockCushion}. It is never saved, can't be hit or
 * pushed, and removes itself as soon as nobody is sitting on it or the
 * cushion under it is gone.
 */
public class EntityCushionSeat extends Entity {
	/** Seat height above the cushion block's bottom. */
	public static final double SEAT_Y = 0.0D;

	public EntityCushionSeat(World worldIn) {
		super(worldIn);
		this.setSize(0.25F, 0.25F);
		this.noClip = true;
	}

	public EntityCushionSeat(World worldIn, double x, double y, double z) {
		this(worldIn);
		this.setPosition(x, y, z);
		this.prevPosX = x;
		this.prevPosY = y;
		this.prevPosZ = z;
	}

	protected void entityInit() {
	}

	public void onUpdate() {
		super.onUpdate();

		if (!this.world.isRemote) {
			BlockPos pos = new BlockPos(this);

			if (!this.isBeingRidden() || !(this.world.getBlockState(pos).getBlock() instanceof BlockCushion)) {
				this.setDead();
			}
		}
	}

	/** Height of the rider's feet above the seat (players add their own -0.35 offset). */
	public double getMountedYOffset() {
		return BlockCushion.HEIGHT - 0.1D;
	}

	public boolean canBeCollidedWith() {
		return false;
	}

	public boolean canBePushed() {
		return false;
	}

	public boolean writeToNBTOptional(NBTTagCompound compound) {
		return false;
	}

	public boolean writeToNBTAtomically(NBTTagCompound compound) {
		return false;
	}

	protected void readEntityFromNBT(NBTTagCompound compound) {
	}

	protected void writeEntityToNBT(NBTTagCompound compound) {
	}
}
