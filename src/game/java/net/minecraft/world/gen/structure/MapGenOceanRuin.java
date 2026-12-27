package net.minecraft.world.gen.structure;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.template.Template;

/**
 * Aero Client (Minecraft 1.20): ocean ruins (see {@link AeroOceanStructures}).
 * 1.20's ocean_ruins structure set: spacing 20, separation 8, salt 14357621;
 * big ones 30% of the time, and 90% of those with 4-8 small ones around.
 */
public class MapGenOceanRuin extends MapGenStructure {
	public static final int SPACING = 20, SEPARATION = 8, SALT = 14357621;
	static final float LARGE_PROBABILITY = 0.3F, CLUSTER_PROBABILITY = 0.9F;

	private final boolean scramble;

	public MapGenOceanRuin(boolean scramble) {
		super(scramble);
		this.scramble = scramble;
	}

	public String getStructureName() {
		return "Ocean_Ruin";
	}

	/** 0: none, 1: cold (stone brick) ruins, 2: warm (sandstone) ruins. */
	static int kindAt(World world, int chunkX, int chunkZ, boolean scramble) {
		ChunkPos p = AeroOceanStructures.potentialChunk(world.getSeed(), chunkX, chunkZ, SPACING, SEPARATION, SALT, scramble);

		if (p.chunkXPos != chunkX || p.chunkZPos != chunkZ) {
			return 0;
		}

		Biome b = world.getBiomeProvider().getBiome(new BlockPos(chunkX << 4, 64, chunkZ << 4));
		return !AeroOceanStructures.isOcean(b) ? 0 : AeroOceanStructures.warmRuins(b) ? 2 : 1;
	}

	protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
		return kindAt(this.worldObj, chunkX, chunkZ, this.scramble) != 0;
	}

	/** Aero Client (batch 17): the kind /place structure asks for (1: cold, 2: warm), 0 for none. */
	public static int aeroForcedKind = 0;

	protected StructureStart getStructureStart(int chunkX, int chunkZ) {
		return new Start(this.worldObj, this.rand, chunkX, chunkZ,
				(aeroForcedKind != 0 ? aeroForcedKind : kindAt(this.worldObj, chunkX, chunkZ, this.scramble)) == 2);
	}

	public BlockPos getClosestStrongholdPos(World worldIn, BlockPos pos, boolean findUnexplored) {
		this.worldObj = worldIn;
		ChunkPos c = AeroOceanStructures.nearest(pos.getX() >> 4, pos.getZ() >> 4, SPACING, 100,
				(x, z) -> kindAt(worldIn, x, z, this.scramble) != 0, worldIn.getSeed(), SEPARATION, SALT, this.scramble);
		return c == null ? null : new BlockPos(c.chunkXPos << 4, 64, c.chunkZPos << 4);
	}

	static String pick(String prefix, int[] numbers, int i) {
		return prefix + numbers[i];
	}

	public static class Start extends StructureStart {
		public Start() {
		}

		public Start(World world, EaglercraftRandom rand, int chunkX, int chunkZ, boolean warm) {
			super(chunkX, chunkZ);
			BlockPos pos = new BlockPos(chunkX << 4, 90, chunkZ << 4);
			Rotation rot = Rotation.values()[rand.nextInt(4)];
			// 1.20's OceanRuinPieces.addPieces
			boolean large = rand.nextFloat() <= LARGE_PROBABILITY;
			float integrity = large ? 0.9F : 0.8F;
			addPiece(world, pos, rot, rand, warm, large, integrity);

			if (large && rand.nextFloat() <= CLUSTER_PROBABILITY) {
				addCluster(world, rand, rot, pos, warm);
			}

			this.updateBoundingBox();
		}

		private void addCluster(World world, EaglercraftRandom rand, Rotation rot, BlockPos pos, boolean warm) {
			BlockPos a = new BlockPos(pos.getX(), 90, pos.getZ());
			BlockPos b = AeroOceanStructures.transform(new BlockPos(15, 0, 15), rot, BlockPos.ORIGIN).add(a);
			StructureBoundingBox big = new StructureBoundingBox(a, b);
			BlockPos corner = new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
			List<BlockPos> spots = allPositions(rand, corner);
			int n = rand.nextInt(5) + 4;

			for (int j = 0; j < n; ++j) {
				if (!spots.isEmpty()) {
					BlockPos p = spots.remove(rand.nextInt(spots.size()));
					Rotation r = Rotation.values()[rand.nextInt(4)];
					BlockPos q = AeroOceanStructures.transform(new BlockPos(5, 0, 6), r, BlockPos.ORIGIN).add(p);
					StructureBoundingBox small = new StructureBoundingBox(p, q);

					if (!small.intersectsWith(big)) {
						addPiece(world, p, r, rand, warm, false, 0.8F);
					}
				}
			}
		}

		private static int between(EaglercraftRandom r, int a, int b) {
			return a + r.nextInt(b - a + 1);
		}

		private static List<BlockPos> allPositions(EaglercraftRandom r, BlockPos p) {
			List<BlockPos> l = new ArrayList<BlockPos>();
			l.add(p.add(-16 + between(r, 1, 8), 0, 16 + between(r, 1, 7)));
			l.add(p.add(-16 + between(r, 1, 8), 0, between(r, 1, 7)));
			l.add(p.add(-16 + between(r, 1, 8), 0, -16 + between(r, 4, 8)));
			l.add(p.add(between(r, 1, 7), 0, 16 + between(r, 1, 7)));
			l.add(p.add(between(r, 1, 7), 0, -16 + between(r, 4, 6)));
			l.add(p.add(16 + between(r, 1, 7), 0, 16 + between(r, 3, 8)));
			l.add(p.add(16 + between(r, 1, 7), 0, between(r, 1, 7)));
			l.add(p.add(16 + between(r, 1, 7), 0, -16 + between(r, 4, 8)));
			return l;
		}

		private void addPiece(World world, BlockPos pos, Rotation rot, EaglercraftRandom rand, boolean warm, boolean large,
				float integrity) {
			if (warm) {
				String name = large ? "big_warm_" + (4 + rand.nextInt(4)) : "warm_" + (1 + rand.nextInt(8));
				this.place(world, name, pos, rot, integrity, AeroOceanStructures.Piece.WARM_RUIN, large);
			} else {
				int[] numbers = large ? new int[] { 1, 2, 3, 8 } : new int[] { 1, 2, 3, 4, 5, 6, 7, 8 };
				int i = rand.nextInt(numbers.length);
				String pre = large ? "big_" : "";
				this.place(world, pre + "brick_" + numbers[i], pos, rot, integrity, AeroOceanStructures.Piece.COLD_RUIN, large);
				this.place(world, pre + "cracked_" + numbers[i], pos, rot, 0.7F, AeroOceanStructures.Piece.COLD_RUIN, large);
				this.place(world, pre + "mossy_" + numbers[i], pos, rot, 0.5F, AeroOceanStructures.Piece.COLD_RUIN, large);
			}
		}

		/** 1.20's OceanRuinPiece.postProcess: on the floor, sunk down where most of it would float. */
		private void place(World world, String name, BlockPos pos, Rotation rot, float integrity, int kind, boolean large) {
			Template t = AeroOceanStructures.template(world, "aero_ocean_ruin", name);

			if (t == null) {
				return;
			}

			BlockPos size = t.getSize();
			int i = AeroOceanStructures.oceanFloor(world, pos.getX(), pos.getZ());
			BlockPos tp = new BlockPos(pos.getX(), i, pos.getZ());
			BlockPos far = AeroOceanStructures.transform(new BlockPos(size.getX() - 1, 0, size.getZ() - 1), rot,
					BlockPos.ORIGIN).add(tp);
			int k = i - 1, j = 512, l = 0;
			AeroOceanStructures.Terrain terrain = AeroOceanStructures.terrain(world);

			for (int x = Math.min(tp.getX(), far.getX()); x <= Math.max(tp.getX(), far.getX()); ++x) {
				for (int z = Math.min(tp.getZ(), far.getZ()); z <= Math.max(tp.getZ(), far.getZ()); ++z) {
					int y = Math.max(Math.min(k, terrain.top(x, z)), 1);
					j = Math.min(j, y);

					if (y < k - 2) {
						++l;
					}
				}
			}

			int i1 = Math.abs(tp.getX() - far.getX());

			if (k - j > 2 && l > i1 - 2) {
				i = j + 1;
			}

			this.components.add(new AeroOceanStructures.Piece("aero_ocean_ruin", name, new BlockPos(pos.getX(), i, pos.getZ()),
					rot, size, integrity, kind, large));
		}
	}
}
