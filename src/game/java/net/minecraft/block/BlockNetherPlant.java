package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenNether120;

/**
 * Aero Client (Minecraft 1.20): the small Nether plants. Crimson and warped
 * fungi (bone meal on their own nylium grows a huge fungus, 40% of the time),
 * crimson and warped roots and nether sprouts. They grow on nylium, soul soil
 * and the dirt blocks, like 1.20's FungusBlock, RootsBlock and
 * NetherSproutsBlock.
 */
public class BlockNetherPlant extends BlockBush implements IGrowable {
	public static enum Kind {
		CRIMSON_FUNGUS(new AxisAlignedBB(0.25D, 0.0D, 0.25D, 0.75D, 0.5625D, 0.75D), MapColor.NETHERRACK),
		WARPED_FUNGUS(new AxisAlignedBB(0.25D, 0.0D, 0.25D, 0.75D, 0.5625D, 0.75D), MapColor.CYAN),
		CRIMSON_ROOTS(new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.8125D, 0.875D), MapColor.NETHERRACK),
		WARPED_ROOTS(new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.8125D, 0.875D), MapColor.CYAN),
		NETHER_SPROUTS(new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.1875D, 1.0D), MapColor.CYAN);

		final AxisAlignedBB shape;
		final MapColor color;

		private Kind(AxisAlignedBB shape, MapColor color) {
			this.shape = shape;
			this.color = color;
		}

		public boolean isFungus() {
			return this == CRIMSON_FUNGUS || this == WARPED_FUNGUS;
		}
	}

	public final Kind kind;

	public BlockNetherPlant(Kind kind) {
		super(kind.isFungus() ? Material.PLANTS : Material.VINE, kind.color);
		this.kind = kind;
		this.setHardness(0.0F);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return this.kind.shape;
	}

	public MapColor getMapColor(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return this.kind.color;
	}

	/** 1.20: nylium, soul soil, mycelium (fungi) and the dirt blocks. */
	protected boolean canSustainBush(IBlockState state) {
		Block b = state.getBlock();
		return b instanceof BlockNylium || b == AeroBlocks.SOUL_SOIL || b == Blocks.GRASS || b == Blocks.DIRT
				|| b == Blocks.FARMLAND || b == AeroBlocks.MOSS_BLOCK || b == AeroBlocks.ROOTED_DIRT
				|| this.kind.isFungus() && b == Blocks.MYCELIUM;
	}

	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		if (!this.kind.isFungus()) {
			return false;
		}

		Block below = worldIn.getBlockState(pos.down()).getBlock();
		return below == (this.kind == Kind.WARPED_FUNGUS ? AeroBlocks.WARPED_NYLIUM : AeroBlocks.CRIMSON_NYLIUM);
	}

	public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return (double) rand.nextFloat() < 0.4D;
	}

	public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		WorldGenNether120.hugeFungus(worldIn, rand, pos, this.kind == Kind.WARPED_FUNGUS, true);
	}

	/** Nether sprouts only drop when cut with shears. */
	public net.minecraft.item.Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return this.kind == Kind.NETHER_SPROUTS ? net.minecraft.init.Items.AIR : super.getItemDropped(state, rand, fortune);
	}

	public void harvestBlock(World worldIn, net.minecraft.entity.player.EntityPlayer player, BlockPos pos,
			IBlockState state, @javax.annotation.Nullable net.minecraft.tileentity.TileEntity te,
			net.minecraft.item.ItemStack stack) {
		if (this.kind == Kind.NETHER_SPROUTS && !worldIn.isRemote && stack.getItem() == net.minecraft.init.Items.SHEARS) {
			player.addStat(net.minecraft.stats.StatList.getBlockStats(this));
			spawnAsEntity(worldIn, pos, new net.minecraft.item.ItemStack(this));
		} else {
			super.harvestBlock(worldIn, player, pos, state, te, stack);
		}
	}

	public Block.EnumOffsetType getOffsetType() {
		return this.kind == Kind.NETHER_SPROUTS ? Block.EnumOffsetType.NONE : Block.EnumOffsetType.XZ;
	}
}
