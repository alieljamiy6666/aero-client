package net.aeroclient.vr;

import java.util.Random;

import net.aeroclient.theme.Animation;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client's title-screen background as a place around you in VR menus: the night sky, twinkling stars, the
 * square moon, a glowing aurora across the sky, two rings of blocky hills (the near one with trees and moonlit
 * edges), dark ground under your feet and glowing motes drifting up around you. Plain colored shapes, drawn in a
 * few batches.
 */
final class VRBackground {

	private static float[][] stars; // azimuth, elevation, size, twinkle speed, phase
	private static float[][] motes; // angle, distance, speed, phase, size
	private static float[] farHills, nearHills;
	private static final int FAR_COLS = 140, NEAR_COLS = 110;

	private VRBackground() {
	}

	private static void make() {
		Random r = new Random(0xAE20L);
		stars = new float[420][];
		for (int i = 0; i < stars.length; i++) {
			stars[i] = new float[] { r.nextFloat() * 6.2832F, 0.12F + r.nextFloat() * 1.35F, 0.35F + r.nextFloat() * 0.6F,
					0.5F + r.nextFloat() * 2.0F, r.nextFloat() * 6.2832F };
		}
		motes = new float[60][];
		for (int i = 0; i < motes.length; i++) {
			motes[i] = new float[] { r.nextFloat() * 6.2832F, 2.0F + r.nextFloat() * 9.0F, 0.15F + r.nextFloat() * 0.35F,
					r.nextFloat(), 0.025F + r.nextFloat() * 0.03F };
		}
		farHills = hills(FAR_COLS, 11.3F);
		nearHills = hills(NEAR_COLS, 4.7F);
	}

	/** Hill heights around the ring, from the same kind of waves as the flat background. */
	private static float[] hills(int cols, float seed) {
		float[] h = new float[cols];
		for (int c = 0; c < cols; c++) {
			float wave = MathHelper.sin(c * 0.21F + seed) * 0.6F + MathHelper.sin(c * 0.07F + seed * 2.0F) * 0.9F
					+ MathHelper.sin(c * 0.53F + seed * 3.0F) * 0.25F;
			h[c] = Math.round(wave * 2.0F) / 2.0F;
		}
		return h;
	}

	private static void color(WorldRenderer w, double x, double y, double z, int argb, float alphaScale) {
		w.pos(x, y, z).color((argb >> 16 & 255) / 255.0F, (argb >> 8 & 255) / 255.0F, (argb & 255) / 255.0F,
				(argb >>> 24) / 255.0F * alphaScale).endVertex();
	}

	private static void quad(WorldRenderer w, double[] a, double[] b, double[] c, double[] d, int argb) {
		color(w, a[0], a[1], a[2], argb, 1);
		color(w, b[0], b[1], b[2], argb, 1);
		color(w, c[0], c[1], c[2], argb, 1);
		color(w, d[0], d[1], d[2], argb, 1);
	}

	/** A flat square facing the middle (stars, the moon), at azimuth a and elevation e. */
	private static void facing(WorldRenderer w, float a, float e, double dist, double size, int argb, float alpha) {
		double cx = Math.cos(a) * Math.cos(e) * dist, cy = Math.sin(e) * dist, cz = Math.sin(a) * Math.cos(e) * dist;
		double len = Math.sqrt(cx * cx + cz * cz), rx = cz / len, rz = -cx / len, s = size / 2;
		color(w, cx - rx * s, cy - s, cz - rz * s, argb, alpha);
		color(w, cx + rx * s, cy - s, cz + rz * s, argb, alpha);
		color(w, cx + rx * s, cy + s, cz + rz * s, argb, alpha);
		color(w, cx - rx * s, cy + s, cz - rz * s, argb, alpha);
	}

