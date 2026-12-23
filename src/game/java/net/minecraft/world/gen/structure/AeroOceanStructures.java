package net.minecraft.world.gen.structure;

import net.minecraft.block.AeroWaterlogging;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.monster.EntityDrowned;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeOcean;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.structure.template.ITemplateProcessor;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;

/**
 * Aero Client (Minecraft 1.20): shipwrecks, ocean ruins and buried treasure,
 * built from Mojang's 1.20.1 structure templates (converted by
 * tools/convert_ocean_structures.py) with 1.20's rules:
 * <ul>
 * <li>shipwrecks: one in each 24x24-chunk region (at least 4 chunks apart),
 * in any ocean (20 kinds of wreck) or on a beach (11 kinds, half buried), with
 * a supply chest, a map chest (a buried treasure map) and a treasure chest;</li>
 * <li>ocean ruins: one in each 20x20-chunk region (8 apart), of stone bricks
 * (mossy and cracked, in cold and temperate oceans) or sandstone (warm
 * oceans); 30% are big, and most big ones have 4-8 small ones around them;
 * their chests have treasure maps too, drowned guard them, and some of their
 * sand or gravel is suspicious;</li>
 * <li>buried treasure: 1 beach chunk in 100 has a chest buried in its sand
 * with a heart of the sea in it.</li>
 * </ul>
 * Heights come from the terrain the world generator makes (sampled with a
 * generator of its own, so a structure is placed the same way whichever of its
 * chunks is generated first).
 */
public final class AeroOceanStructures {
	private AeroOceanStructures() {
	}

	// ------------------------------------------------------------------ biomes

	/** 1.20's #is_ocean. */
	public static boolean isOcean(Biome b) {
		return b instanceof BiomeOcean;
	}

	/** 1.20's #is_beach: beach and snowy beach. */
	public static boolean isBeach(Biome b) {
		int id = Biome.getIdForBiome(b);
		return id == 16 || id == 26;
	}

	/** 1.20's warm ocean ruins: warm, lukewarm and deep lukewarm oceans (the rest have cold ones). */
	public static boolean warmRuins(Biome b) {
		return b instanceof BiomeOcean && (((BiomeOcean) b).aeroKind == BiomeOcean.Kind.WARM
				|| ((BiomeOcean) b).aeroKind == BiomeOcean.Kind.LUKEWARM
				|| ((BiomeOcean) b).aeroKind == BiomeOcean.Kind.DEEP_LUKEWARM);
	}

	// ------------------------------------------------------------------ placement

	/** 1.20's random_spread placement (linear): the chunk of a region that may have the structure. */
	public static ChunkPos potentialChunk(long seed, int chunkX, int chunkZ, int spacing, int separation, int salt,
			boolean scramble) {
		int cx = Math.floorDiv(chunkX, spacing), cz = Math.floorDiv(chunkZ, spacing);
		EaglercraftRandom r = new EaglercraftRandom((long) cx * 341873128712L + (long) cz * 132897987541L + seed + (long) salt,
				scramble);
		int spread = spacing - separation;
		return new ChunkPos(cx * spacing + r.nextInt(spread), cz * spacing + r.nextInt(spread));
	}

	/** Searches regions outward (up to {@code maxChunks} away) for the nearest chunk {@code test} accepts. */
	@Nullable
	static ChunkPos nearest(int cx, int cz, int spacing, int maxChunks, java.util.function.BiPredicate<Integer, Integer> test,
			long seed, int separation, int salt, boolean scramble) {
		int rx = Math.floorDiv(cx, spacing), rz = Math.floorDiv(cz, spacing);
		int maxR = maxChunks / spacing + 1;
		ChunkPos best = null;
		double bestD = Double.MAX_VALUE;

		for (int r = 0; r <= maxR; ++r) {
			for (int x = -r; x <= r; ++x) {
				for (int z = -r; z <= r; ++z) {
					if (Math.abs(x) != r && Math.abs(z) != r) {
						continue;
					}

					ChunkPos p = potentialChunk(seed, (rx + x) * spacing, (rz + z) * spacing, spacing, separation, salt,
							scramble);

					if (test.test(p.chunkXPos, p.chunkZPos)) {
						double d = (double) (p.chunkXPos - cx) * (p.chunkXPos - cx) + (double) (p.chunkZPos - cz) * (p.chunkZPos - cz);

						if (d < bestD) {
							bestD = d;
							best = p;
						}
					}
				}
			}

			if (best != null && r * spacing > Math.sqrt(bestD) + spacing) {
				break;
			}
		}

		return best;
	}

