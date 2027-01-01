package net.minecraft.world.gen;

import java.util.List;
import net.lax1dude.eaglercraft.EaglercraftRandom;
import javax.annotation.Nullable;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.feature.WorldGenDungeons;
import net.minecraft.world.gen.feature.WorldGenLakes;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.MapGenScatteredFeature;
import net.minecraft.world.gen.structure.MapGenStronghold;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraft.world.gen.structure.StructureOceanMonument;
import net.minecraft.world.gen.structure.WoodlandMansion;

public class ChunkGeneratorOverworld implements IChunkGenerator {
	protected static final IBlockState STONE = Blocks.STONE.getDefaultState();
	private final EaglercraftRandom rand;
	private final NoiseGeneratorOctaves minLimitPerlinNoise;
	private final NoiseGeneratorOctaves maxLimitPerlinNoise;
	private final NoiseGeneratorOctaves mainPerlinNoise;
	private final NoiseGeneratorPerlin surfaceNoise;
	public NoiseGeneratorOctaves scaleNoise;
	public NoiseGeneratorOctaves depthNoise;
	public NoiseGeneratorOctaves forestNoise;
	private final World worldObj;
	private final boolean mapFeaturesEnabled;
	private final WorldType terrainType;
	private final double[] heightMap;
	private final float[] biomeWeights;
	private ChunkGeneratorSettings settings;
	private IBlockState oceanBlock = Blocks.WATER.getDefaultState();
	private double[] depthBuffer = new double[256];
	private final MapGenBase caveGenerator;
	private final MapGenStronghold strongholdGenerator;
	private final MapGenVillage villageGenerator;
	private final MapGenMineshaft mineshaftGenerator;
	private final MapGenScatteredFeature scatteredFeatureGenerator;
	private final MapGenBase ravineGenerator;
	private final StructureOceanMonument oceanMonumentGenerator;
	/** Aero Client (Minecraft 1.20): shipwrecks, ocean ruins and buried treasure. */
	private final net.minecraft.world.gen.structure.MapGenShipwreck aeroShipwrecks;
	private final net.minecraft.world.gen.structure.MapGenAncientCity aeroAncientCities;
	private final net.minecraft.world.gen.structure.MapGenOceanRuin aeroOceanRuins;
	private final net.minecraft.world.gen.structure.MapGenBuriedTreasure aeroBuriedTreasure;
	private final net.minecraft.world.gen.structure.MapGenPillagerOutpost aeroPillagerOutposts;
	/** Aero Client (1.20): 1.20's villages (1.12's only keep the ones old worlds already have). */
	private final net.minecraft.world.gen.structure.MapGenAeroVillage aeroVillages;
	/** Aero Client (Minecraft 1.20 batch 14): ruined portals and trail ruins. */
	private final net.minecraft.world.gen.structure.MapGenRuinedPortal aeroRuinedPortals;
	private final net.minecraft.world.gen.structure.MapGenTrailRuins aeroTrailRuins;
	/** Aero Client (1.20): the structures' terrain adaptation for the chunk whose terrain is being made, or null. */
	private net.minecraft.world.gen.structure.AeroBeardifier aeroBeard;
	private final WoodlandMansion field_191060_C = new WoodlandMansion(this);
	private Biome[] biomesForGeneration;
	double[] mainNoiseRegion;
	double[] minLimitRegion;
	double[] maxLimitRegion;
	double[] depthRegion;

	public ChunkGeneratorOverworld(World worldIn, long seed, boolean mapFeaturesEnabledIn, String p_i46668_5_) {
		this.worldObj = worldIn;
		this.mapFeaturesEnabled = mapFeaturesEnabledIn;
		this.terrainType = worldIn.getWorldInfo().getTerrainType();
		boolean scramble = !worldIn.getWorldInfo().isOldEaglercraftRandom();
		this.rand = new EaglercraftRandom(seed, scramble);
		this.caveGenerator = new MapGenCaves(scramble);
		this.strongholdGenerator = new MapGenStronghold(scramble);
		this.villageGenerator = new MapGenVillage(scramble);
		this.mineshaftGenerator = new MapGenMineshaft(scramble);
		this.scatteredFeatureGenerator = new MapGenScatteredFeature(scramble);
		this.ravineGenerator = new MapGenRavine(scramble);
		this.oceanMonumentGenerator = new StructureOceanMonument(scramble);
		this.aeroShipwrecks = new net.minecraft.world.gen.structure.MapGenShipwreck(scramble);
		this.aeroAncientCities = new net.minecraft.world.gen.structure.MapGenAncientCity(scramble);
		this.aeroOceanRuins = new net.minecraft.world.gen.structure.MapGenOceanRuin(scramble);
		this.aeroBuriedTreasure = new net.minecraft.world.gen.structure.MapGenBuriedTreasure(scramble);
		this.aeroPillagerOutposts = new net.minecraft.world.gen.structure.MapGenPillagerOutpost(scramble, this);
		this.aeroVillages = new net.minecraft.world.gen.structure.MapGenAeroVillage(scramble, this);
		this.aeroRuinedPortals = new net.minecraft.world.gen.structure.MapGenRuinedPortal(scramble, false,
				this::aeroNoiseChunk);
		this.aeroTrailRuins = new net.minecraft.world.gen.structure.MapGenTrailRuins(scramble, this);
		this.minLimitPerlinNoise = new NoiseGeneratorOctaves(this.rand, 16);
		this.maxLimitPerlinNoise = new NoiseGeneratorOctaves(this.rand, 16);
		this.mainPerlinNoise = new NoiseGeneratorOctaves(this.rand, 8);
		this.surfaceNoise = new NoiseGeneratorPerlin(this.rand, 4);
		this.scaleNoise = new NoiseGeneratorOctaves(this.rand, 10);
		this.depthNoise = new NoiseGeneratorOctaves(this.rand, 16);
		this.forestNoise = new NoiseGeneratorOctaves(this.rand, 8);
		this.heightMap = new double[825];
		this.biomeWeights = new float[25];

		for (int i = -2; i <= 2; ++i) {
			for (int j = -2; j <= 2; ++j) {
				float f = 10.0F / MathHelper.sqrt((float) (i * i + j * j) + 0.2F);
				this.biomeWeights[i + 2 + (j + 2) * 5] = f;
			}
		}

		if (p_i46668_5_ != null) {
			this.settings = ChunkGeneratorSettings.Factory.jsonToFactory(p_i46668_5_).build();
			this.oceanBlock = this.settings.useLavaOceans ? Blocks.LAVA.getDefaultState()
					: Blocks.WATER.getDefaultState();
			worldIn.setSeaLevel(this.settings.seaLevel);
		}
	}