	/** Draws the place (around the room's floor, the camera already set up for this eye). */
	static void draw(float floorY) {
		if (stars == null) {
			make();
		}
		float t = Animation.seconds();
		Tessellator tes = Tessellator.getInstance();
		WorldRenderer w = tes.getWorldRenderer();
		GlStateManager.disableTexture2D();
		GlStateManager.disableCull();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.disableDepth();
		GlStateManager.depthMask(false);
		double y0 = floorY;

		// the sky: deep navy above, a little lighter at the horizon
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		int seg = 48;
		double R = 160;
		for (int i = 0; i < seg; i++) {
			double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
			double x0 = Math.cos(a0) * R, z0 = Math.sin(a0) * R, x1 = Math.cos(a1) * R, z1 = Math.sin(a1) * R;
			color(w, x0, y0 - 20, z0, 0xFF070B14, 1);
			color(w, x1, y0 - 20, z1, 0xFF070B14, 1);
			color(w, x1, y0 + 18, z1, 0xFF0B1426, 1);
			color(w, x0, y0 + 18, z0, 0xFF0B1426, 1);
			color(w, x0, y0 + 18, z0, 0xFF0B1426, 1);
			color(w, x1, y0 + 18, z1, 0xFF0B1426, 1);
			color(w, x1, y0 + 150, z1, 0xFF060A16, 1);
			color(w, x0, y0 + 150, z0, 0xFF060A16, 1);
			color(w, x0, y0 + 150, z0, 0xFF060A16, 1);
			color(w, x1, y0 + 150, z1, 0xFF060A16, 1);
			color(w, 0, y0 + 170, 0, 0xFF060A16, 1);
			color(w, 0, y0 + 170, 0, 0xFF060A16, 1);
		}
		tes.draw();

		// twinkling stars and the square moon
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		for (float[] s : stars) {
			float tw = 0.55F + 0.45F * MathHelper.sin(t * s[3] + s[4]);
			facing(w, s[0], s[1], 140, s[2], s[2] > 0.8F ? 0xFFFFFFFF : 0xFFBFD4F0, tw);
		}
		facing(w, -1.2F, 0.62F, 135, 9.0, 0xFFE6EEF8, 1.0F);
		facing(w, -1.2F, 0.62F, 134, 11.5, 0xFF9FC3E8, 0.16F);
		tes.draw();

		// the aurora: glowing curtains across the sky in front of you, gently waving
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		int bands = 56;
		for (int i = 0; i < bands; i++) {
			double a0 = -Math.PI / 2 - 1.3 + 2.6 * i / bands, a1 = -Math.PI / 2 - 1.3 + 2.6 * (i + 1) / bands;
			float w0 = MathHelper.sin((float) (i * 0.35 + t * 0.6)) * 4.0F + MathHelper.sin((float) (i * 0.11 - t * 0.25)) * 6.0F;
			float w1 = MathHelper.sin((float) ((i + 1) * 0.35 + t * 0.6)) * 4.0F + MathHelper.sin((float) ((i + 1) * 0.11 - t * 0.25)) * 6.0F;
			float glow = 0.55F + 0.45F * MathHelper.sin((float) (i * 0.2 + t * 0.9));
			double d = 75;
			double x0 = Math.cos(a0) * d, z0 = Math.sin(a0) * d, x1 = Math.cos(a1) * d, z1 = Math.sin(a1) * d;
			double b0 = y0 + 18 + w0, b1 = y0 + 18 + w1;
			color(w, x0, b0, z0, 0x0034D399, glow);
			color(w, x1, b1, z1, 0x0034D399, glow);
			color(w, x1, b1 + 9, z1, 0x8034D399, glow);
			color(w, x0, b0 + 9, z0, 0x8034D399, glow);
			color(w, x0, b0 + 9, z0, 0x8034D399, glow);
			color(w, x1, b1 + 9, z1, 0x8034D399, glow);
			color(w, x1, b1 + 20, z1, 0x5038BDF8, glow);
			color(w, x0, b0 + 20, z0, 0x5038BDF8, glow);
			color(w, x0, b0 + 20, z0, 0x5038BDF8, glow);
			color(w, x1, b1 + 20, z1, 0x5038BDF8, glow);
			color(w, x1, b1 + 34, z1, 0x008B5CF6, glow);
			color(w, x0, b0 + 34, z0, 0x008B5CF6, glow);
		}
		tes.draw();

		// the ground under you, fading into the dark
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		for (int i = 0; i < seg; i++) {
			double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
			color(w, 0, y0, 0, 0xFF0D1830, 1);
			color(w, Math.cos(a0) * 40, y0, Math.sin(a0) * 40, 0xFF070C16, 1);
			color(w, Math.cos(a1) * 40, y0, Math.sin(a1) * 40, 0xFF070C16, 1);
			color(w, 0, y0, 0, 0xFF0D1830, 1);
		}
		tes.draw();

		// the hills: a far ring, a thin blue haze, then a near ring with little trees and moonlit edges
		ring(tes, w, farHills, FAR_COLS, 70, y0, 7.0, 2.0, 0xFF10203A, false, 0);
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		for (int i = 0; i < seg; i++) {
			double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg, d = 60;
			color(w, Math.cos(a0) * d, y0, Math.sin(a0) * d, 0x1238BDF8, 1);
			color(w, Math.cos(a1) * d, y0, Math.sin(a1) * d, 0x1238BDF8, 1);
			color(w, Math.cos(a1) * d, y0 + 8, Math.sin(a1) * d, 0x0038BDF8, 1);
			color(w, Math.cos(a0) * d, y0 + 8, Math.sin(a0) * d, 0x0038BDF8, 1);
		}
		tes.draw();
		ring(tes, w, nearHills, NEAR_COLS, 38, y0, 3.5, 1.5, 0xFF0A1322, true, 0xFF1C4466);

		// glowing motes drifting up around you
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		for (float[] m : motes) {
			float life = (t * m[2] + m[3] * 6.0F) % 6.0F / 6.0F;
			double a = m[0] + MathHelper.sin(t * 0.3F + m[3] * 6.0F) * 0.05F;
			float alpha = MathHelper.sin(life * (float) Math.PI) * 0.8F;
			double cx = Math.cos(a) * m[1], cz = Math.sin(a) * m[1], cy = y0 + 0.2 + life * 5.0, sz = m[4];
			double rx = cz / m[1], rz = -cx / m[1];
			color(w, cx - rx * sz, cy - sz, cz - rz * sz, 0xFF7DD3FC, alpha);
			color(w, cx + rx * sz, cy - sz, cz + rz * sz, 0xFF7DD3FC, alpha);
			color(w, cx + rx * sz, cy + sz, cz + rz * sz, 0xFF7DD3FC, alpha);
			color(w, cx - rx * sz, cy + sz, cz - rz * sz, 0xFF7DD3FC, alpha);
		}
		tes.draw();
		GlStateManager.depthMask(true);
		GlStateManager.enableDepth();
		GlStateManager.enableTexture2D();
		GlStateManager.enableCull();
	}

