package net.minecraft.entity.passive;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.material.Material;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateSwimmer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): 1.20's AbstractFish and AbstractSchoolingFish,
 * for the cod, the salmon and the pufferfish. A fish swims about, swims away
 * from players within 8 blocks, panics when hurt, flops about and suffocates
 * out of water, can be caught in a water bucket, and (cod and salmon) swims in
 * schools behind a leader.
 */
public abstract class EntityAeroFish extends EntityAeroWaterAmbient implements AeroBucketable {
	private static final DataParameter<Boolean> FROM_BUCKET = EntityDataManager.<Boolean>createKey(12, DataSerializers.BOOLEAN);

	@Nullable
	private EntityAeroFish leader;
	private int schoolSize = 1;

	public EntityAeroFish(World worldIn) {
		super(worldIn);
		this.moveHelper = new MoveHelper(this);
	}

	/** Whether it swims in schools (cod and salmon). */
	protected abstract boolean isSchooling();

	protected abstract SoundEvent getFlopSound();

	/** The fish item it drops. */
	protected abstract ItemStack getFishItem();

	protected PathNavigate getNewNavigator(World worldIn) {
		return new PathNavigateSwimmer(this, worldIn);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(FROM_BUCKET, Boolean.FALSE);
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(3.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.7D);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new AIPanic(this));
		this.tasks.addTask(2, new AIAvoidPlayer(this));
		this.tasks.addTask(4, new AISwim(this));

