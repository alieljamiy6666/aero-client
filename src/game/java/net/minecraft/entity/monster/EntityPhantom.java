package net.minecraft.entity.monster;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityFlying;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.item.AeroItems;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the phantom, an undead flyer that comes for
 * players who haven't slept for three days (see {@link #spawnFor}). It circles
 * above its target and swoops down to bite it every 8-11 seconds, burns in the
 * sun, keeps away from cats (tamed ocelots here) and drops phantom membranes.
 * Bigger phantoms (Size) are wider and hit harder.
 */
public class EntityPhantom extends EntityFlying implements IMob {
	private static final DataParameter<Integer> SIZE = EntityDataManager.<Integer>createKey(12, DataSerializers.VARINT);
	private static final int CIRCLE = 0, SWOOP = 1;

	Vec3d moveTargetPoint = Vec3d.ZERO;
	BlockPos anchorPoint = BlockPos.ORIGIN;
	int attackPhase = CIRCLE;

	public EntityPhantom(World worldIn) {
		super(worldIn);
		this.setSize(0.9F, 0.5F);
		this.experienceValue = 5;
		this.moveHelper = new PhantomMove(this);
		// 1.20's PhantomLookControl does nothing (1.12's would zero the pitch every tick)
		this.lookHelper = new net.minecraft.entity.ai.EntityLookHelper(this) {
			public void onUpdateLook() {
			}
		};
	}

	/** 1.20's PhantomBodyRotationControl: body and head follow the flying direction. */
	protected net.minecraft.entity.EntityBodyHelper createBodyHelper() {
		return new net.minecraft.entity.EntityBodyHelper(this) {
			public void updateRenderAngles() {
				EntityPhantom.this.rotationYawHead = EntityPhantom.this.renderYawOffset;
				EntityPhantom.this.renderYawOffset = EntityPhantom.this.rotationYaw;
			}
		};
	}

