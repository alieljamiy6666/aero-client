package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBrushable;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Suspicious Sand / Suspicious Gravel. Something
 * is buried inside; hold right-click on it with a Brush to dig it out. DUSTED
 * (0-3) shows how far it's been brushed. Like 1.20 it has gravity: with
 * nothing under it, it falls and breaks when it lands. Breaking it any other
 * way destroys what's inside (it drops nothing).
 */
public class BlockSuspicious extends BlockContainer {
	public static final PropertyInteger DUSTED = PropertyInteger.create("dusted", 0, 3);

	private final boolean gravel;

	public BlockSuspicious(boolean gravel) {
		super(Material.SAND, gravel ? MapColor.STONE : MapColor.SAND);
		this.gravel = gravel;
		this.setDefaultState(this.blockState.getBaseState().withProperty(DUSTED, Integer.valueOf(0)));
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public boolean isGravel() {
		return this.gravel;
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityBrushable();
	}

	// ---- gravity (1.20: BrushableBlock is Fallable) ----

	public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
		super.onBlockAdded(worldIn, pos, state);
		worldIn.scheduleUpdate(pos, this, 2);
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		worldIn.scheduleUpdate(pos, this, 2);
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (te instanceof TileEntityBrushable) {
			((TileEntityBrushable) te).checkReset(worldIn, pos, state);
		}

		if (!worldIn.isRemote && pos.getY() >= 0 && !BlockFalling.fallInstantly
				&& (worldIn.isAirBlock(pos.down()) || BlockFalling.canFallThrough(worldIn.getBlockState(pos.down())))
				&& worldIn.isAreaLoaded(pos, 32)) {
			EntityFallingBlock falling = new EntityFallingBlock(worldIn, pos.getX() + 0.5D, pos.getY(),
					pos.getZ() + 0.5D, worldIn.getBlockState(pos));
			falling.shouldDropItem = false; // it breaks when it lands (see EntityFallingBlock)
			worldIn.spawnEntityInWorld(falling);
		}
	}

	public int tickRate(World worldIn) {
		return 2;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Items.AIR;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(DUSTED, Integer.valueOf(meta & 3));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(DUSTED)).intValue();
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { DUSTED });
	}
}
