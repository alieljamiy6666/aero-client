package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * Aero Client (Minecraft 1.20): Deepslate, the stone of the bottom of the
 * world. It lies along an axis like a log, and drops Cobbled Deepslate (itself
 * with Silk Touch).
 */
public class BlockDeepslate extends BlockRotatedPillar {
	public BlockDeepslate() {
		super(Material.ROCK, MapColor.GRAY);
		this.setDefaultState(this.blockState.getBaseState().withProperty(AXIS, net.minecraft.util.EnumFacing.Axis.Y));
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(AeroBlocks.COBBLED_DEEPSLATE);
	}

	protected boolean canSilkHarvest() {
		return true;
	}

	protected ItemStack getSilkTouchDrop(IBlockState state) {
		return new ItemStack(this);
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public IBlockState getStateFromMeta(int meta) {
		net.minecraft.util.EnumFacing.Axis axis = net.minecraft.util.EnumFacing.Axis.Y;
		int i = meta & 3;

		if (i == 1) {
			axis = net.minecraft.util.EnumFacing.Axis.X;
		} else if (i == 2) {
			axis = net.minecraft.util.EnumFacing.Axis.Z;
		}

		return this.getDefaultState().withProperty(AXIS, axis);
	}

	public int getMetaFromState(IBlockState state) {
		net.minecraft.util.EnumFacing.Axis axis = (net.minecraft.util.EnumFacing.Axis) state.getValue(AXIS);
		return axis == net.minecraft.util.EnumFacing.Axis.X ? 1 : (axis == net.minecraft.util.EnumFacing.Axis.Z ? 2 : 0);
	}

	protected net.minecraft.block.state.BlockStateContainer createBlockState() {
		return new net.minecraft.block.state.BlockStateContainer(this, new net.minecraft.block.properties.IProperty[] { AXIS });
	}
}
