package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a deepslate ore. It drops what the stone ore
 * drops (with the same Fortune bonus and experience) and needs the same
 * pickaxe; it is harder to mine (4.5 instead of 3). Like the stone versions in
 * 1.12, iron and gold ore drop themselves and are smelted.
 */
public class BlockDeepslateOre extends Block {
	/** The stone ore this is the deepslate version of. */
	public final Block stoneOre;

	public BlockDeepslateOre(Block stoneOre) {
		super(Material.ROCK, MapColor.GRAY);
		this.stoneOre = stoneOre;
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	private Boolean dropsItself;

	/** Iron, gold (and copper's raw item aside) in 1.12: the ore block itself is the drop. */
	private boolean dropsItself() {
		if (this.dropsItself == null) {
			this.dropsItself = Boolean.valueOf(this.stoneOre.getItemDropped(this.stoneOre.getDefaultState(),
					new EaglercraftRandom(0L), 0) == Item.getItemFromBlock(this.stoneOre));
		}

		return this.dropsItself.booleanValue();
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return this.dropsItself() ? Item.getItemFromBlock(this)
				: this.stoneOre.getItemDropped(this.stoneOre.getDefaultState(), rand, fortune);
	}

	public int quantityDropped(EaglercraftRandom random) {
		return this.dropsItself() ? 1 : this.stoneOre.quantityDropped(random);
	}

	public int quantityDroppedWithBonus(int fortune, EaglercraftRandom random) {
		return this.dropsItself() ? 1 : this.stoneOre.quantityDroppedWithBonus(fortune, random);
	}

	public int damageDropped(IBlockState state) {
		return this.dropsItself() ? 0 : this.stoneOre.damageDropped(this.stoneOre.getDefaultState());
	}

	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		super.dropBlockAsItemWithChance(worldIn, pos, state, chance, fortune);

		if (!this.dropsItself()) {
			int xp = 0;

			if (this.stoneOre == Blocks.COAL_ORE) {
				xp = MathHelper.getInt(worldIn.rand, 0, 2);
			} else if (this.stoneOre == Blocks.DIAMOND_ORE || this.stoneOre == Blocks.EMERALD_ORE) {
				xp = MathHelper.getInt(worldIn.rand, 3, 7);
			} else if (this.stoneOre == Blocks.LAPIS_ORE) {
				xp = MathHelper.getInt(worldIn.rand, 2, 5);
			}

			this.dropXpOnBlockBreak(worldIn, pos, xp);
		}
	}

	public net.minecraft.item.ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new net.minecraft.item.ItemStack(this);
	}

	/** The deepslate redstone ore: lights up when touched, like the stone one. */
	public static class Redstone extends BlockRedstoneOre {
		private final boolean lit;

		public Redstone(boolean lit) {
			super(lit);
			this.lit = lit;

			if (!lit) {
				this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
			}
		}

		protected Block unlitBlock() {
			return AeroBlocks.DEEPSLATE_REDSTONE_ORE;
		}

		protected Block litBlock() {
			return AeroBlocks.LIT_DEEPSLATE_REDSTONE_ORE;
		}

		public MapColor getMapColor(IBlockState state, net.minecraft.world.IBlockAccess worldIn, BlockPos pos) {
			return MapColor.GRAY;
		}
	}
}
