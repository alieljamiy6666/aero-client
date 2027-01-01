package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): 1.13's plain pumpkin, with no face. It's what
 * pumpkin stems grow and pumpkin patches have; shears carve it into a carved
 * pumpkin facing the side that was used (from the top or bottom, facing the
 * player), dropping 4 pumpkin seeds. Only carved pumpkins (1.12's "pumpkin")
 * make golems, can be worn, or become a jack o'lantern.
 */
public class BlockAeroPumpkin extends Block {
	public BlockAeroPumpkin() {
		super(Material.GOURD, MapColor.ADOBE);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
			EnumFacing side, float hitX, float hitY, float hitZ) {
		ItemStack stack = player.getHeldItem(hand);

		if (stack.getItem() != Items.SHEARS) {
			return false;
		}

		if (!world.isRemote) {
			// 1.20's PumpkinBlock.use
			EnumFacing face = side.getAxis() == EnumFacing.Axis.Y ? player.getHorizontalFacing().getOpposite() : side;
			world.playSound((EntityPlayer) null, pos, AeroSounds.PUMPKIN_CARVE, SoundCategory.BLOCKS, 1.0F, 1.0F);
			world.setBlockState(pos, Blocks.PUMPKIN.getDefaultState().withProperty(BlockHorizontal.FACING, face), 11);
			EntityItem seeds = new EntityItem(world, (double) pos.getX() + 0.5D + (double) face.getFrontOffsetX() * 0.65D,
					(double) pos.getY() + 0.1D, (double) pos.getZ() + 0.5D + (double) face.getFrontOffsetZ() * 0.65D,
					new ItemStack(Items.PUMPKIN_SEEDS, 4));
			seeds.motionX = 0.05D * (double) face.getFrontOffsetX() + world.rand.nextDouble() * 0.02D;
			seeds.motionY = 0.05D;
			seeds.motionZ = 0.05D * (double) face.getFrontOffsetZ() + world.rand.nextDouble() * 0.02D;
			world.spawnEntityInWorld(seeds);
			stack.damageItem(1, player);
			player.addStat(StatList.getObjectUseStats(Items.SHEARS));
		}

		return true;
	}
}
