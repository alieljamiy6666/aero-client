package net.minecraft.entity.passive;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.block.BlockJukebox;
import net.minecraft.block.BlockNote;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWaterFlying;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.EntityFlyHelper;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateFlying;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the allay. Hand it an item and it collects
 * more of that item (matching potions too) within 32 blocks and brings them to
 * you, or, for 30 seconds after it hears a note block, to that note block. It
 * stays close to you, never hurts from your hits, heals itself, takes no fall
 * damage and flies. A jukebox playing within 10 blocks makes it dance, and a
 * dancing allay given an amethyst shard duplicates (every 5 minutes). Allays
 * wait in pillager outposts' cages and woodland mansions.
 */
public class EntityAllay extends EntityCreature implements IAnimals {
	private static final DataParameter<Boolean> DANCING = EntityDataManager.<Boolean>createKey(12, DataSerializers.BOOLEAN);
	private static final DataParameter<Boolean> CAN_DUPLICATE = EntityDataManager.<Boolean>createKey(13, DataSerializers.BOOLEAN);
	public static final int DUPLICATION_COOLDOWN = 6000;

	private final InventoryBasic inventory = new InventoryBasic("Items", false, 1);
	@Nullable
	public EaglercraftUUID likedPlayer;
	@Nullable
	public BlockPos likedNoteblock;
	public long likedNoteblockUntil;
	@Nullable
	private BlockPos jukebox;
	private long pickupCooldownUntil;
	public long duplicationCooldown;
	private float holdingO, holding, danceTicks, spinO, spin;

