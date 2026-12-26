package net.minecraft.entity.passive;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSweetBerryBush;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILeapAtTarget;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIMoveToBlock;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITarget;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * Aero Client (Minecraft 1.20): the fox (red, or white in snowy places). Foxes
 * sleep in the shade in the daytime, hunt chickens, rabbits, fish and baby
 * turtles by crouching and pouncing (sometimes nose-first into snow), carry
 * one item in their mouth (and eat it if it's food), steal sweet berries from
 * bushes and run from players, wolves and polar bears. Foxes bred by a player
 * trust that player: they don't run from them and fight whoever hurts them.
 */
public class EntityFox extends EntityAnimal {
	private static final DataParameter<Integer> TYPE = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);
	private static final DataParameter<Byte> FLAGS = EntityDataManager.<Byte>createKey(14, DataSerializers.BYTE);
	public static final int TYPE_RED = 0, TYPE_SNOW = 1;
	private static final int SITTING = 1, CROUCHING = 4, INTERESTED = 8, POUNCING = 16, SLEEPING = 32,
			FACEPLANTED = 64, DEFENDING = 128;

	private final List<EaglercraftUUID> trusted = new ArrayList<EaglercraftUUID>();
	private float interestedAngle, interestedAngleO, crouchAmount, crouchAmountO;
	private int ticksSinceEaten;
	private EntityAINearestAttackableTarget<EntityAnimal> landTargetGoal;
	private EntityAINearestAttackableTarget<EntityTurtle> turtleEggTargetGoal;
	private EntityAINearestAttackableTarget<EntityLiving> fishTargetGoal;
	private boolean targetGoalsSet;

	public EntityFox(World worldIn) {
		super(worldIn);
		this.setSize(0.6F, 0.7F);
		this.lookHelper = new FoxLookHelper();
		this.moveHelper = new FoxMoveHelper();
		this.setCanPickUpLoot(true);
	}

	protected void initEntityAI() {
		this.landTargetGoal = new EntityAINearestAttackableTarget<EntityAnimal>(this, EntityAnimal.class, 10, false,
				false, e -> e instanceof EntityChicken || e instanceof EntityRabbit);
		this.turtleEggTargetGoal = new EntityAINearestAttackableTarget<EntityTurtle>(this, EntityTurtle.class, 10, false,
				false, t -> t != null && t.isChild() && !t.isInWater());
		this.fishTargetGoal = new EntityAINearestAttackableTarget<EntityLiving>(this, EntityLiving.class, 20, false,
				false, f -> f instanceof EntityCod || f instanceof EntitySalmon || f instanceof EntityTropicalFish);
		this.tasks.addTask(0, new EntityAISwimming(this) {
			public void startExecuting() {
				super.startExecuting();
				EntityFox.this.clearStates();
			}

			public boolean shouldExecute() {
				return EntityFox.this.isInWater() && EntityFox.this.getEyeHeight() > 0.25D || EntityFox.this.isInLava();
			}
		});
		this.tasks.addTask(1, new FaceplantGoal());
		this.tasks.addTask(2, new EntityAIPanic(this, 2.2D) {
			public boolean shouldExecute() {
				return !EntityFox.this.isDefending() && super.shouldExecute();
			}
		});
		this.tasks.addTask(3, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(4, new EntityAIAvoidEntity<EntityPlayer>(this, EntityPlayer.class,
				p -> p != null && !p.isSneaking() && !p.isSpectator() && !p.isCreative()
						&& !this.trusts(p.getUniqueID()) && !this.isDefending(), 16.0F, 1.6D, 1.4D));
		this.tasks.addTask(4, new EntityAIAvoidEntity<EntityWolf>(this, EntityWolf.class,
				w -> w != null && !w.isTamed() && !this.isDefending(), 8.0F, 1.6D, 1.4D));
		this.tasks.addTask(4, new EntityAIAvoidEntity<net.minecraft.entity.monster.EntityPolarBear>(this, net.minecraft.entity.monster.EntityPolarBear.class,
				b -> !this.isDefending(), 8.0F, 1.6D, 1.4D));
		this.tasks.addTask(5, new StalkPreyGoal());
		this.tasks.addTask(6, new PounceGoal());
		this.tasks.addTask(6, new SeekShelterGoal(1.25D));
		this.tasks.addTask(7, new EntityAIAttackMelee(this, 1.2D, true) {
			public boolean shouldExecute() {
				return !EntityFox.this.isFoxSitting() && !EntityFox.this.isFoxSleeping() && !EntityFox.this.isCrouching()
						&& !EntityFox.this.isFaceplanted() && super.shouldExecute();
			}

			public void startExecuting() {
				EntityFox.this.setIsInterested(false);
				super.startExecuting();
			}
		});
		this.tasks.addTask(7, new SleepGoal());
		this.tasks.addTask(8, new EntityAIFollowParent(this, 1.25D));
		this.tasks.addTask(10, new EatBerriesGoal(1.2D, 12));
		this.tasks.addTask(10, new EntityAILeapAtTarget(this, 0.4F));
		this.tasks.addTask(11, new EntityAIWanderAvoidWater(this, 1.0D));
		this.tasks.addTask(11, new SearchForItemsGoal());
		this.tasks.addTask(12, new EntityAIWatchClosest(this, EntityPlayer.class, 24.0F) {
			public boolean shouldExecute() {
				return super.shouldExecute() && !EntityFox.this.isFaceplanted() && !EntityFox.this.isInterested();
			}

			public boolean continueExecuting() {
				return super.continueExecuting() && !EntityFox.this.isFaceplanted() && !EntityFox.this.isInterested();
			}
		});
		this.tasks.addTask(13, new PerchAndSearchGoal());
		this.targetTasks.addTask(3, new DefendTrustedTargetGoal());
	}

	/** Red foxes go for chickens and rabbits first, snow foxes for fish. */
	private void setTargetGoals() {
		if (this.targetGoalsSet || this.world == null || this.world.isRemote) {
			return;
		}

		this.targetGoalsSet = true;

		if (this.getFoxType() == TYPE_RED) {
			this.targetTasks.addTask(4, this.landTargetGoal);
			this.targetTasks.addTask(4, this.turtleEggTargetGoal);
			this.targetTasks.addTask(6, this.fishTargetGoal);
		} else {
			this.targetTasks.addTask(4, this.fishTargetGoal);
			this.targetTasks.addTask(6, this.landTargetGoal);
			this.targetTasks.addTask(6, this.turtleEggTargetGoal);
		}
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0D);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(TYPE, Integer.valueOf(TYPE_RED));
		this.dataManager.register(FLAGS, Byte.valueOf((byte) 0));
	}

	// ---------------------------------------------------------------- state

	public int getFoxType() {
		return this.dataManager.get(TYPE).intValue();
	}

	public void setFoxType(int type) {
		this.dataManager.set(TYPE, Integer.valueOf(type == TYPE_SNOW ? TYPE_SNOW : TYPE_RED));
	}

	private boolean getFoxFlag(int f) {
		return (this.dataManager.get(FLAGS).byteValue() & f) != 0;
	}

	private void setFoxFlag(int f, boolean on) {
		int b = this.dataManager.get(FLAGS).byteValue();
		this.dataManager.set(FLAGS, Byte.valueOf((byte) (on ? b | f : b & ~f)));
	}

	public boolean isFoxSitting() {
		return this.getFoxFlag(SITTING);
	}

	public void setFoxSitting(boolean b) {
		this.setFoxFlag(SITTING, b);
	}

	public boolean isCrouching() {
		return this.getFoxFlag(CROUCHING);
	}

	public void setIsCrouching(boolean b) {
		this.setFoxFlag(CROUCHING, b);
	}

	public boolean isInterested() {
		return this.getFoxFlag(INTERESTED);
	}

	public void setIsInterested(boolean b) {
		this.setFoxFlag(INTERESTED, b);
	}

	public boolean isPouncing() {
		return this.getFoxFlag(POUNCING);
	}

	public void setIsPouncing(boolean b) {
		this.setFoxFlag(POUNCING, b);
	}

	public boolean isFoxSleeping() {
		return this.getFoxFlag(SLEEPING);
	}

	public void setFoxSleeping(boolean b) {
		this.setFoxFlag(SLEEPING, b);
	}

	public boolean isFaceplanted() {
		return this.getFoxFlag(FACEPLANTED);
	}

	public void setFaceplanted(boolean b) {
		this.setFoxFlag(FACEPLANTED, b);
	}

	public boolean isDefending() {
		return this.getFoxFlag(DEFENDING);
	}

	public void setDefending(boolean b) {
		this.setFoxFlag(DEFENDING, b);
	}

	public boolean isFullyCrouched() {
		return this.crouchAmount == 3.0F;
	}

	void clearStates() {
		this.setIsInterested(false);
		this.setIsCrouching(false);
		this.setFoxSitting(false);
		this.setFoxSleeping(false);
		this.setDefending(false);
		this.setFaceplanted(false);
	}

	boolean canMove() {
		return !this.isFoxSleeping() && !this.isFoxSitting() && !this.isFaceplanted();
	}

	public boolean trusts(EaglercraftUUID id) {
		return this.trusted.contains(id);
	}

	public void addTrusted(EaglercraftUUID id) {
		if (id != null && !this.trusted.contains(id)) {
			this.trusted.add(id);
		}
	}

	public float getHeadRollAngle(float pt) {
		return (this.interestedAngleO + (this.interestedAngle - this.interestedAngleO) * pt) * 0.11F * (float) Math.PI;
	}

	public float getCrouchAmount(float pt) {
		return this.crouchAmountO + (this.crouchAmount - this.crouchAmountO) * pt;
	}

	public float getEyeHeight() {
		return this.isChild() ? this.height * 0.85F : 0.4F;
	}

	// ---------------------------------------------------------------- ticking

	public void onUpdate() {
		super.onUpdate();

		this.interestedAngleO = this.interestedAngle;
		this.interestedAngle += ((this.isInterested() ? 1.0F : 0.0F) - this.interestedAngle) * 0.4F;
		this.crouchAmountO = this.crouchAmount;

		if (this.isCrouching()) {
			this.crouchAmount = Math.min(3.0F, this.crouchAmount + 0.2F);
		} else {
			this.crouchAmount = 0.0F;
		}

		if (!this.world.isRemote && this.isDefending() && this.getAttackTarget() == null) {
			this.setDefending(false);
		}
	}

	public void onLivingUpdate() {
		if (!this.world.isRemote && this.isEntityAlive()) {
			this.setTargetGoals();
			++this.ticksSinceEaten;
			ItemStack held = this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND);

			if (this.canEat(held)) {
				if (this.ticksSinceEaten > 600) {
					ItemStack after = held.onItemUseFinish(this.world, this);

					if (!after.func_190926_b()) {
						this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, after);
					}

					this.ticksSinceEaten = 0;
				} else if (this.ticksSinceEaten > 560 && this.rand.nextFloat() < 0.1F) {
					this.playSound(AeroSounds.FOX_EAT, 1.0F, 1.0F);
					this.world.setEntityState(this, (byte) 45);
				}
			}

			EntityLivingBase t = this.getAttackTarget();

			if (t == null || !t.isEntityAlive()) {
				this.setIsCrouching(false);
				this.setIsInterested(false);
			}
		}

		if (this.isFoxSleeping() || this.isMovementBlocked()) {
			this.isJumping = false;
			this.moveStrafing = 0.0F;
			this.moveForward = 0.0F;
		}

		super.onLivingUpdate();

		if (this.isDefending() && this.rand.nextFloat() < 0.05F) {
			this.playSound(AeroSounds.FOX_AGGRO, 1.0F, 1.0F);
		}
	}

	private boolean canEat(ItemStack s) {
		return s.getItem() instanceof ItemFood && this.getAttackTarget() == null && this.onGround && !this.isFoxSleeping();
	}

	public void handleStatusUpdate(byte id) {
		if (id == 45) {
			ItemStack held = this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND);

			if (!held.func_190926_b()) {
				for (int i = 0; i < 8; ++i) {
					Vec3d v = new Vec3d((this.rand.nextFloat() - 0.5D) * 0.1D, Math.random() * 0.1D + 0.1D, 0.0D)
							.rotatePitch(-this.rotationPitch * 0.017453292F).rotateYaw(-this.rotationYaw * 0.017453292F);
					Vec3d look = this.getLookVec();
					this.world.spawnParticle(EnumParticleTypes.ITEM_CRACK, this.posX + look.xCoord / 2.0D, this.posY,
							this.posZ + look.zCoord / 2.0D, v.xCoord, v.yCoord + 0.05D, v.zCoord,
							Item.getIdFromItem(held.getItem()), held.getMetadata());
				}
			}
		} else {
			super.handleStatusUpdate(id);
		}
	}

	/** Sleeping or sitting foxes don't turn their bodies. */
	protected boolean isMovementBlocked() {
		// (not while asleep or faceplanted: 1.12 would stop its AI too, and it could never wake up;
		// onLivingUpdate and the move helper keep it still instead, as 1.20 does)
		return super.isMovementBlocked();
	}

	// ---------------------------------------------------------------- items

	/** 1.20's canHoldItem: anything when the mouth is empty, food instead of a non-food after a while. */
	private boolean canHoldItem(ItemStack s) {
		ItemStack held = this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND);
		return held.func_190926_b()
				|| this.ticksSinceEaten > 0 && s.getItem() instanceof ItemFood && !(held.getItem() instanceof ItemFood);
	}

	private void spitOutItem(ItemStack s) {
		if (!s.func_190926_b() && !this.world.isRemote) {
			Vec3d look = this.getLookVec();
			EntityItem it = new EntityItem(this.world, this.posX + look.xCoord, this.posY + 1.0D, this.posZ + look.zCoord, s);
			it.setPickupDelay(40);
			it.setThrower(this.getName());
			this.playSound(AeroSounds.FOX_SPIT, 1.0F, 1.0F);
			this.world.spawnEntityInWorld(it);
		}
	}

	/** 1.20's Fox.pickUpItem (only the item in its mouth). */
	protected void updateEquipmentIfNeeded(EntityItem item) {
		ItemStack s = item.getEntityItem();

		if (this.canHoldItem(s)) {
			int n = s.func_190916_E();

			if (n > 1) {
				EntityItem rest = new EntityItem(this.world, this.posX, this.posY + 1.0D, this.posZ, s.splitStack(n - 1));
				this.world.spawnEntityInWorld(rest);
			}

			this.spitOutItem(this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND));
			this.onItemPickup(item, s.func_190916_E());
			this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, s.splitStack(1));
			this.setDropChance(EntityEquipmentSlot.MAINHAND, 2.0F);
			item.setDead();
			this.ticksSinceEaten = 0;
		}
	}

	/** 1.20's Fox.dropAllDeathLoot: what's in its mouth always falls out. */
	protected void dropEquipment(boolean wasRecentlyHit, int lootingModifier) {
		ItemStack held = this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND);

		if (!held.func_190926_b()) {
			this.entityDropItem(held, 0.0F);
			this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, ItemStack.field_190927_a);
		}

		super.dropEquipment(wasRecentlyHit, lootingModifier);
	}

	// ---------------------------------------------------------------- spawning and breeding

	public static class GroupData implements IEntityLivingData {
		final int type;
		int size;

		GroupData(int type) {
			this.type = type;
		}
	}

	public static int typeFor(Biome b) {
		return b != null && b.isSnowyBiome() ? TYPE_SNOW : TYPE_RED;
	}

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		int type = typeFor(this.world.getBiome(new BlockPos(this)));
		boolean baby = false;

		if (livingdata instanceof GroupData) {
			GroupData g = (GroupData) livingdata;
			type = g.type;
			baby = g.size >= 2;
			++g.size;
		} else {
			GroupData g = new GroupData(type);
			g.size = 1;
			livingdata = g;
		}

		this.setFoxType(type);

		if (baby) {
			this.setGrowingAge(-24000);
		}

		this.setTargetGoals();

		// 1.20's populateDefaultEquipmentSlots: 1 in 5 carry something
		if (this.rand.nextFloat() < 0.2F) {
			float f = this.rand.nextFloat();
			ItemStack s;

			if (f < 0.05F) {
				s = new ItemStack(Items.EMERALD);
			} else if (f < 0.2F) {
				s = new ItemStack(Items.EGG);
			} else if (f < 0.4F) {
				s = this.rand.nextBoolean() ? new ItemStack(Items.RABBIT_FOOT) : new ItemStack(Items.RABBIT_HIDE);
			} else if (f < 0.6F) {
				s = new ItemStack(Items.WHEAT);
			} else if (f < 0.8F) {
				s = new ItemStack(Items.LEATHER);
			} else {
				s = new ItemStack(Items.FEATHER);
			}

			this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, s);
		}

		super.onInitialSpawn(difficulty, null);
		return livingdata;
	}

	/** 1.20: on grass, snow, podzol or coarse dirt, in some light. */
	public boolean getCanSpawnHere() {
		BlockPos below = new BlockPos(MathHelper.floor(this.posX), MathHelper.floor(this.getEntityBoundingBox().minY) - 1,
				MathHelper.floor(this.posZ));
		IBlockState s = this.world.getBlockState(below);
		Block b = s.getBlock();
		boolean ground = b == Blocks.GRASS || b == Blocks.SNOW || b == Blocks.SNOW_LAYER || b == Blocks.DIRT;
		return ground && this.world.getLight(new BlockPos(this)) > 8
				&& this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty();
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == AeroItems.SWEET_BERRIES || stack.getItem() == AeroItems.GLOW_BERRIES;
	}

	public EntityFox createChild(EntityAgeable ageable) {
		EntityFox baby = new EntityFox(this.world);
		baby.setFoxType(this.rand.nextBoolean() || !(ageable instanceof EntityFox) ? this.getFoxType()
				: ((EntityFox) ageable).getFoxType());
		EntityPlayerMP p1 = this.func_191993_do();
		EntityPlayerMP p2 = ageable instanceof EntityAnimal ? ((EntityAnimal) ageable).func_191993_do() : null;

		if (p1 != null) {
			baby.addTrusted(p1.getUniqueID());
		}

		if (p2 != null && p2 != p1) {
			baby.addTrusted(p2.getUniqueID());
		}

		return baby;
	}

	// ---------------------------------------------------------------- saving

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		NBTTagList l = new NBTTagList();

		for (EaglercraftUUID u : this.trusted) {
			NBTTagCompound t = new NBTTagCompound();
			t.setLong("M", u.getMostSignificantBits());
			t.setLong("L", u.getLeastSignificantBits());
			l.appendTag(t);
		}

		compound.setTag("Trusted", l);
		compound.setBoolean("Sleeping", this.isFoxSleeping());
		compound.setString("Type", this.getFoxType() == TYPE_SNOW ? "snow" : "red");
		compound.setBoolean("Sitting", this.isFoxSitting());
		compound.setBoolean("Crouching", this.isCrouching());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		NBTTagList l = compound.getTagList("Trusted", 10);

		for (int i = 0; i < l.tagCount(); ++i) {
			NBTTagCompound t = l.getCompoundTagAt(i);
			this.addTrusted(new EaglercraftUUID(t.getLong("M"), t.getLong("L")));
		}

		this.setFoxSleeping(compound.getBoolean("Sleeping"));
		this.setFoxType("snow".equals(compound.getString("Type")) ? TYPE_SNOW : TYPE_RED);
		this.setFoxSitting(compound.getBoolean("Sitting"));
		this.setIsCrouching(compound.getBoolean("Crouching"));
		this.setTargetGoals();
	}

	// ---------------------------------------------------------------- sounds

	@Nullable
	protected SoundEvent getAmbientSound() {
		if (this.isFoxSleeping()) {
			return AeroSounds.FOX_SLEEP;
		}

		if (!this.world.isDaytime() && this.rand.nextFloat() < 0.1F) {
			List<EntityPlayer> l = this.world.getEntitiesWithinAABB(EntityPlayer.class,
					this.getEntityBoundingBox().expand(16.0D, 16.0D, 16.0D), p -> p != null && !p.isSpectator());

			if (l.isEmpty()) {
				return AeroSounds.FOX_SCREECH;
			}
		}

		return AeroSounds.FOX_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.FOX_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.FOX_DEATH;
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return null;
	}

	public boolean attackEntityAsMob(Entity entityIn) {
		boolean hit = entityIn.attackEntityFrom(DamageSource.causeMobDamage(this),
				(float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());

		if (hit) {
			this.applyEnchantments(this, entityIn);
			this.playSound(AeroSounds.FOX_BITE, 1.0F, 1.0F);
		}

		return hit;
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		boolean r = super.attackEntityFrom(source, amount);

		if (r && !this.world.isRemote) {
			this.setFoxSleeping(false);
			this.setFoxSitting(false);
		}

		return r;
	}

	// ---------------------------------------------------------------- look and move

	/** 1.20's FoxLookControl: no looking around asleep, and a pouncing fox keeps its pitch. */
	class FoxLookHelper extends EntityLookHelper {
		FoxLookHelper() {
			super(EntityFox.this);
		}

		public void onUpdateLook() {
			if (EntityFox.this.isFoxSleeping()) {
				return;
			}

			float pitch = EntityFox.this.rotationPitch;
			super.onUpdateLook();

			if (EntityFox.this.isPouncing() || EntityFox.this.isFaceplanted()) {
				EntityFox.this.rotationPitch = pitch;
			}
		}
	}

	/** 1.20's FoxMoveControl: no moving while sleeping, sitting or stuck in snow. */
	class FoxMoveHelper extends EntityMoveHelper {
		FoxMoveHelper() {
			super(EntityFox.this);
		}

		public void onUpdateMoveHelper() {
			if (EntityFox.this.canMove()) {
				super.onUpdateMoveHelper();
			}
		}
	}

	// ---------------------------------------------------------------- goals

	/** 1.20's FoxAlertableEntitiesSelector: what keeps a fox awake. */
	boolean alertable() {
		for (EntityLivingBase e : this.world.getEntitiesWithinAABB(EntityLivingBase.class,
				this.getEntityBoundingBox().expand(12.0D, 6.0D, 12.0D))) {
			if (e == this || e instanceof EntityFox || !e.isEntityAlive() || this.getDistanceSqToEntity(e) > 144.0D) {
				continue;
			}

			if (e instanceof EntityChicken || e instanceof EntityRabbit || e instanceof IMob) {
				return true;
			}

			if (e instanceof EntityTameable) {
				if (!((EntityTameable) e).isTamed()) {
					return true;
				}

				continue;
			}

			if (e instanceof EntityPlayer) {
				EntityPlayer p = (EntityPlayer) e;

				if (p.isSpectator() || p.isCreative() || this.trusts(p.getUniqueID())) {
					continue;
				}

				if (!p.isPlayerSleeping() && !p.isSneaking()) {
					return true;
				}

				continue;
			}

			if (!this.trusts(e.getUniqueID()) && !e.isSneaking()) {
				return true;
			}
		}

		return false;
	}

	boolean hasShelter() {
		BlockPos p = new BlockPos(this.posX, this.getEntityBoundingBox().maxY, this.posZ);
		return !this.world.canSeeSky(p) && this.getBlockPathWeight(p) >= 0.0F;
	}

	/** 1.20's SleepGoal: in the daytime, under cover and with nothing about, it curls up. */
	class SleepGoal extends EntityAIBase {
		private int countdown = EntityFox.this.rand.nextInt(140);

		SleepGoal() {
			this.setMutexBits(7);
		}

		public boolean shouldExecute() {
			if (EntityFox.this.moveStrafing == 0.0F && EntityFox.this.moveForward == 0.0F
					&& EntityFox.this.getNavigator().noPath()) {
				return this.canSleep() || EntityFox.this.isFoxSleeping();
			}

			return false;
		}

		public boolean continueExecuting() {
			return this.canSleep();
		}

		private boolean canSleep() {
			if (this.countdown > 0) {
				--this.countdown;
				return false;
			}

			return EntityFox.this.world.isDaytime() && EntityFox.this.hasShelter() && !EntityFox.this.alertable()
					&& !EntityFox.this.aeroInPowderSnow();
		}

		public void resetTask() {
			this.countdown = EntityFox.this.rand.nextInt(140);
			EntityFox.this.clearStates();
		}

		public void startExecuting() {
			EntityFox.this.setFoxSitting(false);
			EntityFox.this.setIsCrouching(false);
			EntityFox.this.setIsInterested(false);
			EntityFox.this.setJumping(false);
			EntityFox.this.setFoxSleeping(true);
			EntityFox.this.getNavigator().clearPathEntity();
			EntityFox.this.getMoveHelper().setMoveTo(EntityFox.this.posX, EntityFox.this.posY, EntityFox.this.posZ, 0.0D);
		}
	}

	boolean aeroInPowderSnow() {
		return this.world.getBlockState(new BlockPos(this)).getBlock() instanceof net.minecraft.block.BlockPowderSnow;
	}

	/** 1.20's SeekShelterGoal: out of the sun in the daytime (and out of a thunderstorm). */
	class SeekShelterGoal extends net.minecraft.entity.ai.EntityAIFleeSun {
		private int interval = 100;

		SeekShelterGoal(double speed) {
			super(EntityFox.this, speed);
		}

		public boolean shouldExecute() {
			if (EntityFox.this.isFoxSleeping() || EntityFox.this.getAttackTarget() != null) {
				return false;
			}

			BlockPos p = new BlockPos(EntityFox.this);

			if (EntityFox.this.world.isThundering() && EntityFox.this.world.canSeeSky(p)) {
				return this.findShelter();
			}

			if (this.interval > 0) {
				--this.interval;
				return false;
			}

			this.interval = 100;
			return EntityFox.this.world.isDaytime() && EntityFox.this.world.canSeeSky(p)
					&& !net.minecraft.world.AeroRaids.isVillage(EntityFox.this.world, p) && this.findShelter();
		}

		private boolean findShelter() {
			return super.aeroFindShelter();
		}

		public void startExecuting() {
			EntityFox.this.clearStates();
			super.startExecuting();
		}
	}

	/** 1.20's StalkPreyGoal: creep up on a chicken or rabbit, crouch when 6 blocks away. */
	class StalkPreyGoal extends EntityAIBase {
		StalkPreyGoal() {
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			if (EntityFox.this.isFoxSleeping()) {
				return false;
			}

			EntityLivingBase t = EntityFox.this.getAttackTarget();
			return t != null && t.isEntityAlive() && (t instanceof EntityChicken || t instanceof EntityRabbit)
					&& EntityFox.this.getDistanceSqToEntity(t) > 36.0D && !EntityFox.this.isCrouching()
					&& !EntityFox.this.isInterested() && !EntityFox.this.isJumping;
		}

		public void startExecuting() {
			EntityFox.this.setFoxSitting(false);
			EntityFox.this.setFaceplanted(false);
		}

		public void resetTask() {
			EntityLivingBase t = EntityFox.this.getAttackTarget();

			if (t != null && isPathClear(EntityFox.this, t)) {
				EntityFox.this.setIsInterested(true);
				EntityFox.this.setIsCrouching(true);
				EntityFox.this.getNavigator().clearPathEntity();
				EntityFox.this.getLookHelper().setLookPositionWithEntity(t, 30.0F, 30.0F);
			} else {
				EntityFox.this.setIsInterested(false);
				EntityFox.this.setIsCrouching(false);
			}
		}

		public void updateTask() {
			EntityLivingBase t = EntityFox.this.getAttackTarget();

			if (t != null) {
				EntityFox.this.getLookHelper().setLookPositionWithEntity(t, 30.0F, 30.0F);

				if (EntityFox.this.getDistanceSqToEntity(t) <= 36.0D) {
					EntityFox.this.setIsInterested(true);
					EntityFox.this.setIsCrouching(true);
					EntityFox.this.getNavigator().clearPathEntity();
				} else {
					EntityFox.this.getNavigator().tryMoveToEntityLiving(t, 1.5D);
				}
			}
		}
	}

	/** 1.20's isPathClear: nothing solid in the jump between the fox and its prey. */
	static boolean isPathClear(EntityFox fox, EntityLivingBase t) {
		double dz = t.posZ - fox.posZ, dx = t.posX - fox.posX;
		double slope = dx == 0.0D ? 0.0D : dz / dx;

		for (int j = 0; j < 6; ++j) {
			double oz = slope == 0.0D ? 0.0D : dz * (j / 6.0F);
			double ox = slope == 0.0D ? dx * (j / 6.0F) : oz / slope;

			for (int k = 1; k < 4; ++k) {
				IBlockState s = fox.world.getBlockState(new BlockPos(fox.posX + ox, fox.posY + k, fox.posZ + oz));

				if (!s.getBlock().isReplaceable(fox.world, new BlockPos(fox.posX + ox, fox.posY + k, fox.posZ + oz))) {
					return false;
				}
			}
		}

		return true;
	}

	/** 1.20's FoxPounceGoal: from a full crouch, leap at the prey (and maybe dive into snow). */
	class PounceGoal extends EntityAIBase {
		PounceGoal() {
			this.setMutexBits(5);
		}

		public boolean isInterruptible() {
			return false;
		}

		public boolean shouldExecute() {
			if (!EntityFox.this.isFullyCrouched()) {
				return false;
			}

			EntityLivingBase t = EntityFox.this.getAttackTarget();

			if (t != null && t.isEntityAlive()) {
				// (1.20: only while the prey isn't turning)
				boolean clear = isPathClear(EntityFox.this, t);

				if (!clear) {
					EntityFox.this.getNavigator().tryMoveToEntityLiving(t, 1.0D);
					EntityFox.this.setIsCrouching(false);
					EntityFox.this.setIsInterested(false);
				}

				return clear;
			}

			return false;
		}

		public boolean continueExecuting() {
			EntityLivingBase t = EntityFox.this.getAttackTarget();

			if (t != null && t.isEntityAlive()) {
				double vy = EntityFox.this.motionY;
				return (!(vy * vy < 0.05D) || !(Math.abs(EntityFox.this.rotationPitch) < 15.0F) || !EntityFox.this.onGround)
						&& !EntityFox.this.isFaceplanted();
			}

			return false;
		}

		public void startExecuting() {
			EntityFox.this.setJumping(true);
			EntityFox.this.setIsPouncing(true);
			EntityFox.this.setIsInterested(false);
			EntityLivingBase t = EntityFox.this.getAttackTarget();

			if (t != null) {
				EntityFox.this.getLookHelper().setLookPositionWithEntity(t, 60.0F, 30.0F);
				Vec3d v = new Vec3d(t.posX - EntityFox.this.posX, t.posY - EntityFox.this.posY, t.posZ - EntityFox.this.posZ)
						.normalize();
				EntityFox.this.motionX += v.xCoord * 0.8D;
				EntityFox.this.motionY += 0.9D;
				EntityFox.this.motionZ += v.zCoord * 0.8D;
			}

			EntityFox.this.getNavigator().clearPathEntity();
		}

		public void resetTask() {
			EntityFox.this.setIsCrouching(false);
			EntityFox.this.crouchAmount = 0.0F;
			EntityFox.this.crouchAmountO = 0.0F;
			EntityFox.this.setIsInterested(false);
			EntityFox.this.setIsPouncing(false);
		}

		public void updateTask() {
			EntityLivingBase t = EntityFox.this.getAttackTarget();

			if (t != null) {
				EntityFox.this.getLookHelper().setLookPositionWithEntity(t, 60.0F, 30.0F);
			}

			if (!EntityFox.this.isFaceplanted()) {
				double vy = EntityFox.this.motionY;

				if (vy * vy < 0.03D && EntityFox.this.rotationPitch != 0.0F) {
					EntityFox.this.rotationPitch += (0.0F - EntityFox.this.rotationPitch) * 0.2F;
				} else {
					double h = Math.sqrt(EntityFox.this.motionX * EntityFox.this.motionX
							+ EntityFox.this.motionZ * EntityFox.this.motionZ);
					double len = Math.sqrt(h * h + vy * vy);

					if (len > 1.0E-4D) {
						EntityFox.this.rotationPitch = (float) (Math.signum(-vy) * Math.acos(h / len) * 57.29577951308232D);
					}
				}
			}

			if (t != null && EntityFox.this.getDistanceToEntity(t) <= 2.0F) {
				EntityFox.this.attackEntityAsMob(t);
			} else if (EntityFox.this.rotationPitch > 0.0F && EntityFox.this.onGround && (float) EntityFox.this.motionY != 0.0F
					&& EntityFox.this.world.getBlockState(new BlockPos(EntityFox.this)).getBlock() == Blocks.SNOW_LAYER) {
				EntityFox.this.rotationPitch = 60.0F;
				EntityFox.this.setAttackTarget(null);
				EntityFox.this.setFaceplanted(true);
			}
		}
	}

	/** 1.20's FaceplantGoal: stuck head-first in snow for 2 seconds. */
	class FaceplantGoal extends EntityAIBase {
		int countdown;

		FaceplantGoal() {
			this.setMutexBits(7);
		}

		public boolean shouldExecute() {
			return EntityFox.this.isFaceplanted();
		}

		public boolean continueExecuting() {
			return this.shouldExecute() && this.countdown > 0;
		}

		public void startExecuting() {
			this.countdown = 40;
		}

		public void resetTask() {
			EntityFox.this.setFaceplanted(false);
		}

		public void updateTask() {
			--this.countdown;
		}
	}

	/** 1.20's FoxEatBerriesGoal: go to a ripe sweet berry bush and take its berries. */
	class EatBerriesGoal extends EntityAIMoveToBlock {
		private int ticksWaited;

		EatBerriesGoal(double speed, int range) {
			super(EntityFox.this, speed, range);
		}

		public boolean shouldExecute() {
			if (EntityFox.this.isFoxSleeping()) {
				return false;
			}

			boolean found = super.shouldExecute();

			// (1.12 counts this delay once per 3 ticks, 1.20 once per 2 ticks from half of it: a new
			// search every 10-20 seconds, as in 1.20, not every 30-60)
			if (this.runDelay >= 200) {
				this.runDelay /= 3;
			}

			return found;
		}

		public void startExecuting() {
			this.ticksWaited = 0;
			EntityFox.this.setFoxSitting(false);
			super.startExecuting();
		}

		protected boolean shouldMoveTo(World w, BlockPos pos) {
			IBlockState s = w.getBlockState(pos);
			return s.getBlock() instanceof BlockSweetBerryBush && s.getValue(BlockSweetBerryBush.AGE).intValue() >= 2;
		}

		/** (EntityAIMoveToBlock aims at the block's top: a bush is walked into) */
		public void updateTask() {
			BlockPos d = this.destinationBlock;

			if (EntityFox.this.getDistanceSqToCenter(d) > 2.25D) {
				if (EntityFox.this.getNavigator().noPath()) {
					EntityFox.this.getNavigator().tryMoveToXYZ(d.getX() + 0.5D, d.getY(), d.getZ() + 0.5D, 1.2D);
				}

				this.ticksWaited = 0;
			} else {
				EntityFox.this.getLookHelper().setLookPosition(d.getX() + 0.5D, d.getY() + 0.5D, d.getZ() + 0.5D, 10.0F,
						EntityFox.this.getVerticalFaceSpeed());

				if (++this.ticksWaited >= 40) {
					this.pick(d);
				}
			}
		}

		public boolean continueExecuting() {
			return this.ticksWaited < 41 && this.shouldMoveTo(EntityFox.this.world, this.destinationBlock)
					&& super.continueExecuting();
		}

		private void pick(BlockPos pos) {
			World w = EntityFox.this.world;
			IBlockState s = w.getBlockState(pos);

			if (!(s.getBlock() instanceof BlockSweetBerryBush)) {
				return;
			}

			int age = s.getValue(BlockSweetBerryBush.AGE).intValue();

			if (age < 2) {
				return;
			}

			int n = 1 + w.rand.nextInt(2) + (age == 3 ? 1 : 0);

			if (EntityFox.this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND).func_190926_b()) {
				EntityFox.this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(AeroItems.SWEET_BERRIES));
				--n;
			}

			if (n > 0) {
				Block.spawnAsEntity(w, pos, new ItemStack(AeroItems.SWEET_BERRIES, n));
			}

			EntityFox.this.playSound(AeroSounds.SWEET_BERRY_BUSH_PICK, 1.0F, 1.0F);
			w.setBlockState(pos, s.withProperty(BlockSweetBerryBush.AGE, Integer.valueOf(1)), 2);
		}
	}

	/** 1.20's FoxSearchForItemsGoal: with an empty mouth, go for items lying within 8 blocks. */
	class SearchForItemsGoal extends EntityAIBase {
		SearchForItemsGoal() {
			this.setMutexBits(1);
		}

		private List<EntityItem> items() {
			return EntityFox.this.world.getEntitiesWithinAABB(EntityItem.class,
					EntityFox.this.getEntityBoundingBox().expandXyz(8.0D), i -> i != null && !i.cannotPickup() && i.isEntityAlive());
		}

		public boolean shouldExecute() {
			if (!EntityFox.this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND).func_190926_b()) {
				return false;
			}

			if (EntityFox.this.getAttackTarget() != null || EntityFox.this.getAITarget() != null || !EntityFox.this.canMove()
					|| EntityFox.this.rand.nextInt(5) != 0) {
				return false;
			}

			return !this.items().isEmpty();
		}

		public void startExecuting() {
			List<EntityItem> l = this.items();

			if (!l.isEmpty()) {
				EntityFox.this.getNavigator().tryMoveToEntityLiving(l.get(0), 1.2D);
			}
		}

		public void updateTask() {
			List<EntityItem> l = this.items();

			if (EntityFox.this.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND).func_190926_b() && !l.isEmpty()) {
				EntityFox.this.getNavigator().tryMoveToEntityLiving(l.get(0), 1.2D);
			}
		}
	}

	/** 1.20's PerchAndSearchGoal: now and then it sits and looks around. */
	class PerchAndSearchGoal extends EntityAIBase {
		private double relX, relZ;
		private int lookTime, looksRemaining;

		PerchAndSearchGoal() {
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			return EntityFox.this.getAITarget() == null && EntityFox.this.rand.nextFloat() < 0.02F
					&& !EntityFox.this.isFoxSleeping() && EntityFox.this.getAttackTarget() == null
					&& EntityFox.this.getNavigator().noPath() && !EntityFox.this.alertable() && !EntityFox.this.isPouncing()
					&& !EntityFox.this.isCrouching();
		}

		public boolean continueExecuting() {
			return this.looksRemaining > 0;
		}

		public void startExecuting() {
			this.resetLook();
			this.looksRemaining = 2 + EntityFox.this.rand.nextInt(3);
			EntityFox.this.setFoxSitting(true);
			EntityFox.this.getNavigator().clearPathEntity();
		}

		public void resetTask() {
			EntityFox.this.setFoxSitting(false);
		}

		public void updateTask() {
			if (--this.lookTime <= 0) {
				--this.looksRemaining;
				this.resetLook();
			}

			EntityFox.this.getLookHelper().setLookPosition(EntityFox.this.posX + this.relX,
					EntityFox.this.posY + EntityFox.this.getEyeHeight(), EntityFox.this.posZ + this.relZ,
					EntityFox.this.getHorizontalFaceSpeed(), EntityFox.this.getVerticalFaceSpeed());
		}

		private void resetLook() {
			double a = (Math.PI * 2D) * EntityFox.this.rand.nextDouble();
			this.relX = Math.cos(a);
			this.relZ = Math.sin(a);
			this.lookTime = 80 + EntityFox.this.rand.nextInt(20);
		}
	}

	/** 1.20's DefendTrustedTargetGoal: attack whoever hurt (or was hurt by) a player it trusts. */
	class DefendTrustedTargetGoal extends EntityAITarget {
		private EntityLivingBase trustedLastHurt, trustedLastHurtBy;
		private int timestamp;

		DefendTrustedTargetGoal() {
			super(EntityFox.this, false, false);
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (EntityFox.this.rand.nextInt(10) != 0) {
				return false;
			}

			for (EaglercraftUUID u : EntityFox.this.trusted) {
				Entity e = EntityFox.this.world instanceof net.minecraft.world.WorldServer
						? ((net.minecraft.world.WorldServer) EntityFox.this.world).getEntityFromUuid(u)
						: null;

				if (e instanceof EntityLivingBase) {
					EntityLivingBase le = (EntityLivingBase) e;
					this.trustedLastHurt = le;
					this.trustedLastHurtBy = le.getAITarget();
					int ts = le.getRevengeTimer();
					return ts != this.timestamp && this.isSuitableTarget(this.trustedLastHurtBy, false);
				}
			}

			return false;
		}

		public void startExecuting() {
			EntityFox.this.setAttackTarget(this.trustedLastHurtBy);
			this.target = this.trustedLastHurtBy;

			if (this.trustedLastHurt != null) {
				this.timestamp = this.trustedLastHurt.getRevengeTimer();
			}

			EntityFox.this.playSound(AeroSounds.FOX_AGGRO, 1.0F, 1.0F);
			EntityFox.this.setDefending(true);
			EntityFox.this.setFoxSleeping(false);
			super.startExecuting();
		}
	}
}
