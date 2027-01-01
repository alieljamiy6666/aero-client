package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ContainerCartographyTable;
import net.minecraft.inventory.ContainerLoom;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the loom (it faces the player who placed it)
 * and the cartography table, wooden blocks that open their menus.
 */
public abstract class BlockAeroWorkstation extends Block {
	protected BlockAeroWorkstation() {
		super(Material.WOOD, MapColor.WOOD);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setHardness(2.5F);
		this.setSoundType(SoundType.WOOD);
	}

	public static class Loom extends BlockAeroWorkstation {
		public static final String GUI_ID = "minecraft:loom";

		public Loom() {
			this.setDefaultState(this.blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { BlockHorizontal.FACING });
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(meta & 3));
		}

		public int getMetaFromState(IBlockState state) {
			return state.getValue(BlockHorizontal.FACING).getHorizontalIndex();
		}

		public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
				float hitZ, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(BlockHorizontal.FACING, placer.getHorizontalFacing().getOpposite());
		}

		public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
				EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
			if (!worldIn.isRemote) {
				final World w = worldIn;
				final BlockPos p = pos;
				playerIn.displayGui(new AeroInteraction(GUI_ID, "container.loom", (inv, player) -> new ContainerLoom(inv, w, p)));
			}

			return true;
		}

		public IBlockState withRotation(IBlockState state, Rotation rot) {
			return state.withProperty(BlockHorizontal.FACING, rot.rotate(state.getValue(BlockHorizontal.FACING)));
		}

		public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
			return state.withRotation(mirrorIn.toRotation(state.getValue(BlockHorizontal.FACING)));
		}
	}

	public static class CartographyTable extends BlockAeroWorkstation {
		public static final String GUI_ID = "minecraft:cartography_table";

		public MapColor getMapColor(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
			return MapColor.BROWN;
		}

		public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
				EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
			if (!worldIn.isRemote) {
				final World w = worldIn;
				final BlockPos p = pos;
				playerIn.displayGui(new AeroInteraction(GUI_ID, "container.cartography_table",
						(inv, player) -> new ContainerCartographyTable(inv, w, p)));
			}

			return true;
		}
	}
}
