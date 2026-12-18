package net.minecraft.entity.passive;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Aero Client: the Minecraft 1.20 strider (1.20's Strider).
 * <ul>
 * <li>walks on top of lava as if it were ground, can't be hurt by fire, and is
 * hurt by water and rain</li>
 * <li>out of lava it gets cold: purple, shivering and slower</li>
 * <li>warped fungus tempts and breeds it; saddle it and steer it with a warped
 * fungus on a stick (which also gives it a boost, like a pig)</li>
 * <li>spawns on the Nether's lava seas, sometimes with a baby or a zombified
 * piglin riding it; drops 2-5 string</li>
 * </ul>
 */
public class EntityStrider extends EntityAnimal {
	private static final DataParameter<Boolean> SADDLED = EntityDataManager.<Boolean>createKey(13,
			DataSerializers.BOOLEAN);
	private static final DataParameter<Integer> BOOST_TIME = EntityDataManager.<Integer>createKey(14,
			DataSerializers.VARINT);
	private static final DataParameter<Boolean> SUFFOCATING = EntityDataManager.<Boolean>createKey(15,
			DataSerializers.BOOLEAN);

	private boolean boosting;
	private int boostTime;
	private int totalBoostTime;

	public EntityStrider(World worldIn) {
		super(worldIn);
		this.setSize(0.9F, 1.7F);
		this.isImmuneToFire = true;
		this.setPathPriority(PathNodeType.LAVA, 0.0F);
		this.setPathPriority(PathNodeType.DANGER_FIRE, 0.0F);
		this.setPathPriority(PathNodeType.DAMAGE_FIRE, 0.0F);
		this.setPathPriority(PathNodeType.WATER, -1.0F);
	}

	protected void initEntityAI() {
		this.tasks.addTask(1, new EntityAIPanic(this, 1.65D));
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(3, new EntityAITempt(this, 1.4D, AeroItems.WARPED_FUNGUS_ON_A_STICK, false));
		this.tasks.addTask(3, new EntityAITempt(this, 1.4D, Item.getItemFromBlock(net.minecraft.block.AeroBlocks.WARPED_FUNGUS), false));
		this.tasks.addTask(4, new EntityAIFollowParent(this, 1.1D));
		this.tasks.addTask(5, new EntityStrider.AIGoToLava(this));
		this.tasks.addTask(6, new EntityAIWander(this, 1.0D, 60));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(7, new EntityAILookIdle(this));
		this.tasks.addTask(8, new EntityAIWatchClosest(this, EntityStrider.class, 8.0F));
	}

	/**
	 * 1.20's StriderPathNavigation: lava is somewhere to stand, so wandering
	 * picks spots on the lava too.
	 */
	protected net.minecraft.pathfinding.PathNavigate getNewNavigator(World worldIn) {
		return new net.minecraft.pathfinding.PathNavigateGround(this, worldIn) {
			public boolean canEntityStandOnPos(BlockPos pos) {
				return isLava(this.worldObj, pos) || isLava(this.worldObj, pos.down()) || super.canEntityStandOnPos(pos);
			}
		};
	}

	private static boolean isLava(World w, BlockPos pos) {
		return w.getBlockState(pos).getMaterial() == net.minecraft.block.material.Material.LAVA;
	}

	/** 1.20's Strider.getWalkTargetValue: it would rather be on lava. */
	public float getBlockPathWeight(BlockPos pos) {
		return isLava(this.world, pos) || isLava(this.world, pos.down()) ? 10.0F : 0.0F;
	}

	/** 1.20's StriderGoToLavaGoal: a cold strider on land walks back to lava within 8 blocks. */
	static class AIGoToLava extends net.minecraft.entity.ai.EntityAIMoveToBlock {
		private final EntityStrider strider;

		AIGoToLava(EntityStrider strider) {
			super(strider, 1.1D, 8);
			this.strider = strider;
		}

		public boolean shouldExecute() {
			return this.strider.isSuffocating() && super.shouldExecute();
		}

		public boolean continueExecuting() {
			return this.strider.isSuffocating() && super.continueExecuting();
		}

		protected boolean shouldMoveTo(World worldIn, BlockPos pos) {
			IBlockState s = worldIn.getBlockState(pos);
			return s.getMaterial() == net.minecraft.block.material.Material.LAVA
					&& s.getValue(net.minecraft.block.BlockLiquid.LEVEL).intValue() == 0
					&& !worldIn.getBlockState(pos.up()).getMaterial().blocksMovement();
		}
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.175D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(16.0D);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(SADDLED, Boolean.valueOf(false));
		this.dataManager.register(BOOST_TIME, Integer.valueOf(0));
		this.dataManager.register(SUFFOCATING, Boolean.valueOf(false));
	}

	public boolean isSaddled() {
		return ((Boolean) this.dataManager.get(SADDLED)).booleanValue();
	}

	public void setSaddled(boolean s) {
		this.dataManager.set(SADDLED, Boolean.valueOf(s));
	}

	/** Cold: out of lava (purple, shivering, slow). */
	public boolean isSuffocating() {
		return ((Boolean) this.dataManager.get(SUFFOCATING)).booleanValue();
	}

	public void notifyDataManagerChange(DataParameter<?> key) {
		if (BOOST_TIME.equals(key) && this.world.isRemote) {
			this.boosting = true;
			this.boostTime = 0;
			this.totalBoostTime = ((Integer) this.dataManager.get(BOOST_TIME)).intValue();
		}

		super.notifyDataManagerChange(key);
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setBoolean("Saddle", this.isSaddled());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setSaddled(compound.getBoolean("Saddle"));
	}

	// ---------------------------------------------------------------- lava

	/** The top of the lava under the feet (in or just below the block the feet are in), or NaN. */
	private double lavaSurface() {
		BlockPos feet = new BlockPos(this.posX, this.posY, this.posZ);

		for (BlockPos p : new BlockPos[] { feet, feet.down() }) {
			IBlockState s = this.world.getBlockState(p);

			if (s.getMaterial() == Material.LAVA) {
				if (this.world.getBlockState(p.up()).getMaterial() == Material.LAVA) {
					return Double.NaN; // under the surface: it floats up
				}

				int level = ((Integer) s.getValue(BlockLiquid.LEVEL)).intValue();
				return (double) p.getY() + 1.0D - (double) BlockLiquid.getLiquidHeightPercent(level >= 8 ? 0 : level);
			}
		}

		return Double.NaN;
	}

	/** Deep in lava (more than the surface). */
	private boolean underLava() {
		BlockPos feet = new BlockPos(this.posX, this.posY, this.posZ);
		return this.world.getBlockState(feet).getMaterial() == Material.LAVA
				&& this.world.getBlockState(feet.up()).getMaterial() == Material.LAVA;
	}

	/** 1.20's canStandOnFluid: the lava's surface is a floor for it. */
	public void moveEntity(MoverType type, double x, double y, double z) {
		double surface = this.lavaSurface();
		boolean landed = false;

		if (y <= 0.0D && !Double.isNaN(surface) && this.posY >= surface - 0.5D && this.posY + y < surface) {
			y = surface - this.posY;
			landed = true;
		}

		super.moveEntity(type, x, y, z);

		if (landed) {
			this.onGround = true;
			this.motionY = 0.0D;
			this.fallDistance = 0.0F;
		}
	}

	/** Lava doesn't slow it down: it walks on it. */
	public boolean isInLava() {
		return false;
	}

	public void onUpdate() {
		if (!this.world.isRemote && !this.isAIDisabled()) {
			BlockPos feet = new BlockPos(this.posX, this.posY, this.posZ);
			boolean warm = this.world.getBlockState(feet).getMaterial() == Material.LAVA
					|| this.world.getBlockState(feet.down()).getMaterial() == Material.LAVA
					|| this.world.isMaterialInBB(this.getEntityBoundingBox().expand(0.0D, -0.4D, 0.0D), Material.LAVA);
			Entity vehicle = this.getRidingEntity();

			if (vehicle instanceof EntityStrider && ((EntityStrider) vehicle).isSuffocating()) {
				warm = false;
			}

			if (warm == this.isSuffocating()) {
				this.dataManager.set(SUFFOCATING, Boolean.valueOf(!warm));
			}
		}

		super.onUpdate();

		if (this.underLava()) {
			// float up to the surface
			this.motionX *= 0.5D;
			this.motionY = this.motionY * 0.5D + 0.05D;
			this.motionZ *= 0.5D;
		}

		if (!this.world.isRemote) {
			if (this.isTempted() && this.rand.nextInt(140) == 0) {
				this.playSound(AeroSounds.STRIDER_HAPPY, 1.0F, this.getSoundPitch());
			}

			// water and rain hurt it
			if (this.isWet()) {
				this.attackEntityFrom(DamageSource.drown, 1.0F);
			}
		}
	}

	private boolean isTempted() {
		EntityPlayer p = this.world.getClosestPlayerToEntity(this, 10.0D);

		if (p == null) {
			return false;
		}

		for (ItemStack s : new ItemStack[] { p.getHeldItemMainhand(), p.getHeldItemOffhand() }) {
			if (this.isBreedingItem(s) || s.getItem() == AeroItems.WARPED_FUNGUS_ON_A_STICK) {
				return true;
			}
		}

		return false;
	}

	public float getAIMoveSpeed() {
		return super.getAIMoveSpeed() * (this.isSuffocating() ? 0.66F : 1.0F);
	}

	public boolean getCanSpawnHere() {
		return true;
	}

	/** 1.20's checkStriderSpawnRules: on lava with air above its surface. */
	public static boolean canSpawnAt(World world, BlockPos pos) {
		BlockPos p = pos;

		do {
			p = p.up();
		} while (world.getBlockState(p).getMaterial() == Material.LAVA && p.getY() < 127);

		return world.isAirBlock(p);
	}

	// ---------------------------------------------------------------- riding

	@Nullable
	public Entity getControllingPassenger() {
		return this.getPassengers().isEmpty() ? null : (Entity) this.getPassengers().get(0);
	}

	public boolean canBeSteered() {
		Entity entity = this.getControllingPassenger();

		if (!(entity instanceof EntityPlayer)) {
			return false;
		}

		EntityPlayer p = (EntityPlayer) entity;
		return p.getHeldItemMainhand().getItem() == AeroItems.WARPED_FUNGUS_ON_A_STICK
				|| p.getHeldItemOffhand().getItem() == AeroItems.WARPED_FUNGUS_ON_A_STICK;
	}

	/** 1.20's getPassengersRidingOffset: lower while it shivers. */
	public double getMountedYOffset() {
		float sit = Math.min(0.25F, this.limbSwingAmount);
		float bob = this.limbSwing;
		return (double) this.height - 0.19D + (double) (0.12F * MathHelper.cos(bob * 1.5F) * 2.0F * sit);
	}

	public void func_191986_a(float strafe, float vertical, float forward) {
		Entity entity = this.getControllingPassenger();

		if (this.isBeingRidden() && this.canBeSteered()) {
			this.rotationYaw = entity.rotationYaw;
			this.prevRotationYaw = this.rotationYaw;
			this.rotationPitch = entity.rotationPitch * 0.5F;
			this.setRotation(this.rotationYaw, this.rotationPitch);
			this.renderYawOffset = this.rotationYaw;
			this.rotationYawHead = this.rotationYaw;
			this.stepHeight = 1.0F;
			this.jumpMovementFactor = this.getAIMoveSpeed() * 0.1F;

			if (this.boosting && this.boostTime++ > this.totalBoostTime) {
				this.boosting = false;
			}

			if (this.canPassengerSteer()) {
				float f = (float) this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue()
						* (this.isSuffocating() ? 0.35F : 0.55F);

				if (this.boosting) {
					f += f * 1.15F * MathHelper.sin((float) this.boostTime / (float) this.totalBoostTime * (float) Math.PI);
				}

				this.setAIMoveSpeed(f);
				super.func_191986_a(0.0F, 0.0F, 1.0F);
			} else {
				this.motionX = 0.0D;
				this.motionY = 0.0D;
				this.motionZ = 0.0D;
			}

			this.prevLimbSwingAmount = this.limbSwingAmount;
			double dx = this.posX - this.prevPosX;
			double dz = this.posZ - this.prevPosZ;
			float f1 = Math.min(1.0F, MathHelper.sqrt(dx * dx + dz * dz) * 4.0F);
			this.limbSwingAmount += (f1 - this.limbSwingAmount) * 0.4F;
			this.limbSwing += this.limbSwingAmount;
		} else {
			this.stepHeight = 0.6F;
			this.jumpMovementFactor = 0.02F;
			super.func_191986_a(strafe, vertical, forward);
		}
	}

	public boolean boost() {
		if (this.boosting) {
			return false;
		}

		this.boosting = true;
		this.boostTime = 0;
		this.totalBoostTime = this.getRNG().nextInt(841) + 140;
		this.getDataManager().set(BOOST_TIME, Integer.valueOf(this.totalBoostTime));
		return true;
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);
		boolean food = this.isBreedingItem(stack);

		if (!food && this.isSaddled() && !this.isBeingRidden() && !player.isSneaking()) {
			if (!this.world.isRemote) {
				player.startRiding(this);
			}

			return true;
		}

		if (!food && stack.getItem() == Items.SADDLE && !this.isSaddled() && !this.isChild()) {
			if (!this.world.isRemote) {
				this.setSaddled(true);
				this.world.playSound((EntityPlayer) null, this.posX, this.posY, this.posZ, AeroSounds.STRIDER_SADDLE,
						net.minecraft.util.SoundCategory.NEUTRAL, 0.5F, 1.0F);

				if (!player.capabilities.isCreativeMode) {
					stack.func_190918_g(1);
				}
			}

			return true;
		}

		boolean done = super.processInteract(player, hand);

		if (done && food && !this.isSilent()) {
			this.playSound(AeroSounds.STRIDER_EAT, 1.0F, 1.0F + (this.rand.nextFloat() - this.rand.nextFloat()) * 0.2F);
		}

		return done;
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == Item.getItemFromBlock(net.minecraft.block.AeroBlocks.WARPED_FUNGUS);
	}

	public EntityStrider createChild(EntityAgeable ageable) {
		return new EntityStrider(this.world);
	}

	public void onDeath(DamageSource cause) {
		super.onDeath(cause);

		if (!this.world.isRemote && this.isSaddled()) {
			this.dropItem(Items.SADDLE, 1);
		}
	}

	/** 2-5 string (more with Looting). */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		int n = 2 + this.rand.nextInt(4) + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0);
		this.dropItem(Items.STRING, n);
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return null;
	}

	// ---------------------------------------------------------------- spawning with riders

	/** 1.20: 1 in 30 carry a zombified piglin with a warped fungus on a stick, else 1 in 10 a baby strider. */
	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		livingdata = super.onInitialSpawn(difficulty, livingdata);

		if (this.isChild() || this.world.isRemote) {
			return livingdata;
		}

		if (this.rand.nextInt(30) == 0) {
			EntityPigZombie rider = new EntityPigZombie(this.world);
			rider.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, 0.0F);
			rider.onInitialSpawn(difficulty, null);
			rider.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(AeroItems.WARPED_FUNGUS_ON_A_STICK));
			this.setSaddled(true);
			this.world.spawnEntityInWorld(rider);
			rider.startRiding(this, true);
		} else if (this.rand.nextInt(10) == 0) {
			EntityStrider baby = new EntityStrider(this.world);
			baby.setGrowingAge(-24000);
			baby.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, 0.0F);
			this.world.spawnEntityInWorld(baby);
			baby.startRiding(this, true);
		}

		return livingdata;
	}

	// ---------------------------------------------------------------- sounds

	protected SoundEvent getAmbientSound() {
		return this.isTempted() ? null : AeroSounds.STRIDER_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.STRIDER_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.STRIDER_DEATH;
	}

	protected void playStepSound(BlockPos pos, Block blockIn) {
		boolean lava = this.world.getBlockState(pos).getMaterial() == Material.LAVA
				|| this.world.getBlockState(pos.down()).getMaterial() == Material.LAVA;
		this.playSound(lava ? AeroSounds.STRIDER_STEP_LAVA : AeroSounds.STRIDER_STEP, 1.0F, 1.0F);
	}

	public boolean canBeLeashedTo(EntityPlayer player) {
		return true;
	}

	public int getMaxSpawnedInChunk() {
		return 2;
	}

	/** Riders (a baby strider, a piglin) sit on its top. */
	public void updatePassenger(Entity passenger) {
		super.updatePassenger(passenger);

		if (passenger instanceof EntityLiving) {
			((EntityLiving) passenger).renderYawOffset = this.renderYawOffset;
		}
	}
}
