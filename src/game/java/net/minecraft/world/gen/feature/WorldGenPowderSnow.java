package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks11b;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * Aero Client (Minecraft 1.20): powder snow in the snowy mountains. 1.20 has it
 * in patches on its snowy slopes and groves; 1.12's snowy mountains are the
 * ice mountains, ice spikes, cold taiga hills and the snowy tops of the extreme
 * hills, so there the snow-covered ground gets patches of powder snow (1-3 deep).
 */
public final class WorldGenPowderSnow {
	private WorldGenPowderSnow() {
	}

	private static boolean snowyMountain(Biome b) {
		int id = Biome.getIdForBiome(b);
		return id == 13 || id == 140 || id == 31 || id == 158 || id == 3 || id == 34 || id == 131 || id == 162;
	}

	public static void decorate(World w, EaglercraftRandom rand, int chunkX, int chunkZ) {
		int bx = chunkX * 16 + 8, bz = chunkZ * 16 + 8;

		if (!snowyMountain(w.getBiome(new BlockPos(bx + 8, 64, bz + 8))) || rand.nextInt(3) != 0) {
			return;
		}

		int patches = 1 + rand.nextInt(2);

		for (int i = 0; i < patches; i++) {
			int cx = bx + 4 + rand.nextInt(8), cz = bz + 4 + rand.nextInt(8);
			int radius = 2 + rand.nextInt(3);

			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (dx * dx + dz * dz > radius * radius + rand.nextInt(2)) {
						continue;
					}

					BlockPos top = w.getHeight(new BlockPos(cx + dx, 0, cz + dz));
					IBlockState above = w.getBlockState(top);
					BlockPos ground = top.down();
					IBlockState g = w.getBlockState(ground);

					// only where it snows (the snow layers come after this, so they aren't there yet)
					if (w.getBiome(top).getFloatTemperature(top) >= 0.15F || !snowyGround(g)) {
						continue;
					}

					if (above.getBlock() == Blocks.SNOW_LAYER) {
						w.setBlockState(top, Blocks.AIR.getDefaultState(), 2);
					}

					int depth = 1 + rand.nextInt(3);
					BlockPos p = ground;

					for (int d = 0; d < depth && snowyGround(w.getBlockState(p)); d++) {
						w.setBlockState(p, AeroBlocks11b.POWDER_SNOW.getDefaultState(), 2);
						p = p.down();
					}
				}
			}
		}
	}

	private static boolean snowyGround(IBlockState s) {
		return s.getBlock() == Blocks.SNOW || s.getBlock() == Blocks.GRASS || s.getBlock() == Blocks.DIRT
				|| s.getBlock() == Blocks.STONE;
	}
}
