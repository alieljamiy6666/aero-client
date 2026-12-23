package net.minecraft.entity.passive;

import java.util.List;

import javax.annotation.Nullable;

import com.google.common.base.Predicate;

import net.minecraft.block.AeroOceanBlocks;
import net.minecraft.block.AeroWaterlogging;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.AeroRandomPos;
import net.minecraft.entity.ai.AeroSmoothSwimLookHelper;
import net.minecraft.entity.ai.AeroSmoothSwimMoveHelper;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroPotions;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateSwimmer;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * Aero Client (Minecraft 1.20): the dolphin (1.20's Dolphin). It swims fast
 * in oceans, holds its breath for 4 minutes and comes up for air, and dries
 * out after 2 minutes on land (where it flops about). It leaps out of the
 * water, swims along with swimming players (giving Dolphin's Grace), follows
 * boats, plays with items dropped in the water, flees guardians, and fights
 * back (with the others) when hurt. Fed a fish, it leads the way to the
 * nearest shipwreck or ocean ruin.
 */
public class EntityDolphin extends EntityCreature implements net.minecraft.entity.passive.IAnimals {
	private static final DataParameter<BlockPos> TREASURE_POS = EntityDataManager.<BlockPos>createKey(12, DataSerializers.BLOCK_POS);
	private static final DataParameter<Boolean> GOT_FISH = EntityDataManager.<Boolean>createKey(13, DataSerializers.BOOLEAN);
	private static final DataParameter<Integer> MOISTNESS = EntityDataManager.<Integer>createKey(14, DataSerializers.VARINT);
	public static final int TOTAL_AIR_SUPPLY = 4800;
	private static final int TOTAL_MOISTNESS_LEVEL = 2400;
	/** 1.20's ALLOWED_ITEMS: items in water it may play with. */
	static final Predicate<EntityItem> ALLOWED_ITEMS = e -> e != null && !e.cannotPickup() && e.isEntityAlive() && e.isInWater();

	public EntityDolphin(World worldIn) {
		super(worldIn);
		this.setSize(0.9F, 0.6F);
		this.setPathPriority(PathNodeType.WATER, 0.0F);
		this.moveHelper = new AeroSmoothSwimMoveHelper(this, 85, 10, 0.02F, 0.1F, true);
		this.lookHelper = new AeroSmoothSwimLookHelper(this, 10);
		this.setCanPickUpLoot(true);
		this.setAir(TOTAL_AIR_SUPPLY);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(TREASURE_POS, BlockPos.ORIGIN);
		this.dataManager.register(GOT_FISH, Boolean.FALSE);
		this.dataManager.register(MOISTNESS, Integer.valueOf(TOTAL_MOISTNESS_LEVEL));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(1.2000000476837158D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3.0D);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new AIBreathAir(this));
		this.tasks.addTask(0, new AITryFindWater(this));
		this.tasks.addTask(1, new AISwimToTreasure(this));
		this.tasks.addTask(2, new AISwimWithPlayer(this, 4.0D));
		this.tasks.addTask(4, new AIRandomSwimming(this, 1.0D, 10));
		this.tasks.addTask(4, new EntityAILookIdle(this));
		this.tasks.addTask(5, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(5, new AIJump(this, 10));
		this.tasks.addTask(6, new EntityAIAttackMelee(this, 1.2000000476837158D, true));
		this.tasks.addTask(8, new AIPlayWithItems(this));
		this.tasks.addTask(8, new AIFollowBoat(this));
		this.tasks.addTask(9, new EntityAIAvoidEntity<EntityGuardian>(this, EntityGuardian.class, 8.0F, 1.0D, 1.0D));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true) {
			// (1.20: it doesn't fight guardians back; it calls the others to help)
			public boolean shouldExecute() {
				return !(this.taskOwner.getAITarget() instanceof EntityGuardian) && super.shouldExecute();
			}
		});
	}

	protected PathNavigate getNewNavigator(World worldIn) {
		return new net.minecraft.pathfinding.AeroPathNavigateBreaching(this, worldIn);
	}

	public EnumCreatureAttribute getCreatureAttribute() {
		return EnumCreatureAttribute.WATER;
	}

	// ------------------------------------------------------------------ data

	public void setTreasurePos(BlockPos pos) {
		this.dataManager.set(TREASURE_POS, pos);
	}

	public BlockPos getTreasurePos() {
		return (BlockPos) this.dataManager.get(TREASURE_POS);
	}

	public boolean gotFish() {
		return ((Boolean) this.dataManager.get(GOT_FISH)).booleanValue();
	}

	public void setGotFish(boolean b) {
		this.dataManager.set(GOT_FISH, Boolean.valueOf(b));
	}

	public int getMoistness() {
		return ((Integer) this.dataManager.get(MOISTNESS)).intValue();
	}

	public void setMoistness(int m) {
		this.dataManager.set(MOISTNESS, Integer.valueOf(m));
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		BlockPos t = this.getTreasurePos();
		compound.setInteger("TreasurePosX", t.getX());
		compound.setInteger("TreasurePosY", t.getY());
		compound.setInteger("TreasurePosZ", t.getZ());
		compound.setBoolean("GotFish", this.gotFish());
		compound.setInteger("Moistness", this.getMoistness());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		this.setTreasurePos(new BlockPos(compound.getInteger("TreasurePosX"), compound.getInteger("TreasurePosY"),
				compound.getInteger("TreasurePosZ")));
		super.readEntityFromNBT(compound);
		this.setGotFish(compound.getBoolean("GotFish"));
		this.setMoistness(compound.getInteger("Moistness"));
	}

	// ------------------------------------------------------------------ spawning

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		this.setAir(this.aeroMaxAir());
		this.rotationPitch = 0.0F;
		return super.onInitialSpawn(difficulty, livingdata);
	}

	/** 1.20's checkSurfaceWaterAnimalSpawnRules: in water up to 13 below sea level, water below and above. */
	public boolean getCanSpawnHere() {
		BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);
		int sea = this.world.getSeaLevel();
		return pos.getY() >= sea - 13 && pos.getY() <= sea
				&& AeroWaterlogging.asFluid(this.world.getBlockState(pos.down())).getMaterial() == Material.WATER
				&& this.world.getBlockState(pos.up()).getMaterial() == Material.WATER;
	}

	public boolean isNotColliding() {
		return this.world.checkNoEntityCollision(this.getEntityBoundingBox(), this);
	}

	public int getTalkInterval() {
		return 120;
	}

	protected boolean canDespawn() {
		return true;
	}

	protected int getExperiencePoints(EntityPlayer player) {
		return 1 + this.world.rand.nextInt(3);
	}

	// ------------------------------------------------------------------ breathing

	public boolean canBreatheUnderwater() {
		return false;
	}

	public int aeroMaxAir() {
		return TOTAL_AIR_SUPPLY;
	}

	/** Out of the water it gets all its air back at once. */
	protected int aeroIncreaseAir(int air) {
		return this.aeroMaxAir();
	}

	public float getEyeHeight() {
		return 0.3F;
	}

	public int getVerticalFaceSpeed() {
		return 1;
	}

	public int getHorizontalFaceSpeed() {
		return 1;
	}

	public boolean isPushedByWater() {
		return false;
	}

	protected boolean canBeRidden(Entity entityIn) {
		return true;
	}

	public boolean canBeLeashedTo(EntityPlayer player) {
		return !this.getLeashed();
	}

	public void onUpdate() {
		super.onUpdate();

		if (this.isAIDisabled()) {
			this.setAir(this.aeroMaxAir());
			return;
		}

		if (this.isWet() || this.isInBubbleColumn()) {
			this.setMoistness(TOTAL_MOISTNESS_LEVEL);
		} else {
			this.setMoistness(this.getMoistness() - 1);

			if (this.getMoistness() <= 0) {
				this.attackEntityFrom(EntityAxolotl.DRY_OUT, 1.0F);
			}

			if (this.onGround) {
				// (it flops about)
				this.motionX += (double) ((this.rand.nextFloat() * 2.0F - 1.0F) * 0.2F);
				this.motionY += 0.5D;
				this.motionZ += (double) ((this.rand.nextFloat() * 2.0F - 1.0F) * 0.2F);
				this.rotationYaw = this.rand.nextFloat() * 360.0F;
				this.onGround = false;
				this.isAirBorne = true;
			}
		}

		if (this.world.isRemote && this.isInWater()
				&& this.motionX * this.motionX + this.motionY * this.motionY + this.motionZ * this.motionZ > 0.03D) {
			Vec3d look = this.getLook(0.0F);
			float f = MathHelper.cos(this.rotationYaw * 0.017453292F) * 0.3F;
			float f1 = MathHelper.sin(this.rotationYaw * 0.017453292F) * 0.3F;
			float f2 = 1.2F - this.rand.nextFloat() * 0.7F;

			for (int i = 0; i < 2; ++i) {
				net.minecraft.client.particle.ParticleAeroOcean.dolphin(this.world,
						this.posX - look.xCoord * (double) f2 + (double) f, this.posY - look.yCoord,
						this.posZ - look.zCoord * (double) f2 + (double) f1);
				net.minecraft.client.particle.ParticleAeroOcean.dolphin(this.world,
						this.posX - look.xCoord * (double) f2 - (double) f, this.posY - look.yCoord,
						this.posZ - look.zCoord * (double) f2 - (double) f1);
			}
		}
	}

	private boolean isInBubbleColumn() {
		return this.world.getBlockState(new BlockPos(this)).getBlock() == AeroOceanBlocks.BUBBLE_COLUMN;
	}

	/** In water it swims (sinking a little unless it is fighting). */
	public void func_191986_a(float strafe, float vertical, float forward) {
		if (this.isServerWorld() && this.isInWater()) {
			this.func_191958_b(strafe, vertical, forward, this.getAIMoveSpeed());
			this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.8999999761581421D;
			this.motionY *= 0.8999999761581421D;
			this.motionZ *= 0.8999999761581421D;

			if (this.getAttackTarget() == null) {
				this.motionY -= 0.005D;
			}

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

	public boolean attackEntityAsMob(Entity entityIn) {
		boolean hit = entityIn.attackEntityFrom(DamageSource.causeMobDamage(this),
				(float) ((int) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue()));

		if (hit) {
			this.applyEnchantments(this, entityIn);
			this.playSound(AeroSounds.DOLPHIN_ATTACK, 1.0F, 1.0F);
		}

		return hit;
	}

	// ------------------------------------------------------------------ items, fish

	/** It picks up an item to play with when its mouth is empty (and always drops it again). */
	protected void updateEquipmentIfNeeded(EntityItem itemEntity) {
		if (this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND).func_190926_b()) {
			ItemStack stack = itemEntity.getEntityItem();
			this.onItemPickup(itemEntity, stack.func_190916_E());
			this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, stack);
			this.setDropChance(EntityEquipmentSlot.MAINHAND, 2.0F);
			itemEntity.setDead();
		}
	}

	/** 1.20's #fishes: cod, salmon, tropical fish and pufferfish, raw or cooked. */
	public static boolean isFish(ItemStack stack) {
		return stack.getItem() == Items.FISH || stack.getItem() == Items.COOKED_FISH;
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);

		if (!stack.func_190926_b() && isFish(stack)) {
			if (!this.world.isRemote) {
				this.playSound(AeroSounds.DOLPHIN_EAT, 1.0F, 1.0F);
			}

			this.setGotFish(true);

			if (!player.capabilities.isCreativeMode) {
				stack.func_190918_g(1);
			}

			return true;
		}

		return super.processInteract(player, hand);
	}

	public void handleStatusUpdate(byte id) {
		if (id == 38) {
			for (int i = 0; i < 7; ++i) {
				double d0 = this.rand.nextGaussian() * 0.01D;
				double d1 = this.rand.nextGaussian() * 0.01D;
				double d2 = this.rand.nextGaussian() * 0.01D;
				this.world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,
						this.posX + (this.rand.nextDouble() * 2.0D - 1.0D) * (double) this.width,
						this.posY + this.rand.nextDouble() * (double) this.height + 0.2D,
						this.posZ + (this.rand.nextDouble() * 2.0D - 1.0D) * (double) this.width, d0, d1, d2);
			}
		} else {
			super.handleStatusUpdate(id);
		}
	}

	/** 1.20's loot: 0-1 cod (+ Looting), cooked when it burned. */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		int n = this.rand.nextInt(2);

		if (lootingModifier > 0) {
			n += Math.round((float) lootingModifier * this.rand.nextFloat());
		}

		if (n > 0) {
			this.entityDropItem(new ItemStack(this.isBurning() ? Items.COOKED_FISH : Items.FISH, n, 0), 0.0F);
		}
	}

	// ------------------------------------------------------------------ sounds

	protected SoundEvent getAmbientSound() {
		return this.isInWater() ? AeroSounds.DOLPHIN_AMBIENT_WATER : AeroSounds.DOLPHIN_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return AeroSounds.DOLPHIN_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.DOLPHIN_DEATH;
	}

	protected SoundEvent getSwimSound() {
		return AeroSounds.DOLPHIN_SWIM;
	}

	protected SoundEvent getSplashSound() {
		return AeroSounds.DOLPHIN_SPLASH;
	}

	// ------------------------------------------------------------------ AI helpers

	/** 1.12 asks a waiting task every 3 ticks, 1.20 every 2: a "1 in n" chance in 1.12 checks. */
	static int chance(int interval) {
		return Math.max(1, (interval + 2) / 3);
	}

	boolean closeToNextPos() {
		if (this.getNavigator().getPath() == null || this.getNavigator().getPath().getFinalPathPoint() == null) {
			return false;
		}

		net.minecraft.pathfinding.PathPoint p = this.getNavigator().getPath().getFinalPathPoint();
		double dx = (double) p.xCoord + 0.5D - this.posX;
		double dy = (double) p.yCoord + 0.5D - this.posY;
		double dz = (double) p.zCoord + 0.5D - this.posZ;
		return dx * dx + dy * dy + dz * dz < 144.0D;
	}

	static boolean isWater(World world, BlockPos pos) {
		return AeroWaterlogging.asFluid(world.getBlockState(pos)).getMaterial() == Material.WATER;
	}

	/** 1.20's isPathfindable(WATER): water there and nothing solid. */
	static boolean swimmable(World world, BlockPos pos) {
		IBlockState s = world.getBlockState(pos);
		return isWater(world, pos) && !s.getMaterial().blocksMovement();
	}

	// ------------------------------------------------------------------ AI

	/** 1.20's BreathAirGoal: with less than 7 seconds of air, it swims up for air. */
	static class AIBreathAir extends EntityAIBase {
		private final EntityDolphin mob;

		AIBreathAir(EntityDolphin mob) {
			this.mob = mob;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			return this.mob.getAir() < 140;
		}

		public boolean continueExecuting() {
			return this.shouldExecute();
		}

		public boolean isInterruptible() {
			return false;
		}

		public void startExecuting() {
			this.findAirPosition();
		}

		private void findAirPosition() {
			BlockPos found = null;
			int x0 = MathHelper.floor(this.mob.posX - 1.0D), z0 = MathHelper.floor(this.mob.posZ - 1.0D);
			int y0 = MathHelper.floor(this.mob.posY);

			for (BlockPos p : BlockPos.getAllInBox(new BlockPos(x0, y0, z0), new BlockPos(MathHelper.floor(this.mob.posX + 1.0D),
					MathHelper.floor(this.mob.posY + 8.0D), MathHelper.floor(this.mob.posZ + 1.0D)))) {
				if (this.givesAir(p)) {
					found = p;
					break;
				}
			}

			if (found == null) {
				found = new BlockPos(this.mob.posX, this.mob.posY + 8.0D, this.mob.posZ);
			}

			this.mob.getNavigator().tryMoveToXYZ((double) found.getX(), (double) (found.getY() + 1), (double) found.getZ(), 1.0D);
		}

		public void updateTask() {
			this.findAirPosition();
			this.mob.func_191958_b(this.mob.moveStrafing, this.mob.moveForward, this.mob.field_191988_bg, 0.02F);
			this.mob.moveEntity(MoverType.SELF, this.mob.motionX, this.mob.motionY, this.mob.motionZ);
		}

		private boolean givesAir(BlockPos pos) {
			IBlockState s = this.mob.world.getBlockState(pos);
			return (!isWater(this.mob.world, pos) || s.getBlock() == AeroOceanBlocks.BUBBLE_COLUMN)
					&& !s.getMaterial().blocksMovement();
		}
	}

	/** 1.20's TryFindWaterGoal: on land, aim for water within 2 blocks. */
	static class AITryFindWater extends EntityAIBase {
		private final EntityDolphin mob;

		AITryFindWater(EntityDolphin mob) {
			this.mob = mob;
		}

		public boolean shouldExecute() {
			return this.mob.onGround && !isWater(this.mob.world, new BlockPos(this.mob));
		}

		public boolean continueExecuting() {
			return false;
		}

		public void startExecuting() {
			BlockPos me = new BlockPos(this.mob);

			for (BlockPos p : BlockPos.getAllInBox(me.add(-2, -2, -2), me.add(2, 0, 2))) {
				if (isWater(this.mob.world, p)) {
					this.mob.getMoveHelper().setMoveTo((double) p.getX(), (double) p.getY(), (double) p.getZ(), 1.0D);
					return;
				}
			}
		}
	}

	/** 1.20's DolphinSwimToTreasureGoal: after a fish, it leads the way to the nearest shipwreck or ocean ruin. */
	static class AISwimToTreasure extends EntityAIBase {
		private final EntityDolphin dolphin;
		private boolean stuck;

		AISwimToTreasure(EntityDolphin dolphin) {
			this.dolphin = dolphin;
			this.setMutexBits(3);
		}

		public boolean isInterruptible() {
			return false;
		}

		public boolean shouldExecute() {
			return this.dolphin.gotFish() && this.dolphin.getAir() >= 100;
		}

		private boolean atTreasure() {
			BlockPos t = this.dolphin.getTreasurePos();
			double dx = (double) t.getX() + 0.5D - this.dolphin.posX;
			double dz = (double) t.getZ() + 0.5D - this.dolphin.posZ;
			double dy = (double) MathHelper.floor(this.dolphin.posY) + 0.5D - this.dolphin.posY;
			return dx * dx + dy * dy + dz * dz < 16.0D;
		}

		public boolean continueExecuting() {
			return !this.atTreasure() && !this.stuck && this.dolphin.getAir() >= 100;
		}

		public void startExecuting() {
			if (this.dolphin.world instanceof WorldServer) {
				WorldServer world = (WorldServer) this.dolphin.world;
				this.stuck = false;
				this.dolphin.getNavigator().clearPathEntity();
				BlockPos found = nearestTreasure(world, new BlockPos(this.dolphin));

				if (found != null) {
					this.dolphin.setTreasurePos(found);
					world.setEntityState(this.dolphin, (byte) 38);
				} else {
					this.stuck = true;
				}
			}
		}

		public void resetTask() {
			if (this.atTreasure() || this.stuck) {
				this.dolphin.setGotFish(false);
			}
		}

		public void updateTask() {
			World world = this.dolphin.world;

			if (this.dolphin.closeToNextPos() || this.dolphin.getNavigator().noPath()) {
				BlockPos t = this.dolphin.getTreasurePos();
				Vec3d target = new Vec3d((double) t.getX() + 0.5D, (double) t.getY() + 0.5D, (double) t.getZ() + 0.5D);
				Vec3d v = AeroRandomPos.towards(this.dolphin, 16, 1, target, (double) ((float) Math.PI / 8F), p -> true);

				if (v == null) {
					v = AeroRandomPos.towards(this.dolphin, 8, 4, target, (double) ((float) Math.PI / 2F), p -> true);
				}

				if (v != null && !swimmable(world, new BlockPos(v))) {
					v = AeroRandomPos.towards(this.dolphin, 8, 5, target, (double) ((float) Math.PI / 2F), p -> true);
				}

				if (v == null) {
					this.stuck = true;
					return;
				}

				this.dolphin.getLookHelper().setLookPosition(v.xCoord, v.yCoord, v.zCoord,
						(float) (this.dolphin.getHorizontalFaceSpeed() + 20), (float) this.dolphin.getVerticalFaceSpeed());
				this.dolphin.getNavigator().tryMoveToXYZ(v.xCoord, v.yCoord, v.zCoord, 1.3D);

				if (world.rand.nextInt(80) == 0) {
					world.setEntityState(this.dolphin, (byte) 38);
				}
			}
		}
	}

	/** The nearest shipwreck or ocean ruin (1.20's #dolphin_located), or null. */
	@Nullable
	static BlockPos nearestTreasure(WorldServer world, BlockPos from) {
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;

		for (String name : new String[] { "Shipwreck", "Ocean_Ruin" }) {
			BlockPos p = world.func_190528_a(name, from, false);

			if (p != null && p.distanceSq(from) < bestD) {
				bestD = p.distanceSq(from);
				best = p;
			}
		}

		return best;
	}

	/** 1.20's DolphinSwimWithPlayerGoal: swims along with a swimming player and gives Dolphin's Grace. */
	static class AISwimWithPlayer extends EntityAIBase {
		private final EntityDolphin dolphin;
		private final double speed;
		@Nullable
		private EntityPlayer player;

		AISwimWithPlayer(EntityDolphin dolphin, double speed) {
			this.dolphin = dolphin;
			this.speed = speed;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			this.player = this.dolphin.world.getClosestPlayerToEntity(this.dolphin, 10.0D);
			return this.player != null && this.player.aeroIsSwimming() && this.dolphin.getAttackTarget() != this.player;
		}

		public boolean continueExecuting() {
			return this.player != null && this.player.aeroIsSwimming() && this.dolphin.getDistanceSqToEntity(this.player) < 256.0D;
		}

		public void startExecuting() {
			this.player.addPotionEffect(new PotionEffect(AeroPotions.DOLPHINS_GRACE, 100));
		}

		public void resetTask() {
			this.player = null;
			this.dolphin.getNavigator().clearPathEntity();
		}

		public void updateTask() {
			this.dolphin.getLookHelper().setLookPositionWithEntity(this.player, (float) (this.dolphin.getHorizontalFaceSpeed() + 20),
					(float) this.dolphin.getVerticalFaceSpeed());

			if (this.dolphin.getDistanceSqToEntity(this.player) < 6.25D) {
				this.dolphin.getNavigator().clearPathEntity();
			} else {
				this.dolphin.getNavigator().tryMoveToEntityLiving(this.player, this.speed);
			}

			if (this.player.aeroIsSwimming() && this.player.world.rand.nextInt(6) == 0) {
				this.player.addPotionEffect(new PotionEffect(AeroPotions.DOLPHINS_GRACE, 100));
			}
		}
	}

	/** 1.20's RandomSwimmingGoal: now and then, swim to a random spot in the water nearby. */
	static class AIRandomSwimming extends EntityAIBase {
		private final EntityDolphin mob;
		private final double speed;
		private final int interval;
		private Vec3d wanted;

		AIRandomSwimming(EntityDolphin mob, double speed, int interval) {
			this.mob = mob;
			this.speed = speed;
			this.interval = interval;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (this.mob.isBeingRidden() || this.mob.getAge() >= 100 || this.mob.getRNG().nextInt(chance(this.interval)) != 0) {
				return false;
			}

			this.wanted = EntityAxolotl.randomSwimPos(this.mob, 10, 7);
			return this.wanted != null;
		}

		public boolean continueExecuting() {
			return !this.mob.getNavigator().noPath() && !this.mob.isBeingRidden();
		}

		public void startExecuting() {
			this.mob.getNavigator().tryMoveToXYZ(this.wanted.xCoord, this.wanted.yCoord, this.wanted.zCoord, this.speed);
		}

		public void resetTask() {
			this.mob.getNavigator().clearPathEntity();
		}
	}

	/** 1.20's DolphinJumpGoal: with open water and air ahead, it leaps out of the water. */
	static class AIJump extends EntityAIBase {
		private static final int[] STEPS_TO_CHECK = new int[] { 0, 1, 4, 5, 6, 7 };
		private final EntityDolphin dolphin;
		private final int interval;
		private boolean breached;

		AIJump(EntityDolphin dolphin, int interval) {
			this.dolphin = dolphin;
			this.interval = interval;
			this.setMutexBits(5);
		}

		public boolean shouldExecute() {
			if (this.dolphin.getRNG().nextInt(chance(this.interval)) != 0) {
				return false;
			}

			EnumFacing dir = this.dolphin.getHorizontalFacing();
			int i = dir.getFrontOffsetX();
			int j = dir.getFrontOffsetZ();
			BlockPos pos = new BlockPos(this.dolphin);

			for (int k : STEPS_TO_CHECK) {
				if (!this.waterIsClear(pos, i, j, k) || !this.surfaceIsClear(pos, i, j, k)) {
					return false;
				}
			}

			return true;
		}

		private boolean waterIsClear(BlockPos pos, int dx, int dz, int scale) {
			BlockPos p = pos.add(dx * scale, 0, dz * scale);
			return isWater(this.dolphin.world, p) && !this.dolphin.world.getBlockState(p).getMaterial().blocksMovement();
		}

		private boolean surfaceIsClear(BlockPos pos, int dx, int dz, int scale) {
			return this.dolphin.world.isAirBlock(pos.add(dx * scale, 1, dz * scale))
					&& this.dolphin.world.isAirBlock(pos.add(dx * scale, 2, dz * scale));
		}

		public boolean continueExecuting() {
			double d0 = this.dolphin.motionY;
			return (!(d0 * d0 < 0.029999999329447746D) || this.dolphin.rotationPitch == 0.0F
					|| !(Math.abs(this.dolphin.rotationPitch) < 10.0F) || !this.dolphin.isInWater()) && !this.dolphin.onGround;
		}

		public boolean isInterruptible() {
			return false;
		}

		public void startExecuting() {
			EnumFacing dir = this.dolphin.getHorizontalFacing();
			this.dolphin.motionX += (double) dir.getFrontOffsetX() * 0.6D;
			this.dolphin.motionY += 0.7D;
			this.dolphin.motionZ += (double) dir.getFrontOffsetZ() * 0.6D;
			this.dolphin.getNavigator().clearPathEntity();
			this.breached = false;
		}

		public void resetTask() {
			this.dolphin.rotationPitch = 0.0F;
		}

		public void updateTask() {
			boolean was = this.breached;

			if (!was) {
				this.breached = isWater(this.dolphin.world, new BlockPos(this.dolphin));
			}

			if (this.breached && !was) {
				this.dolphin.playSound(AeroSounds.DOLPHIN_JUMP, 1.0F, 1.0F);
			}

			double mx = this.dolphin.motionX, my = this.dolphin.motionY, mz = this.dolphin.motionZ;

			if (my * my < 0.029999999329447746D && this.dolphin.rotationPitch != 0.0F) {
				float f = MathHelper.wrapDegrees(0.0F - this.dolphin.rotationPitch);
				this.dolphin.rotationPitch += 0.2F * f;
			} else if (Math.sqrt(mx * mx + my * my + mz * mz) > 9.999999747378752E-6D) {
				double h = Math.sqrt(mx * mx + mz * mz);
				this.dolphin.rotationPitch = (float) (Math.atan2(-my, h) * (180D / Math.PI));
			}
		}
	}

	/** 1.20's PlayWithItemsGoal: it swims to items in the water, picks one up and tosses it. */
	static class AIPlayWithItems extends EntityAIBase {
		private final EntityDolphin dolphin;
		private int cooldown;

		AIPlayWithItems(EntityDolphin dolphin) {
			this.dolphin = dolphin;
		}

		private List<EntityItem> items() {
			return this.dolphin.world.getEntitiesWithinAABB(EntityItem.class,
					this.dolphin.getEntityBoundingBox().expandXyz(8.0D), ALLOWED_ITEMS);
		}

		public boolean shouldExecute() {
			if (this.cooldown > this.dolphin.ticksExisted) {
				return false;
			}

			return !this.items().isEmpty()
					|| !this.dolphin.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND).func_190926_b();
		}

		public void startExecuting() {
			List<EntityItem> list = this.items();

			if (!list.isEmpty()) {
				this.dolphin.getNavigator().tryMoveToEntityLiving(list.get(0), 1.2000000476837158D);
				this.dolphin.playSound(AeroSounds.DOLPHIN_PLAY, 1.0F, 1.0F);
			}

			this.cooldown = 0;
		}

		public void resetTask() {
			ItemStack stack = this.dolphin.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND);

			if (!stack.func_190926_b()) {
				this.drop(stack);
				this.dolphin.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, ItemStack.field_190927_a);
				this.cooldown = this.dolphin.ticksExisted + this.dolphin.rand.nextInt(100);
			}
		}

		public void updateTask() {
			List<EntityItem> list = this.items();
			ItemStack stack = this.dolphin.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND);

			if (!stack.func_190926_b()) {
				this.drop(stack);
				this.dolphin.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, ItemStack.field_190927_a);
			} else if (!list.isEmpty()) {
				this.dolphin.getNavigator().tryMoveToEntityLiving(list.get(0), 1.2000000476837158D);
			}
		}

		private void drop(ItemStack stack) {
			if (stack.func_190926_b()) {
				return;
			}

			double y = this.dolphin.posY + (double) this.dolphin.getEyeHeight() - 0.30000001192092896D;
			EntityItem item = new EntityItem(this.dolphin.world, this.dolphin.posX, y, this.dolphin.posZ, stack);
			item.setPickupDelay(40);
			item.setThrower(this.dolphin.getName());
			float f1 = this.dolphin.rand.nextFloat() * ((float) Math.PI * 2F);
			float f2 = 0.02F * this.dolphin.rand.nextFloat();
			float yaw = this.dolphin.rotationYaw * 0.017453292F, pitch = this.dolphin.rotationPitch * 0.017453292F;
			item.motionX = (double) (0.3F * -MathHelper.sin(yaw) * MathHelper.cos(pitch) + MathHelper.cos(f1) * f2);
			item.motionY = (double) (0.3F * MathHelper.sin(pitch) * 1.5F);
			item.motionZ = (double) (0.3F * MathHelper.cos(yaw) * MathHelper.cos(pitch) + MathHelper.sin(f1) * f2);
			this.dolphin.world.spawnEntityInWorld(item);
		}
	}

	/** 1.20's FollowBoatGoal: it swims along with a player rowing a boat nearby. */
	static class AIFollowBoat extends EntityAIBase {
		private final EntityDolphin mob;
		private int timeToRecalcPath;
		@Nullable
		private EntityPlayer following;
		private boolean inBoatDirection;

		AIFollowBoat(EntityDolphin mob) {
			this.mob = mob;
		}

		private static boolean rowing(EntityPlayer p) {
			return Math.abs(p.moveStrafing) > 0.0F || Math.abs(p.field_191988_bg) > 0.0F;
		}

		public boolean shouldExecute() {
			boolean flag = false;

			for (EntityBoat boat : this.mob.world.getEntitiesWithinAABB(EntityBoat.class,
					this.mob.getEntityBoundingBox().expandXyz(5.0D))) {
				Entity e = boat.getControllingPassenger();

				if (e instanceof EntityPlayer && rowing((EntityPlayer) e)) {
					flag = true;
					break;
				}
			}

			return this.following != null && rowing(this.following) || flag;
		}

		public boolean continueExecuting() {
			return this.following != null && this.following.isRiding() && rowing(this.following);
		}

		public void startExecuting() {
			for (EntityBoat boat : this.mob.world.getEntitiesWithinAABB(EntityBoat.class,
					this.mob.getEntityBoundingBox().expandXyz(5.0D))) {
				if (boat.getControllingPassenger() instanceof EntityPlayer) {
					this.following = (EntityPlayer) boat.getControllingPassenger();
					break;
				}
			}

			this.timeToRecalcPath = 0;
			this.inBoatDirection = false;
		}

		public void resetTask() {
			this.following = null;
		}

		public void updateTask() {
			float f = this.inBoatDirection ? (rowing(this.following) ? 0.01F : 0.0F) : 0.015F;
			this.mob.func_191958_b(this.mob.moveStrafing, this.mob.moveForward, this.mob.field_191988_bg, f);
			this.mob.moveEntity(MoverType.SELF, this.mob.motionX, this.mob.motionY, this.mob.motionZ);

			if (--this.timeToRecalcPath <= 0) {
				this.timeToRecalcPath = 10;

				if (!this.inBoatDirection) {
					BlockPos p = new BlockPos(this.following).offset(this.following.getHorizontalFacing().getOpposite()).down();
					this.mob.getNavigator().tryMoveToXYZ((double) p.getX(), (double) p.getY(), (double) p.getZ(), 1.0D);

					if (this.mob.getDistanceToEntity(this.following) < 4.0F) {
						this.timeToRecalcPath = 0;
						this.inBoatDirection = true;
					}
				} else {
					BlockPos p = new BlockPos(this.following).offset(this.following.getHorizontalFacing(), 10);
					this.mob.getNavigator().tryMoveToXYZ((double) p.getX(), (double) (p.getY() - 1), (double) p.getZ(), 1.0D);

					if (this.mob.getDistanceToEntity(this.following) > 12.0F) {
						this.timeToRecalcPath = 0;
						this.inBoatDirection = false;
					}
				}
			}
		}
	}
}
