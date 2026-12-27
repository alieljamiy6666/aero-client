package net.minecraft.world.gen;

import java.util.List;
import net.lax1dude.eaglercraft.EaglercraftRandom;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.state.pattern.BlockMatcher;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.feature.WorldGenBush;
import net.minecraft.world.gen.feature.WorldGenFire;
import net.minecraft.world.gen.feature.WorldGenGlowStone1;
import net.minecraft.world.gen.feature.WorldGenGlowStone2;
import net.minecraft.world.gen.feature.WorldGenHellLava;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraft.world.gen.feature.WorldGenerator;
import net.minecraft.world.gen.structure.MapGenNetherBridge;

public class ChunkGeneratorHell implements IChunkGenerator {
	protected static final IBlockState AIR = Blocks.AIR.getDefaultState();
	protected static final IBlockState NETHERRACK = Blocks.NETHERRACK.getDefaultState();
	protected static final IBlockState BEDROCK = Blocks.BEDROCK.getDefaultState();
	protected static final IBlockState LAVA = Blocks.LAVA.getDefaultState();
	protected static final IBlockState GRAVEL = Blocks.GRAVEL.getDefaultState();
	protected static final IBlockState SOUL_SAND = Blocks.SOUL_SAND.getDefaultState();
	private final World world;
	private final boolean generateStructures;
	private final EaglercraftRandom rand;

	/**
	 * Holds the noise used to determine whether slowsand can be generated at a
	 * location
	 */
	private double[] slowsandNoise = new double[256];
	private double[] gravelNoise = new double[256];
	private double[] depthBuffer = new double[256];
	private double[] buffer;
	private final NoiseGeneratorOctaves lperlinNoise1;
	private final NoiseGeneratorOctaves lperlinNoise2;
	private final NoiseGeneratorOctaves perlinNoise1;

	/** Determines whether slowsand or gravel can be generated at a location */
	private final NoiseGeneratorOctaves slowsandGravelNoiseGen;

	/**
	 * Determines whether something other than nettherack can be generated at a
	 * location
	 */
	private final NoiseGeneratorOctaves netherrackExculsivityNoiseGen;
	public final NoiseGeneratorOctaves scaleNoise;
	public final NoiseGeneratorOctaves depthNoise;
	private final WorldGenFire fireFeature = new WorldGenFire();
	private final WorldGenGlowStone1 lightGemGen = new WorldGenGlowStone1();
	private final WorldGenGlowStone2 hellPortalGen = new WorldGenGlowStone2();
	private final WorldGenerator quartzGen = new WorldGenMinable(Blocks.QUARTZ_ORE.getDefaultState(), 14,
			BlockMatcher.forBlock(Blocks.NETHERRACK));
	private final WorldGenerator magmaGen = new WorldGenMinable(Blocks.MAGMA.getDefaultState(), 33,
			BlockMatcher.forBlock(Blocks.NETHERRACK));
	// Aero Client: ancient debris veins (3 and 2 blocks) that replace netherrack
	private final WorldGenerator ancientDebrisLargeGen = new WorldGenMinable(Blocks.ANCIENT_DEBRIS.getDefaultState(), 3,
			BlockMatcher.forBlock(Blocks.NETHERRACK));
	private final WorldGenerator ancientDebrisSmallGen = new WorldGenMinable(Blocks.ANCIENT_DEBRIS.getDefaultState(), 2,
			BlockMatcher.forBlock(Blocks.NETHERRACK));
	private final WorldGenHellLava lavaTrapGen = new WorldGenHellLava(Blocks.FLOWING_LAVA, true);
	private final WorldGenHellLava hellSpringGen = new WorldGenHellLava(Blocks.FLOWING_LAVA, false);
	private final WorldGenBush brownMushroomFeature = new WorldGenBush(Blocks.BROWN_MUSHROOM);
	private final WorldGenBush redMushroomFeature = new WorldGenBush(Blocks.RED_MUSHROOM);
	private final MapGenNetherBridge genNetherBridge;
	/** Aero Client: the Nether's ruined portals (for tests). */
	/** Aero Client (Minecraft 1.20 batch 17): the generator of a 1.20 structure, for /place structure (null: none here). */
	@javax.annotation.Nullable
	public net.minecraft.world.gen.structure.MapGenStructure aeroStructure(String id) {
		switch (id) {
		case "fortress":
			return this.genNetherBridge;
		case "bastion_remnant":
			return this.genBastion;
		case "ruined_portal_nether":
			return this.genRuinedPortals;
		default:
			return null;
		}
	}

	public net.minecraft.world.gen.structure.MapGenRuinedPortal aeroRuinedPortals() {
		return this.genRuinedPortals;
	}

	/** Aero Client (Minecraft 1.20): bastion remnants. */
	private final net.minecraft.world.gen.structure.MapGenBastion genBastion;
	/** Aero Client (Minecraft 1.20 batch 14): the Nether's ruined portals. */
	private final net.minecraft.world.gen.structure.MapGenRuinedPortal genRuinedPortals;
	private final MapGenBase genNetherCaves;
	/** Aero Client (Minecraft 1.20): the surface noises of the 1.20 Nether biomes. */
	private final NoiseGeneratorPerlin selectorNoise, patchNoise, netherrackNoise, wartNoise, surfaceDepthNoise;
	double[] pnr;
	double[] ar;
	double[] br;
	double[] noiseData4;
	double[] dr;

