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
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): scaffolding (1.20's ScaffoldingBlock). It
 * reaches out at most 6 blocks sideways from a supported column ("distance"
 * 0-7; at 7 it falls or breaks), shows a bottom plate where it hangs, breaks
 * instantly, and a whole tower comes down when its base is broken. You can
 * stand on top; inside it you climb up by jumping and go down by sneaking.
 * Using scaffolding on scaffolding builds the column up (or sideways when
 * clicking the top), see {@link net.minecraft.item.ItemScaffolding}.
 */
public class BlockScaffolding extends Block {
	public static final PropertyInteger DISTANCE = PropertyInteger.create("distance", 0, 7);
	public static final PropertyBool BOTTOM = PropertyBool.create("bottom");
	public static final int MAX_DISTANCE = 7;

	private static final AxisAlignedBB TOP = new AxisAlignedBB(0.0D, 0.875D, 0.0D, 1.0D, 1.0D, 1.0D);
	private static final AxisAlignedBB[] LEGS = { new AxisAlignedBB(0.0D, 0.0D, 0.0D, 0.125D, 1.0D, 0.125D),
			new AxisAlignedBB(0.875D, 0.0D, 0.0D, 1.0D, 1.0D, 0.125D),
			new AxisAlignedBB(0.0D, 0.0D, 0.875D, 0.125D, 1.0D, 1.0D),
			new AxisAlignedBB(0.875D, 0.0D, 0.875D, 1.0D, 1.0D, 1.0D) };
	private static final AxisAlignedBB BOTTOM_PLATE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.125D, 1.0D);

	public BlockScaffolding() {
		super(Material.WOOD, MapColor.SAND);
		this.setDefaultState(this.blockState.getBaseState().withProperty(DISTANCE, Integer.valueOf(MAX_DISTANCE))
				.withProperty(BOTTOM, Boolean.valueOf(false)));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setHardness(0.0F);
	}

	// ---------------------------------------------------------------- shape

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public boolean shouldSideBeRendered(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos,
			EnumFacing side) {
		return true;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return face == EnumFacing.UP ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
	}

	public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
		return true;
	}

	/**
	 * 1.20's ScaffoldingBlock.getCollisionShape: something standing on top
	 * (and not sneaking) stands on it; something standing on a hanging bottom
	 * plate stands on that; everything else passes through.
	 */
	public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos, AxisAlignedBB entityBox,
			List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn, boolean p_185477_7_) {
		if (entityIn == null) {
			return;
		}

		double feet = entityIn.getEntityBoundingBox().minY;
		boolean descending = entityIn.isSneaking() && entityIn instanceof EntityLivingBase;

		if (feet > (double) pos.getY() + 1.0D - 1.0E-5D && !descending) {
			addCollisionBoxToList(pos, entityBox, collidingBoxes, TOP);

			for (AxisAlignedBB leg : LEGS) {
				addCollisionBoxToList(pos, entityBox, collidingBoxes, leg);
			}
		} else if (((Integer) state.getValue(DISTANCE)).intValue() != 0
				&& ((Boolean) state.getValue(BOTTOM)).booleanValue() && feet > (double) pos.getY() - 1.0E-5D) {
			addCollisionBoxToList(pos, entityBox, collidingBoxes, BOTTOM_PLATE);
		}
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
		return NULL_AABB;
	}

	public static boolean isScaffolding(IBlockState state) {
		return state.getBlock() instanceof BlockScaffolding;
	}

	// ---------------------------------------------------------------- support

	/** 1.20's ScaffoldingBlock.getDistance. */
	public static int getDistance(IBlockAccess world, BlockPos pos) {
		BlockPos below = pos.down();
		IBlockState under = world.getBlockState(below);
		int i = MAX_DISTANCE;

		if (isScaffolding(under)) {
			i = ((Integer) under.getValue(DISTANCE)).intValue();
		} else if (under.func_193401_d(world, below, EnumFacing.UP) == BlockFaceShape.SOLID) {
			return 0;
		}

		for (EnumFacing f : EnumFacing.Plane.HORIZONTAL) {
			IBlockState side = world.getBlockState(pos.offset(f));

			if (isScaffolding(side)) {
				i = Math.min(i, ((Integer) side.getValue(DISTANCE)).intValue() + 1);

				if (i == 1) {
					break;
				}
			}
		}

		return i;
	}

	private boolean isBottom(IBlockAccess world, BlockPos pos, int distance) {
		return distance > 0 && !isScaffolding(world.getBlockState(pos.down()));
	}

	private IBlockState stateFor(World world, BlockPos pos) {
		int d = getDistance(world, pos);
		return this.getDefaultState().withProperty(DISTANCE, Integer.valueOf(d)).withProperty(BOTTOM,
				Boolean.valueOf(this.isBottom(world, pos, d)));
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos) && getDistance(worldIn, pos) < MAX_DISTANCE;
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		return this.stateFor(worldIn, pos);
	}

	public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
		if (!worldIn.isRemote) {
			worldIn.scheduleUpdate(pos, this, 1);
		}
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!worldIn.isRemote) {
			worldIn.scheduleUpdate(pos, this, 1);
		}
	}

	/** 1.20's ScaffoldingBlock.tick: too far from support → it falls (or breaks, dropping itself). */
	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		IBlockState now = this.stateFor(worldIn, pos).withProperty(AeroWaterlogging.WATERLOGGED,
				state.getValue(AeroWaterlogging.WATERLOGGED));
		int d = ((Integer) now.getValue(DISTANCE)).intValue();

		if (d == MAX_DISTANCE) {
			if (((Integer) state.getValue(DISTANCE)).intValue() == MAX_DISTANCE) {
				if (BlockFalling.canFallThrough(worldIn.getBlockState(pos.down()))) {
					EntityFallingBlock falling = new EntityFallingBlock(worldIn, (double) pos.getX() + 0.5D,
							(double) pos.getY(), (double) pos.getZ() + 0.5D, AeroWaterlogging.dry(now));
					worldIn.spawnEntityInWorld(falling);
				}
			} else {
				worldIn.destroyBlock(pos, true);
			}
		} else if (state != now) {
			worldIn.setBlockState(pos, now, 3);
		}
	}

	// ---------------------------------------------------------------- drops

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this);
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this);
	}

	// ---------------------------------------------------------------- state

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(DISTANCE, Integer.valueOf(meta & 7)).withProperty(BOTTOM,
				Boolean.valueOf((meta & 8) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(DISTANCE)).intValue() | (((Boolean) state.getValue(BOTTOM)).booleanValue() ? 8 : 0);
	}

	protected BlockStateContainer createBlockState() {
		return AeroWaterlogging.container(this, DISTANCE, BOTTOM);
	}
}
