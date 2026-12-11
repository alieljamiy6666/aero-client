package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client: the Bamboo plant (Minecraft 1.14+, as in 1.20). Same rules as
 * 1.20's BambooStalkBlock: grows up to 16 tall (1/3 chance per random tick
 * with light 9+), gets thicker (AGE 1) as it grows, has small/large leaves
 * near the top, STAGE 1 means it has stopped growing. Bone meal adds 1-2
 * blocks. Breaks instantly with a sword; breaking it breaks everything above.
 * Grows in jungles (see AeroBamboo).
 */
public class BlockBamboo extends Block implements IGrowable {
	public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 1);
	public static final PropertyEnum<Leaves> LEAVES = PropertyEnum.<Leaves>create("leaves", Leaves.class);
	public static final PropertyInteger STAGE = PropertyInteger.create("stage", 0, 1);
	public static final int MAX_HEIGHT = 16;

	private static final AxisAlignedBB SMALL = new AxisAlignedBB(0.3125D, 0.0D, 0.3125D, 0.6875D, 1.0D, 0.6875D);
	private static final AxisAlignedBB LARGE = new AxisAlignedBB(0.1875D, 0.0D, 0.1875D, 0.8125D, 1.0D, 0.8125D);
	private static final AxisAlignedBB COLLISION = new AxisAlignedBB(0.40625D, 0.0D, 0.40625D, 0.59375D, 1.0D,
			0.59375D);

	public static enum Leaves implements IStringSerializable {
		NONE("none"), SMALL("small"), LARGE("large");

		private final String name;

		private Leaves(String name) {
			this.name = name;
		}

		public String getName() {
			return this.name;
		}

		public String toString() {
			return this.name;
		}
	}

	public BlockBamboo() {
		super(Material.WOOD, MapColor.FOLIAGE);
		this.setDefaultState(this.blockState.getBaseState().withProperty(AGE, Integer.valueOf(0))
				.withProperty(LEAVES, Leaves.NONE).withProperty(STAGE, Integer.valueOf(0)));
		this.setTickRandomly(true);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	/** What bamboo (stalks and shoots) can stand on, like 1.20's BAMBOO_PLANTABLE_ON tag. */
	public static boolean isPlantableOn(IBlockState state) {
		Block b = state.getBlock();
		return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.MYCELIUM || b == Blocks.SAND
				|| b == Blocks.GRAVEL || b == Blocks.FARMLAND || b == AeroBlocks.BAMBOO_STALK
				|| b == AeroBlocks.BAMBOO_SAPLING;
	}

	/**
	 * What placing bamboo at {@code pos} makes (1.20's getStateForPlacement): a
	 * stalk on bamboo or a shoot, a shoot on the ground, or null if it can't go there.
	 */
	@Nullable
	public static IBlockState stateForPlacement(World world, BlockPos pos) {
		IBlockState below = world.getBlockState(pos.down());

		if (!isPlantableOn(below)) {
			return null;
		}

		if (below.getBlock() == AeroBlocks.BAMBOO_SAPLING) {
			return AeroBlocks.BAMBOO_STALK.getDefaultState().withProperty(AGE, Integer.valueOf(0));
		}

		if (below.getBlock() == AeroBlocks.BAMBOO_STALK) {
			int age = ((Integer) below.getValue(AGE)).intValue() > 0 ? 1 : 0;
			return AeroBlocks.BAMBOO_STALK.getDefaultState().withProperty(AGE, Integer.valueOf(age));
		}

		IBlockState above = world.getBlockState(pos.up());
		return above.getBlock() == AeroBlocks.BAMBOO_STALK
				? AeroBlocks.BAMBOO_STALK.getDefaultState().withProperty(AGE, above.getValue(AGE))
				: AeroBlocks.BAMBOO_SAPLING.getDefaultState();
	}

	// ---------------- shape / rendering ----------------

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		AxisAlignedBB box = state.getValue(LEAVES) == Leaves.LARGE ? LARGE : SMALL;
		return box.func_191194_a(state.func_191059_e(source, pos));
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return COLLISION.func_191194_a(state.func_191059_e(worldIn, pos));
	}

	public Block.EnumOffsetType getOffsetType() {
		return Block.EnumOffsetType.XZ;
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

	public EnumPushReaction getMobilityFlag(IBlockState state) {
		return EnumPushReaction.DESTROY;
	}

	/** A sword cuts bamboo instantly (like 1.20). */
	public float getPlayerRelativeBlockHardness(IBlockState state, EntityPlayer player, World worldIn,
			BlockPos pos) {
		return player.getHeldItemMainhand().getItem() instanceof ItemSword ? 1.0F
				: super.getPlayerRelativeBlockHardness(state, player, worldIn, pos);
	}

	// ---------------- staying up ----------------

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos) && isPlantableOn(worldIn.getBlockState(pos.down()));
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!isPlantableOn(worldIn.getBlockState(pos.down()))) {
			worldIn.scheduleUpdate(pos, this, 1);
			return;
		}

		IBlockState above = worldIn.getBlockState(pos.up());

		if (above.getBlock() == this
				&& ((Integer) above.getValue(AGE)).intValue() > ((Integer) state.getValue(AGE)).intValue()) {
			worldIn.setBlockState(pos, state.withProperty(AGE, Integer.valueOf(1)), 2);
		}
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (!isPlantableOn(worldIn.getBlockState(pos.down()))) {
			worldIn.destroyBlock(pos, true);
			return;
		}

		if (((Integer) state.getValue(STAGE)).intValue() == 0 && rand.nextInt(3) == 0 && worldIn.isAirBlock(pos.up())
				&& worldIn.getLightFromNeighbors(pos.up()) >= 9) {
			int height = this.heightBelow(worldIn, pos) + 1;

			if (height < MAX_HEIGHT) {
				this.growBamboo(state, worldIn, pos, rand, height);
			}
		}
	}

	// ---------------- growing (1.20's growBamboo) ----------------

	private int heightAbove(World world, BlockPos pos) {
		int i = 0;

		while (i < MAX_HEIGHT && world.getBlockState(pos.up(i + 1)).getBlock() == this) {
			++i;
		}

		return i;
	}

	private int heightBelow(World world, BlockPos pos) {
		int i = 0;

		while (i < MAX_HEIGHT && world.getBlockState(pos.down(i + 1)).getBlock() == this) {
			++i;
		}

		return i;
	}

	/** Adds one bamboo on top of {@code pos}; {@code height} is the stalk's height counting the new block. */
	protected void growBamboo(IBlockState state, World world, BlockPos pos, EaglercraftRandom rand, int height) {
		IBlockState below = world.getBlockState(pos.down());
		BlockPos below2Pos = pos.down(2);
		IBlockState below2 = world.getBlockState(below2Pos);
		Leaves leaves = Leaves.NONE;

		if (height >= 1) {
			if (below.getBlock() != this || below.getValue(LEAVES) == Leaves.NONE) {
				leaves = Leaves.SMALL;
			} else {
				leaves = Leaves.LARGE;

				if (below2.getBlock() == this) {
					world.setBlockState(pos.down(), below.withProperty(LEAVES, Leaves.SMALL), 3);
					world.setBlockState(below2Pos, below2.withProperty(LEAVES, Leaves.NONE), 3);
				}
			}
		}

		int age = ((Integer) state.getValue(AGE)).intValue() != 1 && below2.getBlock() != this ? 0 : 1;
		int stage = (height < 11 || rand.nextFloat() >= 0.25F) && height != 15 ? 0 : 1;
		world.setBlockState(pos.up(), this.getDefaultState().withProperty(AGE, Integer.valueOf(age))
				.withProperty(LEAVES, leaves).withProperty(STAGE, Integer.valueOf(stage)), 3);
	}

	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		int above = this.heightAbove(worldIn, pos);
		int below = this.heightBelow(worldIn, pos);
		IBlockState top = worldIn.getBlockState(pos.up(above));
		return above + below + 1 < MAX_HEIGHT && top.getBlock() == this
				&& ((Integer) top.getValue(STAGE)).intValue() != 1 && worldIn.isAirBlock(pos.up(above + 1));
	}

	public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		int above = this.heightAbove(worldIn, pos);
		int below = this.heightBelow(worldIn, pos);
		int height = above + below + 1;
		int times = 1 + rand.nextInt(2);

		for (int n = 0; n < times; ++n) {
			BlockPos topPos = pos.up(above);
			IBlockState top = worldIn.getBlockState(topPos);

			if (height >= MAX_HEIGHT || top.getBlock() != this || ((Integer) top.getValue(STAGE)).intValue() == 1
					|| !worldIn.isAirBlock(topPos.up())) {
				return;
			}

			this.growBamboo(top, worldIn, topPos, rand, height);
			++above;
			++height;
		}
	}

	// ---------------- drops / state ----------------

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(AeroBlocks.BAMBOO_STALK);
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(AeroBlocks.BAMBOO_STALK);
	}

	public IBlockState getStateFromMeta(int meta) {
		Leaves leaves = Leaves.values()[Math.min(2, (meta >> 1) & 3)];
		return this.getDefaultState().withProperty(AGE, Integer.valueOf(meta & 1)).withProperty(LEAVES, leaves)
				.withProperty(STAGE, Integer.valueOf((meta >> 3) & 1));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(AGE)).intValue() | ((Leaves) state.getValue(LEAVES)).ordinal() << 1
				| ((Integer) state.getValue(STAGE)).intValue() << 3;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { AGE, LEAVES, STAGE });
	}
}
