package net.minecraft.entity.monster;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.block.Block;
import net.minecraft.block.AeroBlocks11c;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.AeroPotions;
import net.minecraft.init.AeroSounds;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.Path;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.AeroVibrations;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * Aero Client (Minecraft 1.20): the warden. Blind, it finds its way by
 * vibrations (within 16 blocks) and by smell.
 * <ul>
 * <li>Every vibration makes it angrier at whatever made it (35; a projectile
 * makes it angry at the shooter); being hurt makes it furious (100). Anger
 * fades by 1 a second. At 80 it roars, then hunts its target.</li>
 * <li>When it can't hit its target it charges a sonic boom (15 blocks
 * across, 20 up or down; 10 damage through armor and walls).</li>
 * <li>Calm, it goes where it last heard something, or sniffs: whatever it
 * smells within 6 blocks makes it angrier. After a minute without a
 * disturbance it digs back down and is gone.</li>
 * <li>It gives Darkness to the players within 20 blocks every 6 seconds; its
 * heart beats faster the angrier it is.</li>
 * </ul>
 * The client is told its anger (for the heartbeat) and pose (for the
 * animations).
 */
public class EntityWarden extends EntityMob implements AeroVibrations.Listener {
	private static final DataParameter<Integer> CLIENT_ANGER = EntityDataManager.<Integer>createKey(12,
			DataSerializers.VARINT);
	private static final DataParameter<Byte> POSE = EntityDataManager.<Byte>createKey(13, DataSerializers.BYTE);
	public static final int NONE = 0, EMERGING = 1, DIGGING = 2, ROARING = 3, SNIFFING = 4, SONIC_BOOM = 5;
	public static final int EMERGE_TICKS = 134, DIG_TICKS = 100, ROAR_TICKS = 84, SNIFF_TICKS = 84, BOOM_TICKS = 60;
	public static final int ANGRY = 80, AGITATED = 40, MAX_ANGER = 150;
	public static final int RANGE = 16;

	private final Map<EaglercraftUUID, Integer> anger = new HashMap<EaglercraftUUID, Integer>();
	private final Map<EaglercraftUUID, Entity> suspects = new HashMap<EaglercraftUUID, Entity>();
	private AeroVibrations.Travelling travelling;
	private int vibrationCooldown;
	private int poseTicks;
	private int digCooldown = 1200;
	private int sniffCooldown;
	private int sonicCooldown;
	private int attackCooldown;
	private int recentProjectile;
	private int touchCooldown;
	private int roarSoundDelay;
	private Entity roarTarget;
	private BlockPos disturbance;
	private boolean boomFired;

	// client animation
	public int tendrilAnimation, tendrilAnimationO, heartAnimation, heartAnimationO;
	public int attackAnimation, poseAnimationTicks, lastPose;
	private int clientPose = -1;

	public EntityWarden(World worldIn) {
		super(worldIn);
		this.setSize(0.9F, 2.9F);
		this.experienceValue = 5;
		this.isImmuneToFire = true;
		this.stepHeight = 1.0F;
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(500.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
		this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(30.0D);
		this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24.0D);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(CLIENT_ANGER, Integer.valueOf(0));
		this.dataManager.register(POSE, Byte.valueOf((byte) 0));
	}

	protected void initEntityAI() {
		// (it thinks for itself: see updateAITasks)
	}

	public int getPose() {
		return this.dataManager.get(POSE).byteValue();
	}

	private void setPose(int pose, int ticks) {
		this.dataManager.set(POSE, Byte.valueOf((byte) pose));
		this.poseTicks = ticks;
	}

	public int getClientAnger() {
		return this.dataManager.get(CLIENT_ANGER).intValue();
	}

	public boolean isDiggingOrEmerging() {
		int p = this.getPose();
		return p == EMERGING || p == DIGGING;
	}

	// ---------------------------------------------------------------- who it may go after

	public boolean canTargetEntity(@Nullable Entity e) {
		if (!(e instanceof EntityLivingBase) || e == this || e instanceof EntityWarden || e instanceof EntityArmorStand
				|| !e.isEntityAlive() || e.world != this.world || e.isEntityInvulnerable(DamageSource.generic)) {
			return false;
		}

		if (e instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer) e;
			return !p.isSpectator() && !p.capabilities.isCreativeMode;
		}

