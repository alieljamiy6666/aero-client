package net.minecraft.entity.passive;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemGoatHorn;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the goat, in the mountains. Now and then (every
 * 30-300 seconds; screaming goats every 5-15) it picks something 4-7 blocks
 * away, backs up, lowers its head and charges, knocking it far back; if it
 * charges into a log, stone or ore instead, a horn snaps off (and drops as a
 * goat horn). It also makes long jumps up hillsides, takes 10 less fall damage,
 * is milked with a bucket and bred with wheat. 2% of goats scream.
 */
public class EntityGoat extends EntityAnimal {
	private static final DataParameter<Boolean> SCREAMING = EntityDataManager.<Boolean>createKey(13, DataSerializers.BOOLEAN);
	private static final DataParameter<Boolean> LEFT_HORN = EntityDataManager.<Boolean>createKey(14, DataSerializers.BOOLEAN);
	private static final DataParameter<Boolean> RIGHT_HORN = EntityDataManager.<Boolean>createKey(15, DataSerializers.BOOLEAN);
	/** Ticks until it may ram / long jump again. */
	public int aeroRamCooldown, aeroJumpCooldown;
	/** Client: how far its head is lowered for a ram (0-20). */
	private int lowerHeadTick, prevLowerHeadTick;
	private boolean loweringHead;

	public EntityGoat(World worldIn) {
		super(worldIn);
		this.setSize(0.9F, 1.3F);
		this.aeroRamCooldown = 600 + this.rand.nextInt(5400);
		this.aeroJumpCooldown = 600 + this.rand.nextInt(600);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(1, new EntityAIPanic(this, 2.0D));
		this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
		this.tasks.addTask(3, new EntityAITempt(this, 1.25D, Items.WHEAT, false));
		this.tasks.addTask(4, new EntityAIFollowParent(this, 1.25D));
		this.tasks.addTask(5, new Ram(this));
		this.tasks.addTask(6, new LongJump(this));
		this.tasks.addTask(7, new EntityAIWanderAvoidWater(this, 1.0D));
		this.tasks.addTask(8, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(9, new EntityAILookIdle(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2D);
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0D);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(SCREAMING, Boolean.FALSE);
		this.dataManager.register(LEFT_HORN, Boolean.TRUE);
		this.dataManager.register(RIGHT_HORN, Boolean.TRUE);
	}

	public boolean isScreaming() {
		return this.dataManager.get(SCREAMING).booleanValue();
	}

	public void setScreaming(boolean b) {
		this.dataManager.set(SCREAMING, Boolean.valueOf(b));
	}

	public boolean hasLeftHorn() {
		return this.dataManager.get(LEFT_HORN).booleanValue();
	}

	public boolean hasRightHorn() {
		return this.dataManager.get(RIGHT_HORN).booleanValue();
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setBoolean("IsScreamingGoat", this.isScreaming());
		compound.setBoolean("HasLeftHorn", this.hasLeftHorn());
		compound.setBoolean("HasRightHorn", this.hasRightHorn());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setScreaming(compound.getBoolean("IsScreamingGoat"));

		if (compound.hasKey("HasLeftHorn")) {
			this.dataManager.set(LEFT_HORN, Boolean.valueOf(compound.getBoolean("HasLeftHorn")));
			this.dataManager.set(RIGHT_HORN, Boolean.valueOf(compound.getBoolean("HasRightHorn")));
		}
	}

	@Nullable
	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		livingdata = super.onInitialSpawn(difficulty, livingdata);
		this.setScreaming(this.rand.nextDouble() < 0.02D);
		return livingdata;
	}

	/** 1.20: goats spawn on stone, snow, packed ice, gravel and grass (1.12 animals need grass). */
	public boolean getCanSpawnHere() {
		BlockPos below = new BlockPos(MathHelper.floor(this.posX), MathHelper.floor(this.getEntityBoundingBox().minY) - 1,
				MathHelper.floor(this.posZ));
		Block b = this.world.getBlockState(below).getBlock();
		boolean ground = b == Blocks.GRASS || b == Blocks.STONE || b == Blocks.SNOW || b == Blocks.SNOW_LAYER
				|| b == Blocks.PACKED_ICE || b == Blocks.GRAVEL || b instanceof net.minecraft.block.BlockPowderSnow;
		return ground && this.world.getLight(new BlockPos(this)) > 8 && this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty()
				&& this.getBlockPathWeight(new BlockPos(this)) >= 0.0F;
	}

