package net.minecraft.entity.monster;

import java.util.List;

import javax.annotation.Nullable;

import com.google.common.base.Predicate;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.IRangedAttackMob;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.PotionTypes;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemCrossbow;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the piglin. Lives in the Nether and guards
 * bastions. It attacks players who wear no gold armor (or who open a chest or
 * break gold near it), with a golden sword or a crossbow.
 * Give it a gold ingot, or drop one near it, and it admires the gold for 6
 * seconds and then throws back something from 1.20's bartering list. Taken
 * out of the Nether it turns into a zombie pigman after 15 seconds.
 */
public class EntityPiglin extends EntityMob implements IRangedAttackMob {
	private static final DataParameter<Boolean> ADMIRING = EntityDataManager.<Boolean>createKey(12,
			DataSerializers.BOOLEAN);
	private static final DataParameter<Boolean> AIMING = EntityDataManager.<Boolean>createKey(13,
			DataSerializers.BOOLEAN);

	public static final int ADMIRE_TICKS = 120, CONVERSION_TICKS = 300;

	private final EntityPiglin.AICrossbow crossbowAttack = new EntityPiglin.AICrossbow(this);
	private final EntityAIAttackMelee meleeAttack = new EntityAIAttackMelee(this, 1.0D, false);
	private int admireTicks;
	private int timeOutsideNether;
	public boolean immuneToZombification;

