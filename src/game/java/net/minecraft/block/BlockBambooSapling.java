package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client: the Bamboo Shoot (what bamboo placed on the ground starts as,
 * like 1.20's BambooSaplingBlock). It grows into a bamboo stalk with light 9+
 * (1/3 chance per random tick) or with bone meal.
 */
public class BlockBambooSapling extends Block implements IGrowable {
	private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.25D, 0.0D, 0.25D, 0.75D, 0.75D, 0.75D);

	public BlockBambooSapling() {
		super(Material.WOOD, MapColor.WOOD);
		this.setTickRandomly(true);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHAPE.func_191194_a(state.func_191059_e(source, pos));
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return NULL_AABB;
	}

	public Block.EnumOffsetType getOffsetType() {
		return Block.EnumOffsetType.XZ;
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

	public EnumPushReaction getMobilityFlag(IBlockState state) {
		return EnumPushReaction.DESTROY;
	}

	public float getPlayerRelativeBlockHardness(IBlockState state, EntityPlayer player, World worldIn,
			BlockPos pos) {
		return player.getHeldItemMainhand().getItem() instanceof ItemSword ? 1.0F
				: super.getPlayerRelativeBlockHardness(state, player, worldIn, pos);
	}

	private static boolean groundOk(World world, BlockPos pos) {
		IBlockState below = world.getBlockState(pos.down());
		return BlockBamboo.isPlantableOn(below) && below.getBlock() != AeroBlocks.BAMBOO_STALK
				&& below.getBlock() != AeroBlocks.BAMBOO_SAPLING;
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos) && groundOk(worldIn, pos);
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!groundOk(worldIn, pos)) {
			worldIn.scheduleUpdate(pos, this, 1);
		} else if (worldIn.getBlockState(pos.up()).getBlock() == AeroBlocks.BAMBOO_STALK) {
			worldIn.setBlockState(pos, AeroBlocks.BAMBOO_STALK.getDefaultState(), 2); // bamboo on top: it's a stalk now
		}
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (!groundOk(worldIn, pos)) {
			worldIn.destroyBlock(pos, true);
		} else if (rand.nextInt(3) == 0 && worldIn.isAirBlock(pos.up())
				&& worldIn.getLightFromNeighbors(pos.up()) >= 9) {
			this.growBamboo(worldIn, pos);
		}
	}

	private void growBamboo(World world, BlockPos pos) {
		world.setBlockState(pos, AeroBlocks.BAMBOO_STALK.getDefaultState(), 2);
		world.setBlockState(pos.up(),
				AeroBlocks.BAMBOO_STALK.getDefaultState().withProperty(BlockBamboo.LEAVES, BlockBamboo.Leaves.SMALL), 3);
	}

	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		return worldIn.isAirBlock(pos.up());
	}

	public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		this.growBamboo(worldIn, pos);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(AeroBlocks.BAMBOO_STALK);
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(AeroBlocks.BAMBOO_STALK);
	}
}
