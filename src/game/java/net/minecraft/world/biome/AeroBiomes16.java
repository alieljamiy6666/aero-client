package net.minecraft.world.biome;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.AeroBlocks11b;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockPinkPetals;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.passive.EntityDonkey;
import net.minecraft.entity.passive.EntityFox;
import net.minecraft.entity.passive.EntityGoat;
import net.minecraft.entity.passive.EntityPanda;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.NoiseGeneratorSimplex;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import net.minecraft.world.gen.feature.WorldGenBigTree;
import net.minecraft.world.gen.feature.WorldGenBirchTree;
import net.minecraft.world.gen.feature.WorldGenCherryTree;
import net.minecraft.world.gen.feature.WorldGenTaiga1;
import net.minecraft.world.gen.feature.WorldGenTaiga2;

/**
 * Aero Client (Minecraft 1.20 batch 16): the biomes 1.20 has that 1.12
 * doesn't. Cherry Grove and the mountain biomes (Meadow, Grove, Snowy Slopes,
 * Jagged, Frozen and Stony Peaks) go on 1.12's hills by height (see
 * {@link AeroMountains}); Bamboo Jungle replaces some jungles (same height, so
 * the land doesn't move); the End's outer islands get 1.20's four End
 * biomes ({@link BiomeProviderEnd120}). Each with 1.20's ground, plants,
 * colors and mobs.
 */
public final class AeroBiomes16 {
	public static Biome SMALL_END_ISLANDS, END_MIDLANDS, END_HIGHLANDS, END_BARRENS;
	public static Biome BAMBOO_JUNGLE, BAMBOO_JUNGLE_HILLS;
	public static Biome MEADOW, GROVE, SNOWY_SLOPES, JAGGED_PEAKS, FROZEN_PEAKS, STONY_PEAKS, CHERRY_GROVE;
	public static final int BAMBOO_JUNGLE_ID = 168, BAMBOO_JUNGLE_HILLS_ID = 169;

	private AeroBiomes16() {
	}

	static void register() {
		// 1.13's End biomes (their 1.13 ids)
		SMALL_END_ISLANDS = end(40, "small_end_islands", "Small End Islands");
		END_MIDLANDS = end(41, "end_midlands", "End Midlands");
		END_HIGHLANDS = end(42, "end_highlands", "End Highlands");
		END_BARRENS = end(43, "end_barrens", "End Barrens");
		// 1.14's bamboo jungles (their 1.14 ids), at the heights of the jungles they replace
		BAMBOO_JUNGLE = new BiomeBambooJungle(new Biome.BiomeProperties("Bamboo Jungle").setTemperature(0.95F).setRainfall(0.9F));
		Biome.registerBiome(BAMBOO_JUNGLE_ID, "bamboo_jungle", BAMBOO_JUNGLE);
		BAMBOO_JUNGLE_HILLS = new BiomeBambooJungle(new Biome.BiomeProperties("Bamboo Jungle").setBaseHeight(0.45F)
				.setHeightVariation(0.3F).setTemperature(0.95F).setRainfall(0.9F));
		Biome.registerBiome(BAMBOO_JUNGLE_HILLS_ID, "bamboo_jungle_hills", BAMBOO_JUNGLE_HILLS);
		// 1.18's mountain biomes and 1.20's cherry grove (1.20's temperatures, downfall and colors)
		MEADOW = mountain(177, "meadow", Kind.MEADOW, props("Meadow", 0.5F, 0.8F));
		GROVE = mountain(178, "grove", Kind.GROVE, props("Grove", -0.2F, 0.8F).setSnowEnabled());
		SNOWY_SLOPES = mountain(179, "snowy_slopes", Kind.SNOWY_SLOPES, props("Snowy Slopes", -0.3F, 0.9F).setSnowEnabled());
		JAGGED_PEAKS = mountain(180, "jagged_peaks", Kind.JAGGED_PEAKS, props("Jagged Peaks", -0.7F, 0.9F).setSnowEnabled());
		FROZEN_PEAKS = mountain(181, "frozen_peaks", Kind.FROZEN_PEAKS, props("Frozen Peaks", -0.7F, 0.9F).setSnowEnabled());
		STONY_PEAKS = mountain(182, "stony_peaks", Kind.STONY_PEAKS, props("Stony Peaks", 1.0F, 0.3F));
		CHERRY_GROVE = mountain(183, "cherry_grove", Kind.CHERRY_GROVE, props("Cherry Grove", 0.5F, 0.8F));
		// 1.20's water and water fog colors (the others have the default ones)
		MEADOW.aeroWaterColor = 937679;
		CHERRY_GROVE.aeroWaterColor = 6141935;
		CHERRY_GROVE.aeroWaterFogColor = 6141935;
	}

