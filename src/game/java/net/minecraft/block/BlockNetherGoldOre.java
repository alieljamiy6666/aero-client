package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): nether gold ore. Any pickaxe mines it; it drops
 * 2-6 gold nuggets (more with Fortune) and a little experience, and piglins
 * get angry when it's mined near them.
 */
public class BlockNetherGoldOre extends Block {
	public BlockNetherGoldOre() {
		super(Material.ROCK, MapColor.NETHERRACK);
		this.setHardness(3.0F);
		this.setResistance(3.0F);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Items.GOLD_NUGGET;
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 2 + random.nextInt(5);
	}

	/** 1.20's ore_drops: the count times (1 + a random bonus up to the Fortune level). */
	public int quantityDroppedWithBonus(int fortune, EaglercraftRandom random) {
		int n = this.quantityDropped(random);

		if (fortune > 0) {
			n *= Math.max(1, random.nextInt(fortune + 2));
		}

		return n;
	}

	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		super.dropBlockAsItemWithChance(worldIn, pos, state, chance, fortune);
		this.dropXpOnBlockBreak(worldIn, pos, MathHelper.getInt(worldIn.rand, 0, 1));
	}
}
