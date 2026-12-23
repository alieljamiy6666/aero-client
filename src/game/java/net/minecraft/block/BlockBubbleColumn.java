package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * Aero Client (Minecraft 1.20): the bubble column (BubbleColumnBlock). Water
 * sources above soul sand fill with rising bubbles that push things up (and
 * let you breathe); above a magma block, a whirlpool that drags things down.
 * It is water (drawn as water, swum in, a water source to the water around
 * it), it reaches up through every water source above, and it turns back into
 * plain water when what's under it goes.
 */
public class BlockBubbleColumn extends Block implements AeroWaterlogging.Waterloggable, AeroWaterlogging.AlwaysWet {
	public static final PropertyBool DRAG = PropertyBool.create("drag");

	public BlockBubbleColumn() {
		super(Material.AERO_BUBBLE_COLUMN, MapColor.WATER);
		this.setDefaultState(this.blockState.getBaseState().withProperty(DRAG, Boolean.TRUE));
		this.setLightOpacity(1); // (water)
		this.setHardness(100.0F);
		this.disableStats();
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { DRAG });
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(DRAG, Boolean.valueOf((meta & 1) == 1));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Boolean) state.getValue(DRAG)).booleanValue() ? 1 : 0;
	}

	public static boolean isDown(IBlockState state) {
		return ((Boolean) state.getValue(DRAG)).booleanValue();
	}

	// ---- water ----

	public boolean isWaterlogged(IBlockState state) {
		return true;
	}

	public IBlockState withWaterlogged(IBlockState state, boolean wet) {
		return wet ? state : Blocks.AIR.getDefaultState();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.INVISIBLE; // (its water is drawn as waterlogged water)
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.TRANSLUCENT;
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

	/** Like water: aimed at only by what looks for liquids (a bucket). */
	public boolean canCollideCheck(IBlockState state, boolean hitIfLiquid) {
		return hitIfLiquid;
	}

	public boolean isReplaceable(IBlockAccess worldIn, BlockPos pos) {
		return true;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return net.minecraft.init.Items.AIR;
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 0;
	}

	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return ItemStack.field_190927_a;
	}

	// ---- pushing ----

	/** 1.20's entityInside: Entity.onAboveBubbleCol at the top, onInsideBubbleColumn below it. */
	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		boolean down = isDown(state);

		if (worldIn.isAirBlock(pos.up())) {
			entityIn.aeroAboveBubbleColumn(down);

			if (!worldIn.isRemote && worldIn instanceof WorldServer) {
				WorldServer ws = (WorldServer) worldIn;

				for (int i = 0; i < 2; ++i) {
					ws.spawnParticle(EnumParticleTypes.WATER_SPLASH, (double) pos.getX() + worldIn.rand.nextDouble(),
							(double) (pos.getY() + 1), (double) pos.getZ() + worldIn.rand.nextDouble(), 1, 0.0D, 0.0D, 0.0D, 1.0D);
					ws.spawnParticle(EnumParticleTypes.WATER_BUBBLE, (double) pos.getX() + worldIn.rand.nextDouble(),
							(double) (pos.getY() + 1), (double) pos.getZ() + worldIn.rand.nextDouble(), 1, 0.0D, 0.01D, 0.0D, 0.2D);
				}
			}
		} else {
			entityIn.aeroInsideBubbleColumn(down);
		}
	}

	// ---- forming ----

	/** Whether a column can be at {@code s}: a water source, or a column already. */
	public static boolean canExistIn(IBlockState s) {
		if (s.getBlock() == AeroOceanBlocks.BUBBLE_COLUMN) {
			return true;
		}

		return s.getBlock() instanceof BlockLiquid && s.getMaterial() == Material.WATER
				&& ((Integer) s.getValue(BlockLiquid.LEVEL)).intValue() == 0;
	}

	/** The column (or water) above {@code below}. */
	public static IBlockState columnOver(IBlockState below) {
		Block b = below.getBlock();

		if (b == AeroOceanBlocks.BUBBLE_COLUMN) {
			return below;
		} else if (b == Blocks.SOUL_SAND) {
			return AeroOceanBlocks.BUBBLE_COLUMN.getDefaultState().withProperty(DRAG, Boolean.FALSE);
		} else if (b == Blocks.MAGMA) {
			return AeroOceanBlocks.BUBBLE_COLUMN.getDefaultState().withProperty(DRAG, Boolean.TRUE);
		} else {
			return Blocks.WATER.getDefaultState();
		}
	}

	/** 1.20's updateColumn: the column from {@code pos} up through the water, from what's under it. */
	public static void updateColumn(World world, BlockPos pos, IBlockState below) {
		if (canExistIn(world.getBlockState(pos))) {
			IBlockState col = columnOver(below);
			world.setBlockState(pos, col, 2);
			BlockPos p = pos.up();

			while (p.getY() < 256 && canExistIn(world.getBlockState(p))) {
				if (!world.setBlockState(p, col, 2)) {
					return;
				}

				p = p.up();
			}
		}
	}

	public boolean canBlockStay(World world, BlockPos pos) {
		Block b = world.getBlockState(pos.down()).getBlock();
		return b == this || b == Blocks.SOUL_SAND || b == Blocks.MAGMA;
	}

	public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
		if (!worldIn.isRemote && !this.canBlockStay(worldIn, pos)) {
			worldIn.scheduleUpdate(pos, this, 5);
		}
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		AeroWaterlogging.scheduleFlow(worldIn, pos);

		if (!this.canBlockStay(worldIn, pos) || fromPos.equals(pos.down())
				|| fromPos.equals(pos.up()) && worldIn.getBlockState(pos.up()).getBlock() != this
						&& canExistIn(worldIn.getBlockState(pos.up()))) {
			worldIn.scheduleUpdate(pos, this, 5);
		}
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		updateColumn(worldIn, pos, worldIn.getBlockState(pos.down()));
	}

	public int tickRate(World worldIn) {
		return 5;
	}

	// ---- bubbles and sounds ----

	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		double x = (double) pos.getX(), y = (double) pos.getY(), z = (double) pos.getZ();

		if (isDown(stateIn)) {
			net.minecraft.client.particle.ParticleAeroBubbles.currentDown(worldIn, x + 0.5D, y + 0.8D, z);

			if (rand.nextInt(200) == 0) {
				worldIn.playSound(x, y, z, AeroSounds.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundCategory.BLOCKS,
						0.2F + rand.nextFloat() * 0.2F, 0.9F + rand.nextFloat() * 0.15F, false);
			}
		} else {
			net.minecraft.client.particle.ParticleAeroBubbles.columnUp(worldIn, x + 0.5D, y, z + 0.5D, 0.04D);
			net.minecraft.client.particle.ParticleAeroBubbles.columnUp(worldIn, x + (double) rand.nextFloat(),
					y + (double) rand.nextFloat(), z + (double) rand.nextFloat(), 0.04D);

			if (rand.nextInt(200) == 0) {
				worldIn.playSound(x, y, z, AeroSounds.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundCategory.BLOCKS,
						0.2F + rand.nextFloat() * 0.2F, 0.9F + rand.nextFloat() * 0.15F, false);
			}
		}
	}
}
