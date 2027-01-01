package net.minecraft.block;

import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Aero Client (Minecraft 1.20): a simple one-block flower (the Torchflower).
 * Vanilla 1.12 flowers are tied to a fixed list, so this is its own block. It
 * grows on grass, dirt and farmland like other flowers.
 */
public class BlockAeroFlower extends BlockBush {
	private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.3125D, 0.0D, 0.3125D, 0.6875D, 0.625D,
			0.6875D);

	public BlockAeroFlower() {
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHAPE.func_191194_a(state.func_191059_e(source, pos));
	}

	public Block.EnumOffsetType getOffsetType() {
		return Block.EnumOffsetType.XZ;
	}
}
