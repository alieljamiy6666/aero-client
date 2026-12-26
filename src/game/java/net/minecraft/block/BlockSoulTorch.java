package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the soul torch. A torch (standing or on a wall,
 * like 1.12's torch) with light 10 and 1.20's blue soul fire flame.
 */
public class BlockSoulTorch extends BlockTorch {
	public BlockSoulTorch() {
		this.setLightLevel(10.0F / 15.0F);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		EnumFacing facing = (EnumFacing) stateIn.getValue(FACING);
		double x = (double) pos.getX() + 0.5D;
		double y = (double) pos.getY() + 0.7D;
		double z = (double) pos.getZ() + 0.5D;

		if (facing.getAxis().isHorizontal()) {
			EnumFacing back = facing.getOpposite();
			x += 0.27D * (double) back.getFrontOffsetX();
			y += 0.22D;
			z += 0.27D * (double) back.getFrontOffsetZ();
		}

		worldIn.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0.0D, 0.0D, 0.0D);
		worldIn.spawnParticle(EnumParticleTypes.SOUL_FIRE_FLAME, x, y, z, 0.0D, 0.0D, 0.0D);
	}
}
