package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Block of Amethyst. It chimes when an arrow
 * (or anything else shot) hits it, and when you walk on it (see
 * {@link Entity#playStepSound}).
 */
public class BlockAmethyst extends Block {
	public BlockAmethyst() {
		super(Material.ROCK, MapColor.PURPLE);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		if (!worldIn.isRemote && entityIn instanceof IProjectile) {
			worldIn.playSound((EntityPlayer) null, pos, this.getSoundType().getHitSound(), SoundCategory.BLOCKS, 1.0F,
					0.5F + worldIn.rand.nextFloat() * 1.2F);
			worldIn.playSound((EntityPlayer) null, pos, AeroSounds.AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 1.0F,
					0.5F + worldIn.rand.nextFloat() * 1.2F);
		}
	}
}
