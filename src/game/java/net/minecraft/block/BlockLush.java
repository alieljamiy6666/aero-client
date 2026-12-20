package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenLush;

/**
 * Aero Client (Minecraft 1.20): the lush cave blocks. Moss, the moss carpet,
 * azalea bushes, the spore blossom, rooted dirt and hanging roots (cave vines
 * are {@link BlockCaveVines}).
 */
public final class BlockLush {
	private BlockLush() {
	}

	/** 1.20's BlockTags.DIRT (what azaleas, roots and saplings grow on). */
	public static boolean isDirt(Block b) {
		return b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.MYCELIUM || b == AeroBlocks.MOSS_BLOCK
				|| b == AeroBlocks.ROOTED_DIRT;
	}

	/** Moss: bone meal spreads it over the stone and dirt around and grows plants on it (1.20's MossBlock). */
	public static class Moss extends Block implements IGrowable {
		public Moss() {
			super(Material.GRASS, MapColor.GREEN);
			this.setHardness(0.1F);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return worldIn.isAirBlock(pos.up());
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			WorldGenLush.mossPatch(worldIn, rand, pos.up(), 1 + rand.nextInt(2), 0.6F, true);
		}
	}

	/** The moss carpet: a thin layer of moss on anything below it. */
	public static class MossCarpet extends Block {
		private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.0625D, 1.0D);