		return true;
	}

	// ---------------------------------------------------------------- anger

	public int angerAt(Entity e) {
		Integer a = e == null ? null : this.anger.get(e.getUniqueID());
		return a == null ? 0 : a.intValue();
	}

	public void increaseAngerAt(Entity e, int amount, boolean listeningSound) {
		if (this.isAIDisabled() || !this.canTargetEntity(e)) {
			return;
		}

		this.digCooldown = 1200;
		boolean notPlayerTarget = !(this.getAttackTarget() instanceof EntityPlayer);
		int a = Math.min(MAX_ANGER, this.angerAt(e) + amount);
		this.anger.put(e.getUniqueID(), Integer.valueOf(a));
		this.suspects.put(e.getUniqueID(), e);

		if (e instanceof EntityPlayer && notPlayerTarget && a >= ANGRY && this.getAttackTarget() != null) {
			// players come first
			this.setAttackTarget(null);
		}

		if (listeningSound && this.getPose() != ROARING) {
			this.playSound(this.angerLevel() >= ANGRY ? AeroSounds.WARDEN_LISTENING_ANGRY : AeroSounds.WARDEN_LISTENING,
					10.0F, this.getSoundPitch());
		}
	}

	public void clearAnger(Entity e) {
		this.anger.remove(e.getUniqueID());
		this.suspects.remove(e.getUniqueID());
	}

	/** The angriest it is at anyone (0 when it suspects nobody). */
	public int angerLevel() {
		Entity e = this.activeEntity();
		return e == null ? 0 : this.angerAt(e);
	}

	/** Who it's angriest at (players first when it's angry at them). */
	@Nullable
	public Entity activeEntity() {
		Entity best = null;
		int bestA = 0;
		boolean bestPlayer = false;

		for (Map.Entry<EaglercraftUUID, Integer> en : this.anger.entrySet()) {
			Entity e = this.suspects.get(en.getKey());

			if (e == null || !this.canTargetEntity(e)) {
				continue;
			}

			int a = en.getValue().intValue();
			boolean player = e instanceof EntityPlayer && a >= ANGRY;

			if (best == null || player && !bestPlayer || player == bestPlayer && a > bestA) {
				best = e;
				bestA = a;
				bestPlayer = player;
			}
		}

		return best;
	}

	@Nullable
	public Entity angryAt() {
		Entity e = this.activeEntity();
		return e != null && this.angerAt(e) >= ANGRY ? e : null;
	}

	private void tickAnger() {
		Iterator<Map.Entry<EaglercraftUUID, Integer>> it = this.anger.entrySet().iterator();

		while (it.hasNext()) {
			Map.Entry<EaglercraftUUID, Integer> en = it.next();
			Entity e = this.suspects.get(en.getKey());
			int a = en.getValue().intValue() - 1;

			if (a <= 0 || e == null || !this.canTargetEntity(e)) {
				it.remove();
				this.suspects.remove(en.getKey());
			} else {
				en.setValue(Integer.valueOf(a));
			}
		}

		this.dataManager.set(CLIENT_ANGER, Integer.valueOf(this.angerLevel()));
	}

	// ---------------------------------------------------------------- hearing

	/** Aero Client (Minecraft 1.20): Sneak 100. */
	public boolean aeroCanTriggerAvoidVibration() {
		return true;
	}

	public Vec3d aeroListenPos() {
		return new Vec3d(this.posX, this.posY + this.getEyeHeight(), this.posZ);
	}

	public int aeroListenRange() {
		return RANGE;
	}

	public boolean aeroCanHear(World world, AeroVibrations.Event e) {
		if (this.isAIDisabled() || this.isDead || this.getHealth() <= 0.0F || this.vibrationCooldown > 0
				|| this.isDiggingOrEmerging()) {
			return false;
		}

		if (e.frequency <= 0 && e.frequency != AeroVibrations.SHRIEK) {
			return false;
		}

		if (e.source instanceof EntityLivingBase && !this.canTargetEntity(e.source)) {
			return false;
		}

		return !(e.source instanceof EntityWarden);
	}

	public void aeroHear(World world, AeroVibrations.Event e, float distance) {
		if (this.isDead || this.getHealth() <= 0.0F) {
			return;
		}

		this.vibrationCooldown = 40;
		world.setEntityState(this, (byte) 61);
		this.playSound(AeroSounds.WARDEN_TENDRIL_CLICKS, 5.0F, this.getSoundPitch());
		BlockPos where = e.pos;
		Entity owner = e.owner;

		if (owner != null) {
			if (this.getDistanceSqToEntity(owner) < 900.0D) {
				if (this.recentProjectile > 0) {
					if (this.canTargetEntity(owner)) {
						where = new BlockPos(owner);
					}

					this.increaseAngerAt(owner, 35, true);
				} else {
					this.increaseAngerAt(owner, 10, true);
				}
			}

			this.recentProjectile = 100;
		} else if (e.source != null) {
			this.increaseAngerAt(e.source, 35, true);
		}

		if (this.angerLevel() < ANGRY) {
			Entity active = this.activeEntity();

			if (owner != null || active == null || active == e.source) {
				this.disturbance = where;
			}
		}
	}

	// ---------------------------------------------------------------- being hurt

	public boolean isEntityInvulnerable(DamageSource source) {
		return this.isDiggingOrEmerging() && source != DamageSource.outOfWorld || super.isEntityInvulnerable(source);
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		boolean hurt = super.attackEntityFrom(source, amount);

		if (!this.world.isRemote && hurt && !this.isAIDisabled() && !this.isDiggingOrEmerging()) {
			Entity e = source.getEntity();
			this.increaseAngerAt(e, ANGRY + 20, false);

			if (this.getAttackTarget() == null && e instanceof EntityLivingBase && this.angerAt(e) >= ANGRY
					&& this.canTargetEntity(e)) {
				this.setAttackTarget((EntityLivingBase) e);
			}
		}

		return hurt;
	}

	public void knockBack(Entity entityIn, float strength, double xRatio, double zRatio) {
		// (knockback resistance 1)
	}

	public boolean canBePushed() {
		return !this.isDiggingOrEmerging() && super.canBePushed();
	}

	protected void collideWithEntity(Entity entityIn) {
		if (!this.world.isRemote && !this.isAIDisabled() && !this.isDiggingOrEmerging() && this.touchCooldown <= 0
				&& this.canTargetEntity(entityIn)) {
			// bumping into it is a disturbance (once a second)
			this.touchCooldown = 20;
			this.increaseAngerAt(entityIn, 35, false);
			this.disturbance = new BlockPos(entityIn);
		}

		super.collideWithEntity(entityIn);
	}

	// ---------------------------------------------------------------- thinking

	protected void updateAITasks() {
		World w = this.world;

		if (this.ticksExisted % 20 == 0) {
			this.tickAnger();
		}

		if ((this.ticksExisted + this.getEntityId()) % 120 == 0) {
			applyDarknessAround(w, new Vec3d(this.posX, this.posY, this.posZ), 20.0D);
		}

		if (this.vibrationCooldown > 0) {
			--this.vibrationCooldown;
		}

		if (this.recentProjectile > 0) {
			--this.recentProjectile;
		}

		if (this.touchCooldown > 0) {
			--this.touchCooldown;
		}

		if (this.sniffCooldown > 0) {
			--this.sniffCooldown;
		}

		if (this.sonicCooldown > 0) {
			--this.sonicCooldown;
		}

		if (this.attackCooldown > 0) {
			--this.attackCooldown;
		}

		this.travelling = AeroVibrations.tick(w, this, this.travelling);
		int pose = this.getPose();

		if (pose != NONE) {
			this.tickPose(pose);
			return;
		}

		if (this.digCooldown > 0) {
			--this.digCooldown;
		}

		EntityLivingBase target = this.getAttackTarget();

		if (target != null && (!this.canTargetEntity(target) || this.angerAt(target) < ANGRY)) {
			if (!this.canTargetEntity(target)) {
				this.clearAnger(target);
			}

			this.setAttackTarget(null);
			target = null;
		}

		Entity angry = this.angryAt();

		if (target == null && angry instanceof EntityLivingBase) {
			// roar first, then hunt
			this.roarTarget = angry;
			this.roarSoundDelay = 25;
			this.increaseAngerAt(angry, 20, false);
			this.getNavigator().clearPathEntity();
			this.setPose(ROARING, ROAR_TICKS);
			return;
		}

		if (target != null) {
			this.fight(target);
			return;
		}

		// calm (or agitated): investigate, sniff, wander or dig away
		if (this.digCooldown <= 0 && this.angerLevel() < AGITATED) {
			this.getNavigator().clearPathEntity();
			this.setPose(DIGGING, DIG_TICKS);
			this.playSound(AeroSounds.WARDEN_DIG, 5.0F, 1.0F);
			return;
		}

		EntityLivingBase smell = this.nearestAttackable();

		if (smell != null && this.sniffCooldown <= 0 && this.getNavigator().noPath()) {
			this.sniffCooldown = 100 + this.rand.nextInt(101);
			this.setPose(SNIFFING, SNIFF_TICKS);
			this.playSound(AeroSounds.WARDEN_SNIFF, 5.0F, 1.0F);
			return;
		}

		if (this.disturbance != null) {
			if (this.getDistanceSq(this.disturbance) < 4.0D) {
				this.disturbance = null;
			} else if (this.getNavigator().noPath() || this.ticksExisted % 20 == 0) {
				if (!this.getNavigator().tryMoveToXYZ(this.disturbance.getX() + 0.5D, this.disturbance.getY(),
						this.disturbance.getZ() + 0.5D, 0.7D)) {
					this.disturbance = null;
				}
			}

			return;
		}

		if (this.getNavigator().noPath() && this.rand.nextInt(120) == 0) {
			Vec3d v = net.minecraft.entity.ai.RandomPositionGenerator.func_191377_b(this, 10, 7);

			if (v != null) {
				this.getNavigator().tryMoveToXYZ(v.xCoord, v.yCoord, v.zCoord, 0.5D);
			}
		}
	}

	@Nullable
	private EntityLivingBase nearestAttackable() {
		List<EntityLivingBase> l = this.world.getEntitiesWithinAABB(EntityLivingBase.class,
				this.getEntityBoundingBox().expand(24.0D, 24.0D, 24.0D));
		EntityLivingBase best = null;
		double bestD = Double.MAX_VALUE;
		boolean bestPlayer = false;

		for (EntityLivingBase e : l) {
			if (!this.canTargetEntity(e)) {
				continue;
			}

			double d = this.getDistanceSqToEntity(e);
			boolean player = e instanceof EntityPlayer;

			if (d < 576.0D && (player && !bestPlayer || player == bestPlayer && d < bestD)) {
				best = e;
				bestD = d;
				bestPlayer = player;
			}
		}

		return best;
	}

	private void tickPose(int pose) {
		Entity t = pose == SONIC_BOOM ? this.getAttackTarget() : pose == ROARING ? this.roarTarget : null;

		if (t != null) {
			this.getLookHelper().setLookPositionWithEntity(t, 30.0F, 30.0F);
		}

		this.getNavigator().clearPathEntity();

		if (pose == ROARING && this.roarSoundDelay > 0 && --this.roarSoundDelay == 0) {
			this.playSound(AeroSounds.WARDEN_ROAR, 3.0F, 1.0F);
		}

		if (pose == SONIC_BOOM && !this.boomFired && BOOM_TICKS - this.poseTicks >= 34) {
			this.boomFired = true;
			this.fireSonicBoom();
		}

		if (--this.poseTicks > 0) {
			return;
		}

		this.setPose(NONE, 0);

		switch (pose) {
		case DIGGING:
			this.setDead();
			break;
		case ROARING:
			if (this.roarTarget instanceof EntityLivingBase && this.canTargetEntity(this.roarTarget)) {
				this.setAttackTarget((EntityLivingBase) this.roarTarget);
			}

			this.roarTarget = null;
			break;
		case SNIFFING:
			EntityLivingBase e = this.nearestAttackable();

			if (e != null) {
				double dx = e.posX - this.posX, dz = e.posZ - this.posZ;

				if (dx * dx + dz * dz < 36.0D && Math.abs(e.posY - this.posY) < 20.0D) {
					this.increaseAngerAt(e, 35, true);
				}

				if (this.disturbance == null) {
					this.disturbance = new BlockPos(e);
				}
			}

			break;
		case SONIC_BOOM:
			this.sonicCooldown = 40;
			break;
		default:
		}
	}

	private void fight(EntityLivingBase target) {
		this.getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
		double d = this.getDistanceSqToEntity(target);
		double reach = this.width * 2.0F * this.width * 2.0F + target.width;
		double dx = target.posX - this.posX, dz = target.posZ - this.posZ;
		boolean inBoomRange = dx * dx + dz * dz < 225.0D && Math.abs(target.posY - this.posY) < 20.0D;

		if (d <= reach + 0.5D) {
			this.getNavigator().clearPathEntity();

			if (this.attackCooldown <= 0) {
				this.attackCooldown = 18;
				this.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
				this.attackEntityAsMob(target);
			}

			return;
		}

		if (this.sonicCooldown <= 0 && inBoomRange) {
			this.boomFired = false;
			this.setPose(SONIC_BOOM, BOOM_TICKS);
			this.world.setEntityState(this, (byte) 62);
			this.playSound(AeroSounds.WARDEN_SONIC_CHARGE, 3.0F, 1.0F);
			return;
		}

		if (this.getNavigator().noPath() || this.ticksExisted % 10 == 0) {
			Path p = this.getNavigator().getPathToEntityLiving(target);

			if (p != null) {
				this.getNavigator().setPath(p, 1.2D);
			}
		}
	}

	private void fireSonicBoom() {
		EntityLivingBase target = this.getAttackTarget();

		if (target == null || !this.canTargetEntity(target)) {
			return;
		}

		double dx = target.posX - this.posX, dz = target.posZ - this.posZ;

		if (dx * dx + dz * dz >= 225.0D || Math.abs(target.posY - this.posY) >= 20.0D) {
			return;
		}

		Vec3d from = new Vec3d(this.posX, this.posY + 1.6D, this.posZ);
		Vec3d to = new Vec3d(target.posX, target.posY + target.getEyeHeight(), target.posZ);
		Vec3d d = to.subtract(from);
		double len = d.lengthVector();
		Vec3d n = d.normalize();

		if (this.world instanceof WorldServer) {
			for (int i = 1; i < MathHelper.floor(len) + 7; ++i) {
				Vec3d p = from.add(new Vec3d(n.xCoord * i, n.yCoord * i, n.zCoord * i));
				((WorldServer) this.world).spawnParticle(EnumParticleTypes.SONIC_BOOM, true, p.xCoord, p.yCoord, p.zCoord,
						1, 0.0D, 0.0D, 0.0D, 0.0D);
			}
		}

		this.playSound(AeroSounds.WARDEN_SONIC_BOOM, 3.0F, 1.0F);
		target.attackEntityFrom(sonicBoom(this), 10.0F);
		double kr = target.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue();
		double v = 0.5D * (1.0D - kr), h = 2.5D * (1.0D - kr);
		target.motionX += n.xCoord * h;
		target.motionY += n.yCoord * v;
		target.motionZ += n.zCoord * h;
		target.velocityChanged = true;
	}

	/** 1.20's sonic_boom damage: through armor and enchantments. */
	public static DamageSource sonicBoom(Entity warden) {
		return DamageSource.aeroSonicBoom(warden);
	}

	public boolean attackEntityAsMob(Entity entityIn) {
		this.world.setEntityState(this, (byte) 4);
		this.playSound(AeroSounds.WARDEN_ATTACK_IMPACT, 10.0F, this.getSoundPitch());
		this.sonicCooldown = Math.max(this.sonicCooldown, 40);
		boolean hit = super.attackEntityAsMob(entityIn);

		if (hit && entityIn instanceof EntityLivingBase) {
			// attack knockback 1.5
			((EntityLivingBase) entityIn).knockBack(this, 0.75F, MathHelper.sin(this.rotationYaw * 0.017453292F),
					-MathHelper.cos(this.rotationYaw * 0.017453292F));
		}

		return hit;
	}

	// ---------------------------------------------------------------- client

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (this.world.isRemote) {
			int pose = this.getPose();

			if (pose != this.clientPose) {
				this.clientPose = pose;
				this.poseAnimationTicks = 0;
			} else {
				++this.poseAnimationTicks;
			}

			if (this.ticksExisted % this.heartBeatDelay() == 0) {
				this.heartAnimation = 10;

				if (!this.isSilent()) {
					this.world.playSound(this.posX, this.posY, this.posZ, AeroSounds.WARDEN_HEARTBEAT,
							this.getSoundCategory(), 5.0F, this.getSoundPitch(), false);
				}
			}

			this.tendrilAnimationO = this.tendrilAnimation;

			if (this.tendrilAnimation > 0) {
				--this.tendrilAnimation;
			}

			this.heartAnimationO = this.heartAnimation;

			if (this.heartAnimation > 0) {
				--this.heartAnimation;
			}

			if (this.attackAnimation > 0) {
				--this.attackAnimation;
			}

			if (pose == EMERGING || pose == DIGGING) {
				this.diggingParticles();
			}
		}
	}

	private int heartBeatDelay() {
		float f = (float) this.getClientAnger() / (float) ANGRY;
		return 40 - MathHelper.floor(MathHelper.clamp(f, 0.0F, 1.0F) * 30.0F);
	}

	public float getTendrilAnimation(float partialTicks) {
		return (this.tendrilAnimationO + (this.tendrilAnimation - this.tendrilAnimationO) * partialTicks) / 10.0F;
	}

	public float getHeartAnimation(float partialTicks) {
		return (this.heartAnimationO + (this.heartAnimation - this.heartAnimationO) * partialTicks) / 10.0F;
	}

	private void diggingParticles() {
		IBlockState below = this.world.getBlockState(new BlockPos(this).down());

		if (below.getMaterial() == Material.AIR) {
			return;
		}

		for (int i = 0; i < 30; ++i) {
			double x = this.posX + (this.rand.nextDouble() - 0.5D) * 2.0D;
			double z = this.posZ + (this.rand.nextDouble() - 0.5D) * 2.0D;
			this.world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, x, this.posY, z, 0.0D, 0.0D, 0.0D,
					Block.getStateId(below));
		}
	}

	public void handleStatusUpdate(byte id) {
		if (id == 4) {
			this.attackAnimation = 10;
		} else if (id == 61) {
			this.tendrilAnimation = 10;
		} else if (id == 62) {
			this.poseAnimationTicks = 0;
		} else {
			super.handleStatusUpdate(id);
		}
	}

	// ---------------------------------------------------------------- the rest

	/** Darkness for the survival and adventure players within {@code radius} (not those who have 10+ seconds left). */
	public static void applyDarknessAround(World world, Vec3d pos, double radius) {
		if (world.isRemote) {
			return;
		}

		for (EntityPlayer p : world.playerEntities) {
			if (!(p instanceof EntityPlayerMP) || p.isSpectator() || p.capabilities.isCreativeMode) {
				continue;
			}

			if (p.getDistanceSq(pos.xCoord, pos.yCoord, pos.zCoord) < radius * radius) {
				PotionEffect had = p.getActivePotionEffect(AeroPotions.DARKNESS);

				if (had == null || had.getDuration() < 200) {
					p.addPotionEffect(new PotionEffect(AeroPotions.DARKNESS, 260, 0, false, false));
				}
			}
		}
	}

	/**
	 * 1.20's SpawnUtil.trySpawnMob for a shrieker's warden: up to {@code tries}
	 * spots within {@code dxz} across and {@code dy} up or down, on top of
	 * something solid with room above. It emerges from the ground.
	 */
	@Nullable
	public static EntityWarden trySpawnNear(World world, BlockPos pos, int tries, int dxz, int dy) {
		for (int t = 0; t < tries; ++t) {
			int x = pos.getX() + world.rand.nextInt(dxz * 2 + 1) - dxz;
			int z = pos.getZ() + world.rand.nextInt(dxz * 2 + 1) - dxz;

			for (int y = pos.getY() + dy; y >= pos.getY() - dy; --y) {
				BlockPos p = new BlockPos(x, y, z);
				IBlockState below = world.getBlockState(p.down());

				if (!below.getMaterial().blocksMovement() || below.getMaterial() == Material.LEAVES
						|| below.getBlock() == AeroBlocks11c.SCULK_SHRIEKER) {
					continue;
				}

				if (world.getBlockState(p).getMaterial().isLiquid()) {
					continue;
				}

				EntityWarden w = new EntityWarden(world);
				w.setLocationAndAngles(x + 0.5D, y, z + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);

				if (world.getCollisionBoxes(w, w.getEntityBoundingBox()).isEmpty()
						&& !world.containsAnyLiquid(w.getEntityBoundingBox())) {
					w.onInitialSpawn(world.getDifficultyForLocation(p), null);
					w.emerge();
					world.spawnEntityInWorld(w);
					return w;
				}

				break;
			}
		}

		return null;
	}

	/** Comes out of the ground (spawned by a shrieker). */
	public void emerge() {
		this.setPose(EMERGING, EMERGE_TICKS);
		this.digCooldown = 1200;
		this.playSound(AeroSounds.WARDEN_EMERGE, 5.0F, 1.0F);
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		this.digCooldown = 1200;
		return super.onInitialSpawn(difficulty, livingdata);
	}

	protected boolean canDespawn() {
		return false;
	}

	public boolean canBreatheUnderwater() {
		return true;
	}

	protected boolean isValidLightLevel() {
		return true;
	}

	public float getEyeHeight() {
		return 2.4F;
	}

	protected SoundEvent getAmbientSound() {
		if (this.getPose() == ROARING || this.isDiggingOrEmerging()) {
			return null;
		}

		int a = this.angerLevel();
		return a >= ANGRY ? AeroSounds.WARDEN_ANGRY : a >= AGITATED ? AeroSounds.WARDEN_AGITATED : AeroSounds.WARDEN_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.WARDEN_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.WARDEN_DEATH;
	}

	protected void playStepSound(BlockPos pos, Block blockIn) {
		this.playSound(AeroSounds.WARDEN_STEP, 10.0F, 1.0F);
	}

	protected float getSoundVolume() {
		return 4.0F;
	}

	protected Item getDropItem() {
		return Item.getItemFromBlock(AeroBlocks11c.SCULK_CATALYST);
	}

	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		this.entityDropItem(new net.minecraft.item.ItemStack(AeroBlocks11c.SCULK_CATALYST), 0.0F);
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		NBTTagList l = new NBTTagList();

		for (Map.Entry<EaglercraftUUID, Integer> en : this.anger.entrySet()) {
			NBTTagCompound t = new NBTTagCompound();
			t.setString("uuid", en.getKey().toString());
			t.setInteger("anger", en.getValue().intValue());
			l.appendTag(t);
		}

		NBTTagCompound am = new NBTTagCompound();
		am.setTag("suspects", l);
		compound.setTag("anger", am);
		compound.setInteger("AeroDigCooldown", this.digCooldown);
		compound.setByte("AeroPose", (byte) this.getPose());
		compound.setInteger("AeroPoseTicks", this.poseTicks);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.anger.clear();
		NBTTagList l = compound.getCompoundTag("anger").getTagList("suspects", 10);

		for (int i = 0; i < l.tagCount(); ++i) {
			NBTTagCompound t = l.getCompoundTagAt(i);

			try {
				this.anger.put(EaglercraftUUID.fromString(t.getString("uuid")), Integer.valueOf(t.getInteger("anger")));
			} catch (Exception e) {
			}
		}

		if (compound.hasKey("AeroDigCooldown")) {
			this.digCooldown = compound.getInteger("AeroDigCooldown");
		}

		int p = compound.getByte("AeroPose");

		if (p == EMERGING || p == DIGGING) {
			this.setPose(p, compound.getInteger("AeroPoseTicks"));
		}
	}

	public void onUpdate() {
		super.onUpdate();

		if (!this.world.isRemote && this.ticksExisted % 40 == 0 && !this.anger.isEmpty()) {
			// find the suspects again after loading (by their ids)
			List<Entity> near = this.world.getEntitiesWithinAABBExcludingEntity(this,
					this.getEntityBoundingBox().expandXyz(64.0D));

			for (Entity e : near) {
				if (this.anger.containsKey(e.getUniqueID())) {
					this.suspects.put(e.getUniqueID(), e);
				}
			}

			for (EntityPlayer pl : this.world.playerEntities) {
				if (this.anger.containsKey(pl.getUniqueID())) {
					this.suspects.put(pl.getUniqueID(), pl);
				}
			}
		}
	}
}
