package net.minecraft.world.biome;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroMangroveBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockMangrove;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntityFrog;
import net.minecraft.entity.passive.EntityTropicalFish;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import net.minecraft.world.gen.feature.WorldGenMangroveTree;

/**
 * Aero Client (Minecraft 1.20): the mangrove swamp. Mud ground and floors
 * with patches of grass, shallow water with lily pads and seagrass, 25
 * mangroves a chunk (85% tall ones) standing on their roots in water up to 5
 * deep, dead bushes and grass. Frogs (warm ones), tropical fish in the
 * water, slimes at night. 1.20's colors: water 3832426, under-water fog
 * 5077600, leaves 9285927, the swamp's grass, sky 7907327. Swamps in warm
 * parts of the world are mangrove swamps (they keep the swamp's height, so
 * the land is the same).
 */
public class BiomeMangroveSwamp extends BiomeSwamp {
	public BiomeMangroveSwamp(Biome.BiomeProperties properties) {
		super(properties);
		this.topBlock = AeroMangroveBlocks.MUD.getDefaultState();
		this.fillerBlock = AeroMangroveBlocks.MUD.getDefaultState();
		this.theBiomeDecorator.treesPerChunk = -999;
		this.theBiomeDecorator.flowersPerChunk = 0;
		this.theBiomeDecorator.deadBushPerChunk = 2;
		this.theBiomeDecorator.mushroomsPerChunk = 0;
		this.theBiomeDecorator.reedsPerChunk = 0;
		this.theBiomeDecorator.clayPerChunk = 1;
		this.theBiomeDecorator.waterlilyPerChunk = 4;
		this.theBiomeDecorator.grassPerChunk = 5;
		// 1.20's mob lists: frogs on land, tropical fish in the water, no squids
		this.spawnableCreatureList.clear();
		this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityFrog.class, 10, 2, 5));
		this.spawnableWaterCreatureList.clear();
		this.getSpawnableList(net.minecraft.entity.EnumCreatureType.WATER_AMBIENT)
				.add(new Biome.SpawnListEntry(EntityTropicalFish.class, 25, 8, 8));
	}

	public int getFoliageColorAtPos(BlockPos pos) {
		return 9285927;
	}

	public int getSkyColorByTemp(float currentTemperature) {
		return 7907327;
	}

	public WorldGenAbstractTree genBigTreeChance(EaglercraftRandom rand) {
		return new WorldGenMangroveTree(false, rand.nextFloat() < 0.85F);
	}

	public void genTerrainBlocks(World worldIn, EaglercraftRandom rand, ChunkPrimer chunkPrimerIn, int x, int z,
			double noiseVal) {
		super.genTerrainBlocks(worldIn, rand, chunkPrimerIn, x, z, noiseVal);
		AeroOceans.floor(chunkPrimerIn, x, z, AeroMangroveBlocks.MUD.getDefaultState());
	}

	public void decorate(World worldIn, EaglercraftRandom rand, BlockPos pos) {
		super.decorate(worldIn, rand, pos);

		// disk_grass: patches of grass on the dry mud
		if (rand.nextInt(1) == 0) {
			BlockPos o = net.minecraft.world.gen.feature.AeroOceanFeatures.floorAt(worldIn, pos.getX() + rand.nextInt(16) + 8,
					pos.getZ() + rand.nextInt(16) + 8);
			int r = 2 + rand.nextInt(5);

			for (int dx = -r; dx <= r; ++dx) {
				for (int dz = -r; dz <= r; ++dz) {
					if (dx * dx + dz * dz > r * r) {
						continue;
					}

					for (int dy = -2; dy <= 2; ++dy) {
						BlockPos p = o.add(dx, dy - 1, dz);

						if (worldIn.getBlockState(p).getBlock() == AeroMangroveBlocks.MUD && worldIn.isAirBlock(p.up())) {
							worldIn.setBlockState(p, Blocks.GRASS.getDefaultState(), 2);
						}
					}
				}
			}
		}

		// trees_mangrove: 25 tries a chunk, in water up to 5 deep, where a propagule could stand
		for (int i = 0; i < 25; ++i) {
			int x = pos.getX() + rand.nextInt(16) + 8;
			int z = pos.getZ() + rand.nextInt(16) + 8;
			BlockPos floor = net.minecraft.world.gen.feature.AeroOceanFeatures.floorAt(worldIn, x, z);
			BlockPos surface = worldIn.getHeight(new BlockPos(x, 0, z));

			if (surface.getY() - floor.getY() > 5 || worldIn.getBiome(floor) != this) {
				continue;
			}

			IBlockState there = worldIn.getBlockState(floor);
			Block below = worldIn.getBlockState(floor.down()).getBlock();

			if (!(there.getMaterial() == Material.AIR || there.getMaterial() == Material.WATER || there.getMaterial().isReplaceable())
					|| !(BlockMangrove.isDirtLike(below) || below == Blocks.CLAY)) {
				continue;
			}

			new WorldGenMangroveTree(false, rand.nextFloat() < 0.85F).generate(worldIn, rand, floor);
		}
	}
}
