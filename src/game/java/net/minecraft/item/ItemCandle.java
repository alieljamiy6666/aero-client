package net.minecraft.item;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCandle;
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
 * Aero Client (Minecraft 1.20): a candle's item. Like 1.20, using it on a
 * candle of the same color (or next to one) adds a candle to it, up to four,
 * unless the player sneaks.
 */
public class ItemCandle extends ItemBlock {
	public ItemCandle(BlockCandle block) {
		super(block);
	}

	/** The position the candle would be added to, or null. */
	private BlockPos addTarget(World world, BlockPos pos, EnumFacing facing, EntityPlayer player) {
		if (player.isSneaking()) {
			return null;
		}

		if (this.canAddTo(world.getBlockState(pos))) {
			return pos;
		}

		BlockPos next = pos.offset(facing);
		return this.canAddTo(world.getBlockState(next)) ? next : null;
	}

	private boolean canAddTo(IBlockState state) {
		return state.getBlock() == this.block && ((Integer) state.getValue(BlockCandle.CANDLES)).intValue() < 4;
	}

	public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		BlockPos target = this.addTarget(world, pos, facing, player);
		ItemStack stack = player.getHeldItem(hand);

		if (target == null || stack.func_190926_b() || !player.canPlayerEdit(target, facing, stack)) {
			return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
		}

		IBlockState state = world.getBlockState(target);
		int candles = ((Integer) state.getValue(BlockCandle.CANDLES)).intValue();
		world.setBlockState(target, state.withProperty(BlockCandle.CANDLES, Integer.valueOf(candles + 1)), 11);
		SoundType sound = this.block.getSoundType();
		world.playSound(player, target, sound.getPlaceSound(), SoundCategory.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F,
				sound.getPitch() * 0.8F);

		if (!player.capabilities.isCreativeMode) {
			stack.func_190918_g(1);
		}

		return EnumActionResult.SUCCESS;
	}

	public boolean canPlaceBlockOnSide(World worldIn, BlockPos pos, EnumFacing side, EntityPlayer player,
			ItemStack stack) {
		return this.addTarget(worldIn, pos, side, player) != null
				|| super.canPlaceBlockOnSide(worldIn, pos, side, player, stack);
	}

	public static boolean isCandle(ItemStack stack) {
		return Block.getBlockFromItem(stack.getItem()) instanceof BlockCandle;
	}
}
