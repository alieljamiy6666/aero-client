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
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockLog;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityZombieVillager;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.feature.WorldGenSavannaTree;
import net.minecraft.world.gen.feature.WorldGenTaiga1;
import net.minecraft.world.gen.feature.WorldGenTaiga2;
import net.minecraft.world.gen.feature.WorldGenTrees;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;

/**
 * Aero Client (Minecraft 1.20): villages, built the way 1.20 builds them.
 * <p>
 * From the official pieces (converted to 1.12 blocks by
 * tools/convert_villages.py) joined by their jigsaw connectors: a town centre
 * (a meeting point with its bell, or a zombie village's, 2 times in 100) on
 * the surface, streets that follow the ground (bridges where they cross
 * water), houses on them with their beds, job blocks and chests, lamp posts,
 * hay piles, trees, farms (wheat, or the type's other crops), animal pens,
 * and the villagers, cats, animals and iron golem the pieces hold. Plains,
 * desert, savanna, snowy and taiga villages, each in its own biomes;
 * villagers wear their type's clothes.
 * <p>
 * (In a superflat world, the village of its biome, on its flat ground.)
 * <p>
 * Placement follows 1.20's villages structure set: one chance per 34×34
 * chunk cell (8 apart, salt 10387312); of the five types, in a random order,
 * the first whose biome is at the town centre is built. 1.20's beard_thin
 * terrain adaptation (the ground levelled under and around the buildings) is
 * done before the pieces are placed. 1.12's villages no longer start in new
 * chunks (old worlds keep the ones they have).
 */
public class MapGenAeroVillage extends MapGenStructure {
	public static final int SPACING = 34, SEPARATION = 8, SALT = 10387312, MAX_DISTANCE = 80, MAX_DEPTH = 6;
	/** How many levels of pieces join on (MAX_DEPTH, or a jigsaw block's Levels while it generates). */
	static int depthLimit = MAX_DEPTH;
	public static final String[] TYPES = { "plains", "desert", "savanna", "snowy", "taiga" };
	/** (for the harness: how many entities the pieces have made) */
	public static int testEntities;

	private final boolean scramble;
	/** The overworld's generator (the bare terrain's heights), or null in a superflat world. */
	private final ChunkGeneratorOverworld generator;
	private final int flatHeight;

	public MapGenAeroVillage(boolean scramble, ChunkGeneratorOverworld generator) {
		super(scramble);
		this.scramble = scramble;
		this.generator = generator;
		this.flatHeight = 64;
	}

	/** A superflat world's villages (plains ones; its surface is at {@code flatHeight}). */
	public MapGenAeroVillage(boolean scramble, int flatHeight) {
		super(scramble);
		this.scramble = scramble;
		this.generator = null;
		this.flatHeight = flatHeight;
	}

	public String getStructureName() {
		return "Aero_Village";
	}

	/** 1.20's random_spread (spacing 34, separation 8, salt 10387312). */
	public static boolean isStartChunk(long seed, int chunkX, int chunkZ, boolean scramble) {
		int cx = Math.floorDiv(chunkX, SPACING), cz = Math.floorDiv(chunkZ, SPACING);
		EaglercraftRandom r = new EaglercraftRandom((long) cx * 341873128712L + (long) cz * 132897987541L + seed + SALT,
				scramble);
		int spread = SPACING - SEPARATION;
		return chunkX == cx * SPACING + r.nextInt(spread) && chunkZ == cz * SPACING + r.nextInt(spread);
	}

	/** 1.20's has_structure/village_* tags, in 1.12 biomes (1.18 merged the hills into their biomes). */
	public static int typeForBiome(Biome b, boolean flat) {
		int id = Biome.getIdForBiome(b);

		if (id == 1 || b == net.minecraft.world.biome.AeroBiomes16.MEADOW) {
			return 0;
		}

		if (id == 2 || id == 17) {
			return 1;
		}

		if (id == 35) {
			return 2;
		}

		if (id == 12) {
			return 3;
		}

		if (id == 5 || id == 19) {
			return 4;
		}

		return -1;
	}

	Heights heights() {
		return new Heights(this.generator, this.flatHeight);
	}

	/** (spots already looked at: a spot whose biome doesn't fit is asked about again and again) */
	private final Map<Long, Boolean> spotCache = new java.util.LinkedHashMap<Long, Boolean>(64, 0.75F, true) {
		protected boolean removeEldestEntry(Map.Entry<Long, Boolean> eldest) {
			return this.size() > 256;
		}
	};

	protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
		long seed = this.worldObj.getSeed();

		if (!isStartChunk(seed, chunkX, chunkZ, this.scramble) || !load()) {
			return false;
		}

		Long key = Long.valueOf((long) chunkX << 32 ^ (chunkZ & 0xffffffffL) ^ seed * 31L);
		Boolean b = this.spotCache.get(key);

		if (b == null) {
			b = Boolean.valueOf(chooseStart(this.worldObj, chunkX, chunkZ, startRandom(seed, chunkX, chunkZ), this.heights(),
					this.generator == null) != null);
			this.spotCache.put(key, b);
		}