		if (this.isSchooling()) {
			this.tasks.addTask(5, new AIFollowLeader(this));
		}
	}

	public boolean isFromBucket() {
		return ((Boolean) this.dataManager.get(FROM_BUCKET)).booleanValue();
	}

	public void setFromBucket(boolean fromBucket) {
		this.dataManager.set(FROM_BUCKET, Boolean.valueOf(fromBucket));
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setBoolean("FromBucket", this.isFromBucket());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setFromBucket(compound.getBoolean("FromBucket"));
	}

	public void saveToBucketTag(NBTTagCompound tag) {
		AeroBucketable.saveDefaultData(this, tag);
	}

	public void loadFromBucketTag(NBTTagCompound tag) {
		AeroBucketable.loadDefaultData(this, tag);
	}

	public SoundEvent getPickupSound() {
		return AeroSounds.BUCKET_FILL_FISH;
	}

	// ------------------------------------------------------------------ spawning

	/**
	 * 1.20's checkSurfaceWaterAnimalSpawnRules: from 13 blocks under sea level
	 * up to sea level, with water below and above.
	 */
	public boolean getCanSpawnHere() {
		BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);
		int sea = this.world.getSeaLevel();
		return pos.getY() >= sea - 13 && pos.getY() <= sea
				&& this.world.getBlockState(pos.down()).getMaterial() == Material.WATER
				&& (this.world.getBlockState(pos.up()).getBlock() == Blocks.WATER
						|| this.world.getBlockState(pos.up()).getBlock() == Blocks.FLOWING_WATER);
	}

	public int getMaxSpawnedInChunk() {
		return this.isSchooling() ? this.getMaxSchoolSize() : 8;
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		livingdata = super.onInitialSpawn(difficulty, livingdata);

		if (!this.isSchooling() || livingdata instanceof EntityAxolotl.BucketSpawn) {
			return livingdata;
		}

		// (1.20's SchoolSpawnGroupData: the first of a spawned group leads the rest)
		if (livingdata instanceof School && ((School) livingdata).leader.getClass() == this.getClass()) {
			EntityAeroFish l = ((School) livingdata).leader;

			if (l != this && l.isEntityAlive() && l.schoolSize < l.getMaxSchoolSize()) {
				this.startFollowing(l);
			}

			return livingdata;
		}

		return new School(this);
	}

	static class School implements IEntityLivingData {
		final EntityAeroFish leader;

		School(EntityAeroFish leader) {
			this.leader = leader;
		}
	}

	protected boolean canDespawn() {
		return !this.isFromBucket() && !this.hasCustomName();
	}

	// ------------------------------------------------------------------ schooling

	public int getMaxSchoolSize() {
		return 8;
	}

	public boolean isFollower() {
		return this.leader != null && this.leader.isEntityAlive();
	}

	public void startFollowing(EntityAeroFish leader) {
		this.leader = leader;
		++leader.schoolSize;
	}

	public void stopFollowing() {
		if (this.leader != null) {
			--this.leader.schoolSize;
		}

		this.leader = null;
	}

	public boolean hasFollowers() {
		return this.schoolSize > 1;
	}

	public boolean canBeFollowed() {
		return this.isSchooling() && this.hasFollowers() && this.schoolSize < this.getMaxSchoolSize();
	}

	public void onUpdate() {
		super.onUpdate();

		if (!this.world.isRemote && this.hasFollowers() && this.rand.nextInt(200) == 1) {
			List<? extends EntityAeroFish> list = this.world.getEntitiesWithinAABB(this.getClass(),
					this.getEntityBoundingBox().expand(8.0D, 8.0D, 8.0D));

			if (list.size() <= 1) {
				this.schoolSize = 1;
			}
		}
	}

	// ------------------------------------------------------------------ living

	public float getEyeHeight() {
		return this.height * 0.65F;
	}

	public void onLivingUpdate() {
		// 1.20's AbstractFish.aiStep: out of water on the ground, it flops
		if (!this.isInWater() && this.onGround && this.isCollidedVertically) {
			this.motionX += (double) ((this.rand.nextFloat() * 2.0F - 1.0F) * 0.05F);
			this.motionY += 0.4000000059604645D;
			this.motionZ += (double) ((this.rand.nextFloat() * 2.0F - 1.0F) * 0.05F);
			this.onGround = false;
			this.isAirBorne = true;
			this.playSound(this.getFlopSound(), this.getSoundVolume(), this.getSoundPitch());
		}

		super.onLivingUpdate();
	}

	/** 1.20's AbstractFish.travel: slow swimming, sinking a little. */
	public void func_191986_a(float strafe, float vertical, float forward) {
		if (this.isServerWorld() && this.isInWater()) {
			this.func_191958_b(strafe, vertical, forward, 0.01F);
			this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.9D;
			this.motionY *= 0.9D;
			this.motionZ *= 0.9D;

			if (this.getAttackTarget() == null) {
				this.motionY -= 0.005D;
			}
		} else {
			super.func_191986_a(strafe, vertical, forward);
		}
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		if (AeroBucketable.pickup(player, hand, this)) {
			return true;
		}

		return super.processInteract(player, hand);
	}

	/** Its fish, and 1 in 20 bone meal. */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		ItemStack fish = this.getFishItem();

		if (this.isBurning() && fish.getItem() == Items.FISH && fish.getMetadata() <= 1) {
			fish = new ItemStack(Items.COOKED_FISH, 1, fish.getMetadata()); // (1.20: furnace_smelt when on fire)
		}

		this.entityDropItem(fish, 0.0F);

		if (this.rand.nextFloat() < 0.05F) {
			this.entityDropItem(new ItemStack(Items.DYE, 1, EnumDyeColor.WHITE.getDyeDamage()), 0.0F);
		}
	}

	protected SoundEvent getAmbientSound() {
		return null;
	}

	protected SoundEvent getSwimSound() {
		return AeroSounds.FISH_SWIM;
	}

	// ------------------------------------------------------------------ AI

	@Nullable
	static Vec3d randomWaterPos(EntityAeroFish fish, int horizontal, int vertical, @Nullable Vec3d awayFrom) {
		for (int i = 0; i < 10; ++i) {
			int dx = fish.rand.nextInt(2 * horizontal + 1) - horizontal;
			int dy = fish.rand.nextInt(2 * vertical + 1) - vertical;
			int dz = fish.rand.nextInt(2 * horizontal + 1) - horizontal;

			if (awayFrom != null && dx * (awayFrom.xCoord - fish.posX) + dz * (awayFrom.zCoord - fish.posZ) > 0.0D) {
				dx = -dx;
				dz = -dz;
			}

			BlockPos p = new BlockPos(fish.posX + dx, fish.posY + dy, fish.posZ + dz);

			if (EntityAxolotl.isWaterAt(fish.world, p)) {
				return new Vec3d((double) p.getX() + 0.5D, (double) p.getY(), (double) p.getZ() + 0.5D);
			}
		}

		return null;
	}

	/** 1.20's PanicGoal (1.25) when hurt. */
	static class AIPanic extends EntityAIBase {
		private final EntityAeroFish fish;

		AIPanic(EntityAeroFish fish) {
			this.fish = fish;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (this.fish.getAITarget() == null || !this.fish.isInWater()) {
				return false;
			}

			Vec3d to = randomWaterPos(this.fish, 5, 4, null);
			return to != null && this.fish.getNavigator().tryMoveToXYZ(to.xCoord, to.yCoord, to.zCoord, 1.25D);
		}

		public boolean continueExecuting() {
			return !this.fish.getNavigator().noPath();
		}
	}

	/** 1.20's AvoidEntityGoal (players within 8 blocks: 1.6, or 1.4 when within 7). */
	static class AIAvoidPlayer extends EntityAIBase {
		private final EntityAeroFish fish;
		private EntityPlayer player;

		AIAvoidPlayer(EntityAeroFish fish) {
			this.fish = fish;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (!this.fish.isInWater()) {
				return false;
			}

			this.player = this.fish.world.getClosestPlayer(this.fish.posX, this.fish.posY, this.fish.posZ, 8.0D, false);

			if (this.player == null || this.player.isSpectator() || !this.fish.canEntityBeSeen(this.player)) {
				return false;
			}

			Vec3d away = randomWaterPos(this.fish, 16, 7, new Vec3d(this.player.posX, this.player.posY, this.player.posZ));

			if (away == null || this.player.getDistanceSq(away.xCoord, away.yCoord, away.zCoord) < this.player
					.getDistanceSqToEntity(this.fish)) {
				return false;
			}

			return this.fish.getNavigator().tryMoveToXYZ(away.xCoord, away.yCoord, away.zCoord, 1.6D);
		}

		public boolean continueExecuting() {
			return !this.fish.getNavigator().noPath();
		}

		public void updateTask() {
			this.fish.getNavigator().setSpeed(this.fish.getDistanceSqToEntity(this.player) < 49.0D ? 1.4D : 1.6D);
		}

		public void resetTask() {
			this.player = null;
		}
	}

	/** 1.20's FishSwimGoal (RandomSwimmingGoal 1.0, every ~40 ticks), not while following a leader. */
	static class AISwim extends EntityAIBase {
		private final EntityAeroFish fish;

		AISwim(EntityAeroFish fish) {
			this.fish = fish;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (this.fish.isFollower() || !this.fish.isInWater() || this.fish.rand.nextInt(40) != 0) {
				return false;
			}

			Vec3d to = randomWaterPos(this.fish, 10, 7, null);
			return to != null && this.fish.getNavigator().tryMoveToXYZ(to.xCoord, to.yCoord, to.zCoord, 1.0D);
		}

		public boolean continueExecuting() {
			return !this.fish.getNavigator().noPath();
		}
	}

	/** 1.20's FollowFlockLeaderGoal. */
	static class AIFollowLeader extends EntityAIBase {
		private final EntityAeroFish fish;
		private int recalc;
		private int nextStart;

		AIFollowLeader(EntityAeroFish fish) {
			this.fish = fish;
		}

		public boolean shouldExecute() {
			if (this.fish.hasFollowers()) {
				return false;
			} else if (this.fish.isFollower()) {
				return true;
			} else if (this.nextStart > 0) {
				--this.nextStart;
				return false;
			}

			this.nextStart = 200 + this.fish.rand.nextInt(200) % 20;
			List<? extends EntityAeroFish> list = this.fish.world.getEntitiesWithinAABB(this.fish.getClass(),
					this.fish.getEntityBoundingBox().expand(8.0D, 8.0D, 8.0D));
			EntityAeroFish leader = this.fish;

			for (EntityAeroFish f : list) {
				if (f.canBeFollowed()) {
					leader = f;
					break;
				}
			}

			for (EntityAeroFish f : list) {
				if (leader.schoolSize >= leader.getMaxSchoolSize()) {
					break;
				}

				if (f != leader && !f.isFollower() && !f.hasFollowers()) {
					f.startFollowing(leader);
				}
			}

			return this.fish.isFollower();
		}

		public boolean continueExecuting() {
			return this.fish.isFollower() && this.fish.getDistanceSqToEntity(this.fish.leader) <= 121.0D;
		}

		public void startExecuting() {
			this.recalc = 0;
		}

		public void resetTask() {
			this.fish.stopFollowing();
		}

		public void updateTask() {
			if (--this.recalc <= 0) {
				this.recalc = 10;
				this.fish.getNavigator().tryMoveToEntityLiving(this.fish.leader, 1.0D);
			}
		}
	}

	/** 1.20's FishMoveControl. */
	static class MoveHelper extends EntityMoveHelper {
		private final EntityAeroFish fish;

		MoveHelper(EntityAeroFish fish) {
			super(fish);
			this.fish = fish;
		}

		public void onUpdateMoveHelper() {
			if (this.fish.isInsideOfMaterial(Material.WATER)) {
				this.fish.motionY += 0.005D;
			}

			if (this.action == EntityMoveHelper.Action.MOVE_TO && !this.fish.getNavigator().noPath()) {
				float f = (float) (this.speed
						* this.fish.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
				this.fish.setAIMoveSpeed(this.fish.getAIMoveSpeed() + (f - this.fish.getAIMoveSpeed()) * 0.125F);
				double d0 = this.posX - this.fish.posX;
				double d1 = this.posY - this.fish.posY;
				double d2 = this.posZ - this.fish.posZ;

				if (d1 != 0.0D) {
					double d3 = Math.sqrt(d0 * d0 + d1 * d1 + d2 * d2);
					this.fish.motionY += (double) this.fish.getAIMoveSpeed() * (d1 / d3) * 0.1D;
				}

				if (d0 != 0.0D || d2 != 0.0D) {
					float f1 = (float) (MathHelper.atan2(d2, d0) * (180D / Math.PI)) - 90.0F;
					this.fish.rotationYaw = this.limitAngle(this.fish.rotationYaw, f1, 90.0F);
					this.fish.renderYawOffset = this.fish.rotationYaw;
				}
			} else {
				this.fish.setAIMoveSpeed(0.0F);
			}
		}
	}
}
