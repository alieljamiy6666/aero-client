package net.minecraft.entity.passive;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroWaterlogging;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the axolotl. It lives in the water of lush
 * caves (spawning above clay), in five colors (blue only from breeding, 1 in
 * 1200). In water it hovers and swims around; on land it crawls slowly back
 * to water, and dries out after 5 minutes out of water (2 damage at a time,
 * rain counts as water).
 *
 * It hunts tropical fish and squid (and glow squid) in the water near it,
 * then rests for 2 minutes, and always attacks guardians. When a player
 * kills a mob it was fighting, the player gets Regeneration and loses Mining
 * Fatigue. Hurt in water, it may play dead for 10 seconds (healing, and
 * mobs stop seeing it). It breeds with a bucket of tropical fish (giving back
 * the water bucket), and a water bucket scoops it up.
 *
 * It finds its way with 1.20's amphibious paths, which swim and walk, so it
 * follows a player, its parent, its mate or its prey out of the water.
 */
public class EntityAxolotl extends EntityAnimal implements AeroBucketable {
	private static final DataParameter<Integer> VARIANT = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);
	private static final DataParameter<Boolean> PLAYING_DEAD = EntityDataManager.<Boolean>createKey(14, DataSerializers.BOOLEAN);
	private static final DataParameter<Boolean> FROM_BUCKET = EntityDataManager.<Boolean>createKey(15, DataSerializers.BOOLEAN);
	/** By id: lucy (pink), wild (brown), gold, cyan, blue (rare). */
	public static final String[] VARIANTS = { "lucy", "wild", "gold", "cyan", "blue" };
	public static final int TOTAL_PLAYDEAD_TIME = 200;
	private static final int MAX_AIR = 6000;
	public static final DamageSource DRY_OUT = new DamageSource("dryout") {
	};

	/** The model's eased angles (client; see ModelAxolotl). */
	public float[] modelAngles;
	private int playDeadTicks;
	private int huntingCooldown;
	@Nullable
	private EntityLivingBase lastTarget;

	public EntityAxolotl(World worldIn) {
		super(worldIn);
		this.setSize(0.75F, 0.42F);
		this.stepHeight = 1.0F;
		this.setPathPriority(PathNodeType.WATER, 0.0F);
		this.moveHelper = new MoveHelper(this);
		this.lookHelper = new LookHelper(this);
		this.setAir(MAX_AIR);
	}

	/** Aero Client (Minecraft 1.20): a water animal (Impaling hurts it more). */
	public net.minecraft.entity.EnumCreatureAttribute getCreatureAttribute() {
		return net.minecraft.entity.EnumCreatureAttribute.WATER;
	}

	/** (1.20's AmphibiousPathNavigation: one path can swim and walk, so it can leave the water) */
	protected PathNavigate getNewNavigator(World worldIn) {
		return new net.minecraft.pathfinding.AeroPathNavigateAmphibious(this, worldIn, false);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(VARIANT, Integer.valueOf(0));
		this.dataManager.register(PLAYING_DEAD, Boolean.FALSE);
		this.dataManager.register(FROM_BUCKET, Boolean.FALSE);
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(14.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(1.0D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0D);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new AIPlayDead(this));
		this.tasks.addTask(1, new EntityAIMate(this, 0.2D));
		this.tasks.addTask(2, new AIAttack(this));
		this.tasks.addTask(3, new EntityAITempt(this, 0.5D, AeroItems.TROPICAL_FISH_BUCKET, false));
		this.tasks.addTask(4, new EntityAIFollowParent(this, 0.6D));
		this.tasks.addTask(5, new AIFindWater(this));
		this.tasks.addTask(6, new AIStroll(this));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.targetTasks.addTask(1, new AIHunt(this));
	}

	// ------------------------------------------------------------------ data

	public int getVariant() {
		return MathHelper.clamp(((Integer) this.dataManager.get(VARIANT)).intValue(), 0, VARIANTS.length - 1);
	}

	public void setVariant(int variant) {
		this.dataManager.set(VARIANT, Integer.valueOf(variant));
	}

	public boolean isPlayingDead() {
		return ((Boolean) this.dataManager.get(PLAYING_DEAD)).booleanValue();
	}

	public boolean isFromBucket() {
		return ((Boolean) this.dataManager.get(FROM_BUCKET)).booleanValue();
	}

	public void setFromBucket(boolean fromBucket) {
		this.dataManager.set(FROM_BUCKET, Boolean.valueOf(fromBucket));
	}

	public int getHuntingCooldown() {
		return this.huntingCooldown;
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("Variant", this.getVariant());
		compound.setBoolean("FromBucket", this.isFromBucket());
		compound.setInteger("AeroPlayDeadTicks", this.playDeadTicks);
		compound.setInteger("AeroHuntingCooldown", this.huntingCooldown);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setVariant(compound.getInteger("Variant"));
		this.setFromBucket(compound.getBoolean("FromBucket"));
		this.playDeadTicks = compound.getInteger("AeroPlayDeadTicks");
		this.huntingCooldown = compound.getInteger("AeroHuntingCooldown");
	}

	public void saveToBucketTag(NBTTagCompound tag) {
		AeroBucketable.saveDefaultData(this, tag);
		tag.setInteger("Variant", this.getVariant());
		tag.setInteger("Age", this.getGrowingAge());

		if (this.huntingCooldown > 0) {
			tag.setLong("HuntingCooldown", (long) this.huntingCooldown);
		}
	}

	public void loadFromBucketTag(NBTTagCompound tag) {
		AeroBucketable.loadDefaultData(this, tag);
		this.setVariant(tag.getInteger("Variant"));

		if (tag.hasKey("Age")) {
			this.setGrowingAge(tag.getInteger("Age"));
		}

		if (tag.hasKey("HuntingCooldown")) {
			this.huntingCooldown = (int) tag.getLong("HuntingCooldown");
		}
	}

	public ItemStack getBucketItemStack() {
		return new ItemStack(AeroItems.AXOLOTL_BUCKET);
	}

	public SoundEvent getPickupSound() {
		return AeroSounds.BUCKET_FILL_AXOLOTL;
	}

	// ------------------------------------------------------------------ spawning

	/** 1.20's checkAxolotlSpawnRules: on clay (axolotls_spawnable_on), in water. */
	public boolean getCanSpawnHere() {
		BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);
		return this.world.getBlockState(pos.down()).getBlock() == Blocks.CLAY
				&& AeroWaterlogging.asFluid(this.world.getBlockState(pos)).getMaterial() == Material.WATER;
	}

	/** (1.20 only checks for blocks and mobs in the way, not water.) */
	public boolean isNotColliding() {
		return this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty()
				&& this.world.checkNoEntityCollision(this.getEntityBoundingBox(), this);
	}

	public int getMaxSpawnedInChunk() {
		return 4;
	}

	/** Group data: two colors for the group; the first two are grown up, the rest babies. */
	static class GroupData implements IEntityLivingData {
		final int[] variants;
		int size;

		GroupData(int a, int b) {
			this.variants = new int[] { a, b };
		}
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		if (livingdata instanceof BucketSpawn) {
			return livingdata;
		}

		GroupData group;
		boolean baby = false;

		if (livingdata instanceof GroupData) {
			group = (GroupData) livingdata;
			baby = group.size >= 2;
		} else {
			group = new GroupData(this.rand.nextInt(4), this.rand.nextInt(4));
		}

		this.setVariant(group.variants[this.rand.nextInt(2)]);

		if (baby) {
			this.setGrowingAge(-24000);
		}

		++group.size;
		super.onInitialSpawn(difficulty, livingdata);
		return group;
	}

	/** Spawned from a bucket: keeps what the bucket says. */
	public static final class BucketSpawn implements IEntityLivingData {
	}

	protected boolean canDespawn() {
		return !this.isFromBucket() && !this.hasCustomName();
	}

	// ------------------------------------------------------------------ living

	public float getEyeHeight() {
		return this.height * 0.655F;
	}

	public boolean canBreatheUnderwater() {
		return true;
	}

	public boolean isPushedByWater() {
		return false;
	}

	/** (1.20's getMaxHeadXRot) */
	public int getVerticalFaceSpeed() {
		return 1;
	}

	public void onEntityUpdate() {
		int air = this.getAir();
		super.onEntityUpdate();

		// 1.20's handleAirSupply: out of water (or rain) it dries out
		if (!this.isAIDisabled() && !this.world.isRemote) {
			if (this.isEntityAlive() && !this.isWet()) {
				this.setAir(air - 1);

				if (this.getAir() == -20) {
					this.setAir(0);
					this.attackEntityFrom(DRY_OUT, 2.0F);
				}
			} else {
				this.setAir(MAX_AIR);
			}
		}
	}

	/** 1.20's rehydrate (a splash water bottle). */
	public void rehydrate() {
		this.setAir(Math.min(this.getAir() + 1800, MAX_AIR));
	}

	public void onLivingUpdate() {
		if (!this.world.isRemote) {
			if (this.playDeadTicks > 0) {
				--this.playDeadTicks;
			}

			if (this.huntingCooldown > 0) {
				--this.huntingCooldown;
			}

			this.dataManager.set(PLAYING_DEAD, Boolean.valueOf(this.playDeadTicks > 0 && !this.isAIDisabled()));
			this.checkStoppedAttacking();
		}

		super.onLivingUpdate();
	}

	/** 1.20's Axolotl.onStopAttacking: a player who killed what it was fighting gets Regeneration. */
	private void checkStoppedAttacking() {
		EntityLivingBase target = this.getAttackTarget();

		// (1.20's StopAttackingIfTargetInvalid: it forgets a dead target)
		if (target != null && (!target.isEntityAlive() || target.isDead)) {
			this.setAttackTarget((EntityLivingBase) null);
			target = null;
		}

		if (this.lastTarget != null && this.lastTarget != target) {
			EntityLivingBase old = this.lastTarget;

			if (old.getHealth() <= 0.0F) {
				DamageSource source = old.getLastDamageSource();
				Entity killer = source == null ? null : source.getEntity();

				if (killer instanceof EntityPlayer) {
					List<EntityPlayer> near = this.world.getEntitiesWithinAABB(EntityPlayer.class,
							this.getEntityBoundingBox().expandXyz(20.0D));

					if (near.contains(killer)) {
						this.applySupportingEffects((EntityPlayer) killer);
					}
				}
			}
		}

		this.lastTarget = target;
	}

	public void applySupportingEffects(EntityPlayer player) {
		PotionEffect regen = player.getActivePotionEffect(MobEffects.REGENERATION);

		if (regen == null || regen.getDuration() <= 2399) {
			int had = regen != null ? regen.getDuration() : 0;
			player.addPotionEffect(new PotionEffect(MobEffects.REGENERATION, Math.min(2400, 100 + had), 0));
			net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "husbandry/kill_axolotl_target"); // (1.20's The Healing Power of Friendship!)
		}

		player.removePotionEffect(MobEffects.MINING_FATIGUE);
	}

	/** After eating (killing) a fish or squid, it rests from hunting for 2 minutes. */
	public void onKillEntity(EntityLivingBase entityLivingIn) {
		super.onKillEntity(entityLivingIn);

		if (isHuntTarget(entityLivingIn)) {
			this.huntingCooldown = 2400;
		}
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		float health = this.getHealth();

		if (!this.world.isRemote && !this.isAIDisabled() && this.world.rand.nextInt(3) == 0
				&& ((float) this.world.rand.nextInt(3) < amount || health / this.getMaxHealth() < 0.5F) && amount < health
				&& this.isInWater() && (source.getEntity() != null || source.getSourceOfDamage() != null)
				&& !this.isPlayingDead() && !this.isEntityInvulnerable(source)) {
			this.playDeadTicks = TOTAL_PLAYDEAD_TIME;
		}

		return super.attackEntityFrom(source, amount);
	}

	public boolean attackEntityAsMob(Entity entityIn) {
		boolean hit = entityIn.attackEntityFrom(DamageSource.causeMobDamage(this),
				(float) ((int) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue()));

		if (hit) {
			this.applyEnchantments(this, entityIn);
			this.playSound(AeroSounds.AXOLOTL_ATTACK, 1.0F, 1.0F);
		}

		return hit;
	}

	/** In water it swims (no sinking); on land it walks. */
	public void func_191986_a(float strafe, float vertical, float forward) {
		if (this.isServerWorld() && this.isInWater()) {
			this.func_191958_b(strafe, vertical, forward, this.getAIMoveSpeed());
			this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.9D;
			this.motionY *= 0.9D;
			this.motionZ *= 0.9D;
			this.prevLimbSwingAmount = this.limbSwingAmount;
			double dx = this.posX - this.prevPosX;
			double dz = this.posZ - this.prevPosZ;
			float f = MathHelper.sqrt(dx * dx + dz * dz) * 4.0F;
			this.limbSwingAmount += (Math.min(f, 1.0F) - this.limbSwingAmount) * 0.4F;
			this.limbSwing += this.limbSwingAmount;
		} else {
			super.func_191986_a(strafe, vertical, forward);
		}
	}

	/** For the model: whether it is moving or turning (1.20's AxolotlModel). */
	public boolean isMovingForAnimation() {
		return this.motionX * this.motionX + this.motionZ * this.motionZ > 1.0E-7D
				|| this.rotationPitch != this.prevRotationPitch || this.rotationYaw != this.prevRotationYaw
				|| this.lastTickPosX != this.posX || this.lastTickPosZ != this.posZ;
	}

	// ------------------------------------------------------------------ interaction, breeding

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		if (AeroBucketable.pickup(player, hand, this)) {
			return true;
		}

		return super.processInteract(player, hand);
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == AeroItems.TROPICAL_FISH_BUCKET;
	}

	/** Feeding it a bucket of tropical fish gives back the water bucket (even in Creative, like 1.20). */
	protected void consumeItemFromStack(EntityPlayer player, ItemStack stack) {
		if (stack.getItem() == AeroItems.TROPICAL_FISH_BUCKET) {
			player.setHeldItem(player.getHeldItemMainhand() == stack ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND,
					new ItemStack(Items.WATER_BUCKET));
		} else {
			super.consumeItemFromStack(player, stack);
		}
	}

	public EntityAgeable createChild(EntityAgeable ageable) {
		EntityAxolotl baby = new EntityAxolotl(this.world);
		int variant;

		if (this.rand.nextInt(1200) == 0) {
			variant = 4; // blue
		} else {
			variant = this.rand.nextBoolean() || !(ageable instanceof EntityAxolotl) ? this.getVariant()
					: ((EntityAxolotl) ageable).getVariant();
		}

		baby.setVariant(variant);
		baby.enablePersistence();
		return baby;
	}

	public boolean canBeLeashedTo(EntityPlayer player) {
		return !this.getLeashed();
	}

	// ------------------------------------------------------------------ sounds

	protected SoundEvent getAmbientSound() {
		return this.isInWater() ? AeroSounds.AXOLOTL_IDLE_WATER : AeroSounds.AXOLOTL_IDLE_AIR;
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return AeroSounds.AXOLOTL_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.AXOLOTL_DEATH;
	}

	protected SoundEvent getSwimSound() {
		return AeroSounds.AXOLOTL_SWIM;
	}

	protected SoundEvent getSplashSound() {
		return AeroSounds.AXOLOTL_SPLASH;
	}

	// ------------------------------------------------------------------ targets

	/** 1.20's axolotl_hunt_targets: tropical fish, pufferfish, salmon, cod, squid, glow squid, tadpoles. */
	public static boolean isHuntTarget(Entity e) {
		return e instanceof EntityTropicalFish || e instanceof EntityAeroFish || e instanceof EntitySquid
				|| e instanceof EntityTadpole;
	}

	/** 1.20's axolotl_always_hostiles: drowned, guardians and elder guardians. */
	public static boolean isHostileTarget(Entity e) {
		return e instanceof EntityGuardian || e instanceof net.minecraft.entity.monster.EntityDrowned;
	}

	/** 1.20's AxolotlAi speed modifiers: in water, or 0.15 on land. */
	static double speed(EntityLivingBase e, double inWater) {
		return e.isInWater() ? inWater : 0.15D;
	}

	static boolean isWaterAt(World world, BlockPos pos) {
		IBlockState s = AeroWaterlogging.asFluid(world.getBlockState(pos));
		return s.getMaterial() == Material.WATER;
	}

	/** 1.20's BehaviorUtils.getRandomSwimmablePos: a spot in water. */
	@Nullable
	static Vec3d randomSwimPos(EntityLiving mob, int horizontal, int vertical) {
		EaglercraftRandom r = mob.getRNG();

		for (int i = 0; i < 10; ++i) {
			BlockPos p = new BlockPos(mob.posX + (double) (r.nextInt(2 * horizontal + 1) - horizontal),
					mob.posY + (double) (r.nextInt(2 * vertical + 1) - vertical),
					mob.posZ + (double) (r.nextInt(2 * horizontal + 1) - horizontal));

			if (isWaterAt(mob.world, p)) {
				return new Vec3d((double) p.getX() + 0.5D, (double) p.getY(), (double) p.getZ() + 0.5D);
			}
		}

		return null;
	}

	// ------------------------------------------------------------------ AI

	/** 1.20's PlayDead: lies still (healing) while the play-dead time lasts, in water. */
	static class AIPlayDead extends EntityAIBase {
		private final EntityAxolotl axolotl;

		AIPlayDead(EntityAxolotl axolotl) {
			this.axolotl = axolotl;
			this.setMutexBits(7);
		}

		public boolean shouldExecute() {
			return this.axolotl.playDeadTicks > 0 && this.axolotl.isInWater();
		}

		public boolean continueExecuting() {
			return this.shouldExecute();
		}

		public void startExecuting() {
			this.axolotl.getNavigator().clearPathEntity();
			this.axolotl.setAttackTarget((EntityLivingBase) null);
			this.axolotl.addPotionEffect(new PotionEffect(MobEffects.REGENERATION, 200, 0));
		}
	}

	/** 1.20's fight activity: chase (0.6 in water, 0.15 on land) and bite every second. */
	static class AIAttack extends EntityAIBase {
		private final EntityAxolotl axolotl;
		private int cooldown;
		private int repath;

		AIAttack(EntityAxolotl axolotl) {
			this.axolotl = axolotl;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			EntityLivingBase t = this.axolotl.getAttackTarget();
			return t != null && t.isEntityAlive() && !this.axolotl.isPlayingDead();
		}

		public boolean continueExecuting() {
			return this.shouldExecute();
		}

		public void startExecuting() {
			this.repath = 0;
		}

		public void resetTask() {
			this.axolotl.getNavigator().clearPathEntity();
		}

		public void updateTask() {
			EntityLivingBase t = this.axolotl.getAttackTarget();
			this.axolotl.getLookHelper().setLookPositionWithEntity(t, 30.0F, 30.0F);

			if (this.cooldown > 0) {
				--this.cooldown;
			}

			boolean reach = this.inReach(t);

			if (!reach && --this.repath <= 0) {
				this.repath = 4 + this.axolotl.getRNG().nextInt(7);
				double s = speed(this.axolotl, 0.6D);

				if (!this.axolotl.getNavigator().tryMoveToEntityLiving(t, s) && this.axolotl.isInWater()) {
					// (no swimming path: swim straight at it)
					this.axolotl.getMoveHelper().setMoveTo(t.posX, t.posY, t.posZ, s);
				}
			} else if (reach) {
				this.axolotl.getNavigator().clearPathEntity();
			}

			if (reach && this.cooldown <= 0 && this.axolotl.canEntityBeSeen(t)) {
				this.cooldown = 20;
				this.axolotl.swingArm(EnumHand.MAIN_HAND);
				this.axolotl.attackEntityAsMob(t);
			}
		}

		/** 1.20's isWithinMeleeAttackRange: its box grown by about 0.83 sideways touches the target. */
		private boolean inReach(EntityLivingBase t) {
			double grow = Math.sqrt(2.04D) - 0.6D;
			AxisAlignedBB box = this.axolotl.getEntityBoundingBox().expand(grow, 0.0D, grow);
			return box.intersectsWith(t.getEntityBoundingBox());
		}
	}

	/** 1.20's NEAREST_ATTACKABLE: something to hunt (or a guardian) in the water within 8 blocks. */
	static class AIHunt extends EntityAIBase {
		private final EntityAxolotl axolotl;
		private EntityLivingBase target;
		private int lost;

		AIHunt(EntityAxolotl axolotl) {
			this.axolotl = axolotl;
			this.setMutexBits(1);
		}

		private boolean valid(EntityLivingBase e, boolean starting) {
			if (e == null || e == this.axolotl || !e.isEntityAlive()) {
				return false;
			}

			if (starting) {
				if (!e.isInWater() || this.axolotl.getDistanceSqToEntity(e) > 64.0D || !this.axolotl.canEntityBeSeen(e)) {
					return false;
				}

				return isHostileTarget(e) || (isHuntTarget(e) && this.axolotl.huntingCooldown <= 0);
			}

			return this.axolotl.getDistanceSqToEntity(e) <= 256.0D;
		}

		public boolean shouldExecute() {
			if (this.axolotl.isInLove() || this.axolotl.isPlayingDead() || this.axolotl.getRNG().nextInt(10) != 0) {
				return false;
			}

			EntityLivingBase best = null;
			double bestD = Double.MAX_VALUE;

			for (EntityLivingBase e : this.axolotl.world.getEntitiesWithinAABB(EntityLivingBase.class,
					this.axolotl.getEntityBoundingBox().expandXyz(8.0D))) {
				if (this.valid(e, true)) {
					double d = this.axolotl.getDistanceSqToEntity(e);

					if (d < bestD) {
						bestD = d;
						best = e;
					}
				}
			}

			this.target = best;
			return best != null;
		}

		public boolean continueExecuting() {
			EntityLivingBase t = this.axolotl.getAttackTarget();

			if (t != this.target || this.axolotl.isInLove() || !this.valid(t, false)) {
				return false;
			}

			// (1.20 gives up after 10 seconds of not getting closer)
			if (!this.axolotl.getNavigator().noPath() || this.axolotl.getDistanceSqToEntity(t) < 9.0D) {
				this.lost = 0;
			} else if (++this.lost > 200) {
				return false;
			}

			return true;
		}

		public void startExecuting() {
			this.lost = 0;
			this.axolotl.setAttackTarget(this.target);
		}

		public void resetTask() {
			if (this.axolotl.getAttackTarget() == this.target) {
				this.axolotl.setAttackTarget((EntityLivingBase) null);
			}

			this.target = null;
		}
	}

	/** 1.20's TryFindWater (range 6, speed 0.15): on land, walk to water nearby. */
	static class AIFindWater extends EntityAIBase {
		private final EntityAxolotl axolotl;
		private int next;

		AIFindWater(EntityAxolotl axolotl) {
			this.axolotl = axolotl;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (this.axolotl.isInWater() || !this.axolotl.onGround || --this.next > 0) {
				return false;
			}

			this.next = 40;
			BlockPos me = new BlockPos(this.axolotl);
			BlockPos open = null;
			BlockPos any = null;

			for (int r = 1; r <= 6 && open == null; ++r) {
				for (int dx = -r; dx <= r && open == null; ++dx) {
					for (int dz = -r; dz <= r && open == null; ++dz) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
							continue;
						}

						for (int dy = -1; dy <= 1; ++dy) {
							BlockPos p = me.add(dx, dy, dz);

							if (this.axolotl.world.getBlockState(p).getMaterial() == Material.WATER) {
								if (this.axolotl.world.isAirBlock(p.up())) {
									open = p;
									break;
								}

								if (any == null) {
									any = p;
								}
							}
						}
					}
				}
			}

			BlockPos to = open != null ? open : any;
			return to != null && this.axolotl.getNavigator().tryMoveToXYZ((double) to.getX() + 0.5D, (double) to.getY(),
					(double) to.getZ() + 0.5D, 0.15D);
		}

		public boolean continueExecuting() {
			return !this.axolotl.getNavigator().noPath() && !this.axolotl.isInWater();
		}
	}

	/** 1.20's RandomStroll.swim(0.5) in water and stroll(0.15) on land, whenever it has nowhere to go. */
	static class AIStroll extends EntityAIBase {
		private final EntityAxolotl axolotl;

		AIStroll(EntityAxolotl axolotl) {
			this.axolotl = axolotl;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (!this.axolotl.getNavigator().noPath() || this.axolotl.getRNG().nextInt(10) != 0) {
				return false;
			}

			Vec3d to;
			double speed;

			if (this.axolotl.isInWater()) {
				to = randomSwimPos(this.axolotl, 10, 7);
				speed = 0.5D;
			} else {
				to = RandomPositionGenerator.findRandomTarget(this.axolotl, 10, 7);
				speed = 0.15D;
			}

			return to != null && this.axolotl.getNavigator().tryMoveToXYZ(to.xCoord, to.yCoord, to.zCoord, speed);
		}

		public boolean continueExecuting() {
			return !this.axolotl.getNavigator().noPath();
		}
	}

	/**
	 * 1.20's AxolotlMoveControl (SmoothSwimmingMoveControl: turns up to 85
	 * degrees a tick, swims along its pitch at a tenth of its speed, walks at
	 * half speed, slower while turning). Not while playing dead.
	 */
	static class MoveHelper extends EntityMoveHelper {
		private final EntityAxolotl axolotl;

		MoveHelper(EntityAxolotl axolotl) {
			super(axolotl);
			this.axolotl = axolotl;
		}

		public void onUpdateMoveHelper() {
			if (this.axolotl.isPlayingDead()) {
				this.stop();
				return;
			}

			if (this.action != EntityMoveHelper.Action.MOVE_TO) {
				this.stop();
				return;
			}

			double d0 = this.posX - this.axolotl.posX;
			double d1 = this.posY - this.axolotl.posY;
			double d2 = this.posZ - this.axolotl.posZ;
			double d3 = d0 * d0 + d1 * d1 + d2 * d2;
			boolean water = this.axolotl.isInWater();

			if (!water) {
				this.action = EntityMoveHelper.Action.WAIT;
			}

			if (d3 < 2.500000277905201E-7D) {
				this.axolotl.func_191989_p(0.0F);
				return;
			}

			float f = (float) (MathHelper.atan2(d2, d0) * (180D / Math.PI)) - 90.0F;
			this.axolotl.rotationYaw = this.limitAngle(this.axolotl.rotationYaw, f, 85.0F);
			this.axolotl.renderYawOffset = this.axolotl.rotationYaw;
			this.axolotl.rotationYawHead = this.axolotl.rotationYaw;
			float f1 = (float) (this.speed
					* this.axolotl.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());

			if (water) {
				this.axolotl.setAIMoveSpeed(f1 * 0.1F);
				double d4 = Math.sqrt(d0 * d0 + d2 * d2);

				if (Math.abs(d1) > 1.0E-5D || Math.abs(d4) > 1.0E-5D) {
					float f3 = -((float) (MathHelper.atan2(d1, d4) * (180D / Math.PI)));
					f3 = MathHelper.clamp(MathHelper.wrapDegrees(f3), -85.0F, 85.0F);
					this.axolotl.rotationPitch = this.limitAngle(this.axolotl.rotationPitch, f3, 5.0F);
				}

				float f6 = MathHelper.cos(this.axolotl.rotationPitch * 0.017453292F);
				float f4 = MathHelper.sin(this.axolotl.rotationPitch * 0.017453292F);
				this.axolotl.func_191989_p(f6 * f1);
				this.axolotl.setMoveForward(-f4 * f1);

				if (this.axolotl.getNavigator().noPath() && d3 < 0.25D) {
					this.action = EntityMoveHelper.Action.WAIT;
				}
			} else {
				float f5 = Math.abs(MathHelper.wrapDegrees(this.axolotl.rotationYaw - f));
				float turning = 1.0F - MathHelper.clamp((f5 - 10.0F) / 50.0F, 0.0F, 1.0F);
				this.axolotl.setAIMoveSpeed(f1 * 0.5F * turning);
			}
		}

		private void stop() {
			this.axolotl.setAIMoveSpeed(0.0F);
			this.axolotl.func_191989_p(0.0F);
			this.axolotl.setMoveStrafing(0.0F);
			this.axolotl.setMoveForward(0.0F);
		}
	}

	/**
	 * 1.20's AxolotlLookControl (SmoothSwimmingLookControl): turns its head
	 * (and its pitch) toward what it looks at, its body follows when the head
	 * turns more than 20 degrees, and it levels out when it has nowhere to go.
	 * Not while playing dead.
	 */
	static class LookHelper extends EntityLookHelper {
		private final EntityAxolotl axolotl;
		private int lookAtCooldown;
		private double lx, ly, lz;
		private float yawSpeed = 10.0F, pitchSpeed = 1.0F;

		LookHelper(EntityAxolotl axolotl) {
			super(axolotl);
			this.axolotl = axolotl;
		}

		public void setLookPositionWithEntity(Entity entityIn, float deltaYaw, float deltaPitch) {
			double y = entityIn instanceof EntityLivingBase ? entityIn.posY + (double) entityIn.getEyeHeight()
					: (entityIn.getEntityBoundingBox().minY + entityIn.getEntityBoundingBox().maxY) / 2.0D;
			this.setLookPosition(entityIn.posX, y, entityIn.posZ, deltaYaw, deltaPitch);
		}

		public void setLookPosition(double x, double y, double z, float deltaYaw, float deltaPitch) {
			super.setLookPosition(x, y, z, deltaYaw, deltaPitch);
			this.lx = x;
			this.ly = y;
			this.lz = z;
			this.yawSpeed = deltaYaw;
			this.pitchSpeed = Math.min(deltaPitch, 1.0F);
			this.lookAtCooldown = 2;
		}

		public void onUpdateLook() {
			if (this.axolotl.isPlayingDead()) {
				return;
			}

			EntityAxolotl m = this.axolotl;

			if (this.lookAtCooldown > 0) {
				--this.lookAtCooldown;
				double d0 = this.lx - m.posX;
				double d1 = this.ly - (m.posY + (double) m.getEyeHeight());
				double d2 = this.lz - m.posZ;
				double h = Math.sqrt(d0 * d0 + d2 * d2);

				if (Math.abs(d0) > 1.0E-5D || Math.abs(d2) > 1.0E-5D) {
					float yaw = (float) (MathHelper.atan2(d2, d0) * (180D / Math.PI)) - 90.0F;
					m.rotationYawHead = towards(m.rotationYawHead, yaw + 20.0F, this.yawSpeed);
				}

				if (Math.abs(d1) > 1.0E-5D || h > 1.0E-5D) {
					float pitch = (float) (-(MathHelper.atan2(d1, h) * (180D / Math.PI)));
					m.rotationPitch = towards(m.rotationPitch, pitch + 10.0F, this.pitchSpeed);
				}
			} else {
				if (m.getNavigator().noPath()) {
					m.rotationPitch = towards(m.rotationPitch, 0.0F, 5.0F);
				}

				m.rotationYawHead = towards(m.rotationYawHead, m.renderYawOffset, this.yawSpeed);
			}

			float f = MathHelper.wrapDegrees(m.rotationYawHead - m.renderYawOffset);

			if (f < -20.0F) {
				m.renderYawOffset -= 4.0F;
			} else if (f > 20.0F) {
				m.renderYawOffset += 4.0F;
			}
		}

		private static float towards(float from, float to, float max) {
			float f = MathHelper.wrapDegrees(to - from);
			return from + MathHelper.clamp(f, -max, max);
		}
	}
}
