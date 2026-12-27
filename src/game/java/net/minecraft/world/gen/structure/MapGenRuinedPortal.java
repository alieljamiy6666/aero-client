package net.minecraft.world.gen.structure;

import java.util.Map;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.BlockVine;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.structure.template.ITemplateProcessor;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;

/**
 * Aero Client (Minecraft 1.20): ruined portals. 1.20's ruined_portals
 * structure set (spacing 40, separation 15, salt 34222645) with its seven
 * kinds by biome: standard (half underground, half on the surface), desert
 * (partly buried), jungle (mossy, overgrown with vines and leaves), swamp
 * and ocean (on the floor), mountain (inside the mountain or on it) and the
 * Nether's (blackstone, at any height). One of 10 portals (or, 1 in 20, one
 * of 3 giant ones), turned and mirrored at random, with 1.20's processors:
 * gold blocks taken away, lava turned to magma or netherrack, the stone
 * aged (cracked and mossy) and some obsidian crying; then netherrack spread
 * around it and dripping down, and vines and leaves for the jungle's. The
 * templates are 1.20's (tools/convert_ruins.py), with their chest's loot.
 */
public class MapGenRuinedPortal extends MapGenStructure {
	public static final int SPACING = 40, SEPARATION = 15, SALT = 34222645;
	public static final int STANDARD = 0, DESERT = 1, JUNGLE = 2, SWAMP = 3, MOUNTAIN = 4, OCEAN = 5, NETHER = 6;
	public static final String[] KINDS = { "standard", "desert", "jungle", "swamp", "mountain", "ocean", "nether" };
	static final int UNDERGROUND = 0, ON_LAND_SURFACE = 1, PARTLY_BURIED = 2, IN_MOUNTAIN = 3, ON_OCEAN_FLOOR = 4,
			IN_NETHER = 5;
	/** Each kind's setups: weight, placement, air pocket chance, can be cold, mossiness, overgrown, vines, blackstone. */
	static final float[][][] SETUPS = {
			{ { 0.5F, UNDERGROUND, 1.0F, 1, 0.2F, 0, 0, 0 }, { 0.5F, ON_LAND_SURFACE, 0.5F, 1, 0.2F, 0, 0, 0 } },
			{ { 1.0F, PARTLY_BURIED, 0.0F, 0, 0.0F, 0, 0, 0 } },
			{ { 1.0F, ON_LAND_SURFACE, 0.5F, 0, 0.8F, 1, 1, 0 } },
			{ { 1.0F, ON_OCEAN_FLOOR, 0.0F, 0, 0.5F, 0, 1, 0 } },
			{ { 0.5F, IN_MOUNTAIN, 1.0F, 1, 0.2F, 0, 0, 0 }, { 0.5F, ON_LAND_SURFACE, 0.5F, 1, 0.2F, 0, 0, 0 } },
			{ { 1.0F, ON_OCEAN_FLOOR, 0.0F, 1, 0.8F, 0, 0, 0 } },
			{ { 1.0F, IN_NETHER, 0.5F, 0, 0.0F, 0, 0, 1 } } };

	private final boolean scramble, nether;
	@Nullable
	private final Terrain terrain;

	/** The bare terrain of a chunk, before its surface, caves and structures (1.20's noise columns). */
	public interface Terrain {
		ChunkPrimer noiseChunk(int chunkX, int chunkZ);
	}

	private final Map<Long, ChunkPrimer> noise = new java.util.LinkedHashMap<Long, ChunkPrimer>(8, 0.75F, true) {
		protected boolean removeEldestEntry(Map.Entry<Long, ChunkPrimer> eldest) {
			return this.size() > 6;
		}
	};

	public MapGenRuinedPortal(boolean scramble, boolean nether, @Nullable Terrain terrain) {
		super(scramble);
		this.scramble = scramble;
		this.nether = nether;
		this.terrain = terrain;
	}

	@Nullable
	ChunkPrimer noiseChunk(int chunkX, int chunkZ) {
		if (this.terrain == null) {
			return null;
		}

		Long key = Long.valueOf(ChunkPos.asLong(chunkX, chunkZ));
		ChunkPrimer p = this.noise.get(key);

		if (p == null) {
			p = this.terrain.noiseChunk(chunkX, chunkZ);
			this.noise.put(key, p);
		}

		return p;
	}

	/** 1.20's Structure.GenerationContext random: setLargeFeatureSeed(seed, chunkX, chunkZ). */
	static EaglercraftRandom startRandom(long seed, int chunkX, int chunkZ, boolean scramble) {
		EaglercraftRandom r = new EaglercraftRandom(0L, scramble);
		MapGenBase.func_191068_a(seed, r, chunkX, chunkZ);
		return r;
	}

	/** 1.20's Mth.getSeed(pos) (1.12's position random, shifted as 1.13 and later do). */
	static long seed20(BlockPos pos) {
		return MathHelper.getPositionRandom(pos) >> 16;
	}

