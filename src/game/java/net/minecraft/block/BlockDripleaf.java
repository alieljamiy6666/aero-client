package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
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
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): big and small dripleaves (lush caves).
 * <ul>
 * <li>Big dripleaf: a leaf on a stem you can stand on; it tilts down under you
 * (unstable, then partial, then full: you fall through) and comes back up
 * after 5 seconds; a projectile tilts it at once; redstone power keeps it up.
 * Bone meal makes it one block taller. Grows on clay, moss, dirt and farmland.</li>
 * <li>Small dripleaf: a two-block plant on clay or moss; bone meal turns it into
 * a big dripleaf 2-5 blocks tall; only shears pick it up.</li>
 * </ul>
 */
public final class BlockDripleaf {
	public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
	public static final PropertyEnum<Tilt> TILT = PropertyEnum.<Tilt>create("tilt", Tilt.class);
	public static final PropertyEnum<BlockDoublePlant.EnumBlockHalf> HALF = PropertyEnum
			.<BlockDoublePlant.EnumBlockHalf>create("half", BlockDoublePlant.EnumBlockHalf.class);

	public static BigLeaf BIG_DRIPLEAF;
	/** The big dripleaf holding water (a block of its own: the dry one's data is full). */
	public static BigLeaf BIG_DRIPLEAF_WET;
	public static Stem BIG_DRIPLEAF_STEM;
	public static Small SMALL_DRIPLEAF;

	private BlockDripleaf() {
	}

	public static enum Tilt implements IStringSerializable {
		NONE("none", -1), UNSTABLE("unstable", 10), PARTIAL("partial", 10), FULL("full", 100);

		private final String name;
		/** Ticks until the next tilt (1.20's DELAY_UNTIL_NEXT_TILT_STATE). */
		public final int delay;

		private Tilt(String name, int delay) {
			this.name = name;
			this.delay = delay;
		}

		public String getName() {
			return this.name;
		}

		public String toString() {
			return this.name;
		}
	}

	/** 1.20's big_dripleaf_placeable: clay, moss, dirt and farmland. */
	public static boolean bigPlaceable(Block b) {
		return b == Blocks.CLAY || b == Blocks.FARMLAND || BlockLush.isDirt(b);
	}

	/** 1.20's small_dripleaf_placeable: clay and moss. */
	public static boolean smallPlaceable(Block b) {
		return b == Blocks.CLAY || b == AeroBlocks.MOSS_BLOCK;
	}

	/** 1.20's BigDripleafBlock.canReplace: air, water and small dripleaves (bone meal, world generation). */
	public static boolean canGrowInto(World world, BlockPos pos) {
		if (pos.getY() < 0 || pos.getY() >= 256) {
			return false;
		}

		IBlockState s = world.getBlockState(pos);
		return s.getMaterial() == Material.AIR || s.getMaterial() == Material.WATER || s.getBlock() == SMALL_DRIPLEAF;
	}

	/** {@code state}, holding water if there is a water source at {@code pos} now (1.20). */
	static IBlockState wetIfWater(World world, BlockPos pos, IBlockState state) {
		return AeroWaterlogging.withWaterlogged(state, AeroWaterlogging.isWaterSource(world, pos));
	}

	/**
	 * 1.20's placeWithRandomHeight: a big dripleaf 2-5 blocks tall from
	 * {@code pos} up, as tall as there is room for.
	 */
	public static void placeWithRandomHeight(World world, EaglercraftRandom rand, BlockPos pos, EnumFacing facing) {
		int height = 2 + rand.nextInt(4);
		int n = 0;

		while (n < height && canGrowInto(world, pos.up(n))) {
			++n;
		}

		placeColumn(world, pos, n, facing);
	}

	/** A big dripleaf of {@code height} blocks (stems and the leaf on top). */
	public static void placeColumn(World world, BlockPos pos, int height, EnumFacing facing) {
		for (int i = 0; i < height - 1; ++i) {
			BlockPos p = pos.up(i);
			world.setBlockState(p, wetIfWater(world, p, BIG_DRIPLEAF_STEM.getDefaultState().withProperty(FACING, facing)), 2);
		}

		if (height > 0) {
			BlockPos p = pos.up(height - 1);
			world.setBlockState(p, wetIfWater(world, p, BIG_DRIPLEAF.getDefaultState().withProperty(FACING, facing)), 2);
		}
	}

	private static boolean isBigPart(Block b) {
		return b instanceof BigLeaf || b == BIG_DRIPLEAF_STEM;
	}

