package net.minecraft.world.gen.structure;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;

/**
 * Aero Client (Minecraft 1.20): pillager outposts.
 * <p>
 * Built like 1.20 builds them, from the official pieces (converted to 1.12
 * blocks by tools/convert_pillager_outpost.py) joined by their jigsaw
 * connectors: the base plate on the surface with the watchtower (plain, with
 * its overgrown overlay of moss and vines on top), and up to three feature
 * plates around it on which cages (one with an iron golem), tents, log piles
 * and targets sit where the ground is level enough. The tower's chest holds
 * 1.20's outpost loot (crossbow, goat horn, sentry armor trim...), its walls
 * the ominous banners. Pillagers spawn anywhere in the outpost's box, in
 * daylight too, and nothing else does.
 * <p>
 * Placement follows 1.20's pillager_outposts structure set: one chance per
 * 32×32 chunk cell (8 apart), kept 1 time in 5 (1.20's legacy_type_1), never
 * within 10 chunks of a village's spot (1.20's villages), in deserts, plains, savannas, snowy
 * plains, taigas and mountains. 1.20's beard_thin terrain adaptation (the
 * ground is flattened under and around the pieces) is done here when the
 * pieces are built: the ground under each piece's box is filled up to it,
 * the ground above it cut away, with slopes around.
 */
public class MapGenPillagerOutpost extends MapGenStructure {
	public static final int SPACING = 32, SEPARATION = 8, SALT = 165745296, MAX_DISTANCE = 80, MAX_DEPTH = 7;
	/** The villages' structure set (1.20's: 34 apart, 8 between, salt 10387312), for the exclusion zone. */
	static final int VILLAGE_SPACING = MapGenAeroVillage.SPACING, VILLAGE_SALT = MapGenAeroVillage.SALT, EXCLUSION_CHUNKS = 10;
	private static final List<Biome.SpawnListEntry> SPAWNS = Collections.singletonList(
			new Biome.SpawnListEntry(net.minecraft.entity.monster.EntityPillager.class, 1, 1, 1));

	private final boolean scramble;
	private final ChunkGeneratorOverworld generator;

	public MapGenPillagerOutpost(boolean scramble, ChunkGeneratorOverworld generator) {
		super(scramble);
		this.scramble = scramble;
		this.generator = generator;
	}

	public String getStructureName() {
		return "Pillager_Outpost";
	}

	public List<Biome.SpawnListEntry> getSpawnList() {
		return SPAWNS;
	}

	/** 1.20's random_spread (spacing 32, separation 8) and the legacy_type_1 frequency (1 in 5). */
	public static boolean isStartChunk(long seed, int chunkX, int chunkZ, boolean scramble) {
		int cx = Math.floorDiv(chunkX, SPACING), cz = Math.floorDiv(chunkZ, SPACING);
		EaglercraftRandom r = new EaglercraftRandom((long) cx * 341873128712L + (long) cz * 132897987541L + seed + SALT,
				scramble);
		int spread = SPACING - SEPARATION;
		int x = cx * SPACING + r.nextInt(spread), z = cz * SPACING + r.nextInt(spread);

		if (chunkX != x || chunkZ != z) {
			return false;
		}

		// StructurePlacement.legacyPillagerOutpostReducer
		EaglercraftRandom f = new EaglercraftRandom((long) (chunkX >> 4 ^ (chunkZ >> 4) << 4) ^ seed, scramble);
		f.nextInt();
		return f.nextInt(5) == 0;
	}

