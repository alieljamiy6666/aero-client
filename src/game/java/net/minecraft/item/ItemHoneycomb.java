package net.minecraft.item;

import net.minecraft.block.AeroCopper;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Honeycomb, sheared from a full beehive or bee
 * nest. Use it on copper to wax it (it stops weathering; an axe scrapes the wax
 * off). Also makes beehives and honeycomb blocks.
 */
public class ItemHoneycomb extends Item {
	public ItemHoneycomb() {
		this.setCreativeTab(CreativeTabs.MATERIALS);
	}

	public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		IBlockState state = worldIn.getBlockState(pos);

		if (worldIn.isRemote && net.minecraft.init.AeroClientState.multiplayer) {
			return EnumActionResult.PASS;
		}

		if (AeroCopper.wax(worldIn, pos, state, player)) {
			if (!player.capabilities.isCreativeMode) {
				player.getHeldItem(hand).func_190918_g(1);
			}

			return EnumActionResult.SUCCESS;
		}

		return EnumActionResult.PASS;
	}
}
