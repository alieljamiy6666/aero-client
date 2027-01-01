package net.minecraft.entity.passive;

import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the pufferfish. Lives in warm and lukewarm
 * oceans. When a player (not in Creative) or a mob that isn't a water
 * animal comes within 2 blocks, it puffs up halfway and then all the way;
 * puffed up, it stings what touches it (1 + puff damage and Poison) and
 * deflates again once nothing is near. Drops a pufferfish.
 */
public class EntityPufferfish extends EntityAeroFish {
	private static final DataParameter<Integer> PUFF_STATE = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);
	public static final int STATE_SMALL = 0;
	public static final int STATE_MID = 1;
	public static final int STATE_FULL = 2;
	private int inflateCounter;
	private int deflateTimer;

	public EntityPufferfish(World worldIn) {
		super(worldIn);
		this.updateSize();
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(PUFF_STATE, Integer.valueOf(0));
	}

	protected void initEntityAI() {
		super.initEntityAI();
		this.tasks.addTask(1, new AIPuff(this));
	}

	protected boolean isSchooling() {
		return false;
	}

	public int getPuffState() {
		return ((Integer) this.dataManager.get(PUFF_STATE)).intValue();
	}

	public void setPuffState(int state) {
		this.dataManager.set(PUFF_STATE, Integer.valueOf(state));
	}

	/** 1.20's getScale: 0.5 deflated, 0.7 halfway, 1.0 puffed up (of 0.7 blocks). */
	public static float scale(int puff) {
		switch (puff) {
		case STATE_SMALL:
			return 0.5F;
		case STATE_MID:
			return 0.7F;
		default:
			return 1.0F;
		}
	}

	private void updateSize() {
		float s = scale(this.getPuffState());
		this.setSize(0.7F * s, 0.7F * s);
	}

	public void notifyDataManagerChange(DataParameter<?> key) {
		if (PUFF_STATE.equals(key)) {
			this.updateSize();
		}

		super.notifyDataManagerChange(key);
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("PuffState", this.getPuffState());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setPuffState(Math.min(compound.getInteger("PuffState"), STATE_FULL));
	}

	public void onUpdate() {
		if (!this.world.isRemote && this.isEntityAlive() && this.isServerWorld()) {
			if (this.inflateCounter > 0) {
				if (this.getPuffState() == STATE_SMALL) {
					this.playSound(AeroSounds.PUFFER_FISH_BLOW_UP, this.getSoundVolume(), this.getSoundPitch());
					this.setPuffState(STATE_MID);
				} else if (this.inflateCounter > 40 && this.getPuffState() == STATE_MID) {
					this.playSound(AeroSounds.PUFFER_FISH_BLOW_UP, this.getSoundVolume(), this.getSoundPitch());
					this.setPuffState(STATE_FULL);
				}

				++this.inflateCounter;
			} else if (this.getPuffState() != STATE_SMALL) {
				if (this.deflateTimer > 60 && this.getPuffState() == STATE_FULL) {
					this.playSound(AeroSounds.PUFFER_FISH_BLOW_OUT, this.getSoundVolume(), this.getSoundPitch());
					this.setPuffState(STATE_MID);
				} else if (this.deflateTimer > 100 && this.getPuffState() == STATE_MID) {
					this.playSound(AeroSounds.PUFFER_FISH_BLOW_OUT, this.getSoundVolume(), this.getSoundPitch());
					this.setPuffState(STATE_SMALL);
				}

				++this.deflateTimer;
			}
		}

		super.onUpdate();
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (!this.world.isRemote && this.isEntityAlive() && this.getPuffState() > 0) {
			for (EntityLiving mob : this.world.getEntitiesWithinAABB(EntityLiving.class,
					this.getEntityBoundingBox().expandXyz(0.3D))) {
				if (mob != this && mob.isEntityAlive() && scares(mob)) {
					this.touch(mob);
				}
			}
		}
	}

	private void touch(EntityLivingBase mob) {
		int i = this.getPuffState();

		if (mob.attackEntityFrom(DamageSource.causeMobDamage(this), (float) (1 + i))) {
			mob.addPotionEffect(new PotionEffect(MobEffects.POISON, 60 * i, 0));
			this.playSound(AeroSounds.PUFFER_FISH_STING, 1.0F, 1.0F);
		}
	}

	public void onCollideWithPlayer(EntityPlayer player) {
		int i = this.getPuffState();

		if (player instanceof EntityPlayerMP && i > 0 && scares(player)
				&& player.attackEntityFrom(DamageSource.causeMobDamage(this), (float) (1 + i))) {
			if (!this.isSilent()) {
				this.world.playSound((EntityPlayer) null, player.posX, player.posY, player.posZ, AeroSounds.PUFFER_FISH_STING,
						this.getSoundCategory(), 1.0F, 1.0F);
			}

			player.addPotionEffect(new PotionEffect(MobEffects.POISON, 60 * i, 0));
		}
	}

	/**
	 * 1.20's SCARY_MOB: players not in Creative (or Spectator), axolotls, and
	 * mobs that aren't water animals.
	 */
	static boolean scares(EntityLivingBase e) {
		if (e instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer) e;
			return !p.capabilities.isCreativeMode && !p.isSpectator();
		}

		return e instanceof EntityAxolotl || !(e instanceof EntityWaterMob) && !(e instanceof EntityGuardian);
	}

	protected SoundEvent getFlopSound() {
		return AeroSounds.PUFFER_FISH_FLOP;
	}

	protected ItemStack getFishItem() {
		return new ItemStack(Items.FISH, 1, 3);
	}

	public ItemStack getBucketItemStack() {
		return new ItemStack(AeroItems.PUFFERFISH_BUCKET);
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return AeroSounds.PUFFER_FISH_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.PUFFER_FISH_DEATH;
	}

	/** 1.20's PufferfishPuffGoal. */
	static class AIPuff extends EntityAIBase {
		private final EntityPufferfish fish;

		AIPuff(EntityPufferfish fish) {
			this.fish = fish;
		}

		public boolean shouldExecute() {
			List<EntityLivingBase> list = this.fish.world.getEntitiesWithinAABB(EntityLivingBase.class,
					this.fish.getEntityBoundingBox().expandXyz(2.0D));

			for (EntityLivingBase e : list) {
				if (e != this.fish && e.isEntityAlive() && scares(e)) {
					return true;
				}
			}

			return false;
		}

		public void startExecuting() {
			this.fish.inflateCounter = 1;
			this.fish.deflateTimer = 0;
		}

		public void resetTask() {
			this.fish.inflateCounter = 0;
		}
	}
}
