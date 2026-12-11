package net.minecraft.entity.passive;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the camel (1.20's Camel). A tall desert
 * animal that two players can ride once it has a saddle (no taming). Holding
 * jump charges a dash forward (55 ticks to recover). Now and then it sits
 * down to rest; a rider pushing forward, or getting hurt, makes it stand up.
 * Eats and breeds with cactus. A camel waits next to the well of desert
 * villages.
 */
public class EntityCamel extends AbstractHorse {
	/** 1.20's LAST_POSE_CHANGE_TICK, split in two: sitting or not, and the world tick it changed. */
	private static final DataParameter<Boolean> SITTING = EntityDataManager.<Boolean>createKey(15,
			DataSerializers.BOOLEAN);
	private static final DataParameter<Integer> POSE_CHANGE = EntityDataManager.<Integer>createKey(16, DataSerializers.VARINT);
	private static final DataParameter<Boolean> DASH = EntityDataManager.<Boolean>createKey(17,
			DataSerializers.BOOLEAN);

	public static final int SIT_DOWN_TICKS = 40;
	public static final int STAND_UP_TICKS = 52;
	public static final int DASH_COOLDOWN = 55;
	public static final float STANDING_HEIGHT = 2.375F, SITTING_DROP = 1.43F;

	public int dashCooldown;

	public EntityCamel(World worldIn) {
		super(worldIn);
		this.resize(1.7F, STANDING_HEIGHT);
		this.stepHeight = 1.5F;
		this.setHorseTamed(true);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 2.0D));
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D, EntityCamel.class));
		this.tasks.addTask(3, new EntityAITempt(this, 2.5D, Item.getItemFromBlock(Blocks.CACTUS), false));
		this.tasks.addTask(4, new EntityAIFollowParent(this, 2.5D));
		this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.5D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(SITTING, Boolean.valueOf(false));
		this.dataManager.register(POSE_CHANGE, Integer.valueOf(-1000000));
		this.dataManager.register(DASH, Boolean.valueOf(false));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(32.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.09D);
		this.getEntityAttribute(JUMP_STRENGTH).setBaseValue(0.42D);
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		livingdata = super.onInitialSpawn(difficulty, livingdata);
		this.setGrowingAge(0); // 1.20: camels spawn grown up
		this.setPose(false, this.now() - STAND_UP_TICKS - 1); // 1.20's resetLastPoseChangeTickToFullStand
		return livingdata;
	}

	// ---------------------------------------------------------------- poses

	/** The world's total time (it keeps counting even when the daylight cycle is off, and clients have it). */
	private int now() {
		return (int) this.world.getTotalWorldTime();
	}

	public boolean isCamelSitting() {
		return ((Boolean) this.dataManager.get(SITTING)).booleanValue();
	}

	/** Ticks since the last sit-down or stand-up. */
	public int getPoseTime() {
		return this.now() - ((Integer) this.dataManager.get(POSE_CHANGE)).intValue();
	}

	public boolean isInPoseTransition() {
		int t = this.getPoseTime();
		return t >= 0 && t < (this.isCamelSitting() ? SIT_DOWN_TICKS : STAND_UP_TICKS);
	}

	/** 0 = standing, 1 = sitting, in between while sitting down or standing up. */
	public float getSitAmount(float partialTicks) {
		float t = Math.max(0.0F, (float) this.getPoseTime() + partialTicks);
		return this.isCamelSitting() ? MathHelper.clamp(t / (float) SIT_DOWN_TICKS, 0.0F, 1.0F)
				: 1.0F - MathHelper.clamp(t / (float) STAND_UP_TICKS, 0.0F, 1.0F);
	}

	private void setPose(boolean sitting, int tick) {
		this.dataManager.set(SITTING, Boolean.valueOf(sitting));
		this.dataManager.set(POSE_CHANGE, Integer.valueOf(tick));
	}

	public void sitDown() {
		if (!this.isCamelSitting()) {
			this.playSound(AeroSounds.CAMEL_SIT, 1.0F, 1.0F);
			this.setPose(true, this.now());
			this.getNavigator().clearPathEntity();
		}
	}

	public void standUp() {
		if (this.isCamelSitting()) {
			this.playSound(AeroSounds.CAMEL_STAND, 1.0F, 1.0F);
			this.setPose(false, this.now());
		}
	}

	/** Stands up at once (when hurt), with no stand-up animation. */
	public void standUpInstantly() {
		this.setPose(false, this.now() - STAND_UP_TICKS - 1);
	}

	/** Sits down at once, already resting (the test harness and loading a saved camel). */
	public void sitDownInstantly() {
		this.setPose(true, this.now() - SIT_DOWN_TICKS - 1);
	}

	/** Can't walk while sitting or getting up or down. */
	public boolean refuseToMove() {
		return this.isCamelSitting() || this.isInPoseTransition();
	}

	protected boolean isMovementBlocked() {
		return this.refuseToMove() || super.isMovementBlocked();
	}

	public boolean isDashing() {
		return ((Boolean) this.dataManager.get(DASH)).booleanValue();
	}

	// ---------------------------------------------------------------- ticking

	public void onUpdate() {
		super.onUpdate();

		if (this.dashCooldown > 0) {
			--this.dashCooldown;

			if (this.dashCooldown == 0 && this.world.isRemote && this.getControllingPassenger() instanceof EntityPlayer
					&& ((EntityPlayer) this.getControllingPassenger()).isUser()) {
				this.playSound(AeroSounds.CAMEL_DASH_READY, 1.0F, 1.0F);
			}
		}

		if (!this.world.isRemote && this.isDashing() && this.onGround && this.dashCooldown < DASH_COOLDOWN - 5) {
			this.dataManager.set(DASH, Boolean.valueOf(false));
		}

		// 1.20: sitting lowers the camel by 1.43 blocks
		float scale = this.isChild() ? 0.45F : 1.0F;
		float height = (this.isCamelSitting() && !this.isInPoseTransition() ? STANDING_HEIGHT - SITTING_DROP
				: STANDING_HEIGHT) * scale;

		if (Math.abs(this.height - height) > 0.01F) {
			this.resize(1.7F * scale, height);
		}
	}

	/**
	 * EntityAgeable.setSize only remembers a size after the first call (AbstractHorse
	 * made that call), so apply it too.
	 */
	private void resize(float width, float height) {
		this.setSize(width, height);
		this.setScale(1.0F);
	}

	public void setScaleForAge(boolean child) {
		this.resize(1.7F * (child ? 0.45F : 1.0F), STANDING_HEIGHT * (child ? 0.45F : 1.0F));
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (this.world.isRemote) {
			return;
		}

		Entity rider = this.getControllingPassenger();

		if (rider instanceof EntityLivingBase) {
			// 1.20's tickRidden: a rider pushing forward gets a sitting camel up
			if (((EntityLivingBase) rider).field_191988_bg > 0.0F && this.isCamelSitting()
					&& !this.isInPoseTransition()) {
				this.standUp();
			}
		} else if (!this.isBeingRidden() && !this.isAIDisabled() && this.onGround && !this.isInWater() && !this.getLeashed()
				&& this.getPoseTime() >= 400 && this.rand.nextInt(600) == 0 && this.getAITarget() == null) {
			// 1.20's RandomSitting: rest a while, then get up again
			if (this.isCamelSitting()) {
				this.standUp();
			} else {
				this.sitDown();
			}
		}
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		if (this.isCamelSitting() && !this.world.isRemote && !this.isEntityInvulnerable(source)) {
			this.standUpInstantly();
		}

		return super.attackEntityFrom(source, amount);
	}

	public boolean func_190684_dE() {
		return false; // camels don't graze
	}

	// ---------------------------------------------------------------- riding

	public boolean canBeSteered() {
		return true;
	}

	protected boolean canFitPassenger(Entity passenger) {
		return this.getPassengers().size() < 2 && !this.isChild();
	}

	@Nullable
	public Entity getControllingPassenger() {
		Entity first = this.getPassengers().isEmpty() ? null : (Entity) this.getPassengers().get(0);
		return this.isHorseSaddled() && first instanceof EntityPlayer ? first : null;
	}

	/** 1.20's getPassengersRidingOffset with the sitting drop (getBodyAnchorAnimationYOffset). */
	public double getMountedYOffset() {
		float scale = this.isChild() ? 0.45F : 1.0F;
		double d = (double) (STANDING_HEIGHT * scale - (this.isChild() ? 0.35F : 0.6F));
		return d - (double) (SITTING_DROP * scale * this.getSitAmount(1.0F));
	}

	/** 1.20's positionRider: the driver sits on the front hump, a second rider behind. */
	public void updatePassenger(Entity passenger) {
		int i = this.getPassengers().indexOf(passenger);

		if (i < 0) {
			return;
		}

		float z = 0.5F;

		if (this.getPassengers().size() > 1) {
			if (i != 0) {
				z = -0.7F;
			}

			if (passenger instanceof EntityAnimal) {
				z += 0.2F;
			}
		}

		Vec3d v = (new Vec3d(0.0D, 0.0D, (double) z)).rotateYaw(-this.renderYawOffset * 0.017453292F);
		passenger.setPosition(this.posX + v.xCoord, this.posY + this.getMountedYOffset() + passenger.getYOffset(),
				this.posZ + v.zCoord);

		if (passenger instanceof EntityLivingBase && i == 0) {
			this.renderYawOffset = ((EntityLivingBase) passenger).renderYawOffset;
		}
	}

	public void func_191986_a(float strafe, float vertical, float forward) {
		boolean still = this.refuseToMove();
		float yaw = this.rotationYaw, body = this.renderYawOffset;

		if (still && this.onGround) {
			this.motionX = 0.0D;
			this.motionZ = 0.0D;
			strafe = 0.0F;
			forward = 0.0F;
		}

		if (this.jumpPower > 0.0F && this.onGround && this.isBeingRidden() && this.canPassengerSteer()) {
			this.executeDash(this.jumpPower);
			this.jumpPower = 0.0F;
		}

		super.func_191986_a(strafe, vertical, forward);

		if (still && this.isBeingRidden()) {
			// 1.20's getRiddenRotation: a sitting camel doesn't turn with its rider
			this.rotationYaw = this.prevRotationYaw = yaw;
			this.renderYawOffset = body;

			if (this.onGround) {
				this.motionX = 0.0D;
				this.motionZ = 0.0D;
			}
		}
	}

	/** 1.20's getRiddenSpeed: a sprinting rider makes the camel 0.1 faster (not right after a dash). */
	public void setAIMoveSpeed(float speedIn) {
		Entity rider = this.getControllingPassenger();

		if (rider != null && rider.isSprinting() && this.dashCooldown == 0) {
			speedIn += 0.1F;
		}

		super.setAIMoveSpeed(speedIn);
	}

	/** 1.20's Camel.executeRidersJump: a dash along the look direction. */
	private void executeDash(float power) {
		double jump = this.getHorseJumpStrength();
		float yaw = this.rotationYaw * 0.017453292F;
		double fx = (double) (-MathHelper.sin(yaw)), fz = (double) MathHelper.cos(yaw);
		double speed = 22.2222D * (double) power
				* this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue();
		this.motionX += fx * speed;
		this.motionZ += fz * speed;
		this.motionY += 1.4285D * (double) power * jump;
		this.dashCooldown = DASH_COOLDOWN;
		this.isAirBorne = true;
	}

	/** The client sets the jump bar's power; a camel turns it into a dash instead of a rear-up jump. */
	public void setJumpPower(int jumpPowerIn) {
		if (this.isHorseSaddled() && this.dashCooldown <= 0 && this.onGround && !this.refuseToMove()) {
			if (jumpPowerIn < 0) {
				jumpPowerIn = 0;
			}

			this.jumpPower = jumpPowerIn >= 90 ? 1.0F : 0.4F + 0.4F * (float) jumpPowerIn / 90.0F;
		}
	}

	public boolean canJump() {
		return this.isHorseSaddled() && this.dashCooldown <= 0 && !this.refuseToMove();
	}

	/** Server side: the rider let go of jump. */
	public void handleStartJump(int power) {
		if (!this.refuseToMove() && this.dashCooldown <= 0) {
			this.playSound(AeroSounds.CAMEL_DASH, 1.0F, 1.0F);
			this.dataManager.set(DASH, Boolean.valueOf(true));
			this.dashCooldown = DASH_COOLDOWN;
		}
	}

	public void handleStopJump() {
	}

	// ---------------------------------------------------------------- using it

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == Item.getItemFromBlock(Blocks.CACTUS);
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);

		if (player.isSneaking() && !this.isChild()) {
			this.openGUI(player);
			return true;
		}

		if (stack.getItem() == Items.SADDLE && !this.isHorseSaddled() && !this.isChild()) {
			if (!this.world.isRemote) {
				this.horseChest.setInventorySlotContents(0, new ItemStack(Items.SADDLE));

				if (!player.capabilities.isCreativeMode) {
					stack.func_190918_g(1);
				}
			}

			return true;
		}

		if (this.isBreedingItem(stack)) {
			return this.feed(player, stack);
		}

		if (!this.isChild() && this.getPassengers().size() < 2 && !player.isRiding()) {
			this.mountTo(player);
			return true;
		}

		return super.processInteract(player, hand);
	}

	/** 1.20's Camel.handleEating: cactus heals 2, grows a baby, or makes a grown camel ready to breed. */
	private boolean feed(EntityPlayer player, ItemStack stack) {
		boolean ate = false;

		if (this.getHealth() < this.getMaxHealth()) {
			if (!this.world.isRemote) {
				this.heal(2.0F);
			}

			ate = true;
		}

		if (this.isChild()) {
			if (!this.world.isRemote) {
				this.ageUp((int) ((float) (-this.getGrowingAge() / 20) * 0.1F), true);
			}

			ate = true;
		} else if (!this.world.isRemote && this.getGrowingAge() == 0 && !this.isInLove()) {
			this.setInLove(player);
			ate = true;
		}

		if (ate) {
			this.playSound(AeroSounds.CAMEL_EAT, 1.0F, 1.0F + (this.rand.nextFloat() - this.rand.nextFloat()) * 0.2F);

			if (!player.capabilities.isCreativeMode) {
				stack.func_190918_g(1);
			}
		}

		return ate || !this.world.isRemote;
	}

	public boolean canMateWith(EntityAnimal otherAnimal) {
		return otherAnimal != this && otherAnimal instanceof EntityCamel && this.isInLove() && otherAnimal.isInLove();
	}

	public EntityAgeable createChild(EntityAgeable ageable) {
		return new EntityCamel(this.world);
	}

	public void onInventoryChanged(net.minecraft.inventory.IInventory inv) {
		boolean saddled = this.isHorseSaddled();
		this.updateHorseSlots();

		if (this.ticksExisted > 20 && !saddled && this.isHorseSaddled()) {
			this.playSound(AeroSounds.CAMEL_SADDLE, 0.5F, 1.0F);
		}
	}

	// ---------------------------------------------------------------- sounds

	protected SoundEvent getAmbientSound() {
		return AeroSounds.CAMEL_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.CAMEL_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.CAMEL_DEATH;
	}

	protected void playStepSound(BlockPos pos, Block blockIn) {
		SoundEvent step = blockIn.getDefaultState().getMaterial() == Material.SAND ? AeroSounds.CAMEL_STEP_SAND
				: AeroSounds.CAMEL_STEP;
		this.playSound(step, 1.0F, 1.0F);
	}

	protected void func_190680_a(SoundType sound) {
	}

	public int getTalkInterval() {
		return 120;
	}

	public float getEyeHeight() {
		return this.height - 0.1F;
	}

	// ---------------------------------------------------------------- saving

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setBoolean("AeroSitting", this.isCamelSitting());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setHorseTamed(true);

		if (compound.getBoolean("AeroSitting")) {
			this.sitDownInstantly();
		}
	}
}
