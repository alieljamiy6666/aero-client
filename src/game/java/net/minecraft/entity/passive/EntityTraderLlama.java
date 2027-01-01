package net.minecraft.entity.passive;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAITarget;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the trader llama: a llama in the wandering
 * trader's blue and gold decor that comes with the trader on a lead, spits at
 * whatever hurts its trader, and leaves when its trader does (or after 40
 * minutes on its own), unless a player has tamed it or leads it.
 */
public class EntityTraderLlama extends EntityLlama {
	private int despawnDelay = 47999;

	public EntityTraderLlama(World worldIn) {
		super(worldIn);
	}

	protected void initEntityAI() {
		super.initEntityAI();
		this.targetTasks.addTask(1, new AIDefendTrader(this));
	}

	/** (the renderer draws the trader's decor when it has no carpet) */
	public boolean isTraderLlama() {
		return true;
	}

	private boolean leashedToTrader() {
		return this.getLeashed() && this.getLeashedToEntity() instanceof EntityWanderingTrader;
	}

	private boolean canDespawnNow() {
		return !this.isTame() && !(this.getLeashed() && !this.leashedToTrader())
				&& !(this.getControllingPassenger() instanceof EntityPlayer);
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (!this.world.isRemote && this.canDespawnNow()) {
			this.despawnDelay = this.leashedToTrader()
					? ((EntityWanderingTrader) this.getLeashedToEntity()).getDespawnDelay() - 1
					: this.despawnDelay - 1;

			if (this.despawnDelay <= 0) {
				this.clearLeashed(true, false);
				this.setDead();
			}
		}
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("DespawnDelay", this.despawnDelay);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);

		if (compound.hasKey("DespawnDelay", 99)) {
			this.despawnDelay = compound.getInteger("DespawnDelay");
		}
	}

	/** 1.20's TraderLlamaDefendWanderingTraderGoal: whatever hurt its trader. */
	static class AIDefendTrader extends EntityAITarget {
		private final EntityTraderLlama llama;
		private EntityLivingBase attacker;
		private int timestamp;

		AIDefendTrader(EntityTraderLlama llama) {
			super(llama, false);
			this.llama = llama;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (!this.llama.leashedToTrader()) {
				return false;
			}

			Entity t = this.llama.getLeashedToEntity();
			EntityLivingBase trader = (EntityLivingBase) t;
			this.attacker = trader.getAITarget();
			int i = trader.getRevengeTimer();
			return i != this.timestamp && this.isSuitableTarget(this.attacker, false);
		}

		public void startExecuting() {
			this.taskOwner.setAttackTarget(this.attacker);
			Entity t = this.llama.getLeashedToEntity();

			if (t instanceof EntityLivingBase) {
				this.timestamp = ((EntityLivingBase) t).getRevengeTimer();
			}

			super.startExecuting();
		}
	}
}
