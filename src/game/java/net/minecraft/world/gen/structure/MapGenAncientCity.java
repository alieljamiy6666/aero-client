package net.minecraft.world.gen.structure;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.AeroCaveBiomes;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.WorldGenSculk;
import net.minecraft.world.gen.structure.template.ITemplateProcessor;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;

/**
 * Aero Client (Minecraft 1.20): ancient cities, deep in the Deep Dark.
 * <p>
 * Built like 1.20 builds them: the official pieces (converted to 1.12 blocks
 * by tools/convert_ancient_city.py) joined by their jigsaw connectors, from
 * one of the three city centres (the portal frame of reinforced deepslate),
 * 7 pieces deep and up to 116 blocks from the middle, without overlapping. The
 * walls, houses, ruins, the ice box and the barracks get their random decay
 * (cracked bricks, missing blocks and lanterns), sculk patches grow where the
 * pieces ask for them (with sculk catalysts and shriekers that can summon
 * wardens), and the chests hold 1.20's loot (echo shards, disc fragments,
 * Swift Sneak books...).
 * <p>
 * Placement follows 1.20's ancient_cities structure set (one city per 24×24
 * chunk cell, at least 8 chunks apart), where the Deep Dark is under land.
 * 1.20 puts the city's portal at y -27 (its floor at -51); here the floor is at
 * y {@link #FLOOR_Y}, above the bedrock and 1.12's lava. 1.20 carves the cave
 * around the city (beard_box): here each piece's box is hollowed out, the
 * ground under it filled, and water or lava next to it walled off (so flooded
 * caves don't pour in). No mobs spawn inside the city.
 */
public class MapGenAncientCity extends MapGenStructure {
	public static final int SPACING = 24, SEPARATION = 8, SALT = 20083232, MAX_DISTANCE = 116, MAX_DEPTH = 7;
	/**
	 * Where the city's floor is (its anchor, the portal frame's middle, is 24
	 * above): above 1.12's lava level (caves are lava below y 11).
	 */
	public static final int FLOOR_Y = 11;

	private final boolean scramble;

	public MapGenAncientCity(boolean scramble) {
		super(scramble);
		this.scramble = scramble;
	}

	public String getStructureName() {
		return "Ancient_City";
	}

	/** 1.20's random_spread placement (spacing 24, separation 8). */
	public static boolean isStartChunk(long seed, int chunkX, int chunkZ, boolean scramble) {
		int cx = Math.floorDiv(chunkX, SPACING), cz = Math.floorDiv(chunkZ, SPACING);
		EaglercraftRandom r = new EaglercraftRandom((long) cx * 341873128712L + (long) cz * 132897987541L + seed + SALT,
				scramble);
		int spread = SPACING - SEPARATION;
		int x = cx * SPACING + r.nextInt(spread), z = cz * SPACING + r.nextInt(spread);
		return chunkX == x && chunkZ == z;
	}

	/** In the Deep Dark (1.20's has_structure/ancient_city), under land (not seas, rivers or beaches). */
	protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
		if (!isStartChunk(this.worldObj.getSeed(), chunkX, chunkZ, this.scramble)) {
			return false;
		}

		int x = (chunkX << 4) + 8, z = (chunkZ << 4) + 8;

		if (!AeroCaveBiomes.deepDarkArea(this.worldObj, x, z)) {
			return false;
		}