	public EntityAllay(World worldIn) {
		super(worldIn);
		this.setSize(0.35F, 0.6F);
		this.moveHelper = new EntityFlyHelper(this);
		this.setCanPickUpLoot(true);
		this.setNoGravity(true);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 2.5D));
		this.tasks.addTask(2, new GoToWantedItem());
		this.tasks.addTask(3, new GiveItemsToTarget());
		this.tasks.addTask(4, new StayCloseToTarget());
		this.tasks.addTask(6, new EntityAIWanderAvoidWaterFlying(this, 1.0D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(DANCING, Boolean.valueOf(false));
		this.dataManager.register(CAN_DUPLICATE, Boolean.valueOf(true));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.field_193334_e);
		this.getEntityAttribute(SharedMonsterAttributes.field_193334_e).setBaseValue(0.1D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.1D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48.0D);
	}

	protected PathNavigate getNewNavigator(World worldIn) {
		PathNavigateFlying nav = new PathNavigateFlying(this, worldIn);
		nav.func_192879_a(false);
		nav.func_192877_c(true);
		nav.func_192878_b(true);
		return nav;
	}

	public float getEyeHeight() {
		return this.height * 0.6F;
	}

	public void fall(float distance, float damageMultiplier) {
	}

	/**
	 * 1.20's Allay.travel: in the air it moves at its own (flying) speed.
	 * (1.12 would use the tiny "jump movement" factor in the air, which
	 * makes a flying mob crawl.)
	 */
	public void func_191986_a(float strafe, float vertical, float forward) {
		if (this.isServerWorld() || this.canPassengerSteer()) {
			if (this.isInWater()) {
				this.func_191958_b(strafe, vertical, forward, 0.02F);
				this.moveEntity(net.minecraft.entity.MoverType.SELF, this.motionX, this.motionY, this.motionZ);
				this.motionX *= 0.800000011920929D;
				this.motionY *= 0.800000011920929D;
				this.motionZ *= 0.800000011920929D;
			} else if (this.isInLava()) {
				this.func_191958_b(strafe, vertical, forward, 0.02F);
				this.moveEntity(net.minecraft.entity.MoverType.SELF, this.motionX, this.motionY, this.motionZ);
				this.motionX *= 0.5D;
				this.motionY *= 0.5D;
				this.motionZ *= 0.5D;
			} else {
				this.func_191958_b(strafe, vertical, forward, this.getAIMoveSpeed());
				this.moveEntity(net.minecraft.entity.MoverType.SELF, this.motionX, this.motionY, this.motionZ);
				this.motionX *= 0.9100000262260437D;
				this.motionY *= 0.9100000262260437D;
				this.motionZ *= 0.9100000262260437D;
			}
		}

		this.prevLimbSwingAmount = this.limbSwingAmount;
		double d1 = this.posX - this.prevPosX;
		double d0 = this.posZ - this.prevPosZ;
		float f2 = Math.min(MathHelper.sqrt(d1 * d1 + d0 * d0) * 4.0F, 1.0F);
		this.limbSwingAmount += (f2 - this.limbSwingAmount) * 0.4F;
		this.limbSwing += this.limbSwingAmount;
	}

	protected void updateFallState(double y, boolean onGroundIn, net.minecraft.block.state.IBlockState state, BlockPos pos) {
	}

	protected boolean canDespawn() {
		return false;
	}

	public InventoryBasic getInventory() {
		return this.inventory;
	}

	public boolean isDancing() {
		return this.dataManager.get(DANCING).booleanValue();
	}

	public void setDancing(boolean b) {
		if (!this.world.isRemote) {
			this.dataManager.set(DANCING, Boolean.valueOf(b));
		}
	}

	public boolean canDuplicate() {
		return this.dataManager.get(CAN_DUPLICATE).booleanValue();
	}

	public boolean hasItemInHand() {
		return !this.getHeldItemMainhand().func_190926_b();
	}

	public boolean hasItemInInventory() {
		return !this.inventory.getStackInSlot(0).func_190926_b();
	}

	// ---- animation (client)

	public float getHoldingItemAnimationProgress(float pt) {
		return (this.holdingO + (this.holding - this.holdingO) * pt) / 5.0F;
	}

	public boolean isSpinning() {
		return this.danceTicks % 55.0F < 15.0F;
	}

	public float getSpinningProgress(float pt) {
		return (this.spinO + (this.spin - this.spinO) * pt) / 15.0F;
	}

	public void onUpdate() {
		super.onUpdate();

		if (this.world.isRemote) {
			this.holdingO = this.holding;
			this.holding = MathHelper.clamp(this.holding + (this.hasItemInHand() ? 1.0F : -1.0F), 0.0F, 5.0F);

			if (this.isDancing()) {
				++this.danceTicks;
				this.spinO = this.spin;
				this.spin = MathHelper.clamp(this.spin + (this.isSpinning() ? 1.0F : -1.0F), 0.0F, 15.0F);
			} else {
				this.danceTicks = this.spin = this.spinO = 0.0F;
			}
		} else if (this.getAITarget() != null && this.ticksExisted - this.getRevengeTimer() < 100) {
			this.setDancing(false); // (panicking)
		}
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (this.world.isRemote) {
			return;
		}

		if (this.isEntityAlive() && this.ticksExisted % 10 == 0) {
			this.heal(1.0F);
		}

		if (this.isDancing() && this.ticksExisted % 20 == 0 && this.shouldStopDancing()) {
			this.setDancing(false);
			this.jukebox = null;
		}

		if (this.duplicationCooldown > 0L) {
			--this.duplicationCooldown;
		}

		this.dataManager.set(CAN_DUPLICATE, Boolean.valueOf(this.duplicationCooldown == 0L));

		// picking up (1.20's reach: a block all round)
		if (this.isEntityAlive() && this.world.getGameRules().getBoolean("mobGriefing")) {
			for (EntityItem e : this.world.getEntitiesWithinAABB(EntityItem.class, this.getEntityBoundingBox().expandXyz(1.0D))) {
				if (!e.isDead && !e.getEntityItem().func_190926_b() && !e.cannotPickup() && this.wantsToPickUp(e.getEntityItem())) {
					this.pickUp(e);
				}
			}
		}
	}

	private boolean shouldStopDancing() {
		return this.jukebox == null || this.jukebox.distanceSqToCenter(this.posX, this.posY, this.posZ) > 100.0D
				|| !(this.world.getBlockState(this.jukebox).getBlock() instanceof BlockJukebox)
				|| !this.world.getBlockState(this.jukebox).getValue(BlockJukebox.HAS_RECORD).booleanValue();
	}

	// ---- picking up and giving

	/** 1.20's Allay.wantsToPickUp: the same item as the one it holds (same potion too), with room for it. */
	public boolean wantsToPickUp(ItemStack stack) {
		ItemStack held = this.getHeldItemMainhand();

		if (held.func_190926_b() || this.world.getTotalWorldTime() < this.pickupCooldownUntil
				|| !this.world.getGameRules().getBoolean("mobGriefing")) {
			return false;
		}

		ItemStack slot = this.inventory.getStackInSlot(0);
		boolean room = slot.func_190926_b() || ItemStack.areItemsEqual(slot, stack) && ItemStack.areItemStackTagsEqual(slot, stack)
				&& slot.func_190916_E() < slot.getMaxStackSize();
		return room && held.getItem() == stack.getItem() && (!held.getHasSubtypes() || held.getMetadata() == stack.getMetadata())
				&& PotionUtils.getPotionFromItem(held) == PotionUtils.getPotionFromItem(stack);
	}

	private void pickUp(EntityItem e) {
		ItemStack left = this.inventory.addItem(e.getEntityItem());
		this.onItemPickup(e, e.getEntityItem().func_190916_E() - left.func_190916_E());

		if (left.func_190926_b()) {
			e.setDead();
		} else {
			e.getEntityItem().func_190920_e(left.func_190916_E());
		}
	}

	protected void updateEquipmentIfNeeded(EntityItem itemEntity) {
		// (picked up in onLivingUpdate: the held item is only its example)
	}

	/** Where it brings the items: its liked note block (30 s after hearing it), else its player. */
	@Nullable
	public Vec3d depositPosition() {
		if (this.likedNoteblock != null) {
			if (this.world.getTotalWorldTime() < this.likedNoteblockUntil
					&& this.world.getBlockState(this.likedNoteblock).getBlock() instanceof BlockNote) {
				return new Vec3d(this.likedNoteblock.getX() + 0.5D, this.likedNoteblock.getY() + 1.5D, this.likedNoteblock.getZ() + 0.5D);
			}

			this.likedNoteblock = null;
		}

		EntityPlayer p = this.likedPlayer();
		return p != null ? new Vec3d(p.posX, p.posY + 1.0D, p.posZ) : null;
	}

	@Nullable
	public EntityPlayer likedPlayer() {
		if (this.likedPlayer == null) {
			return null;
		}

		EntityPlayer p = this.world.getPlayerEntityByUUID(this.likedPlayer);
		return p != null && p.isEntityAlive() && !p.isSpectator() ? p : null;
	}

	/** Throws what it carries towards a spot (1.20's BehaviorUtils.throwItem). */
	private void throwItems(Vec3d target) {
		ItemStack s = this.inventory.removeStackFromSlot(0);

		if (s.func_190926_b()) {
			return;
		}

		EntityItem e = new EntityItem(this.world, this.posX, this.posY + this.getEyeHeight() - 0.3D, this.posZ, s);
		double dx = target.xCoord - this.posX, dy = target.yCoord - e.posY, dz = target.zCoord - this.posZ;
		double d = Math.sqrt(dx * dx + dy * dy + dz * dz);

		if (d > 0.0D) {
			e.motionX = dx / d * 0.3D;
			e.motionY = dy / d * 0.3D + 0.1D;
			e.motionZ = dz / d * 0.3D;
		}

		e.setDefaultPickupDelay();
		// Aero Client (Minecraft 1.20): for its advancements (thrown_item_picked_up_by_player, allay_drop_item_on_block)
		e.aeroThrownByAllay = true;
		boolean toNoteBlock = this.likedNoteblock != null && target.xCoord == this.likedNoteblock.getX() + 0.5D
				&& target.zCoord == this.likedNoteblock.getZ() + 0.5D;

		if (toNoteBlock && s.getItem() == net.minecraft.init.Items.CAKE) {
			net.minecraft.advancements.critereon.AeroEventTrigger.fire(this.likedPlayer(), "husbandry/allay_deliver_cake_to_note_block");
		}

		this.world.spawnEntityInWorld(e);
		this.playSound(AeroSounds.ALLAY_ITEM_THROWN, 1.0F, 1.0F);
		this.pickupCooldownUntil = this.world.getTotalWorldTime() + 60L;
	}

	// ---- note blocks, jukeboxes

	/** A note block played: allays within 16 blocks like it for 30 seconds (one note block at a time). */
	public static void hearNoteblock(World world, BlockPos pos) {
		if (world.isRemote) {
			return;
		}

		for (EntityAllay a : world.getEntitiesWithinAABB(EntityAllay.class, new AxisAlignedBB(pos).expandXyz(16.0D))) {
			if (!a.isAIDisabled() && (a.likedNoteblock == null || a.likedNoteblock.equals(pos)
					|| a.world.getTotalWorldTime() >= a.likedNoteblockUntil)) {
				a.likedNoteblock = pos;
				a.likedNoteblockUntil = world.getTotalWorldTime() + 600L;
			}
		}
	}

	/** A jukebox started (or stopped) playing: allays within 10 blocks dance. */
	public static void hearJukebox(World world, BlockPos pos, boolean playing) {
		if (world.isRemote) {
			return;
		}

		for (EntityAllay a : world.getEntitiesWithinAABB(EntityAllay.class, new AxisAlignedBB(pos).expandXyz(10.0D))) {
			if (playing) {
				a.jukebox = pos;
				a.setDancing(true);
			} else if (pos.equals(a.jukebox)) {
				a.jukebox = null;
				a.setDancing(false);
			}
		}
	}

	// ---- hands

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);
		ItemStack held = this.getHeldItemMainhand();

		if (this.isDancing() && stack.getItem() == AeroItems.AMETHYST_SHARD && this.canDuplicate()) {
			if (!this.world.isRemote) {
				this.duplicate();
				this.world.setEntityState(this, (byte) 18);
				this.world.playSound(null, this.posX, this.posY, this.posZ, AeroSounds.AMETHYST_BLOCK_CHIME, SoundCategory.NEUTRAL, 2.0F, 1.0F);

				if (!player.capabilities.isCreativeMode) {
					stack.func_190918_g(1);
				}
			}

			return true;
		} else if (held.func_190926_b() && !stack.func_190926_b()) {
			if (!this.world.isRemote) {
				ItemStack one = stack.copy();
				one.func_190920_e(1);
				this.setHeldItem(EnumHand.MAIN_HAND, one);

				if (!player.capabilities.isCreativeMode) {
					stack.func_190918_g(1);
				}

				this.world.playSound(null, this.posX, this.posY, this.posZ, AeroSounds.ALLAY_ITEM_GIVEN, SoundCategory.NEUTRAL, 2.0F, 1.0F);
				this.likedPlayer = player.getUniqueID();
			}

			return true;
		} else if (!held.func_190926_b() && hand == EnumHand.MAIN_HAND && stack.func_190926_b()) {
			if (!this.world.isRemote) {
				this.setHeldItem(EnumHand.MAIN_HAND, ItemStack.field_190927_a);
				this.world.playSound(null, this.posX, this.posY, this.posZ, AeroSounds.ALLAY_ITEM_TAKEN, SoundCategory.NEUTRAL, 2.0F, 1.0F);
				this.swingArm(EnumHand.MAIN_HAND);
				ItemStack carried = this.inventory.removeStackFromSlot(0);

				if (!carried.func_190926_b()) {
					this.entityDropItem(carried, 0.5F);
				}

				this.likedPlayer = null;

				if (!player.inventory.addItemStackToInventory(held)) {
					player.dropItem(held, false);
				}
			}

			return true;
		}

		return super.processInteract(player, hand);
	}

	private void duplicate() {
		EntityAllay a = new EntityAllay(this.world);
		a.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, 0.0F);
		a.enablePersistence();
		a.duplicationCooldown = DUPLICATION_COOLDOWN;
		this.duplicationCooldown = DUPLICATION_COOLDOWN;
		this.world.spawnEntityInWorld(a);
	}

	public void handleStatusUpdate(byte id) {
		if (id == 18) {
			for (int i = 0; i < 3; ++i) {
				this.world.spawnParticle(EnumParticleTypes.HEART, this.posX + (this.rand.nextDouble() - 0.5D) * this.width,
						this.posY + this.rand.nextDouble() * this.height + 0.5D, this.posZ + (this.rand.nextDouble() - 0.5D) * this.width,
						this.rand.nextGaussian() * 0.02D, this.rand.nextGaussian() * 0.02D, this.rand.nextGaussian() * 0.02D);
			}
		} else {
			super.handleStatusUpdate(id);
		}
	}

	/** 1.20: its liked player's hits don't hurt it. */
	public boolean attackEntityFrom(DamageSource source, float amount) {
		Entity e = source.getEntity();

		if (e instanceof EntityPlayer && this.likedPlayer != null && this.likedPlayer.equals(e.getUniqueID())) {
			return false;
		}

		return super.attackEntityFrom(source, amount);
	}

	protected void dropEquipment(boolean wasRecentlyHit, int lootingModifier) {
		super.dropEquipment(wasRecentlyHit, lootingModifier);
		ItemStack s = this.inventory.removeStackFromSlot(0);

		if (!s.func_190926_b()) {
			this.entityDropItem(s, 0.0F);
		}

		ItemStack held = this.getHeldItemMainhand();

		if (!held.func_190926_b()) {
			this.entityDropItem(held, 0.0F);
			this.setHeldItem(EnumHand.MAIN_HAND, ItemStack.field_190927_a);
		}
	}

	/** 1.20: allays glow (lit as if by a block light of 15). */
	public int getBrightnessForRender() {
		int sky = super.getBrightnessForRender() >> 20 & 15;
		return sky << 20 | 15 << 4;
	}

	public boolean canBeLeashedTo(EntityPlayer player) {
		return false;
	}

	// ---- sounds

	protected SoundEvent getAmbientSound() {
		return this.hasItemInHand() ? AeroSounds.ALLAY_AMBIENT_WITH_ITEM : AeroSounds.ALLAY_AMBIENT_WITHOUT_ITEM;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.ALLAY_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.ALLAY_DEATH;
	}

	protected float getSoundVolume() {
		return 0.4F;
	}

	// ---- saving

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		NBTTagList inv = new NBTTagList();
		ItemStack s = this.inventory.getStackInSlot(0);

		if (!s.func_190926_b()) {
			inv.appendTag(s.writeToNBT(new NBTTagCompound()));
		}

		compound.setTag("Inventory", inv);

		if (this.likedPlayer != null) {
			compound.setUniqueId("LikedPlayer", this.likedPlayer);
		}

		compound.setLong("DuplicationCooldown", this.duplicationCooldown);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		NBTTagList inv = compound.getTagList("Inventory", 10);

		if (inv.tagCount() > 0) {
			this.inventory.setInventorySlotContents(0, new ItemStack(inv.getCompoundTagAt(0)));
		}

		this.likedPlayer = compound.hasUniqueId("LikedPlayer") ? compound.getUniqueId("LikedPlayer") : null;
		this.duplicationCooldown = compound.getLong("DuplicationCooldown");
		this.setCanPickUpLoot(true);
	}

	// ---- 1.20's AllayAi behaviours

	/** GoToWantedItem: flies to an item it wants (within 32 blocks, in sight). */
	class GoToWantedItem extends EntityAIBase {
		private EntityItem target;

		GoToWantedItem() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			EntityAllay a = EntityAllay.this;

			if (!a.hasItemInHand()) {
				return false;
			}

			EntityItem best = null;
			double bestD = 32.0D * 32.0D;

			for (EntityItem e : a.world.getEntitiesWithinAABB(EntityItem.class, a.getEntityBoundingBox().expandXyz(32.0D))) {
				double d = a.getDistanceSqToEntity(e);

				if (d < bestD && !e.cannotPickup() && a.wantsToPickUp(e.getEntityItem()) && a.canEntityBeSeen(e)) {
					bestD = d;
					best = e;
				}
			}

			this.target = best;
			return best != null;
		}

		public boolean continueExecuting() {
			return this.target != null && !this.target.isDead && EntityAllay.this.wantsToPickUp(this.target.getEntityItem())
					&& EntityAllay.this.getDistanceSqToEntity(this.target) < 32.0D * 32.0D;
		}

		public void updateTask() {
			if (EntityAllay.this.getNavigator().noPath() || EntityAllay.this.ticksExisted % 10 == 0) {
				EntityAllay.this.getNavigator().tryMoveToXYZ(this.target.posX, this.target.posY + 0.25D, this.target.posZ, 1.75D);
			}
		}

		public void resetTask() {
			this.target = null;
		}
	}

	/** GoAndGiveItemsToTarget: carrying items, flies to its player or note block and throws them there. */
	class GiveItemsToTarget extends EntityAIBase {
		GiveItemsToTarget() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			return EntityAllay.this.hasItemInInventory() && EntityAllay.this.depositPosition() != null;
		}

		public boolean continueExecuting() {
			return this.shouldExecute();
		}

		public void updateTask() {
			EntityAllay a = EntityAllay.this;
			Vec3d t = a.depositPosition();

			if (t == null) {
				return;
			}

			if (a.getDistanceSq(t.xCoord, t.yCoord, t.zCoord) < 9.0D) {
				a.getNavigator().clearPathEntity();
				a.throwItems(t);
			} else if (a.getNavigator().noPath() || a.ticksExisted % 10 == 0) {
				a.getNavigator().tryMoveToXYZ(t.xCoord, t.yCoord, t.zCoord, 2.25D);
			}
		}
	}

	/** StayCloseToTarget: without items, it stays within 16 blocks of its player (or note block). */
	class StayCloseToTarget extends EntityAIBase {
		StayCloseToTarget() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			Vec3d t = EntityAllay.this.depositPosition();
			return t != null && !EntityAllay.this.hasItemInInventory()
					&& EntityAllay.this.getDistanceSq(t.xCoord, t.yCoord, t.zCoord) > 16.0D * 16.0D;
		}

		public boolean continueExecuting() {
			Vec3d t = EntityAllay.this.depositPosition();
			return t != null && !EntityAllay.this.hasItemInInventory() && EntityAllay.this.getDistanceSq(t.xCoord, t.yCoord, t.zCoord) > 16.0D;
		}

		public void updateTask() {
			Vec3d t = EntityAllay.this.depositPosition();

			if (t != null && (EntityAllay.this.getNavigator().noPath() || EntityAllay.this.ticksExisted % 10 == 0)) {
				EntityAllay.this.getNavigator().tryMoveToXYZ(t.xCoord, t.yCoord, t.zCoord, 2.25D);
			}
		}
	}
}
