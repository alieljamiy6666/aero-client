package net.minecraft.block;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the blocks of the oceans: coral blocks, coral,
 * coral fans (on the floor and on walls), all five kinds alive and dead; sea
 * pickles; seagrass and tall seagrass; kelp; the dried kelp block and blue
 * ice.
 *
 * <p>Living coral dies a few seconds after it's out of water (coral and fans
 * need to hold water or touch it; coral blocks need water next to them).
 * Seagrass and kelp are always full of water.
 */
public final class BlockAeroOcean {
	public static final String[] CORALS = { "tube", "brain", "bubble", "fire", "horn" };
	static final MapColor[] COLORS = { MapColor.BLUE, MapColor.PINK, MapColor.PURPLE, MapColor.RED, MapColor.YELLOW };

	private BlockAeroOcean() {
	}

	/** 1.20's scanForWater: holding water, or water on any side. */
	static boolean waterNear(IBlockAccess w, BlockPos pos, IBlockState self) {
		if (AeroWaterlogging.isWaterlogged(self)) {
			return true;
		}

		for (EnumFacing f : EnumFacing.values()) {
			if (AeroWaterlogging.asFluid(w.getBlockState(pos.offset(f))).getMaterial() == Material.WATER) {
				return true;
			}
		}

		return false;
	}

	/** Whether {@code b} is dead coral (a block, coral, fan or wall fan). */
	public static boolean isDead(Block b) {
		return b instanceof CoralBlock ? ((CoralBlock) b).dead : b instanceof CoralPlant && ((CoralPlant) b).dead;
	}

	static boolean sturdy(IBlockAccess w, BlockPos pos, EnumFacing face) {
		return w.getBlockState(pos).func_193401_d(w, pos, face) == BlockFaceShape.SOLID;
	}

	// ------------------------------------------------------------------ coral blocks

	/** A coral block: dies (to its dead block) with no water next to it. Drops the dead block without Silk Touch. */
	public static class CoralBlock extends Block {
		final boolean dead;
		Block deadBlock;

		public CoralBlock(MapColor color, boolean dead) {
			super(Material.ROCK, dead ? MapColor.GRAY : color);
			this.dead = dead;
			this.deadBlock = this;
			this.setHardness(1.5F);
			this.setResistance(10.0F);
			this.setSoundType(dead ? SoundType.STONE : AeroSounds.CORAL_BLOCK);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
			this.check(worldIn, pos, state);
		}

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			this.check(worldIn, pos, state);
		}

		private void check(World worldIn, BlockPos pos, IBlockState state) {
			if (!this.dead && !worldIn.isRemote && !waterNear(worldIn, pos, state)) {
				worldIn.scheduleUpdate(pos, this, 60 + worldIn.rand.nextInt(40));
			}
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (!this.dead && !waterNear(worldIn, pos, state)) {
				worldIn.setBlockState(pos, this.deadBlock.getDefaultState(), 2);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Item.getItemFromBlock(this.deadBlock);
		}
	}

	// ------------------------------------------------------------------ coral and coral fans

