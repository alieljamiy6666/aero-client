package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ContainerGrindstone;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the grindstone. Like 1.20's it sits on a
 * floor, wall or ceiling (or nothing at all) and opens the grindstone menu.
 */
public class BlockGrindstone extends BlockHorizontal {
	public static final String GUI_ID = "minecraft:grindstone";
	public static final PropertyEnum<Face> FACE = PropertyEnum.<Face>create("face", Face.class);
	private static final AxisAlignedBB FLOOR_NS = new AxisAlignedBB(0.125D, 0.0D, 0.0D, 0.875D, 1.0D, 1.0D);
	private static final AxisAlignedBB FLOOR_EW = new AxisAlignedBB(0.0D, 0.0D, 0.125D, 1.0D, 1.0D, 0.875D);
	private static final AxisAlignedBB WALL_NS = new AxisAlignedBB(0.125D, 0.0D, 0.0D, 0.875D, 1.0D, 1.0D);
	private static final AxisAlignedBB WALL_EW = new AxisAlignedBB(0.0D, 0.0D, 0.125D, 1.0D, 1.0D, 0.875D);

	public static enum Face implements IStringSerializable {
		FLOOR("floor"), WALL("wall"), CEILING("ceiling");

		private final String name;

		private Face(String name) {
			this.name = name;
		}

		public String getName() {
			return this.name;
		}

		public String toString() {
			return this.name;
		}
	}

	public BlockGrindstone() {
		super(Material.ROCK);
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
				.withProperty(FACE, Face.WALL));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setHardness(2.0F);
		this.setResistance(6.0F);
		this.setSoundType(SoundType.STONE);
	}

	public MapColor getMapColor(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return MapColor.IRON;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACE, FACING });
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
				.withProperty(FACE, Face.values()[Math.min(2, (meta >> 2) & 3)]);
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(FACING).getHorizontalIndex() | state.getValue(FACE).ordinal() << 2;
	}

	/** On the side clicked: a floor, a ceiling, or a wall it faces away from. */
	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		if (facing == EnumFacing.UP) {
			return this.getDefaultState().withProperty(FACE, Face.FLOOR).withProperty(FACING, placer.getHorizontalFacing());
		} else if (facing == EnumFacing.DOWN) {
			return this.getDefaultState().withProperty(FACE, Face.CEILING).withProperty(FACING,
					placer.getHorizontalFacing());
		}

		return this.getDefaultState().withProperty(FACE, Face.WALL).withProperty(FACING, facing);
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (!worldIn.isRemote) {
			final World w = worldIn;
			final BlockPos p = pos;
			playerIn.displayGui(new AeroInteraction(GUI_ID, "container.grindstone_title",
					(inv, player) -> new ContainerGrindstone(inv, w, p)));
		}

		return true;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		boolean ns = state.getValue(FACING).getAxis() == EnumFacing.Axis.Z;

		if (state.getValue(FACE) == Face.WALL) {
			return ns ? WALL_EW : WALL_NS;
		}

		return ns ? FLOOR_NS : FLOOR_EW;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation(state.getValue(FACING)));
	}

	/** (its textures have see-through parts) */
	public net.minecraft.util.BlockRenderLayer getBlockLayer() {
		return net.minecraft.util.BlockRenderLayer.CUTOUT;
	}
}
