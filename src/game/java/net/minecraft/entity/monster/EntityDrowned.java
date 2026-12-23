package net.minecraft.entity.monster;

import javax.annotation.Nullable;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.IRangedAttackMob;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackRanged;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIZombieAttack;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.passive.EntityAxolotl;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityTrident;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemStack;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.pathfinding.PathNavigateSwimmer;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeRiver;

/**
 * Aero Client (Minecraft 1.20): the drowned, the zombie of the oceans and
 * rivers. It swims after players and other prey that are in water (and after
 * anything at night), comes onto land at night, goes back to the water by
 * day, and burns in sunlight out of water. Some carry a trident (thrown at
 * whoever they fight, and dropped 8.5% of the time) or a fishing rod, a few a
 * nautilus shell. A zombie that stays under water for 30 seconds becomes
 * one.
 */
public class EntityDrowned extends EntityZombie implements IRangedAttackMob {
	public static final float NAUTILUS_SHELL_CHANCE = 0.03F;
	private boolean searchingForLand;
	private final PathNavigate waterNavigator;
	private final PathNavigate groundNavigator;

	public EntityDrowned(World worldIn) {
		super(worldIn);
		this.stepHeight = 1.0F;
		this.moveHelper = new MoveHelper(this);
		this.setPathPriority(PathNodeType.WATER, 0.0F);
		this.waterNavigator = new PathNavigateSwimmer(this, worldIn);
		this.groundNavigator = new PathNavigateGround(this, worldIn);
	}

