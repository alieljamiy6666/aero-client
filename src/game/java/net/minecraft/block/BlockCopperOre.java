package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;

/**
 * Aero Client (Minecraft 1.20): Copper Ore. Needs a stone pickaxe or better and
 * drops 2-5 Raw Copper (Fortune multiplies it like other ores).
 */
public class BlockCopperOre extends Block {
	public BlockCopperOre() {
		super(Material.ROCK, MapColor.STONE);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return AeroItems.RAW_COPPER;
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 2 + random.nextInt(4);
	}

	public int quantityDroppedWithBonus(int fortune, EaglercraftRandom random) {
		int i = Math.max(0, random.nextInt(fortune + 2) - 1);
		return this.quantityDropped(random) * (i + 1);
	}
}
