package net.minecraft.entity.passive;

import com.google.common.base.Predicate;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIFollowOwner;
import net.minecraft.entity.ai.EntityAILeapAtTarget;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIOcelotAttack;
import net.minecraft.entity.ai.EntityAIOcelotSit;
import net.minecraft.entity.ai.EntityAISit;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITargetNonTamed;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.datafix.DataFixer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import net.minecraft.world.storage.loot.LootTableList;

/**
 * The ocelot. Aero Client (Minecraft 1.20): ocelots can't be tamed any more
 * (cats are their own animal, {@link EntityCat}); fed raw cod or salmon they
 * come to trust the player and stop running away. Tamed ocelots from old
 * worlds turn into cats.
 */
public class EntityOcelot extends EntityTameable {
	private static final DataParameter<Integer> OCELOT_VARIANT = EntityDataManager.<Integer>createKey(15,
			DataSerializers.VARINT);
	private static final DataParameter<Boolean> TRUSTING = EntityDataManager.<Boolean>createKey(16, DataSerializers.BOOLEAN);
	private EntityAIAvoidEntity<EntityPlayer> avoidEntity;

	/**
	 * The tempt AI task for this mob, used to prevent taming while it is fleeing.
	 */
	private EntityAITempt aiTempt;

	public EntityOcelot(World worldIn) {
		super(worldIn);
		this.setSize(0.6F, 0.7F);
	}

	protected void initEntityAI() {
		this.aiSit = new EntityAISit(this);
		// (1.20: an ocelot that doesn't trust the player is only tempted while the player is slow or still)
		this.aiTempt = new EntityAITempt(this, 0.6D, Items.FISH, true) {
			protected boolean isTempting(ItemStack stack) {
				return EntityCat.isFish(stack);
			}
		};
		this.tasks.addTask(1, new EntityAISwimming(this));
		this.tasks.addTask(3, this.aiTempt);
		this.tasks.addTask(7, new EntityAILeapAtTarget(this, 0.3F));
		this.tasks.addTask(8, new EntityAIOcelotAttack(this));
		this.tasks.addTask(9, new EntityAIMate(this, 0.8D));
		this.tasks.addTask(10, new EntityAIWanderAvoidWater(this, 0.8D, 1.0000001E-5F));
		this.tasks.addTask(11, new EntityAIWatchClosest(this, EntityPlayer.class, 10.0F));
		this.targetTasks.addTask(1, new EntityAITargetNonTamed(this, EntityChicken.class, false, (Predicate) null));
		// Aero Client (Minecraft 1.20): wild ocelots hunt baby turtles on land
		this.targetTasks.addTask(2, new EntityAITargetNonTamed(this, EntityTurtle.class, false, net.minecraft.entity.passive.EntityTurtle.BABY_ON_LAND));
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(OCELOT_VARIANT, Integer.valueOf(0));
		this.dataManager.register(TRUSTING, Boolean.valueOf(false));
	}

	public boolean isTrusting() {
		return this.dataManager.get(TRUSTING).booleanValue();
	}

	public void setTrusting(boolean b) {
		this.dataManager.set(TRUSTING, Boolean.valueOf(b));
		this.setupTamedAI();
	}

	/** Aero Client (1.20): a tamed ocelot from an old world becomes a cat (the kind kept). */
	public void onUpdate() {
		if (!this.world.isRemote && !this.isDead && (this.isTamed() || this.getTameSkin() > 0)) {
			EntityCat cat = new EntityCat(this.world);
			NBTTagCompound tag = new NBTTagCompound();
			this.writeEntityToNBT(tag);
			cat.readEntityFromNBT(tag);
			cat.setVariant(Math.max(1, Math.min(3, this.getTameSkin())));
			cat.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, this.rotationPitch);
			cat.setHealth(this.getHealth());
			this.world.spawnEntityInWorld(cat);
			this.setDead();
			return;
		}