	// ------------------------------------------------------------------ terrain heights

	/** The raw terrain of the world generator, chunk by chunk, to know where the floor is. */
	static final class Terrain {
		final ChunkGeneratorOverworld gen;
		final Map<Long, int[]> cache = new java.util.HashMap<Long, int[]>();

		Terrain(World world) {
			this.gen = new ChunkGeneratorOverworld(world, world.getSeed(), false,
					world.getWorldInfo().getGeneratorOptions());
		}

		/** The y of the highest solid terrain block in this column (-1 if none). */
		int top(int x, int z) {
			int cx = x >> 4, cz = z >> 4;
			long key = ChunkPos.asLong(cx, cz);
			int[] h = this.cache.get(key);

			if (h == null) {
				ChunkPrimer p = new ChunkPrimer();
				this.gen.setBlocksInChunk(cx, cz, p);
				h = new int[256];

				for (int i = 0; i < 16; ++i) {
					for (int j = 0; j < 16; ++j) {
						int y = 255;

						while (y >= 0 && p.getBlockState(i, y, j).getMaterial() != Material.ROCK) {
							--y;
						}

						h[i << 4 | j] = y;
					}
				}

				if (this.cache.size() >= 256) {
					this.cache.clear(); // (kept small: a few chunks around the ones being made)
				}

				this.cache.put(key, h);
			}

			return h[(x & 15) << 4 | (z & 15)];
		}
	}

	/** (only the overworld has these structures, so one world's sampler is kept: no WeakHashMap in TeaVM) */
	private static World terrainWorld;
	private static Terrain terrain;

	static synchronized Terrain terrain(World world) {
		if (terrainWorld != world || terrain == null) {
			terrainWorld = world;
			terrain = new Terrain(world);
		}

		return terrain;
	}

	/** 1.20's OCEAN_FLOOR_WG height (above the top solid block). */
	static int oceanFloor(World world, int x, int z) {
		return terrain(world).top(x, z) + 1;
	}

	/** 1.20's WORLD_SURFACE_WG height (above the top block, water included). */
	static int worldSurface(World world, int x, int z) {
		return Math.max(terrain(world).top(x, z) + 1, world.getSeaLevel());
	}

	// ------------------------------------------------------------------ templates

	@Nullable
	static Template template(World world, String folder, String name) {
		if (!(world instanceof WorldServer)) {
			return null;
		}

		TemplateManager tm = ((WorldServer) world).getStructureTemplateManager();
		return tm.getTemplate(world.getMinecraftServer(), new ResourceLocation(folder + "/" + name));
	}

	/** 1.20's StructureTemplate.transform with a rotation pivot: where {@code p} of the template goes. */
	static BlockPos transform(BlockPos p, Rotation rot, BlockPos pivot) {
		int i = p.getX(), j = p.getY(), k = p.getZ(), l = pivot.getX(), i1 = pivot.getZ();

		switch (rot) {
		case COUNTERCLOCKWISE_90:
			return new BlockPos(l - i1 + k, j, l + i1 - i);
		case CLOCKWISE_90:
			return new BlockPos(l + i1 - k, j, i1 - l + i);
		case CLOCKWISE_180:
			return new BlockPos(l + l - i, j, i1 + i1 - k);
		default:
			return p;
		}
	}

	/**
	 * One placed template (a shipwreck or a ruin). {@code origin} is where the
	 * template's corner goes once rotated about (0,0,0) (1.12's rotation), so
	 * a 1.20 pivot is already in it.
	 */
	public static class Piece extends StructureComponent {
		public static final int SHIPWRECK = 0, WARM_RUIN = 1, COLD_RUIN = 2;
		String folder, name;
		BlockPos origin;
		Rotation rotation;
		float integrity;
		int kind;
		boolean large;

		public Piece() {
		}

