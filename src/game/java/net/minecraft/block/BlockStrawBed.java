package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (26.3 backport): Straw Bed.
 *
 * A flat two-block bed made from hay. It lets you skip the night, but:
 * - it never sets your spawn point,
 * - it is used up (breaks, no drop) when you wake up,
 * - in the Nether or the End it just says you can't sleep here (no explosion).
 *
 * It reuses vanilla's bed PART/OCCUPIED properties so EntityPlayer's sleeping
 * code can treat it like a bed.
 */
public class BlockStrawBed extends BlockHorizontal {
	protected static final AxisAlignedBB STRAW_BED_AABB = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.1875D, 1.0D);

	public BlockStrawBed() {
		super(Material.CLOTH, MapColor.YELLOW);
		this.setDefaultState(this.blockState.getBaseState().withProperty(BlockBed.PART, BlockBed.EnumPartType.FOOT)
				.withProperty(BlockBed.OCCUPIED, Boolean.valueOf(false)).withProperty(FACING, EnumFacing.NORTH));
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (worldIn.isRemote) {
			return true;
		}

		if (state.getValue(BlockBed.PART) != BlockBed.EnumPartType.HEAD) {
			pos = pos.offset((EnumFacing) state.getValue(FACING));
			state = worldIn.getBlockState(pos);

			if (state.getBlock() != this) {
				return true;
			}
		}

		if (!worldIn.provider.isSurfaceWorld()) {
			// No explosion, unlike a normal bed.
			playerIn.addChatComponentMessage(new TextComponentTranslation("tile.strawBed.noSleepHere"), true);
			return true;
		}

		if (((Boolean) state.getValue(BlockBed.OCCUPIED)).booleanValue()) {
			for (EntityPlayer other : worldIn.playerEntities) {
				if (other.isPlayerSleeping() && pos.equals(other.bedLocation)) {
					playerIn.addChatComponentMessage(new TextComponentTranslation("tile.bed.occupied"), true);
					return true;
				}
			}

			state = state.withProperty(BlockBed.OCCUPIED, Boolean.valueOf(false));
			worldIn.setBlockState(pos, state, 4);
		}

		EntityPlayer.SleepResult result = playerIn.trySleep(pos);

		if (result == EntityPlayer.SleepResult.OK) {
			worldIn.setBlockState(pos, state.withProperty(BlockBed.OCCUPIED, Boolean.valueOf(true)), 4);
		} else if (result == EntityPlayer.SleepResult.NOT_POSSIBLE_NOW) {
			playerIn.addChatComponentMessage(new TextComponentTranslation("tile.bed.noSleep"), true);
		} else if (result == EntityPlayer.SleepResult.NOT_SAFE) {
			playerIn.addChatComponentMessage(new TextComponentTranslation("tile.bed.notSafe"), true);
		} else if (result == EntityPlayer.SleepResult.TOO_FAR_AWAY) {
			playerIn.addChatComponentMessage(new TextComponentTranslation("tile.bed.tooFarAway"), true);
		} else if (result == EntityPlayer.SleepResult.NOT_POSSIBLE_HERE) {
			playerIn.addChatComponentMessage(new TextComponentTranslation("tile.strawBed.noSleepHere"), true);
		}

		return true;
	}

	/**
	 * Called by EntityPlayer when a player wakes up in a straw bed: the bed is
	 * used up. Removes both halves without dropping anything.
	 */
	public static void consume(World worldIn, BlockPos headPos) {
		IBlockState state = worldIn.getBlockState(headPos);

		if (state.getBlock() != Blocks.STRAW_BED) {
			return;
		}

		EnumFacing facing = (EnumFacing) state.getValue(FACING);
		BlockPos other = state.getValue(BlockBed.PART) == BlockBed.EnumPartType.HEAD ? headPos.offset(facing.getOpposite())
				: headPos.offset(facing);

		worldIn.setBlockState(headPos, Blocks.AIR.getDefaultState(), 3);

		if (worldIn.getBlockState(other).getBlock() == Blocks.STRAW_BED) {
			worldIn.setBlockState(other, Blocks.AIR.getDefaultState(), 3);
		}

		worldIn.playEvent(2001, headPos, Block.getStateId(state));
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return STRAW_BED_AABB;
	}

	public void onFallenUpon(World worldIn, BlockPos pos, Entity entityIn, float fallDistance) {
		super.onFallenUpon(worldIn, pos, entityIn, fallDistance * 0.5F);
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		EnumFacing enumfacing = (EnumFacing) state.getValue(FACING);

		if (state.getValue(BlockBed.PART) == BlockBed.EnumPartType.FOOT) {
			if (worldIn.getBlockState(pos.offset(enumfacing)).getBlock() != this) {
				worldIn.setBlockToAir(pos);
			}
		} else if (worldIn.getBlockState(pos.offset(enumfacing.getOpposite())).getBlock() != this) {
			if (!worldIn.isRemote) {
				this.dropBlockAsItem(worldIn, pos, state, 0);
			}

			worldIn.setBlockToAir(pos);
		}
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return state.getValue(BlockBed.PART) == BlockBed.EnumPartType.FOOT ? Items.AIR : Items.STRAW_BED;
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(Items.STRAW_BED);
	}

	public void onBlockHarvested(World worldIn, BlockPos pos, IBlockState state, EntityPlayer player) {
		if (player.capabilities.isCreativeMode && state.getValue(BlockBed.PART) == BlockBed.EnumPartType.FOOT) {
			BlockPos blockpos = pos.offset((EnumFacing) state.getValue(FACING));

			if (worldIn.getBlockState(blockpos).getBlock() == this) {
				worldIn.setBlockToAir(blockpos);
			}
		}
	}

	public EnumPushReaction getMobilityFlag(IBlockState state) {
		return EnumPushReaction.DESTROY;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	public IBlockState getStateFromMeta(int meta) {
		EnumFacing enumfacing = EnumFacing.getHorizontal(meta);
		return (meta & 8) > 0
				? this.getDefaultState().withProperty(BlockBed.PART, BlockBed.EnumPartType.HEAD)
						.withProperty(FACING, enumfacing).withProperty(BlockBed.OCCUPIED, Boolean.valueOf((meta & 4) > 0))
				: this.getDefaultState().withProperty(BlockBed.PART, BlockBed.EnumPartType.FOOT).withProperty(FACING,
						enumfacing);
	}

	public IBlockState getActualState(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		if (state.getValue(BlockBed.PART) == BlockBed.EnumPartType.FOOT) {
			IBlockState head = worldIn.getBlockState(pos.offset((EnumFacing) state.getValue(FACING)));

			if (head.getBlock() == this) {
				state = state.withProperty(BlockBed.OCCUPIED, head.getValue(BlockBed.OCCUPIED));
			}
		}

		return state;
	}

	public int getMetaFromState(IBlockState state) {
		int i = ((EnumFacing) state.getValue(FACING)).getHorizontalIndex();

		if (state.getValue(BlockBed.PART) == BlockBed.EnumPartType.HEAD) {
			i |= 8;

			if (((Boolean) state.getValue(BlockBed.OCCUPIED)).booleanValue()) {
				i |= 4;
			}
		}

		return i;
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate((EnumFacing) state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(FACING)));
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACING, BlockBed.PART, BlockBed.OCCUPIED });
	}

	@Nullable
	public static BlockPos getExit(World worldIn, BlockPos pos) {
		return BlockBed.getSafeExitLocation(worldIn, pos, 0);
	}
}
