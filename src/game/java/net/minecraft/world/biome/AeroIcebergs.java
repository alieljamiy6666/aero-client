package net.minecraft.world.biome;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;

/**
 * Aero Client (Minecraft 1.20): the frozen oceans' iceberg pillars
 * (SurfaceSystem.frozenOceanExtension): tall masses of packed ice, snow on top,
 * that rise out of the water and reach down into it, shaped by three noises
 * (1.18's "iceberg_pillar", "iceberg_pillar_roof" and "iceberg_surface" with
 * their octaves, here from the world seed).
 */
public final class AeroIcebergs {
	private AeroIcebergs() {
	}

	/** 1.18's ImprovedNoise (Perlin's improved noise). */
	static final class Improved {
		private final byte[] p = new byte[256];
		private final double xo, yo, zo;

		Improved(EaglercraftRandom r) {
			this.xo = r.nextDouble() * 256.0D;
			this.yo = r.nextDouble() * 256.0D;
			this.zo = r.nextDouble() * 256.0D;

			for (int i = 0; i < 256; ++i) {
				this.p[i] = (byte) i;
			}

			for (int i = 0; i < 256; ++i) {
				int j = r.nextInt(256 - i);
				byte b = this.p[i];
				this.p[i] = this.p[i + j];
				this.p[i + j] = b;
			}
		}

		private int perm(int i) {
			return this.p[i & 255] & 255;
		}

		private static double grad(int hash, double x, double y, double z) {
			int h = hash & 15;
			double u = h < 8 ? x : y;
			double v = h < 4 ? y : h == 12 || h == 14 ? x : z;
			return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
		}

		private static double fade(double t) {
			return t * t * t * (t * (t * 6.0D - 15.0D) + 10.0D);
		}

		private static double lerp(double t, double a, double b) {
			return a + t * (b - a);
		}

		double noise(double x, double y, double z) {
			x += this.xo;
			y += this.yo;
			z += this.zo;
			int X = (int) Math.floor(x), Y = (int) Math.floor(y), Z = (int) Math.floor(z);
			x -= X;
			y -= Y;
			z -= Z;
			double u = fade(x), v = fade(y), w = fade(z);
			int a = perm(X) + Y, aa = perm(a) + Z, ab = perm(a + 1) + Z;
			int b = perm(X + 1) + Y, ba = perm(b) + Z, bb = perm(b + 1) + Z;
			return lerp(w,
					lerp(v, lerp(u, grad(perm(aa), x, y, z), grad(perm(ba), x - 1, y, z)),
							lerp(u, grad(perm(ab), x, y - 1, z), grad(perm(bb), x - 1, y - 1, z))),
					lerp(v, lerp(u, grad(perm(aa + 1), x, y, z - 1), grad(perm(ba + 1), x - 1, y, z - 1)),
							lerp(u, grad(perm(ab + 1), x, y - 1, z - 1), grad(perm(bb + 1), x - 1, y - 1, z - 1))));
		}
	}

	/** 1.18's PerlinNoise: octaves from {@code firstOctave} with the given amplitudes. */
	static final class Octaves {
		private final Improved[] levels;
		private final double[] amps;
		private final double lowestFreq, lowestValue;

		Octaves(EaglercraftRandom r, int firstOctave, double[] amps) {
			this.amps = amps;
			this.levels = new Improved[amps.length];

			for (int i = 0; i < amps.length; ++i) {
				this.levels[i] = new Improved(r);
			}

			this.lowestFreq = Math.pow(2.0D, (double) firstOctave);
			this.lowestValue = Math.pow(2.0D, (double) (amps.length - 1)) / (Math.pow(2.0D, (double) amps.length) - 1.0D);
		}

		double get(double x, double z) {
			double v = 0.0D, f = this.lowestFreq, a = this.lowestValue;

			for (int i = 0; i < this.levels.length; ++i) {
				v += this.amps[i] * this.levels[i].noise(x * f, 0.0D, z * f) * a;
				f *= 2.0D;
				a /= 2.0D;
			}

			return v;
		}
	}