		Biome b = this.worldObj.getBiomeProvider().getBiome(new BlockPos(x, 64, z));
		return b != null && b.getBaseHeight() >= 0.1F && !net.minecraft.world.biome.BiomeOcean.class.isInstance(b)
				&& b.getTempCategory() != Biome.TempCategory.OCEAN;
	}

	protected StructureStart getStructureStart(int chunkX, int chunkZ) {
		return new MapGenAncientCity.Start(this.worldObj, this.rand, chunkX, chunkZ);
	}

	public BlockPos getClosestStrongholdPos(World worldIn, BlockPos pos, boolean findUnexplored) {
		this.worldObj = worldIn;
		int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;

		for (int r = 0; r <= 400; ++r) {
			for (int x = -r; x <= r; ++x) {
				boolean edgeX = x == -r || x == r;

				for (int z = -r; z <= r; ++z) {
					if (!edgeX && z != -r && z != r) {
						continue;
					}

					if (this.canSpawnStructureAtCoords(cx + x, cz + z)) {
						return new BlockPos(((cx + x) << 4) + 8, FLOOR_Y, ((cz + z) << 4) + 8);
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

	/** A pool element: single (one template), list (several at once), feature (a sculk patch) or empty. */
	static class Element {
		String kind, template, processors;
		int weight;
	}

	static class Pool {
		String fallback;
		List<Element> elements = new ArrayList<Element>();
	}

	static class Rule {
		Block in; // null = any block
		float chance;
		IBlockState out;
		/** Block rot: these blocks are left out with chance 1 - integrity. */
		float integrity = -1.0F;
		List<Block> rottable;
	}

	static final Map<String, PieceType> PIECES = new HashMap<String, PieceType>();
	static final Map<String, Pool> POOLS = new HashMap<String, Pool>();
	static final Map<String, List<Rule>> PROCESSORS = new HashMap<String, List<Rule>>();
	private static boolean loaded;

	/** Reads structures/aero_ancient_city/jigsaw.nbt (made by tools/convert_ancient_city.py). */
	static synchronized boolean load() {
		if (loaded) {
			return !PIECES.isEmpty();
		}

		loaded = true;

		try (InputStream in = EagRuntime.getResourceStream("/assets/minecraft/structures/aero_ancient_city/jigsaw.nbt")) {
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
					el.processors = e.getString("processors");
					pool.elements.add(el);
				}

				POOLS.put(t.getString("name"), pool);
			}

			NBTTagList pr = root.getTagList("processors", 10);

			for (int i = 0; i < pr.tagCount(); ++i) {
				NBTTagCompound t = pr.getCompoundTagAt(i);
				List<Rule> rules = new ArrayList<Rule>();
				NBTTagList rl = t.getTagList("rules", 10);

				for (int k = 0; k < rl.tagCount(); ++k) {
					NBTTagCompound r = rl.getCompoundTagAt(k);
					Rule rule = new Rule();

					if (r.hasKey("rot")) {
						rule.integrity = r.getFloat("rot");
						rule.rottable = new ArrayList<Block>();
						NBTTagList bl = r.getTagList("blocks", 8);

						for (int b = 0; b < bl.tagCount(); ++b) {
							Block blk = Block.getBlockFromName(bl.getStringTagAt(b));

							if (blk != null) {
								rule.rottable.add(blk);
							}
						}
					} else {
						rule.in = Block.getBlockFromName(r.getString("in"));
						rule.chance = r.getFloat("p");
						NBTTagCompound out = new NBTTagCompound();
						out.setString("Name", r.getString("out"));
						out.setTag("Properties", r.getCompoundTag("outProps"));
						rule.out = NBTUtil.readBlockState(out);
					}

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

	static StructureBoundingBox box(PieceType type, BlockPos pos, Rotation rot) {
		return MapGenBastion.box(bastionType(type), pos, rot);
	}

	private static MapGenBastion.PieceType bastionType(PieceType type) {
		MapGenBastion.PieceType t = new MapGenBastion.PieceType();
		t.size = type.size;
		return t;
	}

	/** The box of an element (the union of a list's templates; one block for a feature). */
	static StructureBoundingBox box(Element el, BlockPos pos, Rotation rot) {
		if ("feature".equals(el.kind)) {
			return new StructureBoundingBox(pos, pos);
		}

		StructureBoundingBox b = null;

		for (String t : el.template.split(",")) {
			StructureBoundingBox tb = box(PIECES.get(t), pos, rot);
			b = b == null ? tb : unite(b, tb);
		}

		return b;
	}

	private static StructureBoundingBox unite(StructureBoundingBox a, StructureBoundingBox b) {
		return new StructureBoundingBox(Math.min(a.minX, b.minX), Math.min(a.minY, b.minY), Math.min(a.minZ, b.minZ),
				Math.max(a.maxX, b.maxX), Math.max(a.maxY, b.maxY), Math.max(a.maxZ, b.maxZ));
	}

	/** The jigsaws an element connects with: its (first) template's, or a feature's one "bottom" facing down. */
	static List<Jigsaw> jigsaws(Element el) {
		if ("feature".equals(el.kind)) {
			Jigsaw j = new Jigsaw();
			j.pos = BlockPos.ORIGIN;
			j.front = EnumFacing.DOWN;
			j.top = EnumFacing.NORTH;
			j.name = "minecraft:bottom";
			j.target = "minecraft:empty";
			j.pool = "minecraft:empty";
			j.joint = "rollable";
			return Collections.singletonList(j);
		}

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

	static boolean canAttach(EnumFacing front, EnumFacing top, Jigsaw parent, EnumFacing cFront, EnumFacing cTop,
			Jigsaw child) {
		String joint = parent.joint;
		boolean rollable = joint.isEmpty() ? front.getAxis() == EnumFacing.Axis.Y : "rollable".equals(joint);
		return front == cFront.getOpposite() && (rollable || top == cTop) && parent.target.equals(child.name);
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

	/** 1.20's JigsawPlacement.addPieces: the city centre placed by its city_anchor, then everything else. */
	static void assemble(List<StructureComponent> out, EaglercraftRandom rand, int chunkX, int chunkZ) {
		Pool starts = POOLS.get("minecraft:ancient_city/city_center");

		if (starts == null || starts.elements.isEmpty()) {
			return;
		}

		Element first = shuffledElements(starts, rand).get(0);
		PieceType type = PIECES.get(first.template);
		Rotation rot = Rotation.values()[rand.nextInt(4)];
		PlacementSettings ps = new PlacementSettings().setRotation(rot);
		BlockPos anchor = BlockPos.ORIGIN;

		for (Jigsaw j : type.jigsaws) {
			if ("minecraft:city_anchor".equals(j.name)) {
				anchor = Template.transformedBlockPos(ps, j.pos);
			}
		}

		BlockPos at = new BlockPos(chunkX << 4, FLOOR_Y + 24, chunkZ << 4).subtract(anchor);
		Piece start = new Piece(first, at, rot);
		out.add(start);
		StructureBoundingBox sb = start.getBoundingBox();
		int cx = (sb.maxX + sb.minX) / 2, cz = (sb.maxZ + sb.minZ) / 2;
		MapGenBastion.Space global = new MapGenBastion.Space(new StructureBoundingBox(cx - MAX_DISTANCE, 1,
				cz - MAX_DISTANCE, cx + MAX_DISTANCE, 250, cz + MAX_DISTANCE));
		global.taken.add(sb);
		LinkedList<Placed> queue = new LinkedList<Placed>();
		queue.add(new Placed(start, global, 0));

		while (!queue.isEmpty()) {
			placeChildren(queue.removeFirst(), out, queue, rand);
		}
	}

	private static void placeChildren(Placed parent, List<StructureComponent> out, LinkedList<Placed> queue,
			EaglercraftRandom rand) {
		Piece piece = parent.piece;
		PlacementSettings ps = new PlacementSettings().setRotation(piece.rotation);
		StructureBoundingBox pb = piece.getBoundingBox();
		MapGenBastion.Space inside = null;
		List<Jigsaw> js = new ArrayList<Jigsaw>(jigsaws(piece.element));
		MapGenBastion.shuffle(js, rand);

		for (Jigsaw j : js) {
			EnumFacing front = piece.rotation.rotate(j.front), top = piece.rotation.rotate(j.top);
			BlockPos jpos = Template.transformedBlockPos(ps, j.pos).add(piece.position);
			BlockPos conn = jpos.offset(front);
			Pool pool = POOLS.get(j.pool);

			if (pool == null || pool.elements.isEmpty()) {
				continue;
			}

			Pool fallback = POOLS.get(pool.fallback);
			boolean nested = pb.isVecInside(conn);
			MapGenBastion.Space space;

			if (nested) {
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

					for (Jigsaw c : cj) {
						if (!canAttach(front, top, j, r2.rotate(c.front), r2.rotate(c.top), c)) {
							continue;
						}

						BlockPos cpos = Template.transformedBlockPos(cps, c.pos);
						BlockPos childPos = conn.subtract(cpos);
						StructureBoundingBox cb = box(cand, childPos, r2);

						if (!space.fits(cb)) {
							continue;
						}

						space.taken.add(cb);
						Piece child = new Piece(cand, childPos, r2);
						out.add(child);

						if (parent.depth + 1 <= MAX_DEPTH && !"feature".equals(cand.kind)) {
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

		public Start(World worldIn, EaglercraftRandom rand, int chunkX, int chunkZ) {
			super(chunkX, chunkZ);

			if (load()) {
				assemble(this.components, rand, chunkX, chunkZ);
			}

			this.updateBoundingBox();
		}
	}

	/** One placed piece: a template (or a list of them, or a sculk patch) at a position and rotation. */
	public static class Piece extends StructureComponent {
		Element element;
		BlockPos position;
		Rotation rotation;

		public Piece() {
		}

		Piece(Element element, BlockPos position, Rotation rotation) {
			super(0);
			this.element = element;
			this.position = position;
			this.rotation = rotation;
			this.boundingBox = box(element, position, rotation);
		}

		public String getTemplateName() {
			return this.element == null ? "" : this.element.template;
		}

		protected void writeStructureToNBT(NBTTagCompound tag) {
			tag.setString("Kind", this.element.kind);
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
			this.element.kind = tag.getString("Kind");
			this.element.template = tag.getString("Template");
			this.element.processors = tag.getString("Processors");
			this.position = new BlockPos(tag.getInteger("TPX"), tag.getInteger("TPY"), tag.getInteger("TPZ"));
			this.rotation = Rotation.valueOf(tag.getString("Rot"));
		}

		public boolean addComponentParts(World worldIn, EaglercraftRandom randomIn, StructureBoundingBox chunkBox) {
			if (this.element == null || !(worldIn instanceof WorldServer)) {
				return true;
			}

			if ("feature".equals(this.element.kind)) {
				// 1.20's sculk_patch_ancient_city (with a catalyst half the time and 1-3 shriekers that can summon)
				if (chunkBox.isVecInside(this.position)) {
					EaglercraftRandom r = new EaglercraftRandom(
							worldIn.getSeed() ^ MathHelper.getPositionRandom(this.position) ^ 0x616e6369L);
					WorldGenSculk.patch(worldIn, r, this.position, new StructureBoundingBox(chunkBox.minX - 8, 1,
							chunkBox.minZ - 8, chunkBox.maxX + 8, 255, chunkBox.maxZ + 8), 1 + r.nextInt(3));
				}

				return true;
			}

			this.hollowOut(worldIn, chunkBox);
			TemplateManager tm = ((WorldServer) worldIn).getStructureTemplateManager();
			final List<Rule> rules = PROCESSORS.get(this.element.processors);

			for (String t : this.element.template.split(",")) {
				Template template = tm.getTemplate(worldIn.getMinecraftServer(),
						new ResourceLocation("aero_ancient_city/" + t.substring("ancient_city/".length())));
				PlacementSettings ps = new PlacementSettings().setRotation(this.rotation).setBoundingBox(chunkBox)
						.setIgnoreEntities(true).setReplacedBlock(Blocks.STRUCTURE_VOID);
				ITemplateProcessor proc = rules == null || rules.isEmpty() ? null : new ITemplateProcessor() {
					@Nullable
					public Template.BlockInfo processBlock(World w, BlockPos pos, Template.BlockInfo info) {
						return applyRules(rules, pos, info);
					}
				};
				template.addBlocksToWorld(worldIn, this.position, proc, ps, 2);
			}

			return true;
		}

		/**
		 * 1.20's beard_box, roughly: the piece's box is hollowed out (its own
		 * blocks then go in), and the ground under it is filled with deepslate
		 * down to solid ground.
		 */
		private void hollowOut(World w, StructureBoundingBox chunkBox) {
			StructureBoundingBox b = this.boundingBox;
			int x0 = Math.max(b.minX, chunkBox.minX), x1 = Math.min(b.maxX, chunkBox.maxX);
			int z0 = Math.max(b.minZ, chunkBox.minZ), z1 = Math.min(b.maxZ, chunkBox.maxZ);
			IBlockState air = Blocks.AIR.getDefaultState();
			IBlockState fill = AeroBlocks.DEEPSLATE.getDefaultState();

			for (int x = x0; x <= x1; ++x) {
				for (int z = z0; z <= z1; ++z) {
					for (int y = b.minY; y <= b.maxY; ++y) {
						BlockPos p = new BlockPos(x, y, z);
						IBlockState s = w.getBlockState(p);

						if (s.getBlock() != Blocks.AIR && s.getBlock() != Blocks.BEDROCK) {
							w.setBlockState(p, air, 2);
						}
					}

					for (int y = b.minY - 1, n = 0; y > 0 && n < 12; --y, ++n) {
						BlockPos p = new BlockPos(x, y, z);
						IBlockState s = w.getBlockState(p);

						if (s.getMaterial().blocksMovement()) {
							break;
						}

						w.setBlockState(p, fill, 2);
					}
				}
			}

			// water or lava next to the box (the sides and the top) is walled off
			for (int x = x0 - 1; x <= x1 + 1; ++x) {
				for (int z = z0 - 1; z <= z1 + 1; ++z) {
					boolean inside = x >= b.minX && x <= b.maxX && z >= b.minZ && z <= b.maxZ;

					if (!chunkBox.isVecInside(new BlockPos(x, 64, z))) {
						continue;
					}

					for (int y = b.minY; y <= b.maxY + 1; ++y) {
						if (inside && y <= b.maxY) {
							continue;
						}

						BlockPos p = new BlockPos(x, y, z);

						if (wet(w.getBlockState(p))) {
							w.setBlockState(p, fill, 2);
						}
					}
				}
			}
		}
	}

	/** Water or lava, or a block with water in it (a waterlogged vein in a flooded cave pours water too). */
	static boolean wet(IBlockState s) {
		return s.getMaterial().isLiquid() || net.minecraft.block.AeroWaterlogging.isWaterlogged(s);
	}

	/**
	 * Whether {@code area} is within {@code margin} blocks of an ancient city's
	 * piece (for lakes and springs, which mustn't flood it).
	 */
	public static boolean nearCity(World w, StructureBoundingBox area, int margin) {
		if (!(w instanceof WorldServer) || w.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD) {
			return false;
		}

		Object gen = ((WorldServer) w).getChunkProvider().aeroGenerator();

		if (!(gen instanceof net.minecraft.world.gen.ChunkGeneratorOverworld)) {
			return false;
		}

		MapGenAncientCity c = ((net.minecraft.world.gen.ChunkGeneratorOverworld) gen).aeroAncientCities();
		StructureBoundingBox a = new StructureBoundingBox(area.minX - margin, area.minY - margin, area.minZ - margin,
				area.maxX + margin, area.maxY + margin, area.maxZ + margin);

		for (StructureStart st : c.structureListing) {
			if (!st.isSizeableStructure() || !st.getBoundingBox().intersectsWith(a)) {
				continue;
			}

			for (StructureComponent p : st.getComponents()) {
				if (p.getBoundingBox().intersectsWith(a)) {
					return true;
				}
			}
		}

		return false;
	}

	/**
	 * After the chunk is decorated (springs, lakes): water and lava inside the
	 * city's pieces are removed and any within 2 blocks around them become
	 * deepslate, so the city doesn't flood (the sauna keeps its own water).
	 */
	public void sealLiquids(World w, int chunkX, int chunkZ) {
		// (the whole 2x2 chunks being decorated: a lake can reach into a chunk decorated before)
		StructureBoundingBox cb = new StructureBoundingBox(chunkX << 4, 1, chunkZ << 4, (chunkX << 4) + 31, 255,
				(chunkZ << 4) + 31);
		IBlockState air = Blocks.AIR.getDefaultState(), fill = AeroBlocks.DEEPSLATE.getDefaultState();
		final int m = 2;

		for (StructureStart st : this.structureListing) {
			if (!st.isSizeableStructure() || !st.getBoundingBox().intersectsWith(cb)) {
				continue;
			}

			for (StructureComponent c : st.getComponents()) {
				if (!(c instanceof Piece) || ((Piece) c).element == null || "feature".equals(((Piece) c).element.kind)) {
					continue;
				}

				StructureBoundingBox b = c.getBoundingBox();

				if (b.maxX + m < cb.minX || b.minX - m > cb.maxX || b.maxZ + m < cb.minZ || b.minZ - m > cb.maxZ) {
					continue;
				}

				boolean sauna = ((Piece) c).element.template.contains("sauna");
				int x0 = Math.max(b.minX - m, cb.minX), x1 = Math.min(b.maxX + m, cb.maxX);
				int z0 = Math.max(b.minZ - m, cb.minZ), z1 = Math.min(b.maxZ + m, cb.maxZ);

				for (int x = x0; x <= x1; ++x) {
					for (int z = z0; z <= z1; ++z) {
						boolean in = x >= b.minX && x <= b.maxX && z >= b.minZ && z <= b.maxZ;

						for (int y = b.minY; y <= b.maxY + m; ++y) {
							BlockPos p = new BlockPos(x, y, z);

							if (!wet(w.getBlockState(p))) {
								continue;
							}

							if (in && y <= b.maxY) {
								if (!sauna) {
									w.setBlockState(p, air, 2);
								}
							} else {
								w.setBlockState(p, fill, 2);
							}
						}
					}
				}
			}
		}
	}

	/** 1.20's block_rot and rule processors: a random number fixed by the position decides. */
	static Template.BlockInfo applyRules(List<Rule> rules, BlockPos pos, Template.BlockInfo info) {
		Block b = info.blockState.getBlock();

		for (Rule rule : rules) {
			if (rule.integrity >= 0.0F) {
				EaglercraftRandom r = new EaglercraftRandom(MathHelper.getPositionRandom(pos) ^ 0x726f74L);

				if (rule.rottable.contains(b) && r.nextFloat() > rule.integrity) {
					return null;
				}
			}
		}

		EaglercraftRandom r = new EaglercraftRandom(MathHelper.getPositionRandom(pos));

		for (Rule rule : rules) {
			if (rule.integrity < 0.0F && rule.in == b && r.nextFloat() < rule.chance) {
				return new Template.BlockInfo(info.pos, rule.out, null);
			}
		}

		return info;
	}

	/** Test harness: the pieces of the city that would start in this chunk. */
	public static List<StructureComponent> testAssemble(long seed, int chunkX, int chunkZ) {
		List<StructureComponent> out = new ArrayList<StructureComponent>();

		if (load()) {
			assemble(out, new EaglercraftRandom(seed ^ ((long) chunkX * 341873128712L + (long) chunkZ * 132897987541L)),
					chunkX, chunkZ);
		}

		return out;
	}

	public static void registerPieces() {
		MapGenStructureIO.registerStructureComponent(MapGenAncientCity.Piece.class, MapGenAncientCity.Piece::new,
				"AeroAncientCity");
	}
}
