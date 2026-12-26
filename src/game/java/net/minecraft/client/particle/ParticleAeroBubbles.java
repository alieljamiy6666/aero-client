package net.minecraft.client.particle;

import net.minecraft.block.AeroWaterlogging;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the bubble column's particles, with the bubble
 * sprite: bubbles rising up the column (BubbleColumnUpParticle) and the
 * spiralling current going down over magma (WaterCurrentDownParticle). Both
 * vanish out of water.
 */
public class ParticleAeroBubbles extends Particle {
	private final boolean down;
	private float angle;

	private ParticleAeroBubbles(World worldIn, double x, double y, double z, double vy, boolean down) {
		super(worldIn, x, y, z, 0.0D, 0.0D, 0.0D);
		this.down = down;
		this.setParticleTextureIndex(32);
		this.particleRed = this.particleGreen = this.particleBlue = 1.0F;

		if (down) {
			this.particleMaxAge = (int) (Math.random() * 60.0D) + 30;
			this.canCollide = false;
			this.motionX = 0.0D;
			this.motionY = -0.05D;
			this.motionZ = 0.0D;
			this.setSize(0.01F, 0.01F);
			this.particleGravity = 0.002F;
			this.angle = this.rand.nextFloat() * (float) Math.PI * 2.0F;
		} else {
			this.particleGravity = -0.125F;
			this.setSize(0.02F, 0.02F);
			this.particleScale *= this.rand.nextFloat() * 0.6F + 0.2F;
			this.motionX = (Math.random() * 2.0D - 1.0D) * 0.019999999552965164D;
			this.motionY = vy * 0.20000000298023224D + (Math.random() * 2.0D - 1.0D) * 0.019999999552965164D;
			this.motionZ = (Math.random() * 2.0D - 1.0D) * 0.019999999552965164D;
			this.particleMaxAge = (int) (40.0D / (Math.random() * 0.8D + 0.2D));
		}
	}

	public static void columnUp(World world, double x, double y, double z, double vy) {
		if (world.isRemote) {
			Minecraft.getMinecraft().effectRenderer.addEffect(new ParticleAeroBubbles(world, x, y, z, vy, false));
		}
	}

	public static void currentDown(World world, double x, double y, double z) {
		if (world.isRemote) {
			Minecraft.getMinecraft().effectRenderer.addEffect(new ParticleAeroBubbles(world, x, y, z, 0.0D, true));
		}
	}

	private boolean inWater() {
		return AeroWaterlogging.asFluid(this.worldObj.getBlockState(new BlockPos(this.posX, this.posY, this.posZ)))
				.getMaterial() == Material.WATER;
	}

	public void onUpdate() {
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;

		if (this.particleAge++ >= this.particleMaxAge) {
			this.setExpired();
			return;
		}

		if (this.down) {
			this.motionX += 0.6F * MathHelper.cos(this.angle);
			this.motionZ += 0.6F * MathHelper.sin(this.angle);
			this.motionX *= 0.07D;
			this.motionZ *= 0.07D;
			this.motionY -= 0.04D * (double) this.particleGravity;
			this.moveEntity(this.motionX, this.motionY, this.motionZ);

			if (!this.inWater() || this.isCollided) {
				this.setExpired();
			}

			this.angle += 0.08F;
		} else {
			// (TextureSheetParticle.tick with gravity -0.125 and friction 0.85)
			this.motionY -= 0.04D * (double) this.particleGravity;
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.8500000238418579D;
			this.motionY *= 0.8500000238418579D;
			this.motionZ *= 0.8500000238418579D;

			if (!this.inWater()) {
				this.setExpired();
			}
		}
	}
}
