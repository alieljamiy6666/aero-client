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
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a candle (plain or one of the 16 colors).
 * Up to four candles share a block (placing a candle on a candle of the same
 * color adds one). Flint and steel, a fire charge or a burning arrow lights
 * them; an empty hand puts them out. Lit candles give light 3 per candle and
 * have small flames with a little smoke. A candle goes on an uneaten cake as
 * a candle cake ({@link BlockCandleCake}). Meta: bits 0-1 = candles - 1, bit
 * 2 = lit.
 */
public class BlockCandle extends Block {
	public static final PropertyInteger CANDLES = PropertyInteger.create("candles", 1, 4);
	public static final PropertyBool LIT = PropertyBool.create("lit");

	private static final AxisAlignedBB[] SHAPES = { box(7, 7, 9, 9), box(5, 6, 11, 9), box(5, 6, 10, 11),
			box(5, 5, 11, 10) };

	/** 1.20's CandleBlock.PARTICLE_OFFSETS: where the wicks are. */
	static final Vec3d[][] WICKS = { { new Vec3d(0.5D, 0.5D, 0.5D) },
			{ new Vec3d(0.375D, 0.44D, 0.5D), new Vec3d(0.625D, 0.5D, 0.44D) },
			{ new Vec3d(0.5D, 0.313D, 0.625D), new Vec3d(0.375D, 0.44D, 0.5D), new Vec3d(0.56D, 0.5D, 0.44D) },
			{ new Vec3d(0.44D, 0.313D, 0.56D), new Vec3d(0.625D, 0.44D, 0.56D), new Vec3d(0.5D, 0.313D, 0.375D),
					new Vec3d(0.56D, 0.5D, 0.375D) } };

	private static AxisAlignedBB box(double x1, double z1, double x2, double z2) {
		return new AxisAlignedBB(x1 / 16.0D, 0.0D, z1 / 16.0D, x2 / 16.0D, 0.375D, z2 / 16.0D);
	}

	/** The dye color, or null for the plain candle. */
	@Nullable
	public final net.minecraft.item.EnumDyeColor color;

	/** The candle cake with this candle (set when the cakes are registered). */
	public BlockCandleCake cake;

	public BlockCandle(@Nullable net.minecraft.item.EnumDyeColor color) {
		super(Material.CIRCUITS, color == null ? MapColor.SAND : MapColor.func_193558_a(color));
		this.color = color;
		this.setDefaultState(this.blockState.getBaseState().withProperty(CANDLES, Integer.valueOf(1))
				.withProperty(LIT, Boolean.valueOf(false)));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setHardness(0.1F);
	}