	public EntityPiglin(World worldIn) {
		super(worldIn);
		this.setSize(0.6F, 1.95F);
		this.setCanPickUpLoot(true);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityPiglin.AIAdmire(this));
		this.tasks.addTask(2, new EntityPiglin.AIFetchGold(this));
		this.tasks.addTask(5, new EntityAIWanderAvoidWater(this, 0.6D));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(7, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, new Class[0]));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, 10, true,
				false, new Predicate<EntityPlayer>() {
					public boolean apply(@Nullable EntityPlayer p) {
						return p != null && !wearsGold(p);
					}
				}));
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(ADMIRING, Boolean.valueOf(false));
		this.dataManager.register(AIMING, Boolean.valueOf(false));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.35D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
	}

	// ---------------------------------------------------------------- gold

	/** 1.20's PiglinAi.isWearingGold: any piece of golden armor keeps piglins calm. */
	public static boolean wearsGold(EntityLivingBase e) {
		for (ItemStack stack : e.getArmorInventoryList()) {
			if (stack.getItem() instanceof ItemArmor
					&& ((ItemArmor) stack.getItem()).getArmorMaterial() == ItemArmor.ArmorMaterial.GOLD) {
				return true;
			}
		}

		return false;
	}

	/**
	 * 1.20's PiglinAi.angerNearbyPiglins: a player who opens a chest or breaks
	 * gold near piglins that can see them is attacked, gold armor or not.
	 */
	public static void angerNearby(EntityPlayer player) {
		if (player.world.isRemote || player.capabilities.isCreativeMode || player.isSpectator()) {
			return;
		}

		for (EntityPiglin p : player.world.getEntitiesWithinAABB(EntityPiglin.class,
				player.getEntityBoundingBox().expandXyz(16.0D))) {
			if (p.canEntityBeSeen(player)) {
				p.stopAdmiring(true);
				p.setRevengeTarget(player);
				p.setAttackTarget(player);
			}
		}
	}

	/** A gold ingot from a player (or picked up): the piglin looks at it, then barters. */
	public boolean isAdmiring() {
		return ((Boolean) this.dataManager.get(ADMIRING)).booleanValue();
	}

	private void startAdmiring(ItemStack gold) {
		this.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, gold);
		this.setDropChance(EntityEquipmentSlot.OFFHAND, 2.0F);
		this.admireTicks = ADMIRE_TICKS;
		this.dataManager.set(ADMIRING, Boolean.valueOf(true));
		this.getNavigator().clearPathEntity();
		this.playSound(AeroSounds.PIGLIN_ADMIRING_ITEM, 1.0F, this.getSoundPitch());
	}

	/** Stops admiring: barters for the gold, or (interrupted) drops it. */
	void stopAdmiring(boolean interrupted) {
		if (!this.isAdmiring()) {
			return;
		}

		ItemStack held = this.getHeldItemOffhand();
		this.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, ItemStack.field_190927_a);
		this.dataManager.set(ADMIRING, Boolean.valueOf(false));
		this.admireTicks = 0;

		if (held.func_190926_b()) {
			return;
		}

		if (interrupted || held.getItem() != Items.GOLD_INGOT) {
			this.entityDropItem(held, 0.5F);
			return;
		}

		ItemStack loot = barter(this.rand);
		EntityPlayer to = this.world.getClosestPlayerToEntity(this, 8.0D);
		EntityItem item = new EntityItem(this.world, this.posX, this.posY + 1.0D, this.posZ, loot);
		double dx, dz;

		if (to != null) {
			dx = to.posX - this.posX;
			dz = to.posZ - this.posZ;
		} else {
			float a = this.rand.nextFloat() * (float) Math.PI * 2.0F;
			dx = (double) MathHelper.sin(a);
			dz = (double) MathHelper.cos(a);
		}

		double d = Math.max(0.01D, Math.sqrt(dx * dx + dz * dz));
		item.motionX = dx / d * 0.3D;
		item.motionY = 0.25D;
		item.motionZ = dz / d * 0.3D;
		item.setDefaultPickupDelay();
		this.world.spawnEntityInWorld(item);
	}

	private static net.minecraft.enchantment.Enchantment soulSpeed() {
		return net.minecraft.enchantment.Enchantment.getEnchantmentByLocation("soul_speed");
	}

	/** 1.20's gameplay/piglin_bartering loot. */
	public static ItemStack barter(net.lax1dude.eaglercraft.EaglercraftRandom r) {
		int w = r.nextInt(459);

		if ((w -= 5) < 0) {
			ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
			net.minecraft.item.ItemEnchantedBook.addEnchantment(book,
					new net.minecraft.enchantment.EnchantmentData(soulSpeed(), 1 + r.nextInt(3)));
			return book;
		}

		if ((w -= 8) < 0) {
			ItemStack boots = new ItemStack(Items.IRON_BOOTS);
			boots.addEnchantment(soulSpeed(), 1 + r.nextInt(3));
			return boots;
		}

		if ((w -= 8) < 0) {
			return PotionUtils.addPotionToItemStack(new ItemStack(Items.SPLASH_POTION), PotionTypes.FIRE_RESISTANCE);
		}

		if ((w -= 8) < 0) {
			return PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), PotionTypes.FIRE_RESISTANCE);
		}

		if ((w -= 10) < 0) {
			return PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), PotionTypes.WATER);
		}

		if ((w -= 10) < 0) {
			return new ItemStack(Items.IRON_NUGGET, 10 + r.nextInt(27));
		}

		if ((w -= 10) < 0) {
			return new ItemStack(Items.ENDER_PEARL, 2 + r.nextInt(3));
		}

		if ((w -= 20) < 0) {
			return new ItemStack(Items.STRING, 3 + r.nextInt(7));
		}

		if ((w -= 20) < 0) {
			return new ItemStack(Items.QUARTZ, 5 + r.nextInt(8));
		}

		if ((w -= 40) < 0) {
			return new ItemStack(Blocks.OBSIDIAN);
		}

		if ((w -= 40) < 0) {
			return new ItemStack(net.minecraft.block.AeroBlocks.CRYING_OBSIDIAN, 1 + r.nextInt(3));
		}

		if ((w -= 40) < 0) {
			return new ItemStack(Items.FIRE_CHARGE);
		}

		if ((w -= 40) < 0) {
			return new ItemStack(Items.LEATHER, 2 + r.nextInt(3));
		}

		if ((w -= 40) < 0) {
			return new ItemStack(Blocks.SOUL_SAND, 2 + r.nextInt(7));
		}

		if ((w -= 40) < 0) {
			return new ItemStack(Items.NETHERBRICK, 2 + r.nextInt(7));
		}

		if ((w -= 40) < 0) {
			return new ItemStack(Items.SPECTRAL_ARROW, 6 + r.nextInt(7));
		}

		if ((w -= 40) < 0) {
			return new ItemStack(Blocks.GRAVEL, 8 + r.nextInt(9));
		}

		return new ItemStack(net.minecraft.block.AeroBlocks.BLACKSTONE, 8 + r.nextInt(9));
	}

	/** Takes a gold ingot from the ground (1.20: piglins want gold). */
	protected void updateEquipmentIfNeeded(EntityItem itemEntity) {
		ItemStack stack = itemEntity.getEntityItem();

		if (stack.getItem() == Items.GOLD_INGOT && !this.isAdmiring() && !this.isChild()
				&& this.getAttackTarget() == null) {
			this.onItemPickup(itemEntity, 1);

			// Aero Client (Minecraft 1.20): Oh Shiny (thrown_item_picked_up_by_entity), the thrower not in gold
			EntityPlayer thrower = itemEntity.getThrower() == null ? null : this.world.getPlayerEntityByName(itemEntity.getThrower());

			if (thrower != null && !wearsGold(thrower)) {
				net.minecraft.advancements.critereon.AeroEventTrigger.fire(thrower, "nether/distract_piglin:distract_piglin");
			}

			ItemStack one = stack.splitStack(1);

			if (stack.func_190926_b()) {
				itemEntity.setDead();
			}

			this.startAdmiring(one);
		}
	}

	protected boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack held = player.getHeldItem(hand);

		if (held.getItem() == Items.GOLD_INGOT && !this.isAdmiring() && this.getAttackTarget() == null) {
			if (!this.world.isRemote) {
				// Aero Client (Minecraft 1.20): Oh Shiny (player_interacted_with_entity), not wearing gold
				if (!this.isChild() && !wearsGold(player)) {
					net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "nether/distract_piglin:distract_piglin_directly");
				}

				ItemStack one = held.copy();
				one.func_190920_e(1);

				if (!player.capabilities.isCreativeMode) {
					held.func_190918_g(1);
				}

				this.startAdmiring(one);
			}

			return true;
		}

		return super.processInteract(player, hand);
	}

	// ---------------------------------------------------------------- fighting

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		livingdata = super.onInitialSpawn(difficulty, livingdata);
		this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND,
				new ItemStack(this.rand.nextFloat() < 0.5F ? AeroItems.CROSSBOW : Items.GOLDEN_SWORD));
		EntityEquipmentSlot[] slots = { EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS,
				EntityEquipmentSlot.FEET };
		net.minecraft.item.Item[] gold = { Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS,
				Items.GOLDEN_BOOTS };

		for (int i = 0; i < 4; ++i) {
			if (this.rand.nextFloat() < 0.1F) {
				this.setItemStackToSlot(slots[i], new ItemStack(gold[i]));
			}
		}

		this.setCombatTask();
		return livingdata;
	}

	public void setCombatTask() {
		if (this.world != null && !this.world.isRemote) {
			this.tasks.removeTask(this.meleeAttack);
			this.tasks.removeTask(this.crossbowAttack);

			if (this.getHeldItemMainhand().getItem() instanceof ItemCrossbow) {
				this.tasks.addTask(3, this.crossbowAttack);
			} else {
				this.tasks.addTask(3, this.meleeAttack);
			}
		}
	}

	public void setItemStackToSlot(EntityEquipmentSlot slotIn, ItemStack stack) {
		super.setItemStackToSlot(slotIn, stack);

		if (!this.world.isRemote && slotIn == EntityEquipmentSlot.MAINHAND) {
			this.setCombatTask();
		}
	}

	/**
	 * 1.20's CrossbowAttackMob.performCrossbowAttack(this, 1.6F): shoots the
	 * loaded crossbow at the target.
	 */
	public void attackEntityWithRangedAttack(EntityLivingBase target, float distanceFactor) {
		ItemStack crossbow = this.getHeldItemMainhand();

		if (crossbow.getItem() instanceof ItemCrossbow) {
			ItemCrossbow.shootAll(this.world, this, EnumHand.MAIN_HAND, crossbow, 1.6F,
					(float) (14 - this.world.getDifficulty().getDifficultyId() * 4), target);
			ItemCrossbow.setCharged(crossbow, false);
		}
	}

	/**
	 * 1.20's piglin crossbow fight (PiglinAi: SetWalkTargetFromAttackTargetIfTargetOutOfReach,
	 * BackUpIfTooClose(5) and CrossbowAttack): it walks up to 8 blocks from the
	 * target, backs away when closer than 5, and loads, waits 1-2 seconds and
	 * shoots while it can see the target.
	 */
	/** 1.20: a piglin killed by a charged creeper drops its head (not the brute). */
	public void onDeath(net.minecraft.util.DamageSource cause) {
		super.onDeath(cause);

		if (!this.world.isRemote && cause.getEntity() instanceof EntityCreeper) {
			EntityCreeper creeper = (EntityCreeper) cause.getEntity();

			if (creeper.getPowered() && creeper.isAIEnabled()) {
				creeper.incrementDroppedSkulls();
				this.entityDropItem(new net.minecraft.item.ItemStack(net.minecraft.init.Items.SKULL, 1, 6), 0.0F);
			}
		}
	}

	static class AICrossbow extends net.minecraft.entity.ai.EntityAIBase {
		private final EntityPiglin piglin;
		private int state; // 0 unloaded, 1 loading, 2 loaded, 3 ready
		private int attackDelay;
		private int pathDelay;

		AICrossbow(EntityPiglin piglin) {
			this.piglin = piglin;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			EntityLivingBase t = this.piglin.getAttackTarget();
			return t != null && t.isEntityAlive() && this.piglin.getHeldItemMainhand().getItem() instanceof ItemCrossbow;
		}

		public void startExecuting() {
			this.piglin.setSwingingArms(true);
		}

		public void resetTask() {
			this.piglin.setSwingingArms(false);
			this.stopLoading();
			this.state = 0;
		}

		private void stopLoading() {
			if (this.piglin.isHandActive()) {
				this.piglin.resetActiveHand();
			}
		}

		public void updateTask() {
			EntityLivingBase target = this.piglin.getAttackTarget();

			if (target == null) {
				return;
			}

			double d = this.piglin.getDistanceSqToEntity(target);
			boolean canSee = this.piglin.getEntitySenses().canSee(target);
			this.piglin.getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);

			if (d > 64.0D || !canSee) {
				if (--this.pathDelay <= 0) {
					this.piglin.getNavigator().tryMoveToEntityLiving(target, 1.0D);
					this.pathDelay = 20 + this.piglin.getRNG().nextInt(20);
				}
			} else {
				this.pathDelay = 0;
				this.piglin.getNavigator().clearPathEntity();

				if (d < 25.0D) {
					this.piglin.getMoveHelper().strafe(-0.75F, 0.0F);
				}

				this.piglin.faceEntity(target, 30.0F, 30.0F);
			}

			// out of range or out of sight: 1.20's CrossbowAttack stops (and unloads)
			if (d > 64.0D || !canSee) {
				if (this.state != 0) {
					this.stopLoading();
					ItemCrossbow.setCharged(this.piglin.getHeldItemMainhand(), false);
					this.state = 0;
				}

				return;
			}

			ItemStack crossbow = this.piglin.getHeldItemMainhand();

			if (this.state == 0) {
				this.piglin.setActiveHand(EnumHand.MAIN_HAND);
				this.state = 1;
			} else if (this.state == 1) {
				if (!this.piglin.isHandActive()) {
					this.state = 0;
				} else if (this.piglin.getItemInUseMaxCount() >= ItemCrossbow.chargeDuration(crossbow)) {
					this.piglin.stopActiveHand();
					this.state = 2;
					this.attackDelay = 20 + this.piglin.getRNG().nextInt(20);
				}
			} else if (this.state == 2) {
				if (--this.attackDelay <= 0) {
					this.state = 3;
				}
			} else if (this.state == 3) {
				this.piglin.attackEntityWithRangedAttack(target, 1.0F);
				this.state = 0;
			}
		}
	}

	public void setSwingingArms(boolean swingingArms) {
		this.dataManager.set(AIMING, Boolean.valueOf(swingingArms));
	}

	public boolean isAiming() {
		return ((Boolean) this.dataManager.get(AIMING)).booleanValue();
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		boolean hurt = super.attackEntityFrom(source, amount);

		if (hurt && !this.world.isRemote) {
			this.stopAdmiring(true);
		}

		return hurt;
	}

	// ---------------------------------------------------------------- ticking

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (this.world.isRemote) {
			return;
		}

		if (this.isAdmiring()) {
			if (this.getAttackTarget() != null) {
				this.stopAdmiring(true);
			} else if (--this.admireTicks <= 0) {
				this.stopAdmiring(false);
			}
		}

		// 1.20: outside the Nether a piglin turns into a zombified piglin (1.12's zombie pigman)
		if (this.world.provider.getDimensionType() != net.minecraft.world.DimensionType.NETHER
				&& !this.immuneToZombification && !this.isAIDisabled()) {
			if (++this.timeOutsideNether > CONVERSION_TICKS) {
				zombify(this, AeroSounds.PIGLIN_CONVERTED_TO_ZOMBIFIED);
			}
		} else {
			this.timeOutsideNether = 0;
		}
	}

	/** Replaces a piglin or brute with a zombie pigman keeping its gear (1.20's finishConversion). */
	static void zombify(EntityMob mob, SoundEvent sound) {
		EntityPigZombie z = new EntityPigZombie(mob.world);
		z.copyLocationAndAnglesFrom(mob);

		for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) {
			ItemStack s = mob.getItemStackFromSlot(slot);

			if (slot != EntityEquipmentSlot.OFFHAND && !s.func_190926_b()) {
				z.setItemStackToSlot(slot, s.copy());
			}
		}

		if (mob.hasCustomName()) {
			z.setCustomNameTag(mob.getCustomNameTag());
		}

		if (mob.isNoDespawnRequired()) {
			z.enablePersistence();
		}

		z.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, 200, 0));
		mob.playSound(sound, 1.0F, 1.0F);
		mob.world.spawnEntityInWorld(z);
		mob.setDead();
	}

	/** Natural spawning in the Nether: like zombie pigmen, light doesn't matter (1.20: not on nether wart). */
	public boolean getCanSpawnHere() {
		return this.world.getDifficulty() != EnumDifficulty.PEACEFUL
				&& this.world.getBlockState(new BlockPos(this).down()).getBlock() != Blocks.NETHER_WART_BLOCK
				&& this.world.checkNoEntityCollision(this.getEntityBoundingBox(), this)
				&& this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty()
				&& !this.world.containsAnyLiquid(this.getEntityBoundingBox());
	}

	public boolean isNotColliding() {
		return this.getCanSpawnHere();
	}

	// ---------------------------------------------------------------- sounds

	protected SoundEvent getAmbientSound() {
		if (this.getAttackTarget() != null) {
			return AeroSounds.PIGLIN_ANGRY;
		}

		return this.isAdmiring() ? null : AeroSounds.PIGLIN_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.PIGLIN_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.PIGLIN_DEATH;
	}

	protected void playStepSound(BlockPos pos, net.minecraft.block.Block blockIn) {
		this.playSound(AeroSounds.PIGLIN_STEP, 0.15F, 1.0F);
	}

	public float getEyeHeight() {
		return 1.79F;
	}

	public double getYOffset() {
		return -0.45D;
	}

	// ---------------------------------------------------------------- saving

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setBoolean("IsImmuneToZombification", this.immuneToZombification);
		compound.setInteger("TimeInOverworld", this.timeOutsideNether);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.immuneToZombification = compound.getBoolean("IsImmuneToZombification");
		this.timeOutsideNether = compound.getInteger("TimeInOverworld");
		this.setCombatTask();
	}

	// ---------------------------------------------------------------- AI

	/** Stands still looking at the gold in its hand. */
	static class AIAdmire extends EntityAIBase {
		private final EntityPiglin piglin;

		AIAdmire(EntityPiglin piglin) {
			this.piglin = piglin;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			return this.piglin.isAdmiring();
		}

		public void updateTask() {
			this.piglin.getNavigator().clearPathEntity();
			this.piglin.rotationPitch = 30.0F;
		}
	}

	/** Walks to a gold ingot lying close by (1.20's GoToWantedItem). */
	static class AIFetchGold extends EntityAIBase {
		private final EntityPiglin piglin;
		private EntityItem target;

		AIFetchGold(EntityPiglin piglin) {
			this.piglin = piglin;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (this.piglin.isAdmiring() || this.piglin.getAttackTarget() != null || this.piglin.isChild()) {
				return false;
			}

			List<EntityItem> items = this.piglin.world.getEntitiesWithinAABB(EntityItem.class,
					this.piglin.getEntityBoundingBox().expandXyz(9.0D));

			for (EntityItem e : items) {
				if (e.getEntityItem().getItem() == Items.GOLD_INGOT && this.piglin.canEntityBeSeen(e)) {
					this.target = e;
					return true;
				}
			}

			return false;
		}

		public boolean continueExecuting() {
			return !this.target.isDead && !this.piglin.isAdmiring() && this.piglin.getAttackTarget() == null
					&& !this.piglin.getNavigator().noPath();
		}

		public void startExecuting() {
			this.piglin.getNavigator().tryMoveToEntityLiving(this.target, 1.0D);
		}
	}
}
