package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): crying obsidian. Obsidian (a diamond pickaxe or
 * better, 50 hardness, 1200 blast resistance) with light 10 that drips purple
 * tears from its sides and bottom (1.20's CryingObsidianBlock.animateTick).
 */
public class BlockCryingObsidian extends Block {
	public BlockCryingObsidian() {
		super(Material.ROCK, MapColor.BLACK);
		this.setHardness(50.0F);
		this.setResistance(2000.0F);
		this.setLightLevel(10.0F / 15.0F);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (rand.nextInt(5) != 0) {
			return;
		}

		EnumFacing dir = EnumFacing.random(rand);

		if (dir == EnumFacing.UP) {
			return;
		}

		BlockPos side = pos.offset(dir);
		IBlockState next = worldIn.getBlockState(side);

		if (next.func_193401_d(worldIn, side, dir.getOpposite()) != BlockFaceShape.SOLID || !next.isOpaqueCube()) {
			double x = dir.getFrontOffsetX() == 0 ? rand.nextDouble() : 0.5D + (double) dir.getFrontOffsetX() * 0.6D;
			double y = dir.getFrontOffsetY() == 0 ? rand.nextDouble() : 0.5D + (double) dir.getFrontOffsetY() * 0.6D;
			double z = dir.getFrontOffsetZ() == 0 ? rand.nextDouble() : 0.5D + (double) dir.getFrontOffsetZ() * 0.6D;
			worldIn.spawnParticle(EnumParticleTypes.DRIPPING_OBSIDIAN_TEAR, (double) pos.getX() + x,
					(double) pos.getY() + y, (double) pos.getZ() + z, 0.0D, 0.0D, 0.0D);
		}
	}
}
