package net.minecraft.entity.passive;

import javax.annotation.Nullable;

import net.minecraft.block.material.Material;
import net.minecraft.init.AeroSounds;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the glow squid. A squid that glows (drawn at
 * full brightness, with sparkles around it) and drops glow ink sacs. When
 * hurt it squirts glowing turquoise ink and goes dark for 5 seconds. Spawns
 * in groups of 2-4 in pitch-dark water at y 30 and below.
 */
public class EntityGlowSquid extends EntitySquid {
	private static final DataParameter<Integer> DARK_TICKS = EntityDataManager.<Integer>createKey(12, DataSerializers.VARINT);

	public EntityGlowSquid(World worldIn) {
		super(worldIn);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(DARK_TICKS, Integer.valueOf(0));
	}

	public int getDarkTicks() {
		return ((Integer) this.dataManager.get(DARK_TICKS)).intValue();
	}

	private void setDarkTicks(int ticks) {
		this.dataManager.set(DARK_TICKS, Integer.valueOf(ticks));
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("DarkTicksRemaining", this.getDarkTicks());
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setDarkTicks(compound.getInteger("DarkTicksRemaining"));
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		int dark = this.getDarkTicks();

		if (dark > 0 && !this.world.isRemote) {
			this.setDarkTicks(dark - 1);
		}

		if (this.world.isRemote) {
			this.world.spawnParticle(EnumParticleTypes.GLOW, this.posX + (this.rand.nextDouble() * 2.0D - 1.0D) * 0.6D * (double) this.width,
					this.posY + this.rand.nextDouble() * (double) this.height,
					this.posZ + (this.rand.nextDouble() * 2.0D - 1.0D) * 0.6D * (double) this.width, 0.0D, 0.0D, 0.0D);
		}
	}

	public boolean attackEntityFrom(DamageSource source, float amount) {
		boolean hurt = super.attackEntityFrom(source, amount);

		if (hurt && !this.world.isRemote) {
			this.setDarkTicks(100);
		}

		return hurt;
	}

	/** 1.20's GlowSquidRenderer.getBlockLightLevel: full bright, fading back in after being hurt. */
	public int getBrightnessForRender() {
		int glow = (int) MathHelper.clampedLerp(0.0D, 15.0D, (double) (1.0F - (float) this.getDarkTicks() / 10.0F));
		int base = super.getBrightnessForRender();

		if (glow == 15) {
			return 15 << 20 | 15 << 4;
		}

		int sky = base >> 20 & 15;
		int block = Math.max(glow, base >> 4 & 15);
		return sky << 20 | block << 4;
	}

	protected EnumParticleTypes getInkParticle() {
		return EnumParticleTypes.GLOW_SQUID_INK;
	}

	protected SoundEvent getSquirtSound() {
		return AeroSounds.GLOW_SQUID_SQUIRT;
	}

	protected SoundEvent getAmbientSound() {
		return AeroSounds.GLOW_SQUID_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.GLOW_SQUID_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.GLOW_SQUID_DEATH;
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return null;
	}

	/** 1.20's loot: 1-3 glow ink sacs (+1 per Looting level). */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		int n = 1 + this.rand.nextInt(3) + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0);
		this.dropItem(AeroItems.GLOW_INK_SAC, n);
	}

	@Nullable
	protected Item getDropItem() {
		return AeroItems.GLOW_INK_SAC;
	}

	/** 1.20's checkGlowSquidSpawnRules: pitch-dark water at y 30 and below. */
	public boolean getCanSpawnHere() {
		BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);
		return this.posY <= (double) (this.world.getSeaLevel() - 33) && this.posY > 1.0D
				&& this.world.getLightFor(net.minecraft.world.EnumSkyBlock.SKY, pos) == 0
				&& this.world.getLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, pos) == 0
				&& this.world.getBlockState(pos).getMaterial() == Material.WATER && this.isNotColliding();
	}
}
