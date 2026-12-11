package net.minecraft.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the small particles of batch 5.
 * <ul>
 * <li>small flame: a candle's flame (1.20's FlameParticle at half size)</li>
 * <li>glow: the sparkles around a glow squid (1.20's GlowParticle, Mojang's
 * glow sprite, kept in the block atlas like the campfire smoke)</li>
 * <li>glow squid ink: the glowing turquoise ink cloud a hurt glow squid
 * squirts (1.20's SquidInkParticle, with 1.12's generic smoke sprites)</li>
 * </ul>
 */
public final class ParticleAero120 {
	private ParticleAero120() {
	}

	/** The glow sprite TextureMap adds to the block atlas. */
	public static final ResourceLocation GLOW_SPRITE = new ResourceLocation("particle/glow");

	public static class SmallFlameFactory implements IParticleFactory {
		public Particle createParticle(int particleID, World worldIn, double x, double y, double z, double xSpeed,
				double ySpeed, double zSpeed, int... args) {
			ParticleFlame p = new ParticleFlame(worldIn, x, y, z, xSpeed, ySpeed, zSpeed);
			p.multipleParticleScaleBy(0.5F);
			return p;
		}
	}

	/** 1.20's GlowParticle (glow squid version). */
	public static class Glow extends Particle {
		Glow(World world, double x, double y, double z, double xs, double ys, double zs) {
			super(world, x, y, z, 0.0D, 0.0D, 0.0D);
			this.motionX = xs;
			this.motionY = ys;
			this.motionZ = zs;
			this.particleScale *= 0.75F;
			this.particleGravity = 0.0F;
			this.canCollide = false;
			this.setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks()
					.getAtlasSprite(GLOW_SPRITE.toString()));
		}

		public int getFXLayer() {
			return 1;
		}

		public boolean isTransparent() {
			return true;
		}

		public void onUpdate() {
			this.prevPosX = this.posX;
			this.prevPosY = this.posY;
			this.prevPosZ = this.posZ;

			if (this.particleAge++ >= this.particleMaxAge) {
				this.setExpired();
				return;
			}

			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.96D;
			this.motionY *= 0.96D;
			this.motionZ *= 0.96D;
		}

		/** Brighter as it gets older, like a flame. */
		public int getBrightnessForRender(float partialTicks) {
			float f = MathHelper.clamp(((float) this.particleAge + partialTicks) / (float) this.particleMaxAge, 0.0F,
					1.0F);
			int i = super.getBrightnessForRender(partialTicks);
			int sky = i >> 16 & 255;
			int block = Math.min(240, (i & 255) + (int) (f * 15.0F * 16.0F));
			return block | sky << 16;
		}
	}

	public static class GlowFactory implements IParticleFactory {
		public Particle createParticle(int particleID, World worldIn, double x, double y, double z, double xSpeed,
				double ySpeed, double zSpeed, int... args) {
			Glow p = new Glow(worldIn, x, y, z, 0.5D - worldIn.rand.nextDouble(), ySpeed,
					0.5D - worldIn.rand.nextDouble());

			if (worldIn.rand.nextBoolean()) {
				p.setRBGColorF(0.6F, 1.0F, 0.8F);
			} else {
				p.setRBGColorF(0.08F, 0.4F, 0.4F);
			}

			p.motionY *= 0.2D;

			if (xSpeed == 0.0D && zSpeed == 0.0D) {
				p.motionX *= 0.1D;
				p.motionZ *= 0.1D;
			}

			p.particleMaxAge = (int) (8.0D / (worldIn.rand.nextDouble() * 0.8D + 0.2D));
			return p;
		}
	}

	/** 1.20's SquidInkParticle: a puff that slows down quickly, fades and sinks out of water. */
	public static class Ink extends Particle {
		private final boolean glow;

		Ink(World world, double x, double y, double z, double xs, double ys, double zs, boolean glow) {
			super(world, x, y, z, 0.0D, 0.0D, 0.0D);
			this.glow = glow;
			this.motionX = xs;
			this.motionY = ys;
			this.motionZ = zs;
			this.particleScale = 0.5F * 4.0F;
			this.particleAlpha = 1.0F;
			this.particleGravity = 0.0F;
			this.canCollide = false;
			this.particleMaxAge = (int) (0.5D * 12.0D / (Math.random() * 0.8D + 0.2D)) + 8;

			if (glow) {
				this.setRBGColorF(0.35F, 0.95F, 0.85F);
			} else {
				this.setRBGColorF(0.08F, 0.08F, 0.1F);
			}

			this.setParticleTextureIndex(7);
		}

		public boolean isTransparent() {
			return true;
		}

		public void onUpdate() {
			this.prevPosX = this.posX;
			this.prevPosY = this.posY;
			this.prevPosZ = this.posZ;

			if (this.particleAge++ >= this.particleMaxAge) {
				this.setExpired();
				return;
			}

			this.setParticleTextureIndex(7 - this.particleAge * 8 / this.particleMaxAge);

			if (this.particleAge > this.particleMaxAge / 2) {
				this.particleAlpha = 1.0F
						- ((float) this.particleAge - (float) (this.particleMaxAge / 2)) / (float) this.particleMaxAge;
			}

			if (this.worldObj.isAirBlock(new net.minecraft.util.math.BlockPos(this.posX, this.posY, this.posZ))) {
				this.motionY -= 0.0074D;
			}

			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.92D;
			this.motionY *= 0.92D;
			this.motionZ *= 0.92D;
		}

		public int getBrightnessForRender(float partialTicks) {
			return this.glow ? 0xF000F0 : super.getBrightnessForRender(partialTicks);
		}
	}

	public static class GlowInkFactory implements IParticleFactory {
		public Particle createParticle(int particleID, World worldIn, double x, double y, double z, double xSpeed,
				double ySpeed, double zSpeed, int... args) {
			return new Ink(worldIn, x, y, z, xSpeed, ySpeed, zSpeed, true);
		}
	}

	public static class InkFactory implements IParticleFactory {
		public Particle createParticle(int particleID, World worldIn, double x, double y, double z, double xSpeed,
				double ySpeed, double zSpeed, int... args) {
			return new Ink(worldIn, x, y, z, xSpeed, ySpeed, zSpeed, false);
		}
	}
}
