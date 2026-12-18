package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityCampfire;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Campfire and the Soul Campfire.
 * <ul>
 * <li>Placed lit; light 15 (soul: 10). Stepping on a lit one hurts (1, soul
 * 2).</li>
 * <li>Cooks up to 4 raw foods in 30 seconds ({@link TileEntityCampfire}).</li>
 * <li>A shovel or a water bucket puts it out; flint and steel, a fire charge
 * or a burning arrow lights it.</li>
 * <li>Smoke rises from it - much higher with a hay bale under it (a signal
 * fire) - and it calms the bees in a hive up to 5 blocks above.</li>
 * <li>Drops 2 charcoal (soul: soul sand, 1.20's soul soil), itself with silk
 * touch.</li>
 * </ul>
 */
public class BlockCampfire extends BlockContainer {
	public static final PropertyDirection FACING = BlockHorizontal.FACING;
	public static final PropertyBool LIT = PropertyBool.create("lit");
	public static final PropertyBool SIGNAL_FIRE = PropertyBool.create("signal_fire");
	private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.4375D, 1.0D);
	private final boolean soul;

	public BlockCampfire(boolean soul) {
		super(Material.WOOD, MapColor.OBSIDIAN);
		this.soul = soul;
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
				.withProperty(LIT, Boolean.valueOf(true)).withProperty(SIGNAL_FIRE, Boolean.valueOf(false)));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public boolean isSoul() {
		return this.soul;
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityCampfire();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHAPE;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
	}

	public int getLightValue(IBlockState state) {
		return ((Boolean) state.getValue(LIT)).booleanValue() ? (this.soul ? 10 : 15) : 0;
	}

	// ---------------------------------------------------------------- state

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
				.withProperty(LIT, Boolean.valueOf((meta & 4) == 0))
				.withProperty(SIGNAL_FIRE, Boolean.valueOf((meta & 8) != 0));
	}

	/** Bit 4 set means "out", so meta 0 (and /setblock without a number) is a lit campfire like 1.20. */
	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex()
				| (((Boolean) state.getValue(LIT)).booleanValue() ? 0 : 4)
				| (((Boolean) state.getValue(SIGNAL_FIRE)).booleanValue() ? 8 : 0);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACING, LIT, SIGNAL_FIRE });
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate((EnumFacing) state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation((EnumFacing) state.getValue(FACING)));
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
			int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing())
				.withProperty(SIGNAL_FIRE, Boolean.valueOf(isSignalFireBase(worldIn.getBlockState(pos.down()))));
	}

	private static boolean isSignalFireBase(IBlockState below) {
		return below.getBlock() == Blocks.HAY_BLOCK;
	}

	/** A hay bale placed or removed below turns the signal smoke on or off. */
	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		boolean signal = isSignalFireBase(worldIn.getBlockState(pos.down()));

		if (signal != ((Boolean) state.getValue(SIGNAL_FIRE)).booleanValue()) {
			worldIn.setBlockState(pos, state.withProperty(SIGNAL_FIRE, Boolean.valueOf(signal)), 3);
		}
	}

	public static boolean isLitCampfire(IBlockState state) {
		return state.getBlock() instanceof BlockCampfire && ((Boolean) state.getValue(LIT)).booleanValue();
	}

	// ---------------------------------------------------------------- using it

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		ItemStack held = playerIn.getHeldItem(hand);
		boolean lit = ((Boolean) state.getValue(LIT)).booleanValue();

		// food on the fire
		if (!TileEntityCampfire.cookResult(held).func_190926_b()) {
			TileEntity te = worldIn.getTileEntity(pos);

			if (te instanceof TileEntityCampfire) {
				if (!worldIn.isRemote) {
					ItemStack food = playerIn.capabilities.isCreativeMode ? held.copy() : held;

					if (((TileEntityCampfire) te).placeFood(food, TileEntityCampfire.COOK_TIME)) {
						playerIn.addStat(StatList.getObjectUseStats(held.getItem()));
					}
				}

				return true;
			}
		}

		// put it out: a shovel or a water bucket
		if (lit && (held.getItem() instanceof ItemSpade || held.getItem() == Items.WATER_BUCKET)) {
			if (held.getItem() == Items.WATER_BUCKET) {
				worldIn.playSound(playerIn, pos, SoundEvents.ITEM_BUCKET_EMPTY, SoundCategory.BLOCKS, 1.0F, 1.0F);

				if (!worldIn.isRemote && !playerIn.capabilities.isCreativeMode) {
					playerIn.setHeldItem(hand, new ItemStack(Items.BUCKET));
				}
			} else {
				worldIn.playSound(playerIn, pos, SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, SoundCategory.BLOCKS, 1.0F,
						1.0F);

				if (!worldIn.isRemote) {
					held.damageItem(1, playerIn);
				}
			}

			if (worldIn.isRemote) {
				for (int i = 0; i < 20; ++i) {
					makeSmoke(worldIn, pos, ((Boolean) state.getValue(SIGNAL_FIRE)).booleanValue(), true);
				}
			} else {
				worldIn.setBlockState(pos, state.withProperty(LIT, Boolean.valueOf(false)), 11);
			}

			return true;
		}

		// light it: flint and steel or a fire charge
		if (!lit && (held.getItem() == Items.FLINT_AND_STEEL || held.getItem() == Items.FIRE_CHARGE)) {
			if (held.getItem() == Items.FLINT_AND_STEEL) {
				worldIn.playSound(playerIn, pos, SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.BLOCKS, 1.0F,
						worldIn.rand.nextFloat() * 0.4F + 0.8F);

				if (!worldIn.isRemote) {
					held.damageItem(1, playerIn);
				}
			} else {
				worldIn.playSound(playerIn, pos, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.BLOCKS, 1.0F,
						(worldIn.rand.nextFloat() - worldIn.rand.nextFloat()) * 0.2F + 1.0F);

				if (!worldIn.isRemote && !playerIn.capabilities.isCreativeMode) {
					held.func_190918_g(1);
				}
			}

			if (!worldIn.isRemote) {
				worldIn.setBlockState(pos, state.withProperty(LIT, Boolean.valueOf(true)), 11);
			}

			return true;
		}

		return false;
	}

	/** Stepping into a lit campfire hurts; a burning arrow lights an unlit one. */
	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		boolean lit = ((Boolean) state.getValue(LIT)).booleanValue();

		if (!lit && entityIn instanceof EntityArrow && entityIn.isBurning()) {
			if (!worldIn.isRemote) {
				worldIn.setBlockState(pos, state.withProperty(LIT, Boolean.valueOf(true)), 11);
			}

			return;
		}

		if (lit && entityIn instanceof EntityLivingBase && !entityIn.isImmuneToFire()
				&& entityIn.getEntityBoundingBox().minY < pos.getY() + 0.4375D + 0.01D) {
			entityIn.attackEntityFrom(DamageSource.inFire, this.soul ? 2.0F : 1.0F);
		}
	}

	// ---------------------------------------------------------------- looks

	/** 1.20's CampfireBlock.makeParticles: a puff of campfire smoke (and some plain smoke). */
	public static void makeSmoke(World world, BlockPos pos, boolean signal, boolean extraSmoke) {
		if (!world.isRemote) {
			return;
		}

		EaglercraftRandom r = world.rand;
		double x = pos.getX() + 0.5D + r.nextDouble() / 3.0D * (r.nextBoolean() ? 1 : -1);
		double y = pos.getY() + r.nextDouble() + r.nextDouble();
		double z = pos.getZ() + 0.5D + r.nextDouble() / 3.0D * (r.nextBoolean() ? 1 : -1);
		world.spawnParticle(signal ? EnumParticleTypes.CAMPFIRE_SIGNAL_SMOKE : EnumParticleTypes.CAMPFIRE_COSY_SMOKE,
				true, x, y, z, 0.0D, 0.07D, 0.0D, new int[0]);

		if (extraSmoke) {
			world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, pos.getX() + 0.5D + r.nextDouble() / 4.0D * (r.nextBoolean() ? 1 : -1),
					pos.getY() + 0.4D, pos.getZ() + 0.5D + r.nextDouble() / 4.0D * (r.nextBoolean() ? 1 : -1), 0.0D,
					0.005D, 0.0D, new int[0]);
		}
	}

	/** 1.20's animateTick: crackling, and sparks from a normal campfire. */
	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (!((Boolean) stateIn.getValue(LIT)).booleanValue()) {
			return;
		}

		if (rand.nextInt(10) == 0) {
			worldIn.playSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, AeroSounds.CAMPFIRE_CRACKLE,
					SoundCategory.BLOCKS, 0.5F + rand.nextFloat(), rand.nextFloat() * 0.7F + 0.6F, false);
		}

		if (!this.soul && rand.nextInt(5) == 0) {
			worldIn.spawnParticle(EnumParticleTypes.LAVA, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
					rand.nextFloat() / 2.0F, 5.0E-5D, rand.nextFloat() / 2.0F, new int[0]);
		}
	}

	// ---------------------------------------------------------------- breaking

	public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (!worldIn.isRemote && te instanceof TileEntityCampfire) {
			((TileEntityCampfire) te).dropAll();
		}

		super.breakBlock(worldIn, pos, state);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return this.soul ? Item.getItemFromBlock(Blocks.SOUL_SAND) : Items.COAL;
	}

	public int damageDropped(IBlockState state) {
		return this.soul ? 0 : 1; // charcoal
	}

	public int quantityDropped(EaglercraftRandom random) {
		return this.soul ? 1 : 2;
	}

	protected boolean canSilkHarvest() {
		return true;
	}

	protected ItemStack getSilkTouchDrop(IBlockState state) {
		return new ItemStack(this);
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this);
	}

	@Nullable
	public static BlockCampfire campfireAt(IBlockAccess world, BlockPos pos) {
		Block b = world.getBlockState(pos).getBlock();
		return b instanceof BlockCampfire ? (BlockCampfire) b : null;
	}
}
