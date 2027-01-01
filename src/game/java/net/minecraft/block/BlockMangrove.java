package net.minecraft.block;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the blocks of mangrove swamps: mangrove
 * leaves (bone meal grows a propagule under them), mangrove propagules
 * (hanging from leaves, growing, then planted like a sapling, in or out of
 * water), mangrove roots, muddy mangrove roots, mud (you sink in a little),
 * frogspawn (on water, hatches into tadpoles) and froglights.
 */
public final class BlockMangrove {
	private BlockMangrove() {
	}

	/** 1.20's dirt tag (what plants and propagules stand on), plus clay for propagules. */
	public static boolean isDirtLike(Block b) {
		return b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.MYCELIUM || b == Blocks.FARMLAND
				|| b == AeroMangroveBlocks.MUD || b == AeroMangroveBlocks.MUDDY_MANGROVE_ROOTS
				|| b == AeroBlocks.MOSS_BLOCK || b == AeroBlocks.ROOTED_DIRT;
	}

	// ------------------------------------------------------------------ leaves

	/** Mangrove leaves: no saplings (sticks, rarely); bone meal grows a hanging propagule under them. */
	public static class Leaves extends BlockAeroLeaves implements IGrowable {
		public Leaves() {
			super(MapColor.FOLIAGE);
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
			if (!worldIn.isRemote) {
				// (1.20: 1-2 sticks, 2% of the time; more with Fortune)
				float[] chances = { 0.02F, 0.022222223F, 0.025F, 0.033333335F, 0.1F };

				if (worldIn.rand.nextFloat() < chances[Math.min(fortune, 4)]) {
					spawnAsEntity(worldIn, pos, new ItemStack(Items.STICK, 1 + worldIn.rand.nextInt(2)));
				}
			}
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return worldIn.isAirBlock(pos.down());
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			worldIn.setBlockState(pos.down(), Propagule.hanging(0), 2);
		}
	}

	// ------------------------------------------------------------------ propagule

	/**
	 * Mangrove propagule. Hanging under leaves it grows (age 0-4) and drops an
	 * item only when grown; planted on the ground (age 4) it grows into a
	 * mangrove like a sapling, 85% of the time a tall one. It holds water.
	 */
	public static class Propagule extends BlockBush implements IGrowable {
		public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 4);
		public static final PropertyBool HANGING = PropertyBool.create("hanging");
		public static final PropertyInteger STAGE = PropertyInteger.create("stage", 0, 1);
		private static final AxisAlignedBB[] SHAPES = { new AxisAlignedBB(0.4375D, 0.8125D, 0.4375D, 0.5625D, 1.0D, 0.5625D),
				new AxisAlignedBB(0.4375D, 0.625D, 0.4375D, 0.5625D, 1.0D, 0.5625D),
				new AxisAlignedBB(0.4375D, 0.4375D, 0.4375D, 0.5625D, 1.0D, 0.5625D),
				new AxisAlignedBB(0.4375D, 0.1875D, 0.4375D, 0.5625D, 1.0D, 0.5625D),
				new AxisAlignedBB(0.4375D, 0.0D, 0.4375D, 0.5625D, 1.0D, 0.5625D) };

		public Propagule() {
			super(Material.PLANTS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(AGE, Integer.valueOf(4))
					.withProperty(HANGING, Boolean.FALSE).withProperty(STAGE, Integer.valueOf(0)));
			this.setHardness(0.0F);
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		static IBlockState hanging(int age) {
			return AeroMangroveBlocks.MANGROVE_PROPAGULE.getDefaultState().withProperty(HANGING, Boolean.TRUE)
					.withProperty(AGE, Integer.valueOf(age));
		}

		protected BlockStateContainer createBlockState() {
			return AeroWaterlogging.container(this, AGE, HANGING, STAGE);
		}

		/** Meta: on the ground 0-1 (the sapling stage; age is 4); hanging 8 + age. */
		public IBlockState getStateFromMeta(int meta) {
			return meta >= 8
					? this.getDefaultState().withProperty(HANGING, Boolean.TRUE)
							.withProperty(AGE, Integer.valueOf(Math.min(4, meta - 8)))
					: this.getDefaultState().withProperty(STAGE, Integer.valueOf(meta & 1));
		}

		public int getMetaFromState(IBlockState state) {
			return isHanging(state) ? 8 + ((Integer) state.getValue(AGE)).intValue()
					: ((Integer) state.getValue(STAGE)).intValue();
		}

		public static boolean isHanging(IBlockState state) {
			return ((Boolean) state.getValue(HANGING)).booleanValue();
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			return SHAPES[isHanging(state) ? ((Integer) state.getValue(AGE)).intValue() : 4];
		}

		protected boolean canSustainBush(IBlockState state) {
			return isDirtLike(state.getBlock()) || state.getBlock() == Blocks.CLAY;
		}

		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			IBlockState there = worldIn.getBlockState(pos);
			return (there.getMaterial().isReplaceable() || there.getBlock().isReplaceable(worldIn, pos))
					&& this.canSustainBush(worldIn.getBlockState(pos.down()));
		}

