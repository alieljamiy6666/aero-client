package net.minecraft.world.gen.structure;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.structure.MapGenAeroVillage.Element;
import net.minecraft.world.gen.structure.MapGenAeroVillage.Jigsaw;
import net.minecraft.world.gen.structure.MapGenAeroVillage.PieceType;
import net.minecraft.world.gen.structure.MapGenAeroVillage.Pool;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;

/**
 * Aero Client (Minecraft 1.20): trail ruins. 1.20's trail_ruins structure
 * set (spacing 34, separation 8, salt 83469867) in taigas, old growth
 * taigas and birch forests and jungles: a jigsaw structure (size 7, 80
 * blocks) from the pool trail_ruins/tower, its start 15 blocks under the
 * ground (1.20's start_height -15 projected to WORLD_SURFACE_WG), all of it
 * buried (the ground around its pieces filled). 1.20's processors: some
 * gravel turned to dirt and coarse dirt and mud bricks to packed mud, and
 * in each piece up to 6 gravel blocks (roads and tower tops 2) made
 * suspicious gravel with the common archaeology loot, and in the houses 3
 * more with the rare loot (pottery sherds, armor trims, the Relic disc).
 */
public class MapGenTrailRuins extends MapGenStructure {
	public static final int SPACING = 34, SEPARATION = 8, SALT = 83469867, MAX_DISTANCE = 80, MAX_DEPTH = 7;

	private final boolean scramble;
	private final ChunkGeneratorOverworld generator;

	public MapGenTrailRuins(boolean scramble, ChunkGeneratorOverworld generator) {
		super(scramble);
		this.scramble = scramble;
		this.generator = generator;
	}

	public String getStructureName() {
		return "Trail_Ruins";
	}

	/** 1.20's has_structure/trail_ruins: taiga, snowy taiga, the old growth taigas and birch forest, jungle. */
	public static boolean biomeFits(Biome b) {
		switch (b == null ? -1 : Biome.getIdForBiome(b)) {
		case 5: case 19: case 133: case 30: case 31: case 158: case 32: case 33: case 160: case 161: case 155: case 156:
		case 21: case 22: case 149:
			return true;
		default:
			return false;
		}
	}

	static boolean isStartChunk(World world, int chunkX, int chunkZ, boolean scramble) {
		ChunkPos p = AeroOceanStructures.potentialChunk(world.getSeed(), chunkX, chunkZ, SPACING, SEPARATION, SALT, scramble);
		return p.chunkXPos == chunkX && p.chunkZPos == chunkZ;
	}

	private final Map<Long, Boolean> spotCache = new java.util.LinkedHashMap<Long, Boolean>(64, 0.75F, true) {
		protected boolean removeEldestEntry(Map.Entry<Long, Boolean> eldest) {
			return this.size() > 256;
		}
	};

	MapGenAeroVillage.Heights heights() {
		return new MapGenAeroVillage.Heights(this.generator, 64);
	}

	static EaglercraftRandom startRandom(long seed, int chunkX, int chunkZ) {
		return new EaglercraftRandom(seed ^ ((long) chunkX * 0x4f9939f508L + (long) chunkZ * 0x1ef1565bd5L) ^ 0x747261696cL);
	}

	boolean canStart(World world, int chunkX, int chunkZ) {
		if (!isStartChunk(world, chunkX, chunkZ, this.scramble) || !load()) {
			return false;
		}

		Long key = Long.valueOf((long) chunkX << 32 ^ (chunkZ & 0xffffffffL) ^ world.getSeed() * 31L);
		Boolean b = this.spotCache.get(key);

		if (b == null) {
			b = Boolean.valueOf(chooseStart(world, chunkX, chunkZ, startRandom(world.getSeed(), chunkX, chunkZ), this.heights()) != null);
			this.spotCache.put(key, b);
		}

		return b.booleanValue();
	}

	protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
		return this.canStart(this.worldObj, chunkX, chunkZ);
	}

	protected StructureStart getStructureStart(int chunkX, int chunkZ) {
		return new Start(this.worldObj, this, chunkX, chunkZ);
	}

	public BlockPos getClosestStrongholdPos(World worldIn, BlockPos pos, boolean findUnexplored) {
		this.worldObj = worldIn;
		ChunkPos c = AeroOceanStructures.nearest(pos.getX() >> 4, pos.getZ() >> 4, SPACING, 160,
				(x, z) -> this.canStart(worldIn, x, z), worldIn.getSeed(), SEPARATION, SALT, this.scramble);
		return c == null ? null : new BlockPos(c.chunkXPos << 4, 64, c.chunkZPos << 4);
	}

	// ------------------------------------------------------------------ data

	static final Map<String, PieceType> PIECES = new HashMap<String, PieceType>();
	static final Map<String, Pool> POOLS = new HashMap<String, Pool>();
	private static boolean loaded;

	/** Reads structures/aero_trail_ruins/jigsaw.nbt (made by tools/convert_ruins.py). */
	static synchronized boolean load() {
		if (loaded) {
			return !PIECES.isEmpty();
		}

		loaded = true;

		try (InputStream in = EagRuntime.getResourceStream("/assets/minecraft/structures/aero_trail_ruins/jigsaw.nbt")) {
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
		} catch (Exception e) {
			PIECES.clear();
			return false;
		}

		return !PIECES.isEmpty();
	}

	static StructureBoundingBox box(Element el, BlockPos pos, Rotation rot) {
		MapGenBastion.PieceType bt = new MapGenBastion.PieceType();
		bt.size = PIECES.get(el.template).size;
		return MapGenBastion.box(bt, pos, rot);
	}

	static class Chosen {
		Element element;
		Rotation rotation;
		BlockPos at;
	}

	/** The start (a tower, turned at random) 15 under the ground at its middle, if its biome is a trail ruins one. */
	static Chosen chooseStart(World world, int chunkX, int chunkZ, EaglercraftRandom rand, MapGenAeroVillage.Heights h) {
		Pool starts = POOLS.get("minecraft:trail_ruins/tower");

		if (starts == null || starts.expanded.isEmpty()) {
			return null;
		}

		Element first = starts.expanded.get(rand.nextInt(starts.expanded.size()));
		Rotation rot = Rotation.values()[rand.nextInt(4)];
		BlockPos at = new BlockPos(chunkX << 4, 0, chunkZ << 4);
		StructureBoundingBox b0 = box(first, at, rot);
		int cx = (b0.minX + b0.maxX) / 2, cz = (b0.minZ + b0.maxZ) / 2;
		// (1.20: the piece's ground level, its floor + 1, at the first free height - 15)
		int y = h.get(cx, cz) - 15 - 1;

		if (y < 5 || !biomeFits(world.getBiomeProvider().getBiome(new BlockPos(cx, y, cz)))) {
			return null;
		}

		Chosen c = new Chosen();
		c.element = first;
		c.rotation = rot;
		c.at = at.up(y);
		return c;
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

	/** 1.20's JigsawPlacement.addPieces (every piece rigid, no expansion hack). */
	static void assemble(List<StructureComponent> out, EaglercraftRandom rand, Chosen c) {
		Piece start = new Piece(c.element, c.at, c.rotation, box(c.element, c.at, c.rotation));
		out.add(start);
		StructureBoundingBox b = start.getBoundingBox();
		int cx = (b.minX + b.maxX) / 2, cz = (b.minZ + b.maxZ) / 2;
		MapGenBastion.Space global = new MapGenBastion.Space(new StructureBoundingBox(cx - MAX_DISTANCE,
				Math.max(1, b.minY - MAX_DISTANCE), cz - MAX_DISTANCE, cx + MAX_DISTANCE, Math.min(255, b.minY + MAX_DISTANCE),
				cz + MAX_DISTANCE));
		global.taken.add(b);
		LinkedList<Placed> queue = new LinkedList<Placed>();
		queue.add(new Placed(start, global, 0));

		while (!queue.isEmpty()) {
			placeChildren(queue.removeFirst(), out, queue, rand);
		}
	}

	private static void placeChildren(Placed parent, List<StructureComponent> out, LinkedList<Placed> queue, EaglercraftRandom rand) {
		Piece piece = parent.piece;
		PlacementSettings ps = new PlacementSettings().setRotation(piece.rotation);
		StructureBoundingBox pb = piece.getBoundingBox();
		int i = pb.minY;
		MapGenBastion.Space inside = null;
		List<Jigsaw> js = new ArrayList<Jigsaw>(PIECES.get(piece.element.template).jigsaws);
		MapGenBastion.shuffle(js, rand);

		for (Jigsaw j : js) {
			EnumFacing front = piece.rotation.rotate(j.front), top = piece.rotation.rotate(j.top);
			BlockPos jpos = Template.transformedBlockPos(ps, j.pos).add(piece.position);
			BlockPos conn = jpos.offset(front);
			int jy = jpos.getY() - i;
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
				List<Element> l = new ArrayList<Element>(pool.expanded);
				MapGenBastion.shuffle(l, rand);
				candidates.addAll(l);
			}

			if (fallback != null) {
				List<Element> l = new ArrayList<Element>(fallback.expanded);
				MapGenBastion.shuffle(l, rand);
				candidates.addAll(l);
			}

			placed: for (Element cand : candidates) {
				if ("empty".equals(cand.kind) || !PIECES.containsKey(cand.template)) {
					break;
				}

				List<Rotation> rots = new ArrayList<Rotation>();
				Collections.addAll(rots, Rotation.values());
				MapGenBastion.shuffle(rots, rand);

				for (Rotation r2 : rots) {
					PlacementSettings cps = new PlacementSettings().setRotation(r2);
					List<Jigsaw> cj = new ArrayList<Jigsaw>(PIECES.get(cand.template).jigsaws);
					MapGenBastion.shuffle(cj, rand);

					for (Jigsaw c : cj) {
						if (!MapGenAeroVillage.canAttach(front, top, j, r2.rotate(c.front), r2.rotate(c.top), c)) {
							continue;
						}

						BlockPos cpos = Template.transformedBlockPos(cps, c.pos);
						BlockPos childPos = conn.subtract(cpos);
						StructureBoundingBox cb = box(cand, childPos, r2);
						int k1 = jy - cpos.getY() + front.getFrontOffsetY();
						int dy = i + k1 - cb.minY;
						cb = new StructureBoundingBox(cb.minX, cb.minY + dy, cb.minZ, cb.maxX, cb.maxY + dy, cb.maxZ);
						childPos = childPos.up(dy);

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

	// ------------------------------------------------------------------ start

	public static class Start extends StructureStart {
		public Start() {
		}

		public Start(World world, MapGenTrailRuins gen, int chunkX, int chunkZ) {
			super(chunkX, chunkZ);

			if (load()) {
				EaglercraftRandom rand = startRandom(world.getSeed(), chunkX, chunkZ);
				Chosen c = chooseStart(world, chunkX, chunkZ, rand, gen.heights());

				if (c != null) {
					assemble(this.components, rand, c);
				}
			}

			this.updateBoundingBox();
		}

		public boolean isSizeableStructure() {
			return !this.components.isEmpty();
		}

		/** All of it buried first (1.20's bury), then the pieces placed. */
		public void generateStructure(World worldIn, EaglercraftRandom rand, StructureBoundingBox box) {
			if (!(worldIn instanceof WorldServer)) {
				return;
			}

			for (StructureComponent c : this.components) {
				if (c.getBoundingBox().intersectsWith(box)) {
					((Piece) c).bury(worldIn, box);
				}
			}

			for (StructureComponent c : this.components) {
				if (c.getBoundingBox().intersectsWith(box)) {
					((Piece) c).place(worldIn, box);
				}
			}
		}
	}

	// ------------------------------------------------------------------ pieces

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

		protected void writeStructureToNBT(NBTTagCompound tag) {
			tag.setString("Template", this.element.template);
			tag.setString("Processors", this.element.processors);
			tag.setInteger("TPX", this.position.getX());
			tag.setInteger("TPY", this.position.getY());
			tag.setInteger("TPZ", this.position.getZ());
			tag.setString("Rot", this.rotation.name());
		}

		protected void readStructureFromNBT(NBTTagCompound tag, TemplateManager manager) {
			load();
			this.element = new Element();
			this.element.kind = "single";
			this.element.template = tag.getString("Template");
			this.element.projection = "rigid";
			this.element.processors = tag.getString("Processors");
			this.position = new BlockPos(tag.getInteger("TPX"), tag.getInteger("TPY"), tag.getInteger("TPZ"));
			this.rotation = Rotation.valueOf(tag.getString("Rot"));
		}

		/** (placed by the start, in its order) */
		public boolean addComponentParts(World worldIn, EaglercraftRandom randomIn, StructureBoundingBox chunkBox) {
			return true;
		}

		/** 1.20's bury (simply): the air, water and lava in and just around the piece, under the ground, filled. */
		void bury(World w, StructureBoundingBox chunkBox) {
			StructureBoundingBox b = this.boundingBox;

			for (int x = Math.max(b.minX - 2, chunkBox.minX); x <= Math.min(b.maxX + 2, chunkBox.maxX); ++x) {
				for (int z = Math.max(b.minZ - 2, chunkBox.minZ); z <= Math.min(b.maxZ + 2, chunkBox.maxZ); ++z) {
					int ground = MapGenRuinedPortal.Piece.surface(w, x, z, true);
					Biome biome = w.getBiome(new BlockPos(x, 64, z));

					for (int y = Math.max(2, b.minY - 2); y <= Math.min(ground - 1, b.maxY + 2); ++y) {
						BlockPos p = new BlockPos(x, y, z);
						Material m = w.getBlockState(p).getMaterial();

						if (m == Material.AIR || m.isLiquid()) {
							w.setBlockState(p, y >= ground - 3 ? biome.fillerBlock : Blocks.STONE.getDefaultState(), 2);
						}
					}
				}
			}
		}

		private static final int COMMON = 0, RARE = 1;

		/**
		 * The template's blocks after 1.20's rule processor, and which become
		 * suspicious gravel (the same in every chunk: 1.20's capped processors,
		 * with a random fixed by the piece).
		 */
		void place(World w, StructureBoundingBox chunkBox) {
			Template t = ((WorldServer) w).getStructureTemplateManager().getTemplate(w.getMinecraftServer(),
					new ResourceLocation("aero_" + this.element.template));
			PlacementSettings ps = new PlacementSettings().setRotation(this.rotation);
			String proc = this.element.processors;
			boolean houses = proc.endsWith("houses_archaeology"), roads = proc.endsWith("roads_archaeology");
			boolean rules = houses || roads;
			List<Template.BlockInfo> blocks = t.aeroBlocks();
			List<IBlockState> states = new ArrayList<IBlockState>(blocks.size());
			List<Integer> gravel = new ArrayList<Integer>();

			for (int i = 0; i < blocks.size(); ++i) {
				Template.BlockInfo info = blocks.get(i);
				IBlockState st = info.blockState;

				if (rules) {
					st = rule(st, Template.transformedBlockPos(ps, info.pos).add(this.position));
				}

				states.add(st);

				if (st.getBlock() == Blocks.GRAVEL) {
					gravel.add(Integer.valueOf(i));
				}
			}

			EaglercraftRandom r = new EaglercraftRandom(w.getSeed() ^ this.position.toLong() * 0x2545F4914F6CDD1DL);

			for (int i = gravel.size() - 1; i > 0; --i) {
				Collections.swap(gravel, i, r.nextInt(i + 1));
			}

			Map<Integer, Integer> suspicious = new HashMap<Integer, Integer>();
			int common = houses ? 6 : 2, rare = houses ? 3 : 0;

			for (int i = 0; i < gravel.size() && i < common + rare; ++i) {
				suspicious.put(gravel.get(i), Integer.valueOf(i < common ? COMMON : RARE));
			}

			for (int i = 0; i < blocks.size(); ++i) {
				Template.BlockInfo info = blocks.get(i);
				BlockPos p = Template.transformedBlockPos(ps, info.pos).add(this.position);

				if (!chunkBox.isVecInside(p)) {
					continue;
				}

				IBlockState st = states.get(i);
				NBTTagCompound te = info.tileentityData;
				Integer kind = suspicious.get(Integer.valueOf(i));

				if (kind != null) {
					st = AeroBlocks.SUSPICIOUS_GRAVEL.getDefaultState();
					te = new NBTTagCompound();
					te.setString("id", "minecraft:brushable_block");
					te.setString("LootTable", kind.intValue() == COMMON ? "minecraft:archaeology/trail_ruins_common"
							: "minecraft:archaeology/trail_ruins_rare");
				} else if (st != info.blockState) {
					te = null;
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
		}

		/** 1.20's trail ruins rules: gravel 20% dirt, else 10% coarse dirt; mud bricks 10% packed mud. */
		static IBlockState rule(IBlockState st, BlockPos p) {
			Block b = st.getBlock();
			EaglercraftRandom r = new EaglercraftRandom(MathHelper.getPositionRandom(p));

			if (b == Blocks.GRAVEL) {
				if (r.nextFloat() < 0.2F) {
					return Blocks.DIRT.getDefaultState();
				}

				if (r.nextFloat() < 0.1F) {
					return Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.COARSE_DIRT);
				}
			} else if (b == Block.getBlockFromName("mud_bricks") && r.nextFloat() < 0.1F) {
				Block packed = Block.getBlockFromName("packed_mud");

				if (packed != null) {
					return packed.getDefaultState();
				}
			}

			return st;
		}
	}

	/** Registers the start and piece for saving and loading. */
	public static void register() {
		MapGenStructureIO.registerStructure(Start.class, Start::new, "Trail_Ruins");
		MapGenStructureIO.registerStructureComponent(Piece.class, Piece::new, "AeroTrailRuinsPiece");
	}

	/** Tests: the ruins that start in this chunk (if they can), built; their pieces' template names. */
	public static List<String> testBuild(World world, MapGenTrailRuins gen, int chunkX, int chunkZ) {
		List<String> names = new ArrayList<String>();

		if (!load()) {
			return names;
		}

		Start s = new Start(world, gen, chunkX, chunkZ);

		if (s.components.isEmpty()) {
			return names;
		}

		StructureBoundingBox b = s.getBoundingBox();
		s.generateStructure(world, new EaglercraftRandom(1L), new StructureBoundingBox(b.minX, 1, b.minZ, b.maxX, 255, b.maxZ));

		for (StructureComponent c : s.components) {
			names.add(((Piece) c).getTemplateName() + " " + c.getBoundingBox());
		}

		return names;
	}

	/** Tests: a start chunk of the ruins near this chunk whose biome fits (or null). */
	public static ChunkPos testFind(World world, MapGenTrailRuins gen, int chunkX, int chunkZ, int maxChunks) {
		return AeroOceanStructures.nearest(chunkX, chunkZ, SPACING, maxChunks, (x, z) -> gen.canStart(world, x, z),
				world.getSeed(), SEPARATION, SALT, gen.scramble);
	}
}
