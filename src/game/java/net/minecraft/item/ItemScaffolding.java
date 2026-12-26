package net.minecraft.item;

import javax.annotation.Nullable;

import net.minecraft.block.BlockScaffolding;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): scaffolding's item (1.20's
 * ScaffoldingBlockItem). Used on scaffolding, it places the new piece at the
 * top of the column, or (clicking the top face) up to 7 blocks out in the
 * direction the player faces; sneaking places it against the clicked face.
 * Elsewhere it places normally, if it would be close enough to a support.
 */
public class ItemScaffolding extends ItemBlock {
	public ItemScaffolding(BlockScaffolding block) {
		super(block);
	}

	/** Where using the item at {@code pos} (the clicked block) on {@code face} puts the scaffolding, or null. */
	@Nullable
	private BlockPos target(World world, BlockPos pos, EnumFacing face, EntityPlayer player) {
		IBlockState clicked = world.getBlockState(pos);

		if (!BlockScaffolding.isScaffolding(clicked)) {
			BlockPos at = clicked.getBlock().isReplaceable(world, pos) ? pos : pos.offset(face);
			// (water: 1.20's scaffolding holds it)

			if (!BlockScaffolding.isScaffolding(world.getBlockState(at))) {
				return BlockScaffolding.getDistance(world, at) >= BlockScaffolding.MAX_DISTANCE ? null : at;
			}

			pos = at;
		}

		EnumFacing dir = player.isSneaking() ? face : (face == EnumFacing.UP ? player.getHorizontalFacing() : EnumFacing.UP);
		BlockPos m = pos.offset(dir);
		int i = 0;

		while (i < BlockScaffolding.MAX_DISTANCE) {
			if (m.getY() >= 256 || m.getY() < 0) {
				return null;
			}

			IBlockState s = world.getBlockState(m);

			if (!BlockScaffolding.isScaffolding(s)) {
				return s.getBlock().isReplaceable(world, m) || s.getMaterial().isReplaceable() ? m : null;
			}

			m = m.offset(dir);

			if (dir.getAxis().isHorizontal()) {
				++i;
			}
		}

		return null;
	}

	public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		BlockPos at = this.target(world, pos, facing, player);

		if (at == null || BlockScaffolding.getDistance(world, at) >= BlockScaffolding.MAX_DISTANCE) {
			return EnumActionResult.FAIL;
		}

		// the spot is air, water or replaceable: place right there
		return this.aeroPlaceAt(player, world, at, hand, facing, hitX, hitY, hitZ);
	}

	public boolean canPlaceBlockOnSide(World worldIn, BlockPos pos, EnumFacing side, EntityPlayer player,
			ItemStack stack) {
		BlockPos at = this.target(worldIn, pos, side, player);
		return at != null && BlockScaffolding.getDistance(worldIn, at) < BlockScaffolding.MAX_DISTANCE;
	}
}
