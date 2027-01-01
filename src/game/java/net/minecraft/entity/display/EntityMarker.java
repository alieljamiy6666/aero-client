package net.minecraft.entity.display;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 16): 1.17's marker, an entity for
 * commands to keep a place and data (data: any compound). It doesn't tick,
 * can't be seen, isn't sent to players and takes no damage.
 */
public class EntityMarker extends Entity {
	public NBTTagCompound data = new NBTTagCompound();

	public EntityMarker(World worldIn) {
		super(worldIn);
		this.noClip = true;
		this.setNoGravity(true);
		this.setSize(0.0F, 0.0F);
	}

	protected void entityInit() {
	}

	public void onUpdate() {
	}

	public boolean canBeCollidedWith() {
		return false;
	}

	public boolean canBePushed() {
		return false;
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		return false;
	}

	public boolean isImmuneToExplosions() {
		return true;
	}

	protected void readEntityFromNBT(NBTTagCompound tag) {
		this.data = tag.getCompoundTag("data");
	}

	protected void writeEntityToNBT(NBTTagCompound tag) {
		tag.setTag("data", this.data.copy());
	}
}
