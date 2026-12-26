package net.minecraft.block;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySculkCatalyst;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): sculk, the sculk catalyst and the target block.
 * Sculk drops 1 experience (itself only with Silk Touch); spreading sculk from
 * a catalyst ({@link TileEntitySculkCatalyst}) turns stone and dirt into it.
 */
public class BlockSculk extends Block {
	/** 1.20's SCULK_REPLACEABLE: stones, dirt and sand kinds that sculk spreads over. */
	public static boolean replaceable(IBlockState s) {
		Block b = s.getBlock();
		return b == Blocks.STONE || b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.MYCELIUM || b == Blocks.SAND
				|| b == Blocks.GRAVEL || b == Blocks.NETHERRACK || b == Blocks.SOUL_SAND || b == Blocks.CLAY
				|| b == Blocks.HARDENED_CLAY || b == Blocks.STAINED_HARDENED_CLAY || b == Blocks.END_STONE
				|| b == AeroBlocks.DEEPSLATE || b == AeroBlocks.COBBLED_DEEPSLATE || b == AeroBlocks.TUFF
				|| b == AeroBlocks.CALCITE || b == AeroBlocks11b.DRIPSTONE_BLOCK || b == AeroBlocks.MOSS_BLOCK
				|| b == AeroMangroveBlocks.MUD || b == AeroBlocks.SMOOTH_BASALT;
	}

	public BlockSculk() {
		super(Material.ROCK, MapColor.BLACK);
		this.setHardness(0.2F);
		this.setSoundType(AeroSounds.SCULK);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Items.AIR;
	}

