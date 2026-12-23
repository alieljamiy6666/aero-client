package net.minecraft.client.particle;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Deep Dark's particles, drawn with 1.20's
 * own textures (each frame a texture of its own): the sculk soul rising from a
 * blooming catalyst, the sculk charge creeping over spreading sculk (and its
 * pop), the shriek rings over a shrieker, the warden's sonic boom, and the
 * vibration travelling from where something happened to a sculk sensor or a
 * warden.
 */
public class ParticleAeroSculk extends Particle {
	public static final int SOUL = 0, CHARGE = 1, CHARGE_POP = 2, SHRIEK = 3, SONIC_BOOM = 4, VIBRATION = 5;
	private static final ResourceLocation[] SOUL_TEX = frames("sculk_soul_", 11);
	private static final ResourceLocation[] CHARGE_TEX = frames("sculk_charge_", 7);
	private static final ResourceLocation[] POP_TEX = frames("sculk_charge_pop_", 4);
	private static final ResourceLocation[] BOOM_TEX = frames("sonic_boom_", 16);
	private static final ResourceLocation SHRIEK_TEX = new ResourceLocation("textures/particle/shriek.png");
	private static final ResourceLocation VIBRATION_TEX = new ResourceLocation("textures/particle/vibration.png");

	private final int kind;
	private int delay;
	private double toX, toY, toZ;
	private float size;

	private static ResourceLocation[] frames(String name, int n) {
		ResourceLocation[] r = new ResourceLocation[n];

		for (int i = 0; i < n; i++) {
			r[i] = new ResourceLocation("textures/particle/" + name + i + ".png");
		}

		return r;
	}

	ParticleAeroSculk(World w, double x, double y, double z, double xs, double ys, double zs, int kind, int... args) {
		super(w, x, y, z, 0.0D, 0.0D, 0.0D);
		this.kind = kind;
		this.motionX = xs;
		this.motionY = ys;
		this.motionZ = zs;
		this.particleGravity = 0.0F;
		this.canCollide = false;

		switch (kind) {
		case SOUL:
			this.size = 0.25F;
			this.particleMaxAge = 11 * 2;
			this.motionY = 0.02D + this.rand.nextFloat() * 0.03D;
			break;
		case CHARGE:
			this.size = 0.2F;
			this.particleMaxAge = 7 * 3;
			break;
		case CHARGE_POP:
			this.size = 0.2F;
			this.particleMaxAge = 4 * 3;
			break;
		case SHRIEK:
			this.size = 0.85F;
			this.particleMaxAge = 30;
			this.delay = args.length > 0 ? args[0] : 0;
			this.motionY = 0.1D;
			break;
		case SONIC_BOOM:
			this.size = 1.5F;
			this.particleMaxAge = 16;
			break;
		default:
			// args: where it goes, and in how many ticks
			this.size = 0.3F;
			this.toX = args.length > 2 ? args[0] / 16.0D : x;
			this.toY = args.length > 2 ? args[1] / 16.0D : y;
			this.toZ = args.length > 2 ? args[2] / 16.0D : z;
			this.particleMaxAge = Math.max(1, args.length > 3 ? args[3] : 10);
		}
	}

	public int getFXLayer() {
		return 3;
	}

	public int getBrightnessForRender(float partialTicks) {
		return 15728880;
	}

	public void onUpdate() {
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;

		if (this.delay > 0) {
			--this.delay;
			return;
		}

		if (this.particleAge++ >= this.particleMaxAge) {
			this.setExpired();
			return;
		}

		if (this.kind == VIBRATION) {
			// straight to where it's going, arriving on time
			int left = this.particleMaxAge - this.particleAge + 1;
			this.posX += (this.toX - this.posX) / left;
			this.posY += (this.toY - this.posY) / left;
			this.posZ += (this.toZ - this.posZ) / left;
			return;
		}

		this.posX += this.motionX;
		this.posY += this.motionY;
		this.posZ += this.motionZ;

		if (this.kind == SOUL) {
			this.motionX *= 0.96D;
			this.motionZ *= 0.96D;
		}
	}

