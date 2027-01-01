package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerLectern;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityLectern;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the lectern. A book and quill or written book
 * put on it can be read by anyone (and taken back); turning a page sends a
 * redstone pulse, and comparators read how far through the book it's open.
 */
public class BlockLectern extends BlockContainer {
	public static final String GUI_ID = "minecraft:lectern";
	public static final net.minecraft.block.properties.PropertyDirection FACING = BlockHorizontal.FACING;
	public static final PropertyBool POWERED = PropertyBool.create("powered");
	public static final PropertyBool HAS_BOOK = PropertyBool.create("has_book");
	private static final AxisAlignedBB BASE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.125D, 1.0D);
	private static final AxisAlignedBB POST = new AxisAlignedBB(0.25D, 0.125D, 0.25D, 0.75D, 0.875D, 0.75D);
	private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.9375D, 1.0D);

	public BlockLectern() {
		super(Material.WOOD, MapColor.WOOD);
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
				.withProperty(POWERED, Boolean.valueOf(false)).withProperty(HAS_BOOK, Boolean.valueOf(false)));
		this.setCreativeTab(CreativeTabs.REDSTONE);
		this.setHardness(2.5F);
		this.setSoundType(SoundType.WOOD);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACING, POWERED, HAS_BOOK });
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
				.withProperty(POWERED, Boolean.valueOf((meta & 4) != 0))
				.withProperty(HAS_BOOK, Boolean.valueOf((meta & 8) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(FACING).getHorizontalIndex() | (state.getValue(POWERED).booleanValue() ? 4 : 0)
				| (state.getValue(HAS_BOOK).booleanValue() ? 8 : 0);
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityLectern();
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

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHAPE;
	}

	public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos, AxisAlignedBB entityBox,
			java.util.List<AxisAlignedBB> collidingBoxes, Entity entityIn, boolean p_185477_7_) {
		addCollisionBoxToList(pos, entityBox, collidingBoxes, BASE);
		addCollisionBoxToList(pos, entityBox, collidingBoxes, POST);
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
	}

	public static boolean isBook(ItemStack stack) {
		return stack.getItem() == Items.WRITABLE_BOOK || stack.getItem() == Items.WRITTEN_BOOK;
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (!(te instanceof TileEntityLectern)) {
			return false;
		}

		TileEntityLectern lectern = (TileEntityLectern) te;

		if (state.getValue(HAS_BOOK).booleanValue()) {
			if (!worldIn.isRemote) {
				playerIn.displayGui(new AeroInteraction(GUI_ID, "container.lectern",
						(inv, player) -> new ContainerLectern(inv, lectern)));
			}

			return true;
		}

		ItemStack held = playerIn.getHeldItem(hand);

		if (isBook(held)) {
			if (!worldIn.isRemote) {
				putBook(worldIn, pos, state, held);

				if (!playerIn.capabilities.isCreativeMode) {
					held.func_190918_g(1);
				}
			}

			return true;
		}

		return false;
	}

	/** Puts (a copy of one of) this book on the lectern. */
	public static void putBook(World world, BlockPos pos, IBlockState state, ItemStack book) {
		TileEntity te = world.getTileEntity(pos);

		if (te instanceof TileEntityLectern && isBook(book)) {
			ItemStack one = book.copy();
			one.func_190920_e(1);
			((TileEntityLectern) te).setBook(one);
			world.setBlockState(pos, state.withProperty(HAS_BOOK, Boolean.valueOf(true)), 3);
			world.playSound((EntityPlayer) null, pos, AeroSounds.BOOK_PUT, SoundCategory.BLOCKS, 1.0F, 1.0F);
			world.notifyNeighborsOfStateChange(pos.down(), state.getBlock(), false);
		}
	}

	/** Takes the book off (to the player, or dropped). */
	public static void takeBook(World world, BlockPos pos, EntityPlayer player) {
		TileEntity te = world.getTileEntity(pos);
		IBlockState state = world.getBlockState(pos);

		if (!(te instanceof TileEntityLectern) || !(state.getBlock() instanceof BlockLectern)) {
			return;
		}

		ItemStack book = ((TileEntityLectern) te).getBook().copy();
		((TileEntityLectern) te).setBook(ItemStack.field_190927_a);
		world.setBlockState(pos, state.withProperty(HAS_BOOK, Boolean.valueOf(false)).withProperty(POWERED,
				Boolean.valueOf(false)), 3);
		world.notifyNeighborsOfStateChange(pos.down(), state.getBlock(), false);

		if (!book.func_190926_b() && (player == null || !player.inventory.addItemStackToInventory(book))) {
			EnumFacing f = state.getValue(FACING);
			EntityItem item = new EntityItem(world, pos.getX() + 0.5D + f.getFrontOffsetX() * 0.25D, pos.getY() + 1.0D,
					pos.getZ() + 0.5D + f.getFrontOffsetZ() * 0.25D, book);
			item.setDefaultPickupDelay();
			world.spawnEntityInWorld(item);
		}
	}

	/** A 2-tick redstone pulse, like 1.20's page turn. */
	public void signalPageChange(World world, BlockPos pos, IBlockState state) {
		world.setBlockState(pos, state.withProperty(POWERED, Boolean.valueOf(true)), 3);
		world.notifyNeighborsOfStateChange(pos.down(), this, false);
		world.scheduleUpdate(pos, this, 2);
		world.playSound((EntityPlayer) null, pos, AeroSounds.BOOK_PAGE_TURN, SoundCategory.BLOCKS, 1.0F, 1.0F);
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (state.getValue(POWERED).booleanValue()) {
			worldIn.setBlockState(pos, state.withProperty(POWERED, Boolean.valueOf(false)), 3);
			worldIn.notifyNeighborsOfStateChange(pos.down(), this, false);
		}
	}

	public boolean canProvidePower(IBlockState state) {
		return true;
	}

	public int getWeakPower(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos, EnumFacing side) {
		return blockState.getValue(POWERED).booleanValue() ? 15 : 0;
	}

	public int getStrongPower(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos, EnumFacing side) {
		return side == EnumFacing.UP && blockState.getValue(POWERED).booleanValue() ? 15 : 0;
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState blockState, World worldIn, BlockPos pos) {
		TileEntity te = worldIn.getTileEntity(pos);
		return blockState.getValue(HAS_BOOK).booleanValue() && te instanceof TileEntityLectern
				? ((TileEntityLectern) te).getRedstoneSignal() : 0;
	}

	public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (te instanceof TileEntityLectern && ((TileEntityLectern) te).hasBook()) {
			spawnAsEntity(worldIn, pos, ((TileEntityLectern) te).getBook().copy());
		}

		if (state.getValue(POWERED).booleanValue()) {
			worldIn.notifyNeighborsOfStateChange(pos.down(), this, false);
		}

		super.breakBlock(worldIn, pos, state);
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation(state.getValue(FACING)));
	}
}
