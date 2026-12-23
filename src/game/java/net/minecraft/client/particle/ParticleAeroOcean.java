package net.minecraft.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the particles of dolphins and the conduit.
 * <ul>
 * <li>dolphin: the blue specks a swimming dolphin leaves (1.20's
 * SuspendedTownParticle with the dolphin colors, the generic_0 sprite)</li>
 * <li>nautilus: the conduit's particles flying in from its frame and toward
 * what it hunts (1.20's FlyTowardsPositionParticle, Mojang's nautilus sprite,
 * kept in the block atlas like the glow sprite)</li>
 * </ul>
 * Both are made only on the client, where the dolphin and the conduit make
 * them.
 */
public final class ParticleAeroOcean {
	/** The nautilus sprite TextureMap adds to the block atlas. */
	public static final ResourceLocation NAUTILUS_SPRITE = new ResourceLocation("particle/nautilus");

	private ParticleAeroOcean() {
	}

	private static void add(World world, Particle p) {
		if (world.isRemote) {
			Minecraft.getMinecraft().effectRenderer.addEffect(p);
		}
	}

	public static void dolphin(World world, double x, double y, double z) {
		if (world.isRemote) {
			add(world, new Dolphin(world, x, y, z));
		}
	}

	public static void nautilus(World world, double x, double y, double z, double dx, double dy, double dz) {
		if (world.isRemote) {
			add(world, new Nautilus(world, x, y, z, dx, dy, dz));
		}
	}

	/** 1.20's SuspendedTownParticle (DolphinSpeedProvider). */
	static class Dolphin extends Particle {
		Dolphin(World world, double x, double y, double z) {
			super(world, x, y, z, 0.0D, 0.0D, 0.0D);
			this.particleRed = 0.3F;
			this.particleGreen = 0.5F;
			this.particleBlue = 1.0F;
			this.setSize(0.02F, 0.02F);
			this.particleScale *= this.rand.nextFloat() * 0.6F + 0.5F;
			this.motionX = 0.0D;
			this.motionY = 0.0D;
			this.motionZ = 0.0D;
			this.particleMaxAge = (int) (20.0D / (Math.random() * 0.8D + 0.2D)) / 2;
			this.setAlphaF(1.0F - this.rand.nextFloat() * 0.7F);
			this.setParticleTextureIndex(0);
		}

		public void onUpdate() {
			this.prevPosX = this.posX;
			this.prevPosY = this.posY;
			this.prevPosZ = this.posZ;

			if (this.particleMaxAge-- <= 0) {
				this.setExpired();
				return;
			}

			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.99D;
			this.motionY *= 0.99D;
			this.motionZ *= 0.99D;
		}
	}

	/** 1.20's FlyTowardsPositionParticle (NautilusProvider). */
	static class Nautilus extends Particle {
		private final double xStart, yStart, zStart;

		Nautilus(World world, double x, double y, double z, double dx, double dy, double dz) {
			super(world, x, y, z, 0.0D, 0.0D, 0.0D);
			this.motionX = dx;
			this.motionY = dy;
			this.motionZ = dz;
			this.xStart = x;
			this.yStart = y;
			this.zStart = z;
			this.prevPosX = x + dx;
			this.prevPosY = y + dy;
			this.prevPosZ = z + dz;
			this.posX = this.prevPosX;
			this.posY = this.prevPosY;
			this.posZ = this.prevPosZ;
			this.particleScale = 0.1F * (this.rand.nextFloat() * 0.5F + 0.2F) * 10.0F;
			float f = this.rand.nextFloat() * 0.6F + 0.4F;
			this.particleRed = 0.9F * f;
			this.particleGreen = 0.9F * f;
			this.particleBlue = f;
			this.canCollide = false;
			this.particleMaxAge = (int) (Math.random() * 10.0D) + 30;
			this.setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks()
					.getAtlasSprite(NAUTILUS_SPRITE.toString()));
		}

		public int getFXLayer() {
			return 1;
		}

		public void moveEntity(double x, double y, double z) {
			this.setEntityBoundingBox(this.getEntityBoundingBox().offset(x, y, z));
			this.resetPositionToBB();
		}

		public int getBrightnessForRender(float partialTicks) {
			int i = super.getBrightnessForRender(partialTicks);
			float f = (float) this.particleAge / (float) this.particleMaxAge;
			f = f * f;
			f = f * f;
			int j = i & 255;
			int k = i >> 16 & 255;
			k += (int) (f * 15.0F * 16.0F);

			if (k > 240) {
				k = 240;
			}

			return j | k << 16;
		}

		public void onUpdate() {
			this.prevPosX = this.posX;
			this.prevPosY = this.posY;
			this.prevPosZ = this.posZ;

			if (this.particleAge++ >= this.particleMaxAge) {
				this.setExpired();
				return;
			}

			float f = (float) this.particleAge / (float) this.particleMaxAge;
			f = 1.0F - f;
			float f1 = 1.0F - f;
			f1 = f1 * f1;
			f1 = f1 * f1;
			this.posX = this.xStart + this.motionX * (double) f;
			this.posY = this.yStart + this.motionY * (double) f - (double) (f1 * 1.2F);
			this.posZ = this.zStart + this.motionZ * (double) f;
		}
	}
}