	/**
	 * Coral or a coral fan on the floor (1.20's CoralPlantBlock and
	 * CoralFanBlock): no collision, breaks at once, drops only with Silk
	 * Touch, stands on a sturdy top face.
	 */
	public static class CoralPlant extends Block {
		private static final AxisAlignedBB PLANT = new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.9375D, 0.875D);
		private static final AxisAlignedBB FAN = new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.25D, 0.875D);
		final boolean dead;
		final boolean fan;
		Block deadBlock;
		/** (a wall fan: the floor fan its item is) */
		Block itemBlock;

		public CoralPlant(MapColor color, boolean dead, boolean fan) {
			super(dead ? Material.ROCK : Material.AERO_WATER_PLANT, dead ? MapColor.GRAY : color);
			this.dead = dead;
			this.fan = fan;
			this.deadBlock = this;
			this.itemBlock = this;
			this.setHardness(0.0F);
			this.setSoundType(dead ? SoundType.STONE : AeroSounds.WET_GRASS);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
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

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			return this.fan ? FAN : PLANT;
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

		public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
			return true;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.UNDEFINED;
		}

		/** What it needs to stay: a sturdy top face below. */
		public boolean canStay(IBlockAccess world, BlockPos pos, IBlockState state) {
			return sturdy(world, pos.down(), EnumFacing.UP);
		}

		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			IBlockState there = worldIn.getBlockState(pos);
			return (there.getMaterial().isReplaceable() || there.getBlock().isReplaceable(worldIn, pos))
					&& this.canStay(worldIn, pos, this.getDefaultState());
		}

		public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
			this.check(worldIn, pos, state);
		}

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			if (!this.canStay(worldIn, pos, state)) {
				worldIn.destroyBlock(pos, true);
			} else {
				this.check(worldIn, pos, state);
			}
		}

		private void check(World worldIn, BlockPos pos, IBlockState state) {
			if (!this.dead && !worldIn.isRemote && !waterNear(worldIn, pos, state)) {
				worldIn.scheduleUpdate(pos, this, 60 + worldIn.rand.nextInt(40));
			}
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (!this.dead && state.getBlock() == this && !waterNear(worldIn, pos, state)) {
				worldIn.setBlockState(pos, this.deadState(state), 2);
			}
		}

		protected IBlockState deadState(IBlockState state) {
			return this.deadBlock.getDefaultState().withProperty(AeroWaterlogging.WATERLOGGED,
					state.getValue(AeroWaterlogging.WATERLOGGED));
		}

		/** (1.20: only Silk Touch drops coral and coral fans) */
		public int quantityDropped(EaglercraftRandom random) {
			return 0;
		}

		protected ItemStack getSilkTouchDrop(IBlockState state) {
			return new ItemStack(this.itemBlock);
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return new ItemStack(this.itemBlock);
		}
	}

	/** A coral fan on a wall (1.20's CoralWallFanBlock): faces away from the sturdy face it hangs on. */
	public static class CoralWallFan extends CoralPlant {
		public static final PropertyDirection FACING = BlockHorizontal.FACING;
		private static final AxisAlignedBB NORTH = new AxisAlignedBB(0.0D, 0.25D, 0.3125D, 1.0D, 0.75D, 1.0D);
		private static final AxisAlignedBB SOUTH = new AxisAlignedBB(0.0D, 0.25D, 0.0D, 1.0D, 0.75D, 0.6875D);
		private static final AxisAlignedBB WEST = new AxisAlignedBB(0.3125D, 0.25D, 0.0D, 1.0D, 0.75D, 1.0D);
		private static final AxisAlignedBB EAST = new AxisAlignedBB(0.0D, 0.25D, 0.0D, 0.6875D, 0.75D, 1.0D);

		public CoralWallFan(MapColor color, boolean dead) {
			super(color, dead, true);
			this.setCreativeTab((CreativeTabs) null);
		}

		protected BlockStateContainer createBlockState() {
			return AeroWaterlogging.container(this, FACING);
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3));
		}

		public int getMetaFromState(IBlockState state) {
			return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex();
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			switch ((EnumFacing) state.getValue(FACING)) {
			case SOUTH:
				return SOUTH;
			case WEST:
				return WEST;
			case EAST:
				return EAST;
			default:
				return NORTH;
			}
		}

		public boolean canStay(IBlockAccess world, BlockPos pos, IBlockState state) {
			EnumFacing f = (EnumFacing) state.getValue(FACING);
			return sturdy(world, pos.offset(f.getOpposite()), f);
		}

		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
				if (sturdy(worldIn, pos.offset(f.getOpposite()), f)) {
					return true;
				}
			}

			return false;
		}

		protected IBlockState deadState(IBlockState state) {
			return super.deadState(state).withProperty(FACING, state.getValue(FACING));
		}

		public IBlockState withRotation(IBlockState state, Rotation rot) {
			return state.withProperty(FACING, rot.rotate((EnumFacing) state.getValue(FACING)));
		}

		public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
			return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(FACING)));
		}
	}

	// ------------------------------------------------------------------ sea pickles

	/**
	 * Sea pickles (1.20's SeaPickleBlock): 1 to 4 in a block; in water they glow
	 * (light 6, 9, 12, 15), out of water they don't. Bone meal on pickles on a
	 * coral block spreads them over the coral around.
	 */
	public static class SeaPickle extends Block implements IGrowable {
		public static final PropertyInteger PICKLES = PropertyInteger.create("pickles", 1, 4);
		private static final AxisAlignedBB[] SHAPES = { new AxisAlignedBB(0.375D, 0.0D, 0.375D, 0.625D, 0.375D, 0.625D),
				new AxisAlignedBB(0.1875D, 0.0D, 0.1875D, 0.8125D, 0.375D, 0.8125D),
				new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.375D, 0.875D),
				new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.4375D, 0.875D) };

		public SeaPickle() {
			super(Material.AERO_WATER_PLANT, MapColor.GREEN);
			this.setHardness(0.0F);
			this.setSoundType(SoundType.SLIME);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		protected BlockStateContainer createBlockState() {
			return AeroWaterlogging.container(this, PICKLES);
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState().withProperty(PICKLES, Integer.valueOf((meta & 3) + 1));
		}

		public int getMetaFromState(IBlockState state) {
			return ((Integer) state.getValue(PICKLES)).intValue() - 1;
		}

		public static boolean isDead(IBlockState state) {
			return !AeroWaterlogging.isWaterlogged(state);
		}

		public int getLightValue(IBlockState state) {
			return isDead(state) ? 0 : 3 + 3 * ((Integer) state.getValue(PICKLES)).intValue();
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			return SHAPES[((Integer) state.getValue(PICKLES)).intValue() - 1];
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

		/** 1.20: on anything with a top to stand on. */
		public boolean canStay(World world, BlockPos pos) {
			IBlockState below = world.getBlockState(pos.down());
			return below.func_193401_d(world, pos.down(), EnumFacing.UP) != BlockFaceShape.UNDEFINED
					|| below.getCollisionBoundingBox(world, pos.down()) != NULL_AABB && below.isFullCube();
		}

		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			IBlockState there = worldIn.getBlockState(pos);
			return (there.getMaterial().isReplaceable() || there.getBlock().isReplaceable(worldIn, pos)) && this.canStay(worldIn, pos);
		}

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			if (!this.canStay(worldIn, pos)) {
				worldIn.destroyBlock(pos, true);
			}
		}

		public int quantityDropped(IBlockState state, int fortune, EaglercraftRandom random) {
			return ((Integer) state.getValue(PICKLES)).intValue();
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return true;
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World level, EaglercraftRandom random, BlockPos pos, IBlockState state) {
			if (isDead(state) || !(level.getBlockState(pos.down()).getBlock() instanceof CoralBlock)) {
				return;
			}

			int j = 1, l = 0, i1 = pos.getX() - 2, j1 = 0;

			for (int k1 = 0; k1 < 5; ++k1) {
				for (int l1 = 0; l1 < j; ++l1) {
					int i2 = 2 + pos.getY() - 1;

					for (int j2 = i2 - 2; j2 < i2; ++j2) {
						BlockPos p = new BlockPos(i1 + k1, j2, pos.getZ() - j1 + l1);

						if (!p.equals(pos) && random.nextInt(6) == 0 && level.getBlockState(p).getBlock() == Blocks.WATER
								&& level.getBlockState(p.down()).getBlock() instanceof CoralBlock) {
							level.setBlockState(p,
									this.getDefaultState().withProperty(PICKLES, Integer.valueOf(random.nextInt(4) + 1)), 3);
						}
					}
				}

				if (l < 2) {
					j += 2;
					++j1;
				} else {
					j -= 2;
					--j1;
				}

				++l;
			}

			level.setBlockState(pos, state.withProperty(PICKLES, Integer.valueOf(4)), 2);
		}
	}

	// ------------------------------------------------------------------ seagrass

	/** Something always full of water: seagrass and kelp. */
	static abstract class Underwater extends Block implements AeroWaterlogging.Waterloggable, AeroWaterlogging.AlwaysWet {
		Underwater(Material m) {
			super(m, MapColor.WATER);
			this.setHardness(0.0F);
			this.setLightOpacity(1); // (like water, 1.20)
			this.setSoundType(AeroSounds.WET_GRASS);
		}

		public boolean isWaterlogged(IBlockState state) {
			return true;
		}

		public IBlockState withWaterlogged(IBlockState state, boolean wet) {
			return wet ? state : Blocks.WATER.getDefaultState();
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

		public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
			return true;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.UNDEFINED;
		}

		/** Placed only into a water source block. */
		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			IBlockState there = worldIn.getBlockState(pos);
			return there.getBlock() instanceof BlockLiquid && there.getMaterial() == Material.WATER
					&& ((Integer) there.getValue(BlockLiquid.LEVEL)).intValue() == 0 && this.canStay(worldIn, pos);
		}

		abstract boolean canStay(World world, BlockPos pos);

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			if (!this.canStay(worldIn, pos)) {
				worldIn.destroyBlock(pos, true);
			}
		}

		/** 1.20: on a sturdy top face, not magma. */
		static boolean onFloor(World world, BlockPos pos) {
			IBlockState below = world.getBlockState(pos.down());
			return below.getBlock() != Blocks.MAGMA && sturdy(world, pos.down(), EnumFacing.UP);
		}
	}

	/** Seagrass (1.20's SeagrassBlock): drops only with shears; bone meal grows it into tall seagrass. */
	public static class Seagrass extends Underwater implements IGrowable {
		private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.75D, 0.875D);

		public Seagrass() {
			super(Material.AERO_REPLACEABLE_WATER_PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			return SHAPE;
		}

		boolean canStay(World world, BlockPos pos) {
			return onFloor(world, pos);
		}

		public boolean isReplaceable(IBlockAccess worldIn, BlockPos pos) {
			return true;
		}

		public int quantityDropped(EaglercraftRandom random) {
			return 0;
		}

		public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
				@Nullable TileEntity te, ItemStack stack) {
			if (!worldIn.isRemote && stack.getItem() == Items.SHEARS) {
				player.addStat(StatList.getBlockStats(this));
				spawnAsEntity(worldIn, pos, new ItemStack(AeroOceanBlocks.SEAGRASS));
			} else {
				super.harvestBlock(worldIn, player, pos, state, te, stack);
			}
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return worldIn.getBlockState(pos.up()).getBlock() == Blocks.WATER;
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			if (worldIn.getBlockState(pos.up()).getBlock() == Blocks.WATER) {
				worldIn.setBlockState(pos, AeroOceanBlocks.TALL_SEAGRASS.getDefaultState()
						.withProperty(TallSeagrass.HALF, BlockDoublePlant.EnumBlockHalf.LOWER), 2);
				worldIn.setBlockState(pos.up(), AeroOceanBlocks.TALL_SEAGRASS.getDefaultState()
						.withProperty(TallSeagrass.HALF, BlockDoublePlant.EnumBlockHalf.UPPER), 2);
			}
		}
	}

	/** Tall seagrass (1.20's TallSeagrassBlock): two blocks; drops 2 seagrass with shears. */
	public static class TallSeagrass extends Underwater {
		public static final PropertyEnum<BlockDoublePlant.EnumBlockHalf> HALF = BlockDoublePlant.HALF;

		public TallSeagrass() {
			super(Material.AERO_REPLACEABLE_WATER_PLANT);
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { HALF });
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState().withProperty(HALF,
					(meta & 1) == 1 ? BlockDoublePlant.EnumBlockHalf.UPPER : BlockDoublePlant.EnumBlockHalf.LOWER);
		}

		public int getMetaFromState(IBlockState state) {
			return state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER ? 1 : 0;
		}

		public boolean isReplaceable(IBlockAccess worldIn, BlockPos pos) {
			return true;
		}

		boolean canStay(World world, BlockPos pos) {
			IBlockState s = world.getBlockState(pos);

			if (s.getBlock() != this) {
				return onFloor(world, pos);
			}

			if (s.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) {
				IBlockState below = world.getBlockState(pos.down());
				return below.getBlock() == this && below.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.LOWER;
			}

			IBlockState above = world.getBlockState(pos.up());
			return onFloor(world, pos) && above.getBlock() == this
					&& above.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER;
		}

		public int quantityDropped(EaglercraftRandom random) {
			return 0;
		}

		public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
				@Nullable TileEntity te, ItemStack stack) {
			if (!worldIn.isRemote && stack.getItem() == Items.SHEARS) {
				player.addStat(StatList.getBlockStats(this));
				spawnAsEntity(worldIn, pos, new ItemStack(AeroOceanBlocks.SEAGRASS, 2));
			} else {
				super.harvestBlock(worldIn, player, pos, state, te, stack);
			}
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return new ItemStack(AeroOceanBlocks.SEAGRASS);
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return net.minecraft.init.Items.AIR;
		}
	}

	// ------------------------------------------------------------------ kelp

	/**
	 * Kelp (1.20's KelpBlock and KelpPlantBlock): grows up through water from a
	 * sturdy floor, 14% of random ticks, until its age runs out. Every block
	 * drops one kelp.
	 */
	public static class Kelp extends BlockGrowingPlant implements AeroWaterlogging.Waterloggable, AeroWaterlogging.AlwaysWet {
		private static final AxisAlignedBB HEAD = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.5625D, 1.0D);
		private static final AxisAlignedBB BODY = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);

		public Kelp(boolean head) {
			super(head, EnumFacing.UP, MapColor.WATER, Material.AERO_WATER_PLANT);
			this.setHardness(0.0F);
			this.setLightOpacity(1); // (like water, 1.20)
			this.setSoundType(AeroSounds.WET_GRASS);

			if (head) {
				this.setCreativeTab(CreativeTabs.DECORATIONS);
			}
		}

		public boolean isWaterlogged(IBlockState state) {
			return true;
		}

		public IBlockState withWaterlogged(IBlockState state, boolean wet) {
			return wet ? state : Blocks.WATER.getDefaultState();
		}

		protected double growChance() {
			return 0.14D;
		}

		/** (1.20: one older each step, to 25; here 15, so 3 steps in 5) */
		protected double ageChance() {
			return 0.6D;
		}

		protected AxisAlignedBB shape(boolean head) {
			return head ? HEAD : BODY;
		}

		protected boolean canAttachTo(IBlockState s, World world, BlockPos pos) {
			return s.getBlock() != Blocks.MAGMA && super.canAttachTo(s, world, pos);
		}

		protected boolean canGrowInto(World world, BlockPos pos) {
			IBlockState s = world.getBlockState(pos);
			return s.getBlock() == Blocks.WATER && ((Integer) s.getValue(BlockLiquid.LEVEL)).intValue() == 0;
		}

		/** Placed only into a water source block. */
		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			return this.canGrowInto(worldIn, pos) && this.canStay(worldIn, pos);
		}

		protected int bonemealSteps(EaglercraftRandom rand) {
			return 1;
		}

		public int quantityDroppedWithBonus(int fortune, EaglercraftRandom random) {
			return 1;
		}

		public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
				@Nullable TileEntity te, ItemStack stack) {
			player.addStat(StatList.getBlockStats(this));
			player.addExhaustion(0.005F);
			this.dropBlockAsItem(worldIn, pos, state, 0);
		}
	}
}