	protected void initEntityAI() {
		this.tasks.addTask(1, new AttackStrategy());
		this.tasks.addTask(2, new Sweep());
		this.tasks.addTask(3, new Circle());
		this.targetTasks.addTask(1, new TargetPlayer());
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE);
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(64.0D);
		this.updateAttack();
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(SIZE, Integer.valueOf(0));
	}

	public int getPhantomSize() {
		return this.dataManager.get(SIZE).intValue();
	}

	public void setPhantomSize(int size) {
		this.dataManager.set(SIZE, Integer.valueOf(MathHelper.clamp(size, 0, 64)));
		this.updateSize();
		this.updateAttack();
	}

	private void updateSize() {
		int i = this.getPhantomSize();
		float f = (0.9F + 0.2F * i) / 0.9F;
		this.setSize(0.9F * f, 0.5F * f);
	}

	private void updateAttack() {
		if (this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE) != null) {
			this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(6 + this.getPhantomSize());
		}
	}

	public void notifyDataManagerChange(DataParameter<?> key) {
		if (SIZE.equals(key)) {
			this.updateSize();
		}

		super.notifyDataManagerChange(key);
	}

	/** 1.20's getUniqueFlapTickOffset. */
	public int getFlapOffset() {
		return this.getEntityId() * 3;
	}

	public EnumCreatureAttribute getCreatureAttribute() {
		return EnumCreatureAttribute.UNDEAD;
	}

	public float getEyeHeight() {
		return this.height * 0.35F;
	}

	public void onUpdate() {
		super.onUpdate();

		if (this.world.isRemote) {
			float f = MathHelper.cos((this.getFlapOffset() + this.ticksExisted) * 7.448451F * 0.017453292F + (float) Math.PI);
			float f1 = MathHelper.cos((this.getFlapOffset() + this.ticksExisted + 1) * 7.448451F * 0.017453292F + (float) Math.PI);

			if (f > 0.0F && f1 <= 0.0F) {
				this.world.playSound(this.posX, this.posY, this.posZ, AeroSounds.PHANTOM_FLAP, this.getSoundCategory(),
						0.95F + this.rand.nextFloat() * 0.05F, 0.95F + this.rand.nextFloat() * 0.05F, false);
			}

			int i = this.getPhantomSize();
			float f2 = MathHelper.cos(this.rotationYaw * 0.017453292F) * (1.3F + 0.21F * i);
			float f3 = MathHelper.sin(this.rotationYaw * 0.017453292F) * (1.3F + 0.21F * i);
			float f4 = (0.3F + f * 0.45F) * (i * 0.2F + 1.0F);
			this.world.spawnParticle(EnumParticleTypes.TOWN_AURA, this.posX + f2, this.posY + f4, this.posZ + f3, 0.0D, 0.0D, 0.0D);
			this.world.spawnParticle(EnumParticleTypes.TOWN_AURA, this.posX - f2, this.posY + f4, this.posZ - f3, 0.0D, 0.0D, 0.0D);
		} else if (this.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
			this.setDead();
		}
	}

	public void onLivingUpdate() {
		if (this.isEntityAlive() && !this.world.isRemote && this.world.isDaytime()) {
			// burns in the sun (like zombies and skeletons)
			float f = this.getBrightness();
			BlockPos p = new BlockPos(this.posX, this.posY + this.getEyeHeight(), this.posZ);

			if (f > 0.5F && this.rand.nextFloat() * 30.0F < (f - 0.4F) * 2.0F && this.world.canSeeSky(p)) {
				this.setFire(8);
			}
		}

		super.onLivingUpdate();
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		this.anchorPoint = new BlockPos(this).up(5);
		this.setPhantomSize(0);
		return super.onInitialSpawn(difficulty, livingdata);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);

		if (compound.hasKey("AX")) {
			this.anchorPoint = new BlockPos(compound.getInteger("AX"), compound.getInteger("AY"), compound.getInteger("AZ"));
		}

		this.setPhantomSize(compound.getInteger("Size"));
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("AX", this.anchorPoint.getX());
		compound.setInteger("AY", this.anchorPoint.getY());
		compound.setInteger("AZ", this.anchorPoint.getZ());
		compound.setInteger("Size", this.getPhantomSize());
	}

	public boolean isInRangeToRenderDist(double distance) {
		return true;
	}

	public SoundCategory getSoundCategory() {
		return SoundCategory.HOSTILE;
	}

	protected SoundEvent getAmbientSound() {
		return AeroSounds.PHANTOM_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.PHANTOM_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.PHANTOM_DEATH;
	}

	protected float getSoundVolume() {
		return 1.0F;
	}

	public boolean attackEntityAsMob(Entity entityIn) {
		float f = (float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
		boolean hit = entityIn.attackEntityFrom(DamageSource.causeMobDamage(this), f);

		if (hit) {
			this.applyEnchantments(this, entityIn);
		}

		return hit;
	}

	/** Membranes: 0-1 (one more per looting level), only when a player killed it. */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		if (wasRecentlyHit) {
			int n = this.rand.nextInt(2) + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0);

			if (n > 0) {
				this.dropItem(AeroItems.PHANTOM_MEMBRANE, n);
			}
		}
	}

	protected boolean canDespawn() {
		return true;
	}

	public boolean getCanSpawnHere() {
		return true;
	}

	// ---------------------------------------------------------------- movement (1.20's PhantomMoveControl)

	static class PhantomMove extends EntityMoveHelper {
		private final EntityPhantom phantom;
		private float speed = 0.1F;

		PhantomMove(EntityPhantom p) {
			super(p);
			this.phantom = p;
		}

		private static float approach(float from, float to, float step) {
			step = Math.abs(step);
			return from < to ? MathHelper.clamp(from + step, from, to) : MathHelper.clamp(from - step, to, from);
		}

		private static float approachDegrees(float from, float to, float step) {
			float d = MathHelper.wrapDegrees(to - from);
			return approach(from, from + d, step);
		}

		public void onUpdateMoveHelper() {
			EntityPhantom p = this.phantom;

			if (p.isCollidedHorizontally) {
				p.rotationYaw += 180.0F;
				this.speed = 0.1F;
			}

			double d0 = p.moveTargetPoint.xCoord - p.posX, d1 = p.moveTargetPoint.yCoord - p.posY,
					d2 = p.moveTargetPoint.zCoord - p.posZ;
			double d3 = Math.sqrt(d0 * d0 + d2 * d2);

			if (Math.abs(d3) > 1.0E-5D) {
				double d4 = 1.0D - Math.abs(d1 * 0.7D) / d3;
				d0 *= d4;
				d2 *= d4;
				d3 = Math.sqrt(d0 * d0 + d2 * d2);
				double d5 = Math.sqrt(d0 * d0 + d2 * d2 + d1 * d1);
				float f = p.rotationYaw;
				float f1 = (float) MathHelper.atan2(d2, d0);
				float f2 = MathHelper.wrapDegrees(p.rotationYaw + 90.0F);
				float f3 = MathHelper.wrapDegrees(f1 * 57.295776F);
				p.rotationYaw = approachDegrees(f2, f3, 4.0F) - 90.0F;
				p.renderYawOffset = p.rotationYaw;

				if (Math.abs(MathHelper.wrapDegrees(f - p.rotationYaw)) < 3.0F) {
					this.speed = approach(this.speed, 1.8F, 0.005F * (1.8F / this.speed));
				} else {
					this.speed = approach(this.speed, 0.2F, 0.025F);
				}

				float f4 = (float) (-(MathHelper.atan2(-d1, d3) * 57.295776D));
				p.rotationPitch = f4;
				float f5 = p.rotationYaw + 90.0F;
				double d6 = this.speed * MathHelper.cos(f5 * 0.017453292F) * Math.abs(d0 / d5);
				double d7 = this.speed * MathHelper.sin(f5 * 0.017453292F) * Math.abs(d2 / d5);
				double d8 = this.speed * MathHelper.sin(f4 * 0.017453292F) * Math.abs(d1 / d5);
				p.motionX += (d6 - p.motionX) * 0.2D;
				p.motionY += (d8 - p.motionY) * 0.2D;
				p.motionZ += (d7 - p.motionZ) * 0.2D;
			}
		}
	}

	public void func_191986_a(float strafe, float vertical, float forward) {
		// (the move helper sets the motion; flying keeps it)
		super.func_191986_a(0.0F, 0.0F, 0.0F);
	}

	// ---------------------------------------------------------------- goals

	/** Swoop every 8-11 seconds; between swoops circle 20-40 blocks above the target. */
	class AttackStrategy extends EntityAIBase {
		private int nextSweepTick;

		public boolean shouldExecute() {
			EntityLivingBase t = EntityPhantom.this.getAttackTarget();
			return t != null && EntityPhantom.this.canAttackPlayer(t);
		}

		public void startExecuting() {
			this.nextSweepTick = 10;
			EntityPhantom.this.attackPhase = CIRCLE;
			this.setAnchorAboveTarget();
		}

		public void resetTask() {
			EntityPhantom.this.anchorPoint = EntityPhantom.this.world
					.getHeight(EntityPhantom.this.anchorPoint).up(10 + EntityPhantom.this.rand.nextInt(20));
		}

		public void updateTask() {
			if (EntityPhantom.this.attackPhase == CIRCLE) {
				--this.nextSweepTick;

				if (this.nextSweepTick <= 0) {
					EntityPhantom.this.attackPhase = SWOOP;
					this.setAnchorAboveTarget();
					this.nextSweepTick = (8 + EntityPhantom.this.rand.nextInt(4)) * 20;
					EntityPhantom.this.playSound(AeroSounds.PHANTOM_SWOOP, 10.0F, 0.95F + EntityPhantom.this.rand.nextFloat() * 0.1F);
				}
			}
		}

		private void setAnchorAboveTarget() {
			EntityLivingBase t = EntityPhantom.this.getAttackTarget();
			BlockPos a = new BlockPos(t).up(20 + EntityPhantom.this.rand.nextInt(20));

			if (a.getY() < EntityPhantom.this.world.getSeaLevel()) {
				a = new BlockPos(a.getX(), EntityPhantom.this.world.getSeaLevel() + 1, a.getZ());
			}

			EntityPhantom.this.anchorPoint = a;
		}
	}

	boolean canAttackPlayer(EntityLivingBase t) {
		if (!t.isEntityAlive()) {
			return false;
		}

		if (t instanceof EntityPlayer && (((EntityPlayer) t).isSpectator() || ((EntityPlayer) t).isCreative())) {
			return false;
		}

		return true;
	}

	/** Dive at the target and bite it; a cat near the target scares it off. */
	class Sweep extends EntityAIBase {
		Sweep() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			return EntityPhantom.this.getAttackTarget() != null && EntityPhantom.this.attackPhase == SWOOP;
		}

		public boolean continueExecuting() {
			EntityLivingBase t = EntityPhantom.this.getAttackTarget();

			if (t == null || !EntityPhantom.this.canAttackPlayer(t) || !this.shouldExecute()) {
				return false;
			}

			if (EntityPhantom.this.ticksExisted % 20 == 0) {
				// (1.20: any cat nearby hisses, and the phantom gives up)
				List<net.minecraft.entity.passive.EntityCat> cats = EntityPhantom.this.world.getEntitiesWithinAABB(
						net.minecraft.entity.passive.EntityCat.class, EntityPhantom.this.getEntityBoundingBox().expandXyz(16.0D));

				for (net.minecraft.entity.passive.EntityCat c : cats) {
					if (c.isEntityAlive()) {
						c.hiss();
					}
				}

				if (!cats.isEmpty()) {
					return false;
				}
			}

			return true;
		}

		public void resetTask() {
			EntityPhantom.this.setAttackTarget(null);
			EntityPhantom.this.attackPhase = CIRCLE;
		}

		public void updateTask() {
			EntityLivingBase t = EntityPhantom.this.getAttackTarget();

			if (t == null) {
				return;
			}

			EntityPhantom.this.moveTargetPoint = new Vec3d(t.posX, t.posY + t.height * 0.5D, t.posZ);

			if (EntityPhantom.this.getEntityBoundingBox().expandXyz(0.2D).intersectsWith(t.getEntityBoundingBox())) {
				EntityPhantom.this.attackEntityAsMob(t);
				EntityPhantom.this.attackPhase = CIRCLE;

				if (!EntityPhantom.this.isSilent()) {
					EntityPhantom.this.playSound(AeroSounds.PHANTOM_BITE, 1.0F, 1.0F);
				}
			} else if (EntityPhantom.this.isCollidedHorizontally || EntityPhantom.this.hurtTime > 0) {
				EntityPhantom.this.attackPhase = CIRCLE;
			}
		}
	}

	/** Circle the anchor (5 to 15 blocks out, up and down a little). */
	class Circle extends EntityAIBase {
		private float angle, distance, height, clockwise;

		Circle() {
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			return EntityPhantom.this.getAttackTarget() == null || EntityPhantom.this.attackPhase == CIRCLE;
		}

		public void startExecuting() {
			EaglercraftRandom r = EntityPhantom.this.rand;
			this.distance = 5.0F + r.nextFloat() * 10.0F;
			this.height = -4.0F + r.nextFloat() * 9.0F;
			this.clockwise = r.nextBoolean() ? 1.0F : -1.0F;
			this.selectNext();
		}

		public void updateTask() {
			EaglercraftRandom r = EntityPhantom.this.rand;
			EntityPhantom p = EntityPhantom.this;

			if (r.nextInt(350) == 0) {
				this.height = -4.0F + r.nextFloat() * 9.0F;
			}

			if (r.nextInt(250) == 0) {
				++this.distance;

				if (this.distance > 15.0F) {
					this.distance = 5.0F;
					this.clockwise = -this.clockwise;
				}
			}

			if (r.nextInt(450) == 0) {
				this.angle = r.nextFloat() * 2.0F * (float) Math.PI;
				this.selectNext();
			}

			if (p.moveTargetPoint.squareDistanceTo(p.posX, p.posY, p.posZ) < 4.0D) {
				this.selectNext();
			}

			if (p.moveTargetPoint.yCoord < p.posY && !p.world.isAirBlock(new BlockPos(p).down())) {
				this.height = Math.max(1.0F, this.height);
				this.selectNext();
			}

			if (p.moveTargetPoint.yCoord > p.posY && !p.world.isAirBlock(new BlockPos(p).up())) {
				this.height = Math.min(-1.0F, this.height);
				this.selectNext();
			}
		}

		private void selectNext() {
			EntityPhantom p = EntityPhantom.this;

			if (BlockPos.ORIGIN.equals(p.anchorPoint)) {
				p.anchorPoint = new BlockPos(p);
			}

			this.angle += this.clockwise * 15.0F * 0.017453292F;
			p.moveTargetPoint = new Vec3d(p.anchorPoint.getX() + this.distance * MathHelper.cos(this.angle),
					p.anchorPoint.getY() - 4.0F + this.height, p.anchorPoint.getZ() + this.distance * MathHelper.sin(this.angle));
		}
	}

	/** Every second: the highest player within 16 across and 64 up or down. */
	class TargetPlayer extends EntityAIBase {
		private int nextScanTick = 20;

		public boolean shouldExecute() {
			if (this.nextScanTick > 0) {
				--this.nextScanTick;
				return false;
			}

			this.nextScanTick = 60;
			List<EntityPlayer> l = EntityPhantom.this.world.getEntitiesWithinAABB(EntityPlayer.class,
					EntityPhantom.this.getEntityBoundingBox().expand(16.0D, 64.0D, 16.0D));

			if (l.isEmpty()) {
				return false;
			}

			Collections.sort(l, (a, b) -> Double.compare(b.posY, a.posY));

			for (EntityPlayer pl : l) {
				if (EntityPhantom.this.canAttackPlayer(pl) && !pl.isInvisible()) {
					EntityPhantom.this.setAttackTarget(pl);
					return true;
				}
			}

			return false;
		}

		public boolean continueExecuting() {
			EntityLivingBase t = EntityPhantom.this.getAttackTarget();
			return t != null && EntityPhantom.this.canAttackPlayer(t);
		}
	}

	// ---------------------------------------------------------------- spawning (1.20's PhantomSpawner)

	/** Ticks (on the server) until the next try at spawning phantoms. */
	private static int nextTick;

	/**
	 * 1.20's PhantomSpawner, called every tick for the overworld: every 60-120
	 * seconds, at night (or in a thunderstorm), each survival player above sea
	 * level under the open sky who hasn't slept for 3 days (more likely the
	 * longer it's been) may get 1 to (difficulty + 1) phantoms, 20-34 blocks
	 * above.
	 */
	public static int spawnFor(World world) {
		if (world.isRemote || !world.getGameRules().getBoolean("doMobSpawning")
				|| world.getGameRules().hasRule("doInsomnia") && !world.getGameRules().getBoolean("doInsomnia")) {
			return 0;
		}

		if (--nextTick > 0) {
			return 0;
		}

		EaglercraftRandom r = world.rand;
		nextTick += (60 + r.nextInt(60)) * 20;

		if (world.getSkylightSubtracted() < 5 && !world.provider.getHasNoSky()) {
			return 0;
		}

		int spawned = 0;

		for (EntityPlayer p : world.playerEntities) {
			if (p.isSpectator() || p.isCreative()) {
				continue;
			}

			BlockPos pos = new BlockPos(p);

			if (!world.provider.getHasNoSky() && (pos.getY() < world.getSeaLevel() || !world.canSeeSky(pos))) {
				continue;
			}

			DifficultyInstance d = world.getDifficultyForLocation(pos);

			if (!d.func_193845_a(r.nextFloat() * 3.0F)) {
				continue;
			}

			int rest = MathHelper.clamp(p.aeroTimeSinceRest, 1, Integer.MAX_VALUE);

			if (r.nextInt(rest) < 72000) {
				continue;
			}

			BlockPos at = pos.up(20 + r.nextInt(15)).east(-10 + r.nextInt(21)).south(-10 + r.nextInt(21));

			if (!world.isAirBlock(at) || !world.isAirBlock(at.up())) {
				continue;
			}

			int n = 1 + r.nextInt(world.getDifficulty().getDifficultyId() + 1);

			for (int i = 0; i < n; ++i) {
				EntityPhantom ph = new EntityPhantom(world);
				ph.setLocationAndAngles(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, 0.0F, 0.0F);
				ph.onInitialSpawn(d, null);
				world.spawnEntityInWorld(ph);
				++spawned;
			}
		}

		return spawned;
	}

}
