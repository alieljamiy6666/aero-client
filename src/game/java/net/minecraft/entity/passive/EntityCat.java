package net.minecraft.entity.passive;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.BlockBed;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowOwner;
import net.minecraft.entity.ai.EntityAILeapAtTarget;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIMoveToBlock;
import net.minecraft.entity.ai.EntityAIOcelotAttack;
import net.minecraft.entity.ai.EntityAIOcelotSit;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISit;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITargetNonTamed;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTable;

/**
 * Aero Client (Minecraft 1.20): the cat, its own animal again (1.12's cats are
 * tamed ocelots). Eleven kinds; strays live in villages and a black cat in each
 * witch hut. Wild cats run from players but come for raw cod or salmon, and a
 * third of the fish tames one. Tamed cats follow, sit when told, wear a collar
 * (dyeable), sit on chests, lit furnaces and beds, lie on beds, sleep on their
 * sleeping owner's bed and sometimes leave a morning gift. Creepers and
 * phantoms keep away from cats; a cat hisses at a phantom.
 */
public class EntityCat extends EntityTameable {
	public static final String[] VARIANTS = { "tabby", "black", "red", "siamese", "british_shorthair", "calico", "persian",
			"ragdoll", "white", "jellie", "all_black" };
	public static final int ALL_BLACK = 10;

	private static final DataParameter<Integer> VARIANT = EntityDataManager.<Integer>createKey(15, DataSerializers.VARINT);
	private static final DataParameter<Boolean> LYING = EntityDataManager.<Boolean>createKey(16, DataSerializers.BOOLEAN);
	private static final DataParameter<Boolean> RELAX_ONE = EntityDataManager.<Boolean>createKey(17, DataSerializers.BOOLEAN);
	private static final DataParameter<Integer> COLLAR = EntityDataManager.<Integer>createKey(18, DataSerializers.VARINT);

	private EntityAIAvoidEntity<EntityPlayer> avoidPlayers;
	private EntityAITempt tempt;
	private float lieDown, lieDownO, lieDownTail, lieDownTailO, relaxOne, relaxOneO;

	public EntityCat(World worldIn) {
		super(worldIn);
		this.setSize(0.6F, 0.7F);
	}

	/** Raw cod or salmon (1.20's cat and ocelot food). */
	public static boolean isFish(ItemStack s) {
		return s.getItem() == Items.FISH && s.getMetadata() <= 1;
	}

