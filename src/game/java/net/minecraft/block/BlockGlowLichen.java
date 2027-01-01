package net.minecraft.block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): glow lichen, a thin glowing growth on any of
 * the six faces of the blocks around it (1.20's MultifaceBlock). It gives
 * light 7, has no collision, only drops with shears (one per face), bone meal
 * spreads it to a face next to it, and it falls off the faces whose block goes.
 * <p>
 * Block data has 16 values, too few for 6 faces, so there are 4 blocks of
 * this class: one for each combination of the floor and ceiling faces
 * ({@link #DOWN}, {@link #UP}); their data holds the 4 wall faces.
 */
public class BlockGlowLichen extends Block implements IGrowable {
	public static final PropertyBool DOWN = PropertyBool.create("down");
	public static final PropertyBool UP = PropertyBool.create("up");
	public static final PropertyBool NORTH = PropertyBool.create("north");
	public static final PropertyBool SOUTH = PropertyBool.create("south");
	public static final PropertyBool WEST = PropertyBool.create("west");
	public static final PropertyBool EAST = PropertyBool.create("east");
	/** By {@link EnumFacing#getIndex()}: down, up, north, south, west, east. */
	public static final PropertyBool[] FACES = { DOWN, UP, NORTH, SOUTH, WEST, EAST };

	/** The 4 blocks, by (down ? 1 : 0) | (up ? 2 : 0). Set by {@link AeroBlocks120c}. */
	public static final BlockGlowLichen[] BLOCKS = new BlockGlowLichen[4];

	private static final float T = 0.0625F;
	private static final AxisAlignedBB[] FACE_BOXES = { new AxisAlignedBB(0, 0, 0, 1, T, 1),
			new AxisAlignedBB(0, 1 - T, 0, 1, 1, 1), new AxisAlignedBB(0, 0, 0, 1, 1, T),
			new AxisAlignedBB(0, 0, 1 - T, 1, 1, 1), new AxisAlignedBB(0, 0, 0, T, 1, 1),
			new AxisAlignedBB(1 - T, 0, 0, 1, 1, 1) };

	/** The floor and ceiling faces this block has (bits 0 and 1 of a face mask). */
	public final int upDown;

	public BlockGlowLichen(int upDown) {
		super(Material.VINE, MapColor.SILVER);
		this.upDown = upDown;
		IBlockState s = this.blockState.getBaseState();

		for (int i = 0; i < 6; ++i) {
			s = s.withProperty(FACES[i], Boolean.valueOf(i < 2 && (upDown & (1 << i)) != 0));
		}

		this.setDefaultState(s);
		this.setHardness(0.2F);
		this.setLightLevel(7.0F / 15.0F);

		if (upDown == 0) {
			this.setCreativeTab(net.minecraft.creativetab.CreativeTabs.DECORATIONS);
		}
	}

	// ------------------------------------------------------------ faces

	/** The faces of a glow lichen state, as a mask of 1 << {@link EnumFacing#getIndex()} (0 for anything else). */
	public static int mask(IBlockState state) {
		if (!(state.getBlock() instanceof BlockGlowLichen)) {
			return 0;
		}

		int m = 0;

		for (int i = 0; i < 6; ++i) {
			if (((Boolean) state.getValue(FACES[i])).booleanValue()) {
				m |= 1 << i;
			}
		}

		return m;
	}

	/** The glow lichen state with these faces (null for none). */
	@Nullable
	public static IBlockState withMask(int mask) {
		if ((mask & 63) == 0) {
			return null;
		}

		return BLOCKS[mask & 3].getStateFromMeta((mask >> 2) & 15);
	}

	public static boolean hasFace(IBlockState state, EnumFacing face) {
		return (mask(state) & (1 << face.getIndex())) != 0;
	}

	/** Whether a face can stick to the block on that side (1.20: its full side). */
	public static boolean canAttach(IBlockAccess world, BlockPos pos, EnumFacing face) {
		BlockPos p = pos.offset(face);
		return world.getBlockState(p).func_193401_d(world, p, face.getOpposite()) == BlockFaceShape.SOLID;
	}

	/** 1.20's isValidStateForPlacement: {@code state} (at {@code pos}) can get the face. */
	public static boolean canAddFace(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
		// (1.20: glow lichen also grows into water, holding it)
		boolean replaceable = state.getMaterial() == Material.AIR || state.getBlock() instanceof BlockGlowLichen
				|| state.getBlock() instanceof BlockLiquid && AeroWaterlogging.isWaterSource(state);
		return replaceable && !hasFace(state, face) && canAttach(world, pos, face);
	}

	/** {@code state} with one more face (or a new glow lichen when it isn't one yet). */
	public static IBlockState addFace(IBlockState state, EnumFacing face) {
		return keepWater(state, withMask(mask(state) | (1 << face.getIndex())));
	}

	/** {@code next} with the water {@code before} held, if any. */
	@Nullable
	static IBlockState keepWater(IBlockState before, @Nullable IBlockState next) {
		return next != null && AeroWaterlogging.isWaterSource(before)
				? next.withProperty(AeroWaterlogging.WATERLOGGED, Boolean.TRUE)
				: next;
	}

	/** The 4 blocks of this kind of multiface block (glow lichen; sculk vein overrides it). */
	public BlockGlowLichen[] family() {
		return BLOCKS;
	}

	/** This kind's state with these faces (null for none), keeping the water of {@code before}. */
	@Nullable
	public IBlockState withMaskOf(IBlockState before, int mask) {
		if ((mask & 63) == 0) {
			return null;
		}

		return keepWater(before, this.family()[mask & 3].getStateFromMeta((mask >> 2) & 15));
	}

	/** {@code state} with one more face of this kind. */
	public IBlockState addFaceTo(IBlockState state, EnumFacing face) {
		int m = state.getBlock().getClass() == this.getClass() ? mask(state) : 0;
		return this.withMaskOf(state, m | (1 << face.getIndex()));
	}

	/** Whether {@code state} can take a face of this kind (air, water, or this kind). */
	public boolean canAddFaceTo(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
		boolean same = state.getBlock().getClass() == this.getClass();
		boolean replaceable = state.getMaterial() == Material.AIR || same
				|| state.getBlock() instanceof BlockLiquid && AeroWaterlogging.isWaterSource(state);
		return replaceable && !(same && hasFace(state, face)) && canAttach(world, pos, face);
	}

	// ------------------------------------------------------------ block

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(NORTH, Boolean.valueOf((meta & 1) != 0))
				.withProperty(SOUTH, Boolean.valueOf((meta & 2) != 0))
				.withProperty(WEST, Boolean.valueOf((meta & 4) != 0))
				.withProperty(EAST, Boolean.valueOf((meta & 8) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return (mask(state) >> 2) & 15;
	}

	protected BlockStateContainer createBlockState() {
		return AeroWaterlogging.container(this, DOWN, UP, NORTH, SOUTH, WEST, EAST);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		AxisAlignedBB box = null;
		int m = mask(state);

		for (int i = 0; i < 6; ++i) {
			if ((m & (1 << i)) != 0) {
				box = box == null ? FACE_BOXES[i] : box.union(FACE_BOXES[i]);
			}
		}

		return box == null ? FACE_BOXES[0] : box;
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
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

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		for (EnumFacing f : EnumFacing.values()) {
			if (canAttach(worldIn, pos, f)) {
				return true;
			}
		}

		return false;
	}

	public boolean canPlaceBlockOnSide(World worldIn, BlockPos pos, EnumFacing side) {
		return this.canAddFaceTo(worldIn, worldIn.getBlockState(pos), pos, side.getOpposite());
	}

	/** The faces that lost their block fall off (all of them: the lichen goes). */
	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		int m = mask(state), kept = m;

		for (EnumFacing f : EnumFacing.values()) {
			if ((m & (1 << f.getIndex())) != 0 && !canAttach(worldIn, pos, f)) {
				kept &= ~(1 << f.getIndex());
			}
		}

		if (kept != m) {
			IBlockState next = this.withMaskOf(state, kept);

			if (next == null) {
				worldIn.setBlockToAir(pos);
			} else {
				worldIn.setBlockState(pos, next, 2);
			}
		}
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Items.AIR;
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this.family()[0]);
	}

	/** Only shears get it (one per face), like 1.20. */
	public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
			@Nullable TileEntity te, ItemStack stack) {
		if (!worldIn.isRemote && stack.getItem() == Items.SHEARS) {
			player.addStat(StatList.getBlockStats(this));
			spawnAsEntity(worldIn, pos, new ItemStack(BLOCKS[0], Integer.bitCount(mask(state))));
		} else {
			super.harvestBlock(worldIn, player, pos, state, te, stack);
		}
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		int m = mask(state), out = m & 3;

		for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
			if ((m & (1 << f.getIndex())) != 0) {
				out |= 1 << rot.rotate(f).getIndex();
			}
		}

		return this.withMaskOf(state, out);
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		int m = mask(state), out = m & 3;

		for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
			if ((m & (1 << f.getIndex())) != 0) {
				out |= 1 << mirrorIn.mirror(f).getIndex();
			}
		}

		return this.withMaskOf(state, out);
	}

	// ------------------------------------------------------------ spreading (1.20's MultifaceSpreader)

	/** Where a face can spread: the same block, the block beside it, or around the corner. */
	@Nullable
	private static Object[] spreadTarget(World world, IBlockState state, BlockPos pos, EnumFacing face,
			EnumFacing dir) {
		if (dir.getAxis() == face.getAxis() || !hasFace(state, face) || hasFace(state, dir)) {
			return null;
		}

		BlockPos[] spots = { pos, pos.offset(dir), pos.offset(dir).offset(face) };
		EnumFacing[] faces = { dir, face, dir.getOpposite() };

		for (int i = 0; i < 3; ++i) {
			IBlockState there = world.getBlockState(spots[i]);

			if (canAddFace(world, there, spots[i], faces[i])) {
				return new Object[] { spots[i], faces[i] };
			}
		}

		return null;
	}

	private static boolean spread(World world, BlockPos pos, IBlockState state, EnumFacing face, EnumFacing dir) {
		Object[] t = spreadTarget(world, state, pos, face, dir);

		if (t == null) {
			return false;
		}

		BlockPos p = (BlockPos) t[0];
		world.setBlockState(p, addFace(world.getBlockState(p), (EnumFacing) t[1]), 2);
		return true;
	}

	private static List<EnumFacing> shuffled(EaglercraftRandom rand) {
		List<EnumFacing> list = new ArrayList<EnumFacing>();
		Collections.addAll(list, EnumFacing.values());

		for (int i = list.size() - 1; i > 0; --i) {
			Collections.swap(list, i, rand.nextInt(i + 1));
		}

		return list;
	}

	/** 1.20's spreadFromFaceTowardRandomDirection (world generation). */
	public static boolean spreadFromFace(World world, EaglercraftRandom rand, BlockPos pos, EnumFacing face) {
		IBlockState state = world.getBlockState(pos);

		for (EnumFacing dir : shuffled(rand)) {
			if (spread(world, pos, state, face, dir)) {
				return true;
			}
		}

		return false;
	}

	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		for (EnumFacing face : EnumFacing.values()) {
			for (EnumFacing dir : EnumFacing.values()) {
				if (spreadTarget(worldIn, state, pos, face, dir) != null) {
					return true;
				}
			}
		}

		return false;
	}

	public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	/** Bone meal: one face spreads one step (1.20's spreadFromRandomFaceTowardRandomDirection). */
	public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		for (EnumFacing face : shuffled(rand)) {
			if (hasFace(state, face)) {
				for (EnumFacing dir : shuffled(rand)) {
					if (spread(worldIn, pos, state, face, dir)) {
						return;
					}
				}
			}
		}
	}

	// ------------------------------------------------------------ world generation

	/**
	 * 1.20's glow_lichen feature (MultifaceGrowthFeature): at an air block, a
	 * face on a wall or ceiling of stone, deepslate, tuff or calcite; half of
	 * them spread a little.
	 */
	public static boolean generate(World world, EaglercraftRandom rand, BlockPos origin) {
		IBlockState o = world.getBlockState(origin);

		if (!world.isAirBlock(origin) && !(o.getBlock() instanceof BlockLiquid && AeroWaterlogging.isWaterSource(o))) {
			return false;
		}

		List<EnumFacing> dirs = placeDirections(rand, null);

		if (placeAt(world, rand, origin, dirs)) {
			return true;
		}

		for (EnumFacing d : dirs) {
			// (1.20 searches "20" blocks this way, but its loop always looks at the first one)
			BlockPos p = origin.offset(d);
			IBlockState s = world.getBlockState(p);

			if (s.getMaterial() != Material.AIR && !(s.getBlock() instanceof BlockGlowLichen)
					&& !(s.getBlock() instanceof BlockLiquid && AeroWaterlogging.isWaterSource(s))) {
				continue;
			}

			if (placeAt(world, rand, p, placeDirections(rand, d.getOpposite()))) {
				return true;
			}
		}

		return false;
	}

	/** The faces world generation may use (walls and ceilings), shuffled. */
	private static List<EnumFacing> placeDirections(EaglercraftRandom rand, @Nullable EnumFacing except) {
		List<EnumFacing> list = new ArrayList<EnumFacing>();

		for (EnumFacing f : shuffled(rand)) {
			if (f != EnumFacing.DOWN && f != except) {
				list.add(f);
			}
		}

		return list;
	}

	private static boolean placeAt(World world, EaglercraftRandom rand, BlockPos pos, List<EnumFacing> dirs) {
		IBlockState here = world.getBlockState(pos);

		for (EnumFacing d : dirs) {
			IBlockState on = world.getBlockState(pos.offset(d));

			if (growsOn(on)) {
				if (!canAddFace(world, here, pos, d)) {
					return false;
				}

				world.setBlockState(pos, addFace(here, d), 2);

				if (rand.nextFloat() < 0.5F) {
					spreadFromFace(world, rand, pos, d);
				}

				return true;
			}
		}

		return false;
	}

	/** 1.20's can_be_placed_on: stone, andesite, diorite, granite, calcite, tuff, deepslate (+ dripstone). */
	private static boolean growsOn(IBlockState s) {
		Block b = s.getBlock();
		return (b == Blocks.STONE && s.getValue(BlockStone.VARIANT) != BlockStone.EnumType.GRANITE_SMOOTH
				&& s.getValue(BlockStone.VARIANT) != BlockStone.EnumType.DIORITE_SMOOTH
				&& s.getValue(BlockStone.VARIANT) != BlockStone.EnumType.ANDESITE_SMOOTH)
				|| b == AeroBlocks.DEEPSLATE || b == AeroBlocks.TUFF || b == AeroBlocks.CALCITE;
	}
}
