package net.minecraft.entity.monster;

import javax.annotation.Nullable;

import com.google.common.base.Predicate;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the hoglin. A big, hostile Nether beast kept
 * in bastions' hoglin stables. Its tusk attack throws you into the air; it
 * shrugs off most knockback. Drops raw (or, burning, cooked) porkchops and
 * leather.
 */
public class EntityHoglin extends EntityMob {
	/** Client: ticks left of the head-toss attack animation. */
	public int attackAnimation;

	public EntityHoglin(World worldIn) {
		super(worldIn);
		this.setSize(1.3964844F, 1.4F);
		this.experienceValue = 5;
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, true));
		this.tasks.addTask(5, new EntityAIWanderAvoidWater(this, 0.4D));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(7, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, new Class[0]));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, 10, true,
				false, (Predicate<EntityPlayer>) null));
	}

	/**
	 * 1.20's Hoglin.checkHoglinSpawnRules: any light level (crimson forests are
	 * lit by shroomlights), just not on nether wart blocks.
	 */
	public boolean getCanSpawnHere() {
		return this.world.getDifficulty() != net.minecraft.world.EnumDifficulty.PEACEFUL
				&& this.world.getBlockState(new BlockPos(this).down()).getBlock() != net.minecraft.init.Blocks.NETHER_WART_BLOCK
				&& this.world.getBlockState(new BlockPos(this).down()).canEntitySpawn(this);
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(40.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6.0D);
	}

	/** 1.20's HoglinBase.hurtAndThrowTarget: the hit throws the target up and away. */
	public boolean attackEntityAsMob(Entity target) {
		this.world.setEntityState(this, (byte) 4);
		this.playSound(AeroSounds.HOGLIN_ATTACK, 1.0F, this.getSoundPitch());
		boolean hit = target.attackEntityFrom(DamageSource.causeMobDamage(this),
				(float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());

		if (hit && target instanceof EntityLivingBase) {
			EntityLivingBase t = (EntityLivingBase) target;
			double strength = 1.0D - t.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue();

			if (strength > 0.0D) {
				double dx = t.posX - this.posX, dz = t.posZ - this.posZ;
				double d = Math.max(0.001D, Math.sqrt(dx * dx + dz * dz));
				float turn = (float) (this.rand.nextInt(21) - 10) * 0.017453292F;
				double push = strength * (double) (this.rand.nextFloat() * 0.5F + 0.2F);
				double px = dx / d * push, pz = dz / d * push;
				double rx = px * (double) MathHelper.cos(turn) + pz * (double) MathHelper.sin(turn);
				double rz = pz * (double) MathHelper.cos(turn) - px * (double) MathHelper.sin(turn);
				t.addVelocity(rx, strength * (double) this.rand.nextFloat() * 0.5D, rz);
				t.velocityChanged = true;
			}
		}

		return hit;
	}

	public void handleStatusUpdate(byte id) {
		if (id == 4) {
			this.attackAnimation = 10;
			this.playSound(AeroSounds.HOGLIN_ATTACK, 1.0F, this.getSoundPitch());
		} else {
			super.handleStatusUpdate(id);
		}
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (this.attackAnimation > 0) {
			--this.attackAnimation;
		}
	}

	/** 1.20's entities/hoglin loot: 2-4 porkchops (cooked when on fire) and 0-1 leather. */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		int chops = 2 + this.rand.nextInt(3) + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0);
		this.dropItem(this.isBurning() ? Items.COOKED_PORKCHOP : Items.PORKCHOP, chops);
		int leather = this.rand.nextInt(2) + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0);

		if (leather > 0) {
			this.dropItem(Items.LEATHER, leather);
		}
	}

	@Nullable
	protected net.minecraft.util.ResourceLocation getLootTable() {
		return null;
	}

	protected SoundEvent getAmbientSound() {
		return this.getAttackTarget() != null ? AeroSounds.HOGLIN_ANGRY : AeroSounds.HOGLIN_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.HOGLIN_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.HOGLIN_DEATH;
	}

	protected void playStepSound(BlockPos pos, net.minecraft.block.Block blockIn) {
		this.playSound(AeroSounds.HOGLIN_STEP, 0.15F, 1.0F);
	}

	public float getEyeHeight() {
		return this.height * 0.85F;
	}
}
