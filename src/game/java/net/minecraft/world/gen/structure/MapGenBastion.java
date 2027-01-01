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
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.template.ITemplateProcessor;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;

/**
 * Aero Client (Minecraft 1.20): bastion remnants in the Nether.
 *
 * Built like 1.20 builds them: the official bastion pieces (converted to
 * 1.12 blocks by tools/convert_bastions.py) are joined together by their
 * jigsaw connectors, starting from one of the four bastion types (housing
 * units, hoglin stables, treasure room, bridge) at y 33, up to 6 pieces
 * deep and 80 blocks from the middle, without overlapping. The pieces'
 * random decay (cracked bricks, missing blocks), the chests' 1.20 loot and the
 * piglins, piglin brutes and hoglins come with them.
 *
 * Placement follows 1.20's nether_complexes structure set: one complex per
 * 27×27-chunk cell, 3 in 5 of them a bastion; a bastion is left out where a
 * 1.12 nether fortress could be close by.
 */
public class MapGenBastion extends MapGenStructure {
	public static final int SPACING = 27, SEPARATION = 4, SALT = 30084232, START_Y = 33, MAX_DISTANCE = 80, MAX_DEPTH = 6;

	private final boolean scramble;

	public MapGenBastion(boolean scramble) {
		super(scramble);
		this.scramble = scramble;
	}

	public String getStructureName() {
		return "Bastion";
	}

	/** 1.20's random_spread placement (spacing 27, separation 4), then 3 in 5 are bastions. */
	public static boolean isStartChunk(long seed, int chunkX, int chunkZ, boolean scramble) {
		int cx = Math.floorDiv(chunkX, SPACING), cz = Math.floorDiv(chunkZ, SPACING);
		EaglercraftRandom r = new EaglercraftRandom((long) cx * 341873128712L + (long) cz * 132897987541L + seed + SALT,
				scramble);
		int spread = SPACING - SEPARATION;
		int x = cx * SPACING + r.nextInt(spread), z = cz * SPACING + r.nextInt(spread);

		if (chunkX != x || chunkZ != z || r.nextInt(5) >= 3) {
			return false;
		}

		// 1.12's fortresses have their own placement: keep clear of them
		for (int dx = -10; dx <= 10; dx += 2) {
			for (int dz = -10; dz <= 10; dz += 2) {
				if (fortressNear(seed, chunkX + dx, chunkZ + dz, scramble)) {
					return false;
				}
			}
		}

		return true;
	}

	/** MapGenNetherBridge.canSpawnStructureAtCoords, for any chunk of a 2×2 area. */
	private static boolean fortressNear(long seed, int chunkX, int chunkZ, boolean scramble) {
		for (int ox = 0; ox < 2; ++ox) {
			for (int oz = 0; oz < 2; ++oz) {
				int x = chunkX + ox, z = chunkZ + oz;
				int i = x >> 4, j = z >> 4;
				EaglercraftRandom r = new EaglercraftRandom((long) (i ^ j << 4) ^ seed, scramble);
				r.nextInt();

				if (r.nextInt(3) == 0 && x == (i << 4) + 4 + r.nextInt(8) && z == (j << 4) + 4 + r.nextInt(8)) {
					return true;
				}
			}
		}

		return false;
	}

	protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
		// 1.20: no bastions in basalt deltas
		return isStartChunk(this.worldObj.getSeed(), chunkX, chunkZ, this.scramble)
				&& net.minecraft.world.biome.BiomeNether120.kindOf(this.worldObj.getBiomeProvider()
						.getBiome(new BlockPos(chunkX * 16 + 8, 64, chunkZ * 16 + 8))) != net.minecraft.world.biome.BiomeNether120.Kind.BASALT_DELTAS;
	}

	protected StructureStart getStructureStart(int chunkX, int chunkZ) {
		return new MapGenBastion.Start(this.worldObj, this.rand, chunkX, chunkZ);
	}

	public BlockPos getClosestStrongholdPos(World worldIn, BlockPos pos, boolean findUnexplored) {
		this.worldObj = worldIn;
		int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;

		for (int r = 0; r <= 1000; ++r) {
			for (int x = -r; x <= r; ++x) {
				boolean edgeX = x == -r || x == r;

				for (int z = -r; z <= r; ++z) {
					if (!edgeX && z != -r && z != r) {
						continue;
					}

					if (this.canSpawnStructureAtCoords(cx + x, cz + z)) {
						return new BlockPos(((cx + x) << 4) + 8, START_Y, ((cz + z) << 4) + 8);
					}
				}
			}
		}

		return null;
	}

	// ------------------------------------------------------------------ data

	/** One jigsaw connector of a piece (in the piece's own coordinates, unrotated). */
	static class Jigsaw {
		BlockPos pos;
		EnumFacing front, top;
		String name, target, pool, joint;
	}

	static class PieceType {
		String name;
		BlockPos size;
		List<Jigsaw> jigsaws = new ArrayList<Jigsaw>();
		String mob, mobHand;
		double mobX, mobY, mobZ;
	}

	static class Pool {
		String fallback;
		List<String> templates = new ArrayList<String>();
		List<Integer> weights = new ArrayList<Integer>();
		List<String> processors = new ArrayList<String>();
	}

	static class Rule {
		Block in; // null = any block
		float chance;
		IBlockState out;
	}

	static final Map<String, PieceType> PIECES = new HashMap<String, PieceType>();
	static final Map<String, Pool> POOLS = new HashMap<String, Pool>();
	static final Map<String, List<Rule>> PROCESSORS = new HashMap<String, List<Rule>>();
	private static boolean loaded;

	/** Reads structures/aero_bastion/jigsaw.nbt (made by tools/convert_bastions.py). */
	static synchronized boolean load() {
		if (loaded) {
			return !PIECES.isEmpty();
		}

		loaded = true;

		try (InputStream in = EagRuntime.getResourceStream("/assets/minecraft/structures/aero_bastion/jigsaw.nbt")) {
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
				p.mob = t.getString("mob");
				p.mobHand = t.getString("mobHand");
				NBTTagList mp = t.getTagList("mobPos", 6);
				p.mobX = mp.getDoubleAt(0);
				p.mobY = mp.getDoubleAt(1);
				p.mobZ = mp.getDoubleAt(2);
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
					pool.templates.add(e.getString("template"));
					pool.weights.add(Integer.valueOf(e.getInteger("weight")));
					pool.processors.add(e.getString("processors"));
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
					String in2 = r.getString("in");
					rule.in = "*".equals(in2) ? null : Block.getBlockFromName(in2);
					rule.chance = r.getFloat("p");
					NBTTagCompound out = new NBTTagCompound();
					out.setString("Name", r.getString("out"));
					out.setTag("Properties", r.getCompoundTag("outProps"));
					rule.out = NBTUtil.readBlockState(out);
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

	/** A block box: min inclusive, max inclusive. */
	static StructureBoundingBox box(PieceType type, BlockPos pos, Rotation rot) {
		BlockPos a = Template.transformedBlockPos(new PlacementSettings().setRotation(rot), BlockPos.ORIGIN);
		BlockPos b = Template.transformedBlockPos(new PlacementSettings().setRotation(rot),
				new BlockPos(type.size.getX() - 1, type.size.getY() - 1, type.size.getZ() - 1));
		return new StructureBoundingBox(Math.min(a.getX(), b.getX()) + pos.getX(), Math.min(a.getY(), b.getY()) + pos.getY(),
				Math.min(a.getZ(), b.getZ()) + pos.getZ(), Math.max(a.getX(), b.getX()) + pos.getX(),
				Math.max(a.getY(), b.getY()) + pos.getY(), Math.max(a.getZ(), b.getZ()) + pos.getZ());
	}

	/** 1.20's VoxelShape "free space": a container box with boxes carved out of it. */
	static class Space {
		final StructureBoundingBox container;
		final List<StructureBoundingBox> taken = new ArrayList<StructureBoundingBox>();

		Space(StructureBoundingBox container) {
			this.container = container;
		}

		/** The whole box fits (touching faces is fine: 1.20 shrinks the box by 0.25 first). */
		boolean fits(StructureBoundingBox b) {
			if (b.minX < this.container.minX || b.minY < this.container.minY || b.minZ < this.container.minZ
					|| b.maxX > this.container.maxX || b.maxY > this.container.maxY || b.maxZ > this.container.maxZ) {
				return false;
			}

			for (StructureBoundingBox t : this.taken) {
				if (b.intersectsWith(t)) {
					return false;
				}
			}

			return true;
		}
	}

	static class Placed {
		final Piece piece;
		final Space space;
		final int depth;

		Placed(Piece piece, Space space, int depth) {
			this.piece = piece;
			this.space = space;
			this.depth = depth;
		}
	}

	static List<String> shuffledTemplates(Pool pool, EaglercraftRandom rand) {
		List<String> out = new ArrayList<String>();

		for (int i = 0; i < pool.templates.size(); ++i) {
			for (int w = 0; w < pool.weights.get(i).intValue(); ++w) {
				out.add(pool.templates.get(i) + "|" + pool.processors.get(i));
			}
		}

		shuffle(out, rand);
		return out;
	}

	static <T> void shuffle(List<T> list, EaglercraftRandom rand) {
		for (int i = list.size(); i > 1; --i) {
			Collections.swap(list, i - 1, rand.nextInt(i));
		}
	}

	/** 1.20's JigsawBlock.canAttach (for already rotated directions). */
	static boolean canAttach(EnumFacing front, EnumFacing top, Jigsaw parent, EnumFacing cFront, EnumFacing cTop,
			Jigsaw child) {
		String joint = parent.joint;
		boolean rollable = joint.isEmpty() ? front.getAxis() == EnumFacing.Axis.Y : "rollable".equals(joint);
		return front == cFront.getOpposite() && (rollable || top == cTop) && parent.target.equals(child.name);
	}

	/** 1.20's JigsawPlacement.Placer: builds the whole bastion's piece list. */
	static void assemble(List<StructureComponent> out, EaglercraftRandom rand, int chunkX, int chunkZ) {
		Pool starts = POOLS.get("minecraft:bastion/starts");

		if (starts == null) {
			return;
		}

		List<String> first = shuffledTemplates(starts, rand);
		String[] tp = first.get(0).split("\\|", -1);
		PieceType type = PIECES.get(tp[0]);
		Rotation rot = Rotation.values()[rand.nextInt(4)];
		BlockPos pos = new BlockPos(chunkX << 4, START_Y, chunkZ << 4);
		Piece start = new Piece(type, tp[1], pos, rot);
		out.add(start);
		StructureBoundingBox sb = start.getBoundingBox();
		int cx = (sb.maxX + sb.minX) / 2, cz = (sb.maxZ + sb.minZ) / 2;
		Space global = new Space(new StructureBoundingBox(cx - MAX_DISTANCE, Math.max(1, START_Y - MAX_DISTANCE),
				cz - MAX_DISTANCE, cx + MAX_DISTANCE, Math.min(126, START_Y + MAX_DISTANCE), cz + MAX_DISTANCE));
		global.taken.add(sb);
		LinkedList<Placed> queue = new LinkedList<Placed>();
		queue.add(new Placed(start, global, 0));

		while (!queue.isEmpty()) {
			Placed p = queue.removeFirst();
			placeChildren(p, out, queue, rand);
		}
	}

	private static void placeChildren(Placed parent, List<StructureComponent> out, LinkedList<Placed> queue,
			EaglercraftRandom rand) {
		Piece piece = parent.piece;
		PlacementSettings ps = new PlacementSettings().setRotation(piece.rotation);
		StructureBoundingBox pb = piece.getBoundingBox();
		Space inside = null;
		List<Jigsaw> jigsaws = new ArrayList<Jigsaw>(piece.type.jigsaws);
		shuffle(jigsaws, rand);

		for (Jigsaw j : jigsaws) {
			EnumFacing front = piece.rotation.rotate(j.front), top = piece.rotation.rotate(j.top);
			BlockPos jpos = Template.transformedBlockPos(ps, j.pos).add(piece.position);
			BlockPos conn = jpos.offset(front);
			Pool pool = POOLS.get(j.pool);

			if (pool == null || pool.templates.isEmpty()) {
				continue;
			}

			Pool fallback = POOLS.get(pool.fallback);
			boolean nested = pb.isVecInside(conn);
			Space space;

			if (nested) {
				if (inside == null) {
					inside = new Space(pb);
				}

				space = inside;
			} else {
				space = parent.space;
			}

			List<String> candidates = new ArrayList<String>();

			if (parent.depth != MAX_DEPTH) {
				candidates.addAll(shuffledTemplates(pool, rand));
			}

			if (fallback != null) {
				candidates.addAll(shuffledTemplates(fallback, rand));
			}

			placed: for (String cand : candidates) {
				String[] cp = cand.split("\\|", -1);
				PieceType ct = PIECES.get(cp[0]);

				if (ct == null) {
					continue;
				}

				List<Rotation> rots = new ArrayList<Rotation>();
				Collections.addAll(rots, Rotation.values());
				shuffle(rots, rand);

				for (Rotation r2 : rots) {
					PlacementSettings cps = new PlacementSettings().setRotation(r2);
					List<Jigsaw> cj = new ArrayList<Jigsaw>(ct.jigsaws);
					shuffle(cj, rand);

					for (Jigsaw c : cj) {
						if (!canAttach(front, top, j, r2.rotate(c.front), r2.rotate(c.top), c)) {
							continue;
						}

						BlockPos cpos = Template.transformedBlockPos(cps, c.pos);
						BlockPos childPos = conn.subtract(cpos);
						StructureBoundingBox cb = box(ct, childPos, r2);

						if (!space.fits(cb)) {
							continue;
						}

						space.taken.add(cb);
						Piece child = new Piece(ct, cp[1], childPos, r2);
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

		public Start(World worldIn, EaglercraftRandom rand, int chunkX, int chunkZ) {
			super(chunkX, chunkZ);

			if (load()) {
				assemble(this.components, rand, chunkX, chunkZ);
			}

			this.updateBoundingBox();
		}
	}

	/** One placed bastion piece: an official 1.20 template at a position and rotation. */
	public static class Piece extends StructureComponent {
		PieceType type;

		public String getTemplateName() {
			return this.templateName;
		}

		String templateName, processors;
		BlockPos position;
		Rotation rotation;

		public Piece() {
		}

		Piece(PieceType type, String processors, BlockPos position, Rotation rotation) {
			super(0);
			this.type = type;
			this.templateName = type.name;
			this.processors = processors;
			this.position = position;
			this.rotation = rotation;
			this.boundingBox = box(type, position, rotation);
		}

		protected void writeStructureToNBT(NBTTagCompound tag) {
			tag.setString("Template", this.templateName);
			tag.setString("Processors", this.processors);
			tag.setInteger("TPX", this.position.getX());
			tag.setInteger("TPY", this.position.getY());
			tag.setInteger("TPZ", this.position.getZ());
			tag.setString("Rot", this.rotation.name());
		}

		protected void readStructureFromNBT(NBTTagCompound tag, TemplateManager manager) {
			load();
			this.templateName = tag.getString("Template");
			this.type = PIECES.get(this.templateName);
			this.processors = tag.getString("Processors");
			this.position = new BlockPos(tag.getInteger("TPX"), tag.getInteger("TPY"), tag.getInteger("TPZ"));
			this.rotation = Rotation.valueOf(tag.getString("Rot"));
		}

		public boolean addComponentParts(World worldIn, EaglercraftRandom randomIn, StructureBoundingBox chunkBox) {
			if (this.type == null || !(worldIn instanceof WorldServer)) {
				return true;
			}

			TemplateManager tm = ((WorldServer) worldIn).getStructureTemplateManager();
			Template template = tm.getTemplate(worldIn.getMinecraftServer(),
					new ResourceLocation("aero_bastion/" + this.templateName.substring("bastion/".length())));
			PlacementSettings ps = new PlacementSettings().setRotation(this.rotation).setBoundingBox(chunkBox)
					.setIgnoreEntities(true).setReplacedBlock(Blocks.STRUCTURE_VOID);
			final List<Rule> rules = PROCESSORS.get(this.processors);
			ITemplateProcessor proc = rules == null || rules.isEmpty() ? null : new ITemplateProcessor() {
				@Nullable
				public Template.BlockInfo processBlock(World w, BlockPos pos, Template.BlockInfo info) {
					return applyRules(rules, pos, info);
				}
			};
			template.addBlocksToWorld(worldIn, this.position, proc, ps, 2);

			if (!this.type.mob.isEmpty()) {
				BlockPos rel = new BlockPos(MathHelper.floor(this.type.mobX), MathHelper.floor(this.type.mobY),
						MathHelper.floor(this.type.mobZ));
				BlockPos at = Template.transformedBlockPos(ps, rel).add(this.position);

				if (chunkBox.isVecInside(at)) {
					EntityLiving mob = BastionMobs.create(worldIn, this.type.mob, this.type.mobHand);

					if (mob != null) {
						mob.setLocationAndAngles((double) at.getX() + 0.5D, (double) at.getY(), (double) at.getZ() + 0.5D,
								randomIn.nextFloat() * 360.0F, 0.0F);
						mob.enablePersistence();
						worldIn.spawnEntityInWorld(mob);
					}
				}
			}

			return true;
		}
	}

	/** 1.20's RuleProcessor: each rule may swap a block, with a random number fixed by the position. */
	static Template.BlockInfo applyRules(List<Rule> rules, BlockPos pos, Template.BlockInfo info) {
		EaglercraftRandom r = new EaglercraftRandom(MathHelper.getPositionRandom(pos));
		Block b = info.blockState.getBlock();

		for (Rule rule : rules) {
			if ((rule.in == null || rule.in == b) && r.nextFloat() < rule.chance) {
				return new Template.BlockInfo(info.pos, rule.out, null);
			}
		}

		return info;
	}

	/** Test harness: the pieces of the bastion that would start in this chunk. */
	public static List<StructureComponent> testAssemble(long seed, int chunkX, int chunkZ) {
		List<StructureComponent> out = new ArrayList<StructureComponent>();

		if (load()) {
			assemble(out, new EaglercraftRandom(seed ^ ((long) chunkX * 341873128712L + (long) chunkZ * 132897987541L)),
					chunkX, chunkZ);
		}

		return out;
	}

	/** Test harness: every bastion piece's template name, and which mob it holds ("" for none). */
	public static Map<String, String> testPieces() {
		load();
		Map<String, String> m = new HashMap<String, String>();

		for (PieceType t : PIECES.values()) {
			m.put(t.name, t.mob);
		}

		return m;
	}

	public static void registerPieces() {
		MapGenStructureIO.registerStructureComponent(MapGenBastion.Piece.class, MapGenBastion.Piece::new, "AeroBastion");
	}
}
