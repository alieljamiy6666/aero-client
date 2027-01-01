package net.minecraft.block;

import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Torchflower crop. Planted from Torchflower
 * Seeds on farmland; two growth stages (age 0-1), and the next step turns it
 * into a full Torchflower. Bone meal moves it one stage.
 */
public class BlockTorchflowerCrop extends BlockCrops {
	public static final PropertyInteger TORCHFLOWER_AGE = PropertyInteger.create("age", 0, 1);
	private static final AxisAlignedBB[] SHAPES = {
			new AxisAlignedBB(0.3125D, 0.0D, 0.3125D, 0.6875D, 0.375D, 0.6875D),
			new AxisAlignedBB(0.3125D, 0.0D, 0.3125D, 0.6875D, 0.625D, 0.6875D) };

	protected PropertyInteger getAgeProperty() {
		return TORCHFLOWER_AGE;
	}

	/** Age 2 is "fully grown", which is the Torchflower block itself. */
	public int getMaxAge() {
		return 2;
	}

	public IBlockState withAge(int age) {
		if (age >= 2) {
			return AeroBlocks.TORCHFLOWER.getDefaultState();
		}

		return this.getDefaultState().withProperty(TORCHFLOWER_AGE, Integer.valueOf(Math.max(0, age)));
	}

	protected int getBonemealAgeIncrease(World worldIn) {
		return 1;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHAPES[((Integer) state.getValue(TORCHFLOWER_AGE)).intValue()];
	}

	protected Item getSeed() {
		return Items.TORCHFLOWER_SEEDS;
	}

	protected Item getCrop() {
		return Items.TORCHFLOWER_SEEDS;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(TORCHFLOWER_AGE, Integer.valueOf(Math.min(meta & 1, 1)));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(TORCHFLOWER_AGE)).intValue();
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { TORCHFLOWER_AGE });
	}
}