	private static Biome end(int id, String name, String title) {
		Biome b = new BiomeEnd(new Biome.BiomeProperties(title).setRainDisabled());
		Biome.registerBiome(id, name, b);
		return b;
	}

	/** (heights of the hills they go on: they're given to columns after the land is made, so it doesn't move) */
	private static Biome.BiomeProperties props(String title, float temperature, float rainfall) {
		return new Biome.BiomeProperties(title).setBaseHeight(1.0F).setHeightVariation(0.5F).setTemperature(temperature)
				.setRainfall(rainfall);
	}

	private static Biome mountain(int id, String name, Kind kind, Biome.BiomeProperties p) {
		Biome b = new BiomeMountain120(kind, p);
		Biome.registerBiome(id, name, b);
		return b;
	}

	public enum Kind {
		MEADOW, GROVE, SNOWY_SLOPES, JAGGED_PEAKS, FROZEN_PEAKS, STONY_PEAKS, CHERRY_GROVE
	}

	// ------------------------------------------------------------------ the mountain biomes

	/** Noises for the surface patches (powder snow, packed ice, calcite), per world seed. */
	private static long noiseSeed = Long.MIN_VALUE;
	private static NoiseGeneratorSimplex patchNoise, iceNoise;

	static synchronized void ensureNoise(long seed) {
		if (patchNoise == null || seed != noiseSeed) {
			EaglercraftRandom r = new EaglercraftRandom(seed ^ 0x16A5E7B10L);
			patchNoise = new NoiseGeneratorSimplex(r);
			iceNoise = new NoiseGeneratorSimplex(r);
			noiseSeed = seed;
		}
	}

	private static ChunkPrimer topsPrimer;
	private static final int[] TOPS = new int[256];

	/**
	 * The tops of a new chunk's columns (index x + z * 16), as they were when
	 * first asked for this primer (before its surface).
	 */
	public static int[] tops(ChunkPrimer primer) {
		if (primer != topsPrimer) {
			for (int x = 0; x < 16; ++x) {
				for (int z = 0; z < 16; ++z) {
					TOPS[x + z * 16] = top(primer, x, z);
				}
			}

			topsPrimer = primer;
		}

		return TOPS;
	}

	/** The top of a primer column (anything but air), or -1. */
	public static int top(ChunkPrimer primer, int px, int pz) {
		for (int y = 255; y > 0; --y) {
			if (primer.getBlockState(px, y, pz).getMaterial() != Material.AIR) {
				return y;
			}
		}

		return -1;
	}

	public static class BiomeMountain120 extends Biome {
		static final net.minecraft.world.gen.feature.WorldGenMinable INFESTED = new net.minecraft.world.gen.feature.WorldGenMinable(
				Blocks.MONSTER_EGG.getDefaultState().withProperty(net.minecraft.block.BlockSilverfish.VARIANT,
						net.minecraft.block.BlockSilverfish.EnumType.STONE), 9);
		final Kind kind;

