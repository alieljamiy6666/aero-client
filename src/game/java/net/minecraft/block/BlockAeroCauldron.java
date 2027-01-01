package net.minecraft.block;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the lava cauldron and the powder snow cauldron
 * (1.12's cauldron is the empty and water one). A bucket fills and empties
 * them; dripstone over lava fills an empty cauldron with lava, and snowfall
 * fills one with powder snow.
 */
public abstract class BlockAeroCauldron extends Block {
	protected BlockAeroCauldron(MapColor color) {
		super(Material.IRON, color);
		this.setHardness(2.0F);
		this.setSoundType(SoundType.STONE);
	}

	public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos, AxisAlignedBB entityBox,
			List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn, boolean p_185477_7_) {
		addCollisionBoxToList(pos, entityBox, collidingBoxes, BlockCauldron.AABB_LEGS);
		addCollisionBoxToList(pos, entityBox, collidingBoxes, BlockCauldron.AABB_WALL_WEST);
		addCollisionBoxToList(pos, entityBox, collidingBoxes, BlockCauldron.AABB_WALL_NORTH);
		addCollisionBoxToList(pos, entityBox, collidingBoxes, BlockCauldron.AABB_WALL_EAST);
		addCollisionBoxToList(pos, entityBox, collidingBoxes, BlockCauldron.AABB_WALL_SOUTH);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return FULL_BLOCK_AABB;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
		return true;
	}

	public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
		return face == EnumFacing.UP ? BlockFaceShape.BOWL
				: face == EnumFacing.DOWN ? BlockFaceShape.UNDEFINED : BlockFaceShape.SOLID;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Items.CAULDRON;
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(Items.CAULDRON);
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	/** How high its contents reach (for entities inside). */
	protected abstract double contentHeight(IBlockState state);

	/** 1.20's isEntityInsideContent. */
	protected boolean isInside(IBlockState state, BlockPos pos, Entity e) {
		return e.posY < pos.getY() + contentHeight(state)
				&& e.getEntityBoundingBox().maxY > pos.getY() + 0.25D;
	}

	/** The bucket this cauldron's contents go into, and its fill sound. */
	protected abstract Item filledBucket();

	protected abstract SoundEvent fillSound();

	/** Whether an empty bucket can take its contents now. */
	protected abstract boolean isFull(IBlockState state);

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		ItemStack held = playerIn.getHeldItem(hand);

		if (held.getItem() == Items.BUCKET) {
			if (this.isFull(state) && !worldIn.isRemote) {
				AeroCauldrons.giveBucket(playerIn, hand, held, new ItemStack(this.filledBucket()));
				playerIn.addStat(StatList.CAULDRON_USED);
				worldIn.setBlockState(pos, Blocks.CAULDRON.getDefaultState(), 3);
				worldIn.playSound((EntityPlayer) null, pos, this.fillSound(), SoundCategory.BLOCKS, 1.0F, 1.0F);
			}

			return true;
		}

		// another bucket replaces the contents (1.20)
		return AeroCauldrons.useFilledBucket(worldIn, pos, playerIn, hand, held, this);
	}

	/** Lava: hurts and sets fire to what's in it; light 15. */
	public static class Lava extends BlockAeroCauldron {
		public Lava() {
			super(MapColor.STONE);
			this.setLightLevel(1.0F);
		}

		protected double contentHeight(IBlockState state) {
			return 0.9375D;
		}

		protected Item filledBucket() {
			return Items.LAVA_BUCKET;
		}

		protected SoundEvent fillSound() {
			return SoundEvents.ITEM_BUCKET_FILL_LAVA;
		}

		protected boolean isFull(IBlockState state) {
			return true;
		}

		public int getComparatorInputOverride(IBlockState state, World worldIn, BlockPos pos) {
			return 3;
		}

		public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
			if (this.isInside(state, pos, entityIn) && !entityIn.isImmuneToFire()) {
				entityIn.attackEntityFrom(DamageSource.lava, 4.0F);
				entityIn.setFire(15);
			}
		}
	}

	/** Powder snow, levels 1-3: puts out what burns in it (using some up). */
	public static class PowderSnow extends BlockAeroCauldron {
		public static final PropertyInteger LEVEL = PropertyInteger.create("level", 1, 3);

		public PowderSnow() {
			super(MapColor.STONE);
			this.setDefaultState(this.blockState.getBaseState().withProperty(LEVEL, Integer.valueOf(1)));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { LEVEL });
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState().withProperty(LEVEL, Integer.valueOf(Math.max(1, Math.min(3, meta))));
		}

		public int getMetaFromState(IBlockState state) {
			return state.getValue(LEVEL).intValue();
		}

		protected double contentHeight(IBlockState state) {
			return (6.0D + 3.0D * state.getValue(LEVEL).intValue()) / 16.0D;
		}

		protected Item filledBucket() {
			return AeroItems.POWDER_SNOW_BUCKET;
		}

		protected SoundEvent fillSound() {
			return AeroSounds.BUCKET_FILL_POWDER_SNOW;
		}

		protected boolean isFull(IBlockState state) {
			return state.getValue(LEVEL).intValue() == 3;
		}

		public int getComparatorInputOverride(IBlockState state, World worldIn, BlockPos pos) {
			return state.getValue(LEVEL).intValue();
		}

		public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
			if (!worldIn.isRemote && entityIn.isBurning() && this.isInside(state, pos, entityIn)) {
				entityIn.extinguish();

				if (entityIn instanceof EntityPlayer || worldIn.getGameRules().getBoolean("mobGriefing")) {
					lower(worldIn, pos, state);
				}
			}
		}

		public static void lower(World world, BlockPos pos, IBlockState state) {
			int l = state.getValue(LEVEL).intValue() - 1;
			world.setBlockState(pos, l <= 0 ? Blocks.CAULDRON.getDefaultState() : state.withProperty(LEVEL, l), 3);
		}

		/** Snowfall (1.20: 1 in 10 of the times 1.12 would fill it with rain). */
		public void fillWithRain(World worldIn, BlockPos pos) {
			IBlockState s = worldIn.getBlockState(pos);
			int l = s.getValue(LEVEL).intValue();

			if (l < 3 && worldIn.rand.nextFloat() < 0.1F && AeroCauldrons.snowing(worldIn, pos)) {
				worldIn.setBlockState(pos, s.withProperty(LEVEL, l + 1), 3);
			}
		}
	}
}
