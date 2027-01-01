package net.minecraft.world.biome;

public class BiomeOcean extends Biome {
	/**
	 * Aero Client (Minecraft 1.20): which of 1.20's oceans this is: it decides
	 * the floor, the plants and coral, icebergs and the temperature.
	 */
	public enum Kind {
		OCEAN, DEEP_OCEAN, WARM, LUKEWARM, DEEP_LUKEWARM, COLD, DEEP_COLD, FROZEN, DEEP_FROZEN;

		public boolean deep() {
			return this == DEEP_OCEAN || this == DEEP_LUKEWARM || this == DEEP_COLD || this == DEEP_FROZEN;
		}

		public boolean frozen() {
			return this == FROZEN || this == DEEP_FROZEN;
		}

		public boolean sandy() {
			return this == WARM || this == LUKEWARM || this == DEEP_LUKEWARM;
		}
	}

	public Kind aeroKind = Kind.OCEAN;

	public BiomeOcean(Biome.BiomeProperties properties) {
		super(properties);
		this.spawnableCreatureList.clear();
	}

	/** Aero Client (Minecraft 1.20): one of 1.13's new oceans. */
	public BiomeOcean(Kind kind, Biome.BiomeProperties properties) {
		this(properties);
		this.aeroKind = kind;

		if (kind.sandy()) {
			this.topBlock = net.minecraft.init.Blocks.SAND.getDefaultState();
			this.fillerBlock = net.minecraft.init.Blocks.SAND.getDefaultState();
		}
	}

	public Biome.TempCategory getTempCategory() {
		return Biome.TempCategory.OCEAN;
	}

	protected float aeroTemperatureAt(net.minecraft.util.math.BlockPos pos) {
		return this.aeroKind.frozen() ? AeroOceans.frozen(pos, this.getTemperature()) : this.getTemperature();
	}

	public void genTerrainBlocks(net.minecraft.world.World worldIn, net.lax1dude.eaglercraft.EaglercraftRandom rand,
			net.minecraft.world.chunk.ChunkPrimer chunkPrimerIn, int x, int z, double noiseVal) {
		super.genTerrainBlocks(worldIn, rand, chunkPrimerIn, x, z, noiseVal);

		if (this.aeroKind.sandy()) {
			AeroOceans.sandFloor(chunkPrimerIn, x, z);
		}

		// Aero Client (Minecraft 1.20): the frozen oceans' iceberg pillars
		if (this.aeroKind.frozen()) {
			AeroIcebergs.column(worldIn, chunkPrimerIn, x, z, this);
		}
	}

	public void decorate(net.minecraft.world.World worldIn, net.lax1dude.eaglercraft.EaglercraftRandom rand,
			net.minecraft.util.math.BlockPos pos) {
		super.decorate(worldIn, rand, pos);
		// (Aero Client: 1.20's suspicious sand and gravel under water are in the ocean ruins now)
		// Aero Client (Minecraft 1.20): seagrass, kelp, coral reefs, sea pickles, icebergs, blue ice
		net.minecraft.world.gen.feature.AeroOceanFeatures.decorate(worldIn, rand, pos, this);
	}
}
