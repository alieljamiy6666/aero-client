package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;

/**
 * Aero Client (Minecraft 1.20): Reinforced Deepslate, the block around the
 * ancient cities' portal frame. It takes 55 hardness to break (no tool is
 * faster), drops nothing, can't be pushed or pulled by pistons, and withers
 * and the ender dragon can't break it. 1.12 has no ancient cities, so it is
 * only in the Creative menu (Building Blocks) - in 1.20 it isn't obtainable in
 * Survival either.
 */
public class BlockReinforcedDeepslate extends Block {
	public BlockReinforcedDeepslate() {
		// (no tool needed and none is faster: 1.20 doesn't list it as mineable by anything)
		super(Material.CLAY, MapColor.GRAY);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 0;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return net.minecraft.init.Items.AIR;
	}

	protected boolean canSilkHarvest() {
		return false;
	}

	public EnumPushReaction getMobilityFlag(IBlockState state) {
		return EnumPushReaction.BLOCK;
	}
}