	/** The leaf at the top of the plant the stem at {@code pos} belongs to (or null). */
	@Nullable
	private static BlockPos leafAbove(World world, BlockPos pos) {
		BlockPos p = pos;

		for (int i = 0; i < 256 && world.getBlockState(p).getBlock() == BIG_DRIPLEAF_STEM; ++i) {
			p = p.up();
		}

		return world.getBlockState(p).getBlock() instanceof BigLeaf ? p : null;
	}

	/** Bone meal on a big dripleaf leaf: it moves up a block, leaving a stem. */
	private static boolean canGrowLeaf(World world, @Nullable BlockPos leaf) {
		return leaf != null && canGrowInto(world, leaf.up());
	}

	private static void growLeaf(World world, BlockPos leaf) {
		IBlockState s = world.getBlockState(leaf);

		if (!(s.getBlock() instanceof BigLeaf) || !canGrowInto(world, leaf.up())) {
			return;
		}

		EnumFacing f = (EnumFacing) s.getValue(FACING);
		boolean wet = AeroWaterlogging.isWaterlogged(s);
		world.setBlockState(leaf.up(), wetIfWater(world, leaf.up(), BIG_DRIPLEAF.getDefaultState().withProperty(FACING, f)), 2);
		world.setBlockState(leaf, BIG_DRIPLEAF_STEM.getDefaultState().withProperty(FACING, f).withProperty(AeroWaterlogging.WATERLOGGED, Boolean.valueOf(wet)), 2);
	}