	/**
	 * Aero Client (1.20's getFirstFreeHeight with WORLD_SURFACE_WG): for each
	 * column of chunk (x, z), the y above its top block (water counts), from
	 * the bare terrain, before the chunk exists. Keeps this generator's own
	 * biome array (1.12's mansions don't, see setBlocksInChunk).
	 */
	public int[] aeroSurfaceHeights(int x, int z) {
		ChunkPrimer primer = this.aeroNoiseChunk(x, z);
		int[] out = new int[256];
		IBlockState air = Blocks.AIR.getDefaultState();

		for (int bx = 0; bx < 16; ++bx) {
			for (int bz = 0; bz < 16; ++bz) {
				int y = 255;

				while (y > 0 && primer.getBlockState(bx, y, bz) == air) {
					--y;
				}

				out[bz << 4 | bx] = y + 1;
			}
		}

		return out;
	}

	/**
	 * Aero Client (1.20's noise column, as getBaseColumn gives it): chunk (x,
	 * z)'s bare terrain - stone, water and air - before its surface, caves and
	 * structures, as a new primer. Keeps this generator's own biome array.
	 */
	public ChunkPrimer aeroNoiseChunk(int x, int z) {
		Biome[] saved = this.biomesForGeneration;
		net.minecraft.world.gen.structure.AeroBeardifier beard = this.aeroBeard;
		this.biomesForGeneration = null;
		this.aeroBeard = null;
		ChunkPrimer primer = new ChunkPrimer();

		try {
			this.setBlocksInChunk(x, z, primer);
		} finally {
			this.biomesForGeneration = saved;
			this.aeroBeard = beard;
		}

		return primer;
	}

	/**
	 * Tests: chunk (x, z)'s bare terrain made with and without the trail
	 * ruins' Beardifier: { blocks it adds to, blocks where it is past
	 * 0.4584 (solid whatever the terrain), of those not solid, blocks it adds
	 * nothing to that changed, blocks made solid, blocks made not solid }.
	 */
	public int[] aeroTestBeardNoise(int x, int z) {
		this.aeroTrailRuins.generate(this.worldObj, x, z, null);
		net.minecraft.world.gen.structure.AeroBeardifier beard = this.aeroTrailRuins.beardifier(x, z);
		ChunkPrimer plain = this.aeroNoiseChunk(x, z);
		int[] out = new int[6];

		if (beard == null) {
			return out;
		}

		ChunkPrimer packed = new ChunkPrimer();
		Biome[] saved = this.biomesForGeneration;
		this.biomesForGeneration = null;
		this.aeroBeard = beard;

		try {
			this.setBlocksInChunk(x, z, packed);
		} finally {
			this.aeroBeard = null;
			this.biomesForGeneration = saved;
		}

		for (int lx = 0; lx < 16; ++lx) {
			for (int lz = 0; lz < 16; ++lz) {
				for (int y = 0; y < 256; ++y) {
					double b = beard.at(lx, y, lz);
					boolean a = plain.getBlockState(lx, y, lz) == STONE, c = packed.getBlockState(lx, y, lz) == STONE;

					if (b != 0.0D) {
						++out[0];
					}

					if (b > 0.4584D) {
						++out[1];

						if (!c) {
							++out[2];
						}
					}

					if (b == 0.0D && plain.getBlockState(lx, y, lz) != packed.getBlockState(lx, y, lz)) {
						++out[3];
					}

					if (c && !a) {
						++out[4];
					}

					if (a && !c) {
						++out[5];
					}
				}
			}
		}

		return out;
	}

