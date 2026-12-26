package net.minecraft.tileentity;

import java.util.List;

import javax.annotation.Nullable;

import com.google.common.collect.Lists;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.block.AeroWaterlogging;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroPotions;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the conduit (1.20's ConduitBlockEntity).
 * Every 2 seconds it checks its frame: the 3x3x3 around it must be water, and
 * prismarine, prismarine bricks, dark prismarine or sea lanterns on the three
 * rings 2 blocks out (42 places) make the frame. With 16 or more it is active
 * and gives Conduit Power to every player in water or rain within 16 blocks
 * for every 7 frame blocks (up to 96); with all 42 it also hunts: a hostile
 * mob in water within 8 blocks takes 4 damage every 2 seconds.
 */
public class TileEntityConduit extends TileEntityAero implements ITickable {
	private static final Block[] VALID_BLOCKS = new Block[] { Blocks.PRISMARINE, Blocks.SEA_LANTERN };
	public int tickCount;
	private float activeRotation;
	private boolean isActive;
	private boolean isHunting;
	private final List<BlockPos> effectBlocks = Lists.<BlockPos>newArrayList();
	@Nullable
	private EntityLivingBase destroyTarget;
	@Nullable
	private EaglercraftUUID destroyTargetUUID;
	private long nextAmbientSoundActivation;

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.destroyTargetUUID = compound.hasUniqueId("Target") ? compound.getUniqueId("Target") : null;
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);

		if (this.destroyTarget != null) {
			compound.setUniqueId("Target", this.destroyTarget.getUniqueID());
		}

		return compound;
	}

	public void update() {
		++this.tickCount;
		long time = this.world.getTotalWorldTime();

		if (this.world.isRemote) {
			if (time % 40L == 0L) {
				this.isActive = this.updateShape();
				this.isHunting = this.effectBlocks.size() >= 42;
			}

			this.updateClientTarget();
			this.animationTick();

			if (this.isActive) {
				++this.activeRotation;
			}

			return;
		}

		if (time % 40L == 0L) {
			boolean active = this.updateShape();

			if (active != this.isActive) {
				this.playSound(active ? AeroSounds.CONDUIT_ACTIVATE : AeroSounds.CONDUIT_DEACTIVATE);
			}

			this.isActive = active;
			this.isHunting = this.effectBlocks.size() >= 42;

			if (active) {
				this.applyEffects();
				this.updateDestroyTarget();
			}
		}

		if (this.isActive) {
			if (time % 80L == 0L) {
				this.playSound(AeroSounds.CONDUIT_AMBIENT);
			}

			if (time > this.nextAmbientSoundActivation) {
				this.nextAmbientSoundActivation = time + 60L + (long) this.world.rand.nextInt(40);
				this.playSound(AeroSounds.CONDUIT_AMBIENT_SHORT);
			}
		}
	}

	private void playSound(SoundEvent sound) {
		this.world.playSound((EntityPlayer) null, this.pos, sound, SoundCategory.BLOCKS, 1.0F, 1.0F);
	}

	/** 1.20's isWaterAt: water, or a block with water in it. */
	private boolean isWaterAt(BlockPos p) {
		return AeroWaterlogging.asFluid(this.world.getBlockState(p)).getMaterial() == Material.WATER;
	}

	/** 1.20: prismarine (all three kinds) and sea lanterns. */
	public static boolean isFrameBlock(IBlockState state) {
		Block b = state.getBlock();

		for (Block valid : VALID_BLOCKS) {
			if (b == valid) {
				return true;
			}
		}

		return false;
	}

	private boolean updateShape() {
		this.effectBlocks.clear();

		for (int i = -1; i <= 1; ++i) {
			for (int j = -1; j <= 1; ++j) {
				for (int k = -1; k <= 1; ++k) {
					if (!this.isWaterAt(this.pos.add(i, j, k))) {
						return false;
					}
				}
			}
		}

		for (int j1 = -2; j1 <= 2; ++j1) {
			for (int k1 = -2; k1 <= 2; ++k1) {
				for (int l1 = -2; l1 <= 2; ++l1) {
					int i2 = Math.abs(j1);
					int l = Math.abs(k1);
					int i1 = Math.abs(l1);

					if ((i2 > 1 || l > 1 || i1 > 1) && (j1 == 0 && (l == 2 || i1 == 2) || k1 == 0 && (i2 == 2 || i1 == 2)
							|| l1 == 0 && (i2 == 2 || l == 2))) {
						BlockPos p = this.pos.add(j1, k1, l1);

						if (isFrameBlock(this.world.getBlockState(p))) {
							this.effectBlocks.add(p);
						}
					}
				}
			}
		}

		return this.effectBlocks.size() >= 16;
	}

	/** The range of the effect: 16 blocks for every 7 frame blocks. */
	public int range() {
		return this.effectBlocks.size() / 7 * 16;
	}

	private void applyEffects() {
		int j = this.range();
		AxisAlignedBB box = new AxisAlignedBB(this.pos).expandXyz((double) j).addCoord(0.0D, 256.0D, 0.0D);

		for (EntityPlayer player : this.world.getEntitiesWithinAABB(EntityPlayer.class, box)) {
			if (this.pos.distanceSq(new BlockPos(player)) < (double) (j * j) && player.isWet()) {
				player.addPotionEffect(new PotionEffect(AeroPotions.CONDUIT_POWER, 260, 0, true, true));
			}
		}
	}

	private void updateDestroyTarget() {
		EntityLivingBase old = this.destroyTarget;

		if (this.effectBlocks.size() < 42) {
			this.destroyTarget = null;
		} else if (this.destroyTarget == null && this.destroyTargetUUID != null) {
			this.destroyTarget = this.findDestroyTarget(this.destroyTargetUUID);
			this.destroyTargetUUID = null;
		} else if (this.destroyTarget == null) {
			List<EntityLivingBase> list = this.world.getEntitiesWithinAABB(EntityLivingBase.class, this.destroyRange(),
					e -> e instanceof IMob && e.isWet());

			if (!list.isEmpty()) {
				this.destroyTarget = list.get(this.world.rand.nextInt(list.size()));
			}
		} else if (!this.destroyTarget.isEntityAlive()
				|| this.pos.distanceSq(new BlockPos(this.destroyTarget)) >= 64.0D) {
			this.destroyTarget = null;
		}

		if (this.destroyTarget != null) {
			this.world.playSound((EntityPlayer) null, this.destroyTarget.posX, this.destroyTarget.posY, this.destroyTarget.posZ,
					AeroSounds.CONDUIT_ATTACK_TARGET, SoundCategory.BLOCKS, 1.0F, 1.0F);
			this.destroyTarget.attackEntityFrom(DamageSource.magic, 4.0F);
		}

		if (old != this.destroyTarget) {
			this.sync();
		}
	}

	private void updateClientTarget() {
		if (this.destroyTargetUUID == null) {
			this.destroyTarget = null;
		} else if (this.destroyTarget == null || !this.destroyTarget.getUniqueID().equals(this.destroyTargetUUID)) {
			this.destroyTarget = this.findDestroyTarget(this.destroyTargetUUID);

			if (this.destroyTarget == null) {
				this.destroyTargetUUID = null;
			}
		}
	}

	private AxisAlignedBB destroyRange() {
		return new AxisAlignedBB(this.pos).expandXyz(8.0D);
	}

	@Nullable
	private EntityLivingBase findDestroyTarget(EaglercraftUUID uuid) {
		List<EntityLivingBase> list = this.world.getEntitiesWithinAABB(EntityLivingBase.class, this.destroyRange(),
				e -> e.getUniqueID().equals(uuid));
		return list.size() == 1 ? list.get(0) : null;
	}

	/** The nautilus particles flying in from the frame (and toward the target). */
	private void animationTick() {
		EaglercraftRandom r = this.world.rand;
		double d0 = (double) (MathHelper.sin((float) (this.tickCount + 35) * 0.1F) / 2.0F + 0.5F);
		d0 = (d0 * d0 + d0) * 0.30000001192092896D;
		double cx = (double) this.pos.getX() + 0.5D;
		double cy = (double) this.pos.getY() + 1.5D + d0;
		double cz = (double) this.pos.getZ() + 0.5D;

		for (BlockPos p : this.effectBlocks) {
			if (r.nextInt(50) == 0) {
				float f = -0.5F + r.nextFloat() + (float) (p.getX() - this.pos.getX());
				float f1 = -2.0F + r.nextFloat() + (float) (p.getY() - this.pos.getY());
				float f2 = -0.5F + r.nextFloat() + (float) (p.getZ() - this.pos.getZ());
				net.minecraft.client.particle.ParticleAeroOcean.nautilus(this.world, cx, cy, cz, (double) f, (double) f1,
						(double) f2);
			}
		}

		if (this.destroyTarget != null) {
			Entity t = this.destroyTarget;
			float f3 = (-0.5F + r.nextFloat()) * (3.0F + t.width);
			float f4 = -1.0F + r.nextFloat() * t.height;
			float f5 = (-0.5F + r.nextFloat()) * (3.0F + t.width);
			net.minecraft.client.particle.ParticleAeroOcean.nautilus(this.world, t.posX,
					t.posY + (double) t.getEyeHeight(), t.posZ, (double) f3, (double) f4, (double) f5);
		}
	}

	public boolean isActive() {
		return this.isActive;
	}

	public boolean isHunting() {
		return this.isHunting;
	}

	public int frameSize() {
		return this.effectBlocks.size();
	}

	@Nullable
	public EntityLivingBase getDestroyTarget() {
		return this.destroyTarget;
	}

	public float getActiveRotation(float partialTicks) {
		return (this.activeRotation + partialTicks) * -0.0375F;
	}

	public double getMaxRenderDistanceSquared() {
		return 65536.0D;
	}
}
