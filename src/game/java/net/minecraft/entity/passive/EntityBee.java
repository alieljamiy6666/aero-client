package net.minecraft.entity.passive;

import java.util.Set;

import javax.annotation.Nullable;

import com.google.common.collect.Sets;

import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBeehive;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockStem;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITarget;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateFlying;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeehive;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Bee. A port of 1.20's Bee with its goals:
 * it flies from its nest or hive to flowers, hovers over one to pollinate it,
 * flies home and spends a while inside; a hive gets one honey level each time
 * a bee comes home with nectar. On the way back with nectar it can make crops
 * grow. Bees go home at night and in the rain.
 *
 * Hit a bee (or break or harvest its hive without fire underneath) and the
 * bees nearby get angry: they sting (poison on Normal and Hard), lose their
 * stinger and die soon after. Breed them with flowers. Drawn by
 * {@link net.minecraft.client.renderer.entity.RenderBee} with Mojang's 1.20
 * model and textures; the buzzing is
 * {@link net.minecraft.client.audio.BeeFlyingSound}.
 */
public class EntityBee extends EntityAnimal implements EntityFlying {
	private static final DataParameter<Byte> FLAGS = EntityDataManager.<Byte>createKey(13, DataSerializers.BYTE);
	private static final DataParameter<Integer> ANGER_TIME = EntityDataManager.<Integer>createKey(14,
			DataSerializers.VARINT);
	private static final int FLAG_ROLL = 2, FLAG_HAS_STUNG = 4, FLAG_HAS_NECTAR = 8;
	private static final int TICKS_BEFORE_GOING_TO_KNOWN_FLOWER = 2400;
	private static final int TICKS_WITHOUT_NECTAR_BEFORE_GOING_HOME = 3600;
	public static final int MAX_CROPS_GROWABLE = 10;

	private float rollAmount;
	private float rollAmountO;
	private int timeSinceSting;
	int ticksWithoutNectarSinceExitingHive;
	private int stayOutOfHiveCountdown;
	private int numCropsGrownSincePollination;
	private int remainingCooldownBeforeLocatingNewHive;
	private int remainingCooldownBeforeLocatingNewFlower;
	private int underWaterTicks;
	@Nullable
	private EaglercraftUUID angryAt;
	@Nullable
	public BlockPos savedFlowerPos;
	@Nullable
	BlockPos hivePos;
	private PollinateGoal pollinateGoal;

