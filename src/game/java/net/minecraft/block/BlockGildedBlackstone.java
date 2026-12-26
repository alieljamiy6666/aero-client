package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): gilded blackstone. Like 1.20's loot table, it
 * sometimes breaks into 2-5 gold nuggets instead of itself (10%, more with
 * Fortune: 14%, 25%, then always); Silk Touch always gives the block.
 */
public class BlockGildedBlackstone extends Block {
	private static final float[] NUGGET_CHANCE = { 0.1F, 0.14285715F, 0.25F, 1.0F };

	public BlockGildedBlackstone() {
		super(Material.ROCK, MapColor.BLACK);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		if (worldIn.isRemote || worldIn.rand.nextFloat() > chance) {
			return;
		}

		if (worldIn.rand.nextFloat() < NUGGET_CHANCE[Math.min(Math.max(fortune, 0), 3)]) {
			spawnAsEntity(worldIn, pos, new ItemStack(Items.GOLD_NUGGET, 2 + worldIn.rand.nextInt(4)));
		} else {
			spawnAsEntity(worldIn, pos, new ItemStack(this));
		}
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this);
	}
}
