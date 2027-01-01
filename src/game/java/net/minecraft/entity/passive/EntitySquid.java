package net.minecraft.entity.passive;

import javax.annotation.Nullable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.datafix.DataFixer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.storage.loot.LootTableList;

public class EntitySquid extends EntityWaterMob {
	public float squidPitch;
	public float prevSquidPitch;
	public float squidYaw;
	public float prevSquidYaw;

	/**
	 * appears to be rotation in radians; we already have pitch & yaw, so this
	 * completes the triumvirate.
	 */
	public float squidRotation;

	/** previous squidRotation in radians */
	public float prevSquidRotation;

	/** angle of the tentacles in radians */
	public float tentacleAngle;

	/** the last calculated angle of the tentacles in radians */
	public float lastTentacleAngle;
	private float randomMotionSpeed;

	/** change in squidRotation in radians. */
	private float rotationVelocity;
	private float rotateSpeed;
	private float randomMotionVecX;
	private float randomMotionVecY;
	private float randomMotionVecZ;

	public EntitySquid(World worldIn) {
		super(worldIn);
		this.setSize(0.8F, 0.8F);
		this.rand.setSeed((long) (1 + this.getEntityId()));
		this.rotationVelocity = 1.0F / (this.rand.nextFloat() + 1.0F) * 0.2F;
	}

