package net.minecraft.item;

import net.minecraft.block.BlockHangingSign;
import net.minecraft.block.BlockWallHangingSign;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Hanging Sign item. Click the underside of a
 * block to hang it from the ceiling, or the side of a block to hang it from a
 * plank sticking out of the wall. Then type its text (like a normal sign).
 */
public class ItemHangingSign extends ItemBlock {
	private final BlockWallHangingSign wall;

	public ItemHangingSign(BlockHangingSign ceiling, BlockWallHangingSign wall) {
		super(ceiling);
		this.wall = wall;
	}

	public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (facing == EnumFacing.UP) {
			return EnumActionResult.FAIL;
		}

		ItemStack stack = player.getHeldItem(hand);
		BlockPos place = worldIn.getBlockState(pos).getBlock().isReplaceable(worldIn, pos) ? pos : pos.offset(facing);

		if (stack.func_190926_b() || !player.canPlayerEdit(place, facing, stack)
				|| !worldIn.getBlockState(place).getBlock().isReplaceable(worldIn, place)) {
			return EnumActionResult.FAIL;
		}

		IBlockState state = facing == EnumFacing.DOWN
				? ((BlockHangingSign) this.block).placementState(worldIn, place, player)
				: this.wall.placementState(worldIn, place, facing, player);

		if (state == null && facing != EnumFacing.DOWN) {
			// side of a block but nothing to hold a wall sign: hang it from above instead, if possible
			state = ((BlockHangingSign) this.block).placementState(worldIn, place, player);
		}

		if (state == null
				|| !worldIn.func_190527_a(state.getBlock(), place, false, facing, (net.minecraft.entity.Entity) null)
				|| !worldIn.setBlockState(place, state, 11)) {
			return EnumActionResult.FAIL;
		}

		SoundType sound = state.getBlock().getSoundType();
		worldIn.playSound(player, place, sound.getPlaceSound(), SoundCategory.BLOCKS,
				(sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
		TileEntity te = worldIn.getTileEntity(place);

		// Only the server opens the editor (it sends the client a "sign editor open" packet).
		// Opening it on the client right away would pause singleplayer before the server
		// has even placed the sign, and the editor would then open a second time.
		if (!worldIn.isRemote && te instanceof TileEntitySign
				&& !ItemBlock.setTileEntityNBT(worldIn, player, place, stack)) {
			player.openEditSign((TileEntitySign) te);
		}

		stack.func_190918_g(1);
		return EnumActionResult.SUCCESS;
	}
}
