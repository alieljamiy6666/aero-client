package net.minecraft.world.gen.layer;

import net.lax1dude.eaglercraft.EaglercraftRandom;

/**
 * Aero Client (Minecraft 1.20): 1.13's OceanLayer. The temperature of the
 * oceans: a smooth noise (seeded by the world seed) picks warm, lukewarm,
 * normal, cold or frozen; zoomed six times, so each kind covers thousands of
 * blocks.
 */
public class GenLayerAeroOceanTemp extends GenLayer {
	private AeroImprovedNoise noise;

	public GenLayerAeroOceanTemp(long seed) {
		super(seed);
	}

	public void initWorldGenSeed(long seed) {
		super.initWorldGenSeed(seed);
		this.noise = new AeroImprovedNoise(new EaglercraftRandom(seed));
	}

	public int[] getInts(int areaX, int areaY, int areaWidth, int areaHeight) {
		int[] out = IntCache.getIntCache(areaWidth * areaHeight);

		for (int j = 0; j < areaHeight; ++j) {
			for (int i = 0; i < areaWidth; ++i) {
				double d = this.noise.noise((double) (areaX + i) / 8.0D, (double) (areaY + j) / 8.0D, 0.0D);
				out[i + j * areaWidth] = d > 0.4D ? GenLayerAeroMixOceans.WARM
						: d > 0.2D ? GenLayerAeroMixOceans.LUKEWARM
								: d < -0.4D ? GenLayerAeroMixOceans.FROZEN
										: d < -0.2D ? GenLayerAeroMixOceans.COLD
												// (a normal ocean, but warm enough for mangrove swamps: see GenLayerAeroMixOceans)
												: d > 0.05D ? GenLayerAeroMixOceans.WARMISH : GenLayerAeroMixOceans.OCEAN;
			}
		}

		return out;
	}

	/** 1.13's ImprovedNoise (Ken Perlin's improved noise), one point at a time. */
	static final class AeroImprovedNoise {
		private static final int[][] GRADIENT = { { 1, 1, 0 }, { -1, 1, 0 }, { 1, -1, 0 }, { -1, -1, 0 }, { 1, 0, 1 },
				{ -1, 0, 1 }, { 1, 0, -1 }, { -1, 0, -1 }, { 0, 1, 1 }, { 0, -1, 1 }, { 0, 1, -1 }, { 0, -1, -1 },
				{ 1, 1, 0 }, { 0, -1, 1 }, { -1, 1, 0 }, { 0, -1, -1 } };
		private final int[] p = new int[256];
		private final double xo, yo, zo;

		AeroImprovedNoise(EaglercraftRandom random) {
			this.xo = random.nextDouble() * 256.0D;
			this.yo = random.nextDouble() * 256.0D;
			this.zo = random.nextDouble() * 256.0D;

			for (int i = 0; i < 256; ++i) {
				this.p[i] = i;
			}

			for (int l = 0; l < 256; ++l) {
				int j = random.nextInt(256 - l);
				int k = this.p[l];
				this.p[l] = this.p[j + l];
				this.p[j + l] = k;
			}
		}

		private int p(int i) {
			return this.p[i & 255] & 255;
		}

		private static double grad(int hash, double x, double y, double z) {
			int[] g = GRADIENT[hash & 15];
			return (double) g[0] * x + (double) g[1] * y + (double) g[2] * z;
		}

		private static double smooth(double t) {
			return t * t * t * (t * (t * 6.0D - 15.0D) + 10.0D);
		}

		private static double lerp(double t, double a, double b) {
			return a + t * (b - a);
		}

		double noise(double x, double y, double z) {
			double d0 = x + this.xo, d1 = y + this.yo, d2 = z + this.zo;
			int gx = floor(d0), gy = floor(d1), gz = floor(d2);
			double dx = d0 - (double) gx, dy = d1 - (double) gy, dz = d2 - (double) gz;
			double sx = smooth(dx), sy = smooth(dy), sz = smooth(dz);
			int i = this.p(gx) + gy;
			int j = this.p(i) + gz;
			int k = this.p(i + 1) + gz;
			int l = this.p(gx + 1) + gy;
			int i1 = this.p(l) + gz;
			int j1 = this.p(l + 1) + gz;
			double c0 = grad(this.p(j), dx, dy, dz);
			double c1 = grad(this.p(i1), dx - 1.0D, dy, dz);
			double c2 = grad(this.p(k), dx, dy - 1.0D, dz);
			double c3 = grad(this.p(j1), dx - 1.0D, dy - 1.0D, dz);
			double c4 = grad(this.p(j + 1), dx, dy, dz - 1.0D);
			double c5 = grad(this.p(i1 + 1), dx - 1.0D, dy, dz - 1.0D);
			double c6 = grad(this.p(k + 1), dx, dy - 1.0D, dz - 1.0D);
			double c7 = grad(this.p(j1 + 1), dx - 1.0D, dy - 1.0D, dz - 1.0D);
			return lerp(sz, lerp(sy, lerp(sx, c0, c1), lerp(sx, c2, c3)), lerp(sy, lerp(sx, c4, c5), lerp(sx, c6, c7)));
		}

		private static int floor(double d) {
			int i = (int) d;
			return d < (double) i ? i - 1 : i;
		}
	}
}
