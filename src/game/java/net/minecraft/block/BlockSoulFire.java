package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): soul fire. Any fire that starts on soul sand or
 * soul soil becomes soul fire (see {@link BlockFire#onBlockAdded}). It is blue,
 * gives light 10, burns for 2 instead of 1, never spreads and never goes out on
 * its own, and goes away when what it stands on isn't a soul block any more.
 */
public class BlockSoulFire extends Block {
	public BlockSoulFire() {
		super(Material.FIRE, MapColor.LIGHT_BLUE);
		this.setLightLevel(10.0F / 15.0F);
	}

	/** 1.20's BlockTags.SOUL_FIRE_BASE_BLOCKS. */
	public static boolean isSoulBase(Block block) {
		return block == Blocks.SOUL_SAND || block == AeroBlocks.SOUL_SOIL;
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
		return NULL_AABB;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 1.0D / 16.0D, 1.0D);
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isCollidable() {
		return false;
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 0;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return net.minecraft.init.Items.AIR;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return isSoulBase(worldIn.getBlockState(pos.down()).getBlock());
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!this.canPlaceBlockAt(worldIn, pos)) {
			worldIn.setBlockToAir(pos);
		}
	}

	public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
		if (!this.canPlaceBlockAt(worldIn, pos)) {
			worldIn.setBlockToAir(pos);
		}
	}

	/** 1.20's fire damage: 2 for soul fire (1.12's own fire check adds the 8 seconds of burning). */
	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		if (!entityIn.isImmuneToFire()) {
			entityIn.setFire(8);
			entityIn.attackEntityFrom(DamageSource.inFire, 2.0F);
		}
	}

	/** 1.20's BaseFireBlock.animateTick, for fire standing on a block. */
	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (rand.nextInt(24) == 0) {
			worldIn.playSound((double) ((float) pos.getX() + 0.5F), (double) ((float) pos.getY() + 0.5F),
					(double) ((float) pos.getZ() + 0.5F), SoundEvents.BLOCK_FIRE_AMBIENT, SoundCategory.BLOCKS,
					1.0F + rand.nextFloat(), rand.nextFloat() * 0.7F + 0.3F, false);
		}

		for (int i = 0; i < 3; ++i) {
			worldIn.spawnParticle(EnumParticleTypes.SMOKE_LARGE, (double) pos.getX() + rand.nextDouble(),
					(double) pos.getY() + rand.nextDouble() * 0.5D + 0.5D, (double) pos.getZ() + rand.nextDouble(),
					0.0D, 0.0D, 0.0D);
		}
	}
}