	public void renderParticle(WorldRenderer buf, Entity entityIn, float partialTicks, float rotationX, float rotationZ,
			float rotationYZ, float rotationXY, float rotationXZ) {
		if (this.delay > 0) {
			return;
		}

		float age = this.particleAge + partialTicks;
		ResourceLocation tex;
		float u0 = 0.0F, v0 = 0.0F, u1 = 1.0F, v1 = 1.0F, alpha = 1.0F, s = this.size;

		switch (this.kind) {
		case SOUL:
			tex = SOUL_TEX[Math.min(10, (int) (age / 2.0F))];
			alpha = 1.0F - Math.max(0.0F, age - 16.0F) / 6.0F;
			break;
		case CHARGE:
			tex = CHARGE_TEX[Math.min(6, (int) (age / 3.0F))];
			break;
		case CHARGE_POP:
			tex = POP_TEX[Math.min(3, (int) (age / 3.0F))];
			break;
		case SONIC_BOOM:
			tex = BOOM_TEX[Math.min(15, (int) age)];
			break;
		case SHRIEK:
			// 1.20's ShriekParticle: fading, growing up to 0.75 of its size
			tex = SHRIEK_TEX;
			alpha = 1.0F - net.minecraft.util.math.MathHelper.clamp(age / this.particleMaxAge, 0.0F, 1.0F);
			s = this.size * net.minecraft.util.math.MathHelper.clamp(age / this.particleMaxAge * 0.75F, 0.0F, 1.0F);
			break;
		default:
			tex = VIBRATION_TEX;
			int f = ((int) age) % 7;
			v0 = f / 7.0F;
			v1 = (f + 1) / 7.0F;
		}

		if (alpha <= 0.0F) {
			return;
		}

		float x = (float) (this.prevPosX + (this.posX - this.prevPosX) * partialTicks - interpPosX);
		float y = (float) (this.prevPosY + (this.posY - this.prevPosY) * partialTicks - interpPosY);
		float z = (float) (this.prevPosZ + (this.posZ - this.prevPosZ) * partialTicks - interpPosZ);
		Minecraft.getMinecraft().getTextureManager().bindTexture(tex);
		GlStateManager.disableLighting();
		GlStateManager.enableBlend();
		GlStateManager.blendFunc(770, 771);
		GlStateManager.alphaFunc(516, 0.003921569F);
		GlStateManager.depthMask(false);
		buf.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);

		if (this.kind == SHRIEK) {
			// 1.20: a ring tilted 60 degrees from upright (rotationX(-60)), drawn from both sides
			float c = 0.5F, sn = -0.8660254F;
			float[][] corners = { { -1.0F, -1.0F }, { -1.0F, 1.0F }, { 1.0F, 1.0F }, { 1.0F, -1.0F } };
			float[][] uv = { { u1, v1 }, { u1, v0 }, { u0, v0 }, { u0, v1 } };

			for (int side = 0; side < 2; ++side) {
				for (int k = 0; k < 4; ++k) {
					int i = side == 0 ? k : 3 - k;
					float cx = corners[i][0] * s, cy = corners[i][1] * s;
					// (x, y, 0) turned about X: y' = y cos, z' = y sin
					buf.pos(x + cx, y + cy * c, z + cy * sn).tex(uv[i][0], uv[i][1]).color(1.0F, 1.0F, 1.0F, alpha).endVertex();
				}
			}
		} else {
			// facing the camera
			buf.pos(x - rotationX * s - rotationXY * s, y - rotationZ * s, z - rotationYZ * s - rotationXZ * s).tex(u1, v1)
					.color(1.0F, 1.0F, 1.0F, alpha).endVertex();
			buf.pos(x - rotationX * s + rotationXY * s, y + rotationZ * s, z - rotationYZ * s + rotationXZ * s).tex(u1, v0)
					.color(1.0F, 1.0F, 1.0F, alpha).endVertex();
			buf.pos(x + rotationX * s + rotationXY * s, y + rotationZ * s, z + rotationYZ * s + rotationXZ * s).tex(u0, v0)
					.color(1.0F, 1.0F, 1.0F, alpha).endVertex();
			buf.pos(x + rotationX * s - rotationXY * s, y - rotationZ * s, z + rotationYZ * s - rotationXZ * s).tex(u0, v1)
					.color(1.0F, 1.0F, 1.0F, alpha).endVertex();
		}

