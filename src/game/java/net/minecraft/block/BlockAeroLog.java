package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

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

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (this.strippedVersion == null) {
			return false;
		}
		ItemStack held = playerIn.getHeldItem(hand);
		if (!(held.getItem() instanceof ItemAxe)) {
			return false;
		}
		worldIn.playSound(playerIn, pos, SoundEvents.ITEM_SHOVEL_FLATTEN, SoundCategory.BLOCKS, 1.0F, 1.0F);
		if (!worldIn.isRemote) {
			worldIn.setBlockState(pos, this.strippedVersion.getDefaultState().withProperty(LOG_AXIS,
					state.getValue(LOG_AXIS)), 11);
			held.damageItem(1, playerIn);
		}
		return true;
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