	public void setBlocksInChunk(int x, int z, ChunkPrimer primer) {
		// Aero Client (1.20): the structures' terrain adaptation (only while provideChunk makes this chunk)
		net.minecraft.world.gen.structure.AeroBeardifier beard = this.aeroBeard;

		this.biomesForGeneration = this.worldObj.getBiomeProvider().getBiomesForGeneration(this.biomesForGeneration,
				x * 4 - 2, z * 4 - 2, 10, 10);
		this.generateHeightmap(x * 4, 0, z * 4);

		for (int i = 0; i < 4; ++i) {
			int j = i * 5;
			int k = (i + 1) * 5;

			for (int l = 0; l < 4; ++l) {
				int i1 = (j + l) * 33;
				int j1 = (j + l + 1) * 33;
				int k1 = (k + l) * 33;
				int l1 = (k + l + 1) * 33;

				for (int i2 = 0; i2 < 32; ++i2) {
					double d0 = 0.125D;
					double d1 = this.heightMap[i1 + i2];
					double d2 = this.heightMap[j1 + i2];
					double d3 = this.heightMap[k1 + i2];
					double d4 = this.heightMap[l1 + i2];
					double d5 = (this.heightMap[i1 + i2 + 1] - d1) * 0.125D;
					double d6 = (this.heightMap[j1 + i2 + 1] - d2) * 0.125D;
					double d7 = (this.heightMap[k1 + i2 + 1] - d3) * 0.125D;
					double d8 = (this.heightMap[l1 + i2 + 1] - d4) * 0.125D;

					for (int j2 = 0; j2 < 8; ++j2) {
						double d9 = 0.25D;
						double d10 = d1;
						double d11 = d2;
						double d12 = (d3 - d1) * 0.25D;
						double d13 = (d4 - d2) * 0.25D;

						for (int k2 = 0; k2 < 4; ++k2) {
							double d14 = 0.25D;
							double d16 = (d11 - d10) * 0.25D;
							double lvt_45_1_ = d10 - d16;

							for (int l2 = 0; l2 < 4; ++l2) {
								lvt_45_1_ += d16;

								if (beard == null ? lvt_45_1_ > 0.0D
										: beard.solid(lvt_45_1_, i * 4 + k2, i2 * 8 + j2, l * 4 + l2)) {
									primer.setBlockState(i * 4 + k2, i2 * 8 + j2, l * 4 + l2, STONE);
								} else if (i2 * 8 + j2 < this.settings.seaLevel) {
									primer.setBlockState(i * 4 + k2, i2 * 8 + j2, l * 4 + l2, this.oceanBlock);
								}
							}

							d10 += d12;
							d11 += d13;
						}

						d1 += d5;
						d2 += d6;
						d3 += d7;
						d4 += d8;
					}
				}
			}
		}
	}

	public void replaceBiomeBlocks(int x, int z, ChunkPrimer primer, Biome[] biomesIn) {
		double d0 = 0.03125D;
		this.depthBuffer = this.surfaceNoise.getRegion(this.depthBuffer, (double) (x * 16), (double) (z * 16), 16, 16,
				0.0625D, 0.0625D, 1.0D);

		for (int i = 0; i < 16; ++i) {
			for (int j = 0; j < 16; ++j) {
				Biome biome = biomesIn[j + i * 16];
				biome.genTerrainBlocks(this.worldObj, this.rand, primer, x * 16 + i, z * 16 + j,
						this.depthBuffer[j + i * 16]);
			}
		}
	}

	public Chunk provideChunk(int x, int z) {
		this.rand.setSeed((long) x * 341873128712L + (long) z * 132897987541L);
		ChunkPrimer chunkprimer = new ChunkPrimer();

		// Aero Client (Minecraft 1.20): structures that fit the ground to them (trail ruins, buried) start before
		// the terrain is made, which then packs the ground around them (1.20's Beardifier)
		if (this.mapFeaturesEnabled) {
			this.aeroTrailRuins.generate(this.worldObj, x, z, chunkprimer);
			this.aeroBeard = this.aeroTrailRuins.beardifier(x, z);
		}

		try {
			this.setBlocksInChunk(x, z, chunkprimer);
		} finally {
			this.aeroBeard = null;
		}

		this.biomesForGeneration = this.worldObj.getBiomeProvider().getBiomes(this.biomesForGeneration, x * 16, z * 16,
				16, 16);
		// Aero Client (Minecraft 1.20): 1.18's mountain biomes and cherry groves on the hills, by their height
		net.minecraft.world.biome.AeroMountains.zone(this.worldObj.getSeed(), x, z, chunkprimer, this.biomesForGeneration);
		this.replaceBiomeBlocks(x, z, chunkprimer, this.biomesForGeneration);
		// Aero Client (1.20): the deepslate layer at the bottom of the world
		net.minecraft.world.gen.feature.AeroDeepslate.convertChunk(this.worldObj.getSeed(), x, z, chunkprimer);

		if (this.settings.useCaves) {
			this.caveGenerator.generate(this.worldObj, x, z, chunkprimer);
		}

		if (this.settings.useRavines) {
			this.ravineGenerator.generate(this.worldObj, x, z, chunkprimer);
		}

		// Aero Client (Minecraft 1.20): water in the caves, like 1.18's aquifers (own random numbers)
		if (!net.minecraft.world.gen.feature.AeroDeepslate.testMakeOldChunks && !this.settings.useLavaOceans) {
			net.minecraft.world.gen.feature.AeroAquifers.flood(this.worldObj.getSeed(), x, z, chunkprimer,
					this.settings.seaLevel);
		}

		if (this.mapFeaturesEnabled) {
			if (this.settings.useMineShafts) {
				this.mineshaftGenerator.generate(this.worldObj, x, z, chunkprimer);
			}

			if (this.settings.useVillages) {
				this.villageGenerator.generate(this.worldObj, x, z, chunkprimer);
			}

			if (this.settings.useStrongholds) {
				this.strongholdGenerator.generate(this.worldObj, x, z, chunkprimer);
			}

			if (this.settings.useTemples) {
				this.scatteredFeatureGenerator.generate(this.worldObj, x, z, chunkprimer);
			}

			if (this.settings.useMonuments) {
				this.oceanMonumentGenerator.generate(this.worldObj, x, z, chunkprimer);
			}

			if (this.settings.field_191077_z) {
				this.field_191060_C.generate(this.worldObj, x, z, chunkprimer);
			}

			// Aero Client (Minecraft 1.20)
			this.aeroShipwrecks.generate(this.worldObj, x, z, chunkprimer);
			this.aeroAncientCities.generate(this.worldObj, x, z, chunkprimer);
			this.aeroOceanRuins.generate(this.worldObj, x, z, chunkprimer);
			this.aeroBuriedTreasure.generate(this.worldObj, x, z, chunkprimer);
			this.aeroRuinedPortals.generate(this.worldObj, x, z, chunkprimer);
			this.aeroTrailRuins.generate(this.worldObj, x, z, chunkprimer);

			if (this.settings.useVillages) {
				this.aeroPillagerOutposts.generate(this.worldObj, x, z, chunkprimer);
				this.aeroVillages.generate(this.worldObj, x, z, chunkprimer);
			}
		}

		Chunk chunk = new Chunk(this.worldObj, chunkprimer, x, z);
		// Aero Client: made with the deepslate layer
		chunk.aeroDeepslate = !net.minecraft.world.gen.feature.AeroDeepslate.testMakeOldChunks;
		byte[] abyte = chunk.getBiomeArray();

		for (int i = 0; i < abyte.length; ++i) {
			abyte[i] = (byte) Biome.getIdForBiome(this.biomesForGeneration[i]);
		}

		chunk.generateSkylightMap();
		return chunk;
	}

