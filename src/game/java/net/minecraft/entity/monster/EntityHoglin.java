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
		this.tasks.addTask(1, new AIMate(this)); // (batch 16: 1.20's hoglin breeding)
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
		this.playSound(this.attackSound(), 1.0F, this.getSoundPitch());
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
			this.playSound(this.attackSound(), 1.0F, this.getSoundPitch());
		} else if (id == 18) {
			for (int i = 0; i < 7; ++i) {
				this.world.spawnParticle(net.minecraft.util.EnumParticleTypes.HEART,
						this.posX + (double) (this.rand.nextFloat() * this.width * 2.0F) - (double) this.width,
						this.posY + 0.5D + (double) (this.rand.nextFloat() * this.height),
						this.posZ + (double) (this.rand.nextFloat() * this.width * 2.0F) - (double) this.width,
						this.rand.nextGaussian() * 0.02D, this.rand.nextGaussian() * 0.02D, this.rand.nextGaussian() * 0.02D);
			}
		} else {
			super.handleStatusUpdate(id);
		}
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (!this.world.isRemote) {
			if (this.growingAge < 0 && ++this.growingAge == 0) {
				this.setChild(false);
			} else if (this.growingAge > 0) {
				--this.growingAge;
			}

			if (this.inLove > 0) {
				--this.inLove;

				if (this.inLove % 10 == 0) {
					this.world.setEntityState(this, (byte) 18);
				}
			}
		}

		if (this.attackAnimation > 0) {
			--this.attackAnimation;
		}
	}

	protected SoundEvent attackSound() {
		return AeroSounds.HOGLIN_ATTACK;
	}

	// ------------------------------------------------------------ Minecraft 1.20: turning into a zoglin

	private static final net.minecraft.network.datasync.DataParameter<Boolean> IMMUNE_TO_ZOMBIFICATION = net.minecraft.network.datasync.EntityDataManager
			.<Boolean>createKey(12, net.minecraft.network.datasync.DataSerializers.BOOLEAN);

	/** Ticks spent out of the Nether. */
	public int timeInOverworld;

	private static final net.minecraft.network.datasync.DataParameter<Boolean> BABY = net.minecraft.network.datasync.EntityDataManager
			.<Boolean>createKey(13, net.minecraft.network.datasync.DataSerializers.BOOLEAN);

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(IMMUNE_TO_ZOMBIFICATION, Boolean.valueOf(false));
		this.dataManager.register(BABY, Boolean.valueOf(false));
	}

	// ------------------------------------------------------------ Minecraft 1.20 (batch 16): breeding and babies

	/** 1.20's AgeableMob age: below 0 a baby growing up, above 0 an adult that can't breed yet. */
	private int growingAge;
	/** Ticks left in love (1.20's Animal.inLove). */
	private int inLove;
	@Nullable
	private net.lax1dude.eaglercraft.EaglercraftUUID lover;

	public boolean isChild() {
		return ((Boolean) this.dataManager.get(BABY)).booleanValue();
	}

	public void setChild(boolean child) {
		this.dataManager.set(BABY, Boolean.valueOf(child));
		this.growingAge = child ? -24000 : 0;
		this.experienceValue = child ? 1 : 5;
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(child ? 0.5D : 6.0D);
		this.aeroSize();
	}

	private void aeroSize() {
		// (1.20: a baby hoglin is half as big)
		boolean child = this.isChild();
		this.setSize(child ? 0.6982422F : 1.3964844F, child ? 0.7F : 1.4F);
	}

	public void notifyDataManagerChange(net.minecraft.network.datasync.DataParameter<?> key) {
		if (BABY.equals(key)) {
			this.aeroSize();
		}

		super.notifyDataManagerChange(key);
	}

	/** 1.20's Hoglin.finalizeSpawn: one in five is a baby. */
	@Nullable
	public net.minecraft.entity.IEntityLivingData onInitialSpawn(net.minecraft.world.DifficultyInstance difficulty,
			@Nullable net.minecraft.entity.IEntityLivingData livingdata) {
		livingdata = super.onInitialSpawn(difficulty, livingdata);

		if (this.rand.nextFloat() < 0.2F) {
			this.setChild(true);
		}

		return livingdata;
	}

	public boolean isInLove() {
		return this.inLove > 0;
	}

	/** 1.20: crimson fungus puts an adult in love, and makes a baby grow up a tenth faster. */
	protected boolean processInteract(EntityPlayer player, net.minecraft.util.EnumHand hand) {
		net.minecraft.item.ItemStack held = player.getHeldItem(hand);

		if (net.minecraft.block.AeroBlocks.CRIMSON_FUNGUS == null
				|| held.getItem() != net.minecraft.item.Item.getItemFromBlock(net.minecraft.block.AeroBlocks.CRIMSON_FUNGUS)) {
			return super.processInteract(player, hand);
		}

		if (this.isChild()) {
			if (!this.world.isRemote) {
				this.consume(player, held);
				this.growingAge += -this.growingAge / 10;
			}

			return true;
		}

		if (this.growingAge == 0 && this.inLove <= 0) {
			if (!this.world.isRemote) {
				this.consume(player, held);
				this.inLove = 600;
				this.lover = player.getUniqueID();
				this.world.setEntityState(this, (byte) 18);
			}

			return true;
		}

		return super.processInteract(player, hand);
	}

	private void consume(EntityPlayer player, net.minecraft.item.ItemStack held) {
		if (!player.capabilities.isCreativeMode) {
			held.func_190918_g(1);
		}

		this.playSound(AeroSounds.HOGLIN_AMBIENT, 1.0F, this.getSoundPitch());
	}

	/** 1.20's breeding: a baby hoglin, and 1-7 experience. */
	void breedWith(EntityHoglin mate) {
		EntityHoglin baby = new EntityHoglin(this.world);
		baby.setChild(true);
		baby.setLocationAndAngles(this.posX, this.posY, this.posZ, 0.0F, 0.0F);
		this.world.spawnEntityInWorld(baby);
		this.world.setEntityState(this, (byte) 18);
		net.minecraft.entity.player.EntityPlayerMP who = this.loverPlayer() != null ? this.loverPlayer() : mate.loverPlayer();

		if (who != null) {
			who.addStat(net.minecraft.stats.StatList.ANIMALS_BRED);
			net.minecraft.advancements.CriteriaTriggers.field_192134_n.aeroTrigger(who, this, mate, baby);
		}

		this.growingAge = mate.growingAge = 6000;
		this.inLove = mate.inLove = 0;
		this.lover = mate.lover = null;
		this.world.spawnEntityInWorld(new net.minecraft.entity.item.EntityXPOrb(this.world, this.posX, this.posY, this.posZ,
				this.rand.nextInt(7) + 1));
	}

	@Nullable
	private net.minecraft.entity.player.EntityPlayerMP loverPlayer() {
		EntityPlayer p = this.lover == null ? null : this.world.getPlayerEntityByUUID(this.lover);
		return p instanceof net.minecraft.entity.player.EntityPlayerMP ? (net.minecraft.entity.player.EntityPlayerMP) p : null;
	}

	/** Two hoglins in love find each other and, after 3 seconds together, have a baby (1.20's BreedGoal). */
	static class AIMate extends net.minecraft.entity.ai.EntityAIBase {
		private final EntityHoglin hoglin;
		private EntityHoglin mate;
		private int time;

		AIMate(EntityHoglin hoglin) {
			this.hoglin = hoglin;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			if (!this.hoglin.isInLove()) {
				return false;
			}

			this.mate = null;
			double best = Double.MAX_VALUE;

			for (EntityHoglin h : this.hoglin.world.getEntitiesWithinAABB(EntityHoglin.class,
					this.hoglin.getEntityBoundingBox().expandXyz(8.0D))) {
				if (h != this.hoglin && h.isInLove() && !h.isChild() && this.hoglin.getDistanceSqToEntity(h) < best) {
					this.mate = h;
					best = this.hoglin.getDistanceSqToEntity(h);
				}
			}

			return this.mate != null;
		}

		public boolean continueExecuting() {
			return this.mate.isEntityAlive() && this.mate.isInLove() && this.hoglin.isInLove() && this.time < 60;
		}

		public void resetTask() {
			this.mate = null;
			this.time = 0;
		}

		public void updateTask() {
			this.hoglin.getLookHelper().setLookPositionWithEntity(this.mate, 10.0F, (float) this.hoglin.getVerticalFaceSpeed());
			this.hoglin.getNavigator().tryMoveToEntityLiving(this.mate, 1.0D);
			++this.time;

			if (this.time >= 60 && this.hoglin.getDistanceSqToEntity(this.mate) < 9.0D) {
				this.hoglin.breedWith(this.mate);
			}
		}
	}

	public boolean isImmuneToZombification() {
		return ((Boolean) this.dataManager.get(IMMUNE_TO_ZOMBIFICATION)).booleanValue();
	}

	public void setImmuneToZombification(boolean immune) {
		this.dataManager.set(IMMUNE_TO_ZOMBIFICATION, Boolean.valueOf(immune));
	}

	/** 1.20's isConverting: out of the Nether (not immune, not without AI); it shakes meanwhile. */
	public boolean isConverting() {
		return this.world.provider.getDimensionType() != net.minecraft.world.DimensionType.NETHER
				&& !this.isImmuneToZombification() && !this.isAIDisabled();
	}

	protected void updateAITasks() {
		super.updateAITasks();

		if (this.isConverting()) {
			if (++this.timeInOverworld > 300) {
				this.playSound(AeroSounds.HOGLIN_CONVERTED_TO_ZOMBIFIED, 1.0F, 1.0F);
				this.convertToZoglin();
			}
		} else {
			this.timeInOverworld = 0;
		}
	}

	/** 1.20's finishConversion: a zoglin takes its place (with 10 seconds of nausea). */
	protected void convertToZoglin() {
		EntityZoglin zoglin = new EntityZoglin(this.world);
		zoglin.copyLocationAndAnglesFrom(this);
		zoglin.renderYawOffset = this.renderYawOffset;
		zoglin.rotationYawHead = this.rotationYawHead;

		if (this.hasCustomName()) {
			zoglin.setCustomNameTag(this.getCustomNameTag());
			zoglin.setAlwaysRenderNameTag(this.getAlwaysRenderNameTag());
		}

		if (this.isNoDespawnRequired()) {
			zoglin.enablePersistence();
		}

		zoglin.setNoAI(this.isAIDisabled());
		zoglin.setSilent(this.isSilent());
		zoglin.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.NAUSEA, 200, 0));
		this.world.removeEntity(this);
		this.world.spawnEntityInWorld(zoglin);
	}

	public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound compound) {
		super.writeEntityToNBT(compound);

		if (this.isImmuneToZombification()) {
			compound.setBoolean("IsImmuneToZombification", true);
		}

		compound.setInteger("TimeInOverworld", this.timeInOverworld);
		compound.setInteger("Age", this.growingAge);
		compound.setInteger("InLove", this.inLove);
	}

	public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setImmuneToZombification(compound.getBoolean("IsImmuneToZombification"));
		this.timeInOverworld = compound.getInteger("TimeInOverworld");
		int age = compound.getInteger("Age");
		this.setChild(age < 0);
		this.growingAge = age;
		this.inLove = compound.getInteger("InLove");
	}

	/** 1.20's entities/hoglin loot: 2-4 porkchops (cooked when on fire) and 0-1 leather. */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		if (this.isChild()) {
			return;
		}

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
