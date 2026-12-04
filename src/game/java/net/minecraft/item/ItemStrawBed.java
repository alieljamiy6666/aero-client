package net.minecraft.item;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (26.3 backport): places a two-block Straw Bed, like a normal
 * bed item but stackable (16) and without colors.
 */
public class ItemStrawBed extends Item {

	public ItemStrawBed() {
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setMaxStackSize(16);
	}

	public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (worldIn.isRemote) {
			return EnumActionResult.SUCCESS;
		} else if (facing != EnumFacing.UP) {
			return EnumActionResult.FAIL;
		}

		IBlockState clicked = worldIn.getBlockState(pos);
		Block block = clicked.getBlock();
		boolean replaceable = block.isReplaceable(worldIn, pos);

		if (!replaceable) {
			pos = pos.up();
		}

		int i = MathHelper.floor((double) (player.rotationYaw * 4.0F / 360.0F) + 0.5D) & 3;
		EnumFacing enumfacing = EnumFacing.getHorizontal(i);
		BlockPos headPos = pos.offset(enumfacing);
		ItemStack itemstack = player.getHeldItem(hand);

		if (!player.canPlayerEdit(pos, facing, itemstack) || !player.canPlayerEdit(headPos, facing, itemstack)) {
			return EnumActionResult.FAIL;
		}

		IBlockState headOld = worldIn.getBlockState(headPos);
		boolean footFree = replaceable || worldIn.isAirBlock(pos);
		boolean headFree = headOld.getBlock().isReplaceable(worldIn, headPos) || worldIn.isAirBlock(headPos);

		if (footFree && headFree && worldIn.getBlockState(pos.down()).isFullyOpaque()
				&& worldIn.getBlockState(headPos.down()).isFullyOpaque()) {
			IBlockState foot = Blocks.STRAW_BED.getDefaultState().withProperty(BlockBed.OCCUPIED, Boolean.valueOf(false))
					.withProperty(BlockHorizontal.FACING, enumfacing)
					.withProperty(BlockBed.PART, BlockBed.EnumPartType.FOOT);
			worldIn.setBlockState(pos, foot, 10);
			worldIn.setBlockState(headPos, foot.withProperty(BlockBed.PART, BlockBed.EnumPartType.HEAD), 10);
			SoundType soundtype = Blocks.STRAW_BED.getSoundType();
			worldIn.playSound((EntityPlayer) null, pos, soundtype.getPlaceSound(), SoundCategory.BLOCKS,
					(soundtype.getVolume() + 1.0F) / 2.0F, soundtype.getPitch() * 0.8F);
			worldIn.notifyNeighborsRespectDebug(pos, block, false);
			worldIn.notifyNeighborsRespectDebug(headPos, headOld.getBlock(), false);
			itemstack.func_190918_g(1);
			return EnumActionResult.SUCCESS;
		}

		return EnumActionResult.FAIL;
	}
}
