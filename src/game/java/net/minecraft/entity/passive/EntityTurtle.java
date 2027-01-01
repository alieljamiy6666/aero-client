package net.minecraft.entity.passive;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.block.AeroOceanBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockTurtleEgg;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.AeroAIMoveToBlock;
import net.minecraft.entity.ai.AeroRandomPos;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.AeroPathNavigateAmphibious;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.stats.StatList;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the sea turtle (1.20's Turtle). It spawns on
 * the sand of beaches and remembers that beach as its home. It swims far out
 * into the ocean and comes back home now and then; it is slow on land and
 * goes back to the water. Two turtles in love (seagrass) breed: one gets eggs,
 * goes home and digs a nest in the sand, laying 1 to 4 eggs. Babies hatch
 * from the eggs and drop a scute when they grow up. Lightning kills it (and
 * it drops a bowl). It never drowns and can't be leashed.
 */
public class EntityTurtle extends EntityAnimal {
	private static final DataParameter<BlockPos> HOME_POS = EntityDataManager.<BlockPos>createKey(13, DataSerializers.BLOCK_POS);
	private static final DataParameter<Boolean> HAS_EGG = EntityDataManager.<Boolean>createKey(14, DataSerializers.BOOLEAN);
	private static final DataParameter<Boolean> LAYING_EGG = EntityDataManager.<Boolean>createKey(15, DataSerializers.BOOLEAN);
	private static final DataParameter<BlockPos> TRAVEL_POS = EntityDataManager.<BlockPos>createKey(16, DataSerializers.BLOCK_POS);
	private static final DataParameter<Boolean> GOING_HOME = EntityDataManager.<Boolean>createKey(17, DataSerializers.BOOLEAN);
	private static final DataParameter<Boolean> TRAVELLING = EntityDataManager.<Boolean>createKey(18, DataSerializers.BOOLEAN);
	int layEggCounter;
	/** 1.20's BABY_ON_LAND_SELECTOR: what zombies, skeletons, wild wolves and ocelots hunt. */
	public static final com.google.common.base.Predicate<net.minecraft.entity.Entity> BABY_ON_LAND = e -> e instanceof EntityTurtle
			&& ((EntityTurtle) e).isChild() && !e.isInWater();

	public EntityTurtle(World worldIn) {
		super(worldIn);
		this.setSize(1.2F, 0.4F);
		this.setPathPriority(PathNodeType.WATER, 0.0F);
		this.setPathPriority(PathNodeType.DOOR_IRON_CLOSED, -1.0F);
		this.setPathPriority(PathNodeType.DOOR_WOOD_CLOSED, -1.0F);
		this.setPathPriority(PathNodeType.DOOR_OPEN, -1.0F);
		this.moveHelper = new MoveHelper(this);
		this.stepHeight = 1.0F;
	}

	/** Babies are much smaller than other animals' (1.20: 0.3). */
	public void setScaleForAge(boolean child) {
		this.setScale(child ? 0.3F : 1.0F);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(HOME_POS, BlockPos.ORIGIN);
		this.dataManager.register(HAS_EGG, Boolean.FALSE);
		this.dataManager.register(TRAVEL_POS, BlockPos.ORIGIN);
		this.dataManager.register(GOING_HOME, Boolean.FALSE);
		this.dataManager.register(TRAVELLING, Boolean.FALSE);
		this.dataManager.register(LAYING_EGG, Boolean.FALSE);
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new AIPanic(this, 1.2D));
		this.tasks.addTask(1, new AIBreed(this, 1.0D));
		this.tasks.addTask(1, new AILayEgg(this, 1.0D));
		this.tasks.addTask(2, new EntityAITempt(this, 1.1D, Item.getItemFromBlock(AeroOceanBlocks.SEAGRASS), false));
		this.tasks.addTask(3, new AIGoToWater(this, 1.0D));
		this.tasks.addTask(4, new AIGoHome(this, 1.0D));
		this.tasks.addTask(7, new AITravel(this, 1.0D));
		this.tasks.addTask(8, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(9, new AIRandomStroll(this, 1.0D));
	}

	/** 1.20's TurtlePathNavigation: amphibious, and while travelling it only goes for water. */
	protected PathNavigate getNewNavigator(World worldIn) {
		return new AeroPathNavigateAmphibious(this, worldIn, false);
	}

	// ------------------------------------------------------------------ data

	public void setHomePos(BlockPos pos) {
		this.dataManager.set(HOME_POS, pos);
	}

	public BlockPos getHomePos() {
		return (BlockPos) this.dataManager.get(HOME_POS);
	}

	void setTravelPos(BlockPos pos) {
		this.dataManager.set(TRAVEL_POS, pos);
	}

	BlockPos getTravelPos() {
		return (BlockPos) this.dataManager.get(TRAVEL_POS);
	}

	public boolean hasEgg() {
		return ((Boolean) this.dataManager.get(HAS_EGG)).booleanValue();
	}

	public void setHasEgg(boolean egg) {
		this.dataManager.set(HAS_EGG, Boolean.valueOf(egg));
	}

	public boolean isLayingEgg() {
		return ((Boolean) this.dataManager.get(LAYING_EGG)).booleanValue();
	}

	void setLayingEgg(boolean laying) {
		this.layEggCounter = laying ? 1 : 0;
		this.dataManager.set(LAYING_EGG, Boolean.valueOf(laying));
	}

	public boolean isGoingHome() {
		return ((Boolean) this.dataManager.get(GOING_HOME)).booleanValue();
	}

	void setGoingHome(boolean b) {
		this.dataManager.set(GOING_HOME, Boolean.valueOf(b));
	}

	public boolean isTravelling() {
		return ((Boolean) this.dataManager.get(TRAVELLING)).booleanValue();
	}

	void setTravelling(boolean b) {
		this.dataManager.set(TRAVELLING, Boolean.valueOf(b));
	}

	/** Whether {@code pos} is within {@code d} blocks of its home (1.20's closerToCenterThan). */
	boolean nearHome(double d) {
		BlockPos h = this.getHomePos();
		double dx = (double) h.getX() + 0.5D - this.posX;
		double dy = (double) h.getY() + 0.5D - this.posY;
		double dz = (double) h.getZ() + 0.5D - this.posZ;
		return dx * dx + dy * dy + dz * dz < d * d;
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		BlockPos h = this.getHomePos();
		compound.setInteger("HomePosX", h.getX());
		compound.setInteger("HomePosY", h.getY());
		compound.setInteger("HomePosZ", h.getZ());
		compound.setBoolean("HasEgg", this.hasEgg());
		BlockPos t = this.getTravelPos();
		compound.setInteger("TravelPosX", t.getX());
		compound.setInteger("TravelPosY", t.getY());
		compound.setInteger("TravelPosZ", t.getZ());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		int x = compound.getInteger("HomePosX");
		int y = compound.getInteger("HomePosY");
		int z = compound.getInteger("HomePosZ");
		this.setHomePos(new BlockPos(x, y, z));
		super.readEntityFromNBT(compound);
		this.setHasEgg(compound.getBoolean("HasEgg"));
		this.setTravelPos(new BlockPos(compound.getInteger("TravelPosX"), compound.getInteger("TravelPosY"),
				compound.getInteger("TravelPosZ")));
	}

	// ------------------------------------------------------------------ spawning

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		this.setHomePos(new BlockPos(this));
		this.setTravelPos(BlockPos.ORIGIN);
		return super.onInitialSpawn(difficulty, livingdata);
	}

	/** 1.20's checkTurtleSpawnRules: on sand, less than 4 above sea level, in the light. */
	public boolean getCanSpawnHere() {
		BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);
		return pos.getY() < this.world.getSeaLevel() + 4 && BlockTurtleEgg.onSand(this.world, pos)
				&& this.world.getLight(pos) > 8;
	}

	/** Water and its sandy beach are where it likes to be. */
	public float getBlockPathWeight(BlockPos pos) {
		if (!this.isGoingHome() && this.world.getBlockState(pos).getMaterial() == Material.WATER) {
			return 10.0F;
		}

		return BlockTurtleEgg.onSand(this.world, pos) ? 10.0F : super.getBlockPathWeight(pos);
	}

	// ------------------------------------------------------------------ living

	public boolean isPushedByWater() {
		return false;
	}

	public boolean canBreatheUnderwater() {
		return true;
	}

	public EnumCreatureAttribute getCreatureAttribute() {
		return EnumCreatureAttribute.WATER;
	}

	public int getTalkInterval() {
		return 200;
	}

	public boolean canBeLeashedTo(EntityPlayer player) {
		return false;
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		// digging the nest: sand flies up
		if (this.isEntityAlive() && this.isLayingEgg() && this.layEggCounter >= 1 && this.layEggCounter % 5 == 0) {
			BlockPos pos = new BlockPos(this);

			if (BlockTurtleEgg.onSand(this.world, pos)) {
				this.world.playEvent(2001, pos, Block.getStateId(this.world.getBlockState(pos.down())));
			}
		}
	}

	/** Growing up drops a scute (1.20's ageBoundaryReached, also when fed seagrass). */
	public void setGrowingAge(int age) {
		int old = this.getGrowingAge();
		super.setGrowingAge(age);

		if (this.world != null && !this.world.isRemote && old < 0 && age >= 0
				&& this.world.getGameRules().getBoolean("doMobLoot")) {
			this.dropItem(AeroItems.SCUTE, 1);
		}
	}

	/** In water it swims (sinking a little unless it hunts or is close to home). */
	public void func_191986_a(float strafe, float vertical, float forward) {
		if (this.isServerWorld() && this.isInWater()) {
			this.func_191958_b(strafe, vertical, forward, 0.1F);
			this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.8999999761581421D;
			this.motionY *= 0.8999999761581421D;
			this.motionZ *= 0.8999999761581421D;

			if (this.getAttackTarget() == null && (!this.isGoingHome() || !this.nearHome(20.0D))) {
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

	/** Lightning kills it. */
	public void onStruckByLightning(EntityLightningBolt lightningBolt) {
		this.attackEntityFrom(DamageSource.lightningBolt, Float.MAX_VALUE);
	}

	// ------------------------------------------------------------------ drops

	/** 1.20's loot: 0-2 seagrass (+ Looting), and a bowl when lightning killed it. */
	protected void dropLoot(boolean wasRecentlyHit, int lootingModifier, DamageSource source) {
		int n = this.rand.nextInt(3);

		if (lootingModifier > 0) {
			n += Math.round((float) lootingModifier * this.rand.nextFloat());
		}

		if (n > 0) {
			this.entityDropItem(new ItemStack(AeroOceanBlocks.SEAGRASS, n), 0.0F);
		}

		if (source == DamageSource.lightningBolt) {
			this.dropItem(Items.BOWL, 1);
		}
	}

	// ------------------------------------------------------------------ breeding

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == Item.getItemFromBlock(AeroOceanBlocks.SEAGRASS);
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		// (1.20's canFallInLove: not while it carries eggs)
		if (this.hasEgg() && !this.isChild() && this.isBreedingItem(player.getHeldItem(hand))) {
			return false;
		}

		return super.processInteract(player, hand);
	}

	public EntityAgeable createChild(EntityAgeable ageable) {
		return new EntityTurtle(this.world);
	}

	// ------------------------------------------------------------------ sounds

	@Nullable
	protected SoundEvent getAmbientSound() {
		return !this.isInWater() && this.onGround && !this.isChild() ? AeroSounds.TURTLE_AMBIENT_LAND : null;
	}

	protected SoundEvent getSwimSound() {
		return AeroSounds.TURTLE_SWIM;
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return this.isChild() ? AeroSounds.TURTLE_HURT_BABY : AeroSounds.TURTLE_HURT;
	}

	protected SoundEvent getDeathSound() {
		return this.isChild() ? AeroSounds.TURTLE_DEATH_BABY : AeroSounds.TURTLE_DEATH;
	}

	protected void playStepSound(BlockPos pos, Block blockIn) {
		this.playSound(this.isChild() ? AeroSounds.TURTLE_SHAMBLE_BABY : AeroSounds.TURTLE_SHAMBLE, 0.15F, 1.0F);
	}

	// ------------------------------------------------------------------ AI helpers

	/** 1.12 asks a task whether to start every 3 ticks, 1.20 every 2: delays in checks, 1.20's ticks. */
	static int checks(int ticks) {
		return (ticks + 2) / 3;
	}

	static boolean isWater(World world, BlockPos pos) {
		IBlockState s = world.getBlockState(pos);
		return s.getBlock() instanceof BlockLiquid && s.getMaterial() == Material.WATER;
	}

	/** 1.20's TurtlePathNavigation.isStableDestination (as a place to go). */
	boolean stableDestination(BlockPos pos) {
		if (this.isTravelling()) {
			return isWater(this.world, pos);
		}

		return !this.world.isAirBlock(pos.down());
	}

	@Nullable
	Vec3d posTowards(int xz, int y, Vec3d target, double angle) {
		return AeroRandomPos.towards(this, xz, y, target, angle, p -> this.stableDestination(p));
	}

	// ------------------------------------------------------------------ AI

	/** 1.20's TurtlePanicGoal: when hurt or burning, run to water within 7 blocks (or anywhere). */
	static class AIPanic extends EntityAIBase {
		private final EntityTurtle turtle;
		private final double speed;
		private double x, y, z;

		AIPanic(EntityTurtle turtle, double speed) {
			this.turtle = turtle;
			this.speed = speed;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (this.turtle.getAITarget() == null && !this.turtle.isBurning()) {
				return false;
			}

			BlockPos water = this.lookForWater(7);

			if (water != null) {
				this.x = (double) water.getX();
				this.y = (double) water.getY();
				this.z = (double) water.getZ();
				return true;
			}

			Vec3d v = RandomPositionGenerator.findRandomTarget(this.turtle, 5, 4);

			if (v == null) {
				return false;
			}

			this.x = v.xCoord;
			this.y = v.yCoord;
			this.z = v.zCoord;
			return true;
		}

		@Nullable
		private BlockPos lookForWater(int range) {
			BlockPos me = new BlockPos(this.turtle);

			if (this.turtle.world.getBlockState(me).getCollisionBoundingBox(this.turtle.world, me) != Block.NULL_AABB) {
				return null;
			}

			BlockPos best = null;
			double bestD = Double.MAX_VALUE;

			for (BlockPos p : BlockPos.getAllInBox(me.add(-range, -1, -range), me.add(range, 1, range))) {
				if (this.turtle.world.getBlockState(p).getMaterial() == Material.WATER) {
					double d = p.distanceSq(me);

					if (d < bestD) {
						bestD = d;
						best = p;
					}
				}
			}

			return best;
		}

		public void startExecuting() {
			this.turtle.getNavigator().tryMoveToXYZ(this.x, this.y, this.z, this.speed);
		}

		public boolean continueExecuting() {
			return !this.turtle.getNavigator().noPath();
		}
	}

	/** 1.20's TurtleBreedGoal: two turtles in love meet; one of them gets eggs (no baby yet). */
	static class AIBreed extends EntityAIBase {
		private final EntityTurtle turtle;
		private final double speed;
		private EntityTurtle partner;
		private int loveTime;

		AIBreed(EntityTurtle turtle, double speed) {
			this.turtle = turtle;
			this.speed = speed;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			if (!this.turtle.isInLove() || this.turtle.hasEgg()) {
				return false;
			}

			this.partner = this.freePartner();
			return this.partner != null;
		}

		@Nullable
		private EntityTurtle freePartner() {
			List<EntityTurtle> list = this.turtle.world.getEntitiesWithinAABB(EntityTurtle.class,
					this.turtle.getEntityBoundingBox().expandXyz(8.0D));
			double best = Double.MAX_VALUE;
			EntityTurtle found = null;

			for (EntityTurtle t : list) {
				if (this.turtle.canMateWith(t) && this.turtle.getDistanceSqToEntity(t) < best) {
					found = t;
					best = this.turtle.getDistanceSqToEntity(t);
				}
			}

			return found;
		}

		public boolean continueExecuting() {
			return this.partner.isEntityAlive() && this.partner.isInLove() && this.loveTime < 60;
		}

		public void resetTask() {
			this.partner = null;
			this.loveTime = 0;
		}

		public void updateTask() {
			this.turtle.getLookHelper().setLookPositionWithEntity(this.partner, 10.0F,
					(float) this.turtle.getVerticalFaceSpeed());
			this.turtle.getNavigator().tryMoveToEntityLiving(this.partner, this.speed);
			++this.loveTime;

			if (this.loveTime >= 60 && this.turtle.getDistanceSqToEntity(this.partner) < 9.0D) {
				this.breed();
			}
		}

		private void breed() {
			EntityPlayerMP player = this.turtle.func_191993_do();

			if (player == null && this.partner.func_191993_do() != null) {
				player = this.partner.func_191993_do();
			}

			if (player != null) {
				player.addStat(StatList.ANIMALS_BRED);
				CriteriaTriggers.field_192134_n.func_192168_a(player, this.turtle, this.partner, (EntityAgeable) null);
			}

			this.turtle.setHasEgg(true);
			this.turtle.setGrowingAge(6000);
			this.partner.setGrowingAge(6000);
			this.turtle.resetInLove();
			this.partner.resetInLove();

			if (this.turtle.world.getGameRules().getBoolean("doMobLoot")) {
				this.turtle.world.spawnEntityInWorld(new EntityXPOrb(this.turtle.world, this.turtle.posX,
						this.turtle.posY, this.turtle.posZ, this.turtle.rand.nextInt(7) + 1));
			}
		}
	}

	/** 1.20's TurtleLayEggGoal: with eggs, near home, it digs into sand for 10 seconds and lays 1-4 eggs. */
	static class AILayEgg extends AeroAIMoveToBlock {
		private final EntityTurtle turtle;

		AILayEgg(EntityTurtle turtle, double speed) {
			super(turtle, speed, 16);
			this.turtle = turtle;
		}

		public boolean shouldExecute() {
			return this.turtle.hasEgg() && this.turtle.nearHome(9.0D) && super.shouldExecute();
		}

		public boolean continueExecuting() {
			return super.continueExecuting() && this.turtle.hasEgg() && this.turtle.nearHome(9.0D);
		}

		public void updateTask() {
			super.updateTask();
			BlockPos pos = new BlockPos(this.turtle);

			if (!this.turtle.isInWater() && this.isReachedTarget()) {
				if (this.turtle.layEggCounter < 1) {
					this.turtle.setLayingEgg(true);
				} else if (this.turtle.layEggCounter > 200) {
					World world = this.turtle.world;
					world.playSound((EntityPlayer) null, pos, AeroSounds.TURTLE_LAY_EGG, SoundCategory.BLOCKS, 0.3F,
							0.9F + world.rand.nextFloat() * 0.2F);
					world.setBlockState(this.blockPos.up(), AeroOceanBlocks.TURTLE_EGG.getDefaultState()
							.withProperty(BlockTurtleEgg.EGGS, Integer.valueOf(this.turtle.rand.nextInt(4) + 1)), 3);
					this.turtle.setHasEgg(false);
					this.turtle.setLayingEgg(false);
					this.turtle.setInLove((EntityPlayer) null);
				}

				if (this.turtle.isLayingEgg()) {
					++this.turtle.layEggCounter;
				}
			}
		}

		protected boolean isValidTarget(World world, BlockPos pos) {
			return world.isAirBlock(pos.up()) && BlockTurtleEgg.isSand(world, pos);
		}
	}

	/** 1.20's TurtleGoToWaterGoal: on land (unless heading home or carrying eggs), back to water within 24 blocks. */
	static class AIGoToWater extends AeroAIMoveToBlock {
		private final EntityTurtle turtle;

		AIGoToWater(EntityTurtle turtle, double speed) {
			super(turtle, speed, 24);
			this.turtle = turtle;
			this.verticalSearchStart = -1;
		}

		public boolean continueExecuting() {
			return !this.turtle.isInWater() && this.tryTicks <= 1200 && this.isValidTarget(this.turtle.world, this.blockPos);
		}

		public boolean shouldExecute() {
			if (this.turtle.isChild() && !this.turtle.isInWater()) {
				return super.shouldExecute();
			}

			return !this.turtle.isGoingHome() && !this.turtle.isInWater() && !this.turtle.hasEgg() && super.shouldExecute();
		}

		public boolean shouldRecalculatePath() {
			return this.tryTicks % 160 == 0;
		}

		protected boolean isValidTarget(World world, BlockPos pos) {
			return isWater(world, pos);
		}
	}

	/** 1.20's TurtleGoHomeGoal: with eggs (or now and then, when far away) it swims home. */
	static class AIGoHome extends EntityAIBase {
		private final EntityTurtle turtle;
		private final double speed;
		private boolean stuck;
		private int closeToHomeTryTicks;

		AIGoHome(EntityTurtle turtle, double speed) {
			this.turtle = turtle;
			this.speed = speed;
		}

		public boolean shouldExecute() {
			if (this.turtle.isChild()) {
				return false;
			} else if (this.turtle.hasEgg()) {
				return true;
			} else if (this.turtle.rand.nextInt(checks(700)) != 0) {
				return false;
			}

			return !this.turtle.nearHome(64.0D);
		}

		public void startExecuting() {
			this.turtle.setGoingHome(true);
			this.stuck = false;
			this.closeToHomeTryTicks = 0;
		}

		public void resetTask() {
			this.turtle.setGoingHome(false);
		}

		public boolean continueExecuting() {
			return !this.turtle.nearHome(7.0D) && !this.stuck && this.closeToHomeTryTicks <= 600;
		}

		public void updateTask() {
			BlockPos home = this.turtle.getHomePos();
			boolean close = this.turtle.nearHome(16.0D);

			if (close) {
				++this.closeToHomeTryTicks;
			}

			if (this.turtle.getNavigator().noPath()) {
				Vec3d target = new Vec3d((double) home.getX() + 0.5D, (double) home.getY(), (double) home.getZ() + 0.5D);
				Vec3d v = this.turtle.posTowards(16, 3, target, (double) ((float) Math.PI / 10F));

				if (v == null) {
					v = this.turtle.posTowards(8, 7, target, (double) ((float) Math.PI / 2F));
				}

				if (v != null && !close && !isWater(this.turtle.world, new BlockPos(v))) {
					v = this.turtle.posTowards(16, 5, target, (double) ((float) Math.PI / 2F));
				}

				if (v == null) {
					this.stuck = true;
					return;
				}

				this.turtle.getNavigator().tryMoveToXYZ(v.xCoord, v.yCoord, v.zCoord, this.speed);
			}
		}
	}

	/** 1.20's TurtleTravelGoal: in the water, it heads for a spot up to 512 blocks away. */
	static class AITravel extends EntityAIBase {
		private final EntityTurtle turtle;
		private final double speed;
		private boolean stuck;

		AITravel(EntityTurtle turtle, double speed) {
			this.turtle = turtle;
			this.speed = speed;
		}

		public boolean shouldExecute() {
			return !this.turtle.isGoingHome() && !this.turtle.hasEgg() && this.turtle.isInWater();
		}

		public void startExecuting() {
			int k = this.turtle.rand.nextInt(1025) - 512;
			int l = this.turtle.rand.nextInt(9) - 4;
			int i1 = this.turtle.rand.nextInt(1025) - 512;

			if ((double) l + this.turtle.posY > (double) (this.turtle.world.getSeaLevel() - 1)) {
				l = 0;
			}

			this.turtle.setTravelPos(new BlockPos((double) k + this.turtle.posX, (double) l + this.turtle.posY,
					(double) i1 + this.turtle.posZ));
			this.turtle.setTravelling(true);
			this.stuck = false;
		}

		public void updateTask() {
			if (this.turtle.getNavigator().noPath()) {
				BlockPos t = this.turtle.getTravelPos();
				Vec3d target = new Vec3d((double) t.getX() + 0.5D, (double) t.getY(), (double) t.getZ() + 0.5D);
				Vec3d v = this.turtle.posTowards(16, 3, target, (double) ((float) Math.PI / 10F));

				if (v == null) {
					v = this.turtle.posTowards(8, 7, target, (double) ((float) Math.PI / 2F));
				}

				if (v != null && !this.turtle.world.isAreaLoaded(new BlockPos(v), 34)) {
					v = null;
				}

				if (v == null) {
					this.stuck = true;
					return;
				}

				this.turtle.getNavigator().tryMoveToXYZ(v.xCoord, v.yCoord, v.zCoord, this.speed);
			}
		}

		public boolean continueExecuting() {
			return !this.turtle.getNavigator().noPath() && !this.stuck && !this.turtle.isGoingHome()
					&& !this.turtle.isInLove() && !this.turtle.hasEgg();
		}

		public void resetTask() {
			this.turtle.setTravelling(false);
		}
	}

	/** 1.20's TurtleRandomStrollGoal: wanders on land (not while heading home or carrying eggs). */
	static class AIRandomStroll extends EntityAIWander {
		private final EntityTurtle turtle;

		AIRandomStroll(EntityTurtle turtle, double speed) {
			super(turtle, speed, checks(100));
			this.turtle = turtle;
		}

		public boolean shouldExecute() {
			return !this.turtle.isInWater() && !this.turtle.isGoingHome() && !this.turtle.hasEgg() && super.shouldExecute();
		}
	}

	/**
	 * 1.20's TurtleMoveControl: fast in water near home, slower far from home,
	 * babies slowest, slow on land; rises toward where it swims.
	 */
	static class MoveHelper extends EntityMoveHelper {
		private final EntityTurtle turtle;

		MoveHelper(EntityTurtle turtle) {
			super(turtle);
			this.turtle = turtle;
		}

		private void updateSpeed() {
			if (this.turtle.isInWater()) {
				this.turtle.motionY += 0.005D;

				if (!this.turtle.nearHome(16.0D)) {
					this.turtle.setAIMoveSpeed(Math.max(this.turtle.getAIMoveSpeed() / 2.0F, 0.08F));
				}

				if (this.turtle.isChild()) {
					this.turtle.setAIMoveSpeed(Math.max(this.turtle.getAIMoveSpeed() / 3.0F, 0.06F));
				}
			} else if (this.turtle.onGround) {
				this.turtle.setAIMoveSpeed(Math.max(this.turtle.getAIMoveSpeed() / 2.0F, 0.06F));
			}
		}

		public void onUpdateMoveHelper() {
			this.updateSpeed();

			if (this.action == EntityMoveHelper.Action.MOVE_TO && !this.turtle.getNavigator().noPath()) {
				double d0 = this.posX - this.turtle.posX;
				double d1 = this.posY - this.turtle.posY;
				double d2 = this.posZ - this.turtle.posZ;
				double d3 = Math.sqrt(d0 * d0 + d1 * d1 + d2 * d2);

				if (d3 < 9.999999747378752E-6D) {
					this.turtle.setAIMoveSpeed(0.0F);
				} else {
					d1 = d1 / d3;
					float f = (float) (MathHelper.atan2(d2, d0) * (180D / Math.PI)) - 90.0F;
					this.turtle.rotationYaw = this.limitAngle(this.turtle.rotationYaw, f, 90.0F);
					this.turtle.renderYawOffset = this.turtle.rotationYaw;
					float f1 = (float) (this.speed
							* this.turtle.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
					float now = this.turtle.getAIMoveSpeed();
					this.turtle.setAIMoveSpeed(now + 0.125F * (f1 - now));
					this.turtle.motionY += (double) this.turtle.getAIMoveSpeed() * d1 * 0.1D;
				}
			} else {
				this.turtle.setAIMoveSpeed(0.0F);
			}
		}
	}
}
