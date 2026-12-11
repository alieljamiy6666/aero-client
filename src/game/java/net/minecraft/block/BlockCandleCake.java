package net.minecraft.block;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a cake with a candle on it (1.20's
 * CandleCakeBlock). Made by using a candle on an uneaten cake. Lights and goes
 * out like a candle (clicking the candle with an empty hand); eating it takes
 * a slice and drops the candle. Breaking it drops only the candle.
 */
public class BlockCandleCake extends Block {
	public static final PropertyBool LIT = BlockCandle.LIT;

	private static final AxisAlignedBB CAKE = new AxisAlignedBB(0.0625D, 0.0D, 0.0625D, 0.9375D, 0.5D, 0.9375D);
	private static final AxisAlignedBB CANDLE = new AxisAlignedBB(0.4375D, 0.5D, 0.4375D, 0.5625D, 0.875D, 0.5625D);
	private static final AxisAlignedBB OUTLINE = new AxisAlignedBB(0.0625D, 0.0D, 0.0625D, 0.9375D, 0.875D,
			0.9375D);
	static final Vec3d[] WICK = { new Vec3d(0.5D, 1.0D, 0.5D) };

	public final BlockCandle candle;

	public BlockCandleCake(BlockCandle candle) {
		super(Material.CAKE);
		this.candle = candle;
		candle.cake = this;
		this.setDefaultState(this.blockState.getBaseState().withProperty(LIT, Boolean.valueOf(false)));
		this.setHardness(0.5F);
		this.setSoundType(SoundType.CLOTH);
	}

	// ---------------------------------------------------------------- shape

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return OUTLINE;
	}

	public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos, AxisAlignedBB entityBox,
			List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn, boolean p_185477_7_) {
		addCollisionBoxToList(pos, entityBox, collidingBoxes, CAKE);
		addCollisionBoxToList(pos, entityBox, collidingBoxes, CANDLE);
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
		return OUTLINE;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	public int getLightValue(IBlockState state) {
		return ((Boolean) state.getValue(LIT)).booleanValue() ? 3 : 0;
	}

	// ---------------------------------------------------------------- support (like a cake)

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos) && worldIn.getBlockState(pos.down()).getMaterial().isSolid();
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!worldIn.getBlockState(pos.down()).getMaterial().isSolid()) {
			this.dropBlockAsItem(worldIn, pos, state, 0);
			worldIn.setBlockToAir(pos);
		}
	}

	// ---------------------------------------------------------------- drops: the candle

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this.candle);
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 1;
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(Items.CAKE);
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState blockState, World worldIn, BlockPos pos) {
		return 14;
	}

	// ---------------------------------------------------------------- using it

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		ItemStack held = playerIn.getHeldItem(hand);
		boolean lit = ((Boolean) state.getValue(LIT)).booleanValue();

		if (held.getItem() == Items.FLINT_AND_STEEL || held.getItem() == Items.FIRE_CHARGE) {
			if (!lit && BlockCandle.lightWith(worldIn, pos, playerIn, held)) {
				if (!worldIn.isRemote) {
					worldIn.setBlockState(pos, state.withProperty(LIT, Boolean.valueOf(true)), 11);
				}

				return true;
			}

			return false;
		}

		// clicking the candle with an empty hand puts it out
		if (lit && hitY > 0.5F && held.func_190926_b()) {
			BlockCandle.extinguish(worldIn, pos, state, WICK);
			return true;
		}

		// 1.20's CakeBlock.eat on a fresh cake, and the candle drops
		if (!playerIn.canEat(false)) {
			return worldIn.isRemote && held.func_190926_b();
		}

		if (!worldIn.isRemote) {
			playerIn.addStat(StatList.CAKE_SLICES_EATEN);
			playerIn.getFoodStats().addStats(2, 0.1F);
			this.dropBlockAsItem(worldIn, pos, state, 0);
			worldIn.setBlockState(pos, Blocks.CAKE.getDefaultState().withProperty(BlockCake.BITES, Integer.valueOf(1)),
					3);
		}

		return true;
	}

	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		if (!((Boolean) state.getValue(LIT)).booleanValue() && entityIn instanceof EntityArrow && entityIn.isBurning()
				&& !worldIn.isRemote) {
			worldIn.setBlockState(pos, state.withProperty(LIT, Boolean.valueOf(true)), 11);
		}
	}

	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (((Boolean) stateIn.getValue(LIT)).booleanValue()) {
			BlockCandle.flameAt(worldIn, (double) pos.getX() + 0.5D, (double) pos.getY() + 1.0D,
					(double) pos.getZ() + 0.5D, rand);
		}
	}

	// ---------------------------------------------------------------- state

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(LIT, Boolean.valueOf((meta & 1) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Boolean) state.getValue(LIT)).booleanValue() ? 1 : 0;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { LIT });
	}
}
