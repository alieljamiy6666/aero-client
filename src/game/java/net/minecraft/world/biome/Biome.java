package net.minecraft.world.biome;

import com.google.common.collect.Lists;
import java.util.Collections;
import java.util.List;
import net.lax1dude.eaglercraft.EaglercraftRandom;
import javax.annotation.Nullable;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockSand;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.EntityZombieVillager;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.init.Blocks;
import net.minecraft.util.ObjectIntIdentityMap;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.WeightedRandom;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.registry.RegistryNamespaced;
import net.minecraft.world.ColorizerFoliage;
import net.minecraft.world.ColorizerGrass;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import net.minecraft.world.gen.feature.WorldGenBigTree;
import net.minecraft.world.gen.feature.WorldGenDoublePlant;
import net.minecraft.world.gen.feature.WorldGenSwamp;
import net.minecraft.world.gen.feature.WorldGenTallGrass;
import net.minecraft.world.gen.feature.WorldGenTrees;
import net.minecraft.world.gen.feature.WorldGenerator;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public abstract class Biome {
	private static final Logger LOGGER = LogManager.getLogger();
	protected static final IBlockState STONE = Blocks.STONE.getDefaultState();
	protected static final IBlockState AIR = Blocks.AIR.getDefaultState();
	protected static final IBlockState BEDROCK = Blocks.BEDROCK.getDefaultState();
	protected static final IBlockState GRAVEL = Blocks.GRAVEL.getDefaultState();
	protected static final IBlockState RED_SANDSTONE = Blocks.RED_SANDSTONE.getDefaultState();
	protected static final IBlockState SANDSTONE = Blocks.SANDSTONE.getDefaultState();
	protected static final IBlockState ICE = Blocks.ICE.getDefaultState();
	protected static final IBlockState WATER = Blocks.WATER.getDefaultState();
	public static final ObjectIntIdentityMap<Biome> MUTATION_TO_BASE_ID_MAP = new ObjectIntIdentityMap<Biome>();
	protected static final NoiseGeneratorPerlin TEMPERATURE_NOISE = new NoiseGeneratorPerlin(
			new EaglercraftRandom(1234L), 1);
	protected static final NoiseGeneratorPerlin GRASS_COLOR_NOISE = new NoiseGeneratorPerlin(
			new EaglercraftRandom(2345L), 1);
	protected static final WorldGenDoublePlant DOUBLE_PLANT_GENERATOR = new WorldGenDoublePlant();

	/** The tree generator. */
	protected static final WorldGenTrees TREE_FEATURE = new WorldGenTrees(false);

	/** The big tree generator. */
	protected static final WorldGenBigTree BIG_TREE_FEATURE = new WorldGenBigTree(false);

	/** The swamp tree generator. */
	protected static final WorldGenSwamp SWAMP_FEATURE = new WorldGenSwamp();
	public static final RegistryNamespaced<ResourceLocation, Biome> REGISTRY = new RegistryNamespaced<ResourceLocation, Biome>();
	private final String biomeName;

	/** The base height of this biome. Default 0.1. */
	private final float baseHeight;

	/** The variation from the base height of the biome. Default 0.3. */
	private final float heightVariation;

	/** The temperature of this biome. */
	private final float temperature;

	/** The rainfall in this biome. */
	private final float rainfall;

	/** Color tint applied to water depending on biome */
	public final int waterColor;

	/** Set to true if snow is enabled for this biome. */
	private final boolean enableSnow;

	/**
	 * Is true (default) if the biome support rain (desert and nether can't have
	 * rain)
	 */
	private final boolean enableRain;
	@Nullable

	/** The unique identifier of the biome for which this is a mutation of. */
	private final String baseBiomeRegName;

	/** The block expected to be on the top of this biome */
	public IBlockState topBlock = Blocks.GRASS.getDefaultState();

	/** The block to fill spots in when not on the top */
	public IBlockState fillerBlock = Blocks.DIRT.getDefaultState();

	/** The biome decorator. */
	public BiomeDecorator theBiomeDecorator;
	protected List<Biome.SpawnListEntry> spawnableMonsterList = Lists.<Biome.SpawnListEntry>newArrayList();
	protected List<Biome.SpawnListEntry> spawnableCreatureList = Lists.<Biome.SpawnListEntry>newArrayList();
	protected List<Biome.SpawnListEntry> spawnableWaterCreatureList = Lists.<Biome.SpawnListEntry>newArrayList();
	protected List<Biome.SpawnListEntry> spawnableCaveCreatureList = Lists.<Biome.SpawnListEntry>newArrayList();
	/** Aero Client (Minecraft 1.20): axolotls and tropical fish (lush caves only: 1.12 has no warm oceans). */
	protected List<Biome.SpawnListEntry> aeroAxolotlList = Lists.<Biome.SpawnListEntry>newArrayList();
	protected List<Biome.SpawnListEntry> aeroWaterAmbientList = Lists.<Biome.SpawnListEntry>newArrayList();

	public static int getIdForBiome(Biome biome) {
		return REGISTRY.getIDForObject(biome);
	}

	@Nullable
	public static Biome getBiomeForId(int id) {
		return REGISTRY.getObjectById(id);
	}

	@Nullable
	public static Biome getMutationForBiome(Biome biome) {
		return MUTATION_TO_BASE_ID_MAP.getByValue(getIdForBiome(biome));
	}

	protected Biome(Biome.BiomeProperties properties) {
		this.biomeName = properties.biomeName;
		this.baseHeight = properties.baseHeight;
		this.heightVariation = properties.heightVariation;
		this.temperature = properties.temperature;
		this.rainfall = properties.rainfall;
		this.waterColor = properties.waterColor;
		this.enableSnow = properties.enableSnow;
		this.enableRain = properties.enableRain;
		this.baseBiomeRegName = properties.baseBiomeRegName;
		this.theBiomeDecorator = this.createBiomeDecorator();
		this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntitySheep.class, 12, 4, 4));
		this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityPig.class, 10, 4, 4));
		this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityChicken.class, 10, 4, 4));
		this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityCow.class, 8, 4, 4));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntitySpider.class, 100, 4, 4));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityZombie.class, 95, 4, 4));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityZombieVillager.class, 5, 1, 1));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntitySkeleton.class, 100, 4, 4));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityCreeper.class, 100, 4, 4));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntitySlime.class, 100, 4, 4));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityEnderman.class, 10, 1, 4));
		this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityWitch.class, 5, 1, 1));
		this.spawnableWaterCreatureList.add(new Biome.SpawnListEntry(EntitySquid.class, 10, 4, 4));
		// Aero Client (Minecraft 1.20): glow squids in pitch-dark water at y 30 and below
		this.spawnableWaterCreatureList
				.add(new Biome.SpawnListEntry(net.minecraft.entity.passive.EntityGlowSquid.class, 10, 2, 4));
		this.spawnableCaveCreatureList.add(new Biome.SpawnListEntry(EntityBat.class, 10, 8, 8));
	}

	/**
	 * Allocate a new BiomeDecorator for this BiomeGenBase
	 */
	protected BiomeDecorator createBiomeDecorator() {
		return new BiomeDecorator();
	}

	public boolean isMutation() {
		return this.baseBiomeRegName != null;
	}

	public WorldGenAbstractTree genBigTreeChance(EaglercraftRandom rand) {
		return (WorldGenAbstractTree) (rand.nextInt(10) == 0 ? BIG_TREE_FEATURE : TREE_FEATURE);
	}

	/**
	 * Gets a WorldGen appropriate for this biome.
	 */
	public WorldGenerator getRandomWorldGenForGrass(EaglercraftRandom rand) {
		return new WorldGenTallGrass(BlockTallGrass.EnumType.GRASS);
	}

	public BlockFlower.EnumFlowerType pickRandomFlower(EaglercraftRandom rand, BlockPos pos) {
		return rand.nextInt(3) > 0 ? BlockFlower.EnumFlowerType.DANDELION : BlockFlower.EnumFlowerType.POPPY;
	}

	/**
	 * takes temperature, returns color
	 */
	public int getSkyColorByTemp(float currentTemperature) {
		currentTemperature = currentTemperature / 3.0F;
		currentTemperature = MathHelper.clamp(currentTemperature, -1.0F, 1.0F);
		return MathHelper.hsvToRGB(0.62222224F - currentTemperature * 0.05F, 0.5F + currentTemperature * 0.1F, 1.0F);
	}

	public List<Biome.SpawnListEntry> getSpawnableList(EnumCreatureType creatureType) {
		switch (creatureType) {
		case MONSTER:
			return this.spawnableMonsterList;

		case CREATURE:
			return this.spawnableCreatureList;

		case WATER_CREATURE:
			return this.spawnableWaterCreatureList;

		case AMBIENT:
			return this.spawnableCaveCreatureList;

		case AXOLOTLS:
			return this.aeroAxolotlList;

		case WATER_AMBIENT:
			return this.aeroWaterAmbientList;

		default:
			return Collections.<Biome.SpawnListEntry>emptyList();
		}
	}

	/**
	 * Returns true if the biome have snowfall instead a normal rain.
	 */
	public boolean getEnableSnow() {
		return this.isSnowyBiome();
	}

	/**
	 * Check if rain can occur in biome
	 */
	public boolean canRain() {
		return this.isSnowyBiome() ? false : this.enableRain;
	}

	/**
	 * Checks to see if the rainfall level of the biome is extremely high
	 */
	public boolean isHighHumidity() {
		return this.getRainfall() > 0.85F;
	}

	/**
	 * returns the chance a creature has to spawn.
	 */
	public float getSpawningChance() {
		return 0.1F;
	}

	/**
	 * Gets a floating point representation of this biome's temperature
	 */
	public final float getFloatTemperature(BlockPos pos) {
		float t = this.aeroTemperatureAt(pos);

		if (pos.getY() > 64) {
			float f = (float) (TEMPERATURE_NOISE.getValue((double) ((float) pos.getX() / 8.0F),
					(double) ((float) pos.getZ() / 8.0F)) * 4.0D);
			return t - (f + (float) pos.getY() - 64.0F) * 0.05F / 30.0F;
		} else {
			return t;
		}
	}

	/** Aero Client (Minecraft 1.20): the temperature before height (1.20's temperature modifiers). */
	protected float aeroTemperatureAt(BlockPos pos) {
		return this.getTemperature();
	}

	/** Aero Client (Minecraft 1.20): 1.20's water colors (tints the grey water texture) and under-water fog. */
	public int aeroWaterColor = 4159204;
	public int aeroWaterFogColor = 329011;
	/** (swamps: 1.20's has_closer_water_fog) */
	public boolean aeroCloserWaterFog;

	public void decorate(World worldIn, EaglercraftRandom rand, BlockPos pos) {
		this.theBiomeDecorator.decorate(worldIn, rand, this, pos);
	}

	public int getGrassColorAtPos(BlockPos pos) {
		double d0 = (double) MathHelper.clamp(this.getFloatTemperature(pos), 0.0F, 1.0F);
		double d1 = (double) MathHelper.clamp(this.getRainfall(), 0.0F, 1.0F);
		return ColorizerGrass.getGrassColor(d0, d1);
	}

	public int getFoliageColorAtPos(BlockPos pos) {
		double d0 = (double) MathHelper.clamp(this.getFloatTemperature(pos), 0.0F, 1.0F);
		double d1 = (double) MathHelper.clamp(this.getRainfall(), 0.0F, 1.0F);
		return ColorizerFoliage.getFoliageColor(d0, d1);
	}

	public void genTerrainBlocks(World worldIn, EaglercraftRandom rand, ChunkPrimer chunkPrimerIn, int x, int z,
			double noiseVal) {
		this.generateBiomeTerrain(worldIn, rand, chunkPrimerIn, x, z, noiseVal);
	}

	/**
	 * Given x, z coordinates, we count down all the y positions starting at 255 and
	 * working our way down. When we hit a non-air block, we replace it with
	 * this.topBlock (default grass, descendants may set otherwise), and then a
	 * relatively shallow layer of blocks of type this.fillerBlock (default dirt). A
	 * random set of blocks below y == 5 (but always including y == 0) is replaced
	 * with bedrock.
	 * 
	 * If we don't hit non-air until somewhat below sea level, we top with gravel
	 * and fill down with stone.
	 * 
	 * If this.fillerBlock is red sand, we replace some of that with red sandstone.
	 */
	public final void generateBiomeTerrain(World worldIn, EaglercraftRandom rand, ChunkPrimer chunkPrimerIn, int x,
			int z, double noiseVal) {
		int i = worldIn.getSeaLevel();
		IBlockState iblockstate = this.topBlock;
		IBlockState iblockstate1 = this.fillerBlock;
		int j = -1;
		int k = (int) (noiseVal / 3.0D + 3.0D + rand.nextDouble() * 0.25D);
		int l = x & 15;
		int i1 = z & 15;
		BlockPos blockpos$mutableblockpos = new BlockPos();

		for (int j1 = 255; j1 >= 0; --j1) {
			if (j1 <= rand.nextInt(5)) {
				chunkPrimerIn.setBlockState(i1, j1, l, BEDROCK);
			} else {
				IBlockState iblockstate2 = chunkPrimerIn.getBlockState(i1, j1, l);

				if (iblockstate2.getMaterial() == Material.AIR) {
					j = -1;
				} else if (iblockstate2.getBlock() == Blocks.STONE) {
					if (j == -1) {
						if (k <= 0) {
							iblockstate = AIR;
							iblockstate1 = STONE;
						} else if (j1 >= i - 4 && j1 <= i + 1) {
							iblockstate = this.topBlock;
							iblockstate1 = this.fillerBlock;
						}

						if (j1 < i && (iblockstate == null || iblockstate.getMaterial() == Material.AIR)) {
							if (this.getFloatTemperature(blockpos$mutableblockpos.setPos(x, j1, z)) < 0.15F) {
								iblockstate = ICE;
							} else {
								iblockstate = WATER;
							}
						}

						j = k;

						if (j1 >= i - 1) {
							chunkPrimerIn.setBlockState(i1, j1, l, iblockstate);
						} else if (j1 < i - 7 - k) {
							iblockstate = AIR;
							iblockstate1 = STONE;
							chunkPrimerIn.setBlockState(i1, j1, l, GRAVEL);
						} else {
							chunkPrimerIn.setBlockState(i1, j1, l, iblockstate1);
						}
					} else if (j > 0) {
						--j;
						chunkPrimerIn.setBlockState(i1, j1, l, iblockstate1);

						if (j == 0 && iblockstate1.getBlock() == Blocks.SAND && k > 1) {
							j = rand.nextInt(4) + Math.max(0, j1 - 63);
							iblockstate1 = iblockstate1.getValue(BlockSand.VARIANT) == BlockSand.EnumType.RED_SAND
									? RED_SANDSTONE
									: SANDSTONE;
						}
					}
				}
			}
		}
	}

	public Class<? extends Biome> getBiomeClass() {
		return this.getClass();
	}

	public Biome.TempCategory getTempCategory() {
		if ((double) this.getTemperature() < 0.2D) {
			return Biome.TempCategory.COLD;
		} else {
			return (double) this.getTemperature() < 1.0D ? Biome.TempCategory.MEDIUM : Biome.TempCategory.WARM;
		}
	}

	@Nullable

	/**
	 * return the biome specified by biomeID, or 0 (ocean) if out of bounds
	 */
	public static Biome getBiome(int id) {
		return getBiome(id, (Biome) null);
	}

	public static Biome getBiome(int biomeId, Biome fallback) {
		Biome biome = getBiomeForId(biomeId);
		return biome == null ? fallback : biome;
	}

	public boolean ignorePlayerSpawnSuitability() {
		return false;
	}

	public final float getBaseHeight() {
		return this.baseHeight;
	}

	/**
	 * Gets a floating point representation of this biome's rainfall
	 */
	public final float getRainfall() {
		return this.rainfall;
	}

	public final String getBiomeName() {
		return this.biomeName;
	}

	public final float getHeightVariation() {
		return this.heightVariation;
	}

	public final float getTemperature() {
		return this.temperature;
	}

	public final int getWaterColor() {
		return this.aeroWaterColor; // Aero Client (Minecraft 1.20)
	}

	public final boolean isSnowyBiome() {
		return this.enableSnow;
	}

	/**
	 * Registers all of the vanilla biomes.
	 */
	public static void registerBiomes() {
		registerBiome(0, "ocean",
				new BiomeOcean((new Biome.BiomeProperties("Ocean")).setBaseHeight(-1.0F).setHeightVariation(0.1F)));
		registerBiome(1, "plains", new BiomePlains(false, (new Biome.BiomeProperties("Plains")).setBaseHeight(0.125F)
				.setHeightVariation(0.05F).setTemperature(0.8F).setRainfall(0.4F)));
		registerBiome(2, "desert", new BiomeDesert((new Biome.BiomeProperties("Desert")).setBaseHeight(0.125F)
				.setHeightVariation(0.05F).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(3, "extreme_hills",
				new BiomeHills(BiomeHills.Type.NORMAL, (new Biome.BiomeProperties("Windswept Hills")).setBaseHeight(1.0F)
						.setHeightVariation(0.5F).setTemperature(0.2F).setRainfall(0.3F)));
		registerBiome(4, "forest", new BiomeForest(BiomeForest.Type.NORMAL,
				(new Biome.BiomeProperties("Forest")).setTemperature(0.7F).setRainfall(0.8F)));
		registerBiome(5, "taiga", new BiomeTaiga(BiomeTaiga.Type.NORMAL, (new Biome.BiomeProperties("Taiga"))
				.setBaseHeight(0.2F).setHeightVariation(0.2F).setTemperature(0.25F).setRainfall(0.8F)));
		registerBiome(6, "swampland", new BiomeSwamp((new Biome.BiomeProperties("Swamp")).setBaseHeight(-0.2F)
				.setHeightVariation(0.1F).setTemperature(0.8F).setRainfall(0.9F).setWaterColor(14745518)));
		registerBiome(7, "river",
				new BiomeRiver((new Biome.BiomeProperties("River")).setBaseHeight(-0.5F).setHeightVariation(0.0F)));
		// Aero Client (1.20): "Hell" is shown by its 1.20 name, Nether Wastes
		registerBiome(8, "hell", new BiomeHell(
				(new Biome.BiomeProperties("Nether Wastes")).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(9, "sky", new BiomeEnd((new Biome.BiomeProperties("The End")).setRainDisabled()));
		registerBiome(10, "frozen_ocean", new BiomeOcean((new Biome.BiomeProperties("Frozen Ocean")).setBaseHeight(-1.0F)
				.setHeightVariation(0.1F).setTemperature(0.0F).setRainfall(0.5F).setSnowEnabled()));
		registerBiome(11, "frozen_river", new BiomeRiver((new Biome.BiomeProperties("Frozen River")).setBaseHeight(-0.5F)
				.setHeightVariation(0.0F).setTemperature(0.0F).setRainfall(0.5F).setSnowEnabled()));
		registerBiome(12, "ice_flats",
				new BiomeSnow(false, (new Biome.BiomeProperties("Snowy Plains")).setBaseHeight(0.125F)
						.setHeightVariation(0.05F).setTemperature(0.0F).setRainfall(0.5F).setSnowEnabled()));
		registerBiome(13, "ice_mountains",
				new BiomeSnow(false, (new Biome.BiomeProperties("Snowy Plains")).setBaseHeight(0.45F)
						.setHeightVariation(0.3F).setTemperature(0.0F).setRainfall(0.5F).setSnowEnabled()));
		registerBiome(14, "mushroom_island", new BiomeMushroomIsland((new Biome.BiomeProperties("Mushroom Fields"))
				.setBaseHeight(0.2F).setHeightVariation(0.3F).setTemperature(0.9F).setRainfall(1.0F)));
		registerBiome(15, "mushroom_island_shore",
				new BiomeMushroomIsland((new Biome.BiomeProperties("Mushroom Fields")).setBaseHeight(0.0F)
						.setHeightVariation(0.025F).setTemperature(0.9F).setRainfall(1.0F)));
		registerBiome(16, "beaches", new BiomeBeach((new Biome.BiomeProperties("Beach")).setBaseHeight(0.0F)
				.setHeightVariation(0.025F).setTemperature(0.8F).setRainfall(0.4F)));
		registerBiome(17, "desert_hills",
				new BiomeDesert((new Biome.BiomeProperties("Desert")).setBaseHeight(0.45F).setHeightVariation(0.3F)
						.setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(18, "forest_hills",
				new BiomeForest(BiomeForest.Type.NORMAL, (new Biome.BiomeProperties("Forest")).setBaseHeight(0.45F)
						.setHeightVariation(0.3F).setTemperature(0.7F).setRainfall(0.8F)));
		registerBiome(19, "taiga_hills",
				new BiomeTaiga(BiomeTaiga.Type.NORMAL, (new Biome.BiomeProperties("Taiga")).setTemperature(0.25F)
						.setRainfall(0.8F).setBaseHeight(0.45F).setHeightVariation(0.3F)));
		registerBiome(20, "smaller_extreme_hills",
				new BiomeHills(BiomeHills.Type.EXTRA_TREES, (new Biome.BiomeProperties("Windswept Hills"))
						.setBaseHeight(0.8F).setHeightVariation(0.3F).setTemperature(0.2F).setRainfall(0.3F)));
		registerBiome(21, "jungle",
				new BiomeJungle(false, (new Biome.BiomeProperties("Jungle")).setTemperature(0.95F).setRainfall(0.9F)));
		registerBiome(22, "jungle_hills", new BiomeJungle(false, (new Biome.BiomeProperties("Jungle"))
				.setBaseHeight(0.45F).setHeightVariation(0.3F).setTemperature(0.95F).setRainfall(0.9F)));
		registerBiome(23, "jungle_edge", new BiomeJungle(true,
				(new Biome.BiomeProperties("Sparse Jungle")).setTemperature(0.95F).setRainfall(0.8F)));
		registerBiome(24, "deep_ocean", new BiomeOcean(
				(new Biome.BiomeProperties("Deep Ocean")).setBaseHeight(-1.8F).setHeightVariation(0.1F)));
		registerBiome(25, "stone_beach", new BiomeStoneBeach((new Biome.BiomeProperties("Stony Shore"))
				.setBaseHeight(0.1F).setHeightVariation(0.8F).setTemperature(0.2F).setRainfall(0.3F)));
		registerBiome(26, "cold_beach", new BiomeBeach((new Biome.BiomeProperties("Snowy Beach")).setBaseHeight(0.0F)
				.setHeightVariation(0.025F).setTemperature(0.05F).setRainfall(0.3F).setSnowEnabled()));
		registerBiome(27, "birch_forest", new BiomeForest(BiomeForest.Type.BIRCH,
				(new Biome.BiomeProperties("Birch Forest")).setTemperature(0.6F).setRainfall(0.6F)));
		registerBiome(28, "birch_forest_hills",
				new BiomeForest(BiomeForest.Type.BIRCH, (new Biome.BiomeProperties("Birch Forest"))
						.setBaseHeight(0.45F).setHeightVariation(0.3F).setTemperature(0.6F).setRainfall(0.6F)));
		registerBiome(29, "roofed_forest", new BiomeForest(BiomeForest.Type.ROOFED,
				(new Biome.BiomeProperties("Dark Forest")).setTemperature(0.7F).setRainfall(0.8F)));
		registerBiome(30, "taiga_cold",
				new BiomeTaiga(BiomeTaiga.Type.NORMAL, (new Biome.BiomeProperties("Snowy Taiga")).setBaseHeight(0.2F)
						.setHeightVariation(0.2F).setTemperature(-0.5F).setRainfall(0.4F).setSnowEnabled()));
		registerBiome(31, "taiga_cold_hills",
				new BiomeTaiga(BiomeTaiga.Type.NORMAL,
						(new Biome.BiomeProperties("Snowy Taiga")).setBaseHeight(0.45F).setHeightVariation(0.3F)
								.setTemperature(-0.5F).setRainfall(0.4F).setSnowEnabled()));
		registerBiome(32, "redwood_taiga",
				new BiomeTaiga(BiomeTaiga.Type.MEGA, (new Biome.BiomeProperties("Old Growth Pine Taiga")).setTemperature(0.3F)
						.setRainfall(0.8F).setBaseHeight(0.2F).setHeightVariation(0.2F)));
		registerBiome(33, "redwood_taiga_hills",
				new BiomeTaiga(BiomeTaiga.Type.MEGA, (new Biome.BiomeProperties("Old Growth Pine Taiga"))
						.setBaseHeight(0.45F).setHeightVariation(0.3F).setTemperature(0.3F).setRainfall(0.8F)));
		registerBiome(34, "extreme_hills_with_trees",
				new BiomeHills(BiomeHills.Type.EXTRA_TREES, (new Biome.BiomeProperties("Windswept Forest"))
						.setBaseHeight(1.0F).setHeightVariation(0.5F).setTemperature(0.2F).setRainfall(0.3F)));
		registerBiome(35, "savanna", new BiomeSavanna((new Biome.BiomeProperties("Savanna")).setBaseHeight(0.125F)
				.setHeightVariation(0.05F).setTemperature(1.2F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(36, "savanna_rock",
				new BiomeSavanna((new Biome.BiomeProperties("Savanna Plateau")).setBaseHeight(1.5F)
						.setHeightVariation(0.025F).setTemperature(1.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(37, "mesa", new BiomeMesa(false, false,
				(new Biome.BiomeProperties("Badlands")).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(38, "mesa_rock",
				new BiomeMesa(false, true, (new Biome.BiomeProperties("Wooded Badlands")).setBaseHeight(1.5F)
						.setHeightVariation(0.025F).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(39, "mesa_clear_rock",
				new BiomeMesa(false, false, (new Biome.BiomeProperties("Badlands")).setBaseHeight(1.5F)
						.setHeightVariation(0.025F).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(127, "void", new BiomeVoid((new Biome.BiomeProperties("The Void")).setRainDisabled()));
		registerBiome(129, "mutated_plains",
				new BiomePlains(true, (new Biome.BiomeProperties("Sunflower Plains")).setBaseBiome("plains")
						.setBaseHeight(0.125F).setHeightVariation(0.05F).setTemperature(0.8F).setRainfall(0.4F)));
		registerBiome(130, "mutated_desert",
				new BiomeDesert((new Biome.BiomeProperties("Desert")).setBaseBiome("desert").setBaseHeight(0.225F)
						.setHeightVariation(0.25F).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(131, "mutated_extreme_hills",
				new BiomeHills(BiomeHills.Type.MUTATED,
						(new Biome.BiomeProperties("Windswept Gravelly Hills")).setBaseBiome("extreme_hills").setBaseHeight(1.0F)
								.setHeightVariation(0.5F).setTemperature(0.2F).setRainfall(0.3F)));
		registerBiome(132, "mutated_forest",
				new BiomeForest(BiomeForest.Type.FLOWER, (new Biome.BiomeProperties("Flower Forest"))
						.setBaseBiome("forest").setHeightVariation(0.4F).setTemperature(0.7F).setRainfall(0.8F)));
		registerBiome(133, "mutated_taiga",
				new BiomeTaiga(BiomeTaiga.Type.NORMAL, (new Biome.BiomeProperties("Taiga")).setBaseBiome("taiga")
						.setBaseHeight(0.3F).setHeightVariation(0.4F).setTemperature(0.25F).setRainfall(0.8F)));
		registerBiome(134, "mutated_swampland",
				new BiomeSwamp((new Biome.BiomeProperties("Swamp")).setBaseBiome("swampland").setBaseHeight(-0.1F)
						.setHeightVariation(0.3F).setTemperature(0.8F).setRainfall(0.9F).setWaterColor(14745518)));
		registerBiome(140, "mutated_ice_flats",
				new BiomeSnow(true,
						(new Biome.BiomeProperties("Ice Spikes")).setBaseBiome("ice_flats").setBaseHeight(0.425F)
								.setHeightVariation(0.45000002F).setTemperature(0.0F).setRainfall(0.5F)
								.setSnowEnabled()));
		registerBiome(149, "mutated_jungle",
				new BiomeJungle(false, (new Biome.BiomeProperties("Jungle")).setBaseBiome("jungle")
						.setBaseHeight(0.2F).setHeightVariation(0.4F).setTemperature(0.95F).setRainfall(0.9F)));
		registerBiome(151, "mutated_jungle_edge",
				new BiomeJungle(true, (new Biome.BiomeProperties("Sparse Jungle")).setBaseBiome("jungle_edge")
						.setBaseHeight(0.2F).setHeightVariation(0.4F).setTemperature(0.95F).setRainfall(0.8F)));
		registerBiome(155, "mutated_birch_forest",
				new BiomeForestMutated((new Biome.BiomeProperties("Old Growth Birch Forest")).setBaseBiome("birch_forest")
						.setBaseHeight(0.2F).setHeightVariation(0.4F).setTemperature(0.6F).setRainfall(0.6F)));
		registerBiome(156, "mutated_birch_forest_hills",
				new BiomeForestMutated(
						(new Biome.BiomeProperties("Old Growth Birch Forest")).setBaseBiome("birch_forest_hills")
								.setBaseHeight(0.55F).setHeightVariation(0.5F).setTemperature(0.6F).setRainfall(0.6F)));
		registerBiome(157, "mutated_roofed_forest",
				new BiomeForest(BiomeForest.Type.ROOFED,
						(new Biome.BiomeProperties("Dark Forest")).setBaseBiome("roofed_forest").setBaseHeight(0.2F)
								.setHeightVariation(0.4F).setTemperature(0.7F).setRainfall(0.8F)));
		registerBiome(158, "mutated_taiga_cold",
				new BiomeTaiga(BiomeTaiga.Type.NORMAL,
						(new Biome.BiomeProperties("Snowy Taiga")).setBaseBiome("taiga_cold").setBaseHeight(0.3F)
								.setHeightVariation(0.4F).setTemperature(-0.5F).setRainfall(0.4F).setSnowEnabled()));
		registerBiome(160, "mutated_redwood_taiga",
				new BiomeTaiga(BiomeTaiga.Type.MEGA_SPRUCE,
						(new Biome.BiomeProperties("Old Growth Spruce Taiga")).setBaseBiome("redwood_taiga")
								.setBaseHeight(0.2F).setHeightVariation(0.2F).setTemperature(0.25F).setRainfall(0.8F)));
		registerBiome(161, "mutated_redwood_taiga_hills",
				new BiomeTaiga(BiomeTaiga.Type.MEGA_SPRUCE,
						(new Biome.BiomeProperties("Old Growth Spruce Taiga")).setBaseBiome("redwood_taiga_hills")
								.setBaseHeight(0.2F).setHeightVariation(0.2F).setTemperature(0.25F).setRainfall(0.8F)));
		registerBiome(162, "mutated_extreme_hills_with_trees",
				new BiomeHills(BiomeHills.Type.MUTATED,
						(new Biome.BiomeProperties("Windswept Gravelly Hills")).setBaseBiome("extreme_hills_with_trees")
								.setBaseHeight(1.0F).setHeightVariation(0.5F).setTemperature(0.2F).setRainfall(0.3F)));
		registerBiome(163, "mutated_savanna",
				new BiomeSavannaMutated(
						(new Biome.BiomeProperties("Windswept Savanna")).setBaseBiome("savanna").setBaseHeight(0.3625F)
								.setHeightVariation(1.225F).setTemperature(1.1F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(164, "mutated_savanna_rock",
				new BiomeSavannaMutated((new Biome.BiomeProperties("Windswept Savanna")).setBaseBiome("savanna_rock")
						.setBaseHeight(1.05F).setHeightVariation(1.2125001F).setTemperature(1.0F).setRainfall(0.0F)
						.setRainDisabled()));
		registerBiome(165, "mutated_mesa", new BiomeMesa(true, false, (new Biome.BiomeProperties("Eroded Badlands"))
				.setBaseBiome("mesa").setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(166, "mutated_mesa_rock",
				new BiomeMesa(false, true,
						(new Biome.BiomeProperties("Wooded Badlands")).setBaseBiome("mesa_rock").setBaseHeight(0.45F)
								.setHeightVariation(0.3F).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		// Aero Client (Minecraft 1.20): the new Nether biomes
		registerBiome(170, "soul_sand_valley", new BiomeNether120(BiomeNether120.Kind.SOUL_SAND_VALLEY,
				(new Biome.BiomeProperties("Soul Sand Valley")).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(171, "crimson_forest", new BiomeNether120(BiomeNether120.Kind.CRIMSON_FOREST,
				(new Biome.BiomeProperties("Crimson Forest")).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(172, "warped_forest", new BiomeNether120(BiomeNether120.Kind.WARPED_FOREST,
				(new Biome.BiomeProperties("Warped Forest")).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		registerBiome(173, "basalt_deltas", new BiomeNether120(BiomeNether120.Kind.BASALT_DELTAS,
				(new Biome.BiomeProperties("Basalt Deltas")).setTemperature(2.0F).setRainfall(0.0F).setRainDisabled()));
		// Aero Client (Minecraft 1.20): the underground Lush Caves biome
		registerBiome(174, "lush_caves", new BiomeLushCaves(
				new Biome.BiomeProperties("Lush Caves").setTemperature(0.5F).setRainfall(0.5F)));
		Biomes120.LUSH_CAVES = Biome.getBiome(174);
		// Aero Client (Minecraft 1.20 batch 11): the underground Dripstone Caves biome
		registerBiome(175, "dripstone_caves", new BiomeDripstoneCaves(
				new Biome.BiomeProperties("Dripstone Caves").setTemperature(0.8F).setRainfall(0.4F)));
		Biomes120.DRIPSTONE_CAVES = Biome.getBiome(175);
		// Aero Client (Minecraft 1.20 batch 11): the Deep Dark
		registerBiome(176, "deep_dark", new BiomeDeepDark(
				new Biome.BiomeProperties("Deep Dark").setTemperature(0.8F).setRainfall(0.4F)));
		Biomes120.DEEP_DARK = Biome.getBiome(176);
		registerBiome(167, "mutated_mesa_clear_rock",
				new BiomeMesa(false, false,
						(new Biome.BiomeProperties("Badlands")).setBaseBiome("mesa_clear_rock")
								.setBaseHeight(0.45F).setHeightVariation(0.3F).setTemperature(2.0F).setRainfall(0.0F)
								.setRainDisabled()));
		// Aero Client (Minecraft 1.20 batch 16): the End's, bamboo jungles, the mountain biomes, cherry groves
		AeroBiomes16.register();
		// Aero Client (Minecraft 1.20): the oceans of 1.13+ (warm, lukewarm and cold, and their deep forms)
		AeroOceans.register();
		AeroWaterSpawns.apply(); // (Aero Client, Minecraft 1.20: cod, salmon and drowned)
		AeroOceans.waterColors();
	}

	/**
	 * Registers a new biome into the registry.
	 */
	static void registerBiome(int id, String name, Biome biome) {
		REGISTRY.register(id, new ResourceLocation(name), biome);

		if (biome.isMutation()) {
			MUTATION_TO_BASE_ID_MAP.put(biome,
					getIdForBiome(REGISTRY.getObject(new ResourceLocation(biome.baseBiomeRegName))));
		}
	}

	public static class BiomeProperties {
		private final String biomeName;
		private float baseHeight = 0.1F;
		private float heightVariation = 0.2F;
		private float temperature = 0.5F;
		private float rainfall = 0.5F;
		private int waterColor = 16777215;
		private boolean enableSnow;
		private boolean enableRain = true;
		@Nullable
		private String baseBiomeRegName;

		public BiomeProperties(String nameIn) {
			this.biomeName = nameIn;
		}

		protected Biome.BiomeProperties setTemperature(float temperatureIn) {
			if (temperatureIn > 0.1F && temperatureIn < 0.2F) {
				throw new IllegalArgumentException("Please avoid temperatures in the range 0.1 - 0.2 because of snow");
			} else {
				this.temperature = temperatureIn;
				return this;
			}
		}

		protected Biome.BiomeProperties setRainfall(float rainfallIn) {
			this.rainfall = rainfallIn;
			return this;
		}

		protected Biome.BiomeProperties setBaseHeight(float baseHeightIn) {
			this.baseHeight = baseHeightIn;
			return this;
		}

		protected Biome.BiomeProperties setHeightVariation(float heightVariationIn) {
			this.heightVariation = heightVariationIn;
			return this;
		}

		protected Biome.BiomeProperties setRainDisabled() {
			this.enableRain = false;
			return this;
		}

		protected Biome.BiomeProperties setSnowEnabled() {
			this.enableSnow = true;
			return this;
		}

		protected Biome.BiomeProperties setWaterColor(int waterColorIn) {
			this.waterColor = waterColorIn;
			return this;
		}

		protected Biome.BiomeProperties setBaseBiome(String nameIn) {
			this.baseBiomeRegName = nameIn;
			return this;
		}
	}

	public static class SpawnListEntry extends WeightedRandom.Item {
		public Class<? extends EntityLiving> entityClass;
		public int minGroupCount;
		public int maxGroupCount;

		public SpawnListEntry(Class<? extends EntityLiving> entityclassIn, int weight, int groupCountMin,
				int groupCountMax) {
			super(weight);
			this.entityClass = entityclassIn;
			this.minGroupCount = groupCountMin;
			this.maxGroupCount = groupCountMax;
		}

		public String toString() {
			return this.entityClass.getSimpleName() + "*(" + this.minGroupCount + "-" + this.maxGroupCount + "):"
					+ this.itemWeight;
		}
	}

	public static enum TempCategory {
		OCEAN, COLD, MEDIUM, WARM;
	}
}