		Piece(String folder, String name, BlockPos origin, Rotation rotation, BlockPos size, float integrity, int kind,
				boolean large) {
			super(0);
			this.folder = folder;
			this.name = name;
			this.origin = origin;
			this.rotation = rotation;
			this.integrity = integrity;
			this.kind = kind;
			this.large = large;
			this.boundingBox = box(origin, rotation, size);
		}

		static StructureBoundingBox box(BlockPos origin, Rotation rot, BlockPos size) {
			BlockPos a = transform(BlockPos.ORIGIN, rot, BlockPos.ORIGIN).add(origin);
			BlockPos b = transform(new BlockPos(size.getX() - 1, size.getY() - 1, size.getZ() - 1), rot, BlockPos.ORIGIN)
					.add(origin);
			return new StructureBoundingBox(a, b);
		}

		public String getTemplateName() {
			return this.folder + "/" + this.name;
		}

		protected void writeStructureToNBT(NBTTagCompound tag) {
			tag.setString("Folder", this.folder);
			tag.setString("Template", this.name);
			tag.setInteger("TPX", this.origin.getX());
			tag.setInteger("TPY", this.origin.getY());
			tag.setInteger("TPZ", this.origin.getZ());
			tag.setString("Rot", this.rotation.name());
			tag.setFloat("Integrity", this.integrity);
			tag.setInteger("Kind", this.kind);
			tag.setBoolean("Large", this.large);
		}

		protected void readStructureFromNBT(NBTTagCompound tag, TemplateManager manager) {
			this.folder = tag.getString("Folder");
			this.name = tag.getString("Template");
			this.origin = new BlockPos(tag.getInteger("TPX"), tag.getInteger("TPY"), tag.getInteger("TPZ"));
			this.rotation = Rotation.valueOf(tag.getString("Rot"));
			this.integrity = tag.getFloat("Integrity");
			this.kind = tag.getInteger("Kind");
			this.large = tag.getBoolean("Large");
		}

		public boolean addComponentParts(World world, EaglercraftRandom rand, StructureBoundingBox chunkBox) {
			Template t = template(world, this.folder, this.name);

			if (t == null) {
				return true;
			}

			final PlacementSettings ps = new PlacementSettings().setRotation(this.rotation).setBoundingBox(chunkBox)
					.setIgnoreEntities(true).setReplacedBlock(Blocks.AIR);
			final float integrity = this.integrity;
			final BlockPos origin = this.origin;
			// 1.20's archaeology (ocean ruins): up to 5 of the piece's sand (warm) or gravel (cold) blocks that
			// are left after the decay turn suspicious, picked the same way in every chunk
			final Set<BlockPos> suspicious = new HashSet<BlockPos>();

			if (this.kind != SHIPWRECK) {
				IBlockState from = this.kind == WARM_RUIN ? Blocks.SAND.getDefaultState() : Blocks.GRAVEL.getDefaultState();
				List<BlockPos> candidates = new ArrayList<BlockPos>();

				for (Template.BlockInfo info : t.aeroBlocks()) {
					if (info.blockState == from && kept(Template.transformedBlockPos(ps, info.pos).add(origin), integrity)) {
						candidates.add(info.pos);
					}
				}

				EaglercraftRandom r = new EaglercraftRandom(MathHelper.getPositionRandom(origin) ^ 0x6A4C5E0BL);

				for (int i = candidates.size() - 1; i > 0; --i) {
					Collections.swap(candidates, i, r.nextInt(i + 1));
				}

				for (int i = 0; i < candidates.size() && i < 5; ++i) {
					suspicious.add(candidates.get(i));
				}
			}

			final boolean warm = this.kind == WARM_RUIN;
			ITemplateProcessor proc = new ITemplateProcessor() {
				@Nullable
				public Template.BlockInfo processBlock(World w, BlockPos pos, Template.BlockInfo info) {
					if (!kept(pos, integrity)) {
						return null;
					}

					if (suspicious.contains(info.pos)) {
						NBTTagCompound nbt = new NBTTagCompound();
						nbt.setString("id", "minecraft:brushable_block");
						nbt.setString("LootTable", warm ? "minecraft:archaeology/ocean_ruin_warm"
								: "minecraft:archaeology/ocean_ruin_cold");
						return new Template.BlockInfo(info.pos,
								(warm ? AeroBlocks.SUSPICIOUS_SAND : AeroBlocks.SUSPICIOUS_GRAVEL).getDefaultState(), nbt);
					}

					// (1.20's keepLiquids: a block that can hold water, put where there is water -- or a
					// block holding water, like another piece's stairs -- keeps it)
					if (AeroWaterlogging.canHoldWater(info.blockState) && !AeroWaterlogging.isWaterlogged(info.blockState)
							&& AeroWaterlogging.isWaterSource(w, pos)) {
						IBlockState wet = AeroWaterlogging.withWaterlogged(info.blockState, true);

						if (wet != null && wet.getBlock() == info.blockState.getBlock()) {
							return new Template.BlockInfo(info.pos, wet, info.tileentityData);
						}
					}

					return info;
				}
			};
			t.addBlocksToWorld(world, origin, proc, ps, 2);

			for (Map.Entry<BlockPos, String> e : t.getDataBlocks(origin, ps).entrySet()) {
				if (chunkBox.isVecInside(e.getKey())) {
					this.handleDataMarker(e.getValue(), e.getKey(), world, rand, chunkBox);
				}
			}

			return true;
		}

