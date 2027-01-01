package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Budding Amethyst, found inside geodes. On a
 * random tick (1 in 5) it grows a bud on a random side, or grows the bud
 * already there one size: small, medium, large, then a cluster. It drops
 * nothing, even with Silk Touch, and breaks when pushed by a piston.
 */
public class BlockBuddingAmethyst extends BlockAmethyst {
	private static final EnumFacing[] DIRECTIONS = EnumFacing.values();

	public BlockBuddingAmethyst() {
		this.setTickRandomly(true);
	}

	public void randomTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom random) {
		if (random.nextInt(5) != 0) {
			return;
		}

		EnumFacing direction = DIRECTIONS[random.nextInt(DIRECTIONS.length)];
		BlockPos target = pos.offset(direction);
		IBlockState there = worldIn.getBlockState(target);
		Block grow = null;

		if (there.getBlock() == Blocks.AIR
				|| (there.getMaterial() == Material.WATER && there.getBlock() instanceof BlockLiquid
						&& ((Integer) there.getValue(BlockLiquid.LEVEL)).intValue() == 0)) {
			grow = AeroBlocks.SMALL_AMETHYST_BUD;
		} else if (there.getBlock() instanceof BlockAmethystCluster
				&& there.getValue(BlockAmethystCluster.FACING) == direction) {
			grow = ((BlockAmethystCluster) there.getBlock()).next;
		}

		if (grow != null) {
			worldIn.setBlockState(target, grow.getDefaultState().withProperty(BlockAmethystCluster.FACING, direction));
		}
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return net.minecraft.init.Items.AIR;
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 0;
	}

	protected boolean canSilkHarvest() {
		return false;
	}

	public EnumPushReaction getMobilityFlag(IBlockState state) {
		return EnumPushReaction.DESTROY;
	}
}
