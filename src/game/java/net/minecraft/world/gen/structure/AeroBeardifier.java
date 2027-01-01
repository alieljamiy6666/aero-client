package net.minecraft.world.gen.structure;

import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20): 1.20's Beardifier for one chunk, the way
 * structures fit the ground around them. Its numbers are added to the
 * terrain's density while the chunk's terrain is made, before its surface
 * and caves, as in 1.20: "bury" around a structure's pieces (falling off over
 * 6 blocks to the sides and 12 up and down from the structure's ground
 * level) and the small "beards" at the places its pieces join.
 */
public class AeroBeardifier {
	/**
	 * 1.12's density near the ground in the scale of 1.20's final density
	 * before its squeeze: 1.20's changes by about 0.1 a block there, 1.12's by
	 * about 4 (more on flat land, less in hills, in both).
	 */
	public static final double DENSITY_SCALE = 1.0D / 40.0D;

	/** 1.20's BEARD_KERNEL: e^(-(x^2 + (y + 0.5)^2 + z^2) / 16) for x, y, z in -12..11. */
	private static final float[] KERNEL = new float[24 * 24 * 24];

	static {
		for (int i = 0; i < 24; ++i) {
			for (int j = 0; j < 24; ++j) {
				for (int k = 0; k < 24; ++k) {
					KERNEL[i * 24 * 24 + j * 24 + k] = (float) kernel(j - 12, k - 12, i - 12);
				}
			}
		}
	}

	private static double kernel(int x, int y, int z) {
		double d = (double) y + 0.5D;
		return Math.pow(Math.E, -((double) (x * x) + d * d + (double) (z * z)) / 16.0D);
	}

	private final int minX, minZ;
	private double[] values;

	public AeroBeardifier(int chunkX, int chunkZ) {
		this.minX = chunkX << 4;
		this.minZ = chunkZ << 4;
	}

	private static int index(int lx, int y, int lz) {
		return (lx << 4 | lz) << 8 | y;
	}

	private double[] values() {
		if (this.values == null) {
			this.values = new double[16 * 16 * 256];
		}

		return this.values;
	}

	public boolean isEmpty() {
		return this.values == null;
	}

	/** 1.20's getBuryContribution: 1 at the structure's ground level in its piece, 0 from 6 blocks away (y halved). */
	public static double bury(int dx, int dy, int dz) {
		double d = Math.sqrt((double) (dx * dx) + (double) dy / 2.0D * ((double) dy / 2.0D) + (double) (dz * dz));
		return d >= 6.0D ? 0.0D : 1.0D - d / 6.0D;
	}

	/** 1.20's getBeardContribution(x, y, z, yy). */
	public static double beard(int x, int y, int z, int yy) {
		int i = x + 12, j = y + 12, k = z + 12;

		if (i < 0 || i >= 24 || j < 0 || j >= 24 || k < 0 || k >= 24) {
			return 0.0D;
		}

		double d0 = (double) yy + 0.5D;
		double d1 = (double) (x * x) + d0 * d0 + (double) (z * z);
		double d2 = -d0 * MathHelper.fastInvSqrt(d1 / 2.0D) / 2.0D;
		return d2 * (double) KERNEL[k * 24 * 24 + i * 24 + j];
	}

	/** A piece buried (1.20's TerrainAdjustment.BURY): its box and the structure's ground level there. */
	public void addBury(StructureBoundingBox box, int groundY) {
		for (int lx = 0; lx < 16; ++lx) {
			int x = this.minX + lx;
			int dx = Math.max(0, Math.max(box.minX - x, x - box.maxX));

			if (dx >= 6) {
				continue;
			}

			for (int lz = 0; lz < 16; ++lz) {
				int z = this.minZ + lz;
				int dz = Math.max(0, Math.max(box.minZ - z, z - box.maxZ));

				if (dx * dx + dz * dz >= 36) {
					continue;
				}

				for (int y = Math.max(0, groundY - 12); y <= Math.min(255, groundY + 12); ++y) {
					double c = bury(dx, y - groundY, dz);

					if (c > 0.0D) {
						this.values()[index(lx, y, lz)] += c;
					}
				}
			}
		}
	}

	/** A jigsaw junction (where two pieces join): 0.4 of 1.20's beard there. */
	public void addJunction(int jx, int groundY, int jz) {
		for (int lx = 0; lx < 16; ++lx) {
			int dx = this.minX + lx - jx;

			if (dx < -12 || dx > 11) {
				continue;
			}

			for (int lz = 0; lz < 16; ++lz) {
				int dz = this.minZ + lz - jz;

				if (dz < -12 || dz > 11) {
					continue;
				}

				for (int y = Math.max(0, groundY - 12); y <= Math.min(255, groundY + 11); ++y) {
					int dy = y - groundY;
					double c = beard(dx, dy, dz, dy) * 0.4D;

					if (c != 0.0D) {
						this.values()[index(lx, y, lz)] += c;
					}
				}
			}
		}
	}

	/** What the structures add to the density at this block of the chunk. */
	public double at(int lx, int y, int lz) {
		return this.values == null ? 0.0D : this.values[index(lx, y, lz)];
	}

	/** 1.20's DensityFunction squeeze: x/2 - x^3/24 of x clamped to -1..1. */
	public static double squeeze(double d) {
		double c = d < -1.0D ? -1.0D : d > 1.0D ? 1.0D : d;
		return c / 2.0D - c * c * c / 24.0D;
	}

	/**
	 * Whether the terrain is solid here with the structures (1.20: the
	 * squeezed density plus the beardifier above 0); 1.12's own answer where
	 * they add nothing.
	 */
	public boolean solid(double density, int lx, int y, int lz) {
		double b = this.at(lx, y, lz);
		return b == 0.0D ? density > 0.0D : squeeze(density * DENSITY_SCALE) + b > 0.0D;
	}
}