		public boolean canBlockStay(World worldIn, BlockPos pos, IBlockState state) {
			if (state.getBlock() == this && isHanging(state)) {
				return worldIn.getBlockState(pos.up()).getBlock() == AeroBlocks.MANGROVE.leaves;
			}

			return this.canSustainBush(worldIn.getBlockState(pos.down()));
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			this.checkAndDropBlock(worldIn, pos, state);

			if (worldIn.isRemote || worldIn.getBlockState(pos).getBlock() != this) {
				return;
			}

			if (!isHanging(state)) {
				if (worldIn.getLightFromNeighbors(pos.up()) >= 9 && rand.nextInt(7) == 0) {
					this.advanceTree(worldIn, pos, state, rand);
				}
			} else if (((Integer) state.getValue(AGE)).intValue() < 4) {
				worldIn.setBlockState(pos, state.cycleProperty(AGE), 2);
			}
		}

		private void advanceTree(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (((Integer) state.getValue(STAGE)).intValue() == 0) {
				worldIn.setBlockState(pos, state.cycleProperty(STAGE), 4);
			} else {
				boolean wet = AeroWaterlogging.isWaterlogged(state);
				worldIn.aeroSetRaw(pos, wet ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState(), 4);
				net.minecraft.world.gen.feature.WorldGenMangroveTree gen = new net.minecraft.world.gen.feature.WorldGenMangroveTree(
						true, rand.nextFloat() < 0.85F);

				if (!gen.generate(worldIn, rand, pos)) {
					worldIn.aeroSetRaw(pos, state, 4);
				}
			}
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return !isHanging(state) || ((Integer) state.getValue(AGE)).intValue() < 4;
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return isHanging(state) ? ((Integer) state.getValue(AGE)).intValue() < 4
					: (double) worldIn.rand.nextFloat() < 0.45D;
		}

		public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			if (isHanging(state)) {
				if (((Integer) state.getValue(AGE)).intValue() < 4) {
					worldIn.setBlockState(pos, state.withProperty(AGE, Integer.valueOf(4)), 2);
				}
			} else {
				this.advanceTree(worldIn, pos, state, rand);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return ((Integer) state.getValue(AGE)).intValue() == 4 ? Item.getItemFromBlock(this) : Items.AIR;
		}

		public int damageDropped(IBlockState state) {
			return 0;
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return new ItemStack(this);
		}

