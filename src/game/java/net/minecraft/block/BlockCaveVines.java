package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): cave vines. They hang from the ceilings of lush
 * caves and some carry glow berries, which make them shine (light 14). Use a
 * vine with berries to pick them; bone meal grows berries on it. A new step of
 * vine has berries 11% of the time. See {@link BlockGrowingPlant}.
 */
public class BlockCaveVines extends BlockGrowingPlant {
	public static final PropertyBool BERRIES = PropertyBool.create("berries");
	private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0625D, 0.0D, 0.0625D, 0.9375D, 1.0D, 0.9375D);

	public BlockCaveVines(boolean head) {
		super(head, EnumFacing.DOWN, MapColor.GREEN);
		this.setHardness(0.0F);
		this.setDefaultState(this.blockState.getBaseState().withProperty(AGE, Integer.valueOf(0))
				.withProperty(BERRIES, Boolean.valueOf(false)));
	}

	public static boolean hasBerries(IBlockState state) {
		return state.getBlock() instanceof BlockCaveVines && ((Boolean) state.getValue(BERRIES)).booleanValue();
	}

	protected double growChance() {
		return 0.11D;
	}

	protected int maxAge() {
		return 7;
	}

	protected double ageChance() {
		return 0.28D;
	}

	protected AxisAlignedBB shape(boolean head) {
		return SHAPE;
	}

	public int getLightValue(IBlockState state) {
		return hasBerries(state) ? 14 : 0;
	}

	protected IBlockState toBody(IBlockState headState) {
		return this.bodyBlock.getDefaultState().withProperty(BERRIES, headState.getValue(BERRIES));
	}

	protected IBlockState toHead(IBlockState bodyState, EaglercraftRandom rand) {
		return super.toHead(bodyState, rand).withProperty(BERRIES, bodyState.getValue(BERRIES));
	}

	protected IBlockState grownHead(IBlockState headState, EaglercraftRandom rand) {
		return super.grownHead(headState, rand).withProperty(BERRIES, Boolean.valueOf(rand.nextFloat() < 0.11F));
	}

	public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, net.minecraft.entity.EntityLivingBase placer) {
		return super.getStateForPlacement(worldIn, pos, facing, hitX, hitY, hitZ, meta, placer);
	}

	/** 1.20's CaveVines.use: pick the berries. */
	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (!hasBerries(state)) {
			return false;
		}

		if (!worldIn.isRemote) {
			spawnAsEntity(worldIn, pos, new ItemStack(AeroItems.GLOW_BERRIES));
			float pitch = 0.8F + worldIn.rand.nextFloat() * 0.4F;
			worldIn.playSound((EntityPlayer) null, pos, AeroSounds.CAVE_VINES_PICK_BERRIES, SoundCategory.BLOCKS, 1.0F,
					pitch);
			worldIn.setBlockState(pos, state.withProperty(BERRIES, Boolean.valueOf(false)), 2);
		}

		return true;
	}

	/** Bone meal: berries on this very block. */
	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		return !hasBerries(state);
	}

	public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		worldIn.setBlockState(pos, state.withProperty(BERRIES, Boolean.valueOf(true)), 2);
	}

	/** Only the berries drop. */
	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return hasBerries(state) ? AeroItems.GLOW_BERRIES : net.minecraft.init.Items.AIR;
	}

	public int quantityDroppedWithBonus(int fortune, EaglercraftRandom random) {
		return 1;
	}

	public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
			net.minecraft.tileentity.TileEntity te, ItemStack stack) {
		player.addStat(net.minecraft.stats.StatList.getBlockStats(this));
		player.addExhaustion(0.005F);
		this.dropBlockAsItem(worldIn, pos, state, 0);
	}

	protected ItemStack getSilkTouchDrop(IBlockState state) {
		return new ItemStack(AeroItems.GLOW_BERRIES);
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(AeroItems.GLOW_BERRIES);
	}

	public IBlockState getStateFromMeta(int meta) {
		IBlockState s = this.getDefaultState().withProperty(BERRIES, Boolean.valueOf((meta & 8) != 0));
		return this.head ? s.withProperty(AGE, Integer.valueOf(meta & 7)) : s;
	}

	public int getMetaFromState(IBlockState state) {
		int m = hasBerries(state) ? 8 : 0;
		return this.head ? m | (((Integer) state.getValue(AGE)).intValue() & 7) : m;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { AGE, BERRIES });
	}
}
