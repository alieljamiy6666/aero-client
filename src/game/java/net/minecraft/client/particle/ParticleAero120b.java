package net.minecraft.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the particles of batch 6.
 * <ul>
 * <li>soul fire flame: the blue flame of soul torches, lanterns and campfires
 * (1.20's FlameParticle with the soul_fire_flame sprite)</li>
 * <li>soul: the faces that rise behind someone running with Soul Speed (1.20's
 * SoulParticle, the 11 soul sprites)</li>
 * <li>obsidian tears: crying obsidian's purple drops, hanging, falling and
 * splashing (1.20's DripParticle, 1.12's drip sprites, glowing)</li>
 * <li>spores and ash: the specks that drift in the air of the crimson and
 * warped forests, soul sand valleys, basalt deltas and around spore blossoms
 * (1.20's SuspendedParticle and AshParticle, 1.12's generic sprites)</li>
 * </ul>
 * The soul fire flame and soul sprites go into the block atlas (TextureMap).
 */
public final class ParticleAero120b {
	private ParticleAero120b() {
	}

	public static final ResourceLocation SOUL_FIRE_FLAME = new ResourceLocation("particle/soul_fire_flame");
	public static final int SOUL_FRAMES = 11;

	public static ResourceLocation soul(int i) {
		return new ResourceLocation("particle/soul_" + i);
	}

	static TextureAtlasSprite sprite(ResourceLocation loc) {
		return Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(loc.toString());
	}

	// ---------------------------------------------------------------- flames

	public static class SoulFlame extends ParticleFlame {
		SoulFlame(World w, double x, double y, double z, double xs, double ys, double zs) {
			super(w, x, y, z, xs, ys, zs);
			this.atlas = true;
			this.setParticleTexture(sprite(SOUL_FIRE_FLAME));
		}

		/** (false while ParticleFlame's constructor picks its flame index; no initializer on purpose) */
		private boolean atlas;

		public int getFXLayer() {
			return this.atlas ? 1 : 0;
		}
	}

	public static class SoulFlameFactory implements IParticleFactory {
		public Particle createParticle(int id, World w, double x, double y, double z, double xs, double ys, double zs,
				int... args) {
			return new SoulFlame(w, x, y, z, xs, ys, zs);
		}
	}

	/** 1.20's SoulParticle: rises slowly and plays its 11 frames. */
	public static class Soul extends Particle {
		Soul(World w, double x, double y, double z, double xs, double ys, double zs) {
			super(w, x, y, z, 0.0D, 0.0D, 0.0D);
			this.motionX = this.motionX * 0.01D + xs;
			this.motionY = this.motionY * 0.01D + ys;
			this.motionZ = this.motionZ * 0.01D + zs;
			this.particleScale *= 1.5F;
			this.particleMaxAge = (int) (8.0D / (Math.random() * 0.8D + 0.2D)) + 4;
			this.particleGravity = 0.0F;
			this.canCollide = false;
			this.setParticleTexture(sprite(soul(0)));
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

			this.setParticleTexture(sprite(soul(Math.min(SOUL_FRAMES - 1, this.particleAge * SOUL_FRAMES / this.particleMaxAge))));
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.96D;
			this.motionY *= 0.96D;
			this.motionZ *= 0.96D;
		}

		public int getBrightnessForRender(float partialTicks) {
			return 15728880;
		}
	}

	public static class SoulFactory implements IParticleFactory {
		public Particle createParticle(int id, World w, double x, double y, double z, double xs, double ys, double zs,
				int... args) {
			Soul p = new Soul(w, x, y, z, xs, ys, zs);
			p.setAlphaF(1.0F);
			return p;
		}
	}

	// ---------------------------------------------------------------- obsidian tears

	/** 1.20's DripParticle for crying obsidian: hangs, falls, splashes. */
	public static class Tear extends Particle {
		private final int stage;

		Tear(World w, double x, double y, double z, int stage) {
			super(w, x, y, z, 0.0D, 0.0D, 0.0D);
			this.stage = stage;
			this.motionX = this.motionY = this.motionZ = 0.0D;
			this.setSize(0.01F, 0.01F);
			this.setRBGColorF(0.51171875F, 0.03125F, 0.890625F);

			if (stage == 0) {
				this.particleGravity = 0.002F;
				this.particleMaxAge = 100;
				this.setParticleTextureIndex(113);
			} else if (stage == 1) {
				this.particleGravity = 0.01F;
				this.particleMaxAge = (int) (64.0D / (Math.random() * 0.8D + 0.2D));
				this.setParticleTextureIndex(112);
			} else {
				this.particleGravity = 0.06F;
				this.particleMaxAge = (int) (28.0D / (Math.random() * 0.8D + 0.2D));
				this.setParticleTextureIndex(114);
			}
		}

		public int getBrightnessForRender(float partialTicks) {
			return 15728880;
		}

		public void onUpdate() {
			this.prevPosX = this.posX;
			this.prevPosY = this.posY;
			this.prevPosZ = this.posZ;

			if (this.particleMaxAge-- <= 0) {
				this.setExpired();

				if (this.stage == 0) {
					this.worldObj.spawnParticle(EnumParticleTypes.FALLING_OBSIDIAN_TEAR, this.posX, this.posY,
							this.posZ, this.motionX, this.motionY, this.motionZ);
				}

				return;
			}

			this.motionY -= (double) this.particleGravity;
			this.moveEntity(this.motionX, this.motionY, this.motionZ);

			if (this.stage == 0) {
				this.motionX *= 0.02D;
				this.motionY *= 0.02D;
				this.motionZ *= 0.02D;
			} else {
				this.motionX *= 0.98D;
				this.motionY *= 0.98D;
				this.motionZ *= 0.98D;
			}

			if (this.stage == 1 && this.isCollided) {
				this.setExpired();
				this.worldObj.spawnParticle(EnumParticleTypes.LANDING_OBSIDIAN_TEAR, this.posX, this.posY, this.posZ,
						0.0D, 0.0D, 0.0D);
			} else if (this.stage == 2 && this.isCollided) {
				this.motionX *= 0.7D;
				this.motionZ *= 0.7D;
			}
		}
	}

	public static class TearFactory implements IParticleFactory {
		private final int stage;

		public TearFactory(int stage) {
			this.stage = stage;
		}

		public Particle createParticle(int id, World w, double x, double y, double z, double xs, double ys, double zs,
				int... args) {
			return new Tear(w, x, y, z, this.stage);
		}
	}

	// ---------------------------------------------------------------- spores and ash

	/** 1.20's SuspendedParticle / AshParticle: a speck drifting slowly in the air. */
	public static class Speck extends Particle {
		Speck(World w, double x, double y, double z, double xs, double ys, double zs, float r, float g, float b,
				float gravity, int life, float scale) {
			super(w, x, y, z, 0.0D, 0.0D, 0.0D);
			this.motionX = xs;
			this.motionY = ys;
			this.motionZ = zs;
			this.setRBGColorF(r, g, b);
			this.particleGravity = gravity;
			this.particleMaxAge = life;
			this.particleScale *= scale;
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

			if (this.isCollided && this.motionY == 0.0D) {
				this.setExpired();
			}

			this.motionX *= 0.99D;
			this.motionY *= 0.99D;
			this.motionZ *= 0.99D;
		}
	}

	/** Which speck: 0 crimson spore, 1 warped spore, 2 ash, 3 white ash, 4 spore blossom air, 5 falling spore blossom. */
	public static class SpeckFactory implements IParticleFactory {
		private final int kind;

		public SpeckFactory(int kind) {
			this.kind = kind;
		}

		public Particle createParticle(int id, World w, double x, double y, double z, double xs, double ys, double zs,
				int... args) {
			java.util.Random r = new java.util.Random();
			double gx = r.nextGaussian() * 1.0E-6D, gy = r.nextGaussian() * 1.0E-4D, gz = r.nextGaussian() * 1.0E-6D;

			switch (this.kind) {
			case 0:
				return new Speck(w, x, y, z, gx, gy, gz, 0.9F, 0.4F, 0.5F, 0.01F, (int) (16.0D / (Math.random() * 0.8D + 0.2D)) + 20, 0.6F);
			case 1:
				return new Speck(w, x, y, z, gx, gy, gz, 0.1F, 0.1F, 0.3F, 0.01F, (int) (16.0D / (Math.random() * 0.8D + 0.2D)) + 20, 0.6F);
			case 2:
				return new Speck(w, x, y, z, 0.0D, -0.01D, 0.0D, 0.15F, 0.13F, 0.13F, 0.125F, 20 + r.nextInt(20), 0.5F);
			case 3: {
				float c = 0.7294118F * (0.85F + r.nextFloat() * 0.15F);
				return new Speck(w, x, y, z, r.nextFloat() * 0.02D - 0.01D, -0.01D, r.nextFloat() * 0.02D - 0.01D, c,
						c * 0.96F, c * 1.06F, 0.0125F, 20 + r.nextInt(20), 0.5F);
			}
			case 4:
				return new Speck(w, x, y, z, gx, -0.8D * 1.0E-4D * (1.0D + r.nextDouble()), gz, 0.32F, 0.5F, 0.22F,
						0.01F, (int) (16.0D / (Math.random() * 0.8D + 0.2D)) + 200, 0.6F);
			default: {
				Speck p = new Speck(w, x, y, z, 0.0D, 0.0D, 0.0D, 0.32F, 0.5F, 0.22F, 0.15F,
						(int) (64.0D / (Math.random() * 0.8D + 0.2D)), 1.0F);
				p.setParticleTextureIndex(112);
				return p;
			}
			}
		}
	}
}
