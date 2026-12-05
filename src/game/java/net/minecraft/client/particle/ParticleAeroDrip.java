package net.minecraft.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.init.AeroSounds;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): 1.20's honey drip (hanging under a full hive,
 * falling, then a little splash with the drip sound) and the falling nectar
 * under a bee carrying pollen. Drawn with 1.12's drip sprites, in 1.20's
 * colors.
 */
public class ParticleAeroDrip extends Particle {
	public static final int HONEY_HANG = 0, HONEY_FALL = 1, HONEY_LAND = 2, NECTAR = 3;
	private final int stage;

	public ParticleAeroDrip(World worldIn, double x, double y, double z, int stage) {
		super(worldIn, x, y, z, 0.0D, 0.0D, 0.0D);
		this.stage = stage;
		this.motionX = 0.0D;
		this.motionY = 0.0D;
		this.motionZ = 0.0D;
		this.setSize(0.01F, 0.01F);
		double life = Math.random() * 0.8D + 0.2D;

		switch (stage) {
		case HONEY_HANG:
			this.setRBGColorF(0.622F, 0.508F, 0.082F);
			this.setParticleTextureIndex(113);
			this.particleGravity = 0.06F;
			this.particleMaxAge = (int) (64.0D / life);
			break;
		case HONEY_FALL:
			this.setRBGColorF(0.582F, 0.448F, 0.082F);
			this.setParticleTextureIndex(112);
			this.particleGravity = 0.01F;
			this.particleMaxAge = (int) (64.0D / life);
			break;
		case HONEY_LAND:
			this.setRBGColorF(0.522F, 0.408F, 0.082F);
			this.setParticleTextureIndex(114);
			this.particleGravity = 0.06F;
			this.particleMaxAge = (int) (128.0D / life);
			break;
		default:
			this.setRBGColorF(0.92F, 0.782F, 0.72F);
			this.setParticleTextureIndex(112);
			this.particleGravity = 0.007F;
			this.particleMaxAge = (int) (16.0D / life);
		}
	}

	public void onUpdate() {
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;

		if (this.particleMaxAge-- <= 0) {
			this.setExpired();

			if (this.stage == HONEY_HANG) {
				Minecraft.getMinecraft().effectRenderer
						.addEffect(new ParticleAeroDrip(this.worldObj, this.posX, this.posY, this.posZ, HONEY_FALL));
			}

			return;
		}

		this.motionY -= (double) this.particleGravity;

		if (this.stage == HONEY_HANG) {
			// 1.20's DripHangParticle: it barely moves while it hangs
			this.motionX *= 0.02D;
			this.motionY *= 0.02D;
			this.motionZ *= 0.02D;
		}

		this.moveEntity(this.motionX, this.motionY, this.motionZ);

		if (this.isCollided && (this.stage == HONEY_FALL || this.stage == NECTAR)) {
			this.setExpired();

			if (this.stage == HONEY_FALL) {
				Minecraft.getMinecraft().effectRenderer
						.addEffect(new ParticleAeroDrip(this.worldObj, this.posX, this.posY, this.posZ, HONEY_LAND));
				this.worldObj.playSound(this.posX, this.posY, this.posZ, AeroSounds.BEEHIVE_DRIP, SoundCategory.BLOCKS,
						0.3F + this.worldObj.rand.nextFloat() * 2.0F / 3.0F, 1.0F, false);
			}

			return;
		}

		this.motionX *= 0.98D;
		this.motionY *= 0.98D;
		this.motionZ *= 0.98D;

		if (this.isCollided) {
			this.motionX *= 0.7D;
			this.motionZ *= 0.7D;
		}
	}

	public static class HoneyFactory implements IParticleFactory {
		public Particle createParticle(int particleID, World worldIn, double x, double y, double z, double xSpeed,
				double ySpeed, double zSpeed, int... args) {
			return new ParticleAeroDrip(worldIn, x, y, z, HONEY_HANG);
		}
	}

	public static class NectarFactory implements IParticleFactory {
		public Particle createParticle(int particleID, World worldIn, double x, double y, double z, double xSpeed,
				double ySpeed, double zSpeed, int... args) {
			return new ParticleAeroDrip(worldIn, x, y, z, NECTAR);
		}
	}
}