	protected void applyEntityAI() {
		this.tasks.addTask(1, new AIGoToWater(this, 1.0D));
		this.tasks.addTask(2, new AITridentAttack(this));
		this.tasks.addTask(2, new AIAttack(this, 1.0D, false));
		this.tasks.addTask(5, new AIGoToBeach(this, 1.0D));
		this.tasks.addTask(6, new AISwimUp(this, 1.0D));
		this.tasks.addTask(7, new EntityAIWander(this, 1.0D));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, new Class[] { EntityDrowned.class }));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, 10, true,
				false, e -> this.okTarget(e)));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityVillager>(this, EntityVillager.class, false));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityIronGolem>(this, EntityIronGolem.class, true));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityAxolotl>(this, EntityAxolotl.class, true,
				false));
		// (1.20: baby turtles on land)
		this.targetTasks.addTask(5, new EntityAINearestAttackableTarget<net.minecraft.entity.passive.EntityTurtle>(this,
				net.minecraft.entity.passive.EntityTurtle.class, 10, true, false, net.minecraft.entity.passive.EntityTurtle.BABY_ON_LAND));
	}

	protected void initEntityAI() {
		// (1.20's Zombie.registerGoals without the land-only swimming: drowned swim under water)
		this.tasks.addTask(8, new net.minecraft.entity.ai.EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(8, new net.minecraft.entity.ai.EntityAILookIdle(this));
		this.tasks.addTask(4, new net.minecraft.entity.ai.AeroAIRemoveTurtleEgg(this, 1.0D, 3));
		this.applyEntityAI();
	}

	// ------------------------------------------------------------------ spawning

	/**
	 * 1.20's checkDrownedSpawnRules: in water over water, dark, and then 1 in 15
	 * in rivers, or 1 in 40 more than 5 blocks under sea level.
	 */
	public boolean getCanSpawnHere() {
		BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);

		if (this.world.getBlockState(pos.down()).getMaterial() != Material.WATER
				|| this.world.getBlockState(pos).getMaterial() != Material.WATER
				|| this.world.getDifficulty() == EnumDifficulty.PEACEFUL || !this.isValidLightLevel()) {
			return false;
		}

		Biome biome = this.world.getBiome(pos);

		if (biome instanceof BiomeRiver) {
			return this.rand.nextInt(15) == 0;
		}

		return this.rand.nextInt(40) == 0 && pos.getY() < this.world.getSeaLevel() - 5;
	}

	public boolean isNotColliding() {
		return this.world.checkNoEntityCollision(this.getEntityBoundingBox(), this)
				&& this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty();
	}

	protected void setEquipmentBasedOnDifficulty(DifficultyInstance difficulty) {
		// 1.20's populateDefaultEquipmentSlots: 1 in 10 hold something, 10 in 16 of them a trident
		if ((double) this.rand.nextFloat() > 0.9D) {
			int i = this.rand.nextInt(16);

			if (i < 10) {
				this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(AeroItems.TRIDENT));
			} else {
				this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.FISHING_ROD));
			}
		}
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		livingdata = super.onInitialSpawn(difficulty, livingdata);

		if (this.getItemStackFromSlot(EntityEquipmentSlot.OFFHAND).func_190926_b()
				&& this.rand.nextFloat() < NAUTILUS_SHELL_CHANCE) {
			this.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, new ItemStack(AeroItems.NAUTILUS_SHELL));
			this.inventoryHandsDropChances[EntityEquipmentSlot.OFFHAND.getIndex()] = 2.0F;
		}

		return livingdata;
	}

	protected boolean func_190730_o() {
		return true; // (burns in daylight; water puts it out)
	}

	/** (1.20: drowned don't turn into anything) */
	protected boolean aeroConvertsInWater() {
		return false;
	}

	// ------------------------------------------------------------------ targets and swimming

	/** 1.20's okTarget: anything at night; by day only what's in the water. */
	public boolean okTarget(@Nullable EntityLivingBase target) {
		return target != null && (!this.world.isDaytime() || target.isInWater());
	}

	public boolean wantsToSwim() {
		if (this.searchingForLand) {
			return true;
		}

		EntityLivingBase t = this.getAttackTarget();
		return t != null && t.isInWater();
	}

	public void setSearchingForLand(boolean searchingForLand) {
		this.searchingForLand = searchingForLand;
	}

	public void onUpdate() {
		super.onUpdate();

		// 1.20's updateSwimming: the swimming navigator under water when it wants to swim
		if (!this.world.isRemote) {
			PathNavigate want = this.isServerWorld() && this.isInWater() && this.wantsToSwim() ? this.waterNavigator
					: this.groundNavigator;

			if (this.navigator != want) {
				this.navigator.clearPathEntity();
				this.navigator = want;
			}
		}
	}

	public void func_191986_a(float strafe, float vertical, float forward) {
		if (this.isServerWorld() && this.isInWater() && this.wantsToSwim()) {
			this.func_191958_b(strafe, vertical, forward, 0.01F);
			this.moveEntity(net.minecraft.entity.MoverType.SELF, this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.9D;
			this.motionY *= 0.9D;
			this.motionZ *= 0.9D;
		} else {
			super.func_191986_a(strafe, vertical, forward);
		}
	}

	public boolean isPushedByWater() {
		return !this.wantsToSwim();
	}

	// ------------------------------------------------------------------ the trident

	public void attackEntityWithRangedAttack(EntityLivingBase target, float distanceFactor) {
		EntityTrident trident = new EntityTrident(this.world, this, new ItemStack(AeroItems.TRIDENT));
		double d0 = target.posX - this.posX;
		double d1 = target.getEntityBoundingBox().minY + (double) (target.height / 3.0F) - trident.posY;
		double d2 = target.posZ - this.posZ;
		double d3 = (double) MathHelper.sqrt(d0 * d0 + d2 * d2);
		trident.setThrowableHeading(d0, d1 + d3 * 0.20000000298023224D, d2, 1.6F,
				(float) (14 - this.world.getDifficulty().getDifficultyId() * 4));
		this.playSound(AeroSounds.DROWNED_SHOOT, 1.0F, 1.0F / (this.getRNG().nextFloat() * 0.4F + 0.8F));
		this.world.spawnEntityInWorld(trident);
	}

	public void setSwingingArms(boolean swingingArms) {
	}

	// ------------------------------------------------------------------ sounds and drops

	protected SoundEvent getAmbientSound() {
		return this.isInWater() ? AeroSounds.DROWNED_AMBIENT_WATER : AeroSounds.DROWNED_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return this.isInWater() ? AeroSounds.DROWNED_HURT_WATER : AeroSounds.DROWNED_HURT;
	}

	protected SoundEvent getDeathSound() {
		return this.isInWater() ? AeroSounds.DROWNED_DEATH_WATER : AeroSounds.DROWNED_DEATH;
	}

	protected SoundEvent func_190731_di() {
		return AeroSounds.DROWNED_STEP;
	}

	protected SoundEvent getSwimSound() {
		return AeroSounds.DROWNED_SWIM;
	}

	protected ItemStack func_190732_dj() {
		return ItemStack.field_190927_a; // (no skull)
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return new ResourceLocation("entities/drowned");
	}

	// ------------------------------------------------------------------ AI

	/** 1.20's DrownedMoveControl: swims towards where it's going, rising towards a target above it. */
	static class MoveHelper extends EntityMoveHelper {
		private final EntityDrowned drowned;

		MoveHelper(EntityDrowned drowned) {
			super(drowned);
			this.drowned = drowned;
		}

		public void onUpdateMoveHelper() {
			EntityLivingBase target = this.drowned.getAttackTarget();

			if (this.drowned.wantsToSwim() && this.drowned.isInWater()) {
				if (target != null && target.posY > this.drowned.posY || this.drowned.searchingForLand) {
					this.drowned.motionY += 0.002D;
				}

				if (this.action != EntityMoveHelper.Action.MOVE_TO || this.drowned.getNavigator().noPath()) {
					this.drowned.setAIMoveSpeed(0.0F);
					return;
				}

				double d0 = this.posX - this.drowned.posX;
				double d1 = this.posY - this.drowned.posY;
				double d2 = this.posZ - this.drowned.posZ;
				double d3 = (double) MathHelper.sqrt(d0 * d0 + d1 * d1 + d2 * d2);
				d1 = d1 / d3;
				float f = (float) (MathHelper.atan2(d2, d0) * (180D / Math.PI)) - 90.0F;
				this.drowned.rotationYaw = this.limitAngle(this.drowned.rotationYaw, f, 90.0F);
				this.drowned.renderYawOffset = this.drowned.rotationYaw;
				float f1 = (float) (this.speed
						* this.drowned.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
				float f2 = this.drowned.getAIMoveSpeed() + (f1 - this.drowned.getAIMoveSpeed()) * 0.125F;
				this.drowned.setAIMoveSpeed(f2);
				this.drowned.motionX += (double) f2 * d0 * 0.005D;
				this.drowned.motionY += (double) f2 * d1 * 0.1D;
				this.drowned.motionZ += (double) f2 * d2 * 0.005D;
			} else {
				if (!this.drowned.onGround) {
					this.drowned.motionY -= 0.008D;
				}

				super.onUpdateMoveHelper();
			}
		}
	}

	/** 1.20's DrownedGoToWaterGoal: by day, on land, walk to water within 10 blocks. */
	static class AIGoToWater extends EntityAIBase {
		private final EntityDrowned mob;
		private final double speed;
		private double wantedX, wantedY, wantedZ;

		AIGoToWater(EntityDrowned mob, double speed) {
			this.mob = mob;
			this.speed = speed;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (!this.mob.world.isDaytime() || this.mob.isInWater()) {
				return false;
			}

			Vec3d v = this.waterPos();

			if (v == null) {
				return false;
			}

			this.wantedX = v.xCoord;
			this.wantedY = v.yCoord;
			this.wantedZ = v.zCoord;
			return true;
		}

		public boolean continueExecuting() {
			return !this.mob.getNavigator().noPath();
		}

		public void startExecuting() {
			this.mob.getNavigator().tryMoveToXYZ(this.wantedX, this.wantedY, this.wantedZ, this.speed);
		}

		@Nullable
		private Vec3d waterPos() {
			BlockPos me = new BlockPos(this.mob);

			for (int i = 0; i < 10; ++i) {
				BlockPos p = me.add(this.mob.rand.nextInt(20) - 10, 2 - this.mob.rand.nextInt(8), this.mob.rand.nextInt(20) - 10);

				if (this.mob.world.getBlockState(p).getMaterial() == Material.WATER) {
					return new Vec3d((double) p.getX(), (double) p.getY(), (double) p.getZ());
				}
			}

			return null;
		}
	}

	/** 1.20's DrownedGoToBeachGoal: at night, near the surface, swim to land. */
	static class AIGoToBeach extends EntityAIBase {
		private final EntityDrowned mob;
		private final double speed;
		private BlockPos target;
		private int timeout;

		AIGoToBeach(EntityDrowned mob, double speed) {
			this.mob = mob;
			this.speed = speed;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (this.mob.world.isDaytime() || !this.mob.isInWater() || this.mob.posY < (double) (this.mob.world.getSeaLevel() - 3)
					|| this.mob.rand.nextInt(20) != 0) {
				return false;
			}

			BlockPos me = new BlockPos(this.mob);

			for (int i = 0; i < 40; ++i) {
				BlockPos p = me.add(this.mob.rand.nextInt(17) - 8, this.mob.rand.nextInt(5) - 1, this.mob.rand.nextInt(17) - 8);

				if (this.mob.world.isAirBlock(p.up()) && this.mob.world.isAirBlock(p.up(2))
						&& this.mob.world.getBlockState(p).isFullyOpaque()) {
					this.target = p.up();
					return true;
				}
			}

			return false;
		}

		public boolean continueExecuting() {
			return !this.mob.world.isDaytime() && this.timeout > 0 && !this.mob.getNavigator().noPath();
		}

		public void startExecuting() {
			this.mob.setSearchingForLand(false);
			this.mob.navigator = this.mob.groundNavigator;
			this.timeout = 1200;
			this.mob.getNavigator().tryMoveToXYZ((double) this.target.getX() + 0.5D, (double) this.target.getY(),
					(double) this.target.getZ() + 0.5D, this.speed);
		}

		public void updateTask() {
			--this.timeout;
		}
	}

	/** 1.20's DrownedSwimUpGoal: at night, deep under water, swim up to the surface. */
	static class AISwimUp extends EntityAIBase {
		private final EntityDrowned mob;
		private final double speed;
		private boolean stuck;

		AISwimUp(EntityDrowned mob, double speed) {
			this.mob = mob;
			this.speed = speed;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			return !this.mob.world.isDaytime() && this.mob.isInWater()
					&& this.mob.posY < (double) (this.mob.world.getSeaLevel() - 2);
		}

		public boolean continueExecuting() {
			return this.shouldExecute() && !this.stuck;
		}

		public void updateTask() {
			if (this.mob.posY < (double) (this.mob.world.getSeaLevel() - 1)
					&& (this.mob.getNavigator().noPath() || this.closeToNextPos())) {
				Vec3d v = new Vec3d(this.mob.posX + (double) (this.mob.rand.nextInt(9) - 4),
						(double) (this.mob.world.getSeaLevel() - 1), this.mob.posZ + (double) (this.mob.rand.nextInt(9) - 4));

				if (!this.mob.getNavigator().tryMoveToXYZ(v.xCoord, v.yCoord, v.zCoord, this.speed)) {
					this.stuck = true;
				}
			}
		}

		private boolean closeToNextPos() {
			net.minecraft.pathfinding.Path path = this.mob.getNavigator().getPath();

			if (path != null && !path.isFinished()) {
				Vec3d v = path.getPosition(this.mob);
				return this.mob.getDistanceSq(v.xCoord, v.yCoord, v.zCoord) < 4.0D;
			}

			return false;
		}

		public void startExecuting() {
			this.mob.setSearchingForLand(true);
			this.stuck = false;
		}

		public void resetTask() {
			this.mob.setSearchingForLand(false);
		}
	}

	/** 1.20's DrownedAttackGoal: the zombie attack, at whatever okTarget allows. */
	static class AIAttack extends EntityAIZombieAttack {
		private final EntityDrowned drowned;

		AIAttack(EntityDrowned drowned, double speed, boolean memory) {
			super(drowned, speed, memory);
			this.drowned = drowned;
		}

		public boolean shouldExecute() {
			return super.shouldExecute() && this.drowned.okTarget(this.drowned.getAttackTarget());
		}

		public boolean continueExecuting() {
			return super.continueExecuting() && this.drowned.okTarget(this.drowned.getAttackTarget());
		}
	}

	/** 1.20's DrownedTridentAttackGoal: with a trident, throw it every 2 seconds from up to 10 blocks. */
	static class AITridentAttack extends EntityAIAttackRanged {
		private final EntityDrowned drowned;

		AITridentAttack(EntityDrowned drowned) {
			super(drowned, 1.0D, 40, 10.0F);
			this.drowned = drowned;
		}

		public boolean shouldExecute() {
			return super.shouldExecute() && this.drowned.getHeldItemMainhand().getItem() == AeroItems.TRIDENT;
		}

		public void startExecuting() {
			super.startExecuting();
			this.drowned.setArmsRaised(true);
			this.drowned.setActiveHand(EnumHand.MAIN_HAND);
		}

		public void resetTask() {
			super.resetTask();
			this.drowned.resetActiveHand();
			this.drowned.setArmsRaised(false);
		}
	}
}
