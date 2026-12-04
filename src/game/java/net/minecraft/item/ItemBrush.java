package net.minecraft.item;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSuspicious;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBrushable;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Brush. Hold right-click on a block to brush it
 * (in 1.12, holding right-click repeats the use every 4 ticks, which gives the
 * brushing motion). On Suspicious Sand/Gravel it slowly uncovers the buried
 * item; every finished block costs 1 durability (64 total).
 */
public class ItemBrush extends Item {

	public ItemBrush() {
		this.setMaxStackSize(1);
		this.setMaxDamage(64);
		this.setCreativeTab(CreativeTabs.TOOLS);
	}

	public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		IBlockState state = worldIn.getBlockState(pos);
		Block block = state.getBlock();
		boolean gravel = block instanceof BlockSuspicious && ((BlockSuspicious) block).isGravel();

		if (worldIn.isRemote) {
			for (int i = 0; i < 4; ++i) {
				worldIn.spawnParticle(EnumParticleTypes.BLOCK_DUST, pos.getX() + hitX, pos.getY() + hitY,
						pos.getZ() + hitZ, facing.getFrontOffsetX() * 0.1D + (worldIn.rand.nextDouble() - 0.5D) * 0.1D,
						0.05D, facing.getFrontOffsetZ() * 0.1D + (worldIn.rand.nextDouble() - 0.5D) * 0.1D,
						Block.getStateId(state));
			}
		}

		worldIn.playSound(player, pos, gravel ? SoundEvents.BLOCK_GRAVEL_HIT : SoundEvents.BLOCK_SAND_HIT,
				SoundCategory.BLOCKS, 0.6F, 1.0F);

		if (!worldIn.isRemote && block instanceof BlockSuspicious) {
			TileEntity te = worldIn.getTileEntity(pos);

			if (te instanceof TileEntityBrushable && ((TileEntityBrushable) te).brush(worldIn, pos, facing)) {
				player.getHeldItem(hand).damageItem(1, player);
			}
		}

		return EnumActionResult.SUCCESS;
	}
}