	/** 1.20's exclusion zone: a village's spot (1.20's village placement) within 10 chunks. */
	public static boolean nearVillageSpot(long seed, int chunkX, int chunkZ, boolean scramble) {
		int rx0 = Math.floorDiv(chunkX - EXCLUSION_CHUNKS, VILLAGE_SPACING);
		int rx1 = Math.floorDiv(chunkX + EXCLUSION_CHUNKS, VILLAGE_SPACING);
		int rz0 = Math.floorDiv(chunkZ - EXCLUSION_CHUNKS, VILLAGE_SPACING);
		int rz1 = Math.floorDiv(chunkZ + EXCLUSION_CHUNKS, VILLAGE_SPACING);

		for (int rx = rx0; rx <= rx1; ++rx) {
			for (int rz = rz0; rz <= rz1; ++rz) {
				EaglercraftRandom r = new EaglercraftRandom(
						(long) rx * 341873128712L + (long) rz * 132897987541L + seed + VILLAGE_SALT, scramble);
				int vx = rx * VILLAGE_SPACING + r.nextInt(VILLAGE_SPACING - MapGenAeroVillage.SEPARATION);
				int vz = rz * VILLAGE_SPACING + r.nextInt(VILLAGE_SPACING - MapGenAeroVillage.SEPARATION);

				if (Math.abs(vx - chunkX) <= EXCLUSION_CHUNKS && Math.abs(vz - chunkZ) <= EXCLUSION_CHUNKS) {
					return true;
				}
			}
		}

		return false;
	}

	/** 1.20's has_structure/pillager_outpost, in 1.12 biomes. */
	public static boolean outpostBiome(Biome b) {
		int id = Biome.getIdForBiome(b);
		return id == 1 || id == 2 || id == 17 || id == 130 || id == 35 || id == 12 || id == 5 || id == 19 || id == 3
				|| id == 34 || id == 131 || id == 162 || id == 13 || id == 20;
	}

	protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
		long seed = this.worldObj.getSeed();

		if (!isStartChunk(seed, chunkX, chunkZ, this.scramble) || nearVillageSpot(seed, chunkX, chunkZ, this.scramble)) {
			return false;
		}