	public boolean isBreedingItem(ItemStack stack) {
		return stack.getItem() == Items.WHEAT;
	}

	public EntityGoat createChild(EntityAgeable ageable) {
		EntityGoat baby = new EntityGoat(this.world);
		boolean screaming = ageable instanceof EntityGoat && ((EntityGoat) ageable).isScreaming();
		baby.setScreaming(screaming || this.rand.nextDouble() < 0.02D);
		return baby;
	}

	public float getEyeHeight() {
		return this.isChild() ? this.height * 0.85F : 1.105F;
	}

	/** 1.20: goats are made for falls: 10 blocks less fall damage. */
	public void fall(float distance, float damageMultiplier) {
		super.fall(distance - 10.0F, damageMultiplier);
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack st = player.getHeldItem(hand);

		if (st.getItem() == Items.BUCKET && !this.isChild()) {
			player.playSound(this.isScreaming() ? AeroSounds.GOAT_SCREAMING_MILK : AeroSounds.GOAT_MILK, 1.0F, 1.0F);

			if (!player.capabilities.isCreativeMode) {
				st.func_190918_g(1);

				if (st.func_190926_b()) {
					player.setHeldItem(hand, new ItemStack(Items.MILK_BUCKET));
				} else if (!player.inventory.addItemStackToInventory(new ItemStack(Items.MILK_BUCKET))) {
					player.dropItem(new ItemStack(Items.MILK_BUCKET), false);
				}
			}

			return true;
		}

		boolean eat = this.isBreedingItem(st);
		boolean r = super.processInteract(player, hand);

		if (r && eat && !this.isSilent()) {
			this.playSound(this.isScreaming() ? AeroSounds.GOAT_SCREAMING_EAT : AeroSounds.GOAT_EAT, 1.0F,
					0.8F + this.rand.nextFloat() * 0.4F);
		}

		return r;
	}

	// ---------------------------------------------------------------- sounds

	protected SoundEvent getAmbientSound() {
		return this.isScreaming() ? AeroSounds.GOAT_SCREAMING_AMBIENT : AeroSounds.GOAT_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return this.isScreaming() ? AeroSounds.GOAT_SCREAMING_HURT : AeroSounds.GOAT_HURT;
	}

	protected SoundEvent getDeathSound() {
		return this.isScreaming() ? AeroSounds.GOAT_SCREAMING_DEATH : AeroSounds.GOAT_DEATH;
	}

	protected void playStepSound(BlockPos pos, Block blockIn) {
		this.playSound(AeroSounds.GOAT_STEP, 0.15F, 1.0F);
	}

	// ---------------------------------------------------------------- horns and the ram

	/** 1.20's dropHorn: one of its horns snaps off as a goat horn of its kind. */
	public boolean dropHorn() {
		boolean l = this.hasLeftHorn(), r = this.hasRightHorn();

		if (!l && !r || this.isChild()) {
			return false;
		}

		boolean left = l && (!r || this.rand.nextBoolean());
		this.dataManager.set(left ? LEFT_HORN : RIGHT_HORN, Boolean.FALSE);
		int instrument = (this.isScreaming() ? 4 : 0) + this.rand.nextInt(4);
		EntityItem item = new EntityItem(this.world, this.posX, this.posY + 1.0D, this.posZ,
				ItemGoatHorn.withInstrument(instrument));
		item.motionX = this.rand.nextGaussian() * 0.05D;
		item.motionY = 0.2D;
		item.motionZ = this.rand.nextGaussian() * 0.05D;
		item.setDefaultPickupDelay();
		this.world.spawnEntityInWorld(item);
		return true;
	}

	/** 1.20's SNAPS_GOAT_HORN tag: logs, stone, packed ice and iron, coal, copper and emerald ore. */
	public static boolean snapsHorn(IBlockState s) {
		Block b = s.getBlock();

		if (b instanceof BlockLog || b == Blocks.PACKED_ICE || b == Blocks.IRON_ORE || b == Blocks.COAL_ORE
				|| b == Blocks.EMERALD_ORE || b == net.minecraft.block.AeroBlocks.COPPER_ORE) {
			return true;
		}

		return b == Blocks.STONE && s.getValue(net.minecraft.block.BlockStone.VARIANT) == net.minecraft.block.BlockStone.EnumType.STONE;
	}