	public ChunkGeneratorHell(World worldIn, boolean p_i45637_2_, long seed) {
		this.world = worldIn;
		this.generateStructures = p_i45637_2_;
		boolean scramble = !worldIn.getWorldInfo().isOldEaglercraftRandom();
		this.rand = new EaglercraftRandom(seed, scramble);
		this.genNetherBridge = new MapGenNetherBridge(scramble);
		this.genBastion = new net.minecraft.world.gen.structure.MapGenBastion(scramble);
		this.genRuinedPortals = new net.minecraft.world.gen.structure.MapGenRuinedPortal(scramble, true,
				this::aeroNoiseChunk);
		this.genNetherCaves = new MapGenCavesHell(scramble);
		this.lperlinNoise1 = new NoiseGeneratorOctaves(this.rand, 16);
		this.lperlinNoise2 = new NoiseGeneratorOctaves(this.rand, 16);
		this.perlinNoise1 = new NoiseGeneratorOctaves(this.rand, 8);
		this.slowsandGravelNoiseGen = new NoiseGeneratorOctaves(this.rand, 4);
		this.netherrackExculsivityNoiseGen = new NoiseGeneratorOctaves(this.rand, 4);
		this.scaleNoise = new NoiseGeneratorOctaves(this.rand, 10);
		this.depthNoise = new NoiseGeneratorOctaves(this.rand, 16);
		worldIn.setSeaLevel(63);
		EaglercraftRandom r120 = new EaglercraftRandom(seed ^ 0x53757266L);
		this.selectorNoise = new NoiseGeneratorPerlin(r120, 1);
		this.patchNoise = new NoiseGeneratorPerlin(r120, 1);
		this.netherrackNoise = new NoiseGeneratorPerlin(r120, 1);
		this.wartNoise = new NoiseGeneratorPerlin(r120, 1);
		this.surfaceDepthNoise = new NoiseGeneratorPerlin(r120, 1);
	}

	/**
	 * Aero Client (Minecraft 1.20): the ground of the new Nether biomes, from
	 * 1.20's Nether surface rules. Basalt deltas: basalt and blackstone (and
	 * gravel near the lava sea); soul sand valleys: soul sand and soul soil;
	 * crimson and warped forests: nylium on top of the netherrack (some wart
	 * blocks). The wastes keep 1.12's ground.
	 */
	private void buildBiomeSurfaces(int cx, int cz, ChunkPrimer primer, Biome[] biomes) {
		IBlockState basalt = net.minecraft.block.AeroBlocks.BASALT.getDefaultState();
		IBlockState blackstone = net.minecraft.block.AeroBlocks.BLACKSTONE.getDefaultState();
		IBlockState soulSoil = net.minecraft.block.AeroBlocks.SOUL_SOIL.getDefaultState();
		int[] ceilingDepth = new int[128];

		for (int lz = 0; lz < 16; ++lz) {
			for (int lx = 0; lx < 16; ++lx) {
				net.minecraft.world.biome.BiomeNether120.Kind kind = net.minecraft.world.biome.BiomeNether120
						.kindOf(biomes[lz * 16 + lx]);

				if (kind == net.minecraft.world.biome.BiomeNether120.Kind.NETHER_WASTES) {
					continue;
				}

				int x = cx * 16 + lx, z = cz * 16 + lz;
				boolean selector = this.selectorNoise.getValue((double) x / 16.0D, (double) z / 16.0D) >= 0.0D;
				boolean patch = this.patchNoise.getValue((double) x / 32.0D, (double) z / 32.0D) > -0.012D;
				boolean netherrack = this.netherrackNoise.getValue((double) x / 8.0D, (double) z / 8.0D) >= 0.4D;
				boolean wart = this.wartNoise.getValue((double) x / 8.0D, (double) z / 8.0D) >= 0.75D;
				int depth = 3 + (int) (this.surfaceDepthNoise.getValue((double) x / 64.0D, (double) z / 64.0D) * 2.75D
						+ this.rand.nextDouble() * 0.25D);

				// solid blocks counted up from the last air below (for ceilings)
				int run = 0;

				for (int y = 0; y < 128; ++y) {
					IBlockState s = primer.getBlockState(lx, y, lz);
					boolean solid = s.getMaterial() != Material.AIR && s.getMaterial() != Material.LAVA;
					run = solid ? run + 1 : 0;
					ceilingDepth[y] = solid ? run - 1 : -1;
				}

				for (int y = 127, floor = -1; y > 0; --y) {
					IBlockState s = primer.getBlockState(lx, y, lz);
					Block b = s.getBlock();

					if (s.getMaterial() == Material.AIR || s.getMaterial() == Material.LAVA) {
						floor = -1;
						continue;
					}

					++floor;

					if (b != Blocks.NETHERRACK && b != Blocks.SOUL_SAND && b != Blocks.GRAVEL) {
						continue;
					}

					// 1.12's soul sand and gravel shores belong to the wastes only
					IBlockState rock = b == Blocks.NETHERRACK ? s : NETHERRACK;
					IBlockState out = rock;
					boolean gravelBand = patch && y >= 30 && y < 35 + floor;

					switch (kind) {
					case BASALT_DELTAS:
						if (ceilingDepth[y] >= 0 && ceilingDepth[y] <= depth) {
							out = basalt;
						} else if (floor <= depth) {
							out = gravelBand ? GRAVEL : selector ? basalt : blackstone;
						}

						break;
					case SOUL_SAND_VALLEY:
						if (ceilingDepth[y] >= 0 && ceilingDepth[y] <= depth) {
							out = selector ? SOUL_SAND : soulSoil;
						} else if (floor <= depth) {
							out = gravelBand ? GRAVEL : selector ? SOUL_SAND : soulSoil;
						}

						break;
					default:
						if (floor == 0 && y >= 31 && !netherrack) {
							boolean warped = kind == net.minecraft.world.biome.BiomeNether120.Kind.WARPED_FOREST;
							out = (wart ? (warped ? net.minecraft.block.AeroBlocks.WARPED_WART_BLOCK : Blocks.NETHER_WART_BLOCK)
									: (warped ? net.minecraft.block.AeroBlocks.WARPED_NYLIUM
											: net.minecraft.block.AeroBlocks.CRIMSON_NYLIUM)).getDefaultState();
						}

						break;
					}

					if (out != s) {
						primer.setBlockState(lx, y, lz, out);
					}
				}
			}
		}
	}