	private void generateHeightmap(int p_185978_1_, int p_185978_2_, int p_185978_3_) {
		this.depthRegion = this.depthNoise.generateNoiseOctaves(this.depthRegion, p_185978_1_, p_185978_3_, 5, 5,
				(double) this.settings.depthNoiseScaleX, (double) this.settings.depthNoiseScaleZ,
				(double) this.settings.depthNoiseScaleExponent);
		float f = this.settings.coordinateScale;
		float f1 = this.settings.heightScale;
		this.mainNoiseRegion = this.mainPerlinNoise.generateNoiseOctaves(this.mainNoiseRegion, p_185978_1_, p_185978_2_,
				p_185978_3_, 5, 33, 5, (double) (f / this.settings.mainNoiseScaleX),
				(double) (f1 / this.settings.mainNoiseScaleY), (double) (f / this.settings.mainNoiseScaleZ));
		this.minLimitRegion = this.minLimitPerlinNoise.generateNoiseOctaves(this.minLimitRegion, p_185978_1_,
				p_185978_2_, p_185978_3_, 5, 33, 5, (double) f, (double) f1, (double) f);
		this.maxLimitRegion = this.maxLimitPerlinNoise.generateNoiseOctaves(this.maxLimitRegion, p_185978_1_,
				p_185978_2_, p_185978_3_, 5, 33, 5, (double) f, (double) f1, (double) f);
		int i = 0;
		int j = 0;

		for (int k = 0; k < 5; ++k) {
			for (int l = 0; l < 5; ++l) {
				float f2 = 0.0F;
				float f3 = 0.0F;
				float f4 = 0.0F;
				int i1 = 2;
				Biome biome = this.biomesForGeneration[k + 2 + (l + 2) * 10];

				for (int j1 = -2; j1 <= 2; ++j1) {
					for (int k1 = -2; k1 <= 2; ++k1) {
						Biome biome1 = this.biomesForGeneration[k + j1 + 2 + (l + k1 + 2) * 10];
						float f5 = this.settings.biomeDepthOffSet
								+ biome1.getBaseHeight() * this.settings.biomeDepthWeight;
						float f6 = this.settings.biomeScaleOffset
								+ biome1.getHeightVariation() * this.settings.biomeScaleWeight;

						if (this.terrainType == WorldType.AMPLIFIED && f5 > 0.0F) {
							f5 = 1.0F + f5 * 2.0F;
							f6 = 1.0F + f6 * 4.0F;
						}

						float f7 = this.biomeWeights[j1 + 2 + (k1 + 2) * 5] / (f5 + 2.0F);

						if (biome1.getBaseHeight() > biome.getBaseHeight()) {
							f7 /= 2.0F;
						}

						f2 += f6 * f7;
						f3 += f5 * f7;
						f4 += f7;
					}
				}

				f2 = f2 / f4;
				f3 = f3 / f4;
				f2 = f2 * 0.9F + 0.1F;
				f3 = (f3 * 4.0F - 1.0F) / 8.0F;
				double d7 = this.depthRegion[j] / 8000.0D;

				if (d7 < 0.0D) {
					d7 = -d7 * 0.3D;
				}

				d7 = d7 * 3.0D - 2.0D;

				if (d7 < 0.0D) {
					d7 = d7 / 2.0D;

					if (d7 < -1.0D) {
						d7 = -1.0D;
					}

					d7 = d7 / 1.4D;
					d7 = d7 / 2.0D;
				} else {
					if (d7 > 1.0D) {
						d7 = 1.0D;
					}

					d7 = d7 / 8.0D;
				}

				++j;
				double d8 = (double) f3;
				double d9 = (double) f2;
				d8 = d8 + d7 * 0.2D;
				d8 = d8 * (double) this.settings.baseSize / 8.0D;
				double d0 = (double) this.settings.baseSize + d8 * 4.0D;

				for (int l1 = 0; l1 < 33; ++l1) {
					double d1 = ((double) l1 - d0) * (double) this.settings.stretchY * 128.0D / 256.0D / d9;

					if (d1 < 0.0D) {
						d1 *= 4.0D;
					}

					double d2 = this.minLimitRegion[i] / (double) this.settings.lowerLimitScale;
					double d3 = this.maxLimitRegion[i] / (double) this.settings.upperLimitScale;
					double d4 = (this.mainNoiseRegion[i] / 10.0D + 1.0D) / 2.0D;
					double d5 = MathHelper.clampedLerp(d2, d3, d4) - d1;

					if (l1 > 29) {
						double d6 = (double) ((float) (l1 - 29) / 3.0F);
						d5 = d5 * (1.0D - d6) + -10.0D * d6;
					}

					this.heightMap[i] = d5;
					++i;
				}
			}
		}
	}

