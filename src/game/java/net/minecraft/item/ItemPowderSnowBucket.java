package net.minecraft.item;

import net.minecraft.block.AeroBlocks11b;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Aero Client (Minecraft 1.20): the powder snow bucket places powder snow, leaving an empty bucket. */
public class ItemPowderSnowBucket extends Item {
	public ItemPowderSnowBucket() {
		this.setMaxStackSize(1);
		this.setCreativeTab(CreativeTabs.MISC);
		this.setUnlocalizedName("powderSnowBucket");
	}

	public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
			float hitX, float hitY, float hitZ) {
		IBlockState s = world.getBlockState(pos);

		if (!s.getBlock().isReplaceable(world, pos)) {
			pos = pos.offset(facing);
		}

		ItemStack held = player.getHeldItem(hand);

		if (!player.canPlayerEdit(pos, facing, held)
				|| !world.func_190527_a(AeroBlocks11b.POWDER_SNOW, pos, false, facing, (net.minecraft.entity.Entity) null)) {
			return EnumActionResult.FAIL;
		}

		if (!world.isRemote) {
			world.setBlockState(pos, AeroBlocks11b.POWDER_SNOW.getDefaultState(), 11);
			world.playSound((EntityPlayer) null, pos, AeroSounds.BUCKET_EMPTY_POWDER_SNOW, SoundCategory.BLOCKS, 1.0F,
					1.0F);

			if (!player.capabilities.isCreativeMode) {
				player.setHeldItem(hand, new ItemStack(Items.BUCKET));
			}
		}

		return EnumActionResult.SUCCESS;
	}
}
