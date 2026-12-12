package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenNether120;

/**
 * Aero Client (Minecraft 1.20): crimson and warped nylium. Netherrack with a
 * fungus carpet: it drops netherrack unless mined with Silk Touch, turns back
 * into netherrack under a block that keeps all light out, and bone meal grows
 * the forest's plants on it (1.20's NyliumBlock).
 */
public class BlockNylium extends Block implements IGrowable {
	public final boolean warped;

	public BlockNylium(boolean warped) {
		super(Material.ROCK, warped ? MapColor.CYAN : MapColor.RED);
		this.warped = warped;
		this.setHardness(0.4F);
		this.setResistance(0.4F);
		this.setTickRandomly(true);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(Blocks.NETHERRACK);
	}

	protected boolean canSilkHarvest() {
		return true;
	}

	/** 1.20's canBeNylium: the block above must let some light through. */
	public static boolean canStay(World world, BlockPos pos) {
		return world.getBlockState(pos.up()).getLightOpacity() < 15;
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (!worldIn.isRemote && !canStay(worldIn, pos)) {
			worldIn.setBlockState(pos, Blocks.NETHERRACK.getDefaultState());
		}
	}

	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		return worldIn.isAirBlock(pos.up());
	}

	public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		BlockPos up = pos.up();

		if (this.warped) {
			WorldGenNether120.forestVegetation(worldIn, rand, up, true, 3, 1);
			WorldGenNether120.netherSprouts(worldIn, rand, up, 3, 1);

			if (rand.nextInt(8) == 0) {
				WorldGenNether120.twistingVines(worldIn, rand, up, 3, 1, 2);
			}
		} else {
			WorldGenNether120.forestVegetation(worldIn, rand, up, false, 3, 1);
		}
	}

	/**
	 * 1.20's NetherrackBlock: bone meal on netherrack next to nylium turns it into
	 * that nylium (either kind at random when both touch it). Called from ItemDye.
	 */
	public static boolean growNetherrack(World world, BlockPos pos) {
		if (!world.isAirBlock(pos.up())) {
			return false;
		}

		boolean crimson = false, warpedNear = false;

		for (BlockPos p : BlockPos.getAllInBox(pos.add(-1, -1, -1), pos.add(1, 1, 1))) {
			Block b = world.getBlockState(p).getBlock();

			if (b == AeroBlocks.CRIMSON_NYLIUM) {
				crimson = true;
			} else if (b == AeroBlocks.WARPED_NYLIUM) {
				warpedNear = true;
			}
		}

		if (!crimson && !warpedNear) {
			return false;
		}

		if (!world.isRemote) {
			boolean w = warpedNear && crimson ? world.rand.nextBoolean() : warpedNear;
			world.setBlockState(pos, (w ? AeroBlocks.WARPED_NYLIUM : AeroBlocks.CRIMSON_NYLIUM).getDefaultState(), 3);
		}

		return true;
	}
}
