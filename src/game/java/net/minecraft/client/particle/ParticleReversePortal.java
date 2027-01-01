package net.minecraft.client.particle;

import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the purple specks rising from a charged
 * respawn anchor (1.20's ReversePortalParticle: a portal particle that drifts
 * away and shrinks instead of being pulled in).
 */
public class ParticleReversePortal extends ParticlePortal {
	private final float baseScale;

	protected ParticleReversePortal(World worldIn, double x, double y, double z, double xSpeed, double ySpeed,
			double zSpeed) {
		super(worldIn, x, y, z, xSpeed, ySpeed, zSpeed);
		this.particleScale *= 1.5F;
		this.baseScale = this.particleScale;
		this.particleMaxAge = (int) (Math.random() * 2.0D) + 60;
	}

	public void renderParticle(WorldRenderer worldRendererIn, Entity entityIn, float partialTicks, float rotationX,
			float rotationZ, float rotationYZ, float rotationXY, float rotationXZ) {
		this.particleScale = this.baseScale
				* (1.0F - ((float) this.particleAge + partialTicks) / ((float) this.particleMaxAge * 1.5F));
		this.renderPlain(worldRendererIn, entityIn, partialTicks, rotationX, rotationZ, rotationYZ, rotationXY,
				rotationXZ);
	}

	public void onUpdate() {
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;

		if (this.particleAge++ >= this.particleMaxAge) {
			this.setExpired();
		} else {
			float f = (float) this.particleAge / (float) this.particleMaxAge;
			this.posX += this.motionX * (double) f;
			this.posY += this.motionY * (double) f;
			this.posZ += this.motionZ * (double) f;
		}
	}

	public static class Factory implements IParticleFactory {
		public Particle createParticle(int particleID, World worldIn, double xCoordIn, double yCoordIn, double zCoordIn,
				double xSpeedIn, double ySpeedIn, double zSpeedIn, int... args) {
			return new ParticleReversePortal(worldIn, xCoordIn, yCoordIn, zCoordIn, xSpeedIn, ySpeedIn, zSpeedIn);
		}
	}
}