		BiomeMountain120(Kind kind, Biome.BiomeProperties p) {
			super(p);
			this.kind = kind;
			if (kind != Kind.GROVE) {
				this.spawnableCreatureList.clear(); // (the grove keeps the sheep, pigs, chickens and cows)
			}

			// (trees, grass and flowers are placed per column: see decorateArea)
			this.theBiomeDecorator.treesPerChunk = 0;
			this.theBiomeDecorator.extraTreeChance = 0.0F;
			this.theBiomeDecorator.grassPerChunk = 0;
			this.theBiomeDecorator.flowersPerChunk = 0;
			this.theBiomeDecorator.reedsPerChunk = 0;
			this.theBiomeDecorator.mushroomsPerChunk = 0;

			switch (kind) {
			case MEADOW:
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityDonkey.class, 1, 1, 2));
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityRabbit.class, 2, 2, 6));
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntitySheep.class, 2, 2, 4));
				break;
			case CHERRY_GROVE:
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityPig.class, 1, 1, 2));
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityRabbit.class, 2, 2, 6));
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntitySheep.class, 2, 2, 4));
				break;
			case GROVE:
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityWolf.class, 8, 4, 4));
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityRabbit.class, 4, 2, 3));
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityFox.class, 8, 2, 4));
				break;
			case SNOWY_SLOPES:
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityRabbit.class, 4, 2, 3));
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityGoat.class, 5, 1, 3));
				break;
			case JAGGED_PEAKS:
			case FROZEN_PEAKS:
				this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityGoat.class, 5, 1, 3));
				break;
			default:
				break;
			}
		}

		public Kind kind() {
			return this.kind;
		}

		/** 1.20's trees_meadow (fancy oak or super birch, half each, each with bees), trees_grove (a third pines). */
		public WorldGenAbstractTree genBigTreeChance(EaglercraftRandom rand) {
			if (this.kind == Kind.GROVE) {
				return rand.nextInt(3) == 0 ? new WorldGenTaiga1() : new WorldGenTaiga2(false);
			}

			return rand.nextInt(2) == 0 ? new WorldGenBirchTree(false, true) : new WorldGenBigTree(false);
		}

		public int getGrassColorAtPos(BlockPos pos) {
			return this.kind == Kind.CHERRY_GROVE ? 0xB6DB61 : super.getGrassColorAtPos(pos);
		}

		public int getFoliageColorAtPos(BlockPos pos) {
			return this.kind == Kind.CHERRY_GROVE ? 0xB6DB61 : super.getFoliageColorAtPos(pos);
		}

		/**
		 * 1.20's surface rules for these biomes, then 1.12's own surface pass
		 * (no extra random numbers, so the rest of the chunk stays the same).
		 * Steep slopes (1.20's: 4 blocks higher on the south or west side) are
		 * stone, or packed ice on the frozen peaks.
		 */
		public void genTerrainBlocks(World worldIn, EaglercraftRandom rand, ChunkPrimer primer, int x, int z, double noiseVal) {
			ensureNoise(worldIn.getSeed());
			// (1.12's surface pass works on primer column (z & 15, x & 15), which is the block at (bx, bz))
			int px = z & 15, pz = x & 15;
			int bx = (x & ~15) + px, bz = (z & ~15) + pz;
			int[] t = tops(primer);
			boolean steep = t[px + Math.min(pz + 1, 15) * 16] >= t[px + Math.max(pz - 1, 0) * 16] + 4
					|| t[Math.max(px - 1, 0) + pz * 16] >= t[Math.min(px + 1, 15) + pz * 16] + 4;
			double n = patchNoise.getValue((double) bx / 24.0D, (double) bz / 24.0D);
			IBlockState grass = Blocks.GRASS.getDefaultState(), dirt = Blocks.DIRT.getDefaultState();
			IBlockState snow = Blocks.SNOW.getDefaultState(), stone = Blocks.STONE.getDefaultState();
			IBlockState powder = AeroBlocks11b.POWDER_SNOW != null ? AeroBlocks11b.POWDER_SNOW.getDefaultState() : snow;

			switch (this.kind) {
			case SNOWY_SLOPES: // stone on the steep sides, patches of powder snow
				this.topBlock = steep ? stone : n > 0.45D && n < 0.58D ? powder : snow;
				this.fillerBlock = steep ? stone : n > 0.35D && n < 0.6D ? powder : snow;
				break;
			case GROVE: // snow blocks, patches of powder snow, dirt under
				this.topBlock = n > 0.45D && n < 0.58D ? powder : snow;
				this.fillerBlock = n > 0.35D && n < 0.6D ? powder : dirt;
				break;
			case JAGGED_PEAKS: // snow blocks on stone, stone on the steep sides
				this.topBlock = steep ? stone : snow;
				this.fillerBlock = stone;
				break;
			case FROZEN_PEAKS: { // packed ice on the steep sides and in patches, a little ice, snow blocks
				double ice = iceNoise.getValue((double) bx / 32.0D, (double) bz / 32.0D);
				IBlockState packed = Blocks.PACKED_ICE.getDefaultState();
				this.topBlock = steep || ice > -0.5D && ice < 0.2D && n > 0.3D ? packed
						: ice > -0.0625D && ice < 0.025D ? Blocks.ICE.getDefaultState() : snow;
				this.fillerBlock = steep || ice > 0.0D && ice < 0.2D ? packed : snow;
				break;
			}
			case STONY_PEAKS: { // stone, with veins of calcite
				IBlockState calcite = AeroBlocks.CALCITE != null ? AeroBlocks.CALCITE.getDefaultState() : stone;
				double vein = iceNoise.getValue((double) bx / 48.0D + 100.0D, (double) bz / 48.0D);
				this.topBlock = vein > -0.04D && vein < 0.04D ? calcite : stone;
				this.fillerBlock = this.topBlock;
				break;
			}
			default: // meadow, cherry grove
				this.topBlock = grass;
				this.fillerBlock = dirt;
				break;
			}

			this.generateBiomeTerrain(worldIn, rand, primer, x, z, noiseVal);
		}

		public void decorate(World worldIn, EaglercraftRandom rand, BlockPos pos) {
			super.decorate(worldIn, rand, pos);
			// 1.20's ore_emerald and ore_infested (as 1.12's hills make them)
			int emeralds = 3 + rand.nextInt(6);

			for (int j = 0; j < emeralds; ++j) {
				BlockPos p = pos.add(rand.nextInt(16), rand.nextInt(28) + 4, rand.nextInt(16));
				net.minecraft.block.Block b = worldIn.getBlockState(p).getBlock();

				if (b == Blocks.STONE) {
					worldIn.setBlockState(p, Blocks.EMERALD_ORE.getDefaultState(), 2);
				} else if (b == AeroBlocks.DEEPSLATE) {
					worldIn.setBlockState(p, AeroBlocks.DEEPSLATE_EMERALD_ORE.getDefaultState(), 2);
				}
			}

			for (int j = 0; j < 7; ++j) {
				INFESTED.generate(worldIn, rand, pos.add(rand.nextInt(16), rand.nextInt(64), rand.nextInt(16)));
			}

			// (trees, flowers and grass: AeroBiomes16.decorateArea, from the chunk generator, for every chunk)
		}

		/**
		 * 1.20's flower_meadow: one patch a chunk (96 tries, 6 blocks out) of
		 * 1 to 3 kinds from tall grass, allium, poppy, azure bluet, dandelion,
		 * cornflower, oxeye daisy and grass.
		 */
		static void meadowFlowers(World world, EaglercraftRandom r, BlockPos center) {
			IBlockState[] all = new IBlockState[] { null, flower(BlockFlower.EnumFlowerType.ALLIUM),
					flower(BlockFlower.EnumFlowerType.POPPY), flower(BlockFlower.EnumFlowerType.HOUSTONIA),
					Blocks.YELLOW_FLOWER.getDefaultState(),
					AeroBlocks.CORNFLOWER != null ? AeroBlocks.CORNFLOWER.getDefaultState() : flower(BlockFlower.EnumFlowerType.OXEYE_DAISY),
					flower(BlockFlower.EnumFlowerType.OXEYE_DAISY), Blocks.TALLGRASS.getStateFromMeta(1) };
			int kinds = 1 + r.nextInt(3);
			int[] pick = new int[kinds];

			for (int k = 0; k < kinds; ++k) {
				pick[k] = r.nextInt(all.length);
			}

			for (int i = 0; i < 96; ++i) {
				BlockPos p = center.add(r.nextInt(7) - r.nextInt(7), 0, r.nextInt(7) - r.nextInt(7));
				p = world.getHeight(p);

				if (!world.isAirBlock(p) || world.getBlockState(p.down()).getBlock() != Blocks.GRASS) {
					continue;
				}

				int k = pick[r.nextInt(kinds)];

				if (k == 0) { // tall grass (two blocks)
					if (world.isAirBlock(p.up())) {
						Blocks.DOUBLE_PLANT.placeAt(world, p, net.minecraft.block.BlockDoublePlant.EnumPlantType.GRASS, 2);
					}
				} else {
					world.setBlockState(p, all[k], 2);
				}
			}
		}

		static IBlockState flower(BlockFlower.EnumFlowerType type) {
			return Blocks.RED_FLOWER.getDefaultState().withProperty(Blocks.RED_FLOWER.getTypeProperty(), type);
		}

		/** A patch of pink petals around {@code center}, turned at random, 1-4 to a block. */
		static void petals(World world, EaglercraftRandom r, BlockPos center) {
			if (AeroBlocks.PINK_PETALS == null) {
				return;
			}

			for (int i = 0; i < 40; ++i) {
				BlockPos p = world.getHeight(center.add(r.nextInt(7) - r.nextInt(7), 0, r.nextInt(7) - r.nextInt(7)));

				if (world.isAirBlock(p) && world.getBlockState(p.down()).getBlock() == Blocks.GRASS) {
					world.setBlockState(p, AeroBlocks.PINK_PETALS.getDefaultState()
							.withProperty(net.minecraft.block.BlockHorizontal.FACING, EnumFacing.HORIZONTALS[r.nextInt(4)])
							.withProperty(BlockPinkPetals.FLOWER_AMOUNT, Integer.valueOf(1 + r.nextInt(4))), 2);
				}
			}
		}
	}

	/**
	 * 1.20 places a biome's trees, flowers and grass by the biome of each
	 * spot, where 1.12 decorates a whole chunk by one biome. The mountain
	 * biomes are in strips on the hills, so every overworld chunk being
	 * decorated places theirs here, each where its biome is (1.20's counts per
	 * chunk, filtered by biome like 1.20's biome placement). Own random
	 * numbers, so nothing else in the chunk changes.
	 */
	public static void decorateArea(World world, BlockPos corner) {
		if (MEADOW == null) {
			return;
		}

		boolean any = false;

		for (int x = 8; x < 24 && !any; x += 3) {
			for (int z = 8; z < 24 && !any; z += 3) {
				any = world.getBiome(new BlockPos(corner.getX() + x, 64, corner.getZ() + z)) instanceof BiomeMountain120;
			}
		}

		if (!any) {
			// (a strip narrower than 3 blocks: look at every column)
			for (int x = 8; x < 24 && !any; ++x) {
				for (int z = 8; z < 24 && !any; ++z) {
					any = world.getBiome(new BlockPos(corner.getX() + x, 64, corner.getZ() + z)) instanceof BiomeMountain120;
				}
			}

			if (!any) {
				return;
			}
		}

		EaglercraftRandom r = new EaglercraftRandom(world.getSeed() ^ corner.toLong() * 0x6C8E9CF570932BD5L ^ 0x16DECL);
		// grove: 1.20's trees_grove, 10 (1 in 10 chunks 11) pines and spruces standing on its snow
		for (int i = r.nextInt(10) == 0 ? 11 : 10; i > 0; --i) {
			BlockPos p = world.getHeight(corner.add(r.nextInt(16) + 8, 0, r.nextInt(16) + 8));

			if (world.getBiome(p) == GROVE) {
				groveTree(world, r, p);
			}
		}

		// cherry grove: 1.20's trees_cherry (10, or 11) and flower_cherry (5 to 10 patches of petals)
		WorldGenCherryTree cherry = new WorldGenCherryTree(false);

		for (int i = r.nextInt(10) == 0 ? 11 : 10; i > 0; --i) {
			BlockPos p = world.getHeight(corner.add(r.nextInt(16) + 8, 0, r.nextInt(16) + 8));

			if (world.getBiome(p) == CHERRY_GROVE) {
				cherry.generate(world, r, p);
			}
		}

		for (int i = 5 + r.nextInt(6); i > 0; --i) {
			BlockPos p = corner.add(r.nextInt(16) + 8, 0, r.nextInt(16) + 8);

			if (world.getBiome(p) == CHERRY_GROVE) {
				BiomeMountain120.petals(world, r, p);
			}
		}

		// meadow: flower_meadow (one patch), trees_meadow (1 chunk in 100, always with bees)
		BlockPos f = corner.add(r.nextInt(16) + 8, 0, r.nextInt(16) + 8);

		if (world.getBiome(f) == MEADOW) {
			BiomeMountain120.meadowFlowers(world, r, f);
		}

		if (r.nextInt(100) == 0) {
			BlockPos p = world.getHeight(corner.add(r.nextInt(16) + 8, 0, r.nextInt(16) + 8));

			if (world.getBiome(p) == MEADOW) {
				WorldGenAbstractTree t = r.nextInt(2) == 0 ? new WorldGenBirchTree(false, true) : new WorldGenBigTree(false);
				t.setDecorationDefaults();

				if (t.generate(world, r, p)) {
					net.minecraft.world.gen.feature.AeroBees.afterTree(world, MEADOW, p);
				}
			}
		}

		// meadow and cherry grove: patch_grass_plain and patch_tall_grass_2
		for (int i = 0; i < 5; ++i) {
			BlockPos c = corner.add(r.nextInt(16) + 8, 0, r.nextInt(16) + 8);
			Biome b = world.getBiome(c);

			if (b != MEADOW && b != CHERRY_GROVE) {
				continue;
			}

			for (int k = 0; k < 32; ++k) {
				BlockPos p = world.getHeight(c.add(r.nextInt(7) - r.nextInt(7), 0, r.nextInt(7) - r.nextInt(7)));

				if (world.isAirBlock(p) && world.getBlockState(p.down()).getBlock() == Blocks.GRASS) {
					if (k % 4 == 0 && world.isAirBlock(p.up())) {
						Blocks.DOUBLE_PLANT.placeAt(world, p, net.minecraft.block.BlockDoublePlant.EnumPlantType.GRASS, 2);
					} else {
						world.setBlockState(p, Blocks.TALLGRASS.getStateFromMeta(1), 2);
					}
				}
			}
		}
	}

	/**
	 * 1.20's PINE_ON_SNOW / SPRUCE_ON_SNOW: up through powder snow, onto snow
	 * (a snow block or powder snow under it), with dirt put under the trunk.
	 */
	static void groveTree(World world, EaglercraftRandom r, BlockPos top) {
		BlockPos p = top;

		for (int i = 0; i < 8 && AeroBlocks11b.POWDER_SNOW != null && world.getBlockState(p).getBlock() == AeroBlocks11b.POWDER_SNOW; ++i) {
			p = p.up();
		}

		IBlockState under = world.getBlockState(p.down());

		if (under.getBlock() != Blocks.SNOW && under.getBlock() != AeroBlocks11b.POWDER_SNOW && under.getBlock() != Blocks.GRASS
				&& under.getBlock() != Blocks.DIRT) {
			return;
		}

		if (!world.isAirBlock(p) && world.getBlockState(p).getBlock() != Blocks.SNOW_LAYER) {
			return;
		}

		world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
		world.setBlockState(p.down(), Blocks.DIRT.getDefaultState(), 2);
		WorldGenAbstractTree t = r.nextInt(3) == 0 ? new WorldGenTaiga1() : new WorldGenTaiga2(false);

		if (!t.generate(world, r, p)) {
			world.setBlockState(p.down(), under, 2);
		}
	}

	// ------------------------------------------------------------------ bamboo jungles

	public static class BiomeBambooJungle extends BiomeJungle {
		BiomeBambooJungle(Biome.BiomeProperties p) {
			super(false, p);
			// 1.20's trees_bamboo_jungle: fewer trees under the bamboo; pandas are common
			this.theBiomeDecorator.treesPerChunk = 30;
			this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityPanda.class, 80, 1, 2));
		}

		public void decorate(World worldIn, EaglercraftRandom rand, BlockPos pos) {
			super.decorate(worldIn, rand, pos);
			// 1.20's bamboo feature here: dense bamboo with podzol under some (own random numbers)
			EaglercraftRandom r = new EaglercraftRandom(worldIn.getSeed() ^ pos.toLong() * 0x2545F4914F6CDD1DL ^ 0xBA3B0016L);

			for (int i = 0; i < 64; ++i) {
				BlockPos base = worldIn.getTopSolidOrLiquidBlock(pos.add(r.nextInt(16) + 8, 0, r.nextInt(16) + 8));
				net.minecraft.world.gen.feature.AeroBamboo.stalk(worldIn, base, r, r.nextFloat() < 0.2F);
			}
		}
	}
}
