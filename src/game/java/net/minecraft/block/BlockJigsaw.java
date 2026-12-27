package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityJigsaw;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.14's jigsaw block (operators): faces the way it was placed (its
 * orientation: the front, and the top for the lock), and opens its editor (pool, name, target name, what it turns
 * into, joint type, and generating from it).
 */
public class BlockJigsaw extends BlockContainer {
	/** 1.20's FrontAndTop. */
	public static enum Orientation implements IStringSerializable {
		DOWN_EAST(EnumFacing.DOWN, EnumFacing.EAST), DOWN_NORTH(EnumFacing.DOWN, EnumFacing.NORTH), DOWN_SOUTH(EnumFacing.DOWN, EnumFacing.SOUTH),
		DOWN_WEST(EnumFacing.DOWN, EnumFacing.WEST), UP_EAST(EnumFacing.UP, EnumFacing.EAST), UP_NORTH(EnumFacing.UP, EnumFacing.NORTH),
		UP_SOUTH(EnumFacing.UP, EnumFacing.SOUTH), UP_WEST(EnumFacing.UP, EnumFacing.WEST), WEST_UP(EnumFacing.WEST, EnumFacing.UP),
		EAST_UP(EnumFacing.EAST, EnumFacing.UP), NORTH_UP(EnumFacing.NORTH, EnumFacing.UP), SOUTH_UP(EnumFacing.SOUTH, EnumFacing.UP);

		public final EnumFacing front, top;

		Orientation(EnumFacing front, EnumFacing top) {
			this.front = front;
			this.top = top;
		}

		public String getName() {
			return this.name().toLowerCase(java.util.Locale.ROOT);
		}

		public static Orientation of(EnumFacing front, EnumFacing top) {
			for (Orientation o : values()) {
				if (o.front == front && o.top == top) {
					return o;
				}
			}

			return NORTH_UP;
		}
	}

	public static final PropertyEnum<Orientation> ORIENTATION = PropertyEnum.<Orientation>create("orientation", Orientation.class);

	public BlockJigsaw() {
		super(Material.IRON, MapColor.SILVER);
		this.setDefaultState(this.blockState.getBaseState().withProperty(ORIENTATION, Orientation.NORTH_UP));
		this.setBlockUnbreakable();
		this.setResistance(6000000.0F);
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityJigsaw();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	/** 1.20's JigsawBlock.getStateForPlacement: the front is the face clicked; on a floor or ceiling the top faces back. */
	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta,
			EntityLivingBase placer) {
		EnumFacing top = facing.getAxis() == EnumFacing.Axis.Y ? placer.getHorizontalFacing().getOpposite() : EnumFacing.UP;
		return this.getDefaultState().withProperty(ORIENTATION, Orientation.of(facing, top));
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn, EnumHand hand, EnumFacing side,
			float hitX, float hitY, float hitZ) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (!(te instanceof TileEntityJigsaw) || !playerIn.canUseCommandBlock()) {
			return false;
		}

		if (worldIn.isRemote) {
			playerIn.aeroOpenJigsaw((TileEntityJigsaw) te);
		}

		return true;
	}

	public IBlockState getStateFromMeta(int meta) {
		Orientation[] o = Orientation.values();
		return this.getDefaultState().withProperty(ORIENTATION, o[meta >= 0 && meta < o.length ? meta : 10]);
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(ORIENTATION).ordinal();
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		Orientation o = state.getValue(ORIENTATION);
		return state.withProperty(ORIENTATION, Orientation.of(rot.rotate(o.front), rot.rotate(o.top)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		Orientation o = state.getValue(ORIENTATION);
		return state.withProperty(ORIENTATION, Orientation.of(mirrorIn.mirror(o.front), mirrorIn.mirror(o.top)));
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { ORIENTATION });
	}
}