	public void populate(int x, int z) {
		BlockFalling.fallInstantly = true;
		int i = x * 16;
		int j = z * 16;
		BlockPos blockpos = new BlockPos(i, 0, j);
		Biome biome = this.worldObj.getBiome(blockpos.add(16, 0, 16));
		this.rand.setSeed(this.worldObj.getSeed());
		long k = this.rand.nextLong() / 2L * 2L + 1L;
		long l = this.rand.nextLong() / 2L * 2L + 1L;
		this.rand.setSeed((long) x * k + (long) z * l ^ this.worldObj.getSeed());
		boolean flag = false;
		ChunkPos chunkpos = new ChunkPos(x, z);

		if (this.mapFeaturesEnabled) {
			if (this.settings.useMineShafts) {
				this.mineshaftGenerator.generateStructure(this.worldObj, this.rand, chunkpos);
			}

			if (this.settings.useVillages) {
				flag = this.villageGenerator.generateStructure(this.worldObj, this.rand, chunkpos);
				flag |= this.aeroVillages.generateStructure(this.worldObj, this.rand, chunkpos); // (no lakes in a village)
			}

			if (this.settings.useStrongholds) {
				this.strongholdGenerator.generateStructure(this.worldObj, this.rand, chunkpos);
			}

			if (this.settings.useTemples) {
				this.scatteredFeatureGenerator.generateStructure(this.worldObj, this.rand, chunkpos);
			}

			if (this.settings.useMonuments) {
				this.oceanMonumentGenerator.generateStructure(this.worldObj, this.rand, chunkpos);
			}

			if (this.settings.field_191077_z) {
				this.field_191060_C.generateStructure(this.worldObj, this.rand, chunkpos);
			}

			// Aero Client (Minecraft 1.20): their own random numbers, so the rest stays as it was
			net.lax1dude.eaglercraft.EaglercraftRandom oceanRand = new net.lax1dude.eaglercraft.EaglercraftRandom(
					this.worldObj.getSeed() ^ ((long) x * 0x3c6ef372L + (long) z * 0x2545f491L) ^ 0x6f6365616eL);
			this.aeroShipwrecks.generateStructure(this.worldObj, oceanRand, chunkpos);
			this.aeroOceanRuins.generateStructure(this.worldObj, oceanRand, chunkpos);
			this.aeroBuriedTreasure.generateStructure(this.worldObj, oceanRand, chunkpos);
			net.lax1dude.eaglercraft.EaglercraftRandom cityRand = new net.lax1dude.eaglercraft.EaglercraftRandom(
					this.worldObj.getSeed() ^ ((long) x * 0x1b873593L + (long) z * 0x5bd1e995L) ^ 0x63697479L);
			this.aeroAncientCities.generateStructure(this.worldObj, cityRand, chunkpos);
			net.lax1dude.eaglercraft.EaglercraftRandom ruinRand = new net.lax1dude.eaglercraft.EaglercraftRandom(
					this.worldObj.getSeed() ^ ((long) x * 0x27d4eb2dL + (long) z * 0x165667b1L) ^ 0x7275696eL);
			this.aeroTrailRuins.generateStructure(this.worldObj, ruinRand, chunkpos);
			this.aeroRuinedPortals.generateStructure(this.worldObj, ruinRand, chunkpos);

			if (this.settings.useVillages) {
				net.lax1dude.eaglercraft.EaglercraftRandom outpostRand = new net.lax1dude.eaglercraft.EaglercraftRandom(
						this.worldObj.getSeed() ^ ((long) x * 0x2c1b3c6dL + (long) z * 0x297a2d39L) ^ 0x6f7574706fL);
				this.aeroPillagerOutposts.generateStructure(this.worldObj, outpostRand, chunkpos);
			}
		}

		if (biome != Biomes.DESERT && biome != Biomes.DESERT_HILLS && this.settings.useWaterLakes && !flag
				&& this.rand.nextInt(this.settings.waterLakeChance) == 0) {
			int i1 = this.rand.nextInt(16) + 8;
			int j1 = this.rand.nextInt(256);
			int k1 = this.rand.nextInt(16) + 8;
			(new WorldGenLakes(Blocks.WATER)).generate(this.worldObj, this.rand, blockpos.add(i1, j1, k1));
		}

		if (!flag && this.rand.nextInt(this.settings.lavaLakeChance / 10) == 0 && this.settings.useLavaLakes) {
			int i2 = this.rand.nextInt(16) + 8;
			int l2 = this.rand.nextInt(this.rand.nextInt(248) + 8);
			int k3 = this.rand.nextInt(16) + 8;

			if (l2 < this.worldObj.getSeaLevel() || this.rand.nextInt(this.settings.lavaLakeChance / 8) == 0) {
				(new WorldGenLakes(Blocks.LAVA)).generate(this.worldObj, this.rand, blockpos.add(i2, l2, k3));
			}
		}

		if (this.settings.useDungeons) {
			for (int j2 = 0; j2 < this.settings.dungeonChance; ++j2) {
				int i3 = this.rand.nextInt(16) + 8;
				int l3 = this.rand.nextInt(256);
				int l1 = this.rand.nextInt(16) + 8;
				(new WorldGenDungeons()).generate(this.worldObj, this.rand, blockpos.add(i3, l3, l1));
			}
		}

		biome.decorate(this.worldObj, this.rand, new BlockPos(i, 0, j));
		// Aero Client (Minecraft 1.20): the mountain biomes' trees, flowers and grass, by each spot's biome
		net.minecraft.world.biome.AeroBiomes16.decorateArea(this.worldObj, new BlockPos(i, 0, j));

		// Aero Client (Minecraft 1.20): lush caves (moss, azaleas, cave vines and
		// spore blossoms) under some areas. Its own random, so the rest of the
		// world generates exactly as before for the same seed.
		if (!net.minecraft.world.gen.feature.AeroDeepslate.testMakeOldChunks) {
			net.lax1dude.eaglercraft.EaglercraftRandom lushRand = new net.lax1dude.eaglercraft.EaglercraftRandom(
					this.worldObj.getSeed() ^ ((long) x * 0x2f9b3c4dL + (long) z * 0x6c1e5a37L) ^ 0x4c757368L);
			net.minecraft.world.gen.feature.WorldGenLush.decorate(this.worldObj, lushRand, x, z);
			// glow lichen in the caves (1.20), with a random of its own too
			net.lax1dude.eaglercraft.EaglercraftRandom lichenRand = new net.lax1dude.eaglercraft.EaglercraftRandom(
					this.worldObj.getSeed() ^ ((long) x * 0x5d1e3a27L + (long) z * 0x3b8f1c59L) ^ 0x676c6f77L);
			net.minecraft.world.gen.feature.WorldGenLush.glowLichen(this.worldObj, lichenRand, x, z);
			// batch 11: dripstone caves and powder snow (randoms of their own too)
			net.lax1dude.eaglercraft.EaglercraftRandom dripRand = new net.lax1dude.eaglercraft.EaglercraftRandom(
					this.worldObj.getSeed() ^ ((long) x * 0x1f3d5b79L + (long) z * 0x7a2c4e61L) ^ 0x64726970L);
			net.minecraft.world.gen.feature.WorldGenDripstone.decorate(this.worldObj, dripRand, x, z);
			net.lax1dude.eaglercraft.EaglercraftRandom snowRand = new net.lax1dude.eaglercraft.EaglercraftRandom(
					this.worldObj.getSeed() ^ ((long) x * 0x4b1d2c3fL + (long) z * 0x2e6f7a1dL) ^ 0x736e6f77L);
			net.minecraft.world.gen.feature.WorldGenPowderSnow.decorate(this.worldObj, snowRand, x, z);
			// batch 11 (part 3): the Deep Dark's sculk
			net.lax1dude.eaglercraft.EaglercraftRandom sculkRand = new net.lax1dude.eaglercraft.EaglercraftRandom(
					this.worldObj.getSeed() ^ ((long) x * 0x2c1b3c6dL + (long) z * 0x297a2d39L) ^ 0x73636c6bL);
			net.minecraft.world.gen.feature.WorldGenSculk.decorate(this.worldObj, sculkRand, x, z);

			if (this.mapFeaturesEnabled) {
				// (springs and lakes don't flood ancient cities)
				this.aeroAncientCities.sealLiquids(this.worldObj, x, z);
			}
		}

		WorldEntitySpawner.performWorldGenSpawning(this.worldObj, biome, i + 8, j + 8, 16, 16, this.rand);
		blockpos = blockpos.add(8, 0, 8);

		for (int k2 = 0; k2 < 16; ++k2) {
			for (int j3 = 0; j3 < 16; ++j3) {
				BlockPos blockpos1 = this.worldObj.getPrecipitationHeight(blockpos.add(k2, 0, j3));
				BlockPos blockpos2 = blockpos1.down();

				if (this.worldObj.canBlockFreezeWater(blockpos2)) {
					this.worldObj.setBlockState(blockpos2, Blocks.ICE.getDefaultState(), 2);
				}

				if (this.worldObj.canSnowAt(blockpos1, true)) {
					this.worldObj.setBlockState(blockpos1, Blocks.SNOW_LAYER.getDefaultState(), 2);
				}
			}
		}

		BlockFalling.fallInstantly = false;
	}

