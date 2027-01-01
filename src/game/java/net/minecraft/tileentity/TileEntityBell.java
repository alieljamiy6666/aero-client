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
	/** 1.20: who was around when it rang (raiders among them make it resonate and glow). */
	private java.util.List<net.minecraft.entity.EntityLivingBase> nearbyEntities;
	private long lastRingTimestamp;
	private boolean resonating;
	private int resonationTicks;

	public void update() {
		if (this.shaking) {
			++this.ticks;
		}

		if (this.ticks >= 50) {
			this.shaking = false;
			this.ticks = 0;
		}

		// 1.20: a bell rung with raiders within 32 blocks resonates, and 2 seconds later
		// raiders within 48 blocks glow for 3 seconds (on the client: coloured particles)
		if (this.ticks >= 5 && this.resonationTicks == 0 && this.raidersNearby()) {
			this.resonating = true;
			this.world.playSound(null, this.pos, net.minecraft.init.AeroSounds.BELL_RESONATE,
					net.minecraft.util.SoundCategory.BLOCKS, 1.0F, 1.0F);
		}

		if (this.resonating) {
			if (this.resonationTicks < 40) {
				++this.resonationTicks;
			} else {
				if (this.world.isRemote) {
					this.showBellParticles();
				} else {
					this.makeRaidersGlow();
				}

				this.resonating = false;
			}
		}
	}

	private boolean raidersNearby() {
		if (this.nearbyEntities == null) {
			return false;
		}

		for (net.minecraft.entity.EntityLivingBase e : this.nearbyEntities) {
			if (e.isEntityAlive() && net.minecraft.entity.monster.AeroRaider.isRaider(e)
					&& this.pos.distanceSqToCenter(e.posX, e.posY, e.posZ) < 32.0D * 32.0D) {
				return true;
			}
		}

		return false;
	}

	private boolean inRange(net.minecraft.entity.EntityLivingBase e) {
		return e.isEntityAlive() && net.minecraft.entity.monster.AeroRaider.isRaider(e)
				&& this.pos.distanceSqToCenter(e.posX, e.posY, e.posZ) < 48.0D * 48.0D;
	}

	private void makeRaidersGlow() {
		for (net.minecraft.entity.EntityLivingBase e : this.nearbyEntities) {
			if (this.inRange(e)) {
				e.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.GLOWING, 60));
			}
		}
	}

	private void showBellParticles() {
		int color = 16700985;
		int near = 0;

		for (net.minecraft.entity.EntityLivingBase e : this.nearbyEntities) {
			if (this.pos.distanceSqToCenter(e.posX, e.posY, e.posZ) < 48.0D * 48.0D) {
				++near;
			}
		}

		for (net.minecraft.entity.EntityLivingBase e : this.nearbyEntities) {
			if (!this.inRange(e)) {
				continue;
			}

			double dx = e.posX - this.pos.getX(), dz = e.posZ - this.pos.getZ();
			double d0 = Math.max(1.0E-4D, Math.sqrt(dx * dx + dz * dz));
			double x = this.pos.getX() + 0.5D + 1.0D / d0 * dx;
			double z = this.pos.getZ() + 0.5D + 1.0D / d0 * dz;
			int n = net.minecraft.util.math.MathHelper.clamp((near - 21) / -2, 3, 15);

			for (int k = 0; k < n; ++k) {
				color += 5;
				this.world.spawnParticle(net.minecraft.util.EnumParticleTypes.SPELL_MOB, x, this.pos.getY() + 0.5D, z,
						(color >> 16 & 255) / 255.0D, (color >> 8 & 255) / 255.0D, (color & 255) / 255.0D);
			}
		}
	}

	/** 1.20's updateEntities: on each ring, who's within 48 blocks. */
	private void updateEntities() {
		if (this.world.getTotalWorldTime() > this.lastRingTimestamp + 60L || this.nearbyEntities == null) {
			this.lastRingTimestamp = this.world.getTotalWorldTime();
			this.nearbyEntities = this.world.getEntitiesWithinAABB(net.minecraft.entity.EntityLivingBase.class,
					new net.minecraft.util.math.AxisAlignedBB(this.pos).expandXyz(48.0D));
		}
	}

	public boolean receiveClientEvent(int id, int type) {
		if (id == 1) {
			this.updateEntities();
			this.resonationTicks = 0;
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