	public void handleStatusUpdate(byte id) {
		if (id == 58) {
			this.loweringHead = true;
		} else if (id == 59) {
			this.loweringHead = false;
		} else {
			super.handleStatusUpdate(id);
		}
	}

	public void onLivingUpdate() {
		this.prevLowerHeadTick = this.lowerHeadTick;
		this.lowerHeadTick = MathHelper.clamp(this.lowerHeadTick + (this.loweringHead ? 1 : -2), 0, 20);

		if (!this.world.isRemote) {
			if (this.aeroRamCooldown > 0) {
				--this.aeroRamCooldown;
			}

			if (this.aeroJumpCooldown > 0) {
				--this.aeroJumpCooldown;
			}
		}

		super.onLivingUpdate();
	}

	/** 1.20's getRammingXHeadRot: up to 30 degrees down while it rams. */
	public float getRammingXHeadRot(float partialTicks) {
		float t = this.prevLowerHeadTick + (this.lowerHeadTick - this.prevLowerHeadTick) * partialTicks;
		return t / 20.0F * 30.0F * ((float) Math.PI / 180F);
	}

	private void resetRamCooldown() {
		this.aeroRamCooldown = this.isScreaming() ? 100 + this.rand.nextInt(201) : 600 + this.rand.nextInt(5401);
	}

	/**
	 * 1.20's PrepareRamNearestTarget and RamTarget: pick something 4-7 blocks
	 * away, go to a spot lined up with it, lower the head for 2 seconds, then
	 * charge at triple speed.
	 */
	static class Ram extends EntityAIBase {
		private final EntityGoat goat;
		private EntityLivingBase target;
		private Vec3d start, ramTo, direction;
		/** 0 walking to the start, 1 preparing, 2 charging. */
		private int phase, ticks;

		Ram(EntityGoat goat) {
			this.goat = goat;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			if (this.goat.aeroRamCooldown > 0 || this.goat.isInLove() || !this.goat.onGround) {
				return false;
			}

			List<EntityLivingBase> list = this.goat.world.getEntitiesWithinAABB(EntityLivingBase.class,
					this.goat.getEntityBoundingBox().expandXyz(8.0D), e -> e != this.goat && !(e instanceof EntityGoat)
							&& e.isEntityAlive() && !(e instanceof EntityPlayer && (((EntityPlayer) e).isSpectator()
									|| ((EntityPlayer) e).capabilities.isCreativeMode))
							&& !(e instanceof net.minecraft.entity.item.EntityArmorStand));
			EntityLivingBase best = null;
			double bestD = Double.MAX_VALUE;

			for (EntityLivingBase e : list) {
				double d = e.getDistanceSqToEntity(this.goat);

				if (d < bestD && this.goat.canEntityBeSeen(e)) {
					bestD = d;
					best = e;
				}
			}

			if (best == null) {
				this.goat.resetRamCooldown();
				return false;
			}

			Vec3d s = this.findStart(best);

			if (s == null) {
				this.goat.aeroRamCooldown = 20;
				return false;
			}

			this.target = best;
			this.start = s;
			return true;
		}

		/** A spot 4-7 blocks from the target, on a line it can charge along. */
		@Nullable
		private Vec3d findStart(EntityLivingBase t) {
			BlockPos tp = new BlockPos(t);
			Vec3d g = new Vec3d(this.goat.posX, 0, this.goat.posZ);
			Vec3d best = null;
			double bestD = Double.MAX_VALUE;

			for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.Plane.HORIZONTAL) {
				for (int dist = 4; dist <= 7; dist++) {
					BlockPos p = tp.offset(f, dist);

					if (!this.clearLine(tp, f, dist)) {
						break;
					}

					Vec3d v = new Vec3d(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D);
					double d = v.squareDistanceTo(new Vec3d(g.xCoord, v.yCoord, g.zCoord));

					if (d < bestD) {
						bestD = d;
						best = v;
					}
				}
			}

			return best;
		}