	/**
	 * The dripleaf blocks: no full shapes, a cutout model. (1.20 lets them hold
	 * water, so flowing water and lava stop at them instead of washing them away.)
	 */
	public abstract static class Plant extends Block {
		protected Plant(MapColor color) {
			super(Material.PLANTS, color);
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

		public IBlockState withRotation(IBlockState state, Rotation rot) {
			return state.withProperty(FACING, rot.rotate((EnumFacing) state.getValue(FACING)));
		}

		public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
			return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(FACING)));
		}

		/** Breaks it (with its drops) when it can't stay. */
		protected void breakIfLoose(World world, BlockPos pos, IBlockState state) {
			if (!this.canStay(world, pos)) {
				this.dropBlockAsItem(world, pos, state, 0);
				world.setBlockToAir(pos);
			}
		}

		protected abstract boolean canStay(World world, BlockPos pos);

		/** Holding water, it dims light like water (by 1, like 1.13 and later). */
		public int getLightOpacity(IBlockState state) {
			return AeroWaterlogging.isWaterlogged(state) ? 1 : 0;
		}

		/**
		 * Its water flows out a moment later (like the other blocks that hold water), so
		 * the other half of a plant put down right after it is there first.
		 */
		public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
			if (AeroWaterlogging.isWaterlogged(state)) {
				AeroWaterlogging.scheduleFlow(worldIn, pos);
			}
		}

		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			return super.canPlaceBlockAt(worldIn, pos) && this.canStay(worldIn, pos);
		}
	}

	// ================================================================== big dripleaf (the leaf)

	public static class BigLeaf extends Plant implements IGrowable, AeroWaterlogging.Waterloggable {
		private static final AxisAlignedBB LEAF = new AxisAlignedBB(0.0D, 0.6875D, 0.0D, 1.0D, 0.9375D, 1.0D);
		private static final AxisAlignedBB LEAF_PARTIAL = new AxisAlignedBB(0.0D, 0.6875D, 0.0D, 1.0D, 0.8125D, 1.0D);
		private static final AxisAlignedBB OUTLINE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.9375D, 1.0D);

		/** Whether this is the block of big dripleaves holding water. */
		public final boolean wet;

		public BigLeaf(boolean wet) {
			super(MapColor.FOLIAGE);
			this.wet = wet;
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
					.withProperty(TILT, Tilt.NONE));
			this.setHardness(0.1F);

			if (!wet) {
				this.setCreativeTab(CreativeTabs.DECORATIONS);
			}
		}

		public boolean isWaterlogged(IBlockState state) {
			return this.wet;
		}

		public IBlockState withWaterlogged(IBlockState state, boolean wet) {
			return (wet ? BIG_DRIPLEAF_WET : BIG_DRIPLEAF).getStateFromMeta(this.getMetaFromState(state));
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
					.withProperty(TILT, Tilt.values()[(meta >> 2) & 3]);
		}

		public int getMetaFromState(IBlockState state) {
			return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex()
					| ((Tilt) state.getValue(TILT)).ordinal() << 2;
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING, TILT });
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			return OUTLINE;
		}

		/** 1.20: you stand on the leaf until it is fully tilted. */
		@Nullable
		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
			switch ((Tilt) state.getValue(TILT)) {
			case FULL:
				return NULL_AABB;
			case PARTIAL:
				return LEAF_PARTIAL;
			default:
				return LEAF;
			}
		}

		public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
			IBlockState s = worldIn.getBlockState(pos);
			return s.getBlock() instanceof BigLeaf && s.getValue(TILT) == Tilt.FULL;
		}

		protected boolean canStay(World world, BlockPos pos) {
			Block below = world.getBlockState(pos.down()).getBlock();
			return isBigPart(below) || bigPlaceable(below);
		}

		/** On top of another big dripleaf: it takes its facing (1.20). */
		public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
				float hitZ, int meta, EntityLivingBase placer) {
			IBlockState below = worldIn.getBlockState(pos.down());
			EnumFacing f = isBigPart(below.getBlock()) ? (EnumFacing) below.getValue(FACING)
					: placer.getHorizontalFacing().getOpposite();
			return wetIfWater(worldIn, pos, BIG_DRIPLEAF.getDefaultState().withProperty(FACING, f));
		}

		/** A leaf under the new one becomes a stem (keeping its water). */
		public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
			IBlockState below = worldIn.getBlockState(pos.down());

			if (below.getBlock() instanceof BigLeaf) {
				worldIn.setBlockState(pos.down(), BIG_DRIPLEAF_STEM.getDefaultState()
						.withProperty(FACING, below.getValue(FACING))
						.withProperty(AeroWaterlogging.WATERLOGGED, Boolean.valueOf(AeroWaterlogging.isWaterlogged(below))), 2);
			}

			super.onBlockAdded(worldIn, pos, state);
		}

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			if (!this.canStay(worldIn, pos)) {
				this.breakIfLoose(worldIn, pos, state);
				return;
			}

			AeroWaterlogging.flowOut(worldIn, pos);

			if (!worldIn.isRemote && worldIn.isBlockPowered(pos) && state.getValue(TILT) != Tilt.NONE) {
				resetTilt(worldIn, pos, state);
			}
		}

		/** 1.20's entityInside / onProjectileHit: something on the leaf, or a projectile hitting it. */
		public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
			if (worldIn.isRemote) {
				return;
			}

			Tilt tilt = (Tilt) state.getValue(TILT);

			if (entityIn instanceof IProjectile) {
				if (tilt != Tilt.FULL && !worldIn.isBlockPowered(pos)) {
					setTilt(worldIn, pos, state, Tilt.FULL, AeroSounds.BIG_DRIPLEAF_TILT_DOWN);
				}
			} else if (tilt == Tilt.NONE && entityIn.onGround && entityIn.posY > (double) pos.getY() + 0.6875D
					&& !worldIn.isBlockPowered(pos)) {
				setTilt(worldIn, pos, state, Tilt.UNSTABLE, null);
			}
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (worldIn.isBlockPowered(pos)) {
				resetTilt(worldIn, pos, state);
				return;
			}

			switch ((Tilt) state.getValue(TILT)) {
			case UNSTABLE:
				setTilt(worldIn, pos, state, Tilt.PARTIAL, AeroSounds.BIG_DRIPLEAF_TILT_DOWN);
				break;
			case PARTIAL:
				setTilt(worldIn, pos, state, Tilt.FULL, AeroSounds.BIG_DRIPLEAF_TILT_DOWN);
				break;
			case FULL:
				resetTilt(worldIn, pos, state);
				break;
			default:
				break;
			}
		}

		private void resetTilt(World world, BlockPos pos, IBlockState state) {
			setTilt(world, pos, state, Tilt.NONE, AeroSounds.BIG_DRIPLEAF_TILT_UP);
		}

		private void setTilt(World world, BlockPos pos, IBlockState state, Tilt tilt, @Nullable SoundEvent sound) {
			Tilt was = (Tilt) state.getValue(TILT);
			world.setBlockState(pos, state.withProperty(TILT, tilt), 2);

			if (sound != null && was != tilt) {
				world.playSound((EntityPlayer) null, pos, sound, SoundCategory.BLOCKS, 1.0F,
						0.8F + world.rand.nextFloat() * 0.4F);
			}

			if (tilt.delay > 0) {
				world.scheduleUpdate(pos, this, tilt.delay);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Item.getItemFromBlock(BIG_DRIPLEAF);
		}

		public int damageDropped(IBlockState state) {
			return 0;
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return new ItemStack(BIG_DRIPLEAF);
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return canGrowLeaf(worldIn, pos);
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			growLeaf(worldIn, pos);
		}
	}

	// ================================================================== big dripleaf stem

	public static class Stem extends Plant implements IGrowable, AeroWaterlogging.Waterloggable {
		/** By horizontal index (south, west, north, east): 1.20's stem shapes. */
		private static final AxisAlignedBB[] SHAPES = {
				new AxisAlignedBB(0.3125D, 0.0D, 0.0625D, 0.6875D, 1.0D, 0.4375D),
				new AxisAlignedBB(0.5625D, 0.0D, 0.3125D, 0.9375D, 1.0D, 0.6875D),
				new AxisAlignedBB(0.3125D, 0.0D, 0.5625D, 0.6875D, 1.0D, 0.9375D),
				new AxisAlignedBB(0.0625D, 0.0D, 0.3125D, 0.4375D, 1.0D, 0.6875D) };

		public Stem() {
			super(MapColor.FOLIAGE);
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
					.withProperty(AeroWaterlogging.WATERLOGGED, Boolean.FALSE));
			this.setHardness(0.1F);
		}

		public boolean isWaterlogged(IBlockState state) {
			return ((Boolean) state.getValue(AeroWaterlogging.WATERLOGGED)).booleanValue();
		}

		public IBlockState withWaterlogged(IBlockState state, boolean wet) {
			return state.withProperty(AeroWaterlogging.WATERLOGGED, Boolean.valueOf(wet));
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
					.withProperty(AeroWaterlogging.WATERLOGGED, Boolean.valueOf((meta & 4) != 0));
		}

		public int getMetaFromState(IBlockState state) {
			return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex() | (this.isWaterlogged(state) ? 4 : 0);
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING, AeroWaterlogging.WATERLOGGED });
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			return SHAPES[((EnumFacing) state.getValue(FACING)).getHorizontalIndex()];
		}

		@Nullable
		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
			return NULL_AABB;
		}

		public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
			return true;
		}

		/** 1.20: on a stem or the ground, under a stem or the leaf. */
		protected boolean canStay(World world, BlockPos pos) {
			Block below = world.getBlockState(pos.down()).getBlock();
			Block above = world.getBlockState(pos.up()).getBlock();
			return (below == this || bigPlaceable(below)) && isBigPart(above);
		}

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			if (!this.canStay(worldIn, pos)) {
				worldIn.scheduleUpdate(pos, this, 1);
			} else {
				AeroWaterlogging.flowOut(worldIn, pos);
			}
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (!this.canStay(worldIn, pos)) {
				worldIn.destroyBlock(pos, true);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Item.getItemFromBlock(BIG_DRIPLEAF);
		}

		public int damageDropped(IBlockState state) {
			return 0;
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return new ItemStack(BIG_DRIPLEAF);
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return canGrowLeaf(worldIn, leafAbove(worldIn, pos));
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			BlockPos leaf = leafAbove(worldIn, pos);

			if (leaf != null) {
				growLeaf(worldIn, leaf);
			}
		}
	}

	// ================================================================== small dripleaf

	public static class Small extends Plant implements IGrowable, AeroWaterlogging.Waterloggable {
		private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.8125D, 0.875D);

		public Small() {
			super(MapColor.FOLIAGE);
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
					.withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER)
					.withProperty(AeroWaterlogging.WATERLOGGED, Boolean.FALSE));
			this.setHardness(0.0F);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public boolean isWaterlogged(IBlockState state) {
			return ((Boolean) state.getValue(AeroWaterlogging.WATERLOGGED)).booleanValue();
		}

		public IBlockState withWaterlogged(IBlockState state, boolean wet) {
			return state.withProperty(AeroWaterlogging.WATERLOGGED, Boolean.valueOf(wet));
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
					.withProperty(HALF, (meta & 4) != 0 ? BlockDoublePlant.EnumBlockHalf.UPPER : BlockDoublePlant.EnumBlockHalf.LOWER)
					.withProperty(AeroWaterlogging.WATERLOGGED, Boolean.valueOf((meta & 8) != 0));
		}

		public int getMetaFromState(IBlockState state) {
			return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex()
					| (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER ? 4 : 0)
					| (this.isWaterlogged(state) ? 8 : 0);
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING, HALF, AeroWaterlogging.WATERLOGGED });
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
			net.minecraft.util.math.Vec3d o = state.func_191059_e(source, pos);
			return SHAPE.offset(o.xCoord, o.yCoord, o.zCoord);
		}

		@Nullable
		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
			return NULL_AABB;
		}

		public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
			return true;
		}

		public Block.EnumOffsetType getOffsetType() {
			return Block.EnumOffsetType.XYZ;
		}

		private static boolean upper(IBlockState s) {
			return s.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER;
		}

		/** (for the lower half and placing) on clay or moss, with room for the top half. */
		protected boolean canStay(World world, BlockPos pos) {
			return smallPlaceable(world.getBlockState(pos.down()).getBlock());
		}

		public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
			// (the top half goes where a block could be placed: air, water, grass...)
			return pos.getY() < 255 && super.canPlaceBlockAt(worldIn, pos)
					&& worldIn.getBlockState(pos.up()).getMaterial().isReplaceable();
		}

		public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
				float hitZ, int meta, EntityLivingBase placer) {
			return wetIfWater(worldIn, pos, this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite()));
		}

		public void onBlockPlacedBy(World worldIn, BlockPos pos, IBlockState state, EntityLivingBase placer,
				ItemStack stack) {
			worldIn.setBlockState(pos.up(), wetIfWater(worldIn, pos.up(),
					state.withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER)), 2);
		}

		/** Places both halves (world generation). */
		public static void place(World world, BlockPos pos, EnumFacing facing) {
			IBlockState s = SMALL_DRIPLEAF.getDefaultState().withProperty(FACING, facing);
			world.setBlockState(pos, wetIfWater(world, pos, s), 2);
			world.setBlockState(pos.up(), wetIfWater(world, pos.up(), s.withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER)), 2);
		}

		public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
			boolean ok;

			if (upper(state)) {
				IBlockState below = worldIn.getBlockState(pos.down());
				ok = below.getBlock() == this && !upper(below);
			} else {
				IBlockState above = worldIn.getBlockState(pos.up());
				ok = this.canStay(worldIn, pos) && above.getBlock() == this && upper(above);
			}

			if (!ok) {
				worldIn.setBlockToAir(pos);
			} else {
				AeroWaterlogging.flowOut(worldIn, pos);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return new ItemStack(SMALL_DRIPLEAF);
		}

		/** Only shears get it, like 1.20. */
		public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
				@Nullable TileEntity te, ItemStack stack) {
			if (!worldIn.isRemote && stack.getItem() == Items.SHEARS) {
				player.addStat(StatList.getBlockStats(this));
				spawnAsEntity(worldIn, pos, new ItemStack(SMALL_DRIPLEAF));
			} else {
				super.harvestBlock(worldIn, player, pos, state, te, stack);
			}
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return true;
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		/** Bone meal: it becomes a big dripleaf 2-5 blocks tall. */
		public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			BlockPos lower = upper(state) ? pos.down() : pos;
			IBlockState low = worldIn.getBlockState(lower);

			if (low.getBlock() != this) {
				return;
			}

			EnumFacing facing = (EnumFacing) low.getValue(FACING);
			worldIn.setBlockState(lower.up(), Blocks.AIR.getDefaultState(), 18);
			placeWithRandomHeight(worldIn, rand, lower, facing);
		}
	}

	/** The world generation dripleaves of 1.20's lush caves: one small (1 in 5) or a big one 1-5 tall. */
	public static void generate(World world, EaglercraftRandom rand, BlockPos pos) {
		EnumFacing facing = EnumFacing.Plane.HORIZONTAL.random(rand);
		int pick = rand.nextInt(5);

		if (pick == 0) {
			if (canGrowInto(world, pos) && canGrowInto(world, pos.up())
					&& smallPlaceable(world.getBlockState(pos.down()).getBlock())) {
				Small.place(world, pos, facing);
			}

			return;
		}

		// 1.20's block_column: 0-4 stems (2 in 3) or none, then the leaf
		int stems = rand.nextInt(3) < 2 ? rand.nextInt(5) : 0;
		int n = 0;

		while (n < stems + 1 && canGrowInto(world, pos.up(n))) {
			++n;
		}

		if (n > 0 && bigPlaceable(world.getBlockState(pos.down()).getBlock())) {
			placeColumn(world, pos, n, facing);
		}
	}
}
