package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityWarden;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySculkSensor;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.AeroVibrations;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the sculk sensor. It hears vibrations within 8
 * blocks ({@link AeroVibrations}), then is active for 30 ticks (a redstone
 * signal that's stronger the closer the vibration was; comparators read its
 * frequency, 1 to 15) and cools down for 10. Stepping on it sets it off even
 * when sneaking. (The power is kept in its tile entity: 1.12 has 16 states.)
 */
public class BlockSculkSensor extends BlockContainer {
	public static final PropertyEnum<Phase> PHASE = PropertyEnum.<Phase>create("sculk_sensor_phase", Phase.class);
	private static final AxisAlignedBB BOX = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D);
	public static final int ACTIVE_TICKS = 30, COOLDOWN_TICKS = 10;

	public static enum Phase implements IStringSerializable {
		INACTIVE("inactive"), ACTIVE("active"), COOLDOWN("cooldown");

		private final String name;

		private Phase(String name) {
			this.name = name;
		}

		public String getName() {
			return this.name;
		}

		public String toString() {
			return this.name;
		}
	}

	public BlockSculkSensor() {
		super(Material.ROCK, MapColor.CYAN);
		this.setDefaultState(this.blockState.getBaseState().withProperty(PHASE, Phase.INACTIVE));
		this.setHardness(1.5F);
		this.setLightLevel(1.0F / 15.0F);
		this.setSoundType(AeroSounds.SCULK_SENSOR);
		this.setCreativeTab(CreativeTabs.REDSTONE);
	}

	protected BlockStateContainer createBlockState() {
		return AeroWaterlogging.container(this, PHASE);
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(PHASE, Phase.values()[Math.min(2, meta & 3)]);
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(PHASE).ordinal();
	}

	public static Phase phase(IBlockState s) {
		return s.getBlock() instanceof BlockSculkSensor ? s.getValue(PHASE) : Phase.INACTIVE;
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntitySculkSensor();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return BOX;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
	}

	// ---------------------------------------------------------------- drops

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Items.AIR;
	}

	protected boolean canSilkHarvest() {
		return true;
	}

	protected ItemStack getSilkTouchDrop(IBlockState state) {
		return new ItemStack(this);
	}

	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
		super.dropBlockAsItemWithChance(worldIn, pos, state, chance, fortune);
		BlockSculk.dropXp(this, worldIn, pos);
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this);
	}

	// ---------------------------------------------------------------- redstone

	public static int power(IBlockAccess world, BlockPos pos) {
		TileEntity te = world.getTileEntity(pos);
		return te instanceof TileEntitySculkSensor ? ((TileEntitySculkSensor) te).power : 0;
	}

	public boolean canProvidePower(IBlockState state) {
		return true;
	}

	public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
		return phase(state) == Phase.ACTIVE ? power(world, pos) : 0;
	}

	/** It powers the block under it strongly (1.20's getDirectSignal for UP). */
	public int getStrongPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
		return side == EnumFacing.UP ? this.getWeakPower(state, world, pos, side) : 0;
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
		TileEntity te = world.getTileEntity(pos);
		return phase(state) == Phase.ACTIVE && te instanceof TileEntitySculkSensor
				? ((TileEntitySculkSensor) te).lastFrequency
				: 0;
	}

	static void updateNeighbours(World world, BlockPos pos, Block block) {
		world.notifyNeighborsOfStateChange(pos, block, false);
		world.notifyNeighborsOfStateChange(pos.down(), block, false);
	}

	/** How long it stays active (30 ticks; the calibrated sensor 10). */
	public int activeTicks() {
		return ACTIVE_TICKS;
	}

	/** How far it hears (8 blocks; the calibrated sensor 16). */
	public int listenRange() {
		return TileEntitySculkSensor.RANGE;
	}

	/** Whether it hears a vibration of this frequency (the calibrated sensor can be tuned to one). */
	public boolean hearsFrequency(World world, BlockPos pos, IBlockState state, int frequency) {
		return true;
	}

	/** Sets it off: active for 30 ticks with this power and frequency. */
	public void activate(@Nullable Entity source, World world, BlockPos pos, IBlockState state, int power, int frequency) {
		TileEntity te = world.getTileEntity(pos);

		if (te instanceof TileEntitySculkSensor) {
			((TileEntitySculkSensor) te).power = power;
			((TileEntitySculkSensor) te).lastFrequency = frequency;
			te.markDirty();
		}

		world.setBlockState(pos, state.withProperty(PHASE, Phase.ACTIVE), 3);
		world.scheduleUpdate(pos, this, this.activeTicks());
		updateNeighbours(world, pos, this);
		// shriekers nearby hear it click
		AeroVibrations.emit(world, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, AeroVibrations.SENSOR_CLICK,
				source, null);

		if (!AeroWaterlogging.isWaterlogged(state)) {
			world.playSound(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
					AeroSounds.SCULK_SENSOR_CLICKING, SoundCategory.BLOCKS, 1.0F, world.rand.nextFloat() * 0.2F + 0.8F);
		}
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		Phase p = phase(state);

		if (p == Phase.ACTIVE) {
			TileEntity te = worldIn.getTileEntity(pos);

			if (te instanceof TileEntitySculkSensor) {
				((TileEntitySculkSensor) te).power = 0;
			}

			worldIn.setBlockState(pos, state.withProperty(PHASE, Phase.COOLDOWN), 3);
			worldIn.scheduleUpdate(pos, this, COOLDOWN_TICKS);
			updateNeighbours(worldIn, pos, this);
		} else if (p == Phase.COOLDOWN) {
			worldIn.setBlockState(pos, state.withProperty(PHASE, Phase.INACTIVE), 3);

			if (!AeroWaterlogging.isWaterlogged(state)) {
				worldIn.playSound(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
						AeroSounds.SCULK_SENSOR_CLICKING_STOP, SoundCategory.BLOCKS, 1.0F, rand.nextFloat() * 0.2F + 0.8F);
			}
		}
	}

	public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
		boolean active = phase(state) == Phase.ACTIVE;
		super.breakBlock(worldIn, pos, state);

		if (active) {
			updateNeighbours(worldIn, pos, this);
		}
	}

	/** Stepping on it sets it off (even sneaking; not wardens). */
	public void onEntityWalk(World worldIn, BlockPos pos, Entity entityIn) {
		if (!worldIn.isRemote && phase(worldIn.getBlockState(pos)) == Phase.INACTIVE && !(entityIn instanceof EntityWarden)) {
			TileEntity te = worldIn.getTileEntity(pos);

			if (te instanceof TileEntitySculkSensor) {
				((TileEntitySculkSensor) te).forceStep(worldIn, entityIn);
			}
		}
	}

	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (phase(stateIn) == Phase.ACTIVE) {
			EnumFacing d = EnumFacing.random(rand);

			if (d.getAxis() != EnumFacing.Axis.Y) {
				double x = pos.getX() + 0.5D + (d.getFrontOffsetX() == 0 ? 0.5D - rand.nextDouble() : d.getFrontOffsetX() * 0.6D);
				double y = pos.getY() + 0.25D;
				double z = pos.getZ() + 0.5D + (d.getFrontOffsetZ() == 0 ? 0.5D - rand.nextDouble() : d.getFrontOffsetZ() * 0.6D);
				// (1.20: a dust going from sculk blue to redstone red)
				worldIn.spawnParticle(EnumParticleTypes.REDSTONE, x, y, z, 0.22D, 0.84D, 0.88D);
			}
		}
	}
}