	public boolean generateStructures(Chunk chunkIn, int x, int z) {
		boolean flag = false;

		if (this.settings.useMonuments && this.mapFeaturesEnabled && chunkIn.getInhabitedTime() < 3600L) {
			flag |= this.oceanMonumentGenerator.generateStructure(this.worldObj, this.rand, new ChunkPos(x, z));
		}

		return flag;
	}

	/** Aero Client (1.20): the ancient cities (lakes and springs keep out of them). */
	public net.minecraft.world.gen.structure.MapGenPillagerOutpost aeroPillagerOutposts() {
		return this.aeroPillagerOutposts;
	}

	/** Aero Client (1.20): the 1.12 village generator, which keeps the old villages. */
	public MapGenVillage aeroOldVillages() {
		return this.villageGenerator;
	}

	public net.minecraft.world.gen.structure.MapGenRuinedPortal aeroRuinedPortals() {
		return this.aeroRuinedPortals;
	}

	public net.minecraft.world.gen.structure.MapGenTrailRuins aeroTrailRuins() {
		return this.aeroTrailRuins;
	}

	public net.minecraft.world.gen.structure.MapGenAeroVillage aeroVillages() {
		return this.aeroVillages;
	}

	public net.minecraft.world.gen.structure.MapGenAncientCity aeroAncientCities() {
		return this.aeroAncientCities;
	}

