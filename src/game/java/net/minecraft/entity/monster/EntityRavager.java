package net.minecraft.entity.monster;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the ravager, the big beast of raids (pillagers,
 * vindicators and evokers ride it in later waves). It tramples through leaves,
 * bites hard with a big knockback, and when a shield blocks it half the time
 * it is stunned for 2 seconds and then roars, hurting and throwing back
 * everything around it (but not illagers).
 */
public class EntityRavager extends EntityMob {
	private int attackTick, stunnedTick, roarTick;

	public EntityRavager(World worldIn) {
		super(worldIn);
		this.setSize(1.95F, 2.2F);
		this.stepHeight = 1.0F;
		this.experienceValue = 20;
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(4, new EntityAIAttackMelee(this, 1.0D, true) {
			protected double getAttackReachSqr(EntityLivingBase target) {
				float f = EntityRavager.this.width - 0.1F;
				return (double) (f * 2.0F * f * 2.0F + target.width);
			}
		});
		this.tasks.addTask(5, new EntityAIWanderAvoidWater(this, 0.4D));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(10, new EntityAIWatchClosest(this, net.minecraft.entity.EntityLiving.class, 8.0F));
		this.targetTasks.addTask(2, new EntityAIHurtByTarget(this, true, new Class[] { AbstractIllager.class }));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, true));
		this.targetTasks.addTask(4, new EntityAINearestAttackableTarget<EntityVillager>(this, EntityVillager.class, 10,
				true, false, v -> v != null && !v.isChild()));
		this.targetTasks.addTask(4, new EntityAINearestAttackableTarget<EntityIronGolem>(this, EntityIronGolem.class, true));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(100.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.75D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(12.0D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
	}

	public int getAttackTick() {
		return this.attackTick;
	}

	public int getStunnedTick() {
		return this.stunnedTick;
	}

	public int getRoarTick() {
		return this.roarTick;
	}

	public double getMountedYOffset() {
		return 2.1D;
	}

	public boolean canBeSteered() {
		return false; // (its own AI drives it, also with a raider on its back)
	}

	public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("AttackTick", this.attackTick);
		compound.setInteger("StunTick", this.stunnedTick);
		compound.setInteger("RoarTick", this.roarTick);
	}

	public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.attackTick = compound.getInteger("AttackTick");
		this.stunnedTick = compound.getInteger("StunTick");
		this.roarTick = compound.getInteger("RoarTick");
	}

	/** 1.20's isImmobile: also while biting, stunned or roaring. */
	protected boolean isMovementBlocked() {
		return super.isMovementBlocked() || this.attackTick > 0 || this.stunnedTick > 0 || this.roarTick > 0;
	}

	public boolean canEntityBeSeen(Entity entityIn) {
		return this.stunnedTick <= 0 && this.roarTick <= 0 ? super.canEntityBeSeen(entityIn) : false;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (!this.isEntityAlive()) {
			return;
		}

		if (this.isMovementBlocked()) {
			this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.0D);
		} else {
			double want = this.getAttackTarget() != null ? 0.35D : 0.3D;
			double now = this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getBaseValue();
			this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(now + (want - now) * 0.1D);
		}

		// it tramples through leaves (when mob griefing is on)
		if (this.isCollidedHorizontally && !this.world.isRemote && this.world.getGameRules().getBoolean("mobGriefing")) {
			boolean broke = false;
			AxisAlignedBB bb = this.getEntityBoundingBox().expandXyz(0.2D);

			for (BlockPos p : BlockPos.getAllInBox(new BlockPos(MathHelper.floor(bb.minX), MathHelper.floor(bb.minY),
					MathHelper.floor(bb.minZ)), new BlockPos(MathHelper.floor(bb.maxX), MathHelper.floor(bb.maxY),
							MathHelper.floor(bb.maxZ)))) {
				Block b = this.world.getBlockState(p).getBlock();

				if (b instanceof BlockLeaves) {
					broke = this.world.destroyBlock(p, true) || broke;
				}
			}

			if (!broke && this.onGround) {
				this.jump();
			}
		}

		if (this.roarTick > 0) {
			--this.roarTick;

			if (this.roarTick == 10) {
				this.roar();
			}
		}

		if (this.attackTick > 0) {
			--this.attackTick;
		}

		if (this.stunnedTick > 0) {
			--this.stunnedTick;
			this.stunEffect();

			if (this.stunnedTick == 0) {
				this.playSound(AeroSounds.RAVAGER_ROAR, 1.0F, 1.0F);
				this.roarTick = 20;
			}
		}
	}

	private void stunEffect() {
		if (this.rand.nextInt(6) == 0) {
			double x = this.posX - this.width * Math.sin(this.renderYawOffset * 0.017453292F) + (this.rand.nextDouble() * 0.6D - 0.3D);
			double y = this.posY + this.height - 0.3D;
			double z = this.posZ + this.width * Math.cos(this.renderYawOffset * 0.017453292F) + (this.rand.nextDouble() * 0.6D - 0.3D);
			this.world.spawnParticle(EnumParticleTypes.SPELL_MOB, x, y, z, 0.4980392156862745D, 0.5137254901960784D,
					0.5725490196078431D);
		}
	}

	/** Hurts (6, not illagers) and throws back everything within 4 blocks. */
	private void roar() {
		if (this.isEntityAlive()) {
			List<EntityLivingBase> list = this.world.getEntitiesWithinAABB(EntityLivingBase.class,
					this.getEntityBoundingBox().expandXyz(4.0D));

			for (EntityLivingBase e : list) {
				if (e instanceof EntityRavager || !e.isEntityAlive()) {
					continue;
				}

				if (!(e instanceof AbstractIllager)) {
					e.attackEntityFrom(DamageSource.causeMobDamage(this), 6.0F);
				}

				this.strongKnockback(e);
			}

			double cx = (this.getEntityBoundingBox().minX + this.getEntityBoundingBox().maxX) * 0.5D;
			double cy = (this.getEntityBoundingBox().minY + this.getEntityBoundingBox().maxY) * 0.5D;
			double cz = (this.getEntityBoundingBox().minZ + this.getEntityBoundingBox().maxZ) * 0.5D;

			for (int i = 0; i < 40; ++i) {
				this.world.spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL, cx, cy, cz, this.rand.nextGaussian() * 0.2D,
						this.rand.nextGaussian() * 0.2D, this.rand.nextGaussian() * 0.2D);
			}

			// (1.20's ENTITY_ROAR vibration, frequency 4)
			net.minecraft.world.AeroVibrations.emit(this.world, this, net.minecraft.world.AeroVibrations.ENTITY_ACTION);
		}
	}

	private void strongKnockback(Entity e) {
		double dx = e.posX - this.posX, dz = e.posZ - this.posZ;
		double d = Math.max(dx * dx + dz * dz, 0.001D);
		e.addVelocity(dx / d * 4.0D, 0.2D, dz / d * 4.0D);
		e.velocityChanged = true;
	}

	public void handleStatusUpdate(byte id) {
		if (id == 4) {
			this.attackTick = 10;
			this.playSound(AeroSounds.RAVAGER_ATTACK, 1.0F, 1.0F);
		} else if (id == 39) {
			this.stunnedTick = 40;
		} else {
			super.handleStatusUpdate(id);
		}
	}

	/** 1.20's doHurtTarget: a bite with 1.5 attack knockback. */
	public boolean attackEntityAsMob(Entity target) {
		this.attackTick = 10;
		this.world.setEntityState(this, (byte) 4);
		this.playSound(AeroSounds.RAVAGER_ATTACK, 1.0F, 1.0F);
		float damage = (float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
		boolean hit = target.attackEntityFrom(DamageSource.causeMobDamage(this), damage);

		if (hit) {
			if (target instanceof EntityLivingBase) {
				((EntityLivingBase) target).knockBack(this, 1.5F * 0.5F, MathHelper.sin(this.rotationYaw * 0.017453292F),
						-MathHelper.cos(this.rotationYaw * 0.017453292F));
				this.motionX *= 0.6D;
				this.motionZ *= 0.6D;
			}

			this.applyEnchantments(this, target);
		}

		return hit;
	}

	/** 1.20's blockedByShield: half the time it's stunned (and roars after), else the defender flies back. */
	public void blockedByShield(EntityLivingBase defender) {
		if (this.roarTick == 0) {
			if (this.rand.nextDouble() < 0.5D) {
				this.stunnedTick = 40;
				this.playSound(AeroSounds.RAVAGER_STUNNED, 1.0F, 1.0F);
				this.world.setEntityState(this, (byte) 39);
				defender.applyEntityCollision(this);
			} else {
				this.strongKnockback(defender);
			}

			defender.velocityChanged = true;
		}
	}

	protected SoundEvent getAmbientSound() {
		return AeroSounds.RAVAGER_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return AeroSounds.RAVAGER_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.RAVAGER_DEATH;
	}

	protected void playStepSound(BlockPos pos, Block blockIn) {
		this.playSound(AeroSounds.RAVAGER_STEP, 0.15F, 1.0F);
	}

	protected ResourceLocation getLootTable() {
		return null;
	}

	/** entities/ravager: a saddle. */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		this.dropItem(Items.SADDLE, 1);
	}

	public boolean getCanSpawnHere() {
		return false; // (only raids bring ravagers)
	}
}
