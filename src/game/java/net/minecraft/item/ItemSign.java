package net.minecraft.item;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.BlockWallSign;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

public class ItemSign extends Item {
	/** Aero Client (Minecraft 1.20): the signs this item places (vanilla's oak signs by default). */
	private final net.minecraft.block.Block standing, wall;

	public ItemSign() {
		this(null, null);
	}

	public ItemSign(net.minecraft.block.Block standing, net.minecraft.block.Block wall) {
		this.standing = standing;
		this.wall = wall;
		this.maxStackSize = 16;
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	/** The standing sign it places. */
	public net.minecraft.block.Block standingBlock() {
		return this.standing();
	}

	private net.minecraft.block.Block standing() {
		return this.standing != null ? this.standing : Blocks.STANDING_SIGN;
	}

	private net.minecraft.block.Block wall() {
		return this.wall != null ? this.wall : Blocks.WALL_SIGN;
	}

	/**
	 * Called when a Block is right-clicked with this Item
	 */
	public EnumActionResult onItemUse(EntityPlayer stack, World playerIn, BlockPos worldIn, EnumHand pos,
			EnumFacing hand, float facing, float hitX, float hitY) {
		IBlockState iblockstate = playerIn.getBlockState(worldIn);
		boolean flag = iblockstate.getBlock().isReplaceable(playerIn, worldIn);

		if (hand != EnumFacing.DOWN && (iblockstate.getMaterial().isSolid() || flag)
				&& (!flag || hand == EnumFacing.UP)) {
			worldIn = worldIn.offset(hand);
			ItemStack itemstack = stack.getHeldItem(pos);

			if (stack.canPlayerEdit(worldIn, hand, itemstack)
					&& this.standing().canPlaceBlockAt(playerIn, worldIn)) {
				if (playerIn.isRemote) {
					return EnumActionResult.SUCCESS;
				} else {
					worldIn = flag ? worldIn.down() : worldIn;

					if (hand == EnumFacing.UP) {
						int i = MathHelper.floor((double) ((stack.rotationYaw + 180.0F) * 16.0F / 360.0F) + 0.5D) & 15;
						playerIn.setBlockState(worldIn, this.standing().getDefaultState()
								.withProperty(BlockStandingSign.ROTATION, Integer.valueOf(i)), 11);
					} else {
						playerIn.setBlockState(worldIn,
								this.wall().getDefaultState().withProperty(BlockWallSign.FACING, hand), 11);
					}

					TileEntity tileentity = playerIn.getTileEntity(worldIn);

					if (tileentity instanceof TileEntitySign
							&& !ItemBlock.setTileEntityNBT(playerIn, stack, worldIn, itemstack)) {
						stack.openEditSign((TileEntitySign) tileentity);
					}

					if (stack instanceof EntityPlayerMP) {
						CriteriaTriggers.field_193137_x.func_193173_a((EntityPlayerMP) stack, worldIn, itemstack);
					}

					itemstack.func_190918_g(1);
					return EnumActionResult.SUCCESS;
				}
			} else {
				return EnumActionResult.FAIL;
			}
		} else {
			return EnumActionResult.FAIL;
		}
	}
}
