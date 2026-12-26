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
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a plant that grows in a line, one block at a
 * time (1.20's GrowingPlantHeadBlock and GrowingPlantBodyBlock): weeping vines
 * grow down, twisting vines up, cave vines down. The tip is the "head" block,
 * with an age that stops the growth; every block behind it is the "body".
 * 1.12 keeps 4 bits per block, so the head's age goes up to 15 (it grows a
 * step older only part of the time, so vines reach 1.20's lengths).
 */
public abstract class BlockGrowingPlant extends Block implements IGrowable {
	public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 15);
	public static final int MAX_AGE = 15;

	protected final boolean head;
	protected final EnumFacing growth;
	protected Block headBlock, bodyBlock;

	protected BlockGrowingPlant(boolean head, EnumFacing growth, MapColor color) {
		this(head, growth, color, Material.PLANTS);
	}

	protected BlockGrowingPlant(boolean head, EnumFacing growth, MapColor color, Material material) {
		super(material, color);
		this.head = head;
		this.growth = growth;
		this.setTickRandomly(head);
	}

	public void setPair(Block headBlock, Block bodyBlock) {
		this.headBlock = headBlock;
		this.bodyBlock = bodyBlock;
	}

	/** How likely a random tick grows the head (1.20: 0.1 for Nether vines, 0.11 for cave vines). */
	protected abstract double growChance();

	/** How likely a growth step makes the new head one older (see the class comment). */
	protected abstract double ageChance();

	/** The oldest the head gets (it stops growing then). */
	protected int maxAge() {
		return MAX_AGE;
	}

	/** The shape of a head and of a body. */
	protected abstract AxisAlignedBB shape(boolean head);

	public boolean isPart(Block b) {
		return b == this.headBlock || b == this.bodyBlock;
	}

	// ---------------------------------------------------------------- shape

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return this.shape(this.head);
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
		return NULL_AABB;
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

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	// ---------------------------------------------------------------- staying

	/** 1.20's canSurvive: what it hangs from (or stands on) is part of the same plant or a sturdy face. */
	public boolean canStay(World world, BlockPos pos) {
		BlockPos back = pos.offset(this.growth.getOpposite());
		IBlockState s = world.getBlockState(back);
		return this.isPart(s.getBlock()) || this.canAttachTo(s, world, back);
	}

	protected boolean canAttachTo(IBlockState s, World world, BlockPos pos) {
		return s.func_193401_d(world, pos, this.growth) == BlockFaceShape.SOLID;
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos) && this.canStay(worldIn, pos);
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!this.canStay(worldIn, pos)) {
			worldIn.destroyBlock(pos, true);
			return;
		}

		Block next = worldIn.getBlockState(pos.offset(this.growth)).getBlock();

		if (this.head && this.isPart(next)) {
			// something grew out of this tip: it is part of the body now
			worldIn.setBlockState(pos, this.toBody(state), 2);
		} else if (!this.head && !this.isPart(next)) {
			// the plant ends here now: this is its tip
			worldIn.setBlockState(pos, this.toHead(state, worldIn.rand), 2);
		}
	}

	protected IBlockState toBody(IBlockState headState) {
		return this.bodyBlock.getDefaultState();
	}

	protected IBlockState toHead(IBlockState bodyState, EaglercraftRandom rand) {
		return this.headBlock.getDefaultState().withProperty(AGE, Integer.valueOf(rand.nextInt(this.maxAge())));
	}

	/** The new tip one block further, older by one (part of the time). */
	protected IBlockState grownHead(IBlockState headState, EaglercraftRandom rand) {
		int age = ((Integer) headState.getValue(AGE)).intValue();

		if ((double) rand.nextFloat() < this.ageChance()) {
			age = Math.min(this.maxAge(), age + 1);
		}

		return this.headBlock.getDefaultState().withProperty(AGE, Integer.valueOf(age));
	}

	public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		return this.headBlock.getDefaultState().withProperty(AGE, Integer.valueOf(worldIn.rand.nextInt(this.maxAge())));
	}

	/** (1.12's name for it, which ItemBlock calls.) */
	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
			int meta, EntityLivingBase placer) {
		return this.getStateForPlacement(worldIn, pos, facing, hitX, hitY, hitZ, meta, placer);
	}

	// ---------------------------------------------------------------- growing

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (!this.head || worldIn.isRemote) {
			return;
		}

		BlockPos next = pos.offset(this.growth);

		if (((Integer) state.getValue(AGE)).intValue() < this.maxAge() && (double) rand.nextFloat() < this.growChance()
				&& this.canGrowInto(worldIn, next)) {
			worldIn.setBlockState(next, this.grownHead(state, rand), 3);
		}
	}

	/** Where the tip can grow to (kelp: water). */
	protected boolean canGrowInto(World world, BlockPos pos) {
		return world.isAirBlock(pos);
	}

	/** The tip of the plant this block belongs to. */
	@Nullable
	protected BlockPos findHead(World world, BlockPos pos) {
		BlockPos p = pos;

		for (int i = 0; i < 512; ++i) {
			Block b = world.getBlockState(p).getBlock();

			if (b == this.headBlock) {
				return p;
			}

			if (b != this.bodyBlock) {
				return null;
			}

			p = p.offset(this.growth);
		}

		return null;
	}

	public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
		BlockPos h = this.findHead(worldIn, pos);
		return h != null && this.canGrowInto(worldIn, h.offset(this.growth));
	}

	public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	/** 1.20's NetherVines.getBlocksToGrowWhenBonemealed. */
	protected int bonemealSteps(EaglercraftRandom rand) {
		int i = 1;

		while (rand.nextDouble() < 0.826D) {
			++i;
		}

		return i;
	}

	public void grow(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		BlockPos h = this.findHead(worldIn, pos);

		if (h == null) {
			return;
		}

		IBlockState tip = worldIn.getBlockState(h);
		int steps = this.bonemealSteps(rand);

		for (int i = 0; i < steps; ++i) {
			BlockPos next = h.offset(this.growth);

			if (!this.canGrowInto(worldIn, next)) {
				break;
			}

			tip = this.grownHead(tip, rand);
			worldIn.setBlockState(next, tip, 3);
			h = next;
		}
	}

	// ---------------------------------------------------------------- drops

	/** 1.20's vines loot: with shears or Silk Touch always, otherwise a third of the time (more with Fortune). */
	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this.headBlock);
	}

	public int quantityDroppedWithBonus(int fortune, EaglercraftRandom random) {
		float chance = new float[] { 0.33F, 0.55F, 0.77F, 1.0F }[Math.min(fortune, 3)];
		return random.nextFloat() < chance ? 1 : 0;
	}

	public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
			@Nullable TileEntity te, ItemStack stack) {
		if (!worldIn.isRemote && stack.getItem() == Items.SHEARS) {
			player.addStat(StatList.getBlockStats(this));
			spawnAsEntity(worldIn, pos, new ItemStack(this.headBlock));
		} else {
			super.harvestBlock(worldIn, player, pos, state, te, stack);
		}
	}

	protected ItemStack getSilkTouchDrop(IBlockState state) {
		return new ItemStack(this.headBlock);
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this.headBlock);
	}

	// ---------------------------------------------------------------- state

	public IBlockState getStateFromMeta(int meta) {
		return this.head ? this.getDefaultState().withProperty(AGE, Integer.valueOf(meta & 15)) : this.getDefaultState();
	}

	public int getMetaFromState(IBlockState state) {
		return this.head ? ((Integer) state.getValue(AGE)).intValue() : 0;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { AGE });
	}
}
