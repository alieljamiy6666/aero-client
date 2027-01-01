package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Pitcher Crop, planted from a Pitcher Pod on
 * farmland. Ages 0-4 like 1.20; from age 3 it is two blocks tall. A fully
 * grown crop (age 4) drops a Pitcher Plant when broken, younger ones drop the
 * pod back. Bone meal moves it one stage.
 */
public class BlockPitcherCrop extends BlockCrops {
	public static final PropertyInteger PITCHER_AGE = PropertyInteger.create("age", 0, 4);
	public static final PropertyEnum<BlockDoublePlant.EnumBlockHalf> HALF = BlockPitcherPlant.HALF;
	private static final int MAX = 4;

	private static final AxisAlignedBB[] LOWER = { box(5, 0, 5, 11, 3, 11), box(3, 0, 3, 13, 8, 13),
			box(3, 0, 3, 13, 14, 13), box(3, 0, 3, 13, 16, 13), box(3, 0, 3, 13, 16, 13) };
	private static final AxisAlignedBB[] UPPER = { box(3, 0, 3, 13, 11, 13), box(3, 0, 3, 13, 15, 13) };

	public BlockPitcherCrop() {
		this.setDefaultState(this.getDefaultState().withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER));
	}

	private static AxisAlignedBB box(int x1, int y1, int z1, int x2, int y2, int z2) {
		return new AxisAlignedBB(x1 / 16.0D, y1 / 16.0D, z1 / 16.0D, x2 / 16.0D, y2 / 16.0D, z2 / 16.0D);
	}

	public static boolean isDouble(int age) {
		return age >= 3;
	}

	private static boolean isUpper(IBlockState state) {
		return state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER;
	}

	protected PropertyInteger getAgeProperty() {
		return PITCHER_AGE;
	}

	/**
	 * Never reached (the crop stops at 4): keeps BlockCrops from dropping extra
	 * pods the way it adds extra wheat seeds.
	 */
	public int getMaxAge() {
		return MAX + 1;
	}

	public IBlockState withAge(int age) {
		return this.getDefaultState().withProperty(PITCHER_AGE, Integer.valueOf(Math.max(0, Math.min(MAX, age))));
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		int age = this.getAge(state);
		return isUpper(state) ? UPPER[age >= MAX ? 1 : 0] : LOWER[age];
	}

	// ---------------- growing ----------------

	private static boolean hasLight(World world, BlockPos pos) {
		return world.getLight(pos) >= 8 || world.canSeeSky(pos);
	}

	private boolean canGrowTo(World world, BlockPos lowerPos, IBlockState lower, int age) {
		if (this.getAge(lower) >= MAX || !hasLight(world, lowerPos)) {
			return false;
		}

		if (isDouble(age)) {
			IBlockState above = world.getBlockState(lowerPos.up());
			return above.getBlock() == this || above.getMaterial() == net.minecraft.block.material.Material.AIR;
		}

		return true;
	}

	private void growBy(World world, BlockPos lowerPos, IBlockState lower, int amount) {
		int age = Math.min(this.getAge(lower) + amount, MAX);

		if (this.canGrowTo(world, lowerPos, lower, age)) {
			IBlockState grown = lower.withProperty(PITCHER_AGE, Integer.valueOf(age));
			world.setBlockState(lowerPos, grown, 2);

			if (isDouble(age)) {
				world.setBlockState(lowerPos.up(), grown.withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER), 3);
			}
		}
	}

	/** The lower half's position, or null if this isn't a complete crop. */
	private BlockPos lowerOf(World world, BlockPos pos, IBlockState state) {
		if (!isUpper(state)) {
			return pos;
		}

		IBlockState below = world.getBlockState(pos.down());
		return below.getBlock() == this && !isUpper(below) ? pos.down() : null;
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		this.checkAndDropBlock(worldIn, pos, state);

		if (worldIn.getBlockState(pos) != state || isUpper(state)) {
			return;
		}

		float f = getGrowthChance(this, worldIn, pos);

		if (rand.nextInt((int) (25.0F / f) + 1) == 0) {
			this.growBy(worldIn, pos, state, 1);
		}
	}

	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		BlockPos lower = this.lowerOf(worldIn, pos, state);

		if (lower == null) {
			return false;
		}

		IBlockState lowerState = worldIn.getBlockState(lower);
		return this.canGrowTo(worldIn, lower, lowerState, this.getAge(lowerState) + 1);
	}

	public void grow(World worldIn, BlockPos pos, IBlockState state) {
		BlockPos lower = this.lowerOf(worldIn, pos, state);

		if (lower != null) {
			this.growBy(worldIn, lower, worldIn.getBlockState(lower), 1);
		}
	}

	// ---------------- staying / breaking (both halves go together) ----------------

	public boolean canBlockStay(World worldIn, BlockPos pos, IBlockState state) {
		if (state.getBlock() != this) {
			return super.canBlockStay(worldIn, pos, state);
		}

		if (isUpper(state)) {
			IBlockState below = worldIn.getBlockState(pos.down());
			return below.getBlock() == this && !isUpper(below) && isDouble(this.getAge(below));
		}

		if (!super.canBlockStay(worldIn, pos, state)) {
			return false;
		}

		if (isDouble(this.getAge(state))) {
			IBlockState above = worldIn.getBlockState(pos.up());
			return above.getBlock() == this && isUpper(above);
		}

		return true;
	}

	protected void checkAndDropBlock(World worldIn, BlockPos pos, IBlockState state) {
		if (!this.canBlockStay(worldIn, pos, state)) {
			boolean upper = isUpper(state);
			BlockPos top = upper ? pos : pos.up();
			BlockPos bottom = upper ? pos.down() : pos;
			IBlockState bottomState = worldIn.getBlockState(bottom);

			if (worldIn.getBlockState(top).getBlock() == this) {
				worldIn.setBlockState(top, Blocks.AIR.getDefaultState(), 2);
			}

			if (bottomState.getBlock() == this) {
				worldIn.setBlockState(bottom, Blocks.AIR.getDefaultState(), 3);
				this.dropBlockAsItem(worldIn, bottom, bottomState, 0);
			}
		}
	}

	public void onBlockHarvested(World worldIn, BlockPos pos, IBlockState state, EntityPlayer player) {
		if (isUpper(state)) {
			if (worldIn.getBlockState(pos.down()).getBlock() == this) {
				if (player.capabilities.isCreativeMode) {
					worldIn.setBlockToAir(pos.down());
				} else {
					worldIn.destroyBlock(pos.down(), true);
				}
			}
		} else if (worldIn.getBlockState(pos.up()).getBlock() == this) {
			worldIn.setBlockState(pos.up(), Blocks.AIR.getDefaultState(), 2);
		}

		super.onBlockHarvested(worldIn, pos, state, player);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		if (isUpper(state)) {
			return Items.AIR;
		}

		return this.getAge(state) >= MAX ? Item.getItemFromBlock(AeroBlocks.PITCHER_PLANT) : Items.PITCHER_POD;
	}

	protected Item getSeed() {
		return Items.PITCHER_POD;
	}

	protected Item getCrop() {
		return Item.getItemFromBlock(AeroBlocks.PITCHER_PLANT);
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(Items.PITCHER_POD);
	}

	// ---------------- state ----------------

	public IBlockState getStateFromMeta(int meta) {
		return this.withAge(meta & 7).withProperty(HALF,
				(meta & 8) != 0 ? BlockDoublePlant.EnumBlockHalf.UPPER : BlockDoublePlant.EnumBlockHalf.LOWER);
	}

	public int getMetaFromState(IBlockState state) {
		return this.getAge(state) | (isUpper(state) ? 8 : 0);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { PITCHER_AGE, HALF });
	}
}
