package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class WorldGenLiquids extends WorldGenerator {
	private final Block block;

	public WorldGenLiquids(Block blockIn) {
		this.block = blockIn;
	}

	public boolean generate(World worldIn, EaglercraftRandom rand, BlockPos position) {
		if (net.minecraft.world.gen.structure.MapGenAncientCity.nearCity(worldIn,
				new net.minecraft.world.gen.structure.StructureBoundingBox(position, position), 3)) {
			// Aero Client (1.20): no springs pouring into ancient cities
			return false;
		}

		if (!isStone(worldIn.getBlockState(position.up()).getBlock())) {
			return false;
		} else if (!isStone(worldIn.getBlockState(position.down()).getBlock())) {
			return false;
		} else {
			IBlockState iblockstate = worldIn.getBlockState(position);

			if (iblockstate.getMaterial() != Material.AIR && !isStone(iblockstate.getBlock())) {
				return false;
			} else {
				int i = 0;

				if (isStone(worldIn.getBlockState(position.west()).getBlock())) {
					++i;
				}

				if (isStone(worldIn.getBlockState(position.east()).getBlock())) {
					++i;
				}

				if (isStone(worldIn.getBlockState(position.north()).getBlock())) {
					++i;
				}

				if (isStone(worldIn.getBlockState(position.south()).getBlock())) {
					++i;
				}

				int j = 0;

				if (worldIn.isAirBlock(position.west())) {
					++j;
				}

				if (worldIn.isAirBlock(position.east())) {
					++j;
				}

				if (worldIn.isAirBlock(position.north())) {
					++j;
				}

				if (worldIn.isAirBlock(position.south())) {
					++j;
				}

				if (i == 3 && j == 1) {
					IBlockState iblockstate1 = this.block.getDefaultState();
					worldIn.setBlockState(position, iblockstate1, 2);
					worldIn.immediateBlockTick(position, iblockstate1, rand);
				}

				return true;
			}
		}
	}

	/** Aero Client (1.20): springs also form in the deepslate layer. */
	private static boolean isStone(net.minecraft.block.Block block) {
		return block == Blocks.STONE || block == net.minecraft.block.AeroBlocks.DEEPSLATE;
	}
}
