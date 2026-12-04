package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Aero Client (26.3 backport): Red Shrub, a decorative plant. Its red color
 * is part of the texture (it is not tinted by the biome).
 */
public class BlockRedShrub extends BlockBush {
	protected static final AxisAlignedBB SHRUB_AABB = new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.8125D,
			0.875D);

	public BlockRedShrub() {
		super(Material.PLANTS, MapColor.RED);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHRUB_AABB.func_191194_a(state.func_191059_e(source, pos));
	}

	public Block.EnumOffsetType getOffsetType() {
		return Block.EnumOffsetType.XZ;
	}
}
