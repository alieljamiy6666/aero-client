package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBell;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the bell. It stands on a floor, hangs from a
 * ceiling or one wall, or between two walls; rings (and swings) when hit on
 * the bell itself, by redstone, or by an arrow.
 */
public class BlockBell extends BlockContainer {
	public static final net.minecraft.block.properties.PropertyDirection FACING = BlockHorizontal.FACING;
	public static final PropertyEnum<Attachment> ATTACHMENT = PropertyEnum.<Attachment>create("attachment",
			Attachment.class);
	private static final AxisAlignedBB FLOOR_NS = new AxisAlignedBB(0.0D, 0.0D, 0.25D, 1.0D, 1.0D, 0.75D);
	private static final AxisAlignedBB FLOOR_EW = new AxisAlignedBB(0.25D, 0.0D, 0.0D, 0.75D, 1.0D, 1.0D);
	private static final AxisAlignedBB CEILING = new AxisAlignedBB(0.25D, 0.25D, 0.25D, 0.75D, 1.0D, 0.75D);

	public static enum Attachment implements IStringSerializable {
		FLOOR("floor"), CEILING("ceiling"), SINGLE_WALL("single_wall"), DOUBLE_WALL("double_wall");

		private final String name;

		private Attachment(String name) {
			this.name = name;
		}

		public String getName() {
			return this.name;
		}

		public String toString() {
			return this.name;
		}
	}

