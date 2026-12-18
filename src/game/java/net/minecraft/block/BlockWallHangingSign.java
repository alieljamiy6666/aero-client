package net.minecraft.block;

import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a hanging sign on the side of a block: a plank
 * sticks out of the wall and the sign hangs under it, its text facing along
 * the wall (FACING). It holds on to the block on either end of the plank.
 */
public class BlockWallHangingSign extends BlockHangingSignBase {
	public static final PropertyDirection FACING = BlockHorizontal.FACING;

	private static final AxisAlignedBB ALONG_X = new AxisAlignedBB(0.0D, 0.0D, 0.375D, 1.0D, 1.0D, 0.625D);
	private static final AxisAlignedBB ALONG_Z = new AxisAlignedBB(0.375D, 0.0D, 0.0D, 0.625D, 1.0D, 1.0D);

	public BlockWallHangingSign(String wood) {
		super(wood);
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
	}

	/** The state for a player who clicked the {@code side} face of a block (null if it can't hang there). */
	public IBlockState placementState(World world, BlockPos pos, EnumFacing side, EntityPlayer player) {
		EnumFacing a = side.rotateY(), b = side.rotateYCCW();
		Vec3d look = player.getLookVec();
		double da = look.xCoord * a.getFrontOffsetX() + look.zCoord * a.getFrontOffsetZ();
		double db = look.xCoord * b.getFrontOffsetX() + look.zCoord * b.getFrontOffsetZ();
		// the text faces the player: the direction pointing most against where they look
		IBlockState state = this.getDefaultState().withProperty(FACING, da < db ? a : b);
		return this.canStay(world, pos, state) ? state : null;
	}

	public float rotationDegrees(IBlockState state) {
		return ((EnumFacing) state.getValue(FACING)).getHorizontalAngle();
	}

	public boolean canStay(World world, BlockPos pos, IBlockState state) {
		EnumFacing facing = (EnumFacing) state.getValue(FACING);
		EnumFacing cw = facing.rotateY(), ccw = facing.rotateYCCW();
		return supports(world, pos.offset(cw), ccw) || supports(world, pos.offset(ccw), cw);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return ((EnumFacing) state.getValue(FACING)).getAxis() == EnumFacing.Axis.Z ? ALONG_X : ALONG_Z;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex();
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate((EnumFacing) state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(FACING)));
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACING });
	}
}
