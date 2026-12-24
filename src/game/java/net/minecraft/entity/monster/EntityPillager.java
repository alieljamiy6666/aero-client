package net.minecraft.entity.monster;

import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.IRangedAttackMob;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.AeroSounds;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemCrossbow;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the pillager, a crossbow illager. It comes in
 * patrols (a captain with the ominous banner and a few others), lives at
 * pillager outposts and joins raids. It shoots from up to 8 blocks: loads,
 * waits a second or two, fires.
 */
public class EntityPillager extends AbstractIllager implements IRangedAttackMob {
	private static final DataParameter<Boolean> IS_CHARGING_CROSSBOW = EntityDataManager.<Boolean>createKey(13,
			DataSerializers.BOOLEAN);
	/** (1.20's Mob.isAggressive, set by the hold-ground goal of patrols) */
	boolean aggressive;

	public EntityPillager(World worldIn) {
		super(worldIn);
		this.setSize(0.6F, 1.95F);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(2, new HoldGroundAttackGoal(this, 10.0F));
		this.tasks.addTask(3, new CrossbowAttackGoal(this, 1.0D, 8.0F));
		this.tasks.addTask(8, new EntityAIWander(this, 0.6D));
		this.tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 15.0F, 1.0F));
		this.tasks.addTask(10, new EntityAIWatchClosest(this, net.minecraft.entity.EntityLiving.class, 15.0F));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, new Class[] { AbstractIllager.class }));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, true));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityVillager>(this, EntityVillager.class, false));
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityIronGolem>(this, EntityIronGolem.class, true));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.35D);
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(24.0D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(IS_CHARGING_CROSSBOW, Boolean.valueOf(false));
	}

	public boolean isChargingCrossbow() {
		return this.dataManager.get(IS_CHARGING_CROSSBOW).booleanValue();
	}

	public void setChargingCrossbow(boolean charging) {
		this.dataManager.set(IS_CHARGING_CROSSBOW, Boolean.valueOf(charging));
	}

	public boolean isHoldingCrossbow() {
		return this.getHeldItemMainhand().getItem() instanceof ItemCrossbow;
	}

	/** 1.20's Pillager.getArmPose. */
	public AbstractIllager.IllagerArmPose func_193077_p() {
		if (this.isChargingCrossbow()) {
			return AbstractIllager.IllagerArmPose.CROSSBOW_CHARGE;
		} else if (this.isHoldingCrossbow()) {
			return AbstractIllager.IllagerArmPose.CROSSBOW_HOLD;
		} else {
			return this.aggressive ? AbstractIllager.IllagerArmPose.ATTACKING : AbstractIllager.IllagerArmPose.NEUTRAL;
		}
	}

	public double getYOffset() {
		return -0.6D;
	}

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(AeroItems.CROSSBOW));
		this.setEnchantmentBasedOnDifficulty(difficulty);

		// 1.20's enchantSpawnedWeapon: 1 in 300 get Piercing too
		if (this.rand.nextInt(300) == 0 && this.isHoldingCrossbow()) {
			ItemStack c = this.getHeldItemMainhand();
			Map<Enchantment, Integer> map = EnchantmentHelper.getEnchantments(c);
			Enchantment piercing = Enchantment.getEnchantmentByLocation("piercing");

			if (piercing != null && !map.containsKey(piercing)) {
				map.put(piercing, Integer.valueOf(1));
				EnchantmentHelper.setEnchantments(map, c);
			}
		}

		return super.onInitialSpawn(difficulty, livingdata);
	}

	/** 1.20's checkPatrollingMonsterSpawnRules: any sky light, block light 8 or less. */
	public boolean getCanSpawnHere() {
		BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);
		return this.world.getDifficulty() != EnumDifficulty.PEACEFUL
				&& this.world.getLightFor(EnumSkyBlock.BLOCK, pos) <= 8
				&& this.world.getBlockState(pos.down()).isFullyOpaque();
	}

	public int getMaxSpawnedInChunk() {
		return 1;
	}

	protected SoundEvent getAmbientSound() {
		return AeroSounds.PILLAGER_AMBIENT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.PILLAGER_DEATH;
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return AeroSounds.PILLAGER_HURT;
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return null;
	}

	/** 1.20's CrossbowAttackMob.performCrossbowAttack(this, 1.6F). */
	public void attackEntityWithRangedAttack(EntityLivingBase target, float distanceFactor) {
		ItemStack crossbow = this.getHeldItemMainhand();

		if (crossbow.getItem() instanceof ItemCrossbow) {
			ItemCrossbow.shootAll(this.world, this, EnumHand.MAIN_HAND, crossbow, 1.6F,
					(float) (14 - this.world.getDifficulty().getDifficultyId() * 4), target);
			ItemCrossbow.setCharged(crossbow, false);
		}
	}

	public void setSwingingArms(boolean swingingArms) {
	}

	/**
	 * 1.20's RangedCrossbowAttackGoal: walk until within range (8 blocks) and
	 * seen for a quarter second, load the crossbow, wait 1-2 seconds, shoot.
	 */
	static class CrossbowAttackGoal extends EntityAIBase {
		private final EntityPillager mob;
		private final double speed;
		private final float attackRadiusSqr;
		private int state; // 0 uncharged, 1 charging, 2 charged, 3 ready
		private int seeTime, attackDelay, updatePathDelay;

		CrossbowAttackGoal(EntityPillager mob, double speed, float radius) {
			this.mob = mob;
			this.speed = speed;
			this.attackRadiusSqr = radius * radius;
			this.setMutexBits(3);
		}

		private boolean validTarget() {
			return this.mob.getAttackTarget() != null && this.mob.getAttackTarget().isEntityAlive();
		}

		public boolean shouldExecute() {
			return this.validTarget() && this.mob.isHoldingCrossbow();
		}

		public boolean continueExecuting() {
			return this.validTarget() && (this.shouldExecute() || !this.mob.getNavigator().noPath())
					&& this.mob.isHoldingCrossbow();
		}

		public void resetTask() {
			this.mob.aggressive = false;
			this.mob.setAttackTarget(null);
			this.seeTime = 0;

			if (this.mob.isHandActive()) {
				this.mob.resetActiveHand();
				this.mob.setChargingCrossbow(false);
				ItemCrossbow.setCharged(this.mob.getHeldItemMainhand(), false);
			}

			this.state = 0;
		}

		public void updateTask() {
			EntityLivingBase t = this.mob.getAttackTarget();

			if (t == null) {
				return;
			}

			boolean canSee = this.mob.getEntitySenses().canSee(t);
			boolean saw = this.seeTime > 0;

			if (canSee != saw) {
				this.seeTime = 0;
			}

			if (canSee) {
				++this.seeTime;
			} else {
				--this.seeTime;
			}

			double d = this.mob.getDistanceSqToEntity(t);
			boolean approach = (d > this.attackRadiusSqr || this.seeTime < 5) && this.attackDelay == 0;

			if (approach) {
				if (--this.updatePathDelay <= 0) {
					this.mob.getNavigator().tryMoveToEntityLiving(t, this.state == 0 ? this.speed : this.speed * 0.5D);
					this.updatePathDelay = 20 + this.mob.getRNG().nextInt(21);
				}
			} else {
				this.updatePathDelay = 0;
				this.mob.getNavigator().clearPathEntity();
			}

			this.mob.getLookHelper().setLookPositionWithEntity(t, 30.0F, 30.0F);

			if (this.state == 0) {
				if (!approach) {
					this.mob.setActiveHand(EnumHand.MAIN_HAND);
					this.state = 1;
					this.mob.setChargingCrossbow(true);
				}
			} else if (this.state == 1) {
				if (!this.mob.isHandActive()) {
					this.state = 0;
				}

				if (this.mob.getItemInUseMaxCount() >= ItemCrossbow.chargeDuration(this.mob.getHeldItemMainhand())) {
					this.mob.stopActiveHand();
					this.state = 2;
					this.attackDelay = 20 + this.mob.getRNG().nextInt(20);
					this.mob.setChargingCrossbow(false);
				}
			} else if (this.state == 2) {
				if (--this.attackDelay <= 0) {
					this.attackDelay = 0;
					this.state = 3;
				}
			} else if (this.state == 3 && canSee) {
				this.mob.attackEntityWithRangedAttack(t, 1.0F);
				ItemCrossbow.setCharged(this.mob.getHeldItemMainhand(), false);
				this.state = 0;
			}
		}
	}

	/**
	 * 1.20's HoldGroundAttackGoal: a patrol that has a target holds its ground
	 * (calling the others in) until the target comes within 10 blocks, then
	 * attacks together.
	 */
	static class HoldGroundAttackGoal extends EntityAIBase {
		private final EntityPillager mob;
		private final float hostileRadiusSqr;

		HoldGroundAttackGoal(EntityPillager mob, float radius) {
			this.mob = mob;
			this.hostileRadiusSqr = radius * radius;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			EntityLivingBase hurtBy = this.mob.getAITarget();
			return this.mob.aeroRaidId == 0 && this.mob.aeroPatrolling && this.mob.getAttackTarget() != null
					&& !this.mob.aggressive && !(hurtBy instanceof EntityPlayer);
		}

		private java.util.List<EntityMob> nearbyRaiders() {
			java.util.List<EntityMob> out = new java.util.ArrayList<EntityMob>();

			for (EntityMob e : this.mob.world.getEntitiesWithinAABB(EntityMob.class,
					this.mob.getEntityBoundingBox().expandXyz(8.0D))) {
				if (e != this.mob && AeroRaider.isRaider(e)) {
					out.add(e);
				}
			}

			return out;
		}

		public void startExecuting() {
			this.mob.getNavigator().clearPathEntity();

			for (EntityMob e : this.nearbyRaiders()) {
				e.setAttackTarget(this.mob.getAttackTarget());
			}
		}

		public void resetTask() {
			EntityLivingBase t = this.mob.getAttackTarget();

			if (t != null) {
				for (EntityMob e : this.nearbyRaiders()) {
					e.setAttackTarget(t);

					if (e instanceof EntityPillager) {
						((EntityPillager) e).aggressive = true;
					}
				}

				this.mob.aggressive = true;
			}
		}

		public void updateTask() {
			EntityLivingBase t = this.mob.getAttackTarget();

			if (t != null) {
				if (this.mob.getDistanceSqToEntity(t) > this.hostileRadiusSqr) {
					this.mob.getLookHelper().setLookPositionWithEntity(t, 30.0F, 30.0F);

					if (this.mob.getRNG().nextInt(50) == 0) {
						this.mob.playLivingSound();
					}
				} else {
					this.mob.aggressive = true;
				}
			}
		}
	}
}
