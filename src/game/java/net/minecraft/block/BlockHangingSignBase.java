package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityHangingSign;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): what ceiling and wall hanging signs share. The
 * sign itself is a normal block model (Mojang's 26.3 models, which look like
 * 1.20's); only the text is drawn by a block entity renderer. Right-click a
 * hanging sign to edit its text again (1.20).
 */
public abstract class BlockHangingSignBase extends BlockContainer {
	/** The wood ("oak", "dark_oak", "cherry", ...). */
	public final String wood;
	private Block ceiling;

	protected BlockHangingSignBase(String wood) {
		super(Material.WOOD, MapColor.WOOD);
		this.wood = wood;
	}

	/** The ceiling hanging sign of the same wood: its item is the hanging sign item. */
	public void setCeiling(Block ceiling) {
		this.ceiling = ceiling;
	}

	public Block getCeiling() {
		return this.ceiling == null ? this : this.ceiling;
	}

	/** How far the sign is turned (degrees, like a standing sign: 0 = text faces south). */
	public abstract float rotationDegrees(IBlockState state);

	public abstract boolean canStay(World world, BlockPos pos, IBlockState state);

	/** Whether the block at {@code pos} can hold a hanging sign on its {@code face}. */
	public static boolean supports(World world, BlockPos pos, EnumFacing face) {
		IBlockState state = world.getBlockState(pos);

		if (state.getBlock() instanceof BlockHangingSignBase) {
			return true;
		}

		BlockFaceShape shape = state.func_193401_d(world, pos, face);
		return shape == BlockFaceShape.SOLID || shape == BlockFaceShape.CENTER || shape == BlockFaceShape.CENTER_BIG
				|| shape == BlockFaceShape.CENTER_SMALL || shape == BlockFaceShape.MIDDLE_POLE
				|| shape == BlockFaceShape.MIDDLE_POLE_THICK || shape == BlockFaceShape.MIDDLE_POLE_THIN;
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityHangingSign();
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

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return NULL_AABB;
	}

	public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
		return true;
	}

	public boolean canSpawnInBlock() {
		return true;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!this.canStay(worldIn, pos, state)) {
			this.dropBlockAsItem(worldIn, pos, state, 0);
			worldIn.setBlockToAir(pos);
		}
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this.getCeiling());
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this.getCeiling());
	}

	private static boolean hasCommand(TileEntityHangingSign sign) {
		for (ITextComponent line : sign.signText) {
			Style style = line == null ? null : line.getStyle();

			if (style != null && style.getClickEvent() != null
					&& style.getClickEvent().getAction() == ClickEvent.Action.RUN_COMMAND) {
				return true;
			}
		}

		return false;
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (!(te instanceof TileEntityHangingSign)) {
			return false;
		}

		if (worldIn.isRemote) {
			return true;
		}

		TileEntityHangingSign sign = (TileEntityHangingSign) te;

		// 1.20: right-click a sign to edit the side you are standing on. The side is
		// sent with the sign before the edit screen opens (same connection, in order).
		boolean back = !TileEntityHangingSign.isFacingFront(playerIn, this.rotationDegrees(state),
				(double) pos.getX() + 0.5D, (double) pos.getZ() + 0.5D);

		if (!back && hasCommand(sign)) {
			return sign.executeCommand(playerIn);
		}

		sign.editingBack = back;
		sign.setEditable(true);
		sign.setPlayer(playerIn);

		if (playerIn instanceof net.minecraft.entity.player.EntityPlayerMP) {
			((net.minecraft.entity.player.EntityPlayerMP) playerIn).connection.sendPacket(sign.getUpdatePacket());
		}

		playerIn.openEditSign(sign);
		return true;
	}
}
