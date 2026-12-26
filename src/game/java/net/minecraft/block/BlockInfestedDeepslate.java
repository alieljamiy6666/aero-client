package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Infested Deepslate, deepslate with a
 * silverfish in it. It breaks in half the time of deepslate (with any tool or
 * none), lets the silverfish out, and drops plain deepslate with Silk Touch.
 * Silverfish hide in deepslate (it keeps its direction) and call each other
 * out of it, like the other infested blocks.
 */
public class BlockInfestedDeepslate extends BlockRotatedPillar {
	public BlockInfestedDeepslate() {
		super(Material.CLAY, MapColor.GRAY);
		this.setDefaultState(this.blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	/** Deepslate (any direction) a silverfish can hide in. */
	public static boolean canHost(IBlockState state) {
		return AeroBlocks.DEEPSLATE != null && state.getBlock() == AeroBlocks.DEEPSLATE;
	}

	/** {@code host} (deepslate) with a silverfish in it, facing the same way. */
	public static IBlockState infested(IBlockState host) {
		return AeroBlocks120c.INFESTED_DEEPSLATE.getDefaultState().withProperty(AXIS, host.getValue(AXIS));
	}

	/** The deepslate left when the silverfish comes out without breaking it. */
	public static IBlockState host(IBlockState infested) {
		return AeroBlocks.DEEPSLATE.getDefaultState().withProperty(AXIS, infested.getValue(AXIS));
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 0;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return net.minecraft.init.Items.AIR;
	}

	protected boolean canSilkHarvest() {
		return true;
	}

	protected ItemStack getSilkTouchDrop(IBlockState state) {
		return new ItemStack(AeroBlocks.DEEPSLATE);
	}

	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		if (!worldIn.isRemote && worldIn.getGameRules().getBoolean("doTileDrops")) {
			EntitySilverfish silverfish = new EntitySilverfish(worldIn);
			silverfish.setLocationAndAngles((double) pos.getX() + 0.5D, (double) pos.getY(), (double) pos.getZ() + 0.5D,
					0.0F, 0.0F);
			worldIn.spawnEntityInWorld(silverfish);
			silverfish.spawnExplosionParticle();
		}
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this);
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public IBlockState getStateFromMeta(int meta) {
		EnumFacing.Axis axis = EnumFacing.Axis.Y;
		int i = meta & 3;

		if (i == 1) {
			axis = EnumFacing.Axis.X;
		} else if (i == 2) {
			axis = EnumFacing.Axis.Z;
		}

		return this.getDefaultState().withProperty(AXIS, axis);
	}

	public int getMetaFromState(IBlockState state) {
		EnumFacing.Axis axis = (EnumFacing.Axis) state.getValue(AXIS);
		return axis == EnumFacing.Axis.X ? 1 : (axis == EnumFacing.Axis.Z ? 2 : 0);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { AXIS });
	}
}