		/** 1.20's BlockRotProcessor: whether the block at {@code pos} survives the decay (a random fixed by the position). */
		static boolean kept(BlockPos pos, float integrity) {
			return integrity >= 1.0F || new EaglercraftRandom(MathHelper.getPositionRandom(pos)).nextFloat() <= integrity;
		}

		void handleDataMarker(String marker, BlockPos pos, World world, EaglercraftRandom rand, StructureBoundingBox box) {
			if (this.kind == SHIPWRECK) {
				String table = "map_chest".equals(marker) ? "chests/shipwreck_map"
						: "treasure_chest".equals(marker) ? "chests/shipwreck_treasure"
								: "supply_chest".equals(marker) ? "chests/shipwreck_supply" : null;

				if (table != null) {
					TileEntity te = world.getTileEntity(pos.down());

					if (te instanceof TileEntityChest) {
						((TileEntityChest) te).setLootTable(new ResourceLocation(table), rand.nextLong());
					}
				}

				return;
			}

			if ("chest".equals(marker)) {
				world.setBlockState(pos, Blocks.CHEST.correctFacing(world, pos, Blocks.CHEST.getDefaultState()), 2);
				TileEntity te = world.getTileEntity(pos);

				if (te instanceof TileEntityChest) {
					((TileEntityChest) te).setLootTable(
							new ResourceLocation(this.large ? "chests/underwater_ruin_big" : "chests/underwater_ruin_small"),
							rand.nextLong());
				}
			} else if ("drowned".equals(marker)) {
				EntityDrowned drowned = new EntityDrowned(world);
				drowned.enablePersistence();
				drowned.setLocationAndAngles((double) pos.getX() + 0.5D, (double) pos.getY(), (double) pos.getZ() + 0.5D,
						0.0F, 0.0F);
				drowned.onInitialSpawn(world.getDifficultyForLocation(pos), null);
				world.spawnEntityInWorld(drowned);
				world.setBlockState(pos, pos.getY() > world.getSeaLevel() ? Blocks.AIR.getDefaultState()
						: Blocks.WATER.getDefaultState(), 2);
			}
		}
	}

	/** Registers the starts and pieces for saving and loading. */
	public static void register() {
		MapGenStructureIO.registerStructure(MapGenShipwreck.Start.class, MapGenShipwreck.Start::new, "Shipwreck");
		MapGenStructureIO.registerStructure(MapGenOceanRuin.Start.class, MapGenOceanRuin.Start::new, "Ocean_Ruin");
		MapGenStructureIO.registerStructure(MapGenBuriedTreasure.Start.class, MapGenBuriedTreasure.Start::new,
				"Buried_Treasure");
		MapGenStructureIO.registerStructureComponent(Piece.class, Piece::new, "AeroOceanPiece");
		MapGenStructureIO.registerStructureComponent(MapGenBuriedTreasure.Piece.class, MapGenBuriedTreasure.Piece::new,
				"AeroBuriedTreasure");
	}
}
