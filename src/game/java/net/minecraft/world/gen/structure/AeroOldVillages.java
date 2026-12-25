package net.minecraft.world.gen.structure;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkGeneratorFlat;
import net.minecraft.world.gen.ChunkGeneratorOverworld;

/**
 * Aero Client (Minecraft 1.20): villages from before 1.20 villages (1.12's,
 * in old worlds) made into 1.20 villages.
 * <p>
 * 1.20 knows a village by the beds and bell its villagers claim; 1.12's
 * villages have neither. So each piece of an old village gets, once all of
 * it is loaded, a bed for each villager it was built with, its workplace's
 * job block (a lectern in the library, a smoker in the butcher's, a brewing
 * stand in the church, a smith's block at the forge, composters at the
 * farms) and the bell under the well's roof, only into empty spots with a
 * floor. Its villagers then claim them like 1.20's do, and raids, sieges
 * and stray cats come to it. Each piece is done once (saved with the
 * village).
 */
public final class AeroOldVillages {
	/** Off only in tests (to make a village as 1.12 had it). */
	public static boolean ENABLED = true;

	private static final Map<World, ArrayDeque<Long>> QUEUES = new WeakHashMap<World, ArrayDeque<Long>>();

	private AeroOldVillages() {
	}

	/** A chunk was loaded or populated: its old village pieces may be ready now. */
	public static void chunkReady(World world, int chunkX, int chunkZ) {
		if (!(world instanceof WorldServer)) {
			return;
		}

		synchronized (QUEUES) {
			ArrayDeque<Long> q = QUEUES.get(world);

			if (q == null) {
				q = new ArrayDeque<Long>();
				QUEUES.put(world, q);
			}

			q.add(Long.valueOf((long) chunkX << 32 ^ (chunkZ & 0xffffffffL)));
		}
	}

	/** The world's 1.12 village generator (it keeps the old villages), or null. */
	public static MapGenVillage oldVillages(World world) {
		Object g = ((WorldServer) world).getChunkProvider().aeroGenerator();

		if (g instanceof ChunkGeneratorOverworld) {
			return ((ChunkGeneratorOverworld) g).aeroOldVillages();
		}

		if (g instanceof ChunkGeneratorFlat) {
			return ((ChunkGeneratorFlat) g).aeroOldVillages();
		}

		return null;
	}

	/** Each server tick: the old village pieces in the chunks that came in. */
	public static void tick(WorldServer world) {
		if (!ENABLED) {
			return;
		}

		Set<Long> chunks = new HashSet<Long>();

		synchronized (QUEUES) {
			ArrayDeque<Long> q = QUEUES.get(world);

			if (q == null || q.isEmpty()) {
				return;
			}

			while (!q.isEmpty() && chunks.size() < 256) {
				chunks.add(q.poll());
			}
		}

		MapGenVillage gen = oldVillages(world);

		if (gen == null) {
			return;
		}

		for (StructureStart start : gen.aeroStarts(world)) {
			if (!start.isSizeableStructure()) {
				continue;
			}

			StructureBoundingBox b = start.getBoundingBox();
			boolean near = false;

			for (Long key : chunks) {
				int cx = (int) (key.longValue() >> 32), cz = (int) key.longValue();

				if (b.intersectsWith((cx << 4) - 8, (cz << 4) - 8, (cx << 4) + 31, (cz << 4) + 31)) {
					near = true;
					break;
				}
			}

			if (near && upgrade(world, start)) {
				gen.aeroSave(start);
			}
		}
	}

	/** Gives the village's ready pieces their 1.20 things; true if any piece changed. */
	public static boolean upgrade(World world, StructureStart start) {
		boolean changed = false;

		for (StructureComponent c : start.getComponents()) {
			if (!(c instanceof StructureVillagePieces.Village)) {
				continue;
			}

			StructureVillagePieces.Village v = (StructureVillagePieces.Village) c;

			if (v.aeroUpgraded || !v.aeroBuilt()) {
				continue;
			}

			StructureBoundingBox pb = v.getBoundingBox();
			StructureBoundingBox box = new StructureBoundingBox(pb.minX - 2, pb.minY - 2, pb.minZ - 2, pb.maxX + 2, pb.maxY + 2,
					pb.maxZ + 2);

			if (!ready(world, box)) {
				continue;
			}

			v.aeroUpgrade(world, box);
			v.aeroUpgraded = true;
			changed = true;
		}

		return changed;
	}

	/**
	 * All of it is there: its chunks are loaded and populated (a chunk's
	 * structure blocks come with its own population and its western and
	 * northern neighbours').
	 */
	private static boolean ready(World world, StructureBoundingBox b) {
		for (int cx = (b.minX - 8) >> 4; cx <= b.maxX >> 4; ++cx) {
			for (int cz = (b.minZ - 8) >> 4; cz <= b.maxZ >> 4; ++cz) {
				Chunk c = world.getChunkProvider().getLoadedChunk(cx, cz);

				if (c == null || !c.isTerrainPopulated()) {
					return false;
				}
			}
		}

		return true;
	}

	/**
	 * Tests: an old village's pieces by kind into {@code kinds}; returns how
	 * many are built, how many done, the beds and job blocks (and bell) they
	 * should have got.
	 */
	public static int[] testCount(StructureStart start, Map<String, Integer> kinds) {
		int built = 0, done = 0, beds = 0, jobs = 0, bells = 0;

		for (StructureComponent c : start.getComponents()) {
			if (!(c instanceof StructureVillagePieces.Village)) {
				continue;
			}

			StructureVillagePieces.Village v = (StructureVillagePieces.Village) c;
			String k = c.getClass().getSimpleName();
			kinds.merge(k, 1, Integer::sum);

			if (!v.aeroBuilt()) {
				continue;
			}

			built++;

			if (v.aeroUpgraded) {
				done++;
			}

			beds += k.equals("Hall") || k.equals("House3") ? 2
					: k.equals("Church") || k.equals("House1") || k.equals("House2") || k.equals("House4Garden") || k.equals("WoodHut") ? 1 : 0;
			jobs += k.equals("Church") || k.equals("Hall") || k.equals("House1") || k.equals("House2") || k.startsWith("Field") ? 1 : 0;
			bells += k.equals("Start") ? 1 : 0;
		}

		return new int[] { built, done, beds, jobs, bells };
	}
}
