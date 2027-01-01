package net.minecraft.item;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBamboo;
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
 * Aero Client: the Bamboo item. Placed on the ground it becomes a Bamboo
 * Shoot; placed on bamboo it extends the stalk (like 1.20).
 */
public class ItemBamboo extends ItemBlock {

	public ItemBamboo(Block block) {
		super(block);
	}

	public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (!worldIn.getBlockState(pos).getBlock().isReplaceable(worldIn, pos)) {
			pos = pos.offset(facing);
		}

		ItemStack stack = player.getHeldItem(hand);

		if (stack.func_190926_b() || !player.canPlayerEdit(pos, facing, stack)
				|| !worldIn.getBlockState(pos).getBlock().isReplaceable(worldIn, pos)) {
			return EnumActionResult.FAIL;
		}

		IBlockState state = BlockBamboo.stateForPlacement(worldIn, pos);

		if (state == null || !worldIn.func_190527_a(state.getBlock(), pos, false, facing, (net.minecraft.entity.Entity) null)) {
			return EnumActionResult.FAIL;
		}

		if (worldIn.setBlockState(pos, state, 11)) {
			SoundType sound = SoundType.WOOD;
			worldIn.playSound(player, pos, sound.getPlaceSound(), SoundCategory.BLOCKS,
					(sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
			stack.func_190918_g(1);
		}

		return EnumActionResult.SUCCESS;
	}
}
