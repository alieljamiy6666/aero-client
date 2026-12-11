package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.BlockRenderLayer;

/**
 * Aero Client (Minecraft 1.20): Tinted Glass. See-through like glass but it
 * blocks light completely, and it drops itself when broken.
 */
public class BlockTintedGlass extends BlockBreakable {
	public BlockTintedGlass() {
		super(Material.GLASS, false, MapColor.GRAY);
		this.setLightOpacity(255);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 1;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.TRANSLUCENT;
	}

	protected boolean canSilkHarvest() {
		return true;
	}
}
