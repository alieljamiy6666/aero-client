package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntityTurtle;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): turtle eggs, 1 to 4 in a block. On sand they
 * crack (hatch 0 to 2) at random, and almost surely each night just before
 * dawn; when they hatch, each egg becomes a baby turtle whose home is here.
 *
 * Walking on them (not sneaking) breaks one now and then, and landing on them
 * breaks one 1 time in 3; turtles and bats never do, other mobs only when
 * mobGriefing is on, and zombies don't by falling (they stomp them on
 * purpose instead). Breaking the block takes one egg at a time, and only Silk
 * Touch keeps it (one egg each time).
 */
public class BlockTurtleEgg extends Block {
	public static final PropertyInteger EGGS = PropertyInteger.create("eggs", 1, 4);
	public static final PropertyInteger HATCH = PropertyInteger.create("hatch", 0, 2);
	private static final AxisAlignedBB ONE_EGG = new AxisAlignedBB(0.1875D, 0.0D, 0.1875D, 0.75D, 0.4375D, 0.75D);
	private static final AxisAlignedBB MORE_EGGS = new AxisAlignedBB(0.0625D, 0.0D, 0.0625D, 0.9375D, 0.4375D, 0.9375D);

	public BlockTurtleEgg() {
		super(Material.DRAGON_EGG, MapColor.SAND);
		this.setHardness(0.5F);
		this.setSoundType(SoundType.METAL);
		this.setTickRandomly(true);
		this.setCreativeTab(CreativeTabs.MISC);
		this.setDefaultState(this.blockState.getBaseState().withProperty(EGGS, Integer.valueOf(1)).withProperty(HATCH,
				Integer.valueOf(0)));
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { EGGS, HATCH });
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(EGGS, Integer.valueOf((meta & 3) + 1)).withProperty(HATCH,
				Integer.valueOf(Math.min(2, meta >> 2 & 3)));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(EGGS)).intValue() - 1 | ((Integer) state.getValue(HATCH)).intValue() << 2;
	}

	public static int eggs(IBlockState state) {
		return ((Integer) state.getValue(EGGS)).intValue();
	}

	// ------------------------------------------------------------------ shape

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return eggs(state) > 1 ? MORE_EGGS : ONE_EGG;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	// ------------------------------------------------------------------ trampling

	public void onEntityWalk(World worldIn, BlockPos pos, Entity entityIn) {
		// (1.12 doesn't call this for a sneaking player, like 1.20's isSteppingCarefully)
		this.destroyEgg(worldIn, pos, entityIn, 100);
		super.onEntityWalk(worldIn, pos, entityIn);
	}

	public void onFallenUpon(World worldIn, BlockPos pos, Entity entityIn, float fallDistance) {
		if (!(entityIn instanceof EntityZombie)) {
			this.destroyEgg(worldIn, pos, entityIn, 3);
		}

		super.onFallenUpon(worldIn, pos, entityIn, fallDistance);
	}

	private void destroyEgg(World world, BlockPos pos, Entity entity, int chance) {
		if (canDestroyEgg(world, entity) && !world.isRemote && world.rand.nextInt(chance) == 0) {
			IBlockState state = world.getBlockState(pos);

			if (state.getBlock() == this) {
				this.decreaseEggs(world, pos, state);
			}
		}
	}

	/** One egg fewer (the block goes when it was the last one). */
	public void decreaseEggs(World world, BlockPos pos, IBlockState state) {
		world.playSound((EntityPlayer) null, pos, AeroSounds.TURTLE_EGG_BREAK, SoundCategory.BLOCKS, 0.7F,
				0.9F + world.rand.nextFloat() * 0.2F);
		int n = eggs(state);

		if (n <= 1) {
			world.destroyBlock(pos, false);
		} else {
			world.setBlockState(pos, state.withProperty(EGGS, Integer.valueOf(n - 1)), 2);
			world.playEvent(2001, pos, Block.getStateId(state));
		}
	}

	private static boolean canDestroyEgg(World world, Entity entity) {
		if (entity instanceof EntityTurtle || entity instanceof EntityBat || !(entity instanceof EntityLivingBase)) {
			return false;
		}

		return entity instanceof EntityPlayer || world.getGameRules().getBoolean("mobGriefing");
	}

	// ------------------------------------------------------------------ hatching

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (this.shouldUpdateHatchLevel(worldIn) && onSand(worldIn, pos)) {
			int hatch = ((Integer) state.getValue(HATCH)).intValue();

			if (hatch < 2) {
				worldIn.playSound((EntityPlayer) null, pos, AeroSounds.TURTLE_EGG_CRACK, SoundCategory.BLOCKS, 0.7F,
						0.9F + rand.nextFloat() * 0.2F);
				worldIn.setBlockState(pos, state.withProperty(HATCH, Integer.valueOf(hatch + 1)), 2);
			} else {
				this.hatch(worldIn, pos, state);
			}
		}
	}

	/** The eggs hatch into baby turtles at home here. */
	public void hatch(World world, BlockPos pos, IBlockState state) {
		world.playSound((EntityPlayer) null, pos, AeroSounds.TURTLE_EGG_HATCH, SoundCategory.BLOCKS, 0.7F,
				0.9F + world.rand.nextFloat() * 0.2F);
		world.setBlockToAir(pos);

		for (int j = 0; j < eggs(state); ++j) {
			world.playEvent(2001, pos, Block.getStateId(state));
			EntityTurtle turtle = new EntityTurtle(world);
			turtle.setGrowingAge(-24000);
			turtle.setHomePos(pos);
			turtle.setLocationAndAngles((double) pos.getX() + 0.3D + (double) j * 0.2D, (double) pos.getY(),
					(double) pos.getZ() + 0.3D, 0.0F, 0.0F);
			world.spawnEntityInWorld(turtle);
		}
	}

	/** 1.20: just before dawn (time of day 0.65 to 0.69), or else 1 time in 500. */
	private boolean shouldUpdateHatchLevel(World world) {
		float f = world.getCelestialAngle(1.0F);
		return (double) f < 0.69D && (double) f > 0.65D || world.rand.nextInt(500) == 0;
	}

	/** 1.20's #sand: sand, red sand and suspicious sand. */
	public static boolean isSand(IBlockAccess world, BlockPos pos) {
		Block b = world.getBlockState(pos).getBlock();
		return b == Blocks.SAND || b == AeroBlocks.SUSPICIOUS_SAND;
	}

	public static boolean onSand(IBlockAccess world, BlockPos pos) {
		return isSand(world, pos.down());
	}

	public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
		// (bone meal particles when laid on sand)
		if (onSand(worldIn, pos) && !worldIn.isRemote) {
			worldIn.playEvent(2005, pos, 0);
		}
	}

	// ------------------------------------------------------------------ breaking

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Items.AIR;
	}

	protected boolean canSilkHarvest() {
		return true;
	}

	protected ItemStack getSilkTouchDrop(IBlockState state) {
		return new ItemStack(this);
	}

	/** One egg at a time (the rest stay). */
	public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te,
			ItemStack stack) {
		super.harvestBlock(worldIn, player, pos, state, te, stack);

		if (eggs(state) > 1 && worldIn.isAirBlock(pos)) {
			worldIn.setBlockState(pos, state.withProperty(EGGS, Integer.valueOf(eggs(state) - 1)), 2);
			worldIn.playSound((EntityPlayer) null, pos, AeroSounds.TURTLE_EGG_BREAK, SoundCategory.BLOCKS, 0.7F,
					0.9F + worldIn.rand.nextFloat() * 0.2F);
		} else {
			worldIn.playSound((EntityPlayer) null, pos, AeroSounds.TURTLE_EGG_BREAK, SoundCategory.BLOCKS, 0.7F,
					0.9F + worldIn.rand.nextFloat() * 0.2F);
		}
	}
}
