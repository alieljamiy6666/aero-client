package net.minecraft.block;

import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a hanging sign under a block. Under a full
 * block face it hangs from two V-shaped chains and faces one of the 4
 * directions; under something thinner (fence, wall, bars), or when placed while
 * sneaking, it is ATTACHED: one straight chain and it can turn in 45 degree steps.
 * (1.20 allows 22.5 degree steps there; 1.12 block data has room for 45.)
 */
public class BlockHangingSign extends BlockHangingSignBase {
	public static final PropertyBool ATTACHED = PropertyBool.create("attached");
	public static final PropertyInteger ROTATION = PropertyInteger.create("rotation", 0, 15);

	private static final AxisAlignedBB ALONG_X = new AxisAlignedBB(0.0625D, 0.0D, 0.4375D, 0.9375D, 1.0D, 0.5625D);
	private static final AxisAlignedBB ALONG_Z = new AxisAlignedBB(0.4375D, 0.0D, 0.0625D, 0.5625D, 1.0D, 0.9375D);
	private static final AxisAlignedBB ROUND = new AxisAlignedBB(0.1875D, 0.0D, 0.1875D, 0.8125D, 1.0D, 0.8125D);

	public BlockHangingSign(String wood) {
		super(wood);
		this.setDefaultState(this.blockState.getBaseState().withProperty(ATTACHED, Boolean.FALSE)
				.withProperty(ROTATION, Integer.valueOf(0)));
		this.setCreativeTab(net.minecraft.creativetab.CreativeTabs.DECORATIONS);
	}

	/** The state for a player placing it at {@code pos} (null if nothing above can hold it). */
	public IBlockState placementState(World world, BlockPos pos, EntityPlayer player) {
		if (!supports(world, pos.up(), EnumFacing.DOWN)) {
			return null;
		}

		IBlockState above = world.getBlockState(pos.up());
		boolean full = above.func_193401_d(world, pos.up(), EnumFacing.DOWN) == BlockFaceShape.SOLID;
		boolean attached = !full || player.isSneaking();
		int rotation;

		if (attached) {
			rotation = (MathHelper.floor((double) ((player.rotationYaw + 180.0F) * 8.0F / 360.0F) + 0.5D) & 7) * 2;
		} else {
			rotation = player.getHorizontalFacing().getOpposite().getHorizontalIndex() * 4;
		}

		return this.getDefaultState().withProperty(ATTACHED, Boolean.valueOf(attached)).withProperty(ROTATION,
				Integer.valueOf(rotation));
	}

	public float rotationDegrees(IBlockState state) {
		return ((Integer) state.getValue(ROTATION)).intValue() * 22.5F;
	}

	public boolean canStay(World world, BlockPos pos, IBlockState state) {
		return supports(world, pos.up(), EnumFacing.DOWN);
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos) && supports(worldIn, pos.up(), EnumFacing.DOWN);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		if (((Boolean) state.getValue(ATTACHED)).booleanValue()) {
			return ROUND;
		}

		return ((Integer) state.getValue(ROTATION)).intValue() % 8 == 0 ? ALONG_X : ALONG_Z;
	}

	public IBlockState getStateFromMeta(int meta) {
		boolean attached = (meta & 8) != 0;
		int rotation = attached ? (meta & 7) * 2 : (meta & 3) * 4;
		return this.getDefaultState().withProperty(ATTACHED, Boolean.valueOf(attached)).withProperty(ROTATION,
				Integer.valueOf(rotation));
	}

	public int getMetaFromState(IBlockState state) {
		int rotation = ((Integer) state.getValue(ROTATION)).intValue();
		return ((Boolean) state.getValue(ATTACHED)).booleanValue() ? 8 | (rotation / 2 & 7) : (rotation / 4 & 3);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { ATTACHED, ROTATION });
	}
}
