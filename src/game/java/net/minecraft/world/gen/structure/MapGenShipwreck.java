package net.minecraft.world.gen.structure;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.template.Template;

/**
 * Aero Client (Minecraft 1.20): shipwrecks (see {@link AeroOceanStructures}).
 * 1.20's shipwrecks structure set: spacing 24, separation 4, salt 165745295.
 */
public class MapGenShipwreck extends MapGenStructure {
	public static final int SPACING = 24, SEPARATION = 4, SALT = 165745295;
	/** 1.20's rotation pivot of every wreck. */
	static final BlockPos PIVOT = new BlockPos(4, 0, 15);
	static final String[] BEACHED = { "with_mast", "sideways_full", "sideways_fronthalf", "sideways_backhalf",
			"rightsideup_full", "rightsideup_fronthalf", "rightsideup_backhalf", "with_mast_degraded",
			"rightsideup_full_degraded", "rightsideup_fronthalf_degraded", "rightsideup_backhalf_degraded" };
	static final String[] OCEAN = { "with_mast", "upsidedown_full", "upsidedown_fronthalf", "upsidedown_backhalf",
			"sideways_full", "sideways_fronthalf", "sideways_backhalf", "rightsideup_full", "rightsideup_fronthalf",
			"rightsideup_backhalf", "with_mast_degraded", "upsidedown_full_degraded", "upsidedown_fronthalf_degraded",
			"upsidedown_backhalf_degraded", "sideways_full_degraded", "sideways_fronthalf_degraded",
			"sideways_backhalf_degraded", "rightsideup_full_degraded", "rightsideup_fronthalf_degraded",
			"rightsideup_backhalf_degraded" };

	private final boolean scramble;

	public MapGenShipwreck(boolean scramble) {
		super(scramble);
		this.scramble = scramble;
	}

	public String getStructureName() {
		return "Shipwreck";
	}

	/** 0: none, 1: in the ocean, 2: on a beach (1.20's biome check at the chunk's corner). */
	static int kindAt(World world, int chunkX, int chunkZ, boolean scramble) {
		ChunkPos p = AeroOceanStructures.potentialChunk(world.getSeed(), chunkX, chunkZ, SPACING, SEPARATION, SALT, scramble);

		if (p.chunkXPos != chunkX || p.chunkZPos != chunkZ) {
			return 0;
		}

		Biome b = world.getBiomeProvider().getBiome(new BlockPos(chunkX << 4, 64, chunkZ << 4));
		return AeroOceanStructures.isOcean(b) ? 1 : AeroOceanStructures.isBeach(b) ? 2 : 0;
	}

	protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
		return kindAt(this.worldObj, chunkX, chunkZ, this.scramble) != 0;
	}

	/** Aero Client (batch 17): the kind /place structure asks for (1: in the ocean, 2: beached), 0 for none. */
	public static int aeroForcedKind = 0;

	protected StructureStart getStructureStart(int chunkX, int chunkZ) {
		return new Start(this.worldObj, this.rand, chunkX, chunkZ,
				(aeroForcedKind != 0 ? aeroForcedKind : kindAt(this.worldObj, chunkX, chunkZ, this.scramble)) == 2);
	}

	public BlockPos getClosestStrongholdPos(World worldIn, BlockPos pos, boolean findUnexplored) {
		this.worldObj = worldIn;
		ChunkPos c = AeroOceanStructures.nearest(pos.getX() >> 4, pos.getZ() >> 4, SPACING, 100,
				(x, z) -> kindAt(worldIn, x, z, this.scramble) == 1, worldIn.getSeed(), SEPARATION, SALT, this.scramble);
		return c == null ? null : new BlockPos(c.chunkXPos << 4, 64, c.chunkZPos << 4);
	}

	public static class Start extends StructureStart {
		public Start() {
		}

		public Start(World world, EaglercraftRandom rand, int chunkX, int chunkZ, boolean beached) {
			super(chunkX, chunkZ);
			Rotation rot = Rotation.values()[rand.nextInt(4)];
			String[] list = beached ? BEACHED : OCEAN;
			String name = list[rand.nextInt(list.length)];
			Template t = AeroOceanStructures.template(world, "aero_shipwreck", name);

			if (t != null) {
				BlockPos size = t.getSize();
				int x0 = chunkX << 4, z0 = chunkZ << 4;
				// 1.20's ShipwreckPiece.postProcess: the average floor height under it (on a beach, half
				// sunk below the lowest point of the beach), the template turned about (4, 0, 15)
				BlockPos pivotShift = PIVOT.subtract(AeroOceanStructures.transform(PIVOT, rot, BlockPos.ORIGIN));
				int sum = 0, min = 256, n = 0;

				for (int dx = 0; dx < size.getX(); ++dx) {
					for (int dz = 0; dz < size.getZ(); ++dz) {
						int h = beached ? AeroOceanStructures.worldSurface(world, x0 + dx, z0 + dz)
								: AeroOceanStructures.oceanFloor(world, x0 + dx, z0 + dz);
						sum += h;
						min = Math.min(min, h);
						++n;
					}
				}

				int y = beached ? min - size.getY() / 2 - rand.nextInt(3) : sum / Math.max(1, n);
				BlockPos origin = new BlockPos(x0, y, z0).add(pivotShift);
				this.components.add(new AeroOceanStructures.Piece("aero_shipwreck", name, origin, rot, size, 1.0F,
						AeroOceanStructures.Piece.SHIPWRECK, false));
			}

			this.updateBoundingBox();
		}
	}
}