	/** Aero Client (Minecraft 1.20 batch 17): the generator of a 1.20 structure, for /place structure (null: none here). */
	@javax.annotation.Nullable
	public net.minecraft.world.gen.structure.MapGenStructure aeroStructure(String id) {
		if (id.startsWith("village_")) {
			return this.aeroVillages;
		}

		switch (id) {
		case "pillager_outpost":
			return this.aeroPillagerOutposts;
		case "mineshaft":
		case "mineshaft_mesa":
			return this.mineshaftGenerator;
		case "stronghold":
			return this.strongholdGenerator;
		case "monument":
			return this.oceanMonumentGenerator;
		case "mansion":
			return this.field_191060_C;
		case "shipwreck":
		case "shipwreck_beached":
			return this.aeroShipwrecks;
		case "ocean_ruin_cold":
		case "ocean_ruin_warm":
			return this.aeroOceanRuins;
		case "buried_treasure":
			return this.aeroBuriedTreasure;
		case "ruined_portal":
		case "ruined_portal_desert":
		case "ruined_portal_jungle":
		case "ruined_portal_mountain":
		case "ruined_portal_ocean":
		case "ruined_portal_swamp":
			return this.aeroRuinedPortals;
		case "trail_ruins":
			return this.aeroTrailRuins;
		case "ancient_city":
			return this.aeroAncientCities;
		default:
			return null;
		}
	}

	public List<Biome.SpawnListEntry> getPossibleCreatures(EnumCreatureType creatureType, BlockPos pos) {
		Biome biome = this.worldObj.getBiome(pos);

		if (this.mapFeaturesEnabled) {
			// Aero Client (1.20): nothing spawns in an ancient city
			if (this.aeroAncientCities.isInsideStructure(pos)) {
				return java.util.Collections.<Biome.SpawnListEntry>emptyList();
			}

			// Aero Client (1.20): only pillagers spawn in a pillager outpost (anywhere in its box, in daylight too)
			if (creatureType == EnumCreatureType.MONSTER && this.settings.useVillages
					&& this.aeroPillagerOutposts.isPositionInStructure(this.worldObj, pos)) {
				return this.aeroPillagerOutposts.getSpawnList();
			}

			if (creatureType == EnumCreatureType.MONSTER && this.scatteredFeatureGenerator.isSwampHut(pos)) {
				return this.scatteredFeatureGenerator.getScatteredFeatureSpawnList();
			}

			if (creatureType == EnumCreatureType.MONSTER && this.settings.useMonuments
					&& this.oceanMonumentGenerator.isPositionInStructure(this.worldObj, pos)) {
				return this.oceanMonumentGenerator.getScatteredFeatureSpawnList();
			}
		}

		return biome.getSpawnableList(creatureType);
	}

	public boolean func_193414_a(World p_193414_1_, String p_193414_2_, BlockPos p_193414_3_) {
		if (!this.mapFeaturesEnabled) {
			return false;
		} else if ("Stronghold".equals(p_193414_2_) && this.strongholdGenerator != null) {
			return this.strongholdGenerator.isInsideStructure(p_193414_3_);
		} else if ("Mansion".equals(p_193414_2_) && this.field_191060_C != null) {
			return this.field_191060_C.isInsideStructure(p_193414_3_);
		} else if ("Monument".equals(p_193414_2_) && this.oceanMonumentGenerator != null) {
			return this.oceanMonumentGenerator.isInsideStructure(p_193414_3_);
		} else if ("Village".equals(p_193414_2_) && this.villageGenerator != null) {
			return this.aeroVillages.isInsideStructure(p_193414_3_) || this.villageGenerator.isInsideStructure(p_193414_3_);
		} else if ("Mineshaft".equals(p_193414_2_) && this.mineshaftGenerator != null) {
			return this.mineshaftGenerator.isInsideStructure(p_193414_3_);
		} else if ("Pillager_Outpost".equals(p_193414_2_)) {
			return this.aeroPillagerOutposts.isInsideStructure(p_193414_3_);
		} else if ("Ancient_City".equals(p_193414_2_)) {
			return this.aeroAncientCities.isInsideStructure(p_193414_3_);
		} else if ("Shipwreck".equals(p_193414_2_)) {
			return this.aeroShipwrecks.isInsideStructure(p_193414_3_);
		} else if ("Ocean_Ruin".equals(p_193414_2_)) {
			return this.aeroOceanRuins.isInsideStructure(p_193414_3_);
		} else if ("Buried_Treasure".equals(p_193414_2_)) {
			return this.aeroBuriedTreasure.isInsideStructure(p_193414_3_);
		} else if ("Ruined_Portal".equals(p_193414_2_)) {
			return this.aeroRuinedPortals.isInsideStructure(p_193414_3_);
		} else if ("Trail_Ruins".equals(p_193414_2_)) {
			return this.aeroTrailRuins.isInsideStructure(p_193414_3_);
		} else {
			return "Temple".equals(p_193414_2_) && this.scatteredFeatureGenerator != null
					? this.scatteredFeatureGenerator.isInsideStructure(p_193414_3_)
					: false;
		}
	}

