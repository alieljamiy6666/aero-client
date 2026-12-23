package net.minecraft.world.biome;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.NoiseGeneratorPerlin;

/**
 * Aero Client (Minecraft 1.20): underground biomes. 1.12 keeps one biome per
 * column, but 1.20's Lush Caves is a biome of its own below the surface. So in
 * the areas that get lush caves, every block more than 12 blocks below the
 * ground is in Lush Caves, and the surface keeps its biome.
 * <p>
 * The client doesn't know the world seed, so the integrated server sends it a
 * value derived from it ("AERO|Lush"), from which only the lush areas can be
 * worked out. On other servers the client never gets it and sees no Lush Caves.
 */
public final class AeroCaveBiomes {
	public static final String CHANNEL = "AERO|Lush";

	/** How far below the ground the cave biome starts. */
	public static final int DEPTH = 12;

	/**
	 * What counts as the ground for "below the ground": blocks you can't walk
	 * through, but not water, leaves, tree trunks, gourds or cacti (so under an
	 * ocean it's the sea floor, and trees don't change it).
	 */
	public static boolean isGround(net.minecraft.block.material.Material m) {
		return m.blocksMovement() && m != net.minecraft.block.material.Material.LEAVES
				&& m != net.minecraft.block.material.Material.WOOD && m != net.minecraft.block.material.Material.GOURD
				&& m != net.minecraft.block.material.Material.CACTUS;
	}

	/** The height of the ground (the block above its top block) at (x, z). */
	public static int groundHeight(World world, int x, int z) {
		BlockPos p = new BlockPos(x, world.getHeight(x, z), z);

		while (p.getY() > 0 && !isGround(world.getBlockState(p.down()).getMaterial())) {
			p = p.down();
		}

		return p.getY();
	}

	private static final class Noise {
		final long seed;
		final NoiseGeneratorPerlin perlin, deepDark;

		Noise(long seed) {
			this.seed = seed;
			this.perlin = new NoiseGeneratorPerlin(new EaglercraftRandom(seed), 1);
			this.deepDark = new NoiseGeneratorPerlin(new EaglercraftRandom(seed ^ 0x6465657064L), 1);
		}
	}

	/** The Deep Dark is only this deep (1.20: far down, under the dripstone and lush caves' depths). */
	public static final int DEEP_DARK_TOP = 40;

	private static volatile Noise noise;

	private AeroCaveBiomes() {
	}

	/** A one-way value made from the world seed (lush areas only depend on it). */
	public static long deriveLushSeed(long worldSeed) {
		long a = mix(worldSeed ^ 0x6c757368L), b = mix(worldSeed * 0x9E3779B97F4A7C15L + 0x4c757368L);
		long v = (a & 0xFFFFFFFF00000000L) | (b >>> 32);
		return v == 0L ? 1L : v;
	}

	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/** 0 when not known (a client on another server, or a world without lush caves). */
	public static long lushSeed(World world) {
		if (world.isRemote) {
			return world.aeroLushSeed;
		}

		return hasLushCaves(world) ? deriveLushSeed(world.getSeed()) : 0L;
	}

	/** Lush caves only generate in the overworld of normal (not flat or debug) worlds. */
	public static boolean hasLushCaves(World world) {
		WorldType t = world.getWorldType();
		return world.provider.getDimensionType() == DimensionType.OVERWORLD && t != WorldType.FLAT
				&& t != WorldType.DEBUG_WORLD;
	}

	/** Whether the column (x, z) is in an area with lush caves. */
	public static boolean lushArea(long lushSeed, int x, int z) {
		if (lushSeed == 0L) {
			return false;
		}

		Noise n = noise;

		if (n == null || n.seed != lushSeed) {
			n = new Noise(lushSeed);
			noise = n;
		}

		return n.perlin.getValue((double) x / 320.0D, (double) z / 320.0D) > 0.55D;
	}

	/**
	 * Whether the column (x, z) is in an area with dripstone caves (the same
	 * noise as lush caves at its other end, so the two never overlap and are as
	 * common: 1.20 has both about as often).
	 */
	public static boolean dripstoneArea(long lushSeed, int x, int z) {
		if (lushSeed == 0L) {
			return false;
		}

		Noise n = noise;

		if (n == null || n.seed != lushSeed) {
			n = new Noise(lushSeed);
			noise = n;
		}

		return n.perlin.getValue((double) x / 320.0D, (double) z / 320.0D) < -0.55D;
	}

	/**
	 * Whether the column (x, z) is in an area with the Deep Dark below (a noise
	 * of its own; lush and dripstone caves come first where they meet).
	 */
	public static boolean deepDarkArea(long lushSeed, int x, int z) {
		if (lushSeed == 0L) {
			return false;
		}

		Noise n = noise;

		if (n == null || n.seed != lushSeed) {
			n = new Noise(lushSeed);
			noise = n;
		}

		return n.deepDark.getValue((double) x / 288.0D, (double) z / 288.0D) > 0.5D;
	}

	public static boolean deepDarkArea(World world, int x, int z) {
		return deepDarkArea(lushSeed(world), x, z);
	}

	public static boolean dripstoneArea(World world, int x, int z) {
		return dripstoneArea(lushSeed(world), x, z);
	}

	public static boolean lushArea(World world, int x, int z) {
		return lushArea(lushSeed(world), x, z);
	}

	/**
	 * The underground biome at {@code pos} of {@code chunk}, or null for the
	 * column's own biome. (y 0 stays the column's biome: 1.12 asks for the biome
	 * at y 0 to decorate a chunk's surface.)
	 */
	public static Biome caveBiome(Chunk chunk, BlockPos pos) {
		World world = chunk.getWorld();

		if (pos.getY() < 1 || world == null || world.provider.getDimensionType() != DimensionType.OVERWORLD) {
			return null;
		}

		int lx = pos.getX() & 15, lz = pos.getZ() & 15;

		if (pos.getY() >= chunk.getHeightValue(lx, lz) - DEPTH) {
			return null;
		}

		long seed = lushSeed(world);

		if (seed == 0L) {
			return null;
		}

		int kind = chunk.aeroCaveColumn(lx, lz, seed);

		if (kind == 1 || pos.getY() >= chunk.aeroGroundHeight(lx, lz) - DEPTH) {
			return null;
		}

		if (kind == 4) {
			return pos.getY() < DEEP_DARK_TOP ? Biomes120.DEEP_DARK : null;
		}

		return kind == 2 ? Biomes120.LUSH_CAVES : Biomes120.DRIPSTONE_CAVES;
	}
}