	/** 1.18's NormalNoise: two octave sets, the second at 1.0181268882175227 times the scale. */
	static final class Normal {
		private final Octaves first, second;
		private final double factor;

		Normal(EaglercraftRandom r, int firstOctave, double... amps) {
			this.first = new Octaves(r, firstOctave, amps);
			this.second = new Octaves(r, firstOctave, amps);
			int span = amps.length - 1;
			this.factor = 0.16666666666666666D / (0.1D * (1.0D + 1.0D / (double) (span + 1)));
		}

		double get(double x, double z) {
			return (this.first.get(x, z) + this.second.get(x * 1.0181268882175227D, z * 1.0181268882175227D)) * this.factor;
		}
	}

	private static long seed = Long.MIN_VALUE;
	private static Normal pillar, roof, surface;

	private static synchronized void init(long worldSeed) {
		if (worldSeed != seed || pillar == null) {
			EaglercraftRandom r = new EaglercraftRandom(worldSeed ^ 0x1CEBE96L);
			pillar = new Normal(r, -6, 1.0D, 1.0D, 1.0D, 1.0D);
			roof = new Normal(r, -3, 1.0D);
			surface = new Normal(r, -6, 1.0D, 1.0D, 1.0D);
			seed = worldSeed;
		}
	}

	/** How tall the ice is above sea level at a column (0: no iceberg), for tests. */
	public static double heightAt(long worldSeed, int x, int z) {
		init(worldSeed);
		double d1 = Math.min(Math.abs(surface.get((double) x, (double) z) * 8.25D),
				pillar.get((double) x * 1.28D, (double) z * 1.28D) * 15.0D);

		if (d1 <= 1.8D) {
			return 0.0D;
		}

		double d3 = Math.abs(roof.get((double) x * 1.17D, (double) z * 1.17D) * 1.5D);
		return Math.min(d1 * d1 * 1.2D, Math.ceil(d3 * 40.0D) + 14.0D);
	}

	/** SurfaceSystem.frozenOceanExtension for one column (x, z are world coordinates). */
	static void column(World world, ChunkPrimer primer, int x, int z, Biome biome) {
		double d4 = heightAt(world.getSeed(), x, z);

		if (d4 <= 0.0D) {
			return;
		}

		int sea = world.getSeaLevel();

		// (shouldMeltFrozenOceanIcebergSlightly: where the frozen ocean isn't quite frozen)
		if (biome.aeroTemperatureAt(new net.minecraft.util.math.BlockPos(x, 63, z)) > 0.1F) {
			d4 -= 2.0D;
		}

		double d2;

		if (d4 > 2.0D) {
			d2 = (double) sea - d4 - 7.0D;
			d4 += (double) sea;
		} else {
			d4 = 0.0D;
			d2 = 0.0D;
		}

		EaglercraftRandom r = new EaglercraftRandom((long) x * 3129871L ^ (long) z * 116129781L ^ world.getSeed());
		int snowMax = 2 + r.nextInt(4);
		int snowFrom = sea + 18 + r.nextInt(10);
		int snow = 0;
		// (1.12's generateBiomeTerrain swaps x and z in the primer)
		int px = z & 15, pz = x & 15;
		IBlockState snowBlock = Blocks.SNOW.getDefaultState(), ice = Blocks.PACKED_ICE.getDefaultState();

		for (int y = Math.min(255, Math.max(sea, (int) d4 + 1)); y > 0; --y) {
			IBlockState s = primer.getBlockState(px, y, pz);
			Material m = s.getMaterial();

			if (m != Material.AIR && m != Material.WATER && s.getBlock() != Blocks.ICE) {
				break; // (the sea floor: no caves yet when the surface is made)
			}

			if (m == Material.AIR && y < (int) d4 && r.nextDouble() > 0.01D
					|| m != Material.AIR && y > (int) d2 && y < sea && d2 != 0.0D && r.nextDouble() > 0.15D) {
				if (snow <= snowMax && y > snowFrom) {
					primer.setBlockState(px, y, pz, snowBlock);
					++snow;
				} else {
					primer.setBlockState(px, y, pz, ice);
				}
			}
		}
	}
}