	@Nullable
	public BlockPos getStrongholdGen(World worldIn, String structureName, BlockPos position, boolean p_180513_4_) {
		if (!this.mapFeaturesEnabled) {
			return null;
		} else if ("Stronghold".equals(structureName) && this.strongholdGenerator != null) {
			return this.strongholdGenerator.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else if ("Mansion".equals(structureName) && this.field_191060_C != null) {
			return this.field_191060_C.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else if ("Monument".equals(structureName) && this.oceanMonumentGenerator != null) {
			return this.oceanMonumentGenerator.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else if ("Village".equals(structureName) && this.villageGenerator != null) {
			return this.aeroVillages.getClosestStrongholdPos(worldIn, position, p_180513_4_); // (1.20's villages)
		} else if ("Mineshaft".equals(structureName) && this.mineshaftGenerator != null) {
			return this.mineshaftGenerator.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else if ("Pillager_Outpost".equals(structureName)) {
			return this.aeroPillagerOutposts.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else if ("Ancient_City".equals(structureName)) {
			return this.aeroAncientCities.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else if ("Shipwreck".equals(structureName)) {
			return this.aeroShipwrecks.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else if ("Ocean_Ruin".equals(structureName)) {
			return this.aeroOceanRuins.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else if ("Buried_Treasure".equals(structureName)) {
			return this.aeroBuriedTreasure.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else if ("Ruined_Portal".equals(structureName)) {
			return this.aeroRuinedPortals.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else if ("Trail_Ruins".equals(structureName)) {
			return this.aeroTrailRuins.getClosestStrongholdPos(worldIn, position, p_180513_4_);
		} else {
			return "Temple".equals(structureName) && this.scatteredFeatureGenerator != null
					? this.scatteredFeatureGenerator.getClosestStrongholdPos(worldIn, position, p_180513_4_)
					: null;
		}
	}

	public void recreateStructures(Chunk chunkIn, int x, int z) {
		if (this.mapFeaturesEnabled) {
			if (this.settings.useMineShafts) {
				this.mineshaftGenerator.generate(this.worldObj, x, z, (ChunkPrimer) null);
			}

			if (this.settings.useVillages) {
				this.villageGenerator.generate(this.worldObj, x, z, (ChunkPrimer) null);
			}

			if (this.settings.useStrongholds) {
				this.strongholdGenerator.generate(this.worldObj, x, z, (ChunkPrimer) null);
			}

			if (this.settings.useTemples) {
				this.scatteredFeatureGenerator.generate(this.worldObj, x, z, (ChunkPrimer) null);
			}

			if (this.settings.useMonuments) {
				this.oceanMonumentGenerator.generate(this.worldObj, x, z, (ChunkPrimer) null);
			}

			if (this.settings.field_191077_z) {
				this.field_191060_C.generate(this.worldObj, x, z, (ChunkPrimer) null);
			}

			this.aeroShipwrecks.generate(this.worldObj, x, z, (ChunkPrimer) null);
			this.aeroAncientCities.generate(this.worldObj, x, z, (ChunkPrimer) null);
			this.aeroRuinedPortals.generate(this.worldObj, x, z, (ChunkPrimer) null);
			this.aeroTrailRuins.generate(this.worldObj, x, z, (ChunkPrimer) null);
			this.aeroOceanRuins.generate(this.worldObj, x, z, (ChunkPrimer) null);
			this.aeroBuriedTreasure.generate(this.worldObj, x, z, (ChunkPrimer) null);

			if (this.settings.useVillages) {
				this.aeroPillagerOutposts.generate(this.worldObj, x, z, (ChunkPrimer) null);
				this.aeroVillages.generate(this.worldObj, x, z, (ChunkPrimer) null);
			}
		}
	}
	
	public Chunk getLoadedChunk(int var1, int var2) {
		/**+
		 * Will return back a chunk, if it doesn't exist and its not a
		 * MP client it will generates all the blocks for the specified
		 * chunk from the map seed and chunk seed
		 */
		return provideChunk(var1, var2);
	}

	/** Aero Client (1.20's CatSpawner): is this in a witch hut? */
	public boolean aeroIsSwampHut(BlockPos pos) {
		return this.mapFeaturesEnabled && this.scatteredFeatureGenerator.isSwampHut(pos);
	}
}
