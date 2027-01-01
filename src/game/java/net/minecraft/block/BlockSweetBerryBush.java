package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the sweet berry bush (ages 0-3). It grows in
 * the light, takes bone meal, gives berries when picked (2-3 when ripe, 1-2
 * when nearly ripe) and goes back to age 1, and slows and pricks whatever
 * walks through it (not foxes or bees).
 */
public class BlockSweetBerryBush extends BlockBush implements IGrowable {
	public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 3);
	public static final DamageSource DAMAGE = new DamageSource("sweetBerryBush") {
	};
	private static final AxisAlignedBB SAPLING_SHAPE = new AxisAlignedBB(0.1875D, 0.0D, 0.1875D, 0.8125D, 0.5D,
			0.8125D);
	private static final AxisAlignedBB MID_SHAPE = new AxisAlignedBB(0.0625D, 0.0D, 0.0625D, 0.9375D, 1.0D,
			0.9375D);

	public BlockSweetBerryBush() {
		this.setDefaultState(this.blockState.getBaseState().withProperty(AGE, Integer.valueOf(0)));
		this.setTickRandomly(true);
		this.setCreativeTab((CreativeTabs) null);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { AGE });
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(AGE, Integer.valueOf(meta & 3));
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(AGE).intValue();
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		int age = state.getValue(AGE).intValue();
		return age == 0 ? SAPLING_SHAPE : age < 3 ? MID_SHAPE : FULL_BLOCK_AABB;
	}

	/** 1.20: on dirt-like blocks and farmland. */
	protected boolean canSustainBush(IBlockState state) {
		Block b = state.getBlock();
		return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.FARMLAND || b == Blocks.MYCELIUM
				|| b == AeroBlocks.ROOTED_DIRT || b == AeroBlocks.MOSS_BLOCK
				|| b == AeroMangroveBlocks.MUD || b == AeroMangroveBlocks.MUDDY_MANGROVE_ROOTS;
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(AeroItems.SWEET_BERRIES);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return AeroItems.SWEET_BERRIES;
	}

	/** 1.20's loot: 2-3 berries when ripe, 1-2 at age 2, none before (Fortune adds up to its level). */
	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		int age = state.getValue(AGE).intValue();

		if (worldIn.isRemote || age < 2 || worldIn.rand.nextFloat() > chance) {
			return;
		}

		int n = (age == 3 ? 2 : 1) + worldIn.rand.nextInt(2) + (fortune > 0 ? worldIn.rand.nextInt(fortune + 1) : 0);
		spawnAsEntity(worldIn, pos, new ItemStack(AeroItems.SWEET_BERRIES, n));
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		super.updateTick(worldIn, pos, state, rand);
		int age = state.getValue(AGE).intValue();

		if (worldIn.getBlockState(pos) == state && age < 3 && rand.nextInt(5) == 0
				&& worldIn.getLightFromNeighbors(pos.up()) >= 9) {
			worldIn.setBlockState(pos, state.withProperty(AGE, Integer.valueOf(age + 1)), 2);
		}
	}

	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		if (!(entityIn instanceof EntityLivingBase) || isImmune(entityIn)) {
			return;
		}

		entityIn.aeroMakeStuck(0.8D, 0.75D);

		if (!worldIn.isRemote && state.getValue(AGE).intValue() > 0
				&& (entityIn.lastTickPosX != entityIn.posX || entityIn.lastTickPosZ != entityIn.posZ)) {
			double dx = Math.abs(entityIn.posX - entityIn.lastTickPosX);
			double dz = Math.abs(entityIn.posZ - entityIn.lastTickPosZ);

			if (dx >= 0.003D || dz >= 0.003D) {
				entityIn.attackEntityFrom(DAMAGE, 1.0F);
			}
		}
	}

	/** Foxes and bees go through it freely. */
	private static boolean isImmune(Entity e) {
		String n = net.minecraft.entity.EntityList.func_191301_a(e) == null ? ""
				: net.minecraft.entity.EntityList.func_191301_a(e).getResourcePath();
		return "fox".equals(n) || "bee".equals(n);
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		int age = state.getValue(AGE).intValue();
		boolean ripe = age == 3;

		if (!ripe && playerIn.getHeldItem(hand).getItem() == Items.DYE
				&& playerIn.getHeldItem(hand).getMetadata() == 15) {
			return false; // (bone meal goes on growing it)
		}

		if (age > 1) {
			int n = 1 + worldIn.rand.nextInt(2);

			if (!worldIn.isRemote) {
				spawnAsEntity(worldIn, pos, new ItemStack(AeroItems.SWEET_BERRIES, n + (ripe ? 1 : 0)));
				worldIn.setBlockState(pos, state.withProperty(AGE, Integer.valueOf(1)), 2);
			}

			worldIn.playSound((EntityPlayer) null, pos, AeroSounds.SWEET_BERRY_BUSH_PICK, SoundCategory.BLOCKS, 1.0F,
					0.8F + worldIn.rand.nextFloat() * 0.4F);
			return true;
		}

		return false;
	}

	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		return state.getValue(AGE).intValue() < 3;
	}

	public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		int age = Math.min(3, state.getValue(AGE).intValue() + 1);
		worldIn.setBlockState(pos, state.withProperty(AGE, Integer.valueOf(age)), 2);
	}

	public Block.EnumOffsetType getOffsetType() {
		return Block.EnumOffsetType.NONE;
	}
}