	// ---------------------------------------------------------------- shape

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHAPES[((Integer) state.getValue(CANDLES)).intValue() - 1];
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
		return ((Boolean) state.getValue(LIT)).booleanValue() ? 3 * ((Integer) state.getValue(CANDLES)).intValue()
				: 0;
	}

	// ---------------------------------------------------------------- support

	/** 1.20's Block.canSupportCenter: something under the middle of the block (not air, a bottom slab...). */
	public static boolean supportsCenter(IBlockAccess world, BlockPos below) {
		BlockFaceShape shape = world.getBlockState(below).func_193401_d(world, below, EnumFacing.UP);
		return shape != BlockFaceShape.UNDEFINED && shape != BlockFaceShape.BOWL;
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos) && supportsCenter(worldIn, pos.down());
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!supportsCenter(worldIn, pos.down())) {
			this.dropBlockAsItem(worldIn, pos, state, 0);
			worldIn.setBlockToAir(pos);
		}
	}

	// ---------------------------------------------------------------- drops

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this);
	}

	/** One item per candle in the block, like 1.20's loot table (1.12 has no state-aware drop count). */
	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		if (!worldIn.isRemote) {
			int n = ((Integer) state.getValue(CANDLES)).intValue();

			for (int i = 0; i < n; ++i) {
				if (worldIn.rand.nextFloat() <= chance) {
					spawnAsEntity(worldIn, pos, new ItemStack(this));
				}
			}
		}
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this);
	}

	// ---------------------------------------------------------------- lighting

	public static boolean isLit(IBlockState state) {
		return state.getPropertyNames().contains(LIT) && ((Boolean) state.getValue(LIT)).booleanValue();
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		ItemStack held = playerIn.getHeldItem(hand);
		boolean lit = ((Boolean) state.getValue(LIT)).booleanValue();

		// 1.20: an empty hand puts the candles out
		if (lit && held.func_190926_b() && playerIn.capabilities.allowEdit) {
			extinguish(worldIn, pos, state, WICKS[((Integer) state.getValue(CANDLES)).intValue() - 1]);
			return true;
		}

		if (!lit && !AeroWaterlogging.isWaterlogged(state) && lightWith(worldIn, pos, playerIn, held)) {
			if (!worldIn.isRemote) {
				worldIn.setBlockState(pos, state.withProperty(LIT, Boolean.valueOf(true)), 11);
			}

			return true;
		}

		return false;
	}

	/**
	 * Flint and steel or a fire charge in the player's hand: plays its sound,
	 * uses it up and returns true (1.20's FlintAndSteelItem/FireChargeItem on a
	 * candle, candle cake or campfire).
	 */
	static boolean lightWith(World world, BlockPos pos, EntityPlayer player, ItemStack held) {
		if (held.getItem() == Items.FLINT_AND_STEEL) {
			world.playSound(player, pos, SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.BLOCKS, 1.0F,
					world.rand.nextFloat() * 0.4F + 0.8F);

			if (!world.isRemote) {
				held.damageItem(1, player);
			}

			return true;
		}

		if (held.getItem() == Items.FIRE_CHARGE) {
			world.playSound(player, pos, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.BLOCKS, 1.0F,
					(world.rand.nextFloat() - world.rand.nextFloat()) * 0.2F + 1.0F);

			if (!world.isRemote && !player.capabilities.isCreativeMode) {
				held.func_190918_g(1);
			}

			return true;
		}

		return false;
	}

	/** 1.20's AbstractCandleBlock.extinguish: smoke puffs from each wick and the extinguish sound. */
	/** 1.20's AbstractCandleBlock.extinguish, for a splash of water on candles or a candle cake. */
	public static boolean putOut(World world, BlockPos pos, IBlockState state) {
		if (!isLit(state)) {
			return false;
		}

		if (state.getBlock() instanceof BlockCandle) {
			extinguish(world, pos, state, WICKS[((Integer) state.getValue(CANDLES)).intValue() - 1]);
			return true;
		}

		if (state.getBlock() instanceof BlockCandleCake) {
			extinguish(world, pos, state, BlockCandleCake.WICK);
			return true;
		}

		return false;
	}

	static void extinguish(World world, BlockPos pos, IBlockState state, Vec3d[] wicks) {
		if (world.isRemote) {
			for (Vec3d w : wicks) {
				world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, (double) pos.getX() + w.xCoord,
						(double) pos.getY() + w.yCoord, (double) pos.getZ() + w.zCoord, 0.0D, 0.1D, 0.0D);
			}
		}

		world.playSound((EntityPlayer) null, pos, AeroSounds.CANDLE_EXTINGUISH, SoundCategory.BLOCKS, 1.0F, 1.0F);

		if (!world.isRemote) {
			world.setBlockState(pos, state.withProperty(LIT, Boolean.valueOf(false)), 11);
		}
	}

	/** A burning arrow lights unlit candles (1.20's onProjectileHit). */
	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		if (!((Boolean) state.getValue(LIT)).booleanValue() && entityIn instanceof EntityArrow && entityIn.isBurning()
				&& !worldIn.isRemote && !AeroWaterlogging.isWaterlogged(state)) {
			worldIn.setBlockState(pos, state.withProperty(LIT, Boolean.valueOf(true)), 11);
		}
	}

	public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos, AxisAlignedBB entityBox,
			List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn, boolean p_185477_7_) {
		addCollisionBoxToList(pos, entityBox, collidingBoxes, this.getBoundingBox(state, worldIn, pos));
	}

	// ---------------------------------------------------------------- looks

	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (((Boolean) stateIn.getValue(LIT)).booleanValue()) {
			for (Vec3d w : WICKS[((Integer) stateIn.getValue(CANDLES)).intValue() - 1]) {
				flameAt(worldIn, (double) pos.getX() + w.xCoord, (double) pos.getY() + w.yCoord,
						(double) pos.getZ() + w.zCoord, rand);
			}
		}
	}

	/** 1.20's AbstractCandleBlock.addParticlesAndSound. */
	static void flameAt(World world, double x, double y, double z, EaglercraftRandom rand) {
		float f = rand.nextFloat();

		if (f < 0.3F) {
			world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0.0D, 0.0D, 0.0D);

			if (f < 0.17F) {
				world.playSound(x + 0.5D, y + 0.5D, z + 0.5D, AeroSounds.CANDLE_AMBIENT, SoundCategory.BLOCKS,
						1.0F + rand.nextFloat(), rand.nextFloat() * 0.7F + 0.3F, false);
			}
		}

		world.spawnParticle(EnumParticleTypes.SMALL_FLAME, x, y, z, 0.0D, 0.0D, 0.0D);
	}

	// ---------------------------------------------------------------- state

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(CANDLES, Integer.valueOf((meta & 3) + 1))
				.withProperty(LIT, Boolean.valueOf((meta & 4) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(CANDLES)).intValue() - 1 | (((Boolean) state.getValue(LIT)).booleanValue() ? 4 : 0);
	}

	protected BlockStateContainer createBlockState() {
		return AeroWaterlogging.container(this, CANDLES, LIT);
	}
}