	protected void initEntityAI() {
		this.aiSit = new EntityAISit(this);
		this.tempt = new EntityAITempt(this, 0.6D, Items.FISH, true) {
			protected boolean isTempting(ItemStack stack) {
				return isFish(stack);
			}

			public boolean shouldExecute() {
				return !EntityCat.this.isTamed() && super.shouldExecute();
			}
		};
		this.tasks.addTask(1, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 1.5D));
		this.tasks.addTask(2, this.aiSit);
		this.tasks.addTask(3, new RelaxOnOwnerGoal());
		this.tasks.addTask(4, this.tempt);
		this.tasks.addTask(5, new LieOnBedGoal());
		this.tasks.addTask(6, new EntityAIFollowOwner(this, 1.0D, 10.0F, 5.0F));
		this.tasks.addTask(7, new EntityAIOcelotSit(this, 0.8D));
		this.tasks.addTask(8, new EntityAILeapAtTarget(this, 0.3F));
		this.tasks.addTask(9, new EntityAIOcelotAttack(this));
		this.tasks.addTask(10, new EntityAIMate(this, 0.8D));
		this.tasks.addTask(11, new EntityAIWanderAvoidWater(this, 0.8D, 1.0000001E-5F));
		this.tasks.addTask(12, new EntityAIWatchClosest(this, EntityPlayer.class, 10.0F));
		this.targetTasks.addTask(1, new EntityAITargetNonTamed<EntityRabbit>(this, EntityRabbit.class, false, null));
		this.targetTasks.addTask(1, new EntityAITargetNonTamed<EntityTurtle>(this, EntityTurtle.class, false, EntityTurtle.BABY_ON_LAND));
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(VARIANT, Integer.valueOf(0));
		this.dataManager.register(LYING, Boolean.valueOf(false));
		this.dataManager.register(RELAX_ONE, Boolean.valueOf(false));
		this.dataManager.register(COLLAR, Integer.valueOf(EnumDyeColor.RED.getMetadata()));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.30000001192092896D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3.0D);
	}

	public int getVariant() {
		return MathHelper.clamp(this.dataManager.get(VARIANT).intValue(), 0, VARIANTS.length - 1);
	}

	public void setVariant(int v) {
		this.dataManager.set(VARIANT, Integer.valueOf(MathHelper.clamp(v, 0, VARIANTS.length - 1)));
	}

	public boolean isLying() {
		return this.dataManager.get(LYING).booleanValue();
	}

	public void setLying(boolean b) {
		this.dataManager.set(LYING, Boolean.valueOf(b));
	}

	public boolean isRelaxStateOne() {
		return this.dataManager.get(RELAX_ONE).booleanValue();
	}

	public void setRelaxStateOne(boolean b) {
		this.dataManager.set(RELAX_ONE, Boolean.valueOf(b));
	}

	public EnumDyeColor getCollarColor() {
		return EnumDyeColor.byMetadata(this.dataManager.get(COLLAR).intValue());
	}

	public void setCollarColor(EnumDyeColor c) {
		this.dataManager.set(COLLAR, Integer.valueOf(c.getMetadata()));
	}

	public float getLieDownAmount(float pt) {
		return this.lieDownO + (this.lieDown - this.lieDownO) * pt;
	}

	public float getLieDownAmountTail(float pt) {
		return this.lieDownTailO + (this.lieDownTail - this.lieDownTailO) * pt;
	}

	public float getRelaxStateOneAmount(float pt) {
		return this.relaxOneO + (this.relaxOne - this.relaxOneO) * pt;
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setString("variant", "minecraft:" + VARIANTS[this.getVariant()]);
		compound.setByte("CollarColor", (byte) this.getCollarColor().getMetadata());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		String v = compound.getString("variant");

		for (int i = 0; i < VARIANTS.length; ++i) {
			if (v.equals("minecraft:" + VARIANTS[i])) {
				this.setVariant(i);
			}
		}

		if (compound.hasKey("CatType", 99)) {
			this.setVariant(compound.getInteger("CatType"));
		}

		if (compound.hasKey("CollarColor", 99)) {
			this.setCollarColor(EnumDyeColor.byMetadata(compound.getInteger("CollarColor")));
		}
	}

	// ---- 1.20's ticks: purring while lying, begging when tempted, the pose's walk speed

	public void onUpdate() {
		super.onUpdate();

		if (!this.world.isRemote && this.tempt != null && this.tempt.isRunning() && !this.isTamed() && this.ticksExisted % 100 == 0) {
			this.playSound(AeroSounds.CAT_BEG_FOR_FOOD, 1.0F, 1.0F);
		}

		if ((this.isLying() || this.isRelaxStateOne()) && this.ticksExisted % 5 == 0) {
			this.playSound(SoundEvents.ENTITY_CAT_PURR, 0.6F + 0.4F * (this.rand.nextFloat() - this.rand.nextFloat()), 1.0F);
		}

		this.lieDownO = this.lieDown;
		this.lieDownTailO = this.lieDownTail;

		if (this.isLying()) {
			this.lieDown = Math.min(1.0F, this.lieDown + 0.15F);
			this.lieDownTail = Math.min(1.0F, this.lieDownTail + 0.08F);
		} else {
			this.lieDown = Math.max(0.0F, this.lieDown - 0.22F);
			this.lieDownTail = Math.max(0.0F, this.lieDownTail - 0.13F);
		}

		this.relaxOneO = this.relaxOne;
		this.relaxOne = this.isRelaxStateOne() ? Math.min(1.0F, this.relaxOne + 0.1F) : Math.max(0.0F, this.relaxOne - 0.13F);
	}

	public void updateAITasks() {
		if (this.getMoveHelper().isUpdating()) {
			double d0 = this.getMoveHelper().getSpeed();
			this.setSneaking(d0 == 0.6D);
			this.setSprinting(d0 == 1.33D);
		} else {
			this.setSneaking(false);
			this.setSprinting(false);
		}
	}

	protected boolean canDespawn() {
		return !this.isTamed() && this.ticksExisted > 2400;
	}

	public void fall(float distance, float damageMultiplier) {
	}

	// ---- sounds

	@Nullable
	protected SoundEvent getAmbientSound() {
		if (this.isTamed()) {
			if (this.isInLove()) {
				return SoundEvents.ENTITY_CAT_PURR;
			}

			return this.rand.nextInt(4) == 0 ? SoundEvents.ENTITY_CAT_PURREOW : SoundEvents.ENTITY_CAT_AMBIENT;
		}

		return AeroSounds.CAT_STRAY_AMBIENT;
	}

	public int getTalkInterval() {
		return 120;
	}

	/** A cat hisses (at a phantom). */
	public void hiss() {
		this.playSound(SoundEvents.ENTITY_CAT_HISS, this.getSoundVolume(), this.getSoundPitch());
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_CAT_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_CAT_DEATH;
	}

	protected float getSoundVolume() {
		return 0.4F;
	}

	public boolean attackEntityAsMob(Entity entityIn) {
		return entityIn.attackEntityFrom(DamageSource.causeMobDamage(this), (float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		if (this.isEntityInvulnerable(source)) {
			return false;
		}

		if (this.aiSit != null) {
			this.aiSit.setSitting(false);
		}

		return super.attackEntityFrom(source, amount);
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return new ResourceLocation("entities/cat");
	}

	// ---- taming, the collar, feeding

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);

		if (this.isTamed()) {
			if (this.isOwner(player)) {
				if (stack.getItem() == Items.DYE) {
					EnumDyeColor c = EnumDyeColor.byDyeDamage(stack.getMetadata());

					if (c != this.getCollarColor()) {
						if (!this.world.isRemote) {
							this.setCollarColor(c);

							if (!player.capabilities.isCreativeMode) {
								stack.func_190918_g(1);
							}

							this.enablePersistence();
						}

						return true;
					}
				} else if (isFish(stack) && this.getHealth() < this.getMaxHealth()) {
					if (!this.world.isRemote) {
						this.consumeItemFromStack(player, stack);
						this.heal((float) ((ItemFood) stack.getItem()).getHealAmount(stack));
						this.playSound(AeroSounds.CAT_EAT, 1.0F, 1.0F);
					}

					return true;
				} else {
					boolean bred = super.processInteract(player, hand);

					if ((!bred || this.isChild()) && !this.world.isRemote) {
						this.aiSit.setSitting(!this.isSitting());
						this.setLying(false);
					}

					return true;
				}
			}
		} else if (isFish(stack)) {
			if (!this.world.isRemote) {
				this.consumeItemFromStack(player, stack);
				this.playSound(AeroSounds.CAT_EAT, 1.0F, 1.0F);

				if (this.rand.nextInt(3) == 0) {
					this.func_193101_c(player);
					net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "tame_cat:" + this.variantName()); // (1.20's A Complete Catalogue)
					this.aiSit.setSitting(true);
					this.playTameEffect(true);
					this.world.setEntityState(this, (byte) 7);
				} else {
					this.playTameEffect(false);
					this.world.setEntityState(this, (byte) 6);
				}

				this.enablePersistence();
			}

			return true;
		}

		return super.processInteract(player, hand);
	}

	public boolean isBreedingItem(ItemStack stack) {
		return isFish(stack);
	}

	public boolean canMateWith(EntityAnimal other) {
		return other != this && this.isTamed() && other instanceof EntityCat && ((EntityCat) other).isTamed() && this.isInLove()
				&& other.isInLove();
	}

	public EntityCat createChild(EntityAgeable ageable) {
		EntityCat child = new EntityCat(this.world);

		if (ageable instanceof EntityCat) {
			child.setVariant(this.rand.nextBoolean() ? this.getVariant() : ((EntityCat) ageable).getVariant());

			if (this.isTamed()) {
				child.setOwnerId(this.getOwnerId());
				child.setTamed(true);
				child.setCollarColor(this.rand.nextBoolean() ? this.getCollarColor() : ((EntityCat) ageable).getCollarColor());
			}
		}

		return child;
	}

	protected void setupTamedAI() {
		if (this.avoidPlayers == null) {
			this.avoidPlayers = new EntityAIAvoidEntity<EntityPlayer>(this, EntityPlayer.class, 16.0F, 0.8D, 1.33D);
		}

		this.tasks.removeTask(this.avoidPlayers);

		if (!this.isTamed()) {
			this.tasks.addTask(4, this.avoidPlayers);
		}
	}

	public String getName() {
		return this.hasCustomName() ? this.getCustomNameTag() : I18n.translateToLocal("entity.Cat.name");
	}

	/** 1.20: a random kind (any but all black; all black too under a full moon). */
	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData data) {
		data = super.onInitialSpawn(difficulty, data);
		boolean fullMoon = this.world.getCurrentMoonPhaseFactor() > 0.9F;
		this.setVariant(this.rand.nextInt(fullMoon ? VARIANTS.length : VARIANTS.length - 1));
		return data;
	}

	// ---- 1.20's CatLieOnBedGoal and CatRelaxOnOwnerGoal

	/** A tamed cat now and then lies down on a bed within 8 blocks. */
	class LieOnBedGoal extends EntityAIMoveToBlock {
		LieOnBedGoal() {
			super(EntityCat.this, 1.1D, 8);
		}

		public boolean shouldExecute() {
			return EntityCat.this.isTamed() && !EntityCat.this.isSitting() && !EntityCat.this.isLying() && super.shouldExecute();
		}

		public void startExecuting() {
			super.startExecuting();
			EntityCat.this.aiSit.setSitting(false);
		}

		public void resetTask() {
			super.resetTask();
			EntityCat.this.setLying(false);
		}

		public void updateTask() {
			super.updateTask();
			EntityCat.this.setLying(this.getIsAboveDestination());
		}

		protected boolean shouldMoveTo(World world, BlockPos pos) {
			return world.isAirBlock(pos.up()) && world.getBlockState(pos).getBlock() instanceof BlockBed;
		}
	}

	/** With its owner asleep (within 10 blocks), it goes to lie on the bed, and may leave a gift in the morning. */
	class RelaxOnOwnerGoal extends EntityAIBase {
		private EntityPlayer owner;
		private BlockPos bed;
		private int onBedTicks;

		RelaxOnOwnerGoal() {
			this.setMutexBits(5);
		}

		public boolean shouldExecute() {
			EntityCat cat = EntityCat.this;

			if (!cat.isTamed() || cat.isSitting()) {
				return false;
			}

			EntityLivingBase o = cat.getOwner();

			if (!(o instanceof EntityPlayer) || !((EntityPlayer) o).isPlayerSleeping() || cat.getDistanceSqToEntity(o) > 100.0D) {
				return false;
			}

			this.owner = (EntityPlayer) o;
			this.bed = ((EntityPlayer) o).bedLocation;
			return this.bed != null && !this.spaceIsOccupied();
		}

		private boolean spaceIsOccupied() {
			for (EntityCat c : EntityCat.this.world.getEntitiesWithinAABB(EntityCat.class, new AxisAlignedBB(this.bed).expandXyz(2.0D))) {
				if (c != EntityCat.this && (c.isLying() || c.isRelaxStateOne())) {
					return true;
				}
			}

			return false;
		}

		public boolean continueExecuting() {
			return EntityCat.this.isTamed() && !EntityCat.this.isSitting() && this.owner != null && this.owner.isPlayerSleeping()
					&& this.bed != null && !this.spaceIsOccupied();
		}

		public void startExecuting() {
			if (this.bed != null) {
				EntityCat.this.aiSit.setSitting(false);
				EntityCat.this.getNavigator().tryMoveToXYZ(this.bed.getX(), this.bed.getY(), this.bed.getZ(), 1.1D);
			}
		}

		public void resetTask() {
			EntityCat cat = EntityCat.this;
			cat.setLying(false);
			float t = cat.world.getCelestialAngle(1.0F);

			if (this.owner != null && this.owner.getSleepTimer() >= 100 && t > 0.77F && t < 0.8F && cat.world.rand.nextFloat() < 0.7F) {
				this.giveMorningGift();
			}

			this.onBedTicks = 0;
			cat.setRelaxStateOne(false);
			cat.getNavigator().clearPathEntity();
		}

		private void giveMorningGift() {
			EntityCat cat = EntityCat.this;

			if (!(cat.world instanceof WorldServer)) {
				return;
			}

			cat.attemptTeleport(cat.posX + cat.rand.nextInt(11) - 5, cat.posY + cat.rand.nextInt(5) - 2, cat.posZ + cat.rand.nextInt(11) - 5);
			LootTable table = cat.world.getLootTableManager().getLootTableFromLocation(new ResourceLocation("gameplay/cat_morning_gift"));
			LootContext ctx = new LootContext.Builder((WorldServer) cat.world).withLootedEntity(cat).build();

			for (ItemStack s : table.generateLootForPools(cat.rand, ctx)) {
				cat.world.spawnEntityInWorld(new EntityItem(cat.world, cat.posX - MathHelper.sin(cat.renderYawOffset * 0.017453292F),
						cat.posY, cat.posZ + MathHelper.cos(cat.renderYawOffset * 0.017453292F), s));
			}
		}

		public void updateTask() {
			EntityCat cat = EntityCat.this;

			if (this.owner != null && this.bed != null) {
				cat.aiSit.setSitting(false);
				cat.getNavigator().tryMoveToXYZ(this.bed.getX(), this.bed.getY(), this.bed.getZ(), 1.1D);

				if (cat.getDistanceSqToEntity(this.owner) < 2.5D) {
					++this.onBedTicks;

					if (this.onBedTicks > 16) {
						cat.setLying(true);
						cat.setRelaxStateOne(false);
					} else {
						cat.getLookHelper().setLookPositionWithEntity(this.owner, 45.0F, 45.0F);
						cat.setRelaxStateOne(true);
					}
				} else {
					cat.setLying(false);
				}
			}
		}
	}

	/** For the harness: the kind's texture name. */
	public String variantName() {
		return VARIANTS[this.getVariant()];
	}
}
