package net.minecraft.client.particle;

import net.minecraft.init.AeroSounds;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): drips under pointed dripstone (water or lava:
 * hanging at the tip, then falling, landing with 1.20's drip sound and a
 * splash), and powder snow's snowflakes. Drawn with 1.12's drip and generic
 * sprites, in 1.20's colors.
 */
public class ParticleAeroDripstone extends Particle {
	/** 0 water hanging, 1 water falling, 2 lava hanging, 3 lava falling. */
	private final int kind;

	ParticleAeroDripstone(World w, double x, double y, double z, int kind) {
		super(w, x, y, z, 0.0D, 0.0D, 0.0D);
		this.kind = kind;
		this.motionX = this.motionY = this.motionZ = 0.0D;
		this.setSize(0.01F, 0.01F);
		boolean lava = kind >= 2;

		if (lava) {
			this.setRBGColorF(1.0F, 0.2857143F, 0.083333336F);
		} else {
			this.setRBGColorF(0.2F, 0.3F, 1.0F);
		}

		if (kind % 2 == 0) {
			this.particleGravity = 0.06F * 0.02F;
			this.particleMaxAge = 40;
			this.setParticleTextureIndex(113);
		} else {
			this.particleGravity = 0.06F;
			this.particleMaxAge = (int) (64.0D / (Math.random() * 0.8D + 0.2D));
			this.setParticleTextureIndex(112);
		}
	}

	public int getBrightnessForRender(float partialTicks) {
		return this.kind >= 2 ? 15728880 : super.getBrightnessForRender(partialTicks);
	}

	public void onUpdate() {
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;

		if (this.particleMaxAge-- <= 0) {
			this.setExpired();

			if (this.kind % 2 == 0) {
				this.worldObj.spawnParticle(this.kind == 0 ? EnumParticleTypes.FALLING_DRIPSTONE_WATER
						: EnumParticleTypes.FALLING_DRIPSTONE_LAVA, this.posX, this.posY, this.posZ, 0.0D, 0.0D, 0.0D);
			}

			return;
		}

		this.motionY -= (double) this.particleGravity;

		if (this.kind % 2 == 0) {
			// 1.20's DripHangParticle: it barely moves while it hangs (lava cools from orange to red)
			this.motionX *= 0.02D;
			this.motionY *= 0.02D;
			this.motionZ *= 0.02D;

			if (this.kind == 2) {
				float f = (float) this.particleMaxAge / 40.0F;
				this.setRBGColorF(1.0F, 0.2857143F * f + 0.05F, 0.083333336F * f);
			}
		}

		this.moveEntity(this.motionX, this.motionY, this.motionZ);

		if (this.kind % 2 == 1 && (this.isCollided || this.worldObj.getBlockState(new net.minecraft.util.math.BlockPos(
				this.posX, this.posY, this.posZ)).getMaterial().isLiquid())) {
			this.setExpired();
			boolean lava = this.kind == 3;
			this.worldObj.spawnParticle(lava ? EnumParticleTypes.LAVA : EnumParticleTypes.WATER_SPLASH, this.posX,
					this.posY, this.posZ, 0.0D, 0.0D, 0.0D);
			float volume = 0.3F + this.rand.nextFloat() * 0.7F;
			this.worldObj.playSound(this.posX, this.posY, this.posZ,
					lava ? AeroSounds.POINTED_DRIPSTONE_DRIP_LAVA : AeroSounds.POINTED_DRIPSTONE_DRIP_WATER,
					SoundCategory.BLOCKS, volume, 1.0F, false);
			return;
		}

		this.motionX *= 0.98D;
		this.motionY *= 0.98D;
		this.motionZ *= 0.98D;
	}

	public static class Factory implements IParticleFactory {
		private final int kind;

		public Factory(int kind) {
			this.kind = kind;
		}

		public Particle createParticle(int id, World w, double x, double y, double z, double xs, double ys, double zs,
				int... args) {
			return new ParticleAeroDripstone(w, x, y, z, this.kind);
		}
	}

	/** 1.20's SnowflakeParticle: a white speck that drifts down and slows. */
	public static class Snowflake extends Particle {
		Snowflake(World w, double x, double y, double z, double xs, double ys, double zs) {
			super(w, x, y, z, 0.0D, 0.0D, 0.0D);
			this.particleGravity = 0.225F;
			this.motionX = xs + (Math.random() * 2.0D - 1.0D) * 0.05D;
			this.motionY = ys + (Math.random() * 2.0D - 1.0D) * 0.05D;
			this.motionZ = zs + (Math.random() * 2.0D - 1.0D) * 0.05D;
			this.particleScale *= 0.75F * (this.rand.nextFloat() * 0.5F + 0.5F);
			this.particleMaxAge = (int) (16.0D / (this.rand.nextFloat() * 0.8D + 0.2D)) + 2;
			this.setRBGColorF(0.923F, 0.964F, 0.999F);
			this.setParticleTextureIndex(this.rand.nextInt(4));
		}

		public void onUpdate() {
			this.prevPosX = this.posX;
			this.prevPosY = this.posY;
			this.prevPosZ = this.posZ;

			if (this.particleAge++ >= this.particleMaxAge) {
				this.setExpired();
				return;
			}

			this.motionY -= 0.04D * (double) this.particleGravity;
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.95D;
			this.motionY *= 0.95D;
			this.motionZ *= 0.95D;

			if (this.isCollided) {
				this.motionX *= 0.7D;
				this.motionZ *= 0.7D;
			}
		}
	}

	public static class SnowflakeFactory implements IParticleFactory {
		public Particle createParticle(int id, World w, double x, double y, double z, double xs, double ys, double zs,
				int... args) {
			return new Snowflake(w, x, y, z, xs, ys, zs);
		}
	}
}
