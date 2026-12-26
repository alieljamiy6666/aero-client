package net.minecraft.entity.passive;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.AeroMangroveBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * Aero Client (Minecraft 1.20): the frog. It walks slowly, makes long jumps
 * (1.20's LongJumpToRandomPos and its jump arc), swims, croaks, and eats
 * small slimes and magma cubes with its tongue (a magma cube becomes a
 * froglight of the frog's color). Bred with slime balls, a frog lays
 * frogspawn on water next to land. Temperate (orange), warm (white) and cold
 * (green) frogs come from where they hatch or spawn, as in 1.20.
 */
public class EntityFrog extends EntityAnimal {
	public static final String[] VARIANTS = { "temperate", "warm", "cold" };
	public static final int POSE_STANDING = 0, POSE_CROAKING = 1, POSE_USING_TONGUE = 2, POSE_LONG_JUMPING = 3;
	private static final DataParameter<Integer> VARIANT = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);
	private static final DataParameter<Integer> POSE = EntityDataManager.<Integer>createKey(14, DataSerializers.VARINT);

	private boolean pregnant;
	private int poseTicks;
	private int longJumpCooldown;
	private boolean longJumping;
	private int longJumpAirTicks;
	// (client: when each animation started, in ticks)
	private int lastPose = -1;
	private int poseStartTick;
	private int swimIdleStart = -1;

	public EntityFrog(World worldIn) {
		super(worldIn);
		this.setSize(0.5F, 0.5F);
		this.stepHeight = 1.0F;
		this.moveHelper = new MoveHelper(this);
		this.longJumpCooldown = 100 + this.rand.nextInt(41);
	}

	protected PathNavigate getNewNavigator(World worldIn) {
		return new net.minecraft.pathfinding.AeroPathNavigateAmphibious(this, worldIn, true);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(VARIANT, Integer.valueOf(0));
		this.dataManager.register(POSE, Integer.valueOf(POSE_STANDING));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(1.0D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(10.0D);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAIPanic(this, 2.0D));
		this.tasks.addTask(1, new AIEat(this));
		this.tasks.addTask(2, new AIMate(this));
		this.tasks.addTask(2, new AILaySpawn(this));
		this.tasks.addTask(3, new EntityAITempt(this, 1.25D, Items.SLIME_BALL, false));
		this.tasks.addTask(4, new AILongJump(this));
		this.tasks.addTask(5, new AICroak(this));
		this.tasks.addTask(6, new EntityAIWander(this, 1.0D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
	}

	// ------------------------------------------------------------------ data

	public int getVariant() {
		return MathHelper.clamp(((Integer) this.dataManager.get(VARIANT)).intValue(), 0, VARIANTS.length - 1);
	}

	public void setVariant(int v) {
		this.dataManager.set(VARIANT, Integer.valueOf(v));
	}

	public int getPose() {
		return ((Integer) this.dataManager.get(POSE)).intValue();
	}

	public void setPose(int pose) {
		this.dataManager.set(POSE, Integer.valueOf(pose));
		this.poseTicks = 0;
	}

	public boolean isPregnant() {
		return this.pregnant;
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setString("variant", "minecraft:" + VARIANTS[this.getVariant()]);
		compound.setBoolean("AeroPregnant", this.pregnant);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		String v = compound.getString("variant").replace("minecraft:", "");

		for (int i = 0; i < VARIANTS.length; ++i) {
			if (VARIANTS[i].equals(v)) {
				this.setVariant(i);
			}
		}

		this.pregnant = compound.getBoolean("AeroPregnant");
	}

	/**
	 * 1.20's frog variant by biome: warm in deserts, jungles, savannas,
	 * badlands, warm oceans, mangrove swamps and the Nether; cold in snowy
	 * and frozen places; temperate elsewhere.
	 */
	public static int variantFor(Biome biome) {
		if (biome == null) {
			return 0;
		}

		net.minecraft.util.ResourceLocation id = Biome.REGISTRY.getNameForObject(biome);
		String n = id == null ? "" : id.getResourcePath();

		if (n.contains("desert") || n.contains("jungle") || n.contains("savanna") || n.contains("mesa")
				|| n.equals("warm_ocean") || n.equals("mangrove_swamp") || n.equals("hell") || n.contains("soul_sand")
				|| n.contains("crimson") || n.contains("warped") || n.contains("basalt")) {
			return 1;
		}

		if (n.contains("ice") || n.contains("frozen") || n.contains("taiga_cold") || n.equals("cold_beach")
				|| n.equals("sky")) {
			return 2;
		}

		return 0;
	}

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		this.setVariant(variantFor(this.world.getBiome(new BlockPos(this))));
		return super.onInitialSpawn(difficulty, livingdata);
	}

	/** 1.20: on grass, mud or mangrove roots, in light above 8. */
	public boolean getCanSpawnHere() {
		BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);
		Block below = this.world.getBlockState(pos.down()).getBlock();
		return (below == Blocks.GRASS || below == AeroMangroveBlocks.MUD || below == AeroMangroveBlocks.MANGROVE_ROOTS
				|| below == AeroMangroveBlocks.MUDDY_MANGROVE_ROOTS) && this.world.getLight(pos) > 8
				&& this.world.checkNoEntityCollision(this.getEntityBoundingBox())
				&& this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty();
	}

	// ------------------------------------------------------------------ breeding

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == Items.SLIME_BALL;
	}

	/** Frogs don't have young: a bred frog lays frogspawn. */
	@Nullable
	public EntityAgeable createChild(EntityAgeable ageable) {
		return null;
	}

	// ------------------------------------------------------------------ living

	public float getEyeHeight() {
		return this.height * 0.85F;
	}

	public int getVerticalFaceSpeed() {
		return 35;
	}

	public void fall(float distance, float damageMultiplier) {
		super.fall(Math.max(0.0F, distance - 5.0F), damageMultiplier); // (1.20: 5 less fall damage)
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (!this.world.isRemote) {
			++this.poseTicks;

			if (this.longJumpCooldown > 0) {
				--this.longJumpCooldown;
			}

			int pose = this.getPose();

			if (pose == POSE_CROAKING && (this.poseTicks >= 60 || this.isInWater())) {
				this.setPose(POSE_STANDING);
			} else if (pose == POSE_USING_TONGUE && this.poseTicks >= 12) {
				this.setPose(POSE_STANDING);
			} else if (pose == POSE_LONG_JUMPING) {
				++this.longJumpAirTicks;

				if (this.longJumpAirTicks > 2 && (this.onGround || this.isInWater()) || this.longJumpAirTicks > 100) {
					this.setPose(POSE_STANDING);
					this.longJumping = false;
					this.longJumpCooldown = 100 + this.rand.nextInt(41);
				}
			}
		} else {
			int pose = this.getPose();

			if (pose != this.lastPose) {
				this.lastPose = pose;
				this.poseStartTick = this.ticksExisted;
			}

			boolean idle = this.isInWater() && this.motionX * this.motionX + this.motionZ * this.motionZ < 1.0E-5D;

			if (idle && this.swimIdleStart < 0) {
				this.swimIdleStart = this.ticksExisted;
			} else if (!idle) {
				this.swimIdleStart = -1;
			}
		}
	}

	/** For the model: seconds since {@code pose} started, or -1 when it isn't the pose now. */
	public float aeroAnimSeconds(int pose, float ageInTicks) {
		return this.getPose() == pose && this.lastPose == pose ? Math.max(0.0F, ageInTicks - (float) this.poseStartTick) / 20.0F : -1.0F;
	}

	public float aeroSwimIdleSeconds(float ageInTicks) {
		return this.swimIdleStart < 0 ? -1.0F : Math.max(0.0F, ageInTicks - (float) this.swimIdleStart) / 20.0F;
	}

	/**
	 * 1.20's LivingEntity water movement (frogs swim with no gravity: their
	 * move control lifts them as much as they sink), and the hop out of water
	 * at an edge. In a long jump there's no air drag sideways (1.20's
	 * discardFriction).
	 */
	public void func_191986_a(float strafe, float vertical, float forward) {
		if (this.isServerWorld() && this.isInWater()) {
			double y0 = this.posY;
			this.func_191958_b(strafe, vertical, forward, 0.02F);
			this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.8D;
			this.motionY *= 0.8D;
			this.motionZ *= 0.8D;

			if (this.isCollidedHorizontally
					&& this.isOffsetPositionInLiquid(this.motionX, this.motionY + 0.6000000238418579D - this.posY + y0, this.motionZ)) {
				this.motionY = 0.30000001192092896D;
			}

			this.prevLimbSwingAmount = this.limbSwingAmount;
			double dx = this.posX - this.prevPosX;
			double dz = this.posZ - this.prevPosZ;
			float f = MathHelper.sqrt(dx * dx + dz * dz) * 4.0F;
			this.limbSwingAmount += (Math.min(f, 1.0F) - this.limbSwingAmount) * 0.4F;
			this.limbSwing += this.limbSwingAmount;
			return;
		}

		if (this.longJumping && !this.onGround) {
			double mx = this.motionX, mz = this.motionZ;
			super.func_191986_a(0.0F, 0.0F, 0.0F);
			this.motionX = this.motionX / 0.91D;
			this.motionZ = this.motionZ / 0.91D;
			return;
		}

		super.func_191986_a(strafe, vertical, forward);
	}

	// ------------------------------------------------------------------ sounds

	protected SoundEvent getAmbientSound() {
		return null; // (frogs croak with their animation: see AICroak)
	}

	protected SoundEvent getHurtSound(net.minecraft.util.DamageSource source) {
		return AeroSounds.FROG_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.FROG_DEATH;
	}

	protected void playStepSound(BlockPos pos, Block blockIn) {
		this.playSound(AeroSounds.FROG_STEP, 0.15F, 1.0F);
	}

	// ------------------------------------------------------------------ eating

	/** 1.20's frog_food: slimes and magma cubes of size 1. */
	public static boolean isFood(net.minecraft.entity.Entity e) {
		return e instanceof EntitySlime && e.isEntityAlive() && ((EntitySlime) e).getSlimeSize() == 1;
	}

	/** The tongue: the frog eats it (a magma cube leaves a froglight of the frog's color, a slime a slime ball). */
	void eat(EntitySlime target) {
		this.playSound(AeroSounds.FROG_EAT, 2.0F, 1.0F);

		if (!target.isEntityAlive()) {
			return;
		}

		ItemStack drop = target instanceof EntityMagmaCube
				? new ItemStack(this.getVariant() == 1 ? AeroMangroveBlocks.PEARLESCENT_FROGLIGHT
						: this.getVariant() == 2 ? AeroMangroveBlocks.VERDANT_FROGLIGHT : AeroMangroveBlocks.OCHRE_FROGLIGHT)
				: new ItemStack(Items.SLIME_BALL);
		EntityItem item = new EntityItem(this.world, target.posX, target.posY, target.posZ, drop);
		item.setDefaultPickupDelay();
		this.world.spawnEntityInWorld(item);
		target.setDead();
	}

	// ------------------------------------------------------------------ the long jump

	/** 1.20's LongJumpToRandomPos.calculateJumpVectorForAngle: the launch for a parabola to {@code target}. */
	@Nullable
	Vec3d jumpVector(Vec3d target, int angleDeg) {
		Vec3d from = new Vec3d(this.posX, this.posY, this.posZ);
		Vec3d half = new Vec3d(target.xCoord - from.xCoord, 0.0D, target.zCoord - from.zCoord).normalize().scale(0.5D);
		target = target.subtract(half);
		Vec3d d = target.subtract(from);
		float f = (float) angleDeg * (float) Math.PI / 180.0F;
		double d0 = Math.atan2(d.zCoord, d.xCoord);
		double d1 = d.xCoord * d.xCoord + d.zCoord * d.zCoord;
		double d2 = Math.sqrt(d1);
		double d3 = d.yCoord;
		double d4 = Math.sin((double) (2.0F * f));
		double d6 = Math.pow(Math.cos((double) f), 2.0D);
		double d7 = Math.sin((double) f);
		double d8 = Math.cos((double) f);
		double d9 = Math.sin(d0);
		double d10 = Math.cos(d0);
		double d11 = d1 * 0.08D / (d2 * d4 - 2.0D * d3 * d6);

		if (d11 < 0.0D) {
			return null;
		}

		double d12 = Math.sqrt(d11);

		if (d12 > 1.5D) {
			return null;
		}

		double d13 = d12 * d8;
		double d14 = d12 * d7;
		int steps = MathHelper.ceil(d2 / d13) * 2;
		double d15 = 0.0D;
		Vec3d prev = null;

		for (int j = 0; j < steps - 1; ++j) {
			d15 += d2 / (double) steps;
			double d16 = d7 / d8 * d15 - Math.pow(d15, 2.0D) * 0.08D / (2.0D * d11 * Math.pow(d8, 2.0D));
			Vec3d at = new Vec3d(from.xCoord + d15 * d10, from.yCoord + d16, from.zCoord + d15 * d9);

			if (prev != null) {
				AxisAlignedBB box = new AxisAlignedBB(at.xCoord - this.width / 2.0D, at.yCoord, at.zCoord - this.width / 2.0D,
						at.xCoord + this.width / 2.0D, at.yCoord + this.height, at.zCoord + this.width / 2.0D);

				if (!this.world.getCollisionBoxes(this, box).isEmpty() || this.world.containsAnyLiquid(box)) {
					return null;
				}
			}

			prev = at;
		}

		return new Vec3d(d13 * d10, d14, d13 * d9).scale(0.95D);
	}

	/** A spot to land on: standing room on a block that holds it (or a lily pad / big dripleaf: preferred). */
	boolean isLanding(BlockPos p) {
		IBlockState below = this.world.getBlockState(p.down());
		IBlockState at = this.world.getBlockState(p);

		if (at.getMaterial().isLiquid() || at.getMaterial().blocksMovement() || this.world.getBlockState(p.up()).getMaterial().blocksMovement()) {
			return at.getBlock() == Blocks.WATERLILY;
		}

		return below.getMaterial().blocksMovement() && !below.getMaterial().isLiquid()
				&& below.getBlock() != Blocks.MAGMA && below.getBlock() != Blocks.CACTUS;
	}

	// ------------------------------------------------------------------ AI

	/** Long jumps: every 5-7 seconds on land, to a spot up to 4 blocks across and 2 up or down. */
	static class AILongJump extends EntityAIBase {
		private final EntityFrog frog;
		private Vec3d launch;
		private int prepare;

		AILongJump(EntityFrog frog) {
			this.frog = frog;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			if (this.frog.longJumpCooldown > 0 || !this.frog.onGround || this.frog.isInWater() || this.frog.getPose() != POSE_STANDING
					|| this.frog.isInLove() || this.frog.pregnant || this.frog.getAttackTarget() != null) {
				return false;
			}

			BlockPos me = new BlockPos(this.frog);
			int[] angles = { 65, 70, 75, 80 };

			for (int tries = 0; tries < 20; ++tries) {
				BlockPos p = me.add(this.frog.rand.nextInt(9) - 4, this.frog.rand.nextInt(5) - 2, this.frog.rand.nextInt(9) - 4);

				if (p.distanceSq(me) <= 1.0D || !this.frog.isLanding(p)) {
					continue;
				}

				// (1.20 prefers lily pads and big dripleaves)
				Vec3d target = new Vec3d((double) p.getX() + 0.5D, (double) p.getY(), (double) p.getZ() + 0.5D);

				for (int k = angles.length - 1; k > 0; --k) {
					int j = this.frog.rand.nextInt(k + 1);
					int t = angles[k];
					angles[k] = angles[j];
					angles[j] = t;
				}

				for (int a : angles) {
					Vec3d v = this.frog.jumpVector(target, a);

					if (v != null) {
						this.launch = v;
						this.prepare = 0;
						this.frog.getLookHelper().setLookPosition(target.xCoord, target.yCoord, target.zCoord, 30.0F, 30.0F);
						return true;
					}
				}
			}

			this.frog.longJumpCooldown = 20;
			return false;
		}

		public boolean continueExecuting() {
			return this.launch != null && this.prepare < 40 && !this.frog.longJumping;
		}

		public void updateTask() {
			++this.prepare;
			this.frog.getNavigator().clearPathEntity();
			double yaw = Math.atan2(this.launch.zCoord, this.launch.xCoord) * (180D / Math.PI) - 90.0D;
			this.frog.rotationYaw = (float) yaw;
			this.frog.renderYawOffset = this.frog.rotationYaw;
			this.frog.rotationYawHead = this.frog.rotationYaw;

			if (this.prepare >= 3) {
				this.frog.motionX = this.launch.xCoord;
				this.frog.motionY = this.launch.yCoord;
				this.frog.motionZ = this.launch.zCoord;
				this.frog.isAirBorne = true;
				this.frog.onGround = false;
				this.frog.longJumping = true;
				this.frog.longJumpAirTicks = 0;
				this.frog.setPose(POSE_LONG_JUMPING);
				this.frog.playSound(AeroSounds.FROG_LONG_JUMP, 1.0F, 1.0F);
				this.launch = null;
			}
		}

		public void resetTask() {
			this.launch = null;
		}
	}

	/** Croaking now and then on land, when idle. */
	static class AICroak extends EntityAIBase {
		private final EntityFrog frog;

		AICroak(EntityFrog frog) {
			this.frog = frog;
			this.setMutexBits(0);
		}

		public boolean shouldExecute() {
			return this.frog.getPose() == POSE_STANDING && !this.frog.isInWater() && this.frog.onGround
					&& this.frog.getNavigator().noPath() && this.frog.rand.nextInt(240) == 0;
		}

		public boolean continueExecuting() {
			return false;
		}

		public void startExecuting() {
			this.frog.setPose(POSE_CROAKING);
			this.frog.playSound(AeroSounds.FROG_AMBIENT, this.frog.getSoundVolume(), this.frog.getSoundPitch());
		}
	}

	/** 1.20's ShootTongue: go up to a small slime or magma cube, catch it with the tongue, eat it. */
	static class AIEat extends EntityAIBase {
		private final EntityFrog frog;
		private EntitySlime target;
		private int timer;
		private int tongueTicks = -1;

		AIEat(EntityFrog frog) {
			this.frog = frog;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			if (this.frog.ticksExisted % 10 != 0) {
				return false;
			}

			List<EntitySlime> list = this.frog.world.getEntitiesWithinAABB(EntitySlime.class,
					this.frog.getEntityBoundingBox().expand(10.0D, 4.0D, 10.0D));
			EntitySlime best = null;
			double bd = Double.MAX_VALUE;

			for (EntitySlime s : list) {
				double d = this.frog.getDistanceSqToEntity(s);

				if (isFood(s) && d < bd && this.frog.canEntityBeSeen(s)) {
					bd = d;
					best = s;
				}
			}

			this.target = best;
			return best != null;
		}

		public void startExecuting() {
			this.timer = 0;
			this.tongueTicks = -1;
		}

		public boolean continueExecuting() {
			return this.target != null && (this.tongueTicks >= 0 || isFood(this.target)) && this.timer < 100;
		}

		public void updateTask() {
			++this.timer;
			this.frog.getLookHelper().setLookPositionWithEntity(this.target, 30.0F, 30.0F);

			if (this.tongueTicks >= 0) {
				++this.tongueTicks;

				if (this.tongueTicks == 6) {
					this.frog.eat(this.target);
				}

				if (this.tongueTicks >= 10) {
					this.target = null;
				}

				return;
			}

			double d = this.frog.getDistanceToEntity(this.target);

			if (d <= 1.75D) {
				this.frog.getNavigator().clearPathEntity();
				this.frog.setPose(POSE_USING_TONGUE);
				this.frog.playSound(AeroSounds.FROG_TONGUE, 2.0F, 1.0F);
				this.tongueTicks = 0;
			} else if (this.timer % 10 == 1) {
				this.frog.getNavigator().tryMoveToEntityLiving(this.target, 2.0D);
			}
		}

		public void resetTask() {
			this.target = null;
			this.tongueTicks = -1;
		}
	}

	/** Two frogs in love meet up; one gets frogspawn to lay (frogs have no young). */
	static class AIMate extends EntityAIBase {
		private final EntityFrog frog;
		private EntityFrog mate;
		private int time;

		AIMate(EntityFrog frog) {
			this.frog = frog;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			if (!this.frog.isInLove()) {
				return false;
			}

			for (EntityFrog f : this.frog.world.getEntitiesWithinAABB(EntityFrog.class, this.frog.getEntityBoundingBox().expandXyz(8.0D))) {
				if (f != this.frog && f.isInLove()) {
					this.mate = f;
					return true;
				}
			}

			return false;
		}

		public boolean continueExecuting() {
			return this.mate != null && this.mate.isEntityAlive() && this.mate.isInLove() && this.time < 60;
		}

		public void startExecuting() {
			this.time = 0;
		}

		public void updateTask() {
			this.frog.getLookHelper().setLookPositionWithEntity(this.mate, 10.0F, (float) this.frog.getVerticalFaceSpeed());
			this.frog.getNavigator().tryMoveToEntityLiving(this.mate, 1.0D);
			++this.time;

			if (this.time >= 60 && this.frog.getDistanceSqToEntity(this.mate) < 9.0D) {
				// Aero Client (Minecraft 1.20): bred_animals (no baby: the frog lays spawn), for Two by Two
				net.minecraft.entity.player.EntityPlayerMP who = this.frog.func_191993_do() != null ? this.frog.func_191993_do() : this.mate.func_191993_do();

				if (who != null) {
					who.addStat(net.minecraft.stats.StatList.ANIMALS_BRED);
					net.minecraft.advancements.CriteriaTriggers.field_192134_n.func_192168_a(who, this.frog, this.mate, (EntityAgeable) null);
				}

				this.frog.setGrowingAge(6000);
				this.mate.setGrowingAge(6000);
				this.frog.resetInLove();
				this.mate.resetInLove();
				this.frog.pregnant = true;
				this.frog.world.spawnEntityInWorld(new EntityXPOrb(this.frog.world, this.frog.posX, this.frog.posY,
						this.frog.posZ, this.frog.rand.nextInt(7) + 1));
			}
		}

		public void resetTask() {
			this.mate = null;
			this.time = 0;
		}
	}

	/** 1.20's TryLaySpawnOnWaterNearLand: a pregnant frog on land next to water lays frogspawn on it. */
	static class AILaySpawn extends EntityAIBase {
		private final EntityFrog frog;
		private BlockPos spot;
		private int time;

		AILaySpawn(EntityFrog frog) {
			this.frog = frog;
			this.setMutexBits(3);
		}

		@Nullable
		BlockPos layable(BlockPos standing) {
			BlockPos ground = standing.down();

			for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
				BlockPos w = ground.offset(f);
				IBlockState s = this.frog.world.getBlockState(w);

				if (s.getMaterial() == Material.WATER && s.getBlock() instanceof BlockLiquid
						&& ((Integer) s.getValue(BlockLiquid.LEVEL)).intValue() == 0 && this.frog.world.isAirBlock(w.up())) {
					return w.up();
				}
			}

			return null;
		}

		public boolean shouldExecute() {
			if (!this.frog.pregnant || this.frog.ticksExisted % 20 != 0) {
				return false;
			}

			BlockPos me = new BlockPos(this.frog);

			for (int i = 0; i < 40; ++i) {
				BlockPos p = me.add(this.frog.rand.nextInt(17) - 8, this.frog.rand.nextInt(5) - 2, this.frog.rand.nextInt(17) - 8);

				if (this.frog.world.isAirBlock(p) && this.frog.world.getBlockState(p.down()).getMaterial().blocksMovement()
						&& this.layable(p) != null) {
					this.spot = p;
					return true;
				}
			}

			return false;
		}

		public void startExecuting() {
			this.time = 0;
			this.frog.getNavigator().tryMoveToXYZ(this.spot.getX() + 0.5D, this.spot.getY(), this.spot.getZ() + 0.5D, 1.0D);
		}

		public boolean continueExecuting() {
			return this.frog.pregnant && this.spot != null && this.time < 300;
		}

		public void updateTask() {
			++this.time;

			if (!this.frog.isInWater() && this.frog.onGround) {
				BlockPos at = this.layable(new BlockPos(this.frog));

				if (at != null) {
					this.frog.world.setBlockState(at, AeroMangroveBlocks.FROGSPAWN.getDefaultState(), 3);
					this.frog.world.playSound(null, this.frog.posX, this.frog.posY, this.frog.posZ, AeroSounds.FROG_LAY_SPAWN,
							SoundCategory.BLOCKS, 1.0F, 1.0F);
					this.frog.pregnant = false;
					this.spot = null;
					return;
				}
			}

			if (this.frog.getNavigator().noPath()) {
				this.frog.getNavigator().tryMoveToXYZ(this.spot.getX() + 0.5D, this.spot.getY(), this.spot.getZ() + 0.5D, 1.0D);
			}
		}
	}

	/**
	 * 1.20's SmoothSwimmingMoveControl(85, 10, 0.02, 0.1, true): swims toward
	 * its target (pitching up and down) in water, and walks at a tenth of its
	 * speed on land.
	 */
	static class MoveHelper extends EntityMoveHelper {
		private final EntityFrog frog;

		MoveHelper(EntityFrog frog) {
			super(frog);
			this.frog = frog;
		}

		public void onUpdateMoveHelper() {
			if (this.frog.isInWater()) {
				this.frog.motionY += 0.005D;
			}

			if (this.action != EntityMoveHelper.Action.MOVE_TO || this.frog.getNavigator().noPath() && !this.frog.isInWater()
					&& this.frog.getDistanceSq(this.posX, this.posY, this.posZ) < 0.01D) {
				this.frog.setAIMoveSpeed(0.0F);
				this.frog.func_191989_p(0.0F);
				this.frog.setMoveForward(0.0F);

				if (this.action == EntityMoveHelper.Action.MOVE_TO) {
					this.action = EntityMoveHelper.Action.WAIT;
				}

				return;
			}

			double d0 = this.posX - this.frog.posX;
			double d1 = this.posY - this.frog.posY;
			double d2 = this.posZ - this.frog.posZ;
			double d3 = d0 * d0 + d1 * d1 + d2 * d2;

			if (d3 < 2.500000277905201E-7D) {
				this.frog.func_191989_p(0.0F);
				return;
			}

			float f = (float) (MathHelper.atan2(d2, d0) * (180D / Math.PI)) - 90.0F;
			this.frog.rotationYaw = this.limitAngle(this.frog.rotationYaw, f, 10.0F);
			this.frog.renderYawOffset = this.frog.rotationYaw;
			this.frog.rotationYawHead = this.frog.rotationYaw;
			float f1 = (float) (this.speed * this.frog.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());

			if (this.frog.isInWater()) {
				this.frog.setAIMoveSpeed(f1 * 0.02F);
				double d4 = Math.sqrt(d0 * d0 + d2 * d2);

				if (Math.abs(d1) > 1.0E-5D || Math.abs(d4) > 1.0E-5D) {
					float f3 = -((float) (MathHelper.atan2(d1, d4) * (180D / Math.PI)));
					f3 = MathHelper.clamp(MathHelper.wrapDegrees(f3), -85.0F, 85.0F);
					this.frog.rotationPitch = this.limitAngle(this.frog.rotationPitch, f3, 5.0F);
				}

				float f6 = MathHelper.cos(this.frog.rotationPitch * 0.017453292F);
				float f4 = MathHelper.sin(this.frog.rotationPitch * 0.017453292F);
				this.frog.func_191989_p(f6 * f1);
				this.frog.setMoveForward(-f4 * f1);
			} else {
				this.frog.rotationPitch = 0.0F;
				float f5 = Math.abs(MathHelper.wrapDegrees(this.frog.rotationYaw - f));
				float turning = 1.0F - MathHelper.clamp((f5 - 10.0F) / 50.0F, 0.0F, 1.0F);
				this.frog.setAIMoveSpeed(f1 * 0.1F * turning);
				this.action = EntityMoveHelper.Action.WAIT;
			}
		}
	}
}