	/**
	 * Aero Client (1.20's noise column): chunk (x, z)'s bare Nether -
	 * netherrack, lava and air - before its surface, caves and structures.
	 */
	public ChunkPrimer aeroNoiseChunk(int x, int z) {
		ChunkPrimer primer = new ChunkPrimer();
		this.prepareHeights(x, z, primer);
		return primer;
	}

	public void prepareHeights(int p_185936_1_, int p_185936_2_, ChunkPrimer primer) {
		int i = 4;
		int j = this.world.getSeaLevel() / 2 + 1;
		int k = 5;
		int l = 17;
		int i1 = 5;
		this.buffer = this.getHeights(this.buffer, p_185936_1_ * 4, 0, p_185936_2_ * 4, 5, 17, 5);

		for (int j1 = 0; j1 < 4; ++j1) {
			for (int k1 = 0; k1 < 4; ++k1) {
				for (int l1 = 0; l1 < 16; ++l1) {
					double d0 = 0.125D;
					double d1 = this.buffer[((j1 + 0) * 5 + k1 + 0) * 17 + l1 + 0];
					double d2 = this.buffer[((j1 + 0) * 5 + k1 + 1) * 17 + l1 + 0];
					double d3 = this.buffer[((j1 + 1) * 5 + k1 + 0) * 17 + l1 + 0];
					double d4 = this.buffer[((j1 + 1) * 5 + k1 + 1) * 17 + l1 + 0];
					double d5 = (this.buffer[((j1 + 0) * 5 + k1 + 0) * 17 + l1 + 1] - d1) * 0.125D;
					double d6 = (this.buffer[((j1 + 0) * 5 + k1 + 1) * 17 + l1 + 1] - d2) * 0.125D;
					double d7 = (this.buffer[((j1 + 1) * 5 + k1 + 0) * 17 + l1 + 1] - d3) * 0.125D;
					double d8 = (this.buffer[((j1 + 1) * 5 + k1 + 1) * 17 + l1 + 1] - d4) * 0.125D;

					for (int i2 = 0; i2 < 8; ++i2) {
						double d9 = 0.25D;
						double d10 = d1;
						double d11 = d2;
						double d12 = (d3 - d1) * 0.25D;
						double d13 = (d4 - d2) * 0.25D;

						for (int j2 = 0; j2 < 4; ++j2) {
							double d14 = 0.25D;
							double d15 = d10;
							double d16 = (d11 - d10) * 0.25D;

							for (int k2 = 0; k2 < 4; ++k2) {
								IBlockState iblockstate = null;

								if (l1 * 8 + i2 < j) {
									iblockstate = LAVA;
								}

								if (d15 > 0.0D) {
									iblockstate = NETHERRACK;
								}

								int l2 = j2 + j1 * 4;
								int i3 = i2 + l1 * 8;
								int j3 = k2 + k1 * 4;
								primer.setBlockState(l2, i3, j3, iblockstate);
								d15 += d16;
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

	public void buildSurfaces(int p_185937_1_, int p_185937_2_, ChunkPrimer primer) {
		int i = this.world.getSeaLevel() + 1;
		double d0 = 0.03125D;
		this.slowsandNoise = this.slowsandGravelNoiseGen.generateNoiseOctaves(this.slowsandNoise, p_185937_1_ * 16,
				p_185937_2_ * 16, 0, 16, 16, 1, 0.03125D, 0.03125D, 1.0D);
		this.gravelNoise = this.slowsandGravelNoiseGen.generateNoiseOctaves(this.gravelNoise, p_185937_1_ * 16, 109,
				p_185937_2_ * 16, 16, 1, 16, 0.03125D, 1.0D, 0.03125D);
		this.depthBuffer = this.netherrackExculsivityNoiseGen.generateNoiseOctaves(this.depthBuffer, p_185937_1_ * 16,
				p_185937_2_ * 16, 0, 16, 16, 1, 0.0625D, 0.0625D, 0.0625D);

		for (int j = 0; j < 16; ++j) {
			for (int k = 0; k < 16; ++k) {
				boolean flag = this.slowsandNoise[j + k * 16] + this.rand.nextDouble() * 0.2D > 0.0D;
				boolean flag1 = this.gravelNoise[j + k * 16] + this.rand.nextDouble() * 0.2D > 0.0D;
				int l = (int) (this.depthBuffer[j + k * 16] / 3.0D + 3.0D + this.rand.nextDouble() * 0.25D);
				int i1 = -1;
				IBlockState iblockstate = NETHERRACK;
				IBlockState iblockstate1 = NETHERRACK;

				for (int j1 = 127; j1 >= 0; --j1) {
					if (j1 < 127 - this.rand.nextInt(5) && j1 > this.rand.nextInt(5)) {
						IBlockState iblockstate2 = primer.getBlockState(k, j1, j);

						if (iblockstate2.getBlock() != null && iblockstate2.getMaterial() != Material.AIR) {
							if (iblockstate2.getBlock() == Blocks.NETHERRACK) {
								if (i1 == -1) {
									if (l <= 0) {
										iblockstate = AIR;
										iblockstate1 = NETHERRACK;
									} else if (j1 >= i - 4 && j1 <= i + 1) {
										iblockstate = NETHERRACK;
										iblockstate1 = NETHERRACK;

										if (flag1) {
											iblockstate = GRAVEL;
											iblockstate1 = NETHERRACK;
										}

										if (flag) {
											iblockstate = SOUL_SAND;
											iblockstate1 = SOUL_SAND;
										}
									}

									if (j1 < i && (iblockstate == null || iblockstate.getMaterial() == Material.AIR)) {
										iblockstate = LAVA;
									}

									i1 = l;

									if (j1 >= i - 1) {
										primer.setBlockState(k, j1, j, iblockstate);
									} else {
										primer.setBlockState(k, j1, j, iblockstate1);
									}
								} else if (i1 > 0) {
									--i1;
									primer.setBlockState(k, j1, j, iblockstate1);
								}
							}
						} else {
							i1 = -1;
						}
					} else {
						primer.setBlockState(k, j1, j, BEDROCK);
					}
				}
			}
		}
	}

	public Chunk provideChunk(int x, int z) {
		this.rand.setSeed((long) x * 341873128712L + (long) z * 132897987541L);
		ChunkPrimer chunkprimer = new ChunkPrimer();
		this.prepareHeights(x, z, chunkprimer);
		this.buildSurfaces(x, z, chunkprimer);
		Biome[] abiome = this.world.getBiomeProvider().getBiomes((Biome[]) null, x * 16, z * 16, 16, 16);
		if (!testMakeOldChunks) {
			this.buildBiomeSurfaces(x, z, chunkprimer, abiome);
		}

		this.genNetherCaves.generate(this.world, x, z, chunkprimer);

		if (this.generateStructures) {
			this.genNetherBridge.generate(this.world, x, z, chunkprimer);
			this.genBastion.generate(this.world, x, z, chunkprimer);
			this.genRuinedPortals.generate(this.world, x, z, chunkprimer);
		}

		Chunk chunk = new Chunk(this.world, chunkprimer, x, z);
		byte[] abyte = chunk.getBiomeArray();

		for (int i = 0; i < abyte.length; ++i) {
			abyte[i] = (byte) (testMakeOldChunks ? 8 : Biome.getIdForBiome(abiome[i]));
		}

		chunk.aeroNether120 = testMakeOldChunks ? (byte) 0 : (byte) 2;
		chunk.resetRelightChecks();
		return chunk;
	}

	private double[] getHeights(double[] p_185938_1_, int p_185938_2_, int p_185938_3_, int p_185938_4_,
			int p_185938_5_, int p_185938_6_, int p_185938_7_) {
		if (p_185938_1_ == null) {
			p_185938_1_ = new double[p_185938_5_ * p_185938_6_ * p_185938_7_];
		}

		double d0 = 684.412D;
		double d1 = 2053.236D;
		this.noiseData4 = this.scaleNoise.generateNoiseOctaves(this.noiseData4, p_185938_2_, p_185938_3_, p_185938_4_,
				p_185938_5_, 1, p_185938_7_, 1.0D, 0.0D, 1.0D);
		this.dr = this.depthNoise.generateNoiseOctaves(this.dr, p_185938_2_, p_185938_3_, p_185938_4_, p_185938_5_, 1,
				p_185938_7_, 100.0D, 0.0D, 100.0D);
		this.pnr = this.perlinNoise1.generateNoiseOctaves(this.pnr, p_185938_2_, p_185938_3_, p_185938_4_, p_185938_5_,
				p_185938_6_, p_185938_7_, 8.555150000000001D, 34.2206D, 8.555150000000001D);
		this.ar = this.lperlinNoise1.generateNoiseOctaves(this.ar, p_185938_2_, p_185938_3_, p_185938_4_, p_185938_5_,
				p_185938_6_, p_185938_7_, 684.412D, 2053.236D, 684.412D);
		this.br = this.lperlinNoise2.generateNoiseOctaves(this.br, p_185938_2_, p_185938_3_, p_185938_4_, p_185938_5_,
				p_185938_6_, p_185938_7_, 684.412D, 2053.236D, 684.412D);
		int i = 0;
		double[] adouble = new double[p_185938_6_];

		for (int j = 0; j < p_185938_6_; ++j) {
			adouble[j] = Math.cos((double) j * Math.PI * 6.0D / (double) p_185938_6_) * 2.0D;
			double d2 = (double) j;

			if (j > p_185938_6_ / 2) {
				d2 = (double) (p_185938_6_ - 1 - j);
			}

			if (d2 < 4.0D) {
				d2 = 4.0D - d2;
				adouble[j] -= d2 * d2 * d2 * 10.0D;
			}
		}

		for (int l = 0; l < p_185938_5_; ++l) {
			for (int i1 = 0; i1 < p_185938_7_; ++i1) {
				double d3 = 0.0D;

				for (int k = 0; k < p_185938_6_; ++k) {
					double d4 = adouble[k];
					double d5 = this.ar[i] / 512.0D;
					double d6 = this.br[i] / 512.0D;
					double d7 = (this.pnr[i] / 10.0D + 1.0D) / 2.0D;
					double d8;

					if (d7 < 0.0D) {
						d8 = d5;
					} else if (d7 > 1.0D) {
						d8 = d6;
					} else {
						d8 = d5 + (d6 - d5) * d7;
					}

					d8 = d8 - d4;

					if (k > p_185938_6_ - 4) {
						double d9 = (double) ((float) (k - (p_185938_6_ - 4)) / 3.0F);
						d8 = d8 * (1.0D - d9) + -10.0D * d9;
					}

					if ((double) k < 0.0D) {
						double d10 = (0.0D - (double) k) / 4.0D;
						d10 = MathHelper.clamp(d10, 0.0D, 1.0D);
						d8 = d8 * (1.0D - d10) + -10.0D * d10;
					}

					p_185938_1_[i] = d8;
					++i;
				}
			}
		}

		return p_185938_1_;
	}

	public void populate(int x, int z) {
		BlockFalling.fallInstantly = true;
		int i = x * 16;
		int j = z * 16;
		BlockPos blockpos = new BlockPos(i, 0, j);
		Biome biome = this.world.getBiome(blockpos.add(16, 0, 16));
		ChunkPos chunkpos = new ChunkPos(x, z);
		this.genNetherBridge.generateStructure(this.world, this.rand, chunkpos);

		if (this.generateStructures) {
			this.genBastion.generateStructure(this.world, this.rand, chunkpos);
			this.genRuinedPortals.generateStructure(this.world, new net.lax1dude.eaglercraft.EaglercraftRandom(
					this.world.getSeed() ^ ((long) x * 0x27d4eb2dL + (long) z * 0x165667b1L) ^ 0x7275696eL), chunkpos);
		}

		for (int k = 0; k < 8; ++k) {
			this.hellSpringGen.generate(this.world, this.rand,
					blockpos.add(this.rand.nextInt(16) + 8, this.rand.nextInt(120) + 4, this.rand.nextInt(16) + 8));
		}

		for (int i1 = 0; i1 < this.rand.nextInt(this.rand.nextInt(10) + 1) + 1; ++i1) {
			this.fireFeature.generate(this.world, this.rand,
					blockpos.add(this.rand.nextInt(16) + 8, this.rand.nextInt(120) + 4, this.rand.nextInt(16) + 8));
		}

		for (int j1 = 0; j1 < this.rand.nextInt(this.rand.nextInt(10) + 1); ++j1) {
			this.lightGemGen.generate(this.world, this.rand,
					blockpos.add(this.rand.nextInt(16) + 8, this.rand.nextInt(120) + 4, this.rand.nextInt(16) + 8));
		}

		for (int k1 = 0; k1 < 10; ++k1) {
			this.hellPortalGen.generate(this.world, this.rand,
					blockpos.add(this.rand.nextInt(16) + 8, this.rand.nextInt(128), this.rand.nextInt(16) + 8));
		}

		net.minecraft.world.biome.BiomeNether120.Kind kind = net.minecraft.world.biome.BiomeNether120.kindOf(biome);
		// 1.20: Nether mushrooms in the wastes and the deltas, a few in the forests, none in soul sand valleys
		boolean mushrooms = kind == net.minecraft.world.biome.BiomeNether120.Kind.NETHER_WASTES
				|| kind == net.minecraft.world.biome.BiomeNether120.Kind.BASALT_DELTAS
				|| (kind != net.minecraft.world.biome.BiomeNether120.Kind.SOUL_SAND_VALLEY && this.rand.nextInt(4) == 0);

		if (this.rand.nextBoolean() && mushrooms) {
			this.brownMushroomFeature.generate(this.world, this.rand,
					blockpos.add(this.rand.nextInt(16) + 8, this.rand.nextInt(128), this.rand.nextInt(16) + 8));
		}

		if (this.rand.nextBoolean() && mushrooms) {
			this.redMushroomFeature.generate(this.world, this.rand,
					blockpos.add(this.rand.nextInt(16) + 8, this.rand.nextInt(128), this.rand.nextInt(16) + 8));
		}

		for (int l1 = 0; l1 < 16; ++l1) {
			this.quartzGen.generate(this.world, this.rand,
					blockpos.add(this.rand.nextInt(16), this.rand.nextInt(108) + 10, this.rand.nextInt(16)));
		}

		int i2 = this.world.getSeaLevel() / 2 + 1;

		for (int l = 0; l < 4; ++l) {
			this.magmaGen.generate(this.world, this.rand,
					blockpos.add(this.rand.nextInt(16), i2 - 5 + this.rand.nextInt(10), this.rand.nextInt(16)));
		}

		for (int j2 = 0; j2 < 16; ++j2) {
			this.lavaTrapGen.generate(this.world, this.rand,
					blockpos.add(this.rand.nextInt(16), this.rand.nextInt(108) + 10, this.rand.nextInt(16)));
		}

		biome.decorate(this.world, this.rand, new BlockPos(i, 0, j));

		if (!testMakeOldChunks) {
			this.decorate120(kind, blockpos.add(8, 0, 8));
		}

		// Aero Client: ancient debris between Y=8 and Y=22. Generated last, so every
		// vanilla Nether feature still generates exactly as before for the same seed.
		this.ancientDebrisLargeGen.generate(this.world, this.rand,
				blockpos.add(this.rand.nextInt(16), 8 + this.rand.nextInt(15), this.rand.nextInt(16)));
		this.ancientDebrisSmallGen.generate(this.world, this.rand,
				blockpos.add(this.rand.nextInt(16), 8 + this.rand.nextInt(15), this.rand.nextInt(16)));
		BlockFalling.fallInstantly = false;
	}

	/** For the in-game tests: make chunks like the Nether before 1.20 (one biome, old ground). */
	public static boolean testMakeOldChunks;

	/**
	 * A chunk where players spent this long (an hour) keeps its blocks when it
	 * gets its 1.20 biomes: it's probably someone's base.
	 */
	public static final long LIVED_IN = 72000L;

	/**
	 * Aero Client (Minecraft 1.20): gives a Nether chunk saved before the 1.20
	 * biomes its biomes and their ground, so old and new parts of the Nether
	 * meet without a sharp edge. Its plants and other features come in
	 * {@link #decorateOldChunk} once its neighbours are loaded too. Chunks
	 * players lived in only get the biomes (their blocks stay as they are).
	 */
	public void upgradeOldChunk(Chunk chunk) {
		int x = chunk.xPosition, z = chunk.zPosition;
		Biome[] biomes = this.world.getBiomeProvider().getBiomes((Biome[]) null, x * 16, z * 16, 16, 16);
		byte[] ids = chunk.getBiomeArray();

		for (int i = 0; i < ids.length; ++i) {
			ids[i] = (byte) Biome.getIdForBiome(biomes[i]);
		}

		chunk.aeroNether120 = 2;
		chunk.setChunkModified();

		if (chunk.getInhabitedTime() >= LIVED_IN) {
			return;
		}

		net.minecraft.world.chunk.storage.ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
		ChunkPrimer primer = new ChunkPrimer();

		for (int sy = 0; sy < 8; ++sy) {
			net.minecraft.world.chunk.storage.ExtendedBlockStorage st = sections[sy];

			if (st == Chunk.NULL_BLOCK_STORAGE) {
				continue;
			}

			for (int ly = 0; ly < 16; ++ly) {
				for (int lz = 0; lz < 16; ++lz) {
					for (int lx = 0; lx < 16; ++lx) {
						primer.setBlockState(lx, sy * 16 + ly, lz, st.get(lx, ly, lz));
					}
				}
			}
		}

		this.rand.setSeed((long) x * 341873128712L + (long) z * 132897987541L);
		this.buildBiomeSurfaces(x, z, primer, biomes);

		for (int sy = 0; sy < 8; ++sy) {
			net.minecraft.world.chunk.storage.ExtendedBlockStorage st = sections[sy];

			if (st == Chunk.NULL_BLOCK_STORAGE) {
				continue;
			}

			for (int ly = 0; ly < 16; ++ly) {
				for (int lz = 0; lz < 16; ++lz) {
					for (int lx = 0; lx < 16; ++lx) {
						IBlockState now = primer.getBlockState(lx, sy * 16 + ly, lz);
						IBlockState was = st.get(lx, ly, lz);

						if (now.getBlock() != was.getBlock()) {
							st.set(lx, ly, lz, now);
						}
					}
				}
			}
		}

		chunk.aeroNether120 = 1;
	}

	/**
	 * Whether a chunk without the 1.20 mark already has the 1.20 Nether: one
	 * made by the first version with the 1.20 biomes (it has their biomes, or
	 * nether gold ore or blackstone, which only the 1.20 Nether has).
	 */
	public static boolean isAlready120(Chunk chunk) {
		for (byte id : chunk.getBiomeArray()) {
			if ((id & 255) >= 170 && (id & 255) <= 173) {
				return true;
			}
		}

		Block gold = net.minecraft.block.AeroBlocks.NETHER_GOLD_ORE, blackstone = net.minecraft.block.AeroBlocks.BLACKSTONE;

		for (net.minecraft.world.chunk.storage.ExtendedBlockStorage st : chunk.getBlockStorageArray()) {
			if (st == Chunk.NULL_BLOCK_STORAGE) {
				continue;
			}

			for (int y = 0; y < 16; ++y) {
				for (int z = 0; z < 16; ++z) {
					for (int x = 0; x < 16; ++x) {
						Block b = st.get(x, y, z).getBlock();

						if (b == gold || b == blackstone) {
							return true;
						}
					}
				}
			}
		}

		return false;
	}

	/** The 1.20 plants and features of an old chunk given its biomes by {@link #upgradeOldChunk}. */
	public void decorateOldChunk(int x, int z) {
		BlockFalling.fallInstantly = true;
		this.rand.setSeed(this.world.getSeed() ^ ((long) x * 341873128712L + (long) z * 132897987541L) ^ 0x4E657468L);
		Biome biome = this.world.getBiome(new BlockPos(x * 16 + 16, 0, z * 16 + 16));
		this.decorate120(net.minecraft.world.biome.BiomeNether120.kindOf(biome), new BlockPos(x * 16 + 8, 0, z * 16 + 8));
		BlockFalling.fallInstantly = false;
	}

	/**
	 * Aero Client (Minecraft 1.20): the features 1.12's Nether doesn't have, by
	 * biome (1.20's biome feature lists): soul fire, gold ore, gravel and
	 * blackstone veins everywhere; fungi, vines and roots in the forests; basalt
	 * pillars, soul sand and fossils in the soul sand valleys; lava deltas,
	 * basalt columns and blobs in the basalt deltas.
	 */
	private void decorate120(net.minecraft.world.biome.BiomeNether120.Kind kind, BlockPos base) {
		World w = this.world;
		EaglercraftRandom r = this.rand;
		IBlockState goldOre = net.minecraft.block.AeroBlocks.NETHER_GOLD_ORE.getDefaultState();
		IBlockState blackstone = net.minecraft.block.AeroBlocks.BLACKSTONE.getDefaultState();
		boolean deltas = kind == net.minecraft.world.biome.BiomeNether120.Kind.BASALT_DELTAS;

		// soul fire patches on soul sand / soul soil (not in crimson forests)
		if (kind != net.minecraft.world.biome.BiomeNether120.Kind.CRIMSON_FOREST) {
			for (int n = r.nextInt(r.nextInt(10) + 1) + 1, k = 0; k < n; ++k) {
				BlockPos p = base.add(r.nextInt(16), 4 + r.nextInt(120), r.nextInt(16));

				for (int t = 0; t < 64; ++t) {
					BlockPos q = p.add(r.nextInt(8) - r.nextInt(8), r.nextInt(4) - r.nextInt(4), r.nextInt(8) - r.nextInt(8));

					if (w.isAirBlock(q) && net.minecraft.block.BlockSoulFire.isSoulBase(w.getBlockState(q.down()).getBlock())) {
						w.setBlockState(q, net.minecraft.block.AeroBlocks.SOUL_FIRE.getDefaultState(), 2);
					}
				}
			}
		}

		for (int k = 0; k < (deltas ? 20 : 10); ++k) {
			net.minecraft.world.gen.feature.WorldGenNether120.ore(w, r, base.add(r.nextInt(16), 10 + r.nextInt(108), r.nextInt(16)), goldOre, 10);
		}

		if (!deltas) {
			for (int k = 0; k < 2; ++k) {
				net.minecraft.world.gen.feature.WorldGenNether120.ore(w, r, base.add(r.nextInt(16), 5 + r.nextInt(37), r.nextInt(16)), GRAVEL, 33);
				net.minecraft.world.gen.feature.WorldGenNether120.ore(w, r, base.add(r.nextInt(16), 5 + r.nextInt(27), r.nextInt(16)), blackstone, 33);
			}
		}

		switch (kind) {
		case CRIMSON_FOREST:
		case WARPED_FOREST: {
			boolean warped = kind == net.minecraft.world.biome.BiomeNether120.Kind.WARPED_FOREST;

			if (!warped) {
				for (int k = 0; k < 10; ++k) {
					net.minecraft.world.gen.feature.WorldGenNether120.weepingVines(w, r, base.add(r.nextInt(16), r.nextInt(128), r.nextInt(16)));
				}
			}

			for (BlockPos p : this.everyLayer(base, 8)) {
				net.minecraft.world.gen.feature.WorldGenNether120.hugeFungus(w, r, p, warped, false);
			}

			for (BlockPos p : this.everyLayer(base, warped ? 5 : 6)) {
				net.minecraft.world.gen.feature.WorldGenNether120.forestVegetation(w, r, p, warped, 8, 4);
			}

			if (warped) {
				for (BlockPos p : this.everyLayer(base, 4)) {
					net.minecraft.world.gen.feature.WorldGenNether120.netherSprouts(w, r, p, 8, 4);
				}

				for (int k = 0; k < 10; ++k) {
					net.minecraft.world.gen.feature.WorldGenNether120.twistingVines(w, r, base.add(r.nextInt(16), r.nextInt(128), r.nextInt(16)), 8, 4, 8);
				}
			}

			break;
		}
		case SOUL_SAND_VALLEY:
			for (int k = 0; k < 10; ++k) {
				net.minecraft.world.gen.feature.WorldGenNether120.basaltPillar(w, r, base.add(r.nextInt(16), r.nextInt(128), r.nextInt(16)));
			}

			for (int k = 0; k < 12; ++k) {
				net.minecraft.world.gen.feature.WorldGenNether120.ore(w, r, base.add(r.nextInt(16), r.nextInt(32), r.nextInt(16)), SOUL_SAND, 12);
			}

			for (BlockPos p : this.everyLayer(base, 1)) {
				net.minecraft.world.gen.feature.WorldGenNether120.patch(w, r, p, net.minecraft.block.AeroBlocks.CRIMSON_ROOTS.getDefaultState(), 32);
			}

			if (r.nextInt(4) == 0) {
				net.minecraft.world.gen.structure.NetherFossils.place(w, r, base.add(r.nextInt(16), 0, r.nextInt(16)));
			}

			break;
		case BASALT_DELTAS:
			for (BlockPos p : this.everyLayer(base, 40)) {
				net.minecraft.world.gen.feature.WorldGenNether120.delta(w, r, p.down());
			}

			for (BlockPos p : this.everyLayer(base, 4)) {
				net.minecraft.world.gen.feature.WorldGenNether120.basaltColumns(w, r, p, 1, 1, 4);
			}

			for (BlockPos p : this.everyLayer(base, 2)) {
				net.minecraft.world.gen.feature.WorldGenNether120.basaltColumns(w, r, p, 3, 5, 10);
			}

			for (int k = 0; k < 75; ++k) {
				net.minecraft.world.gen.feature.WorldGenNether120.replaceBlob(w, r, base.add(r.nextInt(16), r.nextInt(128), r.nextInt(16)),
						net.minecraft.block.AeroBlocks.BASALT.getDefaultState(), 3, 7);
			}

			for (int k = 0; k < 25; ++k) {
				net.minecraft.world.gen.feature.WorldGenNether120.replaceBlob(w, r, base.add(r.nextInt(16), r.nextInt(128), r.nextInt(16)),
						blackstone, 3, 7);
			}

			for (int k = 0; k < 16; ++k) {
				this.hellSpringGen.generate(w, r, base.add(r.nextInt(16), 4 + r.nextInt(120), r.nextInt(16)));
			}

			break;
		default:
			break;
		}
	}

	/**
	 * 1.20's count_on_every_layer: {@code count} random columns of the chunk, and
	 * in each of them every floor (an air block on solid ground), top to bottom.
	 */
	private List<BlockPos> everyLayer(BlockPos base, int count) {
		List<BlockPos> out = new java.util.ArrayList<BlockPos>();

		for (int c = 0; c < count; ++c) {
			int x = base.getX() + this.rand.nextInt(16), z = base.getZ() + this.rand.nextInt(16);
			boolean air = false;

			for (int y = 126; y > 1; --y) {
				BlockPos p = new BlockPos(x, y, z);
				IBlockState st = this.world.getBlockState(p);

				if (st.getMaterial() == Material.AIR) {
					air = true;
				} else {
					if (air && st.getMaterial().isSolid()) {
						out.add(p.up());
					}

					air = false;
				}
			}
		}

		return out;
	}

	public boolean generateStructures(Chunk chunkIn, int x, int z) {
		return false;
	}

	public List<Biome.SpawnListEntry> getPossibleCreatures(EnumCreatureType creatureType, BlockPos pos) {
		if (creatureType == EnumCreatureType.MONSTER) {
			if (this.genNetherBridge.isInsideStructure(pos)) {
				return this.genNetherBridge.getSpawnList();
			}

			if (this.genNetherBridge.isPositionInStructure(this.world, pos)
					&& this.world.getBlockState(pos.down()).getBlock() == Blocks.NETHER_BRICK) {
				return this.genNetherBridge.getSpawnList();
			}
		}

		Biome biome = this.world.getBiome(pos);
		return biome.getSpawnableList(creatureType);
	}

	@Nullable
	public BlockPos getStrongholdGen(World worldIn, String structureName, BlockPos position, boolean p_180513_4_) {
		if ("Ruined_Portal".equals(structureName)) {
			return this.generateStructures ? this.genRuinedPortals.getClosestStrongholdPos(worldIn, position, p_180513_4_) : null;
		}

		if ("Bastion".equals(structureName)) {
			return this.generateStructures ? this.genBastion.getClosestStrongholdPos(worldIn, position, p_180513_4_)
					: null;
		}

		return "Fortress".equals(structureName) && this.genNetherBridge != null
				? this.genNetherBridge.getClosestStrongholdPos(worldIn, position, p_180513_4_)
				: null;
	}

	public boolean func_193414_a(World p_193414_1_, String p_193414_2_, BlockPos p_193414_3_) {
		if ("Ruined_Portal".equals(p_193414_2_)) {
			return this.generateStructures && this.genRuinedPortals.isInsideStructure(p_193414_3_);
		}

		if ("Bastion".equals(p_193414_2_)) {
			return this.generateStructures && this.genBastion.isInsideStructure(p_193414_3_);
		}

		return "Fortress".equals(p_193414_2_) && this.genNetherBridge != null
				? this.genNetherBridge.isInsideStructure(p_193414_3_)
				: false;
	}

	public void recreateStructures(Chunk chunkIn, int x, int z) {
		this.genNetherBridge.generate(this.world, x, z, (ChunkPrimer) null);
		this.genBastion.generate(this.world, x, z, (ChunkPrimer) null);
		this.genRuinedPortals.generate(this.world, x, z, (ChunkPrimer) null);
	}
	
	public Chunk getLoadedChunk(int var1, int var2) {
		/**+
		 * Will return back a chunk, if it doesn't exist and its not a
		 * MP client it will generates all the blocks for the specified
		 * chunk from the map seed and chunk seed
		 */
		return provideChunk(var1, var2);
	}
}
