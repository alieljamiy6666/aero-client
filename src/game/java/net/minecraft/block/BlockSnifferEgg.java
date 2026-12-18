package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntitySniffer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the sniffer egg (1.20's SnifferEggBlock). It
 * cracks twice and then hatches a baby sniffer, a third of 20 minutes per
 * step, or of 10 minutes when it sits on a moss block.
 */
public class BlockSnifferEgg extends Block {
	public static final PropertyInteger HATCH = PropertyInteger.create("hatch", 0, 2);
	public static final int HATCH_TIME = 24000;

	private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0625D, 0.0D, 0.125D, 0.9375D, 1.0D, 0.875D);

	public BlockSnifferEgg() {
		super(Material.CLAY, MapColor.RED);
		this.setDefaultState(this.blockState.getBaseState().withProperty(HATCH, Integer.valueOf(0)));
		this.setCreativeTab(CreativeTabs.MISC);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHAPE;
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

	/** Test harness only: each step takes a second. */
	public static boolean testFastHatch;

	/** 1.20's BlockTags.SNIFFER_EGG_HATCH_BOOST: the moss block halves the hatching time. */
	public static boolean hatchBoost(World worldIn, BlockPos pos) {
		return worldIn.getBlockState(pos.down()).getBlock() == AeroBlocks.MOSS_BLOCK;
	}

	/** The time of one step in ticks (without the random 0-299 extra). */
	public static int stepBase(World worldIn, BlockPos pos) {
		return (hatchBoost(worldIn, pos) ? HATCH_TIME / 2 : HATCH_TIME) / 3;
	}

	private static int stepTime(World worldIn, BlockPos pos) {
		return testFastHatch ? 20 : stepBase(worldIn, pos) + worldIn.rand.nextInt(300);
	}

	public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
		if (!worldIn.isRemote) {
			worldIn.scheduleUpdate(pos, this, stepTime(worldIn, pos));

			// 1.20's level event 3009: egg crack sparkles when it's placed on moss
			if (hatchBoost(worldIn, pos) && worldIn instanceof net.minecraft.world.WorldServer) {
				((net.minecraft.world.WorldServer) worldIn).spawnParticle(net.minecraft.util.EnumParticleTypes.VILLAGER_HAPPY,
						(double) pos.getX() + 0.5D, (double) pos.getY() + 0.5D, (double) pos.getZ() + 0.5D,
						3 + worldIn.rand.nextInt(4), 0.5D, 0.5D, 0.5D, 0.0D, new int[0]);
			}
		}
	}

	/** 1.20's SnifferEggBlock.tick: crack, crack, hatch. */
	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		this.advance(worldIn, pos, state);
	}

	/** One hatching step (also used by the test harness). */
	public void advance(World worldIn, BlockPos pos, IBlockState state) {
		int hatch = ((Integer) state.getValue(HATCH)).intValue();

		if (hatch < 2) {
			worldIn.playSound((EntityPlayer) null, pos, AeroSounds.SNIFFER_EGG_CRACK, SoundCategory.BLOCKS, 0.7F,
					0.9F + worldIn.rand.nextFloat() * 0.2F);
			worldIn.setBlockState(pos, state.withProperty(HATCH, Integer.valueOf(hatch + 1)), 2);
			worldIn.scheduleUpdate(pos, this, stepTime(worldIn, pos));
		} else {
			worldIn.playSound((EntityPlayer) null, pos, AeroSounds.SNIFFER_EGG_HATCH, SoundCategory.BLOCKS, 0.7F,
					0.9F + worldIn.rand.nextFloat() * 0.2F);
			worldIn.destroyBlock(pos, false);
			EntitySniffer baby = new EntitySniffer(worldIn);
			baby.setGrowingAge(-24000);
			baby.setLocationAndAngles((double) pos.getX() + 0.5D, (double) pos.getY(), (double) pos.getZ() + 0.5D,
					worldIn.rand.nextFloat() * 360.0F, 0.0F);
			worldIn.spawnEntityInWorld(baby);
		}
	}

	public void onBlockPlacedBy(World worldIn, BlockPos pos, IBlockState state, EntityLivingBase placer,
			ItemStack stack) {
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(HATCH, Integer.valueOf(Math.min(meta & 3, 2)));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(HATCH)).intValue();
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { HATCH });
	}
}