		public MossCarpet() {
			super(Material.CARPET, MapColor.GREEN);
			this.setHardness(0.1F);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			return SHAPE;
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public boolean isFullCube(IBlockState state) {
			return false;
		}

		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			return super.canPlaceBlockAt(worldIn, pos) && !worldIn.isAirBlock(pos.down());
		}

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			if (worldIn.isAirBlock(pos.down())) {
				this.dropBlockAsItem(worldIn, pos, state, 0);
				worldIn.setBlockToAir(pos);
			}
		}

		public boolean shouldSideBeRendered(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos,
				EnumFacing side) {
			return side == EnumFacing.UP ? true
					: (blockAccess.getBlockState(pos.offset(side)).getBlock() == this ? true
							: super.shouldSideBeRendered(blockState, blockAccess, pos, side));
		}

		public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
			return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
		}
	}

	/** Azalea and flowering azalea: a leafy bush; bone meal grows an azalea tree 45% of the time. */
	public static class Azalea extends BlockBush implements IGrowable {
		private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
		private static final AxisAlignedBB TOP = new AxisAlignedBB(0.0D, 0.5D, 0.0D, 1.0D, 1.0D, 1.0D);
		private static final AxisAlignedBB STEM = new AxisAlignedBB(0.375D, 0.0D, 0.375D, 0.625D, 0.5D, 0.625D);
		public final boolean flowering;

		public Azalea(boolean flowering) {
			super(Material.PLANTS, MapColor.GREEN);
			this.flowering = flowering;
			this.setHardness(0.0F);
			this.setTickRandomly(false);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			return SHAPE;
		}

		@Nullable
		public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
			return TOP;
		}

		public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos, AxisAlignedBB entityBox,
				java.util.List<AxisAlignedBB> collidingBoxes, @Nullable net.minecraft.entity.Entity entityIn,
				boolean p_185477_7_) {
			addCollisionBoxToList(pos, entityBox, collidingBoxes, TOP);
			addCollisionBoxToList(pos, entityBox, collidingBoxes, STEM);
		}

		protected boolean canSustainBush(IBlockState state) {
			return isDirt(state.getBlock()) || state.getBlock() == Blocks.CLAY || state.getBlock() == Blocks.FARMLAND;
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return worldIn.isAirBlock(pos.up());
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return (double) rand.nextFloat() < 0.45D;
		}

		public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			WorldGenLush.azaleaTree(worldIn, rand, pos, true);
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.UNDEFINED;
		}
	}

	/** The spore blossom: hangs from a ceiling and sheds green spores around it. */
	public static class SporeBlossom extends Block {
		private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.125D, 0.8125D, 0.125D, 0.875D, 1.0D, 0.875D);

		public SporeBlossom() {
			super(Material.PLANTS, MapColor.PINK);
			this.setHardness(0.0F);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			return SHAPE;
		}

		@Nullable
		public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
			return NULL_AABB;
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public boolean isFullCube(IBlockState state) {
			return false;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.UNDEFINED;
		}

		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			return super.canPlaceBlockAt(worldIn, pos) && hangs(worldIn, pos);
		}

		static boolean hangs(World world, BlockPos pos) {
			return world.getBlockState(pos.up()).func_193401_d(world, pos.up(), EnumFacing.DOWN) == BlockFaceShape.SOLID;
		}

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			if (!hangs(worldIn, pos)) {
				worldIn.destroyBlock(pos, true);
			}
		}

		/** 1.20's SporeBlossomBlock.animateTick: spores falling from it and drifting in the air around it. */
		public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
			double x = (double) pos.getX() + rand.nextDouble();
			double y = (double) pos.getY() + 0.7D;
			double z = (double) pos.getZ() + rand.nextDouble();
			worldIn.spawnParticle(EnumParticleTypes.FALLING_SPORE_BLOSSOM, x, y, z, 0.0D, 0.0D, 0.0D);

			for (int i = 0; i < 14; ++i) {
				BlockPos p = pos.add(rand.nextInt(21) - 10, -rand.nextInt(10), rand.nextInt(21) - 10);

				if (!worldIn.getBlockState(p).isFullCube()) {
					worldIn.spawnParticle(EnumParticleTypes.SPORE_BLOSSOM_AIR, (double) p.getX() + rand.nextDouble(),
							(double) p.getY() + rand.nextDouble(), (double) p.getZ() + rand.nextDouble(), 0.0D,
							0.0D, 0.0D);
				}
			}
		}
	}

	/** Rooted dirt: bone meal grows hanging roots under it; a hoe turns it into dirt (and frees a root). */
	public static class RootedDirt extends Block implements IGrowable {
		public RootedDirt() {
			super(Material.GROUND, MapColor.DIRT);
			this.setHardness(0.5F);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return worldIn.isAirBlock(pos.down());
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			worldIn.setBlockState(pos.down(), AeroBlocks.HANGING_ROOTS.getDefaultState(), 3);
		}
	}

	/** Hanging roots: under rooted dirt (or any ceiling); only shears keep them. */
	public static class HangingRoots extends Block {
		private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.125D, 0.375D, 0.125D, 0.875D, 1.0D, 0.875D);

		public HangingRoots() {
			super(Material.VINE, MapColor.DIRT);
			this.setHardness(0.0F);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		/** (1.20: hanging roots can hold water) */
		protected net.minecraft.block.state.BlockStateContainer createBlockState() {
			return AeroWaterlogging.container(this);
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState();
		}

		public int getMetaFromState(IBlockState state) {
			return 0;
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			return SHAPE;
		}

		@Nullable
		public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
			return NULL_AABB;
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public boolean isFullCube(IBlockState state) {
			return false;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.UNDEFINED;
		}

		public Block.EnumOffsetType getOffsetType() {
			return Block.EnumOffsetType.XZ;
		}

		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			return super.canPlaceBlockAt(worldIn, pos) && SporeBlossom.hangs(worldIn, pos);
		}

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			if (!SporeBlossom.hangs(worldIn, pos)) {
				worldIn.destroyBlock(pos, false);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
				@Nullable TileEntity te, ItemStack stack) {
			if (!worldIn.isRemote && stack.getItem() == Items.SHEARS) {
				player.addStat(StatList.getBlockStats(this));
				spawnAsEntity(worldIn, pos, new ItemStack(this));
			} else {
				super.harvestBlock(worldIn, player, pos, state, te, stack);
			}
		}
	}
}