		return b.booleanValue();
	}

	EaglercraftRandom startRandom(long seed, int chunkX, int chunkZ) {
		EaglercraftRandom r = new EaglercraftRandom(seed, this.scramble);
		long a = r.nextLong(), b = r.nextLong();
		return new EaglercraftRandom((long) chunkX * a ^ (long) chunkZ * b ^ seed, this.scramble);
	}

	protected StructureStart getStructureStart(int chunkX, int chunkZ) {
		return new Start(this.worldObj, this, startRandom(this.worldObj.getSeed(), chunkX, chunkZ), chunkX, chunkZ);
	}

	public BlockPos getClosestStrongholdPos(World worldIn, BlockPos pos, boolean findUnexplored) {
		this.worldObj = worldIn;
		int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;

		for (int r = 0; r <= 100; ++r) {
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

	/** The village type that would start in this chunk (-1: none), for the harness and /locate. */
	public int typeAt(World worldIn, int chunkX, int chunkZ) {
		this.worldObj = worldIn;

		if (!isStartChunk(worldIn.getSeed(), chunkX, chunkZ, this.scramble) || !load()) {
			return -1;
		}

		Chosen c = chooseStart(worldIn, chunkX, chunkZ, startRandom(worldIn.getSeed(), chunkX, chunkZ), this.heights(), this.generator == null);
		return c == null ? -1 : c.type;
	}

	// ------------------------------------------------------------------ data

	static class Jigsaw {
		BlockPos pos;
		EnumFacing front, top;
		String name, target, pool, joint;
	}

	static class PieceType {
		BlockPos size;
		List<Jigsaw> jigsaws = new ArrayList<Jigsaw>();
	}

	/** A pool element: single (a template), feature or empty; rigid or terrain_matching; its processor list. */
	static class Element {
		String kind, template, projection, processors;
		int weight;

		boolean rigid() {
			return !"terrain_matching".equals(this.projection);
		}

		boolean feature() {
			return "feature".equals(this.kind);
		}
	}

	static class Pool {
		String fallback;
		List<Element> elements = new ArrayList<Element>();
		List<Element> expanded = new ArrayList<Element>();
	}

	/** A processor rule (1.20's RuleProcessor), in 1.12 blocks. */
	static class Rule {
		String in;
		Block block;
		Map<String, String> props = new HashMap<String, String>();
		float probability;
		Block location;
		IBlockState out;
	}

	static final Map<String, PieceType> PIECES = new HashMap<String, PieceType>();
	static final Map<String, Pool> POOLS = new HashMap<String, Pool>();
	static final Map<String, List<Rule>> PROCESSORS = new HashMap<String, List<Rule>>();
	/** 1.20's FeaturePoolElement: a 1×1×1 piece with one jigsaw facing down. */
	static final PieceType FEATURE = new PieceType();
	private static boolean loaded;

	static {
		FEATURE.size = new BlockPos(1, 1, 1);
		Jigsaw j = new Jigsaw();
		j.pos = BlockPos.ORIGIN;
		j.front = EnumFacing.DOWN;
		j.top = EnumFacing.SOUTH;
		j.name = "minecraft:bottom";
		j.target = "minecraft:empty";
		j.pool = "minecraft:empty";
		j.joint = "rollable";
		FEATURE.jigsaws.add(j);
	}

	/** Reads structures/aero_village/jigsaw.nbt (made by tools/convert_villages.py). */
	static synchronized boolean load() {
		if (loaded) {
			return !PIECES.isEmpty();
		}

		loaded = true;

		try (InputStream in = EagRuntime.getResourceStream("/assets/minecraft/structures/aero_village/jigsaw.nbt")) {
			if (in == null) {
				return false;
			}

			NBTTagCompound root = CompressedStreamTools.readCompressed(in);
			NBTTagList tl = root.getTagList("templates", 10);

			for (int i = 0; i < tl.tagCount(); ++i) {
				NBTTagCompound t = tl.getCompoundTagAt(i);
				PieceType p = new PieceType();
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

				PIECES.put(t.getString("name"), p);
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
					el.processors = e.getString("processors");
					pool.elements.add(el);

					for (int w = 0; w < el.weight; ++w) {
						pool.expanded.add(el);
					}
				}

				POOLS.put(t.getString("name"), pool);
			}

			NBTTagList prl = root.getTagList("processors", 10);

			for (int i = 0; i < prl.tagCount(); ++i) {
				NBTTagCompound t = prl.getCompoundTagAt(i);
				List<Rule> rules = new ArrayList<Rule>();
				NBTTagList rl = t.getTagList("rules", 10);

				for (int k = 0; k < rl.tagCount(); ++k) {
					NBTTagCompound r = rl.getCompoundTagAt(k);
					Rule rule = new Rule();
					rule.in = r.getString("in");
					rule.block = r.getString("block").isEmpty() ? null : Block.getBlockFromName(r.getString("block"));
					NBTTagCompound pr = r.getCompoundTag("props");

					for (String key : pr.getKeySet()) {
						rule.props.put(key, pr.getString(key));
					}

					rule.probability = r.getFloat("probability");
					rule.location = r.getString("location").isEmpty() ? null : Block.getBlockFromName(r.getString("location"));
					NBTTagCompound st = new NBTTagCompound();
					st.setString("Name", r.getString("out"));
					st.setTag("Properties", r.getCompoundTag("outProps"));
					rule.out = NBTUtil.readBlockState(st);
					rules.add(rule);
				}

				PROCESSORS.put(t.getString("name"), rules);
			}
		} catch (Exception e) {
			PIECES.clear();
			return false;
		}

		return !PIECES.isEmpty();
	}

	// ------------------------------------------------------------------ geometry

	static PieceType type(Element el) {
		return el.feature() ? FEATURE : PIECES.get(el.template);
	}

	static StructureBoundingBox box(Element el, BlockPos pos, Rotation rot) {
		MapGenBastion.PieceType bt = new MapGenBastion.PieceType();
		bt.size = type(el).size;
		return MapGenBastion.box(bt, pos, rot);
	}

	static List<Element> shuffledElements(Pool pool, EaglercraftRandom rand) {
		List<Element> out = new ArrayList<Element>(pool.expanded);
		MapGenBastion.shuffle(out, rand);
		return out;
	}

	/** StructureTemplatePool.getMaxSize: the tallest template in the pool. */
	static int maxSize(Pool pool) {
		int m = 0;

		if (pool != null) {
			for (Element e : pool.elements) {
				if (!"empty".equals(e.kind)) {
					m = Math.max(m, type(e).size.getY());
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

	/** Surface heights (first free y, water counted) of the bare terrain, a chunk at a time. */
	static class Heights {
		final ChunkGeneratorOverworld gen;
		final int flat;
		final Map<Long, int[]> chunks = new HashMap<Long, int[]>();

		Heights(ChunkGeneratorOverworld gen, int flat) {
			this.gen = gen;
			this.flat = flat;
		}

		int get(int x, int z) {
			if (this.gen == null) {
				return this.flat;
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

	static class Chosen {
		int type;
		Element element;
		Rotation rotation;
		BlockPos at;
	}

	/**
	 * 1.20's ChunkGenerator.tryGenerateStructure for a set of five: the types
	 * in a weighted random order, the first whose start (a random town
	 * centre, turned at random) has its biome at the town centre.
	 */
	/** Aero Client (batch 17): the type /place structure asks for (1.20 places it whatever the biome), -1 for none. */
	public static int aeroForcedType = -1;

	static Chosen chooseStart(World world, int chunkX, int chunkZ, EaglercraftRandom rand, Heights h, boolean flat) {
		List<Integer> types = new ArrayList<Integer>();

		for (int i = 0; i < TYPES.length; ++i) {
			if (aeroForcedType < 0 || aeroForcedType == i) {
				types.add(Integer.valueOf(i));
			}
		}

		while (!types.isEmpty()) {
			int t = types.remove(rand.nextInt(types.size())).intValue();

			Pool starts = POOLS.get("minecraft:village/" + TYPES[t] + "/town_centers");

			if (starts == null || starts.expanded.isEmpty()) {
				continue;
			}

			Element first = starts.expanded.get(rand.nextInt(starts.expanded.size()));
			Rotation rot = Rotation.values()[rand.nextInt(4)];
			BlockPos at = new BlockPos(chunkX << 4, 0, chunkZ << 4);
			StructureBoundingBox b0 = box(first, at, rot);
			int cx = (b0.minX + b0.maxX) / 2, cz = (b0.minZ + b0.maxZ) / 2;
			int y = h.get(cx, cz);
			Biome biome = world.getBiomeProvider().getBiome(new BlockPos(cx, y, cz));

			if (!flat && biome != null && net.minecraft.world.biome.AeroMountains.isHills(biome)) {
				// (batch 16: the mountain biome the hills get there, by the bare land's height: meadows have plains villages)
				biome = net.minecraft.world.biome.AeroMountains.pick(world.getSeed(), biome, cx, cz, y - 1);
			}

			if (aeroForcedType == t || biome != null && typeForBiome(biome, flat) == t) {
				Chosen c = new Chosen();
				c.type = t;
				c.element = first;
				c.rotation = rot;
				c.at = at.up(y);
				return c;
			}
		}

		return null;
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

	/** 1.20's JigsawPlacement.addPieces for a village. */
	static void assemble(List<StructureComponent> out, EaglercraftRandom rand, Chosen c, Heights h) {
		Piece start = new Piece(c.element, c.at, c.rotation, box(c.element, c.at, c.rotation));
		out.add(start);
		StructureBoundingBox b = start.getBoundingBox();
		int cx = (b.minX + b.maxX) / 2, cz = (b.minZ + b.maxZ) / 2;
		MapGenBastion.Space global = new MapGenBastion.Space(new StructureBoundingBox(cx - MAX_DISTANCE,
				Math.max(1, b.minY - MAX_DISTANCE), cz - MAX_DISTANCE, cx + MAX_DISTANCE, Math.min(255, b.minY + MAX_DISTANCE), cz + MAX_DISTANCE));
		global.taken.add(b);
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
		List<Jigsaw> js = new ArrayList<Jigsaw>(type(piece.element).jigsaws);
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

			if (parent.depth != depthLimit) {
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
					List<Jigsaw> cj = new ArrayList<Jigsaw>(type(cand).jigsaws);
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

						if (parent.depth + 1 <= depthLimit) {
							queue.addLast(new Placed(child, space, parent.depth + 1));
						}

						break placed;
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ start

	public static class Start extends StructureStart {
		/** The village's type (TYPES), -1 if none could start. */
		public int villageType = -1;

		public Start() {
		}

		public Start(World worldIn, MapGenAeroVillage gen, EaglercraftRandom rand, int chunkX, int chunkZ) {
			super(chunkX, chunkZ);

			if (load()) {
				Heights h = gen.heights();
				Chosen c = chooseStart(worldIn, chunkX, chunkZ, rand, h, gen.generator == null);

				if (c != null) {
					this.villageType = c.type;
					assemble(this.components, rand, c, h);
				}
			}

			this.updateBoundingBox();
		}

		protected void updateBoundingBox() {
			super.updateBoundingBox();

			if (!this.components.isEmpty()) {
				// (the levelled ground around the buildings belongs to the village too)
				this.boundingBox = new StructureBoundingBox(this.boundingBox.minX - 6, this.boundingBox.minY,
						this.boundingBox.minZ - 6, this.boundingBox.maxX + 6, this.boundingBox.maxY, this.boundingBox.maxZ + 6);
			}
		}

		public boolean isSizeableStructure() {
			return !this.components.isEmpty();
		}

		/**
		 * Like 1.20: the ground is levelled for the buildings first (1.20 does
		 * that while it makes the terrain), then the streets follow it, then
		 * the buildings and the trees and piles go up.
		 */
		public void generateStructure(World worldIn, EaglercraftRandom rand, StructureBoundingBox box) {
			if (!(worldIn instanceof WorldServer)) {
				return;
			}

			for (StructureComponent c : this.components) {
				Piece p = (Piece) c;

				if (p.bearded() && p.beardBox().intersectsWith(box)) {
					p.beard(worldIn, box, this.components);
				}
			}

			for (int pass = 0; pass < 3; ++pass) {
				for (StructureComponent c : this.components) {
					Piece p = (Piece) c;
					int want = p.element.feature() ? 2 : (p.element.rigid() ? 1 : 0);

					if (want == pass && c.getBoundingBox().intersectsWith(box)) {
						p.place(worldIn, box);
					}
				}
			}
		}

		public void writeToNBT(NBTTagCompound tag) {
			super.writeToNBT(tag);
			tag.setInteger("VillageType", this.villageType);
		}

		public void readFromNBT(NBTTagCompound tag) {
			super.readFromNBT(tag);
			this.villageType = tag.getInteger("VillageType");
		}
	}

	// ------------------------------------------------------------------ pieces

	/** One placed piece: a template, or a feature (a tree, a pile...), at a position and rotation. */
	public static class Piece extends StructureComponent {
		Element element;
		BlockPos position;
		Rotation rotation;

		public Piece() {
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

		public BlockPos getPosition() {
			return this.position;
		}

		protected void writeStructureToNBT(NBTTagCompound tag) {
			tag.setString("Kind", this.element.kind);
			tag.setString("Template", this.element.template);
			tag.setString("Projection", this.element.projection);
			tag.setString("Processors", this.element.processors);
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
			this.element.processors = tag.getString("Processors");
			this.position = new BlockPos(tag.getInteger("TPX"), tag.getInteger("TPY"), tag.getInteger("TPZ"));
			this.rotation = Rotation.valueOf(tag.getString("Rot"));
		}

		/** (placed by the start, in its order) */
		public boolean addComponentParts(World worldIn, EaglercraftRandom randomIn, StructureBoundingBox chunkBox) {
			return true;
		}

		// ---- the ground

		private int beardMargin() {
			StructureBoundingBox b = this.boundingBox;
			return Math.max(2, Math.min(6, Math.min(b.getXSize(), b.getZSize()) / 2));
		}

		/** Buildings level the ground (1.20's beard is made for rigid pieces); small things and features don't. */
		boolean bearded() {
			StructureBoundingBox b = this.boundingBox;
			return this.element.rigid() && !this.element.feature() && b.getXSize() >= 3 && b.getZSize() >= 3;
		}

		StructureBoundingBox beardBox() {
			int m = this.beardMargin();
			StructureBoundingBox b = this.boundingBox;
			return new StructureBoundingBox(b.minX - m, b.minY - 16, b.minZ - m, b.maxX + m, b.maxY + 16, b.maxZ + m);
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

		private boolean inOtherBuilding(BlockPos p, List<StructureComponent> all) {
			for (StructureComponent c : all) {
				if (c != this && ((Piece) c).bearded() && c.getBoundingBox().isVecInside(p)) {
					return true;
				}
			}

			return false;
		}

		/**
		 * 1.20's beard_thin, simply: in the piece's footprint the ground is
		 * levelled to its floor (cut away above, filled below with the
		 * biome's ground), and around it the cut and the fill slope off.
		 */
		void beard(World w, StructureBoundingBox chunkBox, List<StructureComponent> all) {
			StructureBoundingBox b = this.boundingBox;
			int floor = b.minY;
			int margin = this.beardMargin();

			for (int x = Math.max(b.minX - margin, chunkBox.minX); x <= Math.min(b.maxX + margin, chunkBox.maxX); ++x) {
				for (int z = Math.max(b.minZ - margin, chunkBox.minZ); z <= Math.min(b.maxZ + margin, chunkBox.maxZ); ++z) {
					int dx = Math.max(0, Math.max(b.minX - x, x - b.maxX));
					int dz = Math.max(0, Math.max(b.minZ - z, z - b.maxZ));
					int d = Math.max(dx, dz);
					int cutFrom = floor + 2 * d, fillTo = floor - 1 - 2 * d;
					Biome biome = w.getBiome(new BlockPos(x, 64, z));
					IBlockState top = biome.topBlock, filler = biome.fillerBlock;

					for (int y = cutFrom; y <= Math.min(255, b.maxY + 2); ++y) {
						BlockPos p = new BlockPos(x, y, z);
						IBlockState s = w.getBlockState(p);

						if (s.getMaterial() != Material.AIR && natural(s) && !(d > 0 && this.inOtherBuilding(p, all))) {
							w.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
						}
					}

					int topY = -1;

					for (int y = fillTo; y > fillTo - 14 && y > 1; --y) {
						BlockPos p = new BlockPos(x, y, z);

						if (!fillable(w.getBlockState(p)) || (d > 0 && this.inOtherBuilding(p, all))) {
							break;
						}

						topY = Math.max(topY, y);
					}

					if (topY >= 0) {
						for (int y = topY; y > topY - 14 && y > 1; --y) {
							BlockPos p = new BlockPos(x, y, z);

							if (!fillable(w.getBlockState(p)) || (d > 0 && this.inOtherBuilding(p, all))) {
								break;
							}

							w.setBlockState(p, y == topY ? top : filler, 2);
						}
					}

					BlockPos surf = new BlockPos(x, cutFrom - 1, z);
					IBlockState s = w.getBlockState(surf);

					if (s == filler && w.isAirBlock(surf.up())) {
						w.setBlockState(surf, top, 2);
					}
				}
			}
		}

		/** The ground's first free y here, as it is now (levelled; trees and plants don't count). */
		static int groundHeight(World w, int x, int z) {
			int y = Math.min(255, w.getHeight(x, z) + 1);

			for (; y > 1; --y) {
				IBlockState s = w.getBlockState(new BlockPos(x, y - 1, z));
				Material m = s.getMaterial();

				if (m != Material.AIR && m != Material.LEAVES && m != Material.PLANTS && m != Material.VINE && m != Material.SNOW
						&& m != Material.WEB && !(s.getBlock() instanceof BlockLog) && m != Material.CACTUS && m != Material.GOURD) {
					break;
				}
			}

			return y;
		}

		// ---- placing

		void place(World w, StructureBoundingBox chunkBox) {
			if (this.element.feature()) {
				if (chunkBox.isVecInside(this.position)) {
					EaglercraftRandom r = new EaglercraftRandom(w.getSeed() ^ this.position.toLong());
					placeFeature(this.element.template, w, r, this.position);
				}

				return;
			}

			TemplateManager tm = ((WorldServer) w).getStructureTemplateManager();
			Template t = tm.getTemplate(w.getMinecraftServer(),
					new ResourceLocation("aero_village/" + this.element.template.substring("village/".length())));
			PlacementSettings ps = new PlacementSettings().setRotation(this.rotation);
			List<Rule> rules = PROCESSORS.get(this.element.processors);
			boolean rigid = this.element.rigid();
			Map<Long, Integer> ground = rigid ? null : new HashMap<Long, Integer>();

			for (Template.BlockInfo info : t.aeroBlocks()) {
				BlockPos p = Template.transformedBlockPos(ps, info.pos).add(this.position);

				if (!rigid) {
					// 1.20's gravity processor: on the ground (WORLD_SURFACE_WG, offset -1)
					long key = (long) p.getX() << 32 ^ (p.getZ() & 0xffffffffL);
					Integer g = ground.get(Long.valueOf(key));

					if (g == null) {
						g = Integer.valueOf(groundHeight(w, p.getX(), p.getZ()));
						ground.put(Long.valueOf(key), g);
					}

					p = new BlockPos(p.getX(), g.intValue() - 1 + info.pos.getY(), p.getZ());
				}

				if (!chunkBox.isVecInside(p)) {
					continue;
				}

				IBlockState st = info.blockState;
				NBTTagCompound te = info.tileentityData;

				if (rules != null) {
					IBlockState o = applyRules(rules, st, w, p);

					if (o != st) {
						st = o;
						te = null;

						if (st.getMaterial() == Material.AIR) {
							continue; // (legacy elements never place air, a rule's either)
						}
					}
				}

				st = st.withRotation(this.rotation);

				if (te != null) {
					TileEntity old = w.getTileEntity(p);

					if (old instanceof IInventory) {
						((IInventory) old).clear();
					}

					w.setBlockState(p, Blocks.BARRIER.getDefaultState(), 4);
				}

				if (w.setBlockState(p, st, 2) && te != null) {
					TileEntity n = w.getTileEntity(p);

					if (n != null) {
						NBTTagCompound c = te.copy();
						c.setInteger("x", p.getX());
						c.setInteger("y", p.getY());
						c.setInteger("z", p.getZ());
						n.readFromNBT(c);
						n.rotate(this.rotation);
					}
				}
			}

			if (rigid) {
				t.aeroAddEntities(w, this.position, this.rotation, chunkBox, e -> {
					++testEntities;
					return finishEntity(w, e);
				});
			}
		}

		static IBlockState applyRules(List<Rule> rules, IBlockState st, World w, BlockPos p) {
			EaglercraftRandom r = null;
			IBlockState there = null;

			for (Rule rule : rules) {
				boolean in;

				if ("doors".equals(rule.in)) {
					in = st.getBlock() instanceof BlockDoor;
				} else {
					in = st.getBlock() == rule.block && sameProps(st, rule.props);

					if (in && "random".equals(rule.in)) {
						if (r == null) {
							r = new EaglercraftRandom(MathHelper.getPositionRandom(p));
						}

						in = r.nextFloat() < rule.probability;
					}
				}

				if (in && rule.location != null) {
					if (there == null) {
						there = w.getBlockState(p);
					}

					in = there.getBlock() == rule.location;
				}

				if (in) {
					return rule.out;
				}
			}

			return st;
		}

		private static boolean sameProps(IBlockState st, Map<String, String> props) {
			if (props.isEmpty()) {
				return true;
			}

			for (net.minecraft.block.properties.IProperty<?> pr : st.getPropertyNames()) {
				String want = props.get(pr.getName());

				if (want != null && !want.equals(name(pr, st))) {
					return false;
				}
			}

			return true;
		}

		@SuppressWarnings({ "unchecked", "rawtypes" })
		private static String name(net.minecraft.block.properties.IProperty pr, IBlockState st) {
			return pr.getName(st.getValue(pr));
		}

		/** Like 1.20's finalizeSpawn for a structure's entities. */
		static boolean finishEntity(World w, Entity e) {
			BlockPos at = new BlockPos(e);

			if (e instanceof EntityVillager) {
				return true; // (its type and job are in the piece)
			}

			if (e instanceof EntityZombieVillager) {
				// (1.20: equipped like any zombie, in its biome's clothes; its job is the piece's)
				EntityZombieVillager z = (EntityZombieVillager) e;
				int prof = z.func_190736_dl();
				z.onInitialSpawn(w.getDifficultyForLocation(at), null);
				z.func_190733_a(prof);
				z.enablePersistence();
				return true;
			}

			if (e instanceof net.minecraft.entity.passive.EntityCat || e instanceof net.minecraft.entity.passive.AbstractHorse
					|| e instanceof net.minecraft.entity.passive.EntitySheep || e instanceof net.minecraft.entity.passive.EntityCow
					|| e instanceof net.minecraft.entity.passive.EntityPig) {
				((EntityLiving) e).onInitialSpawn(w.getDifficultyForLocation(at), null);
				((EntityLiving) e).enablePersistence();
			}

			return true;
		}
	}

	// ------------------------------------------------------------------ features

	private static IBlockState state(String name, String props) {
		NBTTagCompound t = new NBTTagCompound();
		t.setString("Name", name);
		NBTTagCompound p = new NBTTagCompound();

		if (!props.isEmpty()) {
			for (String kv : props.split(",")) {
				String[] a = kv.split("=");
				p.setString(a[0], a[1]);
			}
		}

		t.setTag("Properties", p);
		return NBTUtil.readBlockState(t);
	}

	/** 1.20's village features (placed_feature/*), with 1.12's trees. */
	static void placeFeature(String name, World w, EaglercraftRandom r, BlockPos pos) {
		switch (name) {
		case "oak":
		case "spruce":
		case "pine":
		case "acacia":
			// (would_survive: a sapling could grow here)
			if (!Blocks.SAPLING.canPlaceBlockAt(w, pos)) {
				return;
			}

			if ("oak".equals(name)) {
				new WorldGenTrees(false).generate(w, r, pos);
			} else if ("spruce".equals(name)) {
				new WorldGenTaiga2(false).generate(w, r, pos);
			} else if ("pine".equals(name)) {
				new WorldGenTaiga1().generate(w, r, pos);
			} else {
				new WorldGenSavannaTree(false).generate(w, r, pos);
			}

			return;

		case "pile_hay": {
			EnumFacing.Axis[] axes = EnumFacing.Axis.values();
			blockPile(w, r, pos, () -> Blocks.HAY_BLOCK.getDefaultState().withProperty(net.minecraft.block.BlockRotatedPillar.AXIS,
					axes[r.nextInt(axes.length)]));
			return;
		}

		case "pile_melon":
			blockPile(w, r, pos, () -> Blocks.MELON_BLOCK.getDefaultState());
			return;

		case "pile_snow":
			blockPile(w, r, pos, () -> Blocks.SNOW_LAYER.getDefaultState());
			return;

		case "pile_ice": {
			IBlockState blue = Block.getBlockFromName("blue_ice").getDefaultState();
			blockPile(w, r, pos, () -> r.nextInt(6) == 0 ? blue : Blocks.PACKED_ICE.getDefaultState());
			return;
		}

		case "pile_pumpkin":
			// (the bug sweep: 1.20's carved-less pumpkin has no facing, so only a jack o'lantern gets one: setting it
			// on the pumpkin crashed the world while making the village)
			blockPile(w, r, pos, () -> r.nextInt(20) == 0
					? Blocks.LIT_PUMPKIN.getDefaultState().withProperty(net.minecraft.block.BlockHorizontal.FACING, EnumFacing.Plane.HORIZONTAL.random(r))
					: net.minecraft.block.AeroBlocks16.PUMPKIN.getDefaultState());
			return;

		case "patch_cactus":
			for (int i = 0; i < 10; ++i) {
				BlockPos p = spread(pos, r, 7, 3);

				if (w.isAirBlock(p) && Blocks.CACTUS.canBlockStay(w, p)) {
					int h = biasedToBottom(r, 1, 3);

					for (int k = 0; k < h && w.isAirBlock(p.up(k)); ++k) {
						w.setBlockState(p.up(k), Blocks.CACTUS.getDefaultState(), 2);
					}
				}
			}

			return;

		case "patch_taiga_grass":
			for (int i = 0; i < 32; ++i) {
				BlockPos p = spread(pos, r, 7, 3);
				IBlockState s = Blocks.TALLGRASS.getDefaultState().withProperty(net.minecraft.block.BlockTallGrass.TYPE,
						r.nextInt(5) == 0 ? net.minecraft.block.BlockTallGrass.EnumType.GRASS : net.minecraft.block.BlockTallGrass.EnumType.FERN);

				if (w.isAirBlock(p) && Blocks.TALLGRASS.canBlockStay(w, p, s)) {
					w.setBlockState(p, s, 2);
				}
			}

			return;

		case "patch_berry_bush": {
			IBlockState bush = state("minecraft:sweet_berry_bush", "age=3");

			for (int i = 0; i < 96; ++i) {
				BlockPos p = spread(pos, r, 7, 3);

				if (w.isAirBlock(p) && w.getBlockState(p.down()).getBlock() == Blocks.GRASS) {
					w.setBlockState(p, bush, 2);
				}
			}

			return;
		}

		case "flower_plain": {
			IBlockState[] high = { Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), BlockFlower.EnumFlowerType.POPPY),
					Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), BlockFlower.EnumFlowerType.HOUSTONIA),
					Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), BlockFlower.EnumFlowerType.OXEYE_DAISY),
					Block.getBlockFromName("cornflower").getDefaultState() };

			for (int i = 0; i < 64; ++i) {
				BlockPos p = spread(pos, r, 6, 2);
				IBlockState s = r.nextFloat() < 0.33333334F ? high[r.nextInt(high.length)] : Blocks.YELLOW_FLOWER.getDefaultState();

				if (w.isAirBlock(p) && ((net.minecraft.block.BlockBush) s.getBlock()).canBlockStay(w, p, s)) {
					w.setBlockState(p, s, 2);
				}
			}

			return;
		}

		default:
		}
	}

	private static BlockPos spread(BlockPos pos, EaglercraftRandom r, int xz, int y) {
		return pos.add(r.nextInt(xz + 1) - r.nextInt(xz + 1), r.nextInt(y + 1) - r.nextInt(y + 1), r.nextInt(xz + 1) - r.nextInt(xz + 1));
	}

	private static int biasedToBottom(EaglercraftRandom r, int min, int max) {
		return min + r.nextInt(r.nextInt(max - min + 1) + 1);
	}

	/** 1.20's BlockPileFeature. */
	private static void blockPile(World w, EaglercraftRandom r, BlockPos pos, java.util.function.Supplier<IBlockState> provider) {
		if (pos.getY() < 5) {
			return;
		}

		int i = 2 + r.nextInt(2), j = 2 + r.nextInt(2);

		for (BlockPos p : BlockPos.getAllInBox(pos.add(-i, 0, -j), pos.add(i, 1, j))) {
			int k = pos.getX() - p.getX(), l = pos.getZ() - p.getZ();

			if ((float) (k * k + l * l) <= r.nextFloat() * 10.0F - r.nextFloat() * 6.0F || r.nextFloat() < 0.031D) {
				BlockPos below = p.down();

				if (w.isAirBlock(p) && w.getBlockState(below).func_193401_d(w, below, EnumFacing.UP) == net.minecraft.block.state.BlockFaceShape.SOLID) {
					w.setBlockState(p, provider.get(), 2);
				}
			}
		}
	}

	/** Test harness: the pieces of the village that would start in this chunk (and its type). */
	public List<StructureComponent> testAssemble(World world, int chunkX, int chunkZ, int[] typeOut) {
		this.worldObj = world;
		List<StructureComponent> out = new ArrayList<StructureComponent>();

		if (load()) {
			EaglercraftRandom rand = startRandom(world.getSeed(), chunkX, chunkZ);
			Heights h = this.heights();
			Chosen c = chooseStart(world, chunkX, chunkZ, rand, h, this.generator == null);

			if (c != null) {
				typeOut[0] = c.type;
				assemble(out, rand, c, h);
			}
		}

		return out;
	}

	/**
	 * Test harness: builds a whole village of this type, from this town
	 * centre (null: a random one), at x, z in the world as it is (its ground
	 * from the world's own heights). Returns the pieces' templates.
	 */
	public static List<String> testBuild(World world, int x, int z, int type, String townCentre, long seed) {
		List<String> names = new ArrayList<String>();

		if (!load()) {
			return names;
		}

		Heights h = new Heights(null, 0) {
			int get(int bx, int bz) {
				return Piece.groundHeight(world, bx, bz);
			}
		};
		EaglercraftRandom rand = new EaglercraftRandom(seed);
		Pool starts = POOLS.get("minecraft:village/" + TYPES[type] + "/town_centers");
		Chosen c = new Chosen();
		c.type = type;
		c.element = starts.expanded.get(rand.nextInt(starts.expanded.size()));

		if (townCentre != null) {
			for (Element e : starts.elements) {
				if (e.template.endsWith("/" + townCentre)) {
					c.element = e;
				}
			}
		}

		c.rotation = Rotation.NONE;
		StructureBoundingBox b0 = box(c.element, new BlockPos(x, 0, z), c.rotation);
		c.at = new BlockPos(x, h.get((b0.minX + b0.maxX) / 2, (b0.minZ + b0.maxZ) / 2), z);
		Start start = new Start();
		start.villageType = type;
		assemble(start.components, rand, c, h);
		start.updateBoundingBox();
		StructureBoundingBox all = start.getBoundingBox();

		for (int cx = all.minX >> 4; cx <= all.maxX >> 4; ++cx) {
			for (int cz = all.minZ >> 4; cz <= all.maxZ >> 4; ++cz) {
				world.getChunkFromChunkCoords(cx, cz);
				start.generateStructure(world, rand, new StructureBoundingBox(cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15));
			}
		}

		for (StructureComponent sc : start.components) {
			names.add(((Piece) sc).getTemplateName());
		}

		return names;
	}

	/** Why the last {@link #aeroJigsawGenerate} made nothing (for the tests). */
	public static String aeroJigsawFailure = "";

	/**
	 * Aero Client (Minecraft 1.20 batch 17): 1.20's JigsawPlacement.generateJigsaw for a jigsaw block's Generate:
	 * a random piece from the pool, turned at random, with its jigsaw named like the target at pos, then up to
	 * "levels" levels of pieces joined on. Only the village pools are in this version. Whether it worked (as in 1.20, an
	 * empty piece places nothing and counts).
	 */
	public static boolean aeroJigsawGenerate(World world, String poolName, String target, int levels, BlockPos pos, long seed) {
		aeroJigsawFailure = "";

		if (!load()) {
			aeroJigsawFailure = "no pools";
			return false;
		}

		Pool pool = POOLS.get(poolName);

		if (pool == null || pool.expanded.isEmpty()) {
			aeroJigsawFailure = "no pool " + poolName;
			return false;
		}

		EaglercraftRandom rand = new EaglercraftRandom(seed);
		Element element = pool.expanded.get(rand.nextInt(pool.expanded.size()));

		if ("empty".equals(element.kind)) {
			// (1.20: an empty element places nothing, and that counts as done)
			aeroJigsawFailure = "empty element";
			return true;
		}

		if (!"single".equals(element.kind) && !element.feature()) {
			aeroJigsawFailure = "element " + element.kind;
			return false;
		}

		Rotation rot = Rotation.values()[rand.nextInt(4)];
		List<Jigsaw> named = new ArrayList<Jigsaw>();

		for (Jigsaw j : type(element).jigsaws) {
			if (j.name != null && j.name.equals(target)) {
				named.add(j);
			}
		}

		if (named.isEmpty()) {
			aeroJigsawFailure = "no jigsaw named " + target + " in " + element.template;
			return false;
		}

		Jigsaw j = named.get(rand.nextInt(named.size()));
		BlockPos origin = pos.subtract(Template.transformedBlockPos(new PlacementSettings().setRotation(rot), j.pos));
		Heights h = new Heights(null, 0) {
			int get(int bx, int bz) {
				return Piece.groundHeight(world, bx, bz);
			}
		};
		Chosen c = new Chosen();
		c.element = element;
		c.rotation = rot;
		c.at = origin;
		Start start = new Start();

		for (int t = 0; t < TYPES.length; ++t) {
			if (poolName.contains("/" + TYPES[t] + "/")) {
				start.villageType = t;
				c.type = t;
			}
		}

		int old = depthLimit;
		depthLimit = Math.max(0, Math.min(levels, 20));

		try {
			assemble(start.components, rand, c, h);
		} finally {
			depthLimit = old;
		}

		start.updateBoundingBox();
		StructureBoundingBox all = start.getBoundingBox();

		for (int cx = all.minX >> 4; cx <= all.maxX >> 4; ++cx) {
			for (int cz = all.minZ >> 4; cz <= all.maxZ >> 4; ++cz) {
				world.getChunkFromChunkCoords(cx, cz);
				start.generateStructure(world, rand, new StructureBoundingBox(cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15));
			}
		}

		if (start.components.isEmpty()) {
			aeroJigsawFailure = "no pieces from " + element.template;
		}

		return !start.components.isEmpty();
	}

	public static void registerPieces() {
		MapGenStructureIO.registerStructureComponent(MapGenAeroVillage.Piece.class, MapGenAeroVillage.Piece::new, "AeroVillagePiece");
	}
}
