package net.minecraft.item;

import net.minecraft.block.AeroBlocks11;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): sweet berries. Eaten (2 hunger), or planted
 * as a sweet berry bush on dirt-like blocks.
 */
public class ItemSweetBerries extends ItemFood {
	public ItemSweetBerries() {
		super(2, 0.1F, false);
		this.setUnlocalizedName("sweetBerries");
	}

	public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		ItemStack stack = player.getHeldItem(hand);
		BlockPos at = worldIn.getBlockState(pos).getBlock().isReplaceable(worldIn, pos) ? pos : pos.offset(facing);

		if (!player.canPlayerEdit(at, facing, stack) || !worldIn.getBlockState(at).getBlock().isReplaceable(worldIn, at)
				|| !AeroBlocks11.SWEET_BERRY_BUSH.canPlaceBlockAt(worldIn, at)) {
			return EnumActionResult.PASS;
		}

		IBlockState state = AeroBlocks11.SWEET_BERRY_BUSH.getDefaultState();
		worldIn.setBlockState(at, state, 11);
		SoundType sound = AeroBlocks11.SWEET_BERRY_BUSH.getSoundType();
		worldIn.playSound(player, at, sound.getPlaceSound(), SoundCategory.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F,
				sound.getPitch() * 0.8F);

		if (!player.capabilities.isCreativeMode) {
			stack.func_190918_g(1);
		}

		return EnumActionResult.SUCCESS;
	}
}