		Tessellator.getInstance().draw();
		GlStateManager.depthMask(true);
		GlStateManager.disableBlend();
		GlStateManager.alphaFunc(516, 0.1F);
		GlStateManager.enableLighting();
	}

	/**
	 * 1.20's level events 3006 (a sculk charge: its particles on the faces of
	 * the sculk or vein, or its pop when it runs out) and 3007 (a shriek).
	 */
	public static void levelEvent(World world, int type, net.minecraft.util.math.BlockPos pos, int data) {
		net.lax1dude.eaglercraft.EaglercraftRandom r = world.rand;
		double cx = pos.getX() + 0.5D, cy = pos.getY() + 0.5D, cz = pos.getZ() + 0.5D;

		if (type == 3007) {
			for (int j = 0; j < 10; ++j) {
				world.spawnParticle(net.minecraft.util.EnumParticleTypes.SHRIEK, false, cx, cy, cz, 0.0D, 0.0D, 0.0D, j * 5);
			}

			if (!net.minecraft.block.AeroWaterlogging.isWaterlogged(world.getBlockState(pos))) {
				world.playSound(cx, cy, cz, net.minecraft.init.AeroSounds.SCULK_SHRIEKER_SHRIEK,
						net.minecraft.util.SoundCategory.BLOCKS, 2.0F, 0.6F + r.nextFloat() * 0.4F, false);
			}

			return;
		}

		int i = data >> 6;

		if (i > 0) {
			if (r.nextFloat() < 0.3F + i * 0.1F) {
				world.playSound(cx, cy, cz, net.minecraft.init.AeroSounds.SCULK_CHARGE,
						net.minecraft.util.SoundCategory.BLOCKS, 0.15F + 0.02F * i * i * r.nextFloat(),
						0.4F + 0.3F * i * r.nextFloat(), false);
			}

			int faces = data & 63;

			for (net.minecraft.util.EnumFacing f : net.minecraft.util.EnumFacing.values()) {
				if (faces != 0 && (faces & (1 << f.getIndex())) == 0) {
					continue;
				}

				double spread = faces == 0 ? (f.getAxis() == net.minecraft.util.EnumFacing.Axis.Y ? 0.65D : 0.57D) : 0.35D;
				int n = r.nextInt(i + 1);

				for (int k = 0; k < n; ++k) {
					int sx = f.getFrontOffsetX(), sy = f.getFrontOffsetY(), sz = f.getFrontOffsetZ();
					double x = cx + (sx == 0 ? r.nextDouble() - 0.5D : sx * spread);
					double y = cy + (sy == 0 ? r.nextDouble() - 0.5D : sy * spread);
					double z = cz + (sz == 0 ? r.nextDouble() - 0.5D : sz * spread);
					world.spawnParticle(net.minecraft.util.EnumParticleTypes.SCULK_CHARGE, x, y, z,
							sx == 0 ? (r.nextDouble() - 0.5D) * 0.01D : 0.0D, sy == 0 ? (r.nextDouble() - 0.5D) * 0.01D : 0.0D,
							sz == 0 ? (r.nextDouble() - 0.5D) * 0.01D : 0.0D);
				}
			}
		} else {
			world.playSound(cx, cy, cz, net.minecraft.init.AeroSounds.SCULK_CHARGE, net.minecraft.util.SoundCategory.BLOCKS,
					1.0F, 1.0F, false);
			boolean full = world.getBlockState(pos).isFullCube();
			int k = full ? 40 : 20;
			float f = full ? 0.45F : 0.25F;

			for (int l = 0; l < k; ++l) {
				float a = 2.0F * r.nextFloat() - 1.0F, b = 2.0F * r.nextFloat() - 1.0F, c = 2.0F * r.nextFloat() - 1.0F;
				world.spawnParticle(net.minecraft.util.EnumParticleTypes.SCULK_CHARGE_POP, cx + a * f, cy + b * f, cz + c * f,
						a * 0.07D, b * 0.07D, c * 0.07D);
			}
		}
	}

	public static class Factory implements IParticleFactory {
		private final int kind;

		public Factory(int kind) {
			this.kind = kind;
		}

		public Particle createParticle(int id, World w, double x, double y, double z, double xs, double ys, double zs,
				int... args) {
			return new ParticleAeroSculk(w, x, y, z, xs, ys, zs, this.kind, args);
		}
	}
}
