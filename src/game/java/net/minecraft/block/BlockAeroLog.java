package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Aero Client: a log (or wood / bamboo block) for the Poplar, Cherry and Bamboo
 * sets. Right-click one with any axe to turn it into its stripped version.
 */
public class BlockAeroLog extends BlockLog {

	private final MapColor topColor;
	private final MapColor sideColor;
	private Block strippedVersion;

	public BlockAeroLog(MapColor topColor, MapColor sideColor) {
		this.topColor = topColor;
		this.sideColor = sideColor;
		this.setDefaultState(this.blockState.getBaseState().withProperty(LOG_AXIS, BlockLog.EnumAxis.Y));
	}

	/** The block an axe turns this into (null = already stripped). */
	public BlockAeroLog setStrippedVersion(Block stripped) {
		this.strippedVersion = stripped;
		return this;
	}

	public MapColor getMapColor(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return state.getValue(LOG_AXIS) == BlockLog.EnumAxis.Y ? this.topColor : this.sideColor;
	}

	public Block getStrippedBlock(IBlockState state) {
		return this.strippedVersion;
	}

	public IBlockState getStateFromMeta(int meta) {
		IBlockState iblockstate = this.getDefaultState();
		switch (meta & 12) {
		case 0:
			return iblockstate.withProperty(LOG_AXIS, BlockLog.EnumAxis.Y);
		case 4:
			return iblockstate.withProperty(LOG_AXIS, BlockLog.EnumAxis.X);
		case 8:
			return iblockstate.withProperty(LOG_AXIS, BlockLog.EnumAxis.Z);
		default:
			return iblockstate.withProperty(LOG_AXIS, BlockLog.EnumAxis.NONE);
		}
	}

	public int getMetaFromState(IBlockState state) {
		switch ((BlockLog.EnumAxis) state.getValue(LOG_AXIS)) {
		case X:
			return 4;
		case Z:
			return 8;
		case NONE:
			return 12;
		default:
			return 0;
		}
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { LOG_AXIS });
	}
}