		public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
				float hitZ, int meta, EntityLivingBase placer) {
			return this.getDefaultState();
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public Block.EnumOffsetType getOffsetType() {
			return Block.EnumOffsetType.NONE;
		}
	}

	// ------------------------------------------------------------------ roots

	/** Mangrove roots: see-through, solid, holding water. */
	public static class Roots extends Block {
		public Roots() {
			super(Material.WOOD, MapColor.BROWN);
			this.setHardness(0.7F);
			this.setSoundType(AeroSounds.MANGROVE_ROOTS != null ? AeroSounds.MANGROVE_ROOTS : SoundType.WOOD);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
			this.setLightOpacity(1);
		}

		protected BlockStateContainer createBlockState() {
			return AeroWaterlogging.container(this);
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState();
		}

		public int getMetaFromState(IBlockState state) {
			return 0;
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

		/** (1.20: faces between roots stacked up and down aren't drawn) */
		public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			if (side.getAxis() == EnumFacing.Axis.Y && world.getBlockState(pos.offset(side)).getBlock() == this) {
				return false;
			}

			return super.shouldSideBeRendered(state, world, pos, side);
		}

		public BlockFaceShape func_193383_a(IBlockAccess w, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.SOLID;
		}
	}

	/** Muddy mangrove roots: a pillar block, like logs. */
	public static class MuddyRoots extends BlockRotatedPillar {
		public MuddyRoots() {
			super(Material.GROUND, MapColor.BROWN);
			this.setHardness(0.7F);
			this.setSoundType(AeroSounds.MUDDY_MANGROVE_ROOTS != null ? AeroSounds.MUDDY_MANGROVE_ROOTS : SoundType.GROUND);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y));
		}
	}

	// ------------------------------------------------------------------ mud

	/** Mud: you sink 2 pixels in. */
	public static class Mud extends Block {
		private static final AxisAlignedBB COLLISION = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.875D, 1.0D);

		public Mud() {
			super(Material.GROUND, MapColor.GRAY);
			this.setHardness(0.5F);
			this.setSoundType(AeroSounds.MUD != null ? AeroSounds.MUD : SoundType.GROUND);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		@Nullable
		public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
			return COLLISION;
		}

		public BlockFaceShape func_193383_a(IBlockAccess w, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.SOLID;
		}
	}

	// ------------------------------------------------------------------ frogspawn

	/** Frogspawn: lies on still water; hatches into 2-5 tadpoles after 3-10 minutes. Drops nothing. */
	public static class Frogspawn extends Block {
		private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.09375D, 1.0D);

		public Frogspawn() {
			super(Material.AERO_WATER_PLANT, MapColor.WATER);
			this.setHardness(0.0F);
			this.setSoundType(AeroSounds.FROGSPAWN != null ? AeroSounds.FROGSPAWN : SoundType.SLIME);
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
			return BlockRenderLayer.TRANSLUCENT;
		}

		public BlockFaceShape func_193383_a(IBlockAccess w, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.UNDEFINED;
		}

		public boolean canStay(World world, BlockPos pos) {
			IBlockState below = world.getBlockState(pos.down());
			return below.getMaterial() == Material.WATER && below.getBlock() instanceof BlockLiquid
					&& ((Integer) below.getValue(BlockLiquid.LEVEL)).intValue() == 0
					&& world.getBlockState(pos).getMaterial() != Material.WATER;
		}

		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			return worldIn.getBlockState(pos).getBlock().isReplaceable(worldIn, pos) && this.canStay(worldIn, pos);
		}

		public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
			worldIn.scheduleUpdate(pos, this, 3600 + worldIn.rand.nextInt(8401));
		}

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			if (!this.canStay(worldIn, pos)) {
				worldIn.destroyBlock(pos, false);
			}
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (worldIn.isRemote) {
				return;
			}

			if (!this.canStay(worldIn, pos)) {
				worldIn.destroyBlock(pos, false);
				return;
			}

			this.hatch(worldIn, pos);
		}

		/** 2-5 tadpoles into the water under it. */
		public void hatch(World worldIn, BlockPos pos) {
			worldIn.playSound(null, pos, AeroSounds.FROGSPAWN_HATCH, SoundCategory.BLOCKS, 1.0F, 1.0F);
			worldIn.setBlockToAir(pos);
			int n = 2 + worldIn.rand.nextInt(4);

			for (int i = 1; i <= n; ++i) {
				net.minecraft.entity.passive.EntityTadpole t = new net.minecraft.entity.passive.EntityTadpole(worldIn);
				double x = (double) pos.getX() + 0.5D + (worldIn.rand.nextDouble() - 0.5D) * 0.8D;
				double z = (double) pos.getZ() + 0.5D + (worldIn.rand.nextDouble() - 0.5D) * 0.8D;
				t.setLocationAndAngles(x, (double) pos.getY() - 0.5D, z, worldIn.rand.nextFloat() * 360.0F, 0.0F);
				t.enablePersistence();
				worldIn.spawnEntityInWorld(t);
			}
		}

		/** 1.20: a boat breaks it. */
		public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
			if (entityIn instanceof EntityBoat) {
				worldIn.destroyBlock(pos, false);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return new ItemStack(this);
		}
	}

	// ------------------------------------------------------------------ froglight

	/** Froglights: light 15, placed along an axis. */
	public static class Froglight extends BlockRotatedPillar {
		public Froglight(MapColor color) {
			super(Material.CLAY, color);
			this.setHardness(0.3F);
			this.setLightLevel(1.0F);
			this.setSoundType(AeroSounds.FROGLIGHT != null ? AeroSounds.FROGLIGHT : SoundType.GLASS);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y));
		}
	}
}