		super.onUpdate();
	}

	public void updateAITasks() {
		if (this.getMoveHelper().isUpdating()) {
			double d0 = this.getMoveHelper().getSpeed();

			if (d0 == 0.6D) {
				this.setSneaking(true);
				this.setSprinting(false);
			} else if (d0 == 1.33D) {
				this.setSneaking(false);
				this.setSprinting(true);
			} else {
				this.setSneaking(false);
				this.setSprinting(false);
			}
		} else {
			this.setSneaking(false);
			this.setSprinting(false);
		}
	}

	/**
	 * Determines if an entity can be despawned, used on idle far away entities
	 */
	protected boolean canDespawn() {
		return !this.isTrusting() && this.ticksExisted > 2400;
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.30000001192092896D);
	}

	public void fall(float distance, float damageMultiplier) {
	}

	public static void registerFixesOcelot(DataFixer fixer) {
		EntityLiving.registerFixesMob(fixer, EntityOcelot.class);
	}

	/**
	 * (abstract) Protected helper method to write subclass entity data to NBT.
	 */
	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("CatType", this.getTameSkin());
		compound.setBoolean("Trusting", this.isTrusting());
	}

	/**
	 * (abstract) Protected helper method to read subclass entity data from NBT.
	 */
	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setTameSkin(compound.getInteger("CatType"));
		this.setTrusting(compound.getBoolean("Trusting"));
	}

	@Nullable
	protected SoundEvent getAmbientSound() {
		return net.minecraft.init.AeroSounds.OCELOT_AMBIENT; // (1.20's own ocelot sounds)
	}

	public int getTalkInterval() {
		return 900;
	}

	protected SoundEvent getHurtSound(DamageSource p_184601_1_) {
		return net.minecraft.init.AeroSounds.OCELOT_HURT;
	}

	protected SoundEvent getDeathSound() {
		return net.minecraft.init.AeroSounds.OCELOT_DEATH;
	}

	/**
	 * Returns the volume for the sounds this mob makes.
	 */
	protected float getSoundVolume() {
		return 0.4F;
	}

	public boolean attackEntityAsMob(Entity entityIn) {
		return entityIn.attackEntityFrom(DamageSource.causeMobDamage(this), 3.0F);
	}

	/**
	 * Called when the entity is attacked.
	 */
	public boolean attackEntityFrom(DamageSource source, float amount) {
		if (this.isEntityInvulnerable(source)) {
			return false;
		} else {
			if (this.aiSit != null) {
				this.aiSit.setSitting(false);
			}

			return super.attackEntityFrom(source, amount);
		}
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return LootTableList.ENTITIES_OCELOT;
	}

	/** 1.20: fed (while it's tempted) an ocelot comes to trust the player, a third of the time. */
	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack itemstack = player.getHeldItem(hand);

		if ((this.aiTempt == null || this.aiTempt.isRunning()) && !this.isTrusting() && EntityCat.isFish(itemstack)
				&& player.getDistanceSqToEntity(this) < 9.0D) {
			this.consumeItemFromStack(player, itemstack);

			if (!this.world.isRemote) {
				if (this.rand.nextInt(3) == 0) {
					this.setTrusting(true);
					this.playTameEffect(true);
					this.world.setEntityState(this, (byte) 41);
				} else {
					this.playTameEffect(false);
					this.world.setEntityState(this, (byte) 40);
				}
			}

			return true;
		}

		return super.processInteract(player, hand);
	}

	public void handleStatusUpdate(byte id) {
		if (id == 41) {
			this.playTameEffect(true);
		} else if (id == 40) {
			this.playTameEffect(false);
		} else {
			super.handleStatusUpdate(id);
		}
	}

	public EntityOcelot createChild(EntityAgeable ageable) {
		return new EntityOcelot(this.world);
	}

	/**
	 * Checks if the parameter is an item which this animal can be fed to breed it
	 * (wheat, carrots or seeds depending on the animal type)
	 */
	public boolean isBreedingItem(ItemStack stack) {
		return EntityCat.isFish(stack);
	}

	/**
	 * Returns true if the mob is currently able to mate with the specified mob.
	 */
	public boolean canMateWith(EntityAnimal otherAnimal) {
		return otherAnimal != this && otherAnimal instanceof EntityOcelot && this.isInLove() && otherAnimal.isInLove();
	}

	public int getTameSkin() {
		return ((Integer) this.dataManager.get(OCELOT_VARIANT)).intValue();
	}

	public void setTameSkin(int skinId) {
		this.dataManager.set(OCELOT_VARIANT, Integer.valueOf(skinId));
	}

	/**
	 * Checks if the entity's current position is a valid location to spawn this
	 * entity.
	 */
	public boolean getCanSpawnHere() {
		return this.world.rand.nextInt(3) != 0;
	}

	/**
	 * Checks that the entity is not colliding with any blocks / liquids
	 */
	public boolean isNotColliding() {
		if (this.world.checkNoEntityCollision(this.getEntityBoundingBox(), this)
				&& this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty()
				&& !this.world.containsAnyLiquid(this.getEntityBoundingBox())) {
			BlockPos blockpos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);

			if (blockpos.getY() < this.world.getSeaLevel()) {
				return false;
			}

			IBlockState iblockstate = this.world.getBlockState(blockpos.down());
			Block block = iblockstate.getBlock();

			if (block == Blocks.GRASS || iblockstate.getMaterial() == Material.LEAVES) {
				return true;
			}
		}

		return false;
	}

	/**
	 * Get the name of this object. For players this returns their username
	 */
	public String getName() {
		if (this.hasCustomName()) {
			return this.getCustomNameTag();
		} else {
			return super.getName();
		}
	}

	protected void setupTamedAI() {
		if (this.avoidEntity == null) {
			this.avoidEntity = new EntityAIAvoidEntity<EntityPlayer>(this, EntityPlayer.class, 16.0F, 0.8D, 1.33D);
		}

		this.tasks.removeTask(this.avoidEntity);

		if (!this.isTrusting()) {
			this.tasks.addTask(4, this.avoidEntity);
		}
	}

	@Nullable

	/**
	 * Called only once on an entity when first time spawned, via egg, mob spawner,
	 * natural spawning etc, but not called when entity is reloaded from nbt. Mainly
	 * used for initializing attributes and inventory
	 */
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		livingdata = super.onInitialSpawn(difficulty, livingdata);

		if (this.getTameSkin() == 0 && this.world.rand.nextInt(7) == 0) {
			for (int i = 0; i < 2; ++i) {
				EntityOcelot entityocelot = new EntityOcelot(this.world);
				entityocelot.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, 0.0F);
				entityocelot.setGrowingAge(-24000);
				this.world.spawnEntityInWorld(entityocelot);
			}
		}

		return livingdata;
	}
}
