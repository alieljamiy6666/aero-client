package net.minecraft.entity.passive;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the panda, with its two genes (normal, lazy,
 * worried, playful, aggressive, and the recessive brown and weak) that decide
 * how it looks and acts: lazy ones lie on their backs, worried ones hide from
 * thunderstorms and from players, playful ones roll about, weak babies sneeze
 * a lot and aggressive ones fight back. Pandas sit to eat bamboo (or cake),
 * only breed with 8 bamboo plants nearby, and a sneezing baby may drop a
 * slimeball.
 */
public class EntityPanda extends EntityAnimal {
	private static final DataParameter<Integer> UNHAPPY_COUNTER = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);
	private static final DataParameter<Integer> SNEEZE_COUNTER = EntityDataManager.<Integer>createKey(14, DataSerializers.VARINT);
	private static final DataParameter<Integer> EAT_COUNTER = EntityDataManager.<Integer>createKey(15, DataSerializers.VARINT);
	private static final DataParameter<Byte> MAIN_GENE = EntityDataManager.<Byte>createKey(16, DataSerializers.BYTE);
	private static final DataParameter<Byte> HIDDEN_GENE = EntityDataManager.<Byte>createKey(17, DataSerializers.BYTE);
	private static final DataParameter<Byte> FLAGS = EntityDataManager.<Byte>createKey(18, DataSerializers.BYTE);
	private static final int FLAG_SNEEZE = 2, FLAG_ROLL = 4, FLAG_SIT = 8, FLAG_ON_BACK = 16;

	/** 1.20's Panda.Gene: name, and whether it only shows when both genes have it. */
	public enum Gene {
		NORMAL("normal", false), LAZY("lazy", false), WORRIED("worried", false), PLAYFUL("playful", false),
		BROWN("brown", true), WEAK("weak", true), AGGRESSIVE("aggressive", false);

		public final String name;
		public final boolean recessive;

		Gene(String name, boolean recessive) {
			this.name = name;
			this.recessive = recessive;
		}

		public static Gene byId(int id) {
			return id >= 0 && id < values().length ? values()[id] : NORMAL;
		}

		public static Gene byName(String n) {
			for (Gene g : values()) {
				if (g.name.equals(n)) {
					return g;
				}
			}

			return NORMAL;
		}

		/** 1.20's getRandom: lazy, worried, playful, aggressive 1/16 each, weak 5/16, brown 2/16, normal 5/16. */
		public static Gene random(net.lax1dude.eaglercraft.EaglercraftRandom r) {
			int i = r.nextInt(16);
			return i == 0 ? LAZY : i == 1 ? WORRIED : i == 2 ? PLAYFUL : i == 4 ? AGGRESSIVE : i < 9 ? WEAK : i < 11 ? BROWN : NORMAL;
		}

		public static Gene variant(Gene main, Gene hidden) {
			return main.recessive ? (main == hidden ? main : NORMAL) : main;
		}
	}

	public int rollCounter;
	private Vec3d rollDelta = Vec3d.ZERO;
	private float sitAmount, sitAmountO, onBackAmount, onBackAmountO, rollAmount, rollAmountO;
	boolean gotBamboo, didBite;

	public EntityPanda(World worldIn) {
		super(worldIn);
		this.setSize(1.3F, 1.25F);

		if (!this.isChild()) {
			this.setCanPickUpLoot(true);
		}
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(2, new EntityAIPanic(this, 2.0D) {
			public boolean shouldExecute() {
				return EntityPanda.this.isBurning() && super.shouldExecute();
			}
		});
		this.tasks.addTask(2, new BreedGoal(1.0D));
		this.tasks.addTask(3, new EntityAIAttackMelee(this, 1.2D, true) {
			public boolean shouldExecute() {
				return EntityPanda.this.canPerformAction() && super.shouldExecute();
			}
		});
		this.tasks.addTask(4, new EntityAITempt(this, 1.0D, Item.getItemFromBlock(AeroBlocks.BAMBOO_STALK), false));
		this.tasks.addTask(6, new EntityAIAvoidEntity<EntityPlayer>(this, EntityPlayer.class,
				p -> EntityPanda.this.isWorried() && EntityPanda.this.canPerformAction(), 8.0F, 2.0D, 2.0D));
		this.tasks.addTask(6, new EntityAIAvoidEntity<EntityMob>(this, EntityMob.class,
				m -> EntityPanda.this.isWorried() && EntityPanda.this.canPerformAction(), 4.0F, 2.0D, 2.0D));
		this.tasks.addTask(7, new SitGoal());
		this.tasks.addTask(8, new LieOnBackGoal());
		this.tasks.addTask(8, new SneezeGoal());
		this.tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(10, new EntityAILookIdle(this));
		this.tasks.addTask(12, new RollGoal());
		this.tasks.addTask(13, new EntityAIFollowParent(this, 1.25D));
		this.tasks.addTask(14, new EntityAIWanderAvoidWater(this, 1.0D));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, new Class[0]) {
			public boolean continueExecuting() {
				if (!EntityPanda.this.gotBamboo && !EntityPanda.this.didBite) {
					return super.continueExecuting();
				}

				EntityPanda.this.setAttackTarget(null);
				return false;
			}

			protected void setEntityAttackTarget(net.minecraft.entity.EntityCreature creature, EntityLivingBase target) {
				// (1.20's alertOther: only aggressive pandas join in)
				if (creature instanceof EntityPanda && ((EntityPanda) creature).isAggressiveGene()) {
					creature.setAttackTarget(target);
				}
			}
		});
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.15D);
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6.0D);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(UNHAPPY_COUNTER, Integer.valueOf(0));
		this.dataManager.register(SNEEZE_COUNTER, Integer.valueOf(0));
		this.dataManager.register(EAT_COUNTER, Integer.valueOf(0));
		this.dataManager.register(MAIN_GENE, Byte.valueOf((byte) 0));
		this.dataManager.register(HIDDEN_GENE, Byte.valueOf((byte) 0));
		this.dataManager.register(FLAGS, Byte.valueOf((byte) 0));
	}

	// ---------------------------------------------------------------- state

	public Gene getMainGene() {
		return Gene.byId(this.dataManager.get(MAIN_GENE).byteValue());
	}

	public void setMainGene(Gene g) {
		this.dataManager.set(MAIN_GENE, Byte.valueOf((byte) g.ordinal()));
	}

	public Gene getHiddenGene() {
		return Gene.byId(this.dataManager.get(HIDDEN_GENE).byteValue());
	}

	public void setHiddenGene(Gene g) {
		this.dataManager.set(HIDDEN_GENE, Byte.valueOf((byte) g.ordinal()));
	}

	public Gene getVariant() {
		return Gene.variant(this.getMainGene(), this.getHiddenGene());
	}

	public boolean isLazy() {
		return this.getVariant() == Gene.LAZY;
	}

	public boolean isWorried() {
		return this.getVariant() == Gene.WORRIED;
	}

	public boolean isPlayful() {
		return this.getVariant() == Gene.PLAYFUL;
	}

	public boolean isBrown() {
		return this.getVariant() == Gene.BROWN;
	}

	public boolean isWeak() {
		return this.getVariant() == Gene.WEAK;
	}

	public boolean isAggressiveGene() {
		return this.getVariant() == Gene.AGGRESSIVE;
	}

	private boolean getPandaFlag(int f) {
		return (this.dataManager.get(FLAGS).byteValue() & f) != 0;
	}

	private void setPandaFlag(int f, boolean on) {
		int b = this.dataManager.get(FLAGS).byteValue();
		this.dataManager.set(FLAGS, Byte.valueOf((byte) (on ? b | f : b & ~f)));
	}

	public int getUnhappyCounter() {
		return this.dataManager.get(UNHAPPY_COUNTER).intValue();
	}

	public void setUnhappyCounter(int n) {
		this.dataManager.set(UNHAPPY_COUNTER, Integer.valueOf(n));
	}

	public boolean isSneezing() {
		return this.getPandaFlag(FLAG_SNEEZE);
	}

	public void sneeze(boolean b) {
		this.setPandaFlag(FLAG_SNEEZE, b);

		if (!b) {
			this.setSneezeCounter(0);
		}
	}

	public int getSneezeCounter() {
		return this.dataManager.get(SNEEZE_COUNTER).intValue();
	}

	public void setSneezeCounter(int n) {
		this.dataManager.set(SNEEZE_COUNTER, Integer.valueOf(n));
	}

	public boolean isEating() {
		return this.dataManager.get(EAT_COUNTER).intValue() > 0;
	}

	public void eat(boolean b) {
		this.dataManager.set(EAT_COUNTER, Integer.valueOf(b ? 1 : 0));
	}

	private int getEatCounter() {
		return this.dataManager.get(EAT_COUNTER).intValue();
	}

	private void setEatCounter(int n) {
		this.dataManager.set(EAT_COUNTER, Integer.valueOf(n));
	}

	public boolean isRolling() {
		return this.getPandaFlag(FLAG_ROLL);
	}

	public void roll(boolean b) {
		this.setPandaFlag(FLAG_ROLL, b);
	}

	public boolean isPandaSitting() {
		return this.getPandaFlag(FLAG_SIT);
	}

	public void sit(boolean b) {
		this.setPandaFlag(FLAG_SIT, b);
	}

	public boolean isOnBack() {
		return this.getPandaFlag(FLAG_ON_BACK);
	}

	public void setOnBack(boolean b) {
		this.setPandaFlag(FLAG_ON_BACK, b);
	}

	/** A worried panda in a thunderstorm. */
	public boolean isScared() {
		return this.isWorried() && this.world.isThundering();
	}

	public boolean canPerformAction() {
		return !this.isOnBack() && !this.isScared() && !this.isEating() && !this.isRolling() && !this.isPandaSitting();
	}

	public float getSitAmount(float pt) {
		return this.sitAmountO + (this.sitAmount - this.sitAmountO) * pt;
	}

	public float getLieOnBackAmount(float pt) {
		return this.onBackAmountO + (this.onBackAmount - this.onBackAmountO) * pt;
	}

	public float getRollAmount(float pt) {
		return this.rollAmountO + (this.rollAmount - this.rollAmountO) * pt;
	}

	private void updateAttributes() {
		if (this.isWeak()) {
			this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		}

		if (this.isLazy()) {
			this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.07D);
		}
	}

	private void tryToSit() {
		if (!this.isInWater()) {
			this.moveForward = 0.0F;
			this.getNavigator().clearPathEntity();
			this.sit(true);
		}
	}

	// ---------------------------------------------------------------- ticking

	public void onUpdate() {
		super.onUpdate();

		if (this.isWorried() && !this.world.isRemote) {
			if (this.world.isThundering() && !this.isInWater()) {
				this.sit(true);
				this.eat(false);
			} else if (!this.isEating()) {
				this.sit(false);
			}
		}

		EntityLivingBase t = this.getAttackTarget();

		if (t == null) {
			this.gotBamboo = false;
			this.didBite = false;
		}

		if (this.getUnhappyCounter() > 0) {
			if (t != null) {
				this.faceEntity(t, 90.0F, 90.0F);
			}

			if (this.getUnhappyCounter() == 29 || this.getUnhappyCounter() == 14) {
				this.playSound(AeroSounds.PANDA_CANT_BREED, 1.0F, 1.0F);
			}

			if (!this.world.isRemote) {
				this.setUnhappyCounter(this.getUnhappyCounter() - 1);
			}
		}

		if (this.isSneezing()) {
			if (!this.world.isRemote) {
				this.setSneezeCounter(this.getSneezeCounter() + 1);
			}

			if (this.getSneezeCounter() > 20) {
				if (!this.world.isRemote) {
					this.sneeze(false);
				}

				this.afterSneeze();
			} else if (this.getSneezeCounter() == 1) {
				this.playSound(AeroSounds.PANDA_PRE_SNEEZE, 1.0F, 1.0F);
			}
		}

		if (this.isRolling()) {
			this.handleRoll();
		} else {
			this.rollCounter = 0;
		}

		if (this.isPandaSitting()) {
			this.rotationPitch = 0.0F;
		}

		this.sitAmountO = this.sitAmount;
		this.sitAmount = this.isPandaSitting() ? Math.min(1.0F, this.sitAmount + 0.15F) : Math.max(0.0F, this.sitAmount - 0.19F);
		this.handleEating();
		this.onBackAmountO = this.onBackAmount;
		this.onBackAmount = this.isOnBack() ? Math.min(1.0F, this.onBackAmount + 0.15F) : Math.max(0.0F, this.onBackAmount - 0.19F);
		this.rollAmountO = this.rollAmount;
		this.rollAmount = this.isRolling() ? Math.min(1.0F, this.rollAmount + 0.15F) : Math.max(0.0F, this.rollAmount - 0.19F);
	}

	private void handleEating() {
		if (!this.world.isRemote) {
			ItemStack held = this.getHeldItemMainhand();

			if (!this.isEating() && this.isPandaSitting() && !this.isScared() && !held.func_190926_b() && this.rand.nextInt(80) == 1) {
				this.eat(true);
			} else if (held.func_190926_b() || !this.isPandaSitting()) {
				this.eat(false);
			}
		}

		if (this.isEating()) {
			this.addEatingParticles();

			if (!this.world.isRemote && this.getEatCounter() > 80 && this.rand.nextInt(20) == 1) {
				if (this.getEatCounter() > 100 && isFoodOrCake(this.getHeldItemMainhand())) {
					this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, ItemStack.field_190927_a);
					this.sit(false);
				}

				this.eat(false);
				return;
			}

			if (!this.world.isRemote) {
				this.setEatCounter(this.getEatCounter() + 1);
			}
		}
	}

	private void addEatingParticles() {
		if (this.getEatCounter() % 5 == 0) {
			this.playSound(AeroSounds.PANDA_EAT, 0.5F + 0.5F * this.rand.nextInt(2),
					(this.rand.nextFloat() - this.rand.nextFloat()) * 0.2F + 1.0F);
			ItemStack held = this.getHeldItemMainhand();

			if (this.world.isRemote && !held.func_190926_b()) {
				for (int i = 0; i < 6; ++i) {
					Vec3d v = new Vec3d((this.rand.nextFloat() - 0.5D) * 0.1D, Math.random() * 0.1D + 0.1D,
							(this.rand.nextFloat() - 0.5D) * 0.1D);
					v = v.rotatePitch(-this.rotationPitch * 0.017453292F).rotateYaw(-this.rotationYaw * 0.017453292F);
					double d0 = -this.rand.nextFloat() * 0.6D - 0.3D;
					Vec3d p = new Vec3d((this.rand.nextFloat() - 0.5D) * 0.8D, d0, 1.0D + (this.rand.nextFloat() - 0.5D) * 0.4D);
					p = p.rotateYaw(-this.renderYawOffset * 0.017453292F).addVector(this.posX,
							this.posY + this.getEyeHeight() + 1.0D, this.posZ);
					this.world.spawnParticle(EnumParticleTypes.ITEM_CRACK, p.xCoord, p.yCoord, p.zCoord, v.xCoord,
							v.yCoord + 0.05D, v.zCoord, Item.getIdFromItem(held.getItem()), held.getMetadata());
				}
			}
		}
	}

	private void handleRoll() {
		++this.rollCounter;

		if (this.rollCounter > 32) {
			if (!this.world.isRemote) {
				this.roll(false);
			}
		} else if (!this.world.isRemote) {
			if (this.rollCounter == 1) {
				float f = this.rotationYaw * 0.017453292F;
				float f1 = this.isChild() ? 0.1F : 0.2F;
				this.rollDelta = new Vec3d(this.motionX - MathHelper.sin(f) * f1, 0.0D, this.motionZ + MathHelper.cos(f) * f1);
				this.motionX = this.rollDelta.xCoord;
				this.motionY = 0.27D;
				this.motionZ = this.rollDelta.zCoord;
			} else if (this.rollCounter != 7 && this.rollCounter != 15 && this.rollCounter != 23) {
				this.motionX = this.rollDelta.xCoord;
				this.motionZ = this.rollDelta.zCoord;
			} else {
				this.motionX = 0.0D;
				this.motionY = this.onGround ? 0.27D : this.motionY;
				this.motionZ = 0.0D;
			}
		}
	}

	private void afterSneeze() {
		double x = this.posX - (this.width + 1.0F) * 0.5D * MathHelper.sin(this.renderYawOffset * 0.017453292F);
		double z = this.posZ + (this.width + 1.0F) * 0.5D * MathHelper.cos(this.renderYawOffset * 0.017453292F);
		this.world.spawnParticle(EnumParticleTypes.SPIT, x, this.posY + this.getEyeHeight() - 0.1D, z, this.motionX, 0.0D,
				this.motionZ);
		this.playSound(AeroSounds.PANDA_SNEEZE, 1.0F, 1.0F);

		for (EntityPanda p : this.world.getEntitiesWithinAABB(EntityPanda.class, this.getEntityBoundingBox().expandXyz(10.0D))) {
			if (!p.isChild() && p.onGround && !p.isInWater() && p.canPerformAction()) {
				p.jump();
			}
		}

		if (!this.world.isRemote && this.rand.nextInt(700) == 0 && this.world.getGameRules().getBoolean("doMobLoot")) {
			this.dropItem(Items.SLIME_BALL, 1);
		}
	}

	// ---------------------------------------------------------------- items

	public static boolean isFoodOrCake(ItemStack s) {
		Item i = s.getItem();
		return i == Item.getItemFromBlock(AeroBlocks.BAMBOO_STALK) || i == Items.CAKE;
	}

	private static boolean wanted(EntityItem e) {
		return e != null && isFoodOrCake(e.getEntityItem()) && e.isEntityAlive() && !e.cannotPickup();
	}

	/** 1.20's Panda.pickUpItem: bamboo or cake, when its paws are empty. */
	protected void updateEquipmentIfNeeded(EntityItem item) {
		if (this.getHeldItemMainhand().func_190926_b() && wanted(item)) {
			ItemStack s = item.getEntityItem();
			this.onItemPickup(item, s.func_190916_E());
			this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, s);
			this.setDropChance(EntityEquipmentSlot.MAINHAND, 2.0F);
			item.setDead();
		}
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == Item.getItemFromBlock(AeroBlocks.BAMBOO_STALK);
	}

	/** 1.20's Panda.mobInteract: feed bamboo to grow, breed, or to sit down and eat it. */
	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack s = player.getHeldItem(hand);

		if (this.isScared()) {
			return false;
		}

		if (this.isOnBack()) {
			this.setOnBack(false);
			return true;
		}

		if (!this.isBreedingItem(s)) {
			return super.processInteract(player, hand);
		}

		if (this.getAttackTarget() != null) {
			this.gotBamboo = true;
		}

		if (this.isChild()) {
			this.consumeItemFromStack(player, s);
			this.ageUp((int) (-this.getGrowingAge() / 20 * 0.1F), true);
		} else if (!this.world.isRemote && this.getGrowingAge() == 0 && !this.isInLove()) {
			this.consumeItemFromStack(player, s);
			this.setInLove(player);
		} else {
			if (this.world.isRemote || this.isPandaSitting() || this.isInWater()) {
				return false;
			}

			this.tryToSit();
			this.eat(true);
			ItemStack old = this.getHeldItemMainhand();

			if (!old.func_190926_b() && !player.capabilities.isCreativeMode) {
				this.entityDropItem(old, 0.0F);
			}

			this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(s.getItem(), 1));
			this.consumeItemFromStack(player, s);
		}

		return true;
	}

	public boolean attackEntityAsMob(Entity entityIn) {
		this.playSound(AeroSounds.PANDA_BITE, 1.0F, 1.0F);

		if (!this.isAggressiveGene()) {
			this.didBite = true;
		}

		boolean hit = entityIn.attackEntityFrom(DamageSource.causeMobDamage(this),
				(float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());

		if (hit) {
			this.applyEnchantments(this, entityIn);
		}

		return hit;
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		if (!this.world.isRemote) {
			this.sit(false);
		}

		return super.attackEntityFrom(source, amount);
	}

	// ---------------------------------------------------------------- breeding and spawning

	public EntityPanda createChild(EntityAgeable ageable) {
		EntityPanda baby = new EntityPanda(this.world);

		if (ageable instanceof EntityPanda) {
			EntityPanda other = (EntityPanda) ageable;
			baby.setMainGene(this.rand.nextBoolean() ? this.oneOfGenes() : other.oneOfGenes());
			baby.setHiddenGene(this.rand.nextBoolean() ? this.oneOfGenes() : other.oneOfGenes());

			if (this.rand.nextInt(32) == 0) {
				baby.setMainGene(Gene.random(this.rand));
			}

			if (this.rand.nextInt(32) == 0) {
				baby.setHiddenGene(Gene.random(this.rand));
			}
		}

		baby.updateAttributes();
		baby.setHealth(baby.getMaxHealth());
		return baby;
	}

	private Gene oneOfGenes() {
		return this.rand.nextBoolean() ? this.getMainGene() : this.getHiddenGene();
	}

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		this.setMainGene(Gene.random(this.rand));
		this.setHiddenGene(Gene.random(this.rand));
		this.updateAttributes();
		this.setHealth(this.getMaxHealth());
		return super.onInitialSpawn(difficulty, livingdata);
	}

	public boolean getCanSpawnHere() {
		BlockPos below = new BlockPos(MathHelper.floor(this.posX), MathHelper.floor(this.getEntityBoundingBox().minY) - 1,
				MathHelper.floor(this.posZ));
		Block b = this.world.getBlockState(below).getBlock();
		return (b == net.minecraft.init.Blocks.GRASS || b == net.minecraft.init.Blocks.DIRT)
				&& this.world.getLight(new BlockPos(this)) > 8
				&& this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty();
	}

	/** 1.20's PandaBreedGoal: only with 8 or more bamboo plants within 8 blocks (else it sulks). */
	boolean canFindBamboo() {
		BlockPos c = new BlockPos(this);
		int n = 0;

		for (BlockPos p : BlockPos.getAllInBox(c.add(-8, -2, -8), c.add(8, 2, 8))) {
			if (this.world.getBlockState(p).getBlock() == AeroBlocks.BAMBOO_STALK && ++n >= 8) {
				return true;
			}
		}

		return false;
	}

	class BreedGoal extends EntityAIMate {
		private int unhappyCooldown;

		BreedGoal(double speed) {
			super(EntityPanda.this, speed);
		}

		public boolean shouldExecute() {
			if (super.shouldExecute() && EntityPanda.this.getUnhappyCounter() == 0) {
				if (!EntityPanda.this.canFindBamboo()) {
					if (EntityPanda.this.ticksExisted > this.unhappyCooldown) {
						EntityPanda.this.setUnhappyCounter(32);
						this.unhappyCooldown = EntityPanda.this.ticksExisted + 600;
					}

					return false;
				}

				return true;
			}

			return false;
		}
	}

	// ---------------------------------------------------------------- saving and sounds

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setString("MainGene", this.getMainGene().name);
		compound.setString("HiddenGene", this.getHiddenGene().name);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setMainGene(Gene.byName(compound.getString("MainGene")));
		this.setHiddenGene(Gene.byName(compound.getString("HiddenGene")));
		this.updateAttributes();
	}

	@Nullable
	protected SoundEvent getAmbientSound() {
		return this.isAggressiveGene() ? AeroSounds.PANDA_AGGRESSIVE_AMBIENT
				: this.isWorried() ? AeroSounds.PANDA_WORRIED_AMBIENT : AeroSounds.PANDA_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.PANDA_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.PANDA_DEATH;
	}

	protected void playStepSound(BlockPos pos, Block blockIn) {
		this.playSound(AeroSounds.PANDA_STEP, 0.15F, 1.0F);
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return null;
	}

	/** entities/panda: one bamboo. */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		this.dropItem(Item.getItemFromBlock(AeroBlocks.BAMBOO_STALK), 1);
	}

	// ---------------------------------------------------------------- goals

	/** 1.20's PandaSitGoal: sit down to eat bamboo or cake found lying around. */
	class SitGoal extends EntityAIBase {
		private int cooldown;

		SitGoal() {
			this.setMutexBits(1);
		}

		private List<EntityItem> items() {
			return EntityPanda.this.world.getEntitiesWithinAABB(EntityItem.class,
					EntityPanda.this.getEntityBoundingBox().expandXyz(6.0D), EntityPanda::wanted);
		}

		public boolean shouldExecute() {
			if (this.cooldown <= EntityPanda.this.ticksExisted && !EntityPanda.this.isChild() && !EntityPanda.this.isInWater()
					&& EntityPanda.this.canPerformAction() && EntityPanda.this.getUnhappyCounter() <= 0) {
				return !this.items().isEmpty() || !EntityPanda.this.getHeldItemMainhand().func_190926_b();
			}

			return false;
		}

		public boolean continueExecuting() {
			if (!EntityPanda.this.isInWater() && (EntityPanda.this.isLazy() || EntityPanda.this.rand.nextInt(600) != 1)) {
				return EntityPanda.this.rand.nextInt(2000) != 1;
			}

			return false;
		}

		public void updateTask() {
			if (!EntityPanda.this.isPandaSitting() && !EntityPanda.this.getHeldItemMainhand().func_190926_b()) {
				EntityPanda.this.tryToSit();
			}
		}

		public void startExecuting() {
			List<EntityItem> l = this.items();

			if (!l.isEmpty() && EntityPanda.this.getHeldItemMainhand().func_190926_b()) {
				EntityPanda.this.getNavigator().tryMoveToEntityLiving(l.get(0), 1.2D);
			} else if (!EntityPanda.this.getHeldItemMainhand().func_190926_b()) {
				EntityPanda.this.tryToSit();
			}

			this.cooldown = 0;
		}

		public void resetTask() {
			ItemStack held = EntityPanda.this.getHeldItemMainhand();

			if (!held.func_190926_b()) {
				EntityPanda.this.entityDropItem(held, 0.0F);
				EntityPanda.this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, ItemStack.field_190927_a);
				int i = EntityPanda.this.isLazy() ? EntityPanda.this.rand.nextInt(50) + 10 : EntityPanda.this.rand.nextInt(150) + 10;
				this.cooldown = EntityPanda.this.ticksExisted + i * 20;
			}

			EntityPanda.this.sit(false);
		}
	}

	/** 1.20's PandaLieOnBackGoal: lazy pandas lie on their backs. */
	class LieOnBackGoal extends EntityAIBase {
		private int cooldown;

		public boolean shouldExecute() {
			return this.cooldown < EntityPanda.this.ticksExisted && EntityPanda.this.isLazy()
					&& EntityPanda.this.canPerformAction() && EntityPanda.this.rand.nextInt(400) == 1;
		}

		public boolean continueExecuting() {
			if (!EntityPanda.this.isInWater() && (EntityPanda.this.isLazy() || EntityPanda.this.rand.nextInt(600) != 1)) {
				return EntityPanda.this.rand.nextInt(2000) != 1;
			}

			return false;
		}

		public void startExecuting() {
			EntityPanda.this.setOnBack(true);
			this.cooldown = 0;
		}

		public void resetTask() {
			EntityPanda.this.setOnBack(false);
			this.cooldown = EntityPanda.this.ticksExisted + 200;
		}
	}

	/** 1.20's PandaSneezeGoal: babies sneeze (weak ones often). */
	class SneezeGoal extends EntityAIBase {
		public boolean shouldExecute() {
			if (EntityPanda.this.isChild() && EntityPanda.this.canPerformAction()) {
				return EntityPanda.this.isWeak() && EntityPanda.this.rand.nextInt(500) == 1
						|| EntityPanda.this.rand.nextInt(6000) == 1;
			}

			return false;
		}

		public boolean continueExecuting() {
			return false;
		}

		public void startExecuting() {
			EntityPanda.this.sneeze(true);
		}
	}

	/** 1.20's PandaRollGoal: babies and playful pandas roll over (down slopes especially). */
	class RollGoal extends EntityAIBase {
		RollGoal() {
			this.setMutexBits(7);
		}

		public boolean shouldExecute() {
			if ((EntityPanda.this.isChild() || EntityPanda.this.isPlayful()) && EntityPanda.this.onGround) {
				if (!EntityPanda.this.canPerformAction()) {
					return false;
				}

				float f = EntityPanda.this.rotationYaw * 0.017453292F;
				float f1 = -MathHelper.sin(f), f2 = MathHelper.cos(f);
				int i = Math.abs(f1) > 0.5F ? (int) Math.signum(f1) : 0;
				int j = Math.abs(f2) > 0.5F ? (int) Math.signum(f2) : 0;

				if (EntityPanda.this.world.isAirBlock(new BlockPos(EntityPanda.this).add(i, -1, j))) {
					return true;
				}

				return EntityPanda.this.isPlayful() && EntityPanda.this.rand.nextInt(60) == 1
						|| EntityPanda.this.rand.nextInt(500) == 1;
			}

			return false;
		}

		public boolean continueExecuting() {
			return false;
		}

		public void startExecuting() {
			EntityPanda.this.roll(true);
		}

		public boolean isInterruptible() {
			return false;
		}
	}
}