	protected boolean canSilkHarvest() {
		return true;
	}

	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		super.dropBlockAsItemWithChance(worldIn, pos, state, chance, fortune);
		this.dropXpOnBlockBreak(worldIn, pos, 1);
	}

	/** Sculk sensors, shriekers and catalysts: 5 experience when broken without Silk Touch. */
	static void dropXp(Block b, World world, BlockPos pos) {
		b.dropXpOnBlockBreak(world, pos, 5);
	}

	// ---------------------------------------------------------------- the catalyst

	/**
	 * The sculk catalyst: a mob that dies within 8 blocks and would drop
	 * experience makes it bloom, and that experience spreads sculk from where the
	 * mob died (with sculk veins, sensors and shriekers) instead of dropping.
	 */
	public static class Catalyst extends BlockContainer {
		public static final PropertyBool BLOOM = PropertyBool.create("bloom");

		public Catalyst() {
			super(Material.ROCK, MapColor.BLACK);
			this.setDefaultState(this.blockState.getBaseState().withProperty(BLOOM, Boolean.FALSE));
			this.setHardness(3.0F);
			this.setResistance(3.0F);
			this.setLightLevel(6.0F / 15.0F);
			this.setSoundType(AeroSounds.SCULK_CATALYST);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { BLOOM });
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState().withProperty(BLOOM, Boolean.valueOf((meta & 1) != 0));
		}

		public int getMetaFromState(IBlockState state) {
			return state.getValue(BLOOM).booleanValue() ? 1 : 0;
		}

		public net.minecraft.util.EnumBlockRenderType getRenderType(IBlockState state) {
			return net.minecraft.util.EnumBlockRenderType.MODEL;
		}

		public TileEntity createNewTileEntity(World worldIn, int meta) {
			return new TileEntitySculkCatalyst();
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		protected ItemStack getSilkTouchDrop(IBlockState state) {
			return new ItemStack(this);
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return new ItemStack(this);
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (state.getValue(BLOOM).booleanValue()) {
				worldIn.setBlockState(pos, state.withProperty(BLOOM, Boolean.FALSE), 3);
			}
		}

		public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
			super.dropBlockAsItemWithChance(worldIn, pos, state, chance, fortune);
			dropXp(this, worldIn, pos);
		}

		protected boolean canSilkHarvest() {
			return true;
		}
	}

	// ---------------------------------------------------------------- the target block

	/**
	 * The target block (1.16): a projectile hitting it gives a redstone signal,
	 * stronger the nearer the middle of the face (1 second for arrows and
	 * tridents, 0.4 for others).
	 */
	public static class Target extends Block {
		public static final PropertyInteger POWER = PropertyInteger.create("power", 0, 15);

		public Target() {
			super(Material.GRASS, MapColor.QUARTZ);
			this.setDefaultState(this.blockState.getBaseState().withProperty(POWER, Integer.valueOf(0)));
			this.setHardness(0.5F);
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.REDSTONE);
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { POWER });
		}

		public IBlockState getStateFromMeta(int meta) {
			return this.getDefaultState().withProperty(POWER, Integer.valueOf(meta & 15));
		}

		public int getMetaFromState(IBlockState state) {
			return state.getValue(POWER).intValue();
		}

		public boolean canProvidePower(IBlockState state) {
			return true;
		}

		public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			return state.getValue(POWER).intValue();
		}

		/** 1.20's TargetBlock.onProjectileHit. */
		public static void onProjectileHit(World world, RayTraceResult hit, Entity projectile) {
			if (world.isRemote || hit == null || hit.getBlockPos() == null) {
				return;
			}

			BlockPos pos = hit.getBlockPos();
			IBlockState s = world.getBlockState(pos);

			if (!(s.getBlock() instanceof Target)) {
				return;
			}

			EnumFacing f = hit.sideHit;
			double x = Math.abs(hit.hitVec.xCoord - pos.getX() - 0.5D), y = Math.abs(hit.hitVec.yCoord - pos.getY() - 0.5D),
					z = Math.abs(hit.hitVec.zCoord - pos.getZ() - 0.5D);
			double d = f.getAxis() == EnumFacing.Axis.X ? Math.max(y, z)
					: f.getAxis() == EnumFacing.Axis.Z ? Math.max(x, y) : Math.max(x, z);
			int power = Math.max(1, (int) Math.ceil(15.0D * net.minecraft.util.math.MathHelper.clamp((0.5D - d) / 0.5D, 0.0D, 1.0D)));
			int ticks = projectile instanceof net.minecraft.entity.projectile.EntityArrow ? 20 : 8;
			// Aero Client (Minecraft 1.20): Bullseye, the middle of a target from 30 blocks away
			Entity owner = projectile instanceof net.minecraft.entity.projectile.EntityArrow
					? ((net.minecraft.entity.projectile.EntityArrow) projectile).shootingEntity
					: projectile instanceof net.minecraft.entity.projectile.EntityThrowable
							? ((net.minecraft.entity.projectile.EntityThrowable) projectile).getThrower() : null;

			if (power == 15 && owner instanceof net.minecraft.entity.player.EntityPlayer) {
				double dx = owner.posX - projectile.posX, dz = owner.posZ - projectile.posZ;

				if (dx * dx + dz * dz >= 900.0D) {
					net.minecraft.advancements.critereon.AeroEventTrigger.fire((net.minecraft.entity.player.EntityPlayer) owner, "adventure/bullseye");
				}
			}

			if (s.getValue(POWER).intValue() < power || !world.isUpdateScheduled(pos, s.getBlock())) {
				world.setBlockState(pos, s.withProperty(POWER, Integer.valueOf(power)), 3);
				world.scheduleUpdate(pos, s.getBlock(), ticks);
			}
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (state.getValue(POWER).intValue() != 0) {
				worldIn.setBlockState(pos, state.withProperty(POWER, Integer.valueOf(0)), 3);
			}
		}
	}

	// ---------------------------------------------------------------- the sculk vein

	/**
	 * The sculk vein: like glow lichen it grows on any face of the blocks
	 * around it (4 blocks of this class, see {@link BlockGlowLichen}), but gives
	 * no light, drops only with Silk Touch, and doesn't grow with bone meal.
	 */
	public static class Vein extends BlockGlowLichen {
		public static final Vein[] VEINS = new Vein[4];

		public Vein(int upDown) {
			super(upDown);
			this.setLightLevel(0.0F);
			this.setSoundType(AeroSounds.SCULK_VEIN);

			if (upDown != 0) {
				this.setCreativeTab((CreativeTabs) null);
			}
		}

		public BlockGlowLichen[] family() {
			return VEINS;
		}

		public MapColor getMapColor(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
			return MapColor.BLACK;
		}

		public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
				@Nullable TileEntity te, ItemStack stack) {
			if (!worldIn.isRemote && net.minecraft.enchantment.EnchantmentHelper
					.getEnchantmentLevel(net.minecraft.init.Enchantments.SILK_TOUCH, stack) > 0) {
				spawnAsEntity(worldIn, pos, new ItemStack(VEINS[0], Integer.bitCount(mask(state))));
			}
		}

		public boolean canGrow(World worldIn, BlockPos pos, IBlockState state, boolean isClient) {
			return false;
		}

		public boolean canUseBonemeal(World worldIn, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return false;
		}

		/** A vein on {@code face} of {@code pos} (keeping what's there), if it can go there. */
		public static boolean place(World world, BlockPos pos, EnumFacing face) {
			IBlockState s = world.getBlockState(pos);

			if (VEINS[0].canAddFaceTo(world, s, pos, face)) {
				world.setBlockState(pos, VEINS[0].addFaceTo(s, face), 3);
				return true;
			}

			return false;
		}
	}

	/** Spawns sculk particles (for the catalyst's bloom and spreading). */
	static void soul(World world, BlockPos pos) {
		if (world instanceof net.minecraft.world.WorldServer) {
			((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.SCULK_SOUL, pos.getX() + 0.5D,
					pos.getY() + 1.15D, pos.getZ() + 0.5D, 2, 0.2D, 0.0D, 0.2D, 0.0D);
		}
	}
}
