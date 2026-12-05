package net.minecraft.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the big, slow campfire smoke (1.20's
 * CampfireSmokeParticle), with Mojang's 12 big_smoke sprites. They live in
 * the block atlas (see TextureMap), so this draws on the atlas layer. A signal
 * fire's smoke lives much longer, so it rises much higher.
 */
public class ParticleCampfireSmoke extends Particle {
	public static final int SPRITES = 12;

	public ParticleCampfireSmoke(World worldIn, double x, double y, double z, double xSpeed, double ySpeed,
			double zSpeed, boolean signal) {
		super(worldIn, x, y, z, 0.0D, 0.0D, 0.0D);
		this.multipleParticleScaleBy(3.0F);
		this.setSize(0.25F, 0.25F);
		this.particleMaxAge = signal ? this.rand.nextInt(50) + 280 : this.rand.nextInt(50) + 80;
		this.particleGravity = 3.0E-6F;
		this.motionX = xSpeed;
		this.motionY = ySpeed + (double) (this.rand.nextFloat() / 500.0F);
		this.motionZ = zSpeed;
		this.particleAlpha = signal ? 0.95F : 0.9F;
		this.setRBGColorF(1.0F, 1.0F, 1.0F);
		TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks()
				.getAtlasSprite("minecraft:particle/big_smoke_" + this.rand.nextInt(SPRITES));
		this.setParticleTexture(sprite);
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

		if (this.particleAge++ < this.particleMaxAge && this.particleAlpha > 0.0F) {
			this.motionX += (double) (this.rand.nextFloat() / 5000.0F * (float) (this.rand.nextBoolean() ? 1 : -1));
			this.motionZ += (double) (this.rand.nextFloat() / 5000.0F * (float) (this.rand.nextBoolean() ? 1 : -1));
			this.motionY -= (double) this.particleGravity;
			this.moveEntity(this.motionX, this.motionY, this.motionZ);

			if (this.particleAge >= this.particleMaxAge - 60 && this.particleAlpha > 0.01F) {
				this.particleAlpha -= 0.015F;
			}
		} else {
			this.setExpired();
		}
	}

	/** The sprite names TextureMap adds to the block atlas. */
	public static ResourceLocation sprite(int i) {
		return new ResourceLocation("particle/big_smoke_" + i);
	}

	public static class CosyFactory implements IParticleFactory {
		public Particle createParticle(int particleID, World worldIn, double x, double y, double z, double xSpeed,
				double ySpeed, double zSpeed, int... args) {
			return new ParticleCampfireSmoke(worldIn, x, y, z, xSpeed, ySpeed, zSpeed, false);
		}
	}

	public static class SignalFactory implements IParticleFactory {
		public Particle createParticle(int particleID, World worldIn, double x, double y, double z, double xSpeed,
				double ySpeed, double zSpeed, int... args) {
			return new ParticleCampfireSmoke(worldIn, x, y, z, xSpeed, ySpeed, zSpeed, true);
		}
	}
}
