package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChiseledBookshelf;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Chiseled Bookshelf. Six slots on its front:
 * right-click an empty slot holding a book to put it in, right-click a full
 * slot to take the book out. The front faces the player who placed it.
 * Comparators read the last slot used (1-6). Breaking it drops the books.
 * Which slots are full comes from the block entity (getActualState), so the
 * 64 slot combinations x 4 directions all use Mojang's multipart model.
 */
public class BlockChiseledBookshelf extends BlockContainer {
	public static final PropertyDirection FACING = BlockHorizontal.FACING;
	public static final PropertyBool[] SLOTS = new PropertyBool[6];

	static {
		for (int i = 0; i < 6; ++i) {
			SLOTS[i] = PropertyBool.create("slot_" + i + "_occupied");
		}
	}

	public BlockChiseledBookshelf() {
		super(Material.WOOD, MapColor.WOOD);
		IBlockState state = this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH);
		for (PropertyBool slot : SLOTS) {
			state = state.withProperty(slot, Boolean.FALSE);
		}
		this.setDefaultState(state);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityChiseledBookshelf();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
			int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
	}

	/** Which of the 6 slots (0-5) the click at (hitX, hitY, hitZ) on {@code front} is, like 1.20. */
	public static int hitSlot(EnumFacing front, float hitX, float hitY, float hitZ) {
		float u;

		switch (front) {
		case NORTH:
			u = 1.0F - hitX;
			break;
		case SOUTH:
			u = hitX;
			break;
		case WEST:
			u = hitZ;
			break;
		default:
			u = 1.0F - hitZ;
			break;
		}

		int column = u < 0.375F ? 0 : u < 0.6875F ? 1 : 2;
		return column + (hitY >= 0.5F ? 0 : 3);
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		EnumFacing front = (EnumFacing) state.getValue(FACING);
		TileEntity te = worldIn.getTileEntity(pos);

		if (facing != front || !(te instanceof TileEntityChiseledBookshelf)) {
			return false;
		}

		TileEntityChiseledBookshelf shelf = (TileEntityChiseledBookshelf) te;
		int slot = hitSlot(front, hitX, hitY, hitZ);
		ItemStack held = playerIn.getHeldItem(hand);

		if (shelf.isOccupied(slot)) {
			if (!worldIn.isRemote) {
				ItemStack book = shelf.takeBook(slot);

				if (!playerIn.inventory.addItemStackToInventory(book)) {
					playerIn.dropItem(book, false);
				}

				worldIn.playSound((EntityPlayer) null, pos,
						book.getItem() == net.minecraft.init.Items.ENCHANTED_BOOK
								? net.minecraft.init.AeroSounds.CHISELED_BOOKSHELF_PICKUP_ENCHANTED
								: net.minecraft.init.AeroSounds.CHISELED_BOOKSHELF_PICKUP,
						SoundCategory.BLOCKS, 1.0F, 1.0F);
				worldIn.updateComparatorOutputLevel(pos, this);
			}

			return true;
		}

		if (!held.func_190926_b() && TileEntityChiseledBookshelf.isBook(held)) {
			if (!worldIn.isRemote) {
				ItemStack one = held.copy();
				one.func_190920_e(1);
				shelf.setBook(slot, one);

				if (!playerIn.capabilities.isCreativeMode) {
					held.func_190918_g(1);
				}

				worldIn.playSound((EntityPlayer) null, pos,
						one.getItem() == net.minecraft.init.Items.ENCHANTED_BOOK
								? net.minecraft.init.AeroSounds.CHISELED_BOOKSHELF_INSERT_ENCHANTED
								: net.minecraft.init.AeroSounds.CHISELED_BOOKSHELF_INSERT,
						SoundCategory.BLOCKS, 1.0F, 1.0F);
				worldIn.updateComparatorOutputLevel(pos, this);
			}

			return true;
		}

		return false;
	}

	public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (te instanceof TileEntityChiseledBookshelf) {
			for (ItemStack book : ((TileEntityChiseledBookshelf) te).getBooks()) {
				if (!book.func_190926_b()) {
					InventoryHelper.spawnItemStack(worldIn, pos.getX(), pos.getY(), pos.getZ(), book);
				}
			}

			worldIn.updateComparatorOutputLevel(pos, this);
		}

		super.breakBlock(worldIn, pos, state);
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState blockState, World worldIn, BlockPos pos) {
		TileEntity te = worldIn.getTileEntity(pos);
		return te instanceof TileEntityChiseledBookshelf ? ((TileEntityChiseledBookshelf) te).getLastSlot() + 1 : 0;
	}

	public IBlockState getActualState(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (te instanceof TileEntityChiseledBookshelf) {
			for (int i = 0; i < 6; ++i) {
				state = state.withProperty(SLOTS[i], Boolean.valueOf(((TileEntityChiseledBookshelf) te).isOccupied(i)));
			}
		}

		return state;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex();
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate((EnumFacing) state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(FACING)));
	}

	protected BlockStateContainer createBlockState() {
		IProperty<?>[] props = new IProperty<?>[7];
		props[0] = FACING;
		System.arraycopy(SLOTS, 0, props, 1, 6);
		return new BlockStateContainer(this, props);
	}
}
