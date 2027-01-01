package net.minecraft.block;

import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the calibrated sculk sensor (a sculk sensor
 * with amethyst on top). It hears vibrations within 16 blocks and is active
 * for 10 ticks. A redstone signal into its input side (the one marked with
 * amethyst, facing the player who placed it) tunes it: it then hears only
 * vibrations of that frequency. It gives no signal back into its input side.
 */
public class BlockCalibratedSculkSensor extends BlockSculkSensor {
	public static final PropertyDirection FACING = BlockHorizontal.FACING;
	public static final int RANGE = 16, ACTIVE = 10;

	public BlockCalibratedSculkSensor() {
		this.setDefaultState(this.blockState.getBaseState().withProperty(PHASE, Phase.INACTIVE).withProperty(FACING,
				EnumFacing.NORTH));
	}

	protected BlockStateContainer createBlockState() {
		return AeroWaterlogging.container(this, FACING, PHASE);
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(PHASE, Phase.values()[Math.min(2, meta & 3)]).withProperty(FACING,
				EnumFacing.getHorizontal((meta >> 2) & 3));
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(PHASE).ordinal() | state.getValue(FACING).getHorizontalIndex() << 2;
	}

	/** It faces where the player looks (1.20's getHorizontalDirection), so its input side faces the player. */
	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		return super.onBlockPlaced(worldIn, pos, facing, hitX, hitY, hitZ, meta, placer).withProperty(FACING,
				placer.getHorizontalFacing());
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation(state.getValue(FACING)));
	}

	public int activeTicks() {
		return ACTIVE;
	}

	public int listenRange() {
		return RANGE;
	}

	/** The signal into its input side (the side opposite its facing). */
	public static int inputSignal(World world, BlockPos pos, IBlockState state) {
		EnumFacing back = state.getValue(FACING).getOpposite();
		return world.getRedstonePower(pos.offset(back), back);
	}

	public boolean hearsFrequency(World world, BlockPos pos, IBlockState state, int frequency) {
		int tuned = inputSignal(world, pos, state);
		return tuned == 0 || tuned == frequency;
	}

	public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
		return side == state.getValue(FACING) ? 0 : super.getWeakPower(state, world, pos, side);
	}
}
