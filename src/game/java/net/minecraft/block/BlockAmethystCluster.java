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
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): an amethyst bud (small, medium, large) or an
 * Amethyst Cluster, growing out of a block face in any of the 6 directions.
 * They glow a little, break when the block behind them goes or a piston pushes
 * them, and drop like 1.20: a cluster gives 4 shards with a pickaxe (more with
 * Fortune) and 2 otherwise; buds drop only with Silk Touch.
 */
public class BlockAmethystCluster extends BlockDirectional {
	/** What a budding amethyst grows this into next (null for the cluster). */
	@Nullable
	Block next;
	private final boolean cluster;
	private final AxisAlignedBB[] boxes = new AxisAlignedBB[6];

	/** Pushed by pistons = destroyed; any tool can break it (a pickaxe is fastest). */
	public static final Material MATERIAL = new Material(MapColor.PURPLE) {
		{
			this.setNoPushMobility();
		}
	};

	public BlockAmethystCluster(int height, int offset, boolean cluster) {
		super(MATERIAL);
		this.cluster = cluster;
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.UP));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		double h = height / 16.0D;
		double o = offset / 16.0D;
		double p = 1.0D - o;
		this.boxes[EnumFacing.NORTH.getIndex()] = new AxisAlignedBB(o, o, 1.0D - h, p, p, 1.0D);
		this.boxes[EnumFacing.SOUTH.getIndex()] = new AxisAlignedBB(o, o, 0.0D, p, p, h);
		this.boxes[EnumFacing.EAST.getIndex()] = new AxisAlignedBB(0.0D, o, o, h, p, p);
		this.boxes[EnumFacing.WEST.getIndex()] = new AxisAlignedBB(1.0D - h, o, o, 1.0D, p, p);
		this.boxes[EnumFacing.UP.getIndex()] = new AxisAlignedBB(o, 0.0D, o, p, h, p);
		this.boxes[EnumFacing.DOWN.getIndex()] = new AxisAlignedBB(o, 1.0D - h, o, p, 1.0D, p);
	}

	public BlockAmethystCluster setNext(Block nextIn) {
		this.next = nextIn;
		return this;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return this.boxes[((EnumFacing) state.getValue(FACING)).getIndex()];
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

	/** It needs a full face on the block it grows out of. */
	private static boolean canAttach(World world, BlockPos pos, EnumFacing facing) {
		BlockPos behind = pos.offset(facing.getOpposite());
		return world.getBlockState(behind).func_193401_d(world, behind, facing) == BlockFaceShape.SOLID;
	}

	public boolean canPlaceBlockOnSide(World worldIn, BlockPos pos, EnumFacing side) {
		return super.canPlaceBlockAt(worldIn, pos) && canAttach(worldIn, pos, side);
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		for (EnumFacing facing : EnumFacing.values()) {
			if (canAttach(worldIn, pos, facing)) {
				return true;
			}
		}

		return false;
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(FACING, facing);
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!canAttach(worldIn, pos, (EnumFacing) state.getValue(FACING))) {
			this.dropBlockAsItem(worldIn, pos, state, 0);
			worldIn.setBlockToAir(pos);
		}
	}

	// ---------------- drops ----------------

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return this.cluster ? AeroItems.AMETHYST_SHARD : Items.AIR;
	}

	/** Broken by anything but a pickaxe (explosions, pistons, the block behind going): 2 shards. */
	public int quantityDropped(EaglercraftRandom random) {
		return this.cluster ? 2 : 0;
	}

	protected boolean canSilkHarvest() {
		return true;
	}

	public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
			@Nullable TileEntity te, ItemStack stack) {
		if (this.cluster && !(EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, stack) > 0)
				&& stack.getItem() instanceof ItemPickaxe) {
			// 1.20: 4 shards, with the ore Fortune bonus
			player.addStat(StatList.getBlockStats(this));
			player.addExhaustion(0.005F);
			int fortune = EnchantmentHelper.getEnchantmentLevel(Enchantments.FORTUNE, stack);
			int bonus = Math.max(0, worldIn.rand.nextInt(fortune + 2) - 1);

			if (!worldIn.isRemote) {
				spawnAsEntity(worldIn, pos, new ItemStack(AeroItems.AMETHYST_SHARD, 4 * (bonus + 1)));
			}

			return;
		}

		super.harvestBlock(worldIn, player, pos, state, te, stack);
	}

	// ---------------- state ----------------

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getFront(meta & 7));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(FACING)).getIndex();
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
