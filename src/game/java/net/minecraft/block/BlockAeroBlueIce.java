package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

/**
 * Aero Client (Minecraft 1.20): blue ice. Slipperier than packed ice (0.989),
 * never melts, drops only with Silk Touch. Made from 9 packed ice, found in
 * icebergs.
 */
public class BlockAeroBlueIce extends Block {
	public BlockAeroBlueIce() {
		super(Material.PACKED_ICE, MapColor.ICE);
		this.slipperiness = 0.989F;
		this.setSoundType(SoundType.GLASS);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 0;
	}
}