		Biome b = this.worldObj.getBiomeProvider().getBiome(new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8));

		if (b != null && net.minecraft.world.biome.AeroMountains.isHills(b) && Biome.getIdForBiome(b) != 13) {
			// (batch 16: 1.20 has outposts in its mountain biomes and groves, not on the windswept hills under them)
			return net.minecraft.world.biome.AeroMountains.beforeChunk(seed, this.generator, (chunkX << 4) + 8, (chunkZ << 4) + 8,
					b) instanceof net.minecraft.world.biome.AeroBiomes16.BiomeMountain120;
		}

		return b != null && outpostBiome(b);
	}

	protected StructureStart getStructureStart(int chunkX, int chunkZ) {
		return new Start(this.worldObj, this.generator, this.rand, chunkX, chunkZ);
	}

	public BlockPos getClosestStrongholdPos(World worldIn, BlockPos pos, boolean findUnexplored) {
		this.worldObj = worldIn;
		int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;

		for (int r = 0; r <= 300; ++r) {
			for (int x = -r; x <= r; ++x) {
				boolean edgeX = x == -r || x == r;

				for (int z = -r; z <= r; ++z) {
					if (!edgeX && z != -r && z != r) {
						continue;
					}

					if (this.canSpawnStructureAtCoords(cx + x, cz + z)) {
						return new BlockPos(((cx + x) << 4) + 8, 64, ((cz + z) << 4) + 8);
					}
				}
			}
		}

		return null;
	}

	// ------------------------------------------------------------------ data

	static class Jigsaw {
		BlockPos pos;
		EnumFacing front, top;
		String name, target, pool, joint;
	}

	static class PieceType {
		String name;
		BlockPos size;
		List<Jigsaw> jigsaws = new ArrayList<Jigsaw>();
	}

	/** A pool element: single (one template), list (several at once) or empty; rigid or terrain_matching. */
	static class Element {
		String kind, template, projection;
		int weight;

		boolean rigid() {
			return !"terrain_matching".equals(this.projection);
		}
	}

	static class Pool {
		String fallback;
		List<Element> elements = new ArrayList<Element>();
	}

	static final Map<String, PieceType> PIECES = new HashMap<String, PieceType>();
	static final Map<String, Pool> POOLS = new HashMap<String, Pool>();
	private static boolean loaded;

	/** Reads structures/aero_pillager_outpost/jigsaw.nbt (made by tools/convert_pillager_outpost.py). */
	static synchronized boolean load() {
		if (loaded) {
			return !PIECES.isEmpty();
		}

		loaded = true;

		try (InputStream in = EagRuntime.getResourceStream("/assets/minecraft/structures/aero_pillager_outpost/jigsaw.nbt")) {
			if (in == null) {
				return false;
			}

			NBTTagCompound root = CompressedStreamTools.readCompressed(in);
			NBTTagList tl = root.getTagList("templates", 10);

			for (int i = 0; i < tl.tagCount(); ++i) {
				NBTTagCompound t = tl.getCompoundTagAt(i);
				PieceType p = new PieceType();
				p.name = t.getString("name");
				NBTTagList sz = t.getTagList("size", 3);
				p.size = new BlockPos(sz.getIntAt(0), sz.getIntAt(1), sz.getIntAt(2));
				NBTTagList js = t.getTagList("jigsaws", 10);

				for (int k = 0; k < js.tagCount(); ++k) {
					NBTTagCompound j = js.getCompoundTagAt(k);
					Jigsaw jg = new Jigsaw();
					NBTTagList jp = j.getTagList("pos", 3);
					jg.pos = new BlockPos(jp.getIntAt(0), jp.getIntAt(1), jp.getIntAt(2));
					jg.front = EnumFacing.byName(j.getString("front"));
					jg.top = EnumFacing.byName(j.getString("top"));
					jg.name = j.getString("name");
					jg.target = j.getString("target");
					jg.pool = j.getString("pool");
					jg.joint = j.getString("joint");
					p.jigsaws.add(jg);
				}

				PIECES.put(p.name, p);
			}

			NBTTagList pl = root.getTagList("pools", 10);

			for (int i = 0; i < pl.tagCount(); ++i) {
				NBTTagCompound t = pl.getCompoundTagAt(i);
				Pool pool = new Pool();
				pool.fallback = t.getString("fallback");
				NBTTagList els = t.getTagList("elements", 10);

				for (int k = 0; k < els.tagCount(); ++k) {
					NBTTagCompound e = els.getCompoundTagAt(k);
					Element el = new Element();
					el.kind = e.getString("kind");
					el.template = e.getString("template");
					el.weight = e.getInteger("weight");
					el.projection = e.getString("projection");
					pool.elements.add(el);
				}

				POOLS.put(t.getString("name"), pool);
			}
		} catch (Exception e) {
			PIECES.clear();
			return false;
		}

		return !PIECES.isEmpty();
	}

	// ------------------------------------------------------------------ geometry

	/** The box of an element (the union of a list's templates). */
	static StructureBoundingBox box(Element el, BlockPos pos, Rotation rot) {
		StructureBoundingBox b = null;

		for (String t : el.template.split(",")) {
			MapGenBastion.PieceType bt = new MapGenBastion.PieceType();
			bt.size = PIECES.get(t).size;
			StructureBoundingBox tb = MapGenBastion.box(bt, pos, rot);
			b = b == null ? tb
					: new StructureBoundingBox(Math.min(b.minX, tb.minX), Math.min(b.minY, tb.minY), Math.min(b.minZ, tb.minZ),
							Math.max(b.maxX, tb.maxX), Math.max(b.maxY, tb.maxY), Math.max(b.maxZ, tb.maxZ));
		}

		return b;
	}

	static List<Jigsaw> jigsaws(Element el) {
		return PIECES.get(el.template.split(",")[0]).jigsaws;
	}

	static List<Element> shuffledElements(Pool pool, EaglercraftRandom rand) {
		List<Element> out = new ArrayList<Element>();

		for (Element e : pool.elements) {
			for (int w = 0; w < e.weight; ++w) {
				out.add(e);
			}
		}

		MapGenBastion.shuffle(out, rand);
		return out;
	}

	/** StructureTemplatePool.getMaxSize: the tallest template in the pool. */
	static int maxSize(Pool pool) {
		int m = 0;

		if (pool != null) {
			for (Element e : pool.elements) {
				if (!"empty".equals(e.kind)) {
					for (String t : e.template.split(",")) {
						m = Math.max(m, PIECES.get(t).size.getY());
					}
				}
			}
		}

		return m;
	}

	static boolean canAttach(EnumFacing front, EnumFacing top, Jigsaw parent, EnumFacing cFront, EnumFacing cTop,
			Jigsaw child) {
		String joint = parent.joint;
		boolean rollable = joint.isEmpty() ? front.getAxis() == EnumFacing.Axis.Y : "rollable".equals(joint);
		return front == cFront.getOpposite() && (rollable || top == cTop) && parent.target.equals(child.name);
	}

	/** Surface heights (first free y, water counted) from the bare terrain, a chunk at a time. */
	static class Heights {
		final ChunkGeneratorOverworld gen;
		final Map<Long, int[]> chunks = new HashMap<Long, int[]>();

		Heights(ChunkGeneratorOverworld gen) {
			this.gen = gen;
		}

		int get(int x, int z) {
			if (this.gen == null) {
				return 64;
			}

			long key = (long) (x >> 4) << 32 ^ ((z >> 4) & 0xffffffffL);
			int[] h = this.chunks.get(Long.valueOf(key));

			if (h == null) {
				h = this.gen.aeroSurfaceHeights(x >> 4, z >> 4);
				this.chunks.put(Long.valueOf(key), h);
			}

			return h[(z & 15) << 4 | (x & 15)];
		}
	}

	static class Placed {
		final Piece piece;
		final MapGenBastion.Space space;
		final int depth;

		Placed(Piece piece, MapGenBastion.Space space, int depth) {
			this.piece = piece;
			this.space = space;
			this.depth = depth;
		}
	}

	/** 1.20's JigsawPlacement.addPieces for the outpost. */
	static void assemble(List<StructureComponent> out, EaglercraftRandom rand, int chunkX, int chunkZ, Heights h) {
		Pool starts = POOLS.get("minecraft:pillager_outpost/base_plates");

		if (starts == null || starts.elements.isEmpty()) {
			return;
		}

		Element first = shuffledElements(starts, rand).get(0);
		Rotation rot = Rotation.values()[rand.nextInt(4)];
		BlockPos at = new BlockPos(chunkX << 4, 0, chunkZ << 4);
		StructureBoundingBox b0 = box(first, at, rot);
		int cx = (b0.minX + b0.maxX) / 2, cz = (b0.minZ + b0.maxZ) / 2;
		at = at.up(h.get(cx, cz));
		Piece start = new Piece(first, at, rot, box(first, at, rot));
		out.add(start);
		MapGenBastion.Space global = new MapGenBastion.Space(new StructureBoundingBox(cx - MAX_DISTANCE, 1,
				cz - MAX_DISTANCE, cx + MAX_DISTANCE, 255, cz + MAX_DISTANCE));
		global.taken.add(start.getBoundingBox());
		LinkedList<Placed> queue = new LinkedList<Placed>();
		queue.add(new Placed(start, global, 0));

		while (!queue.isEmpty()) {
			placeChildren(queue.removeFirst(), out, queue, rand, h);
		}
	}

	private static void placeChildren(Placed parent, List<StructureComponent> out, LinkedList<Placed> queue,
			EaglercraftRandom rand, Heights h) {
		Piece piece = parent.piece;
		boolean parentRigid = piece.element.rigid();
		PlacementSettings ps = new PlacementSettings().setRotation(piece.rotation);
		StructureBoundingBox pb = piece.getBoundingBox();
		int i = pb.minY;
		MapGenBastion.Space inside = null;
		List<Jigsaw> js = new ArrayList<Jigsaw>(jigsaws(piece.element));
		MapGenBastion.shuffle(js, rand);

		for (Jigsaw j : js) {
			EnumFacing front = piece.rotation.rotate(j.front), top = piece.rotation.rotate(j.top);
			BlockPos jpos = Template.transformedBlockPos(ps, j.pos).add(piece.position);
			BlockPos conn = jpos.offset(front);
			int jy = jpos.getY() - i;
			int k = -1;
			Pool pool = POOLS.get(j.pool);

			if (pool == null || pool.elements.isEmpty()) {
				continue;
			}

			Pool fallback = POOLS.get(pool.fallback);
			MapGenBastion.Space space;

			if (pb.isVecInside(conn)) {
				if (inside == null) {
					inside = new MapGenBastion.Space(pb);
				}

				space = inside;
			} else {
				space = parent.space;
			}

			List<Element> candidates = new ArrayList<Element>();

			if (parent.depth != MAX_DEPTH) {
				candidates.addAll(shuffledElements(pool, rand));
			}

			if (fallback != null) {
				candidates.addAll(shuffledElements(fallback, rand));
			}

			placed: for (Element cand : candidates) {
				if ("empty".equals(cand.kind)) {
					break; // (1.20: picking the empty element places nothing)
				}

				List<Rotation> rots = new ArrayList<Rotation>();
				Collections.addAll(rots, Rotation.values());
				MapGenBastion.shuffle(rots, rand);

				for (Rotation r2 : rots) {
					PlacementSettings cps = new PlacementSettings().setRotation(r2);
					List<Jigsaw> cj = new ArrayList<Jigsaw>(jigsaws(cand));
					MapGenBastion.shuffle(cj, rand);
					StructureBoundingBox originBox = box(cand, BlockPos.ORIGIN, r2);
					int expand = 0;

					// 1.20's use_expansion_hack: room above a short piece for what its own jigsaws will hold
					if (originBox.maxY - originBox.minY + 1 <= 16) {
						for (Jigsaw c : cj) {
							BlockPos cp = Template.transformedBlockPos(cps, c.pos).offset(r2.rotate(c.front));

							if (originBox.isVecInside(cp)) {
								Pool cpool = POOLS.get(c.pool);
								expand = Math.max(expand, Math.max(maxSize(cpool), cpool == null ? 0 : maxSize(POOLS.get(cpool.fallback))));
							}
						}
					}

					for (Jigsaw c : cj) {
						if (!canAttach(front, top, j, r2.rotate(c.front), r2.rotate(c.top), c)) {
							continue;
						}

						BlockPos cpos = Template.transformedBlockPos(cps, c.pos);
						BlockPos childPos = conn.subtract(cpos);
						StructureBoundingBox cb = box(cand, childPos, r2);
						int i1 = cb.minY;
						boolean childRigid = cand.rigid();
						int j1 = cpos.getY();
						int k1 = jy - j1 + front.getFrontOffsetY();
						int l1;

						if (parentRigid && childRigid) {
							l1 = i + k1;
						} else {
							if (k == -1) {
								k = h.get(jpos.getX(), jpos.getZ());
							}

							l1 = k - j1;
						}

						int dy = l1 - i1;
						cb = new StructureBoundingBox(cb.minX, cb.minY + dy, cb.minZ, cb.maxX, cb.maxY + dy, cb.maxZ);
						childPos = childPos.up(dy);

						if (expand > 0) {
							int j2 = Math.max(expand + 1, cb.maxY - cb.minY);
							cb.maxY = Math.max(cb.maxY, cb.minY + j2);
						}

						if (!space.fits(cb)) {
							continue;
						}

						space.taken.add(cb);
						Piece child = new Piece(cand, childPos, r2, cb);
						out.add(child);

						if (parent.depth + 1 <= MAX_DEPTH) {
							queue.addLast(new Placed(child, space, parent.depth + 1));
						}

						break placed;
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ start and pieces

	public static class Start extends StructureStart {
		public Start() {
		}

		public Start(World worldIn, ChunkGeneratorOverworld gen, EaglercraftRandom rand, int chunkX, int chunkZ) {
			super(chunkX, chunkZ);

			if (load()) {
				assemble(this.components, rand, chunkX, chunkZ, new Heights(gen));
			}

			this.updateBoundingBox();
		}

		public void generateStructure(World worldIn, EaglercraftRandom rand, StructureBoundingBox structurebb) {
			for (StructureComponent c : this.components) {
				if (c instanceof Piece) {
					((Piece) c).siblings = this.components;
				}
			}

			super.generateStructure(worldIn, rand, structurebb);
		}
	}

	/** One placed piece: a template (or several) at a position and rotation, or an empty plate. */
	public static class Piece extends StructureComponent {
		Element element;
		BlockPos position;
		Rotation rotation;
		/** The outpost's pieces (so levelling the ground never cuts into another piece). */
		List<StructureComponent> siblings;

		public Piece() {
		}

		private boolean inOtherPiece(BlockPos p) {
			if (this.siblings != null) {
				for (StructureComponent c : this.siblings) {
					if (c != this && c instanceof Piece && !((Piece) c).isPlate() && c.getBoundingBox().isVecInside(p)) {
						return true;
					}
				}
			}

			return false;
		}

		Piece(Element element, BlockPos position, Rotation rotation, StructureBoundingBox box) {
			super(0);
			this.element = element;
			this.position = position;
			this.rotation = rotation;
			this.boundingBox = box;
		}

		public String getTemplateName() {
			return this.element == null ? "" : this.element.template;
		}

		/** The base plate and the feature plates hold nothing (but count for the outpost's box). */
		public boolean isPlate() {
			return this.element != null && this.element.template.endsWith("_plate");
		}

		protected void writeStructureToNBT(NBTTagCompound tag) {
			tag.setString("Kind", this.element.kind);
			tag.setString("Template", this.element.template);
			tag.setString("Projection", this.element.projection);
			tag.setInteger("TPX", this.position.getX());
			tag.setInteger("TPY", this.position.getY());
			tag.setInteger("TPZ", this.position.getZ());
			tag.setString("Rot", this.rotation.name());
		}

		protected void readStructureFromNBT(NBTTagCompound tag, TemplateManager manager) {
			load();
			this.element = new Element();
			this.element.kind = tag.getString("Kind");
			this.element.template = tag.getString("Template");
			this.element.projection = tag.getString("Projection");
			this.position = new BlockPos(tag.getInteger("TPX"), tag.getInteger("TPY"), tag.getInteger("TPZ"));
			this.rotation = Rotation.valueOf(tag.getString("Rot"));
		}

		public boolean addComponentParts(World worldIn, EaglercraftRandom randomIn, StructureBoundingBox chunkBox) {
			if (this.element == null || !(worldIn instanceof WorldServer)) {
				return true;
			}

			// the feature plates only carry the features; the base plate is levelled like 1.20's beard
			if (this.isPlate() && !this.element.rigid()) {
				return true;
			}

			this.beard(worldIn, chunkBox);

			if (this.isPlate()) {
				return true;
			}

			TemplateManager tm = ((WorldServer) worldIn).getStructureTemplateManager();

			for (String t : this.element.template.split(",")) {
				Template template = tm.getTemplate(worldIn.getMinecraftServer(),
						new ResourceLocation("aero_pillager_outpost/" + t.substring("pillager_outpost/".length())));
				PlacementSettings ps = new PlacementSettings().setRotation(this.rotation).setBoundingBox(chunkBox)
						.setIgnoreEntities(false).setReplacedBlock(Blocks.STRUCTURE_VOID);
				template.addBlocksToWorld(worldIn, this.position, null, ps, 2);
			}

			return true;
		}

		private static boolean natural(IBlockState s) {
			Material m = s.getMaterial();
			return m == Material.GROUND || m == Material.GRASS || m == Material.ROCK || m == Material.SAND
					|| m == Material.CLAY || m == Material.SNOW || m == Material.CRAFTED_SNOW || m == Material.LEAVES
					|| m == Material.PLANTS || m == Material.VINE || m == Material.WOOD || m == Material.ICE
					|| m == Material.PACKED_ICE || m == Material.GOURD || m == Material.CACTUS;
		}

		private static boolean fillable(IBlockState s) {
			Material m = s.getMaterial();
			return m == Material.AIR || m.isLiquid() || m == Material.PLANTS || m == Material.VINE || m == Material.SNOW
					|| m == Material.LEAVES;
		}

		/**
		 * 1.20's beard_thin, simply: in the piece's footprint the ground is
		 * levelled to its floor (cut away above, filled below with the
		 * biome's ground), and around it the cut and the fill slope off (2
		 * blocks up or down per block away, out to 6 blocks).
		 */
		private void beard(World w, StructureBoundingBox chunkBox) {
			StructureBoundingBox b = this.boundingBox;
			int floor = b.minY;
			int margin = 6;

			for (int x = Math.max(b.minX - margin, chunkBox.minX); x <= Math.min(b.maxX + margin, chunkBox.maxX); ++x) {
				for (int z = Math.max(b.minZ - margin, chunkBox.minZ); z <= Math.min(b.maxZ + margin, chunkBox.maxZ); ++z) {
					int dx = Math.max(0, Math.max(b.minX - x, x - b.maxX));
					int dz = Math.max(0, Math.max(b.minZ - z, z - b.maxZ));
					int d = Math.max(dx, dz);
					int cutFrom = floor + 2 * d, fillTo = floor - 1 - 2 * d;
					Biome biome = w.getBiome(new BlockPos(x, 64, z));

					// cut away above (only the box's height, plus a little in the slope)
					for (int y = cutFrom; y <= Math.min(255, floor + 14); ++y) {
						BlockPos p = new BlockPos(x, y, z);
						IBlockState s = w.getBlockState(p);

						if (s.getMaterial() != Material.AIR && natural(s) && !this.inOtherPiece(p)) {
							w.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
						}
					}

					// fill below, up to the slope's height
					int top = -1;

					for (int y = fillTo; y > fillTo - 14 && y > 1; --y) {
						BlockPos p = new BlockPos(x, y, z);

						if (!fillable(w.getBlockState(p)) || this.inOtherPiece(p)) {
							break;
						}

						top = Math.max(top, y);
					}

					if (top >= 0) {
						for (int y = top; y > top - 14 && y > 1; --y) {
							BlockPos p = new BlockPos(x, y, z);

							if (!fillable(w.getBlockState(p)) || this.inOtherPiece(p)) {
								break;
							}

							w.setBlockState(p, y == top ? biome.topBlock : biome.fillerBlock, 2);
						}
					}

					// a grassy top where the cut left bare filler
					BlockPos surf = new BlockPos(x, cutFrom - 1, z);
					IBlockState s = w.getBlockState(surf);

					if (d <= margin && s == biome.fillerBlock && w.isAirBlock(surf.up()) && !this.inOtherPiece(surf)) {
						w.setBlockState(surf, biome.topBlock, 2);
					}
				}
			}
		}
	}

	/** Test harness: the pieces of the outpost that would start in this chunk. */
	public static List<StructureComponent> testAssemble(ChunkGeneratorOverworld gen, long seed, int chunkX, int chunkZ) {
		List<StructureComponent> out = new ArrayList<StructureComponent>();

		if (load()) {
			assemble(out, new EaglercraftRandom(seed ^ ((long) chunkX * 341873128712L + (long) chunkZ * 132897987541L)),
					chunkX, chunkZ, new Heights(gen));
		}

		return out;
	}

	public static void registerPieces() {
		MapGenStructureIO.registerStructureComponent(MapGenPillagerOutpost.Piece.class, MapGenPillagerOutpost.Piece::new,
				"AeroPillagerOutpost");
	}
}