	private static void ring(Tessellator tes, WorldRenderer w, float[] h, int cols, double radius, double y0, double base,
			double step, int color, boolean trees, int rim) {
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		for (int c = 0; c < cols; c++) {
			double a0 = Math.PI * 2 * c / cols, a1 = Math.PI * 2 * (c + 1) / cols;
			double top = y0 + base + h[c] * step;
			double ix0 = Math.cos(a0) * radius, iz0 = Math.sin(a0) * radius, ix1 = Math.cos(a1) * radius, iz1 = Math.sin(a1) * radius;
			double o = radius + 6, ox0 = Math.cos(a0) * o, oz0 = Math.sin(a0) * o, ox1 = Math.cos(a1) * o, oz1 = Math.sin(a1) * o;
			quad(w, new double[] { ix0, y0 - 1, iz0 }, new double[] { ix1, y0 - 1, iz1 }, new double[] { ix1, top, iz1 },
					new double[] { ix0, top, iz0 }, color);
			quad(w, new double[] { ix0, top, iz0 }, new double[] { ix1, top, iz1 }, new double[] { ox1, top, oz1 },
					new double[] { ox0, top, oz0 }, color);
			if (rim != 0) { // the moonlit edge
				quad(w, new double[] { ix0, top - 0.25, iz0 }, new double[] { ix1, top - 0.25, iz1 }, new double[] { ix1, top, iz1 },
						new double[] { ix0, top, iz0 }, rim);
			}
			if (trees && (c * 7 + 3) % 9 == 0) { // a little tree: trunk and leaves
				double mx = (ix0 + ix1) / 2, mz = (iz0 + iz1) / 2, nx = -mz / radius, nz = mx / radius, tw = 0.35, lw = 1.3;
				quad(w, new double[] { mx - nx * tw, top, mz - nz * tw }, new double[] { mx + nx * tw, top, mz + nz * tw },
						new double[] { mx + nx * tw, top + 1.8, mz + nz * tw }, new double[] { mx - nx * tw, top + 1.8, mz - nz * tw }, color);
				quad(w, new double[] { mx - nx * lw, top + 1.4, mz - nz * lw }, new double[] { mx + nx * lw, top + 1.4, mz + nz * lw },
						new double[] { mx + nx * lw, top + 3.2, mz + nz * lw }, new double[] { mx - nx * lw, top + 3.2, mz - nz * lw }, color);
				quad(w, new double[] { mx - nx * lw * 0.6, top + 3.2, mz - nz * lw * 0.6 },
						new double[] { mx + nx * lw * 0.6, top + 3.2, mz + nz * lw * 0.6 },
						new double[] { mx + nx * lw * 0.6, top + 4.0, mz + nz * lw * 0.6 },
						new double[] { mx - nx * lw * 0.6, top + 4.0, mz - nz * lw * 0.6 }, color);
			}
		}
		tes.draw();
	}
}