	/** 1.20's BoundingBox.getCenter. */
	static int centerX(StructureBoundingBox b) {
		return b.minX + (b.maxX - b.minX + 1) / 2;
	}

	static int centerZ(StructureBoundingBox b) {
		return b.minZ + (b.maxZ - b.minZ + 1) / 2;
	}

	public String getStructureName() {
		return this.nether ? "Ruined_Portal_Nether" : "Ruined_Portal";
	}

	/**
	 * 1.20's has_structure/ruined_portal_* tags in 1.12's biomes (the 1.18
	 * conversions: hills into their biomes, extreme hills into windswept
	 * ones), -1 for none.
	 */
	public static int kindForBiome(Biome b) {
		if (b == null) {
			return -1;
		}

		int id = Biome.getIdForBiome(b);

		if (AeroOceanStructures.isOcean(b)) {
			return OCEAN;
		}

		switch (id) {
		case 2: case 17: case 130:
			return DESERT;
		case 21: case 22: case 23: case 149: case 151: case 168: case 169:
			return JUNGLE;
		case 6: case 134: case 51:
			return SWAMP;
		case 3: case 20: case 34: case 131: case 162: case 25: case 36: case 163: case 164:
		case 37: case 38: case 39: case 165: case 166: case 167:
			return MOUNTAIN;
		case 8: case 170: case 171: case 172: case 173:
			return NETHER;
		case 1: case 129: case 4: case 18: case 27: case 28: case 29: case 132: case 155: case 156: case 157:
		case 5: case 19: case 30: case 31: case 32: case 33: case 133: case 158: case 160: case 161:
		case 7: case 11: case 16: case 26: case 12: case 13: case 140: case 14: case 15: case 35:
			return STANDARD;
		default:
			return -1;
		}
	}

	/** The kind of portal that starts in this chunk, -1 for none. */
	static int kindAt(World world, int chunkX, int chunkZ, boolean scramble, boolean nether) {
		ChunkPos p = AeroOceanStructures.potentialChunk(world.getSeed(), chunkX, chunkZ, SPACING, SEPARATION, SALT, scramble);

		if (p.chunkXPos != chunkX || p.chunkZPos != chunkZ) {
			return -1;
		}

		int k = kindForBiome(world.getBiomeProvider().getBiome(new BlockPos(chunkX << 4, 64, chunkZ << 4)));
		return (k == NETHER) == nether ? k : -1;
	}

	protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
		return kindAt(this.worldObj, chunkX, chunkZ, this.scramble, this.nether) >= 0;
	}

	/** Aero Client (batch 17): the kind /place structure asks for (1.20 places it whatever the biome), -1 for none. */
	public static int aeroForcedKind = -1;

	protected StructureStart getStructureStart(int chunkX, int chunkZ) {
		return new Start(this.worldObj, this, startRandom(this.worldObj.getSeed(), chunkX, chunkZ, this.scramble), chunkX,
				chunkZ, aeroForcedKind >= 0 ? aeroForcedKind : kindAt(this.worldObj, chunkX, chunkZ, this.scramble, this.nether));
	}

	public BlockPos getClosestStrongholdPos(World worldIn, BlockPos pos, boolean findUnexplored) {
		this.worldObj = worldIn;
		ChunkPos c = AeroOceanStructures.nearest(pos.getX() >> 4, pos.getZ() >> 4, SPACING, 160,
				(x, z) -> kindAt(worldIn, x, z, this.scramble, this.nether) >= 0, worldIn.getSeed(), SEPARATION, SALT,
				this.scramble);
		return c == null ? null : new BlockPos(c.chunkXPos << 4, 64, c.chunkZPos << 4);
	}

	/** 1.20's noise columns: the chunks' bare terrain. */
	static class NoiseColumns implements Piece.Columns {
		final MapGenRuinedPortal gen;

		NoiseColumns(MapGenRuinedPortal gen) {
			this.gen = gen;
		}

		IBlockState at(int x, int y, int z) {
			ChunkPrimer p = y < 0 || y > 255 ? null : this.gen.noiseChunk(x >> 4, z >> 4);
			return p == null ? Blocks.AIR.getDefaultState() : p.getBlockState(x & 15, y, z & 15);
		}

		public int top(int x, int z, boolean oceanFloor) {
			for (int y = 255; y > 0; --y) {
				if (this.opaque(x, y, z, oceanFloor)) {
					return y;
				}
			}

			return 0;
		}

		public boolean opaque(int x, int y, int z, boolean oceanFloor) {
			IBlockState s = this.at(x, y, z);
			return s.getMaterial() != Material.AIR && (!oceanFloor || s.getMaterial().blocksMovement());
		}
	}

	public static class Start extends StructureStart {
		public Start() {
		}

		/**
		 * 1.20's RuinedPortalStructure.findGenerationPoint, with its random
		 * numbers in its order (so a seed gives the same portal, turned the
		 * same way, as 1.20 does); its height from the chunk's bare terrain,
		 * as 1.20's from its noise columns (or, with no generator, found in
		 * the world when it is built).
		 */
		public Start(World world, @Nullable MapGenRuinedPortal gen, EaglercraftRandom rand, int chunkX, int chunkZ, int kind) {
			super(chunkX, chunkZ);

			if (kind < 0) {
				return;
			}

			// 1.20's RuinedPortalStructure.findGenerationPoint
			float[][] setups = SETUPS[kind];
			float[] setup = setups[setups.length - 1];

			if (setups.length > 1) {
				float total = 0.0F;

				for (float[] s : setups) {
					total += s[0];
				}

				float f = rand.nextFloat();

				for (float[] s : setups) {
					f -= s[0] / total;

					if (f < 0.0F) {
						setup = s;
						break;
					}
				}
			}

			// (1.20's sample: no random number for a chance of 0 or 1)
			boolean airPocket = setup[2] == 0.0F ? false : setup[2] == 1.0F ? true : rand.nextFloat() < setup[2];
			String name = rand.nextFloat() < 0.05F ? "giant_portal_" + (1 + rand.nextInt(3)) : "portal_" + (1 + rand.nextInt(10));
			Template t = AeroOceanStructures.template(world, "aero_ruined_portal", name);

			if (t == null) {
				return;
			}

			Rotation rot = Rotation.values()[rand.nextInt(4)];
			Mirror mirror = rand.nextFloat() < 0.5F ? Mirror.NONE : Mirror.FRONT_BACK;
			Piece p = new Piece(name, t.getSize(), new BlockPos(chunkX << 4, 0, chunkZ << 4), rot, mirror, kind, setup,
					airPocket, (long) chunkX * 341873128712L + (long) chunkZ * 132897987541L ^ world.getSeed());

			if (gen != null && gen.terrain != null) {
				p.settle(world, new NoiseColumns(gen), rand);
			}

			this.components.add(p);
			this.updateBoundingBox();
		}
	}

	public static class Piece extends StructureComponent {
		String name;
		BlockPos size, corner;
		Rotation rotation;
		Mirror mirror;
		int kind, placement;
		boolean airPocket, canBeCold, overgrown, vines, blackstone, cold, placed;
		float mossiness;
		long seed;
		/** Its height (the template's bottom), or UNSETTLED until it is found. */
		int y = UNSETTLED;
		static final int UNSETTLED = Integer.MIN_VALUE;

		public Piece() {
		}

		Piece(String name, BlockPos size, BlockPos corner, Rotation rot, Mirror mirror, int kind, float[] setup,
				boolean airPocket, long seed) {
			super(0);
			this.name = name;
			this.size = size;
			this.corner = corner;
			this.rotation = rot;
			this.mirror = mirror;
			this.kind = kind;
			this.placement = (int) setup[1];
			this.airPocket = airPocket;
			this.canBeCold = setup[3] > 0.5F;
			this.mossiness = setup[4];
			this.overgrown = setup[5] > 0.5F;
			this.vines = setup[6] > 0.5F;
			this.blackstone = setup[7] > 0.5F;
			this.seed = seed;
			StructureBoundingBox b = this.box(0);
			// (its height is found when it is built: until then it may be at any height)
			this.boundingBox = new StructureBoundingBox(b.minX, 1, b.minZ, b.maxX, 255, b.maxZ);
		}

		PlacementSettings settings() {
			return new PlacementSettings().setRotation(this.rotation).setMirror(this.mirror).setIgnoreEntities(true);
		}

		/** Where the template's corner goes for 1.12 (it turns about (0,0,0)): 1.20's pivot is the middle. */
		BlockPos origin(int y) {
			BlockPos pivot = new BlockPos(this.size.getX() / 2, 0, this.size.getZ() / 2);
			return new BlockPos(this.corner.getX(), y, this.corner.getZ()).add(AeroOceanStructures.transform(BlockPos.ORIGIN,
					this.rotation, pivot));
		}

		StructureBoundingBox box(int y) {
			PlacementSettings ps = this.settings();
			BlockPos o = this.origin(y);
			BlockPos a = Template.transformedBlockPos(ps, BlockPos.ORIGIN).add(o);
			BlockPos b = Template.transformedBlockPos(ps,
					new BlockPos(this.size.getX() - 1, this.size.getY() - 1, this.size.getZ() - 1)).add(o);
			return new StructureBoundingBox(a, b);
		}

		public String getTemplateName() {
			return "aero_ruined_portal/" + this.name;
		}

		public String kindName() {
			return KINDS[this.kind];
		}

		public Rotation rotation() {
			return this.rotation;
		}

		public Mirror mirror() {
			return this.mirror;
		}

		/** Its height (the template's bottom), or Integer.MIN_VALUE if not found yet. */
		public int height() {
			return this.y;
		}

		public boolean isCold() {
			return this.cold;
		}

		public boolean hasAirPocket() {
			return this.airPocket;
		}

		protected void writeStructureToNBT(NBTTagCompound tag) {
			tag.setString("Template", this.name);
			tag.setInteger("SX", this.size.getX());
			tag.setInteger("SY", this.size.getY());
			tag.setInteger("SZ", this.size.getZ());
			tag.setInteger("CX", this.corner.getX());
			tag.setInteger("CZ", this.corner.getZ());
			tag.setString("Rot", this.rotation.name());
			tag.setString("Mirror", this.mirror.name());
			tag.setInteger("Kind", this.kind);
			tag.setInteger("Placement", this.placement);
			tag.setBoolean("AirPocket", this.airPocket);
			tag.setBoolean("CanBeCold", this.canBeCold);
			tag.setBoolean("Overgrown", this.overgrown);
			tag.setBoolean("Vines", this.vines);
			tag.setBoolean("Blackstone", this.blackstone);
			tag.setBoolean("Cold", this.cold);
			tag.setBoolean("Placed", this.placed);
			tag.setFloat("Mossiness", this.mossiness);
			tag.setLong("Seed", this.seed);

			if (this.y != UNSETTLED) {
				tag.setInteger("Y", this.y);
			}
		}

		protected void readStructureFromNBT(NBTTagCompound tag, TemplateManager manager) {
			this.name = tag.getString("Template");
			this.size = new BlockPos(tag.getInteger("SX"), tag.getInteger("SY"), tag.getInteger("SZ"));
			this.corner = new BlockPos(tag.getInteger("CX"), 0, tag.getInteger("CZ"));
			this.rotation = Rotation.valueOf(tag.getString("Rot"));
			this.mirror = Mirror.valueOf(tag.getString("Mirror"));
			this.kind = tag.getInteger("Kind");
			this.placement = tag.getInteger("Placement");
			this.airPocket = tag.getBoolean("AirPocket");
			this.canBeCold = tag.getBoolean("CanBeCold");
			this.overgrown = tag.getBoolean("Overgrown");
			this.vines = tag.getBoolean("Vines");
			this.blackstone = tag.getBoolean("Blackstone");
			this.cold = tag.getBoolean("Cold");
			this.placed = tag.getBoolean("Placed");
			this.mossiness = tag.getFloat("Mossiness");
			this.seed = tag.getLong("Seed");
			this.y = tag.hasKey("Y") ? tag.getInteger("Y") : UNSETTLED;
		}

		// ------------------------------------------------------------ heights

		private static boolean notTerrain(IBlockState s) {
			Material m = s.getMaterial();
			return m == Material.AIR || m == Material.LEAVES || m == Material.PLANTS || m == Material.VINE
					|| m == Material.SNOW || s.getBlock() instanceof BlockLog || m == Material.CACTUS || m == Material.GOURD;
		}

		/** The top terrain block (1.20's WORLD_SURFACE_WG, or OCEAN_FLOOR_WG under water) - its y. */
		static int surface(World w, int x, int z, boolean oceanFloor) {
			int y = Math.min(255, w.getHeight(x, z));

			for (; y > 0; --y) {
				IBlockState s = w.getBlockState(new BlockPos(x, y, z));

				if (notTerrain(s) || oceanFloor && s.getMaterial().isLiquid()) {
					continue;
				}

				return y;
			}

			return 0;
		}

		private static boolean opaque(IBlockState s, boolean oceanFloor) {
			return !notTerrain(s) && (!oceanFloor || s.getMaterial().blocksMovement());
		}

		/** Where its height is looked for: 1.20's noise columns, or (with no generator) the world. */
		interface Columns {
			/** The y of the top block of WORLD_SURFACE_WG (anything but air) or OCEAN_FLOOR_WG (what blocks movement). */
			int top(int x, int z, boolean oceanFloor);

			boolean opaque(int x, int y, int z, boolean oceanFloor);
		}

		static class WorldColumns implements Columns {
			final World world;

			WorldColumns(World world) {
				this.world = world;
			}

			public int top(int x, int z, boolean oceanFloor) {
				return surface(this.world, x, z, oceanFloor);
			}

			public boolean opaque(int x, int y, int z, boolean oceanFloor) {
				return Piece.opaque(this.world.getBlockState(new BlockPos(x, y, z)), oceanFloor);
			}
		}

		private static int between(EaglercraftRandom r, int min, int max) {
			return min + r.nextInt(max - min + 1);
		}

		/** 1.20's findSuitableY: down from the setup's height to where 3 of the 4 corners are in the ground. */
		int findY(Columns col, EaglercraftRandom r, int surfaceY, StructureBoundingBox bb) {
			int min = 15;
			int y;

			if (this.placement == IN_NETHER) {
				y = this.airPocket ? between(r, 32, 100) : r.nextFloat() < 0.5F ? between(r, 27, 29) : between(r, 29, 100);
			} else if (this.placement == IN_MOUNTAIN) {
				int top = surfaceY - (bb.maxY - bb.minY + 1);
				y = 70 < top ? between(r, 70, top) : top;
			} else if (this.placement == UNDERGROUND) {
				int top = surfaceY - (bb.maxY - bb.minY + 1);
				y = min < top ? between(r, min, top) : top;
			} else if (this.placement == PARTLY_BURIED) {
				y = surfaceY - (bb.maxY - bb.minY + 1) + between(r, 2, 8);
			} else {
				y = surfaceY;
			}

			boolean floor = this.placement == ON_OCEAN_FLOOR;
			int[][] corners = { { bb.minX, bb.minZ }, { bb.maxX, bb.minZ }, { bb.minX, bb.maxZ }, { bb.maxX, bb.maxZ } };
			int l;

			for (l = y; l > min; --l) {
				int n = 0;

				for (int[] c : corners) {
					if (col.opaque(c[0], l, c[1], floor) && ++n == 3) {
						return l;
					}
				}
			}

			return l;
		}

		/**
		 * Its height, as 1.20 finds it (the top of the terrain at its middle,
		 * then findSuitableY with the start's random numbers), and whether
		 * it's cold (1.20: its biome at the chunk's corner, at that height).
		 */
		void settle(World world, Columns col, EaglercraftRandom r) {
			StructureBoundingBox flat = this.box(0);
			int top = col.top(centerX(flat), centerZ(flat), this.placement == ON_OCEAN_FLOOR);
			this.y = this.findY(col, r, top, flat);
			this.boundingBox = this.box(this.y);
			BlockPos at = new BlockPos(this.corner.getX(), this.y, this.corner.getZ());
			this.cold = this.canBeCold && world.getBiomeProvider().getBiome(at).getFloatTemperature(at) < 0.15F;
		}

		// ------------------------------------------------------------ building

		public boolean addComponentParts(World world, EaglercraftRandom rand, StructureBoundingBox chunkBox) {
			if (this.placed) {
				return true;
			}

			StructureBoundingBox flat = this.box(0);
			int cx = centerX(flat), cz = centerZ(flat);

			// (1.20: built all at once, from the chunk holding its middle)
			if (cx < chunkBox.minX || cx > chunkBox.maxX || cz < chunkBox.minZ || cz > chunkBox.maxZ) {
				return true;
			}

			Template t = AeroOceanStructures.template(world, "aero_ruined_portal", this.name);

			if (t == null) {
				return true;
			}

			this.placed = true;

			if (this.y == UNSETTLED) {
				// (made with no generator to hand, or before its height was found when it started: found here)
				this.settle(world, new WorldColumns(world), new EaglercraftRandom(this.seed));
			}

			int y = this.y;
			t.addBlocksToWorld(world, this.origin(y), new Processor(this), this.settings(), 2);
			this.spreadNetherrack(rand, world);
			this.dripsBelowPortal(rand, world);

			if (this.vines || this.overgrown) {
				StructureBoundingBox b = this.boundingBox;

				for (int x = b.minX; x <= b.maxX; ++x) {
					for (int yy = b.minY; yy <= b.maxY; ++yy) {
						for (int z = b.minZ; z <= b.maxZ; ++z) {
							BlockPos p = new BlockPos(x, yy, z);

							if (this.vines) {
								this.maybeAddVines(rand, world, p);
							}

							if (this.overgrown) {
								this.maybeAddLeavesAbove(rand, world, p);
							}
						}
					}
				}
			}

			return true;
		}

		private void spreadNetherrack(EaglercraftRandom random, World w) {
			boolean onSurface = this.placement == ON_LAND_SURFACE || this.placement == ON_OCEAN_FLOOR;
			StructureBoundingBox b = this.boundingBox;
			int cx = centerX(b), cz = centerZ(b);
			float[] probs = { 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.9F, 0.9F, 0.8F, 0.7F, 0.6F, 0.4F, 0.2F };
			int n = probs.length;
			int k = (this.size.getX() + this.size.getZ()) / 2;
			int l = random.nextInt(Math.max(1, 8 - k / 2));

			for (int x = cx - n; x <= cx + n; ++x) {
				for (int z = cz - n; z <= cz + n; ++z) {
					int d = Math.max(0, Math.abs(x - cx) + Math.abs(z - cz) + l);

					if (d < n && random.nextDouble() < probs[d]) {
						int y = surface(w, x, z, this.placement == ON_OCEAN_FLOOR);
						int y2 = onSurface ? y : Math.min(b.minY, y);
						BlockPos p = new BlockPos(x, y2, z);

						if (Math.abs(y2 - b.minY) <= 3 && this.canReplace(w, p)) {
							this.netherrackOrMagma(random, w, p);

							if (this.overgrown) {
								this.maybeAddLeavesAbove(random, w, p);
							}

							this.dripColumn(random, w, p.down());
						}
					}
				}
			}
		}

		private boolean canReplace(World w, BlockPos p) {
			IBlockState s = w.getBlockState(p);
			Block b = s.getBlock();
			return s.getMaterial() != Material.AIR && b != Blocks.OBSIDIAN && !Processor.protectedBlock(b)
					&& (this.placement == IN_NETHER || s.getMaterial() != Material.LAVA);
		}

		private void netherrackOrMagma(EaglercraftRandom random, World w, BlockPos p) {
			w.setBlockState(p, !this.cold && random.nextFloat() < 0.07F ? Blocks.MAGMA.getDefaultState()
					: Blocks.NETHERRACK.getDefaultState(), 2);
		}

		private void dripColumn(EaglercraftRandom random, World w, BlockPos p) {
			this.netherrackOrMagma(random, w, p);

			for (int i = 8; i > 0 && random.nextFloat() < 0.5F; --i) {
				p = p.down();
				this.netherrackOrMagma(random, w, p);
			}
		}

		private void dripsBelowPortal(EaglercraftRandom random, World w) {
			StructureBoundingBox b = this.boundingBox;

			for (int x = b.minX + 1; x < b.maxX; ++x) {
				for (int z = b.minZ + 1; z < b.maxZ; ++z) {
					BlockPos p = new BlockPos(x, b.minY, z);

					if (w.getBlockState(p).getBlock() == Blocks.NETHERRACK) {
						this.dripColumn(random, w, p.down());
					}
				}
			}
		}

		private void maybeAddVines(EaglercraftRandom random, World w, BlockPos p) {
			IBlockState s = w.getBlockState(p);

			if (s.getMaterial() != Material.AIR && s.getBlock() != Blocks.VINE) {
				EnumFacing d = EnumFacing.HORIZONTALS[random.nextInt(4)];
				BlockPos q = p.offset(d);

				if (w.getBlockState(q).getMaterial() == Material.AIR && s.func_193401_d(w, p, d) == BlockFaceShape.SOLID) {
					w.setBlockState(q, Blocks.VINE.getDefaultState().withProperty(BlockVine.getPropertyFor(d.getOpposite()),
							Boolean.valueOf(true)), 2);
				}
			}
		}

		private void maybeAddLeavesAbove(EaglercraftRandom random, World w, BlockPos p) {
			if (random.nextFloat() < 0.5F && w.getBlockState(p).getBlock() == Blocks.NETHERRACK
					&& w.getBlockState(p.up()).getMaterial() == Material.AIR) {
				w.setBlockState(p.up(), Blocks.LEAVES.getDefaultState()
						.withProperty(net.minecraft.block.BlockOldLeaf.VARIANT, BlockPlanks.EnumType.JUNGLE)
						.withProperty(BlockLeaves.DECAYABLE, Boolean.valueOf(false)), 2);
			}
		}
	}

	/**
	 * 1.20's processors for a ruined portal, in order: air left out (unless it
	 * has an air pocket), the rules (gold blocks 30% gone, lava to magma or
	 * netherrack, netherrack 7% magma), the block age (cracked and mossy
	 * stone, crying obsidian), blocks features can't replace kept, lava kept
	 * around what isn't a full block, and blackstone for the Nether's.
	 */
	static class Processor implements ITemplateProcessor {
		private final Piece piece;

		Processor(Piece piece) {
			this.piece = piece;
		}

		static boolean protectedBlock(Block b) {
			return b == Blocks.BEDROCK || b == Blocks.MOB_SPAWNER || b == Blocks.CHEST || b == Blocks.END_PORTAL_FRAME
					|| b == Block.getBlockFromName("reinforced_deepslate");
		}

		@Nullable
		public Template.BlockInfo processBlock(World w, BlockPos pos, Template.BlockInfo info) {
			IBlockState s = info.blockState;
			Block b = s.getBlock();

			if (b == Blocks.STRUCTURE_BLOCK || !this.piece.airPocket && s.getMaterial() == Material.AIR) {
				return null;
			}

			// the rules (one random per block, as 1.20's RuleProcessor)
			EaglercraftRandom r = new EaglercraftRandom(seed20(pos));

			if (b == Blocks.GOLD_BLOCK && r.nextFloat() < 0.3F) {
				s = Blocks.AIR.getDefaultState();
			} else if (b == Blocks.LAVA || b == Blocks.FLOWING_LAVA) {
				if (this.piece.placement == ON_OCEAN_FLOOR) {
					s = Blocks.MAGMA.getDefaultState();
				} else if (this.piece.cold) {
					s = Blocks.NETHERRACK.getDefaultState();
				} else if (r.nextFloat() < 0.2F) {
					s = Blocks.MAGMA.getDefaultState();
				}
			} else if (b == Blocks.NETHERRACK && !this.piece.cold && r.nextFloat() < 0.07F) {
				s = Blocks.MAGMA.getDefaultState();
			}

			// the block age
			s = this.age(new EaglercraftRandom(seed20(pos)), s);

			// blocks features can't replace stay
			IBlockState there = w.getBlockState(pos);

			if (protectedBlock(there.getBlock())) {
				return null;
			}

			// lava stays around what isn't a full block
			if (there.getMaterial() == Material.LAVA && !s.isFullCube()) {
				s = Blocks.LAVA.getDefaultState();
			}

			if (this.piece.blackstone) {
				s = blackstone(s);
			}

			return s == info.blockState ? info : new Template.BlockInfo(info.pos, s, info.tileentityData);
		}

		private static boolean isStoneBricks(IBlockState s) {
			return s.getBlock() == Blocks.STONEBRICK && s.getValue(BlockStoneBrick.VARIANT) == BlockStoneBrick.EnumType.DEFAULT;
		}

		private static IBlockState stairs(String name, EaglercraftRandom r) {
			Block b = Block.getBlockFromName(name);
			return b == null ? Blocks.STONE_BRICK_STAIRS.getDefaultState() : b.getDefaultState()
					.withProperty(BlockStairs.FACING, EnumFacing.HORIZONTALS[r.nextInt(4)])
					.withProperty(BlockStairs.HALF, r.nextBoolean() ? BlockStairs.EnumHalf.TOP : BlockStairs.EnumHalf.BOTTOM);
		}

		private static IBlockState named(String name, IBlockState fallback) {
			Block b = Block.getBlockFromName(name);
			return b == null ? fallback : b.getDefaultState();
		}

		private IBlockState pick(EaglercraftRandom r, IBlockState[] nonMossy, IBlockState[] mossy) {
			IBlockState[] a = r.nextFloat() < this.piece.mossiness ? mossy : nonMossy;
			return a[r.nextInt(a.length)];
		}

		/** 1.20's BlockAgeProcessor. */
		private IBlockState age(EaglercraftRandom r, IBlockState s) {
			Block b = s.getBlock();
			boolean fullStone = isStoneBricks(s) || b == Blocks.STONE && s.getValue(net.minecraft.block.BlockStone.VARIANT) == net.minecraft.block.BlockStone.EnumType.STONE
					|| b == Blocks.STONEBRICK && s.getValue(BlockStoneBrick.VARIANT) == BlockStoneBrick.EnumType.CHISELED;

			if (fullStone) {
				if (r.nextFloat() >= 0.5F) {
					return s;
				}

				IBlockState[] non = { Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CRACKED),
						stairs("stone_brick_stairs", r) };
				IBlockState[] mossy = { Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY),
						stairs("mossy_stone_brick_stairs", r) };
				return this.pick(r, non, mossy);
			}

			if (b instanceof BlockStairs) {
				if (r.nextFloat() >= 0.5F) {
					return s;
				}

				IBlockState mossyStairs = named("mossy_stone_brick_stairs", s);

				if (mossyStairs.getBlock() instanceof BlockStairs) {
					mossyStairs = mossyStairs.withProperty(BlockStairs.FACING, s.getValue(BlockStairs.FACING))
							.withProperty(BlockStairs.HALF, s.getValue(BlockStairs.HALF));
				}

				IBlockState[] non = { named("aero_stone_slab", s),
						Blocks.STONE_SLAB.getDefaultState().withProperty(net.minecraft.block.BlockStoneSlab.VARIANT,
								net.minecraft.block.BlockStoneSlab.EnumType.SMOOTHBRICK) };
				IBlockState[] mossy = { mossyStairs, named("mossy_stone_brick_slab", s) };
				return this.pick(r, non, mossy);
			}

			if (b instanceof BlockSlab && !((BlockSlab) b).isDouble()) {
				return r.nextFloat() < this.piece.mossiness ? named("mossy_stone_brick_slab", s) : s;
			}

			if (b instanceof BlockWall || b instanceof net.minecraft.block.BlockAeroWall) {
				return r.nextFloat() < this.piece.mossiness ? named("mossy_stone_brick_wall", s) : s;
			}

			if (b == Blocks.OBSIDIAN) {
				return r.nextFloat() < 0.15F ? named("crying_obsidian", s) : s;
			}

			return s;
		}

		/** 1.20's BlackstoneReplaceProcessor (keeping stairs', slabs' and walls' shape). */
		static IBlockState blackstone(IBlockState s) {
			Block b = s.getBlock();
			String to = null;

			if (b == Blocks.COBBLESTONE || b == Blocks.MOSSY_COBBLESTONE) {
				to = "blackstone";
			} else if (b == Blocks.STONE) {
				to = "polished_blackstone";
			} else if (b == Blocks.STONEBRICK) {
				BlockStoneBrick.EnumType v = s.getValue(BlockStoneBrick.VARIANT);
				to = v == BlockStoneBrick.EnumType.CHISELED ? "chiseled_polished_blackstone"
						: v == BlockStoneBrick.EnumType.CRACKED ? "cracked_polished_blackstone_bricks" : "polished_blackstone_bricks";
			} else if (b == Blocks.STONE_STAIRS || b == Block.getBlockFromName("mossy_cobblestone_stairs")) {
				to = "blackstone_stairs";
			} else if (b == Block.getBlockFromName("aero_stone_stairs")) {
				to = "polished_blackstone_stairs";
			} else if (b == Blocks.STONE_BRICK_STAIRS || b == Block.getBlockFromName("mossy_stone_brick_stairs")) {
				to = "polished_blackstone_brick_stairs";
			} else if (b == Blocks.STONE_SLAB) {
				net.minecraft.block.BlockStoneSlab.EnumType v = s.getValue(net.minecraft.block.BlockStoneSlab.VARIANT);
				to = v == net.minecraft.block.BlockStoneSlab.EnumType.COBBLESTONE ? "blackstone_slab"
						: v == net.minecraft.block.BlockStoneSlab.EnumType.STONE ? "polished_blackstone_slab"
								: v == net.minecraft.block.BlockStoneSlab.EnumType.SMOOTHBRICK ? "polished_blackstone_brick_slab" : null;
			} else if (b == Block.getBlockFromName("aero_stone_slab")) {
				to = "polished_blackstone_slab";
			} else if (b == Block.getBlockFromName("mossy_stone_brick_slab")) {
				to = "polished_blackstone_brick_slab";
			} else if (b == Block.getBlockFromName("mossy_cobblestone_slab")) {
				to = "blackstone_slab";
			} else if (b == Block.getBlockFromName("stone_brick_wall") || b == Block.getBlockFromName("mossy_stone_brick_wall")) {
				to = "polished_blackstone_brick_wall";
			} else if (b == Blocks.COBBLESTONE_WALL) {
				to = "blackstone_wall";
			} else if (b == Blocks.IRON_BARS) {
				to = "chain";
			}

			Block nb = to == null ? null : Block.getBlockFromName(to);

			if (nb == null) {
				return s;
			}

			IBlockState out = nb.getDefaultState();

			for (Map.Entry<IProperty<?>, Comparable<?>> e : s.getProperties().entrySet()) {
				out = copy(out, e.getKey().getName(), valueName(e.getKey(), e.getValue()));
			}

			return out;
		}

		@SuppressWarnings({ "unchecked", "rawtypes" })
		private static String valueName(IProperty p, Comparable v) {
			return p.getName(v);
		}

		@SuppressWarnings({ "unchecked", "rawtypes" })
		private static IBlockState copy(IBlockState to, String name, String value) {
			for (IProperty p : to.getPropertyNames()) {
				if (p.getName().equals(name)) {
					com.google.common.base.Optional v = p.parseValue(value);

					if (v.isPresent()) {
						return to.withProperty(p, (Comparable) v.get());
					}
				}
			}

			return to;
		}
	}

	/** Registers the start and piece for saving and loading. */
	public static void register() {
		MapGenStructureIO.registerStructure(Start.class, Start::new, "Ruined_Portal");
		MapGenStructureIO.registerStructureComponent(Piece.class, Piece::new, "AeroRuinedPortal");
	}

	/** The ruined portals of this world's generator (the Nether's or the overworld's), or null. */
	@Nullable
	static MapGenRuinedPortal of(World world) {
		if (world instanceof net.minecraft.world.WorldServer) {
			net.minecraft.world.gen.IChunkGenerator g = ((net.minecraft.world.WorldServer) world).getChunkProvider().aeroGenerator();

			if (g instanceof net.minecraft.world.gen.ChunkGeneratorOverworld) {
				return ((net.minecraft.world.gen.ChunkGeneratorOverworld) g).aeroRuinedPortals();
			}

			if (g instanceof net.minecraft.world.gen.ChunkGeneratorHell) {
				return ((net.minecraft.world.gen.ChunkGeneratorHell) g).aeroRuinedPortals();
			}
		}

		return null;
	}

	/**
	 * Tests: builds a portal of this kind (and template, or null for a random
	 * one) at this chunk, its random numbers from this seed, its height from
	 * the bare terrain as a new one's.
	 */
	public static Piece testBuild(World world, int chunkX, int chunkZ, int kind, @Nullable String template, long seed) {
		EaglercraftRandom rand = new EaglercraftRandom(seed);
		MapGenRuinedPortal gen = of(world);
		Start s = new Start(world, gen, rand, chunkX, chunkZ, kind);

		if (s.components.isEmpty()) {
			return null;
		}

		Piece p = (Piece) s.components.get(0);

		if (template != null) {
			Template t = AeroOceanStructures.template(world, "aero_ruined_portal", template);
			p = new Piece(template, t.getSize(), p.corner, p.rotation, p.mirror, kind, SETUPS[kind][SETUPS[kind].length - 1],
					p.airPocket, p.seed);

			if (gen != null) {
				p.settle(world, new NoiseColumns(gen), rand);
			}
		}

		StructureBoundingBox flat = p.box(0);
		int cx = centerX(flat), cz = centerZ(flat);
		p.addComponentParts(world, rand, new StructureBoundingBox(cx - 1, 1, cz - 1, cx + 1, 255, cz + 1));
		return p;
	}

	/** Tests: the portal that starts in this chunk (if one does), as the world's generator makes it, not built. */
	@Nullable
	public static Piece testStart(World world, int chunkX, int chunkZ) {
		MapGenRuinedPortal gen = of(world);

		if (gen == null) {
			return null;
		}

		int kind = kindAt(world, chunkX, chunkZ, gen.scramble, gen.nether);
		Start s = new Start(world, gen, startRandom(world.getSeed(), chunkX, chunkZ, gen.scramble), chunkX, chunkZ, kind);
		return s.components.isEmpty() ? null : (Piece) s.components.get(0);
	}
}
