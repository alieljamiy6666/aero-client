package net.minecraft.tileentity;

import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAeroFurnace;
import net.minecraft.block.BlockDeepslateOre;
import net.minecraft.block.BlockOre;
import net.minecraft.block.BlockRedstoneOre;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;

/**
 * Aero Client (Minecraft 1.20): the smoker (food only) and blast furnace (ores,
 * raw metals, and iron and gold gear into nuggets). Both cook twice as fast as
 * a furnace, with the same fuel and experience.
 */
public class TileEntityAeroFurnace extends TileEntityFurnace {
	private boolean blast;

	public TileEntityAeroFurnace() {
	}

	public TileEntityAeroFurnace(boolean blast) {
		this.blast = blast;
	}

	private boolean isBlast() {
		if (this.world != null && this.pos != null) {
			Block b = this.world.getBlockState(this.pos).getBlock();

			if (b instanceof BlockAeroFurnace) {
				this.blast = ((BlockAeroFurnace) b).blast;
			}
		}

		return this.blast;
	}

	public ItemStack aeroResult(ItemStack stack) {
		// Aero Client (Minecraft 1.20 batch 18): the world's data pack blasting or smoking recipes first
		net.minecraft.item.crafting.AeroPackRecipes.Cooking pack = net.minecraft.item.crafting.AeroPackRecipes
				.cooking(this.isBlast() ? "blasting" : "smoking", stack);

		if (pack != null) {
			return pack.out;
		}

		ItemStack r = FurnaceRecipes.instance().aeroOwnResult(stack);
		return r.func_190926_b() || accepts(this.isBlast(), stack, r) ? r : ItemStack.field_190927_a;
	}

	/** 1.20's smoking and blasting recipes: which furnace recipes each one takes. */
	public static boolean accepts(boolean blast, ItemStack in, ItemStack out) {
		Item i = in.getItem();

		if (!blast) {
			return out.getItem() instanceof ItemFood;
		}

		Block b = Block.getBlockFromItem(i);

		return b instanceof BlockOre || b instanceof BlockRedstoneOre || b instanceof BlockDeepslateOre
				|| b == AeroBlocks.COPPER_ORE || b == AeroBlocks.NETHER_GOLD_ORE || b == AeroBlocks.ANCIENT_DEBRIS
				|| i == AeroItems.RAW_COPPER || i == AeroItems.RAW_IRON || i == AeroItems.RAW_GOLD
				|| out.getItem() == Items.IRON_NUGGET || out.getItem() == Items.GOLD_NUGGET;
	}

	public int getCookTime(ItemStack stack) {
		net.minecraft.item.crafting.AeroPackRecipes.Cooking pack = net.minecraft.item.crafting.AeroPackRecipes
				.cooking(this.isBlast() ? "blasting" : "smoking", stack);
		return pack != null ? pack.time : 100;
	}

	public String getName() {
		return this.hasCustomName() ? super.getName() : this.isBlast() ? "container.blast_furnace" : "container.smoker";
	}

	protected void aeroSetLit(boolean lit) {
		IBlockState state = this.world.getBlockState(this.pos);

		if (state.getBlock() instanceof BlockAeroFurnace && state.getValue(BlockAeroFurnace.LIT).booleanValue() != lit) {
			this.world.setBlockState(this.pos, state.withProperty(BlockAeroFurnace.LIT, Boolean.valueOf(lit)), 3);
		}
	}
}