	public EntityBee(World worldIn) {
		super(worldIn);
		this.setSize(0.7F, 0.6F);
		this.moveHelper = new BeeMoveHelper(this);
		this.setNoGravity(true);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(FLAGS, Byte.valueOf((byte) 0));
		this.dataManager.register(ANGER_TIME, Integer.valueOf(0));
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new AttackGoal(this));
		this.tasks.addTask(1, new EnterHiveGoal());
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(3, new TemptGoal());
		this.pollinateGoal = new PollinateGoal();
		this.tasks.addTask(4, this.pollinateGoal);
		this.tasks.addTask(5, new EntityAIFollowParent(this, 1.25D));
		this.tasks.addTask(5, new LocateHiveGoal());
		this.tasks.addTask(5, new GoToHiveGoal());
		this.tasks.addTask(7, new GrowCropGoal());
		this.tasks.addTask(8, new WanderGoal());
		this.tasks.addTask(9, new EntityAISwimming(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, new Class[0]));
		this.targetTasks.addTask(2, new AngryAtGoal(this));
		this.targetTasks.addTask(8, new net.minecraft.entity.AeroNeutralMobs.UniversalAnger(this)); // Aero Client (1.20's universalAnger)
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.field_193334_e);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE);
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.field_193334_e).setBaseValue(0.6D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48.0D);
	}

	protected PathNavigate getNewNavigator(World worldIn) {
		PathNavigateFlying nav = new PathNavigateFlying(this, worldIn);
		nav.func_192879_a(false); // can't open doors
		nav.func_192877_c(true); // floats
		nav.func_192878_b(true); // can pass doors
		return nav;
	}

	public float getEyeHeight() {
		return this.height * 0.5F;
	}

	// ------------------------------------------------------------ flowers

	private static Set<Item> temptItems() {
		Set<Item> set = Sets.newHashSet(Item.getItemFromBlock(Blocks.RED_FLOWER),
				Item.getItemFromBlock(Blocks.YELLOW_FLOWER), Item.getItemFromBlock(Blocks.DOUBLE_PLANT));

		for (Block b : AeroBlocks.beeFlowers()) {
			Item i = Item.getItemFromBlock(b);

			if (i != net.minecraft.init.Items.AIR) {
				set.add(i);
			}
		}

		return set;
	}

	/** 1.20's #flowers tag, in 1.12 blocks. */
	public static boolean isFlower(IBlockState state) {
		Block b = state.getBlock();

		if (b == Blocks.RED_FLOWER || b == Blocks.YELLOW_FLOWER) {
			return true;
		}

		if (b == Blocks.DOUBLE_PLANT) {
			BlockDoublePlant.EnumPlantType t = (BlockDoublePlant.EnumPlantType) state.getValue(BlockDoublePlant.VARIANT);
			return t != BlockDoublePlant.EnumPlantType.GRASS && t != BlockDoublePlant.EnumPlantType.FERN;
		}

		return AeroBlocks.beeFlowers().contains(b);
	}

	public boolean isBreedingItem(ItemStack stack) {
		Item item = stack.getItem();
		Block b = Block.getBlockFromItem(item);

		if (b == Blocks.DOUBLE_PLANT) {
			int m = stack.getMetadata();
			return m != BlockDoublePlant.EnumPlantType.GRASS.getMeta() && m != BlockDoublePlant.EnumPlantType.FERN.getMeta();
		}

		return b == Blocks.RED_FLOWER || b == Blocks.YELLOW_FLOWER || AeroBlocks.beeFlowers().contains(b);
	}

	public EntityAgeable createChild(EntityAgeable ageable) {
		return new EntityBee(this.world);
	}

	// ------------------------------------------------------------ state

	private boolean getBeeFlag(int flag) {
		return (((Byte) this.dataManager.get(FLAGS)).byteValue() & flag) != 0;
	}

	private void setBeeFlag(int flag, boolean value) {
		byte b = ((Byte) this.dataManager.get(FLAGS)).byteValue();
		this.dataManager.set(FLAGS, Byte.valueOf((byte) (value ? b | flag : b & ~flag)));
	}

	public boolean hasNectar() {
		return this.getBeeFlag(FLAG_HAS_NECTAR);
	}

	public void setHasNectar(boolean value) {
		if (value) {
			this.ticksWithoutNectarSinceExitingHive = 0;
		}

		this.setBeeFlag(FLAG_HAS_NECTAR, value);
	}

	public boolean hasStung() {
		return this.getBeeFlag(FLAG_HAS_STUNG);
	}

	private void setHasStung(boolean value) {
		this.setBeeFlag(FLAG_HAS_STUNG, value);
	}

	private boolean isRolling() {
		return this.getBeeFlag(FLAG_ROLL);
	}

	public boolean isAngry() {
		return ((Integer) this.dataManager.get(ANGER_TIME)).intValue() > 0;
	}

	/** Stay angry at this player (or mob) for 20-39 seconds, like 1.20. */
	public void startAngerAt(@Nullable EntityLivingBase target) {
		this.dataManager.set(ANGER_TIME, Integer.valueOf(400 + this.rand.nextInt(380)));

		if (target != null) {
			this.angryAt = target.getUniqueID();
			this.setAttackTarget(target);
			this.setRevengeTarget(target);
		}
	}

	/** A bee that gets a target (hit, or called by another bee) gets angry at it, like 1.20's neutral mobs. */
	public void setAttackTarget(@Nullable EntityLivingBase target) {
		super.setAttackTarget(target);

		if (target != null && !this.world.isRemote && !this.hasStung() && !this.isAngry()
				&& !(target instanceof EntityPlayer && (((EntityPlayer) target).capabilities.isCreativeMode
						|| ((EntityPlayer) target).isSpectator()))) {
			this.dataManager.set(ANGER_TIME, Integer.valueOf(400 + this.rand.nextInt(380)));
			this.angryAt = target.getUniqueID();
		}
	}

	/** Aero Client (Minecraft 1.20): for AeroNeutralMobs. */
	public boolean aeroIsAngryAt(net.minecraft.entity.player.EntityPlayer player) {
		return this.isAngry() && player.getUniqueID().equals(this.angryAt);
	}

	public void aeroForgive() {
		this.stopBeingAngry();
	}

	private void stopBeingAngry() {
		this.dataManager.set(ANGER_TIME, Integer.valueOf(0));
		this.angryAt = null;
		this.setAttackTarget((EntityLivingBase) null);
		this.setRevengeTarget((EntityLivingBase) null);
	}

	/** 0..1, how far it is turned over (it rolls when it's about to sting). */
	public float getRollAmount(float partialTicks) {
		return this.rollAmountO + (this.rollAmount - this.rollAmountO) * partialTicks;
	}

	@Nullable
	public BlockPos getHivePos() {
		return this.hivePos;
	}

	public void setHivePos(@Nullable BlockPos pos) {
		this.hivePos = pos;
	}

	public boolean hasHive() {
		return this.hivePos != null;
	}

	/** Released from its hive: stay out for a while (1.20's setStayOutOfHiveCountdown). */
	public void setStayOutOfHiveCountdown(int ticks) {
		this.stayOutOfHiveCountdown = ticks;
	}

	/** Called by the hive when the bee comes out after delivering its nectar. */
	public void dropOffNectar() {
		this.setHasNectar(false);
		this.numCropsGrownSincePollination = 0;
	}

	private boolean isTiredOfLookingForNectar() {
		return this.ticksWithoutNectarSinceExitingHive > TICKS_WITHOUT_NECTAR_BEFORE_GOING_HOME;
	}

	/** 1.20's wantsToEnterHive. */
	boolean wantsToEnterHive() {
		if (this.stayOutOfHiveCountdown <= 0 && !this.pollinateGoal.isPollinating() && !this.hasStung()
				&& this.getAttackTarget() == null) {
			boolean go = this.isTiredOfLookingForNectar() || this.world.isRaining() || !this.world.isDaytime()
					|| this.hasNectar();
			return go && !this.isHiveNearFire();
		}

		return false;
	}

	private boolean isHiveNearFire() {
		if (this.hivePos == null) {
			return false;
		}

		TileEntity te = this.world.getTileEntity(this.hivePos);
		return te instanceof TileEntityBeehive && ((TileEntityBeehive) te).isFireNearby();
	}

	boolean isHiveValid() {
		if (this.hivePos == null) {
			return false;
		}

		TileEntity te = this.world.getTileEntity(this.hivePos);
		return te instanceof TileEntityBeehive;
	}

	private boolean closerThan(BlockPos pos, double dist) {
		return pos != null && this.getDistanceSq(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) < dist * dist;
	}

	// ------------------------------------------------------------ ticking

	public void onUpdate() {
		super.onUpdate();
		this.setNoGravity(true);

		if (this.hasNectar() && this.numCropsGrownSincePollination < MAX_CROPS_GROWABLE
				&& this.rand.nextFloat() < 0.05F) {
			// pollen falling from a bee with nectar (1.20's falling_nectar particle)
			for (int i = 0; i < this.rand.nextInt(2) + 1; ++i) {
				this.world.spawnParticle(net.minecraft.util.EnumParticleTypes.FALLING_NECTAR,
						this.posX + (this.rand.nextDouble() - 0.5D) * 0.6D, this.posY + this.height * 0.5D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 0.6D, 0.0D, 0.0D, 0.0D, new int[0]);
			}
		}

		this.rollAmountO = this.rollAmount;

		if (this.isRolling()) {
			this.rollAmount = Math.min(1.0F, this.rollAmount + 0.2F);
		} else {
			this.rollAmount = Math.max(0.0F, this.rollAmount - 0.24F);
		}
	}

	protected void updateAITasks() {
		boolean wet = this.isInWater();

		if (wet) {
			++this.underWaterTicks;
		} else {
			this.underWaterTicks = 0;
		}

		if (this.underWaterTicks > 20) {
			this.attackEntityFrom(DamageSource.drown, 1.0F);
		}

		if (this.hasStung()) {
			++this.timeSinceSting;

			if (this.timeSinceSting % 5 == 0
					&& this.rand.nextInt(MathHelper.clamp(1200 - this.timeSinceSting, 1, 1200)) == 0) {
				this.attackEntityFrom(DamageSource.generic, this.getHealth());
			}
		}

		int anger = ((Integer) this.dataManager.get(ANGER_TIME)).intValue();

		if (anger > 0) {
			EntityLivingBase target = this.getAttackTarget();

			if (target == null || !target.isEntityAlive()) {
				// keep counting down; the target may come back
			}

			this.dataManager.set(ANGER_TIME, Integer.valueOf(anger - 1));

			if (anger - 1 <= 0) {
				this.stopBeingAngry();
			}
		}

		if (!this.hasNectar()) {
			++this.ticksWithoutNectarSinceExitingHive;
		}

		if (this.stayOutOfHiveCountdown > 0) {
			--this.stayOutOfHiveCountdown;
		}

		if (this.remainingCooldownBeforeLocatingNewHive > 0) {
			--this.remainingCooldownBeforeLocatingNewHive;
		}

		if (this.remainingCooldownBeforeLocatingNewFlower > 0) {
			--this.remainingCooldownBeforeLocatingNewFlower;
		}

		EntityLivingBase target = this.getAttackTarget();
		this.setBeeFlag(FLAG_ROLL, this.isAngry() && !this.hasStung() && target != null
				&& target.getDistanceSqToEntity(this) < 4.0D);

		if (this.ticksExisted % 20 == 0 && !this.isHiveValid()) {
			this.hivePos = null;
		}

		super.updateAITasks();
	}

	public boolean attackEntityAsMob(Entity entityIn) {
		boolean hit = entityIn.attackEntityFrom(DamageSource.causeMobDamage(this),
				(float) ((int) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue()));

		if (hit) {
			this.applyEnchantments(this, entityIn);

			if (entityIn instanceof EntityLivingBase) {
				int seconds = 0;

				if (this.world.getDifficulty() == EnumDifficulty.NORMAL) {
					seconds = 10;
				} else if (this.world.getDifficulty() == EnumDifficulty.HARD) {
					seconds = 18;
				}

				if (seconds > 0) {
					((EntityLivingBase) entityIn).addPotionEffect(new PotionEffect(MobEffects.POISON, seconds * 20, 0));
				}
			}

			this.setHasStung(true);
			this.stopBeingAngry();
			this.playSound(AeroSounds.BEE_STING, 1.0F, 1.0F);
		}

		return hit;
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		if (this.isEntityInvulnerable(source)) {
			return false;
		}

		Entity attacker = source.getEntity();

		if (!this.world.isRemote && attacker instanceof EntityLivingBase
				&& !(attacker instanceof EntityPlayer && ((EntityPlayer) attacker).capabilities.isCreativeMode)) {
			this.pollinateGoal.stopPollinating();
			this.startAngerAt((EntityLivingBase) attacker);
		}

		return super.attackEntityFrom(source, amount);
	}

	public void fall(float distance, float damageMultiplier) {
	}

	protected void updateFallState(double y, boolean onGroundIn, IBlockState state, BlockPos pos) {
	}

	protected boolean canTriggerWalking() {
		return false;
	}

	protected boolean canDespawn() {
		return false;
	}

	public boolean isOnLadder() {
		return false;
	}

	// ------------------------------------------------------------ sounds

	@Nullable
	protected SoundEvent getAmbientSound() {
		return null; // the buzzing is a looping sound (BeeFlyingSound)
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.BEE_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.BEE_DEATH;
	}

	protected float getSoundVolume() {
		return 0.4F;
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return null;
	}

	// ------------------------------------------------------------ saving

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);

		if (this.hivePos != null) {
			compound.setTag("HivePos", NBTUtil.createPosTag(this.hivePos));
		}

		if (this.savedFlowerPos != null) {
			compound.setTag("FlowerPos", NBTUtil.createPosTag(this.savedFlowerPos));
		}

		compound.setBoolean("HasNectar", this.hasNectar());
		compound.setBoolean("HasStung", this.hasStung());
		compound.setInteger("TicksSincePollination", this.ticksWithoutNectarSinceExitingHive);
		compound.setInteger("CannotEnterHiveTicks", this.stayOutOfHiveCountdown);
		compound.setInteger("CropsGrownSincePollination", this.numCropsGrownSincePollination);
		compound.setInteger("AngerTime", ((Integer) this.dataManager.get(ANGER_TIME)).intValue());

		if (this.angryAt != null) {
			compound.setUniqueId("AngryAt", this.angryAt);
		}
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		this.hivePos = compound.hasKey("HivePos") ? NBTUtil.getPosFromTag(compound.getCompoundTag("HivePos")) : null;
		this.savedFlowerPos = compound.hasKey("FlowerPos") ? NBTUtil.getPosFromTag(compound.getCompoundTag("FlowerPos"))
				: null;
		super.readEntityFromNBT(compound);
		this.setHasNectar(compound.getBoolean("HasNectar"));
		this.setHasStung(compound.getBoolean("HasStung"));
		this.ticksWithoutNectarSinceExitingHive = compound.getInteger("TicksSincePollination");
		this.stayOutOfHiveCountdown = compound.getInteger("CannotEnterHiveTicks");
		this.numCropsGrownSincePollination = compound.getInteger("CropsGrownSincePollination");
		this.dataManager.set(ANGER_TIME, Integer.valueOf(compound.getInteger("AngerTime")));
		this.angryAt = compound.hasUniqueId("AngryAt") ? compound.getUniqueId("AngryAt") : null;
	}

	// ------------------------------------------------------------ movement

	/** 1.20's FlyingMoveControl(20, hovers in place): flies straight to the target, never falls. */
	static class BeeMoveHelper extends EntityMoveHelper {
		BeeMoveHelper(EntityBee bee) {
			super(bee);
		}

		public void onUpdateMoveHelper() {
			if (this.action == EntityMoveHelper.Action.MOVE_TO) {
				this.action = EntityMoveHelper.Action.WAIT;
				this.entity.setNoGravity(true);
				double d0 = this.posX - this.entity.posX;
				double d1 = this.posY - this.entity.posY;
				double d2 = this.posZ - this.entity.posZ;
				double d3 = d0 * d0 + d1 * d1 + d2 * d2;

				if (d3 < 2.500000277905201E-7D) {
					this.entity.setMoveForward(0.0F);
					this.entity.func_191989_p(0.0F);
					return;
				}

				float f = (float) (MathHelper.atan2(d2, d0) * (180D / Math.PI)) - 90.0F;
				this.entity.rotationYaw = this.limitAngle(this.entity.rotationYaw, f, 90.0F);
				float f1 = this.entity.onGround
						? (float) (this.speed
								* this.entity.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue())
						: (float) (this.speed * this.entity.getEntityAttribute(SharedMonsterAttributes.field_193334_e)
								.getAttributeValue());
				this.entity.setAIMoveSpeed(f1);
				double d4 = (double) MathHelper.sqrt(d0 * d0 + d2 * d2);

				if (Math.abs(d1) > 1.0E-5D || Math.abs(d4) > 1.0E-5D) {
					float f2 = (float) (-(MathHelper.atan2(d1, d4) * (180D / Math.PI)));
					this.entity.rotationPitch = this.limitAngle(this.entity.rotationPitch, f2, 20.0F);
					this.entity.setMoveForward(d1 > 0.0D ? f1 : -f1);
				}
			} else {
				this.entity.setMoveForward(0.0F);
				this.entity.func_191989_p(0.0F);
			}
		}
	}

	/** A random spot to hover at, 1-3 blocks over the ground, roughly towards (dx, dz). */
	@Nullable
	Vec3d findHoverPos(int horizontal, int vertical, double dx, double dz) {
		for (int attempt = 0; attempt < 10; ++attempt) {
			double angle = MathHelper.atan2(dz, dx) + (this.rand.nextDouble() - 0.5D) * Math.PI;
			double dist = 2.0D + this.rand.nextDouble() * (horizontal - 2);
			int x = MathHelper.floor(this.posX + Math.cos(angle) * dist);
			int z = MathHelper.floor(this.posZ + Math.sin(angle) * dist);
			int y = MathHelper.floor(this.posY) + this.rand.nextInt(2 * vertical + 1) - vertical;
			BlockPos p = new BlockPos(x, y, z);

			if (!this.world.isBlockLoaded(p)) {
				continue;
			}

			// drop to the ground below, then rise 1-3 blocks over it (1.20's HoverRandomPos)
			int down = 0;

			while (down < vertical && p.getY() > 1 && this.world.isAirBlock(p.down())) {
				p = p.down();
				++down;
			}

			p = p.up(1 + this.rand.nextInt(3));

			if (this.world.isAirBlock(p) && this.world.isAirBlock(p.up())) {
				return new Vec3d(p.getX() + 0.5D, p.getY() + 0.1D, p.getZ() + 0.5D);
			}
		}

		return null;
	}

	// ------------------------------------------------------------ goals

	/**
	 * Follows a player holding a flower (1.20's TemptGoal). Vanilla 1.12's
	 * tempt goal only works for walking mobs, so the bee has its own.
	 */
	class TemptGoal extends EntityAIBase {
		private EntityPlayer player;
		private int delay;
		private final Set<Item> items = temptItems();

		TemptGoal() {
			this.setMutexBits(3);
		}

		private boolean holdsFlower(EntityPlayer p) {
			ItemStack main = p.getHeldItemMainhand(), off = p.getHeldItemOffhand();
			return this.items.contains(main.getItem()) && EntityBee.this.isBreedingItem(main)
					|| this.items.contains(off.getItem()) && EntityBee.this.isBreedingItem(off);
		}

		public boolean shouldExecute() {
			if (this.delay > 0) {
				--this.delay;
				return false;
			}

			this.player = EntityBee.this.world.getClosestPlayerToEntity(EntityBee.this, 10.0D);
			return this.player != null && !this.player.isSpectator() && this.holdsFlower(this.player);
		}

		public boolean continueExecuting() {
			return this.player != null && this.player.isEntityAlive() && this.holdsFlower(this.player)
					&& EntityBee.this.getDistanceSqToEntity(this.player) < 100.0D;
		}

		public void resetTask() {
			this.player = null;
			EntityBee.this.navigator.clearPathEntity();
			this.delay = 100;
		}

		public void updateTask() {
			EntityBee.this.getLookHelper().setLookPositionWithEntity(this.player, 30.0F, 30.0F);

			if (EntityBee.this.getDistanceSqToEntity(this.player) < 6.25D) {
				EntityBee.this.navigator.clearPathEntity();
			} else {
				EntityBee.this.navigator.tryMoveToEntityLiving(this.player, 1.25D);
			}
		}
	}

	/** Flies around, back towards home when it's more than 22 blocks away (1.20's BeeWanderGoal). */
	class WanderGoal extends EntityAIBase {
		WanderGoal() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			return EntityBee.this.navigator.noPath() && EntityBee.this.rand.nextInt(10) == 0;
		}

		public boolean continueExecuting() {
			return !EntityBee.this.navigator.noPath();
		}

		public void startExecuting() {
			EntityBee bee = EntityBee.this;
			double dx, dz;

			if (bee.isHiveValid() && !bee.closerThan(bee.hivePos, 22.0D)) {
				dx = bee.hivePos.getX() + 0.5D - bee.posX;
				dz = bee.hivePos.getZ() + 0.5D - bee.posZ;
			} else {
				Vec3d look = bee.getLook(0.0F);
				dx = look.xCoord;
				dz = look.zCoord;
			}

			Vec3d to = bee.findHoverPos(8, 4, dx, dz);

			if (to != null) {
				bee.navigator.tryMoveToXYZ(to.xCoord, to.yCoord, to.zCoord, 1.0D);
			}
		}
	}

	/** 1.20's BeePollinateGoal: find a flower within 5 blocks, hover over it ~20 s, get nectar. */
	class PollinateGoal extends EntityAIBase {
		private int successfulPollinatingTicks;
		private int lastSoundPlayedTick;
		private boolean pollinating;
		@Nullable
		private Vec3d hoverPos;
		private int pollinatingTicks;

		PollinateGoal() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			EntityBee bee = EntityBee.this;

			if (bee.remainingCooldownBeforeLocatingNewFlower > 0 || bee.hasNectar() || bee.world.isRaining()
					|| bee.isAngry()) {
				return false;
			}

			BlockPos flower = this.findFlower();

			if (flower != null) {
				bee.savedFlowerPos = flower;
				bee.navigator.tryMoveToXYZ(flower.getX() + 0.5D, flower.getY() + 0.5D, flower.getZ() + 0.5D, 1.2D);
				return true;
			}

			bee.remainingCooldownBeforeLocatingNewFlower = 20 + bee.rand.nextInt(41);
			return false;
		}

		public boolean continueExecuting() {
			EntityBee bee = EntityBee.this;

			if (!this.pollinating || bee.savedFlowerPos == null || bee.world.isRaining() || bee.isAngry()) {
				return false;
			}

			if (this.successfulPollinatingTicks > 400) {
				return bee.rand.nextFloat() >= 0.2F;
			}

			if (bee.ticksExisted % 20 == 0 && !isFlower(bee.world.getBlockState(bee.savedFlowerPos))) {
				bee.savedFlowerPos = null;
				return false;
			}

			return true;
		}

		boolean isPollinating() {
			return this.pollinating;
		}

		void stopPollinating() {
			this.pollinating = false;
		}

		public void startExecuting() {
			this.successfulPollinatingTicks = 0;
			this.pollinatingTicks = 0;
			this.lastSoundPlayedTick = 0;
			this.hoverPos = null;
			this.pollinating = true;
			EntityBee.this.ticksWithoutNectarSinceExitingHive = 0;
		}

		public void resetTask() {
			EntityBee bee = EntityBee.this;

			if (this.successfulPollinatingTicks > 400) {
				bee.setHasNectar(true);
			}

			this.pollinating = false;
			bee.navigator.clearPathEntity();
			bee.remainingCooldownBeforeLocatingNewFlower = 200;
		}

		public void updateTask() {
			EntityBee bee = EntityBee.this;
			++this.pollinatingTicks;

			if (this.pollinatingTicks > 600 || bee.savedFlowerPos == null) {
				bee.savedFlowerPos = null;
				this.pollinating = false;
				return;
			}

			Vec3d top = new Vec3d(bee.savedFlowerPos.getX() + 0.5D, bee.savedFlowerPos.getY() + 0.6D,
					bee.savedFlowerPos.getZ() + 0.5D);

			if (top.distanceTo(bee.getPositionVector()) > 1.0D) {
				this.hoverPos = top;
				this.setWantedPos();
				return;
			}

			if (this.hoverPos == null) {
				this.hoverPos = top;
			}

			boolean there = bee.getPositionVector().distanceTo(this.hoverPos) <= 0.1D;
			boolean move = true;

			if (there) {
				if (bee.rand.nextInt(25) == 0) {
					this.hoverPos = new Vec3d(top.xCoord + this.offset(), top.yCoord, top.zCoord + this.offset());
					bee.navigator.clearPathEntity();
				} else {
					move = false;
				}

				bee.getLookHelper().setLookPosition(top.xCoord, top.yCoord, top.zCoord, 10.0F, 10.0F);
			}

			if (move) {
				this.setWantedPos();
			}

			++this.successfulPollinatingTicks;

			if (bee.rand.nextFloat() < 0.05F && this.successfulPollinatingTicks > this.lastSoundPlayedTick + 60) {
				this.lastSoundPlayedTick = this.successfulPollinatingTicks;
				bee.playSound(AeroSounds.BEE_POLLINATE, 1.0F, 1.0F);
			}
		}

		private void setWantedPos() {
			EntityBee.this.getMoveHelper().setMoveTo(this.hoverPos.xCoord, this.hoverPos.yCoord, this.hoverPos.zCoord,
					0.35D);
		}

		private double offset() {
			return (EntityBee.this.rand.nextFloat() * 2.0F - 1.0F) * 0.33333334D;
		}

		@Nullable
		private BlockPos findFlower() {
			EntityBee bee = EntityBee.this;
			BlockPos me = new BlockPos(bee);
			BlockPos best = null;
			double bestDist = Double.MAX_VALUE;

			for (int dx = -5; dx <= 5; ++dx) {
				for (int dy = -5; dy <= 5; ++dy) {
					for (int dz = -5; dz <= 5; ++dz) {
						BlockPos p = me.add(dx, dy, dz);
						IBlockState s = bee.world.getBlockState(p);

						if (isFlower(s)) {
							if (s.getBlock() == Blocks.DOUBLE_PLANT
									&& s.getValue(BlockDoublePlant.HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) {
								continue;
							}

							double d = p.distanceSq(me);

							if (d < bestDist) {
								bestDist = d;
								best = p;
							}
						}
					}
				}
			}

			return best;
		}
	}

	/** 1.20's BeeEnterHiveGoal: right next to home and wanting in: go in. */
	class EnterHiveGoal extends EntityAIBase {
		public boolean shouldExecute() {
			EntityBee bee = EntityBee.this;

			if (bee.hivePos != null && bee.wantsToEnterHive() && bee.closerThan(bee.hivePos, 2.0D)) {
				TileEntity te = bee.world.getTileEntity(bee.hivePos);

				if (te instanceof TileEntityBeehive) {
					if (!((TileEntityBeehive) te).isFull()) {
						return true;
					}

					bee.hivePos = null; // full: look for another one
				}
			}

			return false;
		}

		public boolean continueExecuting() {
			return false;
		}

		public void startExecuting() {
			EntityBee bee = EntityBee.this;
			TileEntity te = bee.world.getTileEntity(bee.hivePos);

			if (te instanceof TileEntityBeehive) {
				((TileEntityBeehive) te).addOccupant(bee, bee.hasNectar());
			}
		}
	}

	/** 1.20's BeeLocateHiveGoal: no home yet? the closest hive or nest within 20 blocks with room. */
	class LocateHiveGoal extends EntityAIBase {
		public boolean shouldExecute() {
			EntityBee bee = EntityBee.this;
			return bee.remainingCooldownBeforeLocatingNewHive == 0 && !bee.hasHive() && bee.wantsToEnterHive();
		}

		public boolean continueExecuting() {
			return false;
		}

		public void startExecuting() {
			EntityBee bee = EntityBee.this;
			bee.remainingCooldownBeforeLocatingNewHive = 200;
			BlockPos best = null;
			double bestDist = 400.0D;

			for (TileEntity te : bee.world.loadedTileEntityList) {
				if (te instanceof TileEntityBeehive && !te.isInvalid() && !((TileEntityBeehive) te).isFull()) {
					double d = bee.getDistanceSq(te.getPos().getX() + 0.5D, te.getPos().getY() + 0.5D,
							te.getPos().getZ() + 0.5D);

					if (d < bestDist && !((TileEntityBeehive) te).isFireNearby()) {
						bestDist = d;
						best = te.getPos();
					}
				}
			}

			if (best != null) {
				bee.hivePos = best;
			}
		}
	}

	/** 1.20's BeeGoToHiveGoal: fly to the front of home. */
	class GoToHiveGoal extends EntityAIBase {
		private int travellingTicks;

		GoToHiveGoal() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			EntityBee bee = EntityBee.this;
			return bee.hivePos != null && bee.wantsToEnterHive() && !bee.closerThan(bee.hivePos, 2.0D)
					&& bee.world.getBlockState(bee.hivePos).getBlock() instanceof BlockBeehive;
		}

		public boolean continueExecuting() {
			return this.shouldExecute();
		}

		public void startExecuting() {
			this.travellingTicks = 0;
		}

		public void resetTask() {
			this.travellingTicks = 0;
			EntityBee.this.navigator.clearPathEntity();
		}

		public void updateTask() {
			EntityBee bee = EntityBee.this;

			if (bee.hivePos == null) {
				return;
			}

			++this.travellingTicks;

			if (this.travellingTicks > 600) {
				bee.hivePos = null; // couldn't get there: forget it (1.20 blacklists it)
				return;
			}

			if (bee.navigator.noPath() || this.travellingTicks % 40 == 0) {
				BlockPos front = bee.hivePos.offset(
						(net.minecraft.util.EnumFacing) bee.world.getBlockState(bee.hivePos).getValue(BlockBeehive.FACING));

				if (bee.closerThan(bee.hivePos, 16.0D)) {
					if (!bee.navigator.tryMoveToXYZ(front.getX() + 0.5D, front.getY() + 0.5D, front.getZ() + 0.5D, 1.0D)) {
						bee.getMoveHelper().setMoveTo(front.getX() + 0.5D, front.getY() + 0.5D, front.getZ() + 0.5D, 1.0D);
					}
				} else {
					// far away: head that way a bit at a time
					Vec3d to = bee.findHoverPos(8, 3, bee.hivePos.getX() - bee.posX, bee.hivePos.getZ() - bee.posZ);

					if (to != null) {
						bee.navigator.tryMoveToXYZ(to.xCoord, to.yCoord, to.zCoord, 1.0D);
					}
				}
			}
		}
	}

	/** 1.20's BeeGrowCropGoal: a bee with nectar makes the crops it flies over grow, up to 10. */
	class GrowCropGoal extends EntityAIBase {
		public boolean shouldExecute() {
			EntityBee bee = EntityBee.this;
			return bee.numCropsGrownSincePollination < MAX_CROPS_GROWABLE && bee.rand.nextFloat() >= 0.3F
					&& bee.hasNectar() && bee.isHiveValid();
		}

		public boolean continueExecuting() {
			return this.shouldExecute();
		}

		public void updateTask() {
			EntityBee bee = EntityBee.this;

			if (bee.rand.nextInt(30) != 0) {
				return;
			}

			for (int i = 1; i <= 2; ++i) {
				BlockPos p = new BlockPos(bee).down(i);
				IBlockState s = bee.world.getBlockState(p);
				Block b = s.getBlock();
				IBlockState grown = null;

				if (b instanceof BlockCrops) {
					BlockCrops crops = (BlockCrops) b;

					if (!crops.isMaxAge(s)) {
						grown = crops.withAge(crops.getMetaFromState(s) + 1);
					}
				} else if (b instanceof BlockStem) {
					int age = ((Integer) s.getValue(BlockStem.AGE)).intValue();

					if (age < 7) {
						grown = s.withProperty(BlockStem.AGE, Integer.valueOf(age + 1));
					}
				}

				if (grown != null) {
					bee.world.playEvent(2005, p, 0);
					bee.world.setBlockState(p, grown);
					++bee.numCropsGrownSincePollination;
					return;
				}
			}
		}
	}

	/** Attacks while angry and it still has its stinger. */
	static class AttackGoal extends EntityAIAttackMelee {
		private final EntityBee bee;

		AttackGoal(EntityBee bee) {
			super(bee, 1.4D, true);
			this.bee = bee;
		}

		public boolean shouldExecute() {
			return super.shouldExecute() && this.bee.isAngry() && !this.bee.hasStung();
		}

		public boolean continueExecuting() {
			return super.continueExecuting() && this.bee.isAngry() && !this.bee.hasStung();
		}
	}

	/** Goes after the player (or mob) it's angry at (1.20's BeeBecomeAngryTargetGoal). */
	static class AngryAtGoal extends EntityAITarget {
		private final EntityBee bee;

		AngryAtGoal(EntityBee bee) {
			super(bee, false);
			this.bee = bee;
		}

		public boolean shouldExecute() {
			if (!this.bee.isAngry() || this.bee.hasStung() || this.bee.angryAt == null) {
				return false;
			}

			for (EntityPlayer p : this.bee.world.playerEntities) {
				if (p.getUniqueID().equals(this.bee.angryAt) && p.isEntityAlive() && !p.capabilities.isCreativeMode
						&& !p.isSpectator() && p.getDistanceSqToEntity(this.bee) < 48.0D * 48.0D) {
					this.target = p;
					return true;
				}
			}

			return false;
		}

		public void startExecuting() {
			this.taskOwner.setAttackTarget(this.target);
			super.startExecuting();
		}

	}
}
