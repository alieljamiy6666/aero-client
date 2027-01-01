package net.minecraft.block;

import java.util.List;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.item.EntityCushionSeat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (26.3 backport): Cushion, in all 16 colors (color = metadata).
 * Right-click it to sit down; sneak to stand up. Sitting uses an invisible
 * {@link EntityCushionSeat} that removes itself when you get up or the
 * cushion is broken.
 */
public class BlockCushion extends Block {
	public static final PropertyEnum<EnumDyeColor> COLOR = PropertyEnum.<EnumDyeColor>create("color",
			EnumDyeColor.class);
	/** The 26.3 cushion is a full-width pad, 4 pixels tall. */
	public static final double HEIGHT = 4.0D / 16.0D;
	protected static final AxisAlignedBB CUSHION_AABB = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, HEIGHT, 1.0D);

	public BlockCushion() {
		super(Material.CLOTH);
		this.setDefaultState(this.blockState.getBaseState().withProperty(COLOR, EnumDyeColor.WHITE));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return CUSHION_AABB;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (playerIn.isSneaking() || playerIn.isRiding()) {
			return false;
		}

		if (!worldIn.isRemote) {
			List<EntityCushionSeat> seats = worldIn.<EntityCushionSeat>getEntitiesWithinAABB(EntityCushionSeat.class,
					new AxisAlignedBB(pos));

			if (seats.isEmpty() && worldIn.isAirBlock(pos.up())) {
				EntityCushionSeat seat = new EntityCushionSeat(worldIn, (double) pos.getX() + 0.5D,
						(double) pos.getY() + EntityCushionSeat.SEAT_Y, (double) pos.getZ() + 0.5D);
				worldIn.spawnEntityInWorld(seat);
				playerIn.startRiding(seat);
			}
		}

		return true;
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos) && worldIn.getBlockState(pos.down()).isFullyOpaque();
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!worldIn.getBlockState(pos.down()).isFullyOpaque()) {
			this.dropBlockAsItem(worldIn, pos, state, 0);
			worldIn.setBlockToAir(pos);
		}
	}

	public int damageDropped(IBlockState state) {
		return ((EnumDyeColor) state.getValue(COLOR)).getMetadata();
	}

	public void getSubBlocks(CreativeTabs itemIn, NonNullList<ItemStack> tab) {
		for (EnumDyeColor color : EnumDyeColor.values()) {
			tab.add(new ItemStack(this, 1, color.getMetadata()));
		}
	}

	public MapColor getMapColor(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return MapColor.func_193558_a((EnumDyeColor) state.getValue(COLOR));
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(COLOR, EnumDyeColor.byMetadata(meta));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumDyeColor) state.getValue(COLOR)).getMetadata();
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { COLOR });
	}
}
