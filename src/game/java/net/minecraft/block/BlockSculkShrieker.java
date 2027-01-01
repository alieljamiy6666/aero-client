package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySculkShrieker;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.AeroVibrations;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the sculk shrieker. A player stepping on it,
 * or a sculk sensor within 8 blocks set off by a player, makes it shriek (for
 * 90 ticks). One that can summon (made by the world or by a catalyst, never one
 * a player placed) also warns the players near it: at the 4th warning a warden
 * digs its way out (see {@link TileEntitySculkShrieker}).
 */
public class BlockSculkShrieker extends BlockContainer {
	public static final PropertyBool CAN_SUMMON = PropertyBool.create("can_summon");
	public static final PropertyBool SHRIEKING = PropertyBool.create("shrieking");
	private static final AxisAlignedBB BOX = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D);
	public static final int SHRIEK_TICKS = 90;

	public BlockSculkShrieker() {
		super(Material.ROCK, MapColor.BLACK);
		this.setDefaultState(this.blockState.getBaseState().withProperty(CAN_SUMMON, Boolean.FALSE)
				.withProperty(SHRIEKING, Boolean.FALSE));
		this.setHardness(3.0F);
		this.setResistance(3.0F);
		this.setSoundType(AeroSounds.SCULK_SHRIEKER);
		this.setCreativeTab(CreativeTabs.REDSTONE);
	}

	protected BlockStateContainer createBlockState() {
		return AeroWaterlogging.container(this, CAN_SUMMON, SHRIEKING);
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(CAN_SUMMON, Boolean.valueOf((meta & 1) != 0))
				.withProperty(SHRIEKING, Boolean.valueOf((meta & 2) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return (state.getValue(CAN_SUMMON).booleanValue() ? 1 : 0) | (state.getValue(SHRIEKING).booleanValue() ? 2 : 0);
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntitySculkShrieker();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return BOX;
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

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Items.AIR;
	}

	protected boolean canSilkHarvest() {
		return true;
	}

	protected ItemStack getSilkTouchDrop(IBlockState state) {
		return new ItemStack(this);
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this);
	}

	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		super.dropBlockAsItemWithChance(worldIn, pos, state, chance, fortune);
		BlockSculk.dropXp(this, worldIn, pos);
	}

	public void onEntityWalk(World worldIn, BlockPos pos, Entity entityIn) {
		if (!worldIn.isRemote) {
			EntityPlayer p = AeroVibrations.playerOf(entityIn);
			TileEntity te = worldIn.getTileEntity(pos);

			if (p != null && te instanceof TileEntitySculkShrieker) {
				((TileEntitySculkShrieker) te).tryShriek(worldIn, p);
			}
		}
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (state.getValue(SHRIEKING).booleanValue()) {
			worldIn.setBlockState(pos, state.withProperty(SHRIEKING, Boolean.FALSE), 3);
			TileEntity te = worldIn.getTileEntity(pos);

			if (te instanceof TileEntitySculkShrieker) {
				((TileEntitySculkShrieker) te).tryRespond(worldIn);
			}
		}
	}
}