		private boolean clearLine(BlockPos from, net.minecraft.util.EnumFacing f, int dist) {
			World w = this.goat.world;

			for (int i = 1; i <= dist; i++) {
				BlockPos p = from.offset(f, i);

				if (w.getBlockState(p).getMaterial().blocksMovement() || w.getBlockState(p.up()).getMaterial().blocksMovement()
						|| !w.getBlockState(p.down()).getMaterial().blocksMovement()) {
					return false;
				}
			}

			return true;
		}

		public void startExecuting() {
			this.phase = 0;
			this.ticks = 0;
			this.goat.getNavigator().tryMoveToXYZ(this.start.xCoord, this.start.yCoord, this.start.zCoord, 1.25D);
		}

		public boolean continueExecuting() {
			return this.target != null && this.target.isEntityAlive() && this.ticks < 400
					&& !(this.target instanceof EntityPlayer && ((EntityPlayer) this.target).capabilities.isCreativeMode);
		}

		public void updateTask() {
			++this.ticks;
			EntityGoat g = this.goat;

			if (this.phase == 0) {
				g.getLookHelper().setLookPositionWithEntity(this.target, 30.0F, 30.0F);

				if (g.getDistanceSq(this.start.xCoord, g.posY, this.start.zCoord) < 1.0D || g.getNavigator().noPath()
						&& this.ticks > 20) {
					g.getNavigator().clearPathEntity();
					this.phase = 1;
					this.ticks = 0;
					g.world.setEntityState(g, (byte) 58);
					g.playSound(g.isScreaming() ? AeroSounds.GOAT_SCREAMING_PREPARE_RAM : AeroSounds.GOAT_PREPARE_RAM,
							1.0F, 1.0F);
				}
			} else if (this.phase == 1) {
				g.getLookHelper().setLookPositionWithEntity(this.target, 30.0F, 30.0F);
				g.faceEntity(this.target, 30.0F, 30.0F);

				if (this.ticks >= 40) {
					this.phase = 2;
					this.ticks = 0;
					Vec3d to = new Vec3d(this.target.posX - g.posX, 0.0D, this.target.posZ - g.posZ);
					this.direction = to.lengthVector() < 1.0E-4D ? new Vec3d(0, 0, 1) : to.normalize();
					this.ramTo = new Vec3d(this.target.posX, this.target.posY, this.target.posZ)
							.add(new Vec3d(this.direction.xCoord * 2.0D, 0.0D, this.direction.zCoord * 2.0D));
				}
			} else {
				g.getMoveHelper().setMoveTo(this.ramTo.xCoord, this.ramTo.yCoord, this.ramTo.zCoord, 3.0D);
				List<EntityLivingBase> hit = g.world.getEntitiesWithinAABB(EntityLivingBase.class,
						g.getEntityBoundingBox(), e -> e != g && !(e instanceof EntityGoat) && e.isEntityAlive());

				if (!hit.isEmpty()) {
					EntityLivingBase t = hit.get(0);
					t.attackEntityFrom(DamageSource.causeMobDamage(g),
							(float) g.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
					float speed = MathHelper.clamp(g.getAIMoveSpeed() * 1.65F, 0.2F, 3.0F);
					float blocked = t instanceof EntityPlayer && ((EntityPlayer) t).isActiveItemStackBlocking() ? 0.5F : 1.0F;
					t.knockBack(g, blocked * speed * (g.isChild() ? 1.0F : 2.5F), -this.direction.xCoord,
							-this.direction.zCoord);
					t.velocityChanged = true;
					g.playSound(g.isScreaming() ? AeroSounds.GOAT_SCREAMING_RAM_IMPACT : AeroSounds.GOAT_RAM_IMPACT,
							1.0F, 1.0F);
					this.target = null;
					return;
				}

				// into a log, stone or ore: a horn snaps off
				BlockPos ahead = new BlockPos(g.posX + this.direction.xCoord, g.posY, g.posZ + this.direction.zCoord);

				if (g.isCollidedHorizontally && (snapsHorn(g.world.getBlockState(ahead)) || snapsHorn(g.world.getBlockState(ahead.up())))) {
					g.playSound(g.isScreaming() ? AeroSounds.GOAT_SCREAMING_RAM_IMPACT : AeroSounds.GOAT_RAM_IMPACT,
							1.0F, 1.0F);

					if (g.dropHorn()) {
						g.playSound(AeroSounds.GOAT_HORN_BREAK, 1.0F, 1.0F);
					}

					this.target = null;
					return;
				}

				if (this.ticks > 60 || g.getDistanceSq(this.ramTo.xCoord, g.posY, this.ramTo.zCoord) < 0.0625D
						|| g.isCollidedHorizontally && this.ticks > 5) {
					this.target = null;
				}
			}
		}

		public void resetTask() {
			this.goat.world.setEntityState(this.goat, (byte) 59);
			this.goat.resetRamCooldown();
			this.goat.getNavigator().clearPathEntity();
			this.target = null;
		}
	}