	public BlockBell() {
		super(Material.IRON, MapColor.GOLD);
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
				.withProperty(ATTACHMENT, Attachment.FLOOR));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setHardness(5.0F);
		this.setSoundType(SoundType.ANVIL);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { ATTACHMENT, FACING });
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
				.withProperty(ATTACHMENT, Attachment.values()[(meta >> 2) & 3]);
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(FACING).getHorizontalIndex() | state.getValue(ATTACHMENT).ordinal() << 2;
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityBell();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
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

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		boolean x = state.getValue(FACING).getAxis() == EnumFacing.Axis.X;

		switch (state.getValue(ATTACHMENT)) {
		case FLOOR:
			return x ? FLOOR_EW : FLOOR_NS;
		case CEILING:
			return CEILING;
		default:
			return x ? FLOOR_EW : FLOOR_NS;
		}
	}

	/** Which way its support is (down for the floor, up for the ceiling, its facing for a wall). */
	private static EnumFacing support(IBlockState state) {
		switch (state.getValue(ATTACHMENT)) {
		case FLOOR:
			return EnumFacing.DOWN;
		case CEILING:
			return EnumFacing.UP;
		default:
			return state.getValue(FACING);
		}
	}

	private static boolean sturdy(World world, BlockPos pos, EnumFacing towards) {
		BlockPos at = pos.offset(towards);
		IBlockState s = world.getBlockState(at);
		return s.func_193401_d(world, at, towards.getOpposite()) == BlockFaceShape.SOLID;
	}

	private static boolean canSurvive(World world, BlockPos pos, IBlockState state) {
		if (state.getValue(ATTACHMENT) == Attachment.DOUBLE_WALL) {
			EnumFacing f = state.getValue(FACING);
			return sturdy(world, pos, f) && sturdy(world, pos, f.getOpposite());
		}

		return sturdy(world, pos, support(state));
	}

	public boolean canPlaceBlockOnSide(World worldIn, BlockPos pos, EnumFacing side) {
		return super.canPlaceBlockOnSide(worldIn, pos, side) && this.placement(worldIn, pos, side, EnumFacing.NORTH) != null;
	}

	/** 1.20's BellBlock.getStateForPlacement (null if it can't go there). */
	private IBlockState placement(World world, BlockPos pos, EnumFacing side, EnumFacing look) {
		if (side.getAxis() == EnumFacing.Axis.Y) {
			IBlockState s = this.getDefaultState().withProperty(ATTACHMENT,
					side == EnumFacing.DOWN ? Attachment.CEILING : Attachment.FLOOR).withProperty(FACING, look);
			return canSurvive(world, pos, s) ? s : null;
		}

		EnumFacing f = side.getOpposite();
		boolean both = sturdy(world, pos, f) && sturdy(world, pos, side);
		IBlockState s = this.getDefaultState().withProperty(FACING, f).withProperty(ATTACHMENT,
				both ? Attachment.DOUBLE_WALL : Attachment.SINGLE_WALL);

		if (canSurvive(world, pos, s)) {
			return s;
		}

		s = s.withProperty(ATTACHMENT, sturdy(world, pos, EnumFacing.DOWN) ? Attachment.FLOOR : Attachment.CEILING);
		return canSurvive(world, pos, s) ? s : null;
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		IBlockState s = this.placement(worldIn, pos, facing, placer.getHorizontalFacing());
		return s != null ? s : this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing());
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (worldIn.isRemote) {
			return;
		}

		if (!canSurvive(worldIn, pos, state)) {
			if (state.getValue(ATTACHMENT) == Attachment.DOUBLE_WALL) {
				EnumFacing f = state.getValue(FACING);
				EnumFacing keep = sturdy(worldIn, pos, f) ? f : f.getOpposite();
				IBlockState single = state.withProperty(ATTACHMENT, Attachment.SINGLE_WALL).withProperty(FACING, keep);

				if (canSurvive(worldIn, pos, single)) {
					worldIn.setBlockState(pos, single, 3);
					return;
				}
			}

			this.dropBlockAsItem(worldIn, pos, state, 0);
			worldIn.setBlockToAir(pos);
			return;
		}

		boolean powered = worldIn.isBlockPowered(pos);
		TileEntity te = worldIn.getTileEntity(pos);

		if (te instanceof TileEntityBell && powered != ((TileEntityBell) te).powered) {
			if (powered) {
				this.ring(worldIn, pos, null);
			}

			((TileEntityBell) te).powered = powered;
		}
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (!this.isProperHit(state, facing, hitY)) {
			return false;
		}

		if (!worldIn.isRemote) {
			this.ring(worldIn, pos, facing);
		}

		return true;
	}

	/** 1.20: an arrow (or other projectile) hitting the bell rings it. */
	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		if (!worldIn.isRemote && entityIn instanceof net.minecraft.entity.projectile.EntityArrow) {
			TileEntity te = worldIn.getTileEntity(pos);

			if (te instanceof TileEntityBell && (!((TileEntityBell) te).shaking || ((TileEntityBell) te).ticks > 5)) {
				EnumFacing d = EnumFacing.getFacingFromVector((float) -entityIn.motionX, 0.0F, (float) -entityIn.motionZ);
				this.ring(worldIn, pos, d.getAxis() == EnumFacing.Axis.Y ? null : d);
			}
		}
	}

	/** 1.20: only hits on the bell itself (below its top, from the sides it swings to) ring it. */
	private boolean isProperHit(IBlockState state, EnumFacing side, float y) {
		if (side.getAxis() == EnumFacing.Axis.Y || y > 0.8124F) {
			return false;
		}

		EnumFacing f = state.getValue(FACING);

		switch (state.getValue(ATTACHMENT)) {
		case FLOOR:
			return f.getAxis() == side.getAxis();
		case SINGLE_WALL:
		case DOUBLE_WALL:
			return f.getAxis() != side.getAxis();
		default:
			return true;
		}
	}

	/** Rings: the swing (seen by everyone) and 1.20's sound. */
	public boolean ring(World world, BlockPos pos, EnumFacing direction) {
		TileEntity te = world.getTileEntity(pos);

		if (!world.isRemote && te instanceof TileEntityBell) {
			EnumFacing d = direction != null ? direction : world.getBlockState(pos).getValue(FACING);
			world.addBlockEvent(pos, this, 1, d.getIndex());
			world.playSound((EntityPlayer) null, pos, AeroSounds.BELL_USE, SoundCategory.BLOCKS, 2.0F, 1.0F);
			return true;
		}

		return false;
	}

	public boolean eventReceived(IBlockState state, World worldIn, BlockPos pos, int id, int param) {
		TileEntity te = worldIn.getTileEntity(pos);
		return te != null && te.receiveClientEvent(id, param);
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
