package net.minecraft.entity.passive;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateSwimmer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the tropical fish. A small fish in one of 12
 * patterns (6 slim, 6 tall) and two of the 16 dye colors: 9 in 10 are one of
 * 1.20's 22 named kinds (Clownfish, Yellow Tang...), which swim in schools.
 * It swims away from players within 8 blocks, panics when hurt, flops about
 * and suffocates out of water, drops a tropical fish (and sometimes bone
 * meal), and can be caught in a water bucket.
 *
 * 1.20 also has them in warm oceans and mangrove swamps; 1.12 has neither,
 * so here they live in the lush caves (where 1.20 lets them spawn at any
 * height).
 */
public class EntityTropicalFish extends EntityAeroWaterAmbient implements AeroBucketable {
	private static final DataParameter<Boolean> FROM_BUCKET = EntityDataManager.<Boolean>createKey(12, DataSerializers.BOOLEAN);
	private static final DataParameter<Integer> VARIANT = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);

	/** The patterns, by packed id order: KOB..SPOTTY (small, A), FLOPPER..CLAYFISH (large, B). */
	public static final String[] PATTERNS = { "kob", "sunstreak", "snooper", "dasher", "brinely", "spotty", "flopper",
			"stripey", "glitter", "blockfish", "betty", "clayfish" };

	/** 1.20's COMMON_VARIANTS: pattern index, base color, pattern color (names: predefined.0..21). */
	private static final int[][] COMMON = { { 7, 1, 7 }, { 6, 7, 7 }, { 6, 7, 11 }, { 11, 0, 7 }, { 1, 11, 7 },
			{ 0, 1, 0 }, { 5, 6, 3 }, { 9, 10, 4 }, { 11, 0, 14 }, { 5, 0, 4 }, { 8, 0, 7 }, { 11, 0, 1 },
			{ 3, 9, 6 }, { 4, 5, 3 }, { 10, 14, 0 }, { 2, 7, 14 }, { 9, 14, 0 }, { 6, 0, 4 }, { 0, 14, 0 },
			{ 1, 7, 0 }, { 3, 9, 4 }, { 6, 4, 4 } };
	public static final int[] COMMON_VARIANTS = new int[COMMON.length];

	static {
		for (int i = 0; i < COMMON.length; ++i) {
			COMMON_VARIANTS[i] = pack(COMMON[i][0], COMMON[i][1], COMMON[i][2]);
		}
	}

	/** Schooling (1.20's AbstractSchoolingFish). */
	@Nullable
	private EntityTropicalFish leader;
	private int schoolSize = 1;
	private boolean school = true;

	public EntityTropicalFish(World worldIn) {
		super(worldIn);
		this.setSize(0.5F, 0.4F);
		this.moveHelper = new MoveHelper(this);
	}

	protected PathNavigate getNewNavigator(World worldIn) {
		return new PathNavigateSwimmer(this, worldIn);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(FROM_BUCKET, Boolean.FALSE);
		this.dataManager.register(VARIANT, Integer.valueOf(0));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(3.0D);
		// (1.20's default movement speed, which fish keep)
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.7D);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new AIPanic(this));
		this.tasks.addTask(2, new AIAvoidPlayer(this));
		this.tasks.addTask(4, new AISwim(this));
		this.tasks.addTask(5, new AIFollowLeader(this));
	}

	// ------------------------------------------------------------------ variant

	/** 1.20's TropicalFish.packVariant. */
	public static int pack(int pattern, int base, int patternColor) {
		int packedPattern = (pattern / 6) | (pattern % 6) << 8;
		return packedPattern & 65535 | (base & 255) << 16 | (patternColor & 255) << 24;
	}

	public static boolean isLarge(int variant) {
		return (variant & 255) == 1;
	}

	/** 0..11 into {@link #PATTERNS}. */
	public static int patternIndex(int variant) {
		int index = MathHelper.clamp(variant >> 8 & 255, 0, 5);
		return (isLarge(variant) ? 6 : 0) + index;
	}

	public static EnumDyeColor baseColor(int variant) {
		return EnumDyeColor.byMetadata(variant >> 16 & 15);
	}

	public static EnumDyeColor patternColor(int variant) {
		return EnumDyeColor.byMetadata(variant >> 24 & 15);
	}

	/** The index into 1.20's named kinds, or -1. */
	public static int commonIndex(int variant) {
		for (int i = 0; i < COMMON_VARIANTS.length; ++i) {
			if (COMMON_VARIANTS[i] == variant) {
				return i;
			}
		}

		return -1;
	}

	public int getVariant() {
		return ((Integer) this.dataManager.get(VARIANT)).intValue();
	}

	public void setVariant(int variant) {
		this.dataManager.set(VARIANT, Integer.valueOf(variant));
	}

	public boolean isFromBucket() {
		return ((Boolean) this.dataManager.get(FROM_BUCKET)).booleanValue();
	}

	public void setFromBucket(boolean fromBucket) {
		this.dataManager.set(FROM_BUCKET, Boolean.valueOf(fromBucket));
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("Variant", this.getVariant());
		compound.setBoolean("FromBucket", this.isFromBucket());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setVariant(compound.getInteger("Variant"));
		this.setFromBucket(compound.getBoolean("FromBucket"));
	}

	public void saveToBucketTag(NBTTagCompound tag) {
		AeroBucketable.saveDefaultData(this, tag);
		tag.setInteger("BucketVariantTag", this.getVariant());
	}

	public void loadFromBucketTag(NBTTagCompound tag) {
		AeroBucketable.loadDefaultData(this, tag);

		if (tag.hasKey("BucketVariantTag", 3)) {
			this.setVariant(tag.getInteger("BucketVariantTag"));
		}
	}

	public ItemStack getBucketItemStack() {
		return new ItemStack(AeroItems.TROPICAL_FISH_BUCKET);
	}

	public SoundEvent getPickupSound() {
		return AeroSounds.BUCKET_FILL_FISH;
	}

	// ------------------------------------------------------------------ spawning

	/** 1.20's checkTropicalFishSpawnRules (in lush caves, at any height): water below and above. */
	public boolean getCanSpawnHere() {
		BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);
		return this.world.getBlockState(pos.down()).getMaterial() == Material.WATER
				&& this.world.getBlockState(pos.up()).getBlock() instanceof BlockLiquid
				&& this.world.getBlockState(pos.up()).getMaterial() == Material.WATER;
	}

	public int getMaxSpawnedInChunk() {
		return 8;
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		livingdata = super.onInitialSpawn(difficulty, livingdata);

		if (livingdata instanceof EntityAxolotl.BucketSpawn) {
			return livingdata;
		}

		if (livingdata instanceof GroupData) {
			GroupData group = (GroupData) livingdata;
			this.setVariant(group.variant);

			if (group.leader != null && group.leader != this && group.leader.isEntityAlive()
					&& group.leader.schoolSize < group.leader.getMaxSchoolSize()) {
				this.startFollowing(group.leader);
			}

			return group;
		}

		if (this.rand.nextFloat() < 0.9F) {
			this.setVariant(COMMON_VARIANTS[this.rand.nextInt(COMMON_VARIANTS.length)]);
			return new GroupData(this, this.getVariant());
		}

		this.school = false;
		this.setVariant(pack(this.rand.nextInt(12), this.rand.nextInt(16), this.rand.nextInt(16)));
		return livingdata;
	}

	static class GroupData implements IEntityLivingData {
		final EntityTropicalFish leader;
		final int variant;

		GroupData(EntityTropicalFish leader, int variant) {
			this.leader = leader;
			this.variant = variant;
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

	public void startFollowing(EntityTropicalFish leader) {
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
		return this.hasFollowers() && this.schoolSize < this.getMaxSchoolSize();
	}

	public void onUpdate() {
		super.onUpdate();

		if (!this.world.isRemote && this.hasFollowers() && this.rand.nextInt(200) == 1) {
			List<EntityTropicalFish> list = this.world.getEntitiesWithinAABB(EntityTropicalFish.class,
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
			this.playSound(AeroSounds.TROPICAL_FISH_FLOP, this.getSoundVolume(), this.getSoundPitch());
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

	/** One tropical fish, and 1 in 20 bone meal. */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		this.entityDropItem(new ItemStack(Items.FISH, 1, 2), 0.0F);

		if (this.rand.nextFloat() < 0.05F) {
			this.entityDropItem(new ItemStack(Items.DYE, 1, EnumDyeColor.WHITE.getDyeDamage()), 0.0F);
		}
	}

	protected SoundEvent getAmbientSound() {
		return null; // (1.20's entity.tropical_fish.ambient has no sounds)
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return AeroSounds.TROPICAL_FISH_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.TROPICAL_FISH_DEATH;
	}

	protected SoundEvent getSwimSound() {
		return AeroSounds.FISH_SWIM;
	}

	// ------------------------------------------------------------------ AI

	@Nullable
	static Vec3d randomWaterPos(EntityTropicalFish fish, int horizontal, int vertical, @Nullable Vec3d awayFrom) {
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
		private final EntityTropicalFish fish;

		AIPanic(EntityTropicalFish fish) {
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
		private final EntityTropicalFish fish;
		private EntityPlayer player;

		AIAvoidPlayer(EntityTropicalFish fish) {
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
		private final EntityTropicalFish fish;

		AISwim(EntityTropicalFish fish) {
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
		private final EntityTropicalFish fish;
		private int recalc;
		private int nextStart;

		AIFollowLeader(EntityTropicalFish fish) {
			this.fish = fish;
		}

		public boolean shouldExecute() {
			if (!this.fish.school || this.fish.hasFollowers()) {
				return false;
			} else if (this.fish.isFollower()) {
				return true;
			} else if (this.nextStart > 0) {
				--this.nextStart;
				return false;
			}

			this.nextStart = 200 + this.fish.rand.nextInt(200) % 20;
			List<EntityTropicalFish> list = this.fish.world.getEntitiesWithinAABB(EntityTropicalFish.class,
					this.fish.getEntityBoundingBox().expand(8.0D, 8.0D, 8.0D));
			EntityTropicalFish leader = this.fish;

			for (EntityTropicalFish f : list) {
				if (f.school && f.canBeFollowed()) {
					leader = f;
					break;
				}
			}

			for (EntityTropicalFish f : list) {
				if (leader.schoolSize >= leader.getMaxSchoolSize()) {
					break;
				}

				if (f != leader && f.school && !f.isFollower() && !f.hasFollowers()) {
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
		private final EntityTropicalFish fish;

		MoveHelper(EntityTropicalFish fish) {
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