	/** 1.20's LongJumpToRandomPos: every 30-60 seconds, a leap to a spot up to 5 blocks away (and up). */
	static class LongJump extends EntityAIBase {
		private final EntityGoat goat;
		private BlockPos to;
		private int ticks;

		LongJump(EntityGoat goat) {
			this.goat = goat;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			EntityGoat g = this.goat;

			if (g.aeroJumpCooldown > 0 || !g.onGround || g.isInWater() || g.getLeashed() || g.isRiding()) {
				return false;
			}

			BlockPos me = new BlockPos(g);

			for (int i = 0; i < 20; i++) {
				BlockPos p = me.add(g.rand.nextInt(11) - 5, g.rand.nextInt(11) - 5, g.rand.nextInt(11) - 5);
				double dx = p.getX() - me.getX(), dz = p.getZ() - me.getZ();

				if (dx * dx + dz * dz < 9.0D || !this.canStand(p)) {
					continue;
				}

				this.to = p;
				return true;
			}

			g.aeroJumpCooldown = 20; // (try again in a second)
			return false;
		}

		private boolean canStand(BlockPos p) {
			World w = this.goat.world;
			return w.getBlockState(p.down()).isFullCube() && w.getBlockState(p.down()).getMaterial().blocksMovement()
					&& !w.getBlockState(p).getMaterial().blocksMovement()
					&& !w.getBlockState(p.up()).getMaterial().blocksMovement()
					&& !w.getBlockState(p.down()).getMaterial().isLiquid();
		}

		public void startExecuting() {
			this.ticks = 0;
			this.goat.getNavigator().clearPathEntity();
		}

		public boolean continueExecuting() {
			return this.to != null && this.ticks < 60;
		}

		public void updateTask() {
			EntityGoat g = this.goat;
			++this.ticks;
			g.getLookHelper().setLookPosition(this.to.getX() + 0.5D, this.to.getY(), this.to.getZ() + 0.5D, 30.0F, 30.0F);

			if (this.ticks == 20 && g.onGround) {
				// a ballistic leap: up 1.2 blocks per tick at most, landing on the spot
				double dx = this.to.getX() + 0.5D - g.posX, dz = this.to.getZ() + 0.5D - g.posZ;
				double dy = this.to.getY() - g.posY;
				double vy = Math.min(1.2D, Math.sqrt(2.0D * 0.08D * (Math.max(0.0D, dy) + 1.5D)) + 0.1D);
				// how many ticks until it comes back down to the spot (gravity 0.08, drag 0.98)
				double y = 0.0D, v = vy;
				int t = 0;

				while (t < 100) {
					y += v;
					v = (v - 0.08D) * 0.98D;
					++t;

					if (v < 0.0D && y <= dy) {
						break;
					}
				}

				// sideways it slows by 0.91 a tick in the air
				double f = 0.09D / (1.0D - Math.pow(0.91D, t));
				g.motionX = dx * f;
				g.motionZ = dz * f;
				g.motionY = vy;
				g.isAirBorne = true;
				g.rotationYaw = (float) (MathHelper.atan2(dz, dx) * (180D / Math.PI)) - 90.0F;
				g.renderYawOffset = g.rotationYaw;
				g.playSound(g.isScreaming() ? AeroSounds.GOAT_SCREAMING_LONG_JUMP : AeroSounds.GOAT_LONG_JUMP, 1.0F,
						1.0F);
			} else if (this.ticks > 22 && g.onGround) {
				this.to = null;
			}
		}

		public void resetTask() {
			this.goat.aeroJumpCooldown = 600 + this.goat.rand.nextInt(601);
			this.to = null;
		}
	}
}