	public static void registerFixesSquid(DataFixer fixer) {
		EntityLiving.registerFixesMob(fixer, EntitySquid.class);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntitySquid.AIMoveRandom(this));
		this.tasks.addTask(1, new EntitySquid.AIFlee(this));
	}

	// ---------------------------------------------------------------- Aero Client (Minecraft 1.20)

	/** 1.20: a squid hit by a mob or player squirts a cloud of ink and swims away. */
	public boolean attackEntityFrom(DamageSource source, float amount) {
		if (super.attackEntityFrom(source, amount)) {
			if (!this.world.isRemote && this.getAITarget() != null) {
				this.spawnInk();
			}

			return true;
		}

		return false;
	}

	protected net.minecraft.util.EnumParticleTypes getInkParticle() {
		return net.minecraft.util.EnumParticleTypes.SQUID_INK;
	}

	protected SoundEvent getSquirtSound() {
		return net.minecraft.init.AeroSounds.SQUID_SQUIRT;
	}

	private net.minecraft.util.math.Vec3d rotateVector(net.minecraft.util.math.Vec3d v) {
		return v.rotatePitch(this.prevSquidPitch * 0.017453292F).rotateYaw(-this.prevRenderYawOffset * 0.017453292F);
	}

	/** 1.20's Squid.spawnInk. */
	private void spawnInk() {
		this.playSound(this.getSquirtSound(), this.getSoundVolume(), this.getSoundPitch());

		if (!(this.world instanceof net.minecraft.world.WorldServer)) {
			return;
		}

		net.minecraft.util.math.Vec3d at = this.rotateVector(new net.minecraft.util.math.Vec3d(0.0D, -1.0D, 0.0D))
				.addVector(this.posX, this.posY, this.posZ);

		for (int i = 0; i < 30; ++i) {
			net.minecraft.util.math.Vec3d dir = this.rotateVector(new net.minecraft.util.math.Vec3d(
					(double) this.rand.nextFloat() * 0.6D - 0.3D, -1.0D, (double) this.rand.nextFloat() * 0.6D - 0.3D));
			double speed = 0.3D + (double) (this.rand.nextFloat() * 2.0F);
			((net.minecraft.world.WorldServer) this.world).spawnParticle(this.getInkParticle(), at.xCoord,
					at.yCoord + 0.5D, at.zCoord, 0, dir.xCoord * speed, dir.yCoord * speed, dir.zCoord * speed,
					0.10000000149011612D);
		}
	}

	/** 1.20's SquidFleeGoal: swim away from whoever hurt it. */
	static class AIFlee extends EntityAIBase {
		private final EntitySquid squid;
		private int fleeTicks;

		AIFlee(EntitySquid squid) {
			this.squid = squid;
		}

		public boolean shouldExecute() {
			net.minecraft.entity.EntityLivingBase by = this.squid.getAITarget();
			return this.squid.isInWater() && by != null && this.squid.getDistanceSqToEntity(by) < 100.0D;
		}

		public void startExecuting() {
			this.fleeTicks = 0;
		}

		public void updateTask() {
			++this.fleeTicks;
			net.minecraft.entity.EntityLivingBase by = this.squid.getAITarget();

			if (by == null) {
				return;
			}

			double vx = this.squid.posX - by.posX, vy = this.squid.posY - by.posY, vz = this.squid.posZ - by.posZ;
			net.minecraft.util.math.BlockPos ahead = new net.minecraft.util.math.BlockPos(this.squid.posX + vx,
					this.squid.posY + vy, this.squid.posZ + vz);
			net.minecraft.block.state.IBlockState st = this.squid.world.getBlockState(ahead);
			boolean air = st.getMaterial() == net.minecraft.block.material.Material.AIR;

			if (st.getMaterial() == net.minecraft.block.material.Material.WATER || air) {
				double d = Math.sqrt(vx * vx + vy * vy + vz * vz);

				if (d > 0.0D) {
					double e = 3.0D;

					if (d > 5.0D) {
						e -= (d - 5.0D) / 5.0D;
					}

					if (e > 0.0D) {
						vx = vx / d * e;
						vy = vy / d * e;
						vz = vz / d * e;
					}
				}

				if (air) {
					vy = 0.0D;
				}

				this.squid.setMovementVector((float) vx / 20.0F, (float) vy / 20.0F, (float) vz / 20.0F);
			}

			if (this.fleeTicks % 10 == 5 && this.squid.world instanceof net.minecraft.world.WorldServer) {
				((net.minecraft.world.WorldServer) this.squid.world).spawnParticle(
						net.minecraft.util.EnumParticleTypes.WATER_BUBBLE, this.squid.posX, this.squid.posY,
						this.squid.posZ, 1, 0.0D, 0.0D, 0.0D, 0.0D);
			}
		}
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
	}

	public float getEyeHeight() {
		return this.height * 0.5F;
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_SQUID_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource p_184601_1_) {
		return SoundEvents.ENTITY_SQUID_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_SQUID_DEATH;
	}

	/**
	 * Returns the volume for the sounds this mob makes.
	 */
	protected float getSoundVolume() {
		return 0.4F;
	}

	/**
	 * returns if this entity triggers Block.onEntityWalking on the blocks they walk
	 * on. used for spiders and wolves to prevent them from trampling crops
	 */
	protected boolean canTriggerWalking() {
		return false;
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return LootTableList.ENTITIES_SQUID;
	}

	/**
	 * Called frequently so the entity can update its state every tick as required.
	 * For example, zombies and skeletons use this to react to sunlight and start to
	 * burn.
	 */
	public void onLivingUpdate() {
		super.onLivingUpdate();
		this.prevSquidPitch = this.squidPitch;
		this.prevSquidYaw = this.squidYaw;
		this.prevSquidRotation = this.squidRotation;
		this.lastTentacleAngle = this.tentacleAngle;
		this.squidRotation += this.rotationVelocity;

		if ((double) this.squidRotation > (Math.PI * 2D)) {
			if (this.world.isRemote) {
				this.squidRotation = ((float) Math.PI * 2F);
			} else {
				this.squidRotation = (float) ((double) this.squidRotation - (Math.PI * 2D));

				if (this.rand.nextInt(10) == 0) {
					this.rotationVelocity = 1.0F / (this.rand.nextFloat() + 1.0F) * 0.2F;
				}

				this.world.setEntityState(this, (byte) 19);
			}
		}

		if (this.inWater) {
			if (this.squidRotation < (float) Math.PI) {
				float f = this.squidRotation / (float) Math.PI;
				this.tentacleAngle = MathHelper.sin(f * f * (float) Math.PI) * (float) Math.PI * 0.25F;

				if ((double) f > 0.75D) {
					this.randomMotionSpeed = 1.0F;
					this.rotateSpeed = 1.0F;
				} else {
					this.rotateSpeed *= 0.8F;
				}
			} else {
				this.tentacleAngle = 0.0F;
				this.randomMotionSpeed *= 0.9F;
				this.rotateSpeed *= 0.99F;
			}

			if (!this.world.isRemote) {
				this.motionX = (double) (this.randomMotionVecX * this.randomMotionSpeed);
				this.motionY = (double) (this.randomMotionVecY * this.randomMotionSpeed);
				this.motionZ = (double) (this.randomMotionVecZ * this.randomMotionSpeed);
			}

			float f1 = MathHelper.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ);
			this.renderYawOffset += (-((float) MathHelper.atan2(this.motionX, this.motionZ)) * (180F / (float) Math.PI)
					- this.renderYawOffset) * 0.1F;
			this.rotationYaw = this.renderYawOffset;
			this.squidYaw = (float) ((double) this.squidYaw + Math.PI * (double) this.rotateSpeed * 1.5D);
			this.squidPitch += (-((float) MathHelper.atan2((double) f1, this.motionY)) * (180F / (float) Math.PI)
					- this.squidPitch) * 0.1F;
		} else {
			this.tentacleAngle = MathHelper.abs(MathHelper.sin(this.squidRotation)) * (float) Math.PI * 0.25F;

			if (!this.world.isRemote) {
				this.motionX = 0.0D;
				this.motionZ = 0.0D;

				if (this.isPotionActive(MobEffects.LEVITATION)) {
					this.motionY += 0.05D
							* (double) (this.getActivePotionEffect(MobEffects.LEVITATION).getAmplifier() + 1)
							- this.motionY;
				} else if (!this.hasNoGravity()) {
					this.motionY -= 0.08D;
				}

				this.motionY *= 0.9800000190734863D;
			}

			this.squidPitch = (float) ((double) this.squidPitch + (double) (-90.0F - this.squidPitch) * 0.02D);
		}
	}

	public void func_191986_a(float p_191986_1_, float p_191986_2_, float p_191986_3_) {
		this.moveEntity(MoverType.SELF, this.motionX, this.motionY, this.motionZ);
	}

	/**
	 * Checks if the entity's current position is a valid location to spawn this
	 * entity.
	 */
	public boolean getCanSpawnHere() {
		return this.posY > 45.0D && this.posY < (double) this.world.getSeaLevel() && super.getCanSpawnHere();
	}

	public void handleStatusUpdate(byte id) {
		if (id == 19) {
			this.squidRotation = 0.0F;
		} else {
			super.handleStatusUpdate(id);
		}
	}

	public void setMovementVector(float randomMotionVecXIn, float randomMotionVecYIn, float randomMotionVecZIn) {
		this.randomMotionVecX = randomMotionVecXIn;
		this.randomMotionVecY = randomMotionVecYIn;
		this.randomMotionVecZ = randomMotionVecZIn;
	}

	public boolean hasMovementVector() {
		return this.randomMotionVecX != 0.0F || this.randomMotionVecY != 0.0F || this.randomMotionVecZ != 0.0F;
	}

	static class AIMoveRandom extends EntityAIBase {
		private final EntitySquid squid;

		public AIMoveRandom(EntitySquid p_i45859_1_) {
			this.squid = p_i45859_1_;
		}

		public boolean shouldExecute() {
			return true;
		}

		public void updateTask() {
			int i = this.squid.getAge();

			if (i > 100) {
				this.squid.setMovementVector(0.0F, 0.0F, 0.0F);
			} else if (this.squid.getRNG().nextInt(50) == 0 || !this.squid.inWater || !this.squid.hasMovementVector()) {
				float f = this.squid.getRNG().nextFloat() * ((float) Math.PI * 2F);
				float f1 = MathHelper.cos(f) * 0.2F;
				float f2 = -0.1F + this.squid.getRNG().nextFloat() * 0.2F;
				float f3 = MathHelper.sin(f) * 0.2F;
				this.squid.setMovementVector(f1, f2, f3);
			}
		}
	}
}
