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
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.DimensionType;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the respawn anchor. Glowstone charges it (up to
 * 4, it glows brighter with each); in the Nether, using it sets your respawn
 * point there and each respawn takes one charge. Anywhere else, using a
 * charged anchor makes it explode.
 */
public class BlockRespawnAnchor extends Block {
	public static final PropertyInteger CHARGES = PropertyInteger.create("charges", 0, 4);

	/** 1.20's RESPAWN_HORIZONTAL_OFFSETS. */
	private static final int[][] AROUND = { { 0, -1 }, { -1, 0 }, { 0, 1 }, { 1, 0 }, { -1, -1 }, { 1, -1 },
			{ -1, 1 }, { 1, 1 } };

	public BlockRespawnAnchor() {
		super(Material.ROCK, MapColor.BLACK);
		this.setDefaultState(this.blockState.getBaseState().withProperty(CHARGES, Integer.valueOf(0)));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(CHARGES, Integer.valueOf(Math.min(4, meta & 7)));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(CHARGES)).intValue();
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { CHARGES });
	}

	public static int charges(IBlockState state) {
		return ((Integer) state.getValue(CHARGES)).intValue();
	}

	/** 1.20's getScaledChargeLevel(state, 15): 0, 3, 7, 11, 15. */
	private static int scaled(IBlockState state, int max) {
		return (int) Math.floor((double) (charges(state) - 0) / 4.0D * (double) max);
	}

	public int getLightValue(IBlockState state) {
		return scaled(state, 15);
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState blockState, World worldIn, BlockPos pos) {
		return scaled(blockState, 15);
	}

	/** Only the Nether lets you set a respawn point with it (1.20's respawn_anchor_works). */
	public static boolean canSetSpawn(World world) {
		return world.provider.getDimensionType() == DimensionType.NETHER;
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing heldItem, float side, float hitX, float hitY) {
		ItemStack stack = playerIn.getHeldItem(hand);

		if (hand == EnumHand.MAIN_HAND && !isFuel(stack) && isFuel(playerIn.getHeldItem(EnumHand.OFF_HAND))) {
			return false;
		}

		if (isFuel(stack) && charges(state) < 4) {
			if (!worldIn.isRemote) {
				worldIn.setBlockState(pos, state.withProperty(CHARGES, Integer.valueOf(charges(state) + 1)), 3);

				if (charges(state) + 1 == 4) {
					net.minecraft.advancements.critereon.AeroEventTrigger.fire(playerIn, "nether/charge_respawn_anchor"); // (1.20's advancement: fully charged)
				}
				worldIn.playSound((EntityPlayer) null, (double) pos.getX() + 0.5D, (double) pos.getY() + 0.5D,
						(double) pos.getZ() + 0.5D, AeroSounds.RESPAWN_ANCHOR_CHARGE, SoundCategory.BLOCKS, 1.0F,
						1.0F);
			}

			if (!playerIn.capabilities.isCreativeMode) {
				stack.func_190918_g(1);
			}

			return true;
		}

		if (charges(state) == 0) {
			return false;
		}

		if (!canSetSpawn(worldIn)) {
			if (!worldIn.isRemote) {
				this.explode(worldIn, pos);
			}

			return true;
		}

		if (!worldIn.isRemote && playerIn instanceof EntityPlayerMP) {
			EntityPlayerMP player = (EntityPlayerMP) playerIn;

			if (player.aeroSpawnDimension != -1 || !pos.equals(player.getBedLocation())) {
				player.setSpawnPoint(pos, false);
				player.aeroSpawnDimension = -1;
				player.addChatMessage(new TextComponentTranslation("block.minecraft.set_spawn"));
				worldIn.playSound((EntityPlayer) null, (double) pos.getX() + 0.5D, (double) pos.getY() + 0.5D,
						(double) pos.getZ() + 0.5D, AeroSounds.RESPAWN_ANCHOR_SET_SPAWN, SoundCategory.BLOCKS, 1.0F,
						1.0F);
			}
		}

		return true;
	}

	private static boolean isFuel(ItemStack stack) {
		return !stack.func_190926_b() && stack.getItem() == net.minecraft.item.Item.getItemFromBlock(Blocks.GLOWSTONE);
	}

	/** Outside the Nether: power 5, with fire (1.20's explode; "Intentional Game Design"). */
	private void explode(World world, BlockPos pos) {
		world.setBlockToAir(pos);
		world.newExplosion(null, (double) pos.getX() + 0.5D, (double) pos.getY() + 0.5D, (double) pos.getZ() + 0.5D,
				5.0F, true, true);
	}

	/** 1.20's animateTick: purple particles rising from a charged anchor, and its hum. */
	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (charges(stateIn) == 0) {
			return;
		}

		if (rand.nextInt(100) == 0) {
			worldIn.playSound((double) pos.getX() + 0.5D, (double) pos.getY() + 0.5D, (double) pos.getZ() + 0.5D,
					AeroSounds.RESPAWN_ANCHOR_AMBIENT, SoundCategory.BLOCKS, 1.0F, 1.0F, false);
		}

		double x = (double) pos.getX() + 0.5D + (0.5D - rand.nextDouble());
		double y = (double) pos.getY() + 1.0D;
		double z = (double) pos.getZ() + 0.5D + (0.5D - rand.nextDouble());
		worldIn.spawnParticle(EnumParticleTypes.REVERSE_PORTAL, x, y, z, 0.0D, (double) rand.nextFloat() * 0.04D,
				0.0D);
	}

	// ------------------------------------------------------------ respawning

	/**
	 * Where a player whose respawn point is {@code pos} in the Nether comes back
	 * (or null: no charged anchor there, or no room next to it). Takes a charge
	 * unless {@code keepEverything} (leaving the End).
	 */
	@Nullable
	public static Vec3d findRespawn(World nether, BlockPos pos, boolean forced, boolean keepEverything) {
		IBlockState state = nether.getBlockState(pos);

		if (state.getBlock() instanceof BlockRespawnAnchor && (forced || charges(state) > 0)) {
			Vec3d spot = standUpPosition(nether, pos);

			if (spot != null && !keepEverything && charges(state) > 0) {
				nether.setBlockState(pos, state.withProperty(CHARGES, Integer.valueOf(charges(state) - 1)), 3);
			}

			return spot;
		}

		if (!forced) {
			return null;
		}

		// a forced respawn point (/spawnpoint) in the Nether: just room to stand
		return roomAt(nether, pos) ? new Vec3d((double) pos.getX() + 0.5D, (double) pos.getY() + 0.1D,
				(double) pos.getZ() + 0.5D) : null;
	}

	/** 1.20's findStandUpPosition: around it, then a block lower, then a block higher, then on top. */
	@Nullable
	public static Vec3d standUpPosition(World world, BlockPos pos) {
		for (int dy : new int[] { 0, -1, 1 }) {
			for (int[] o : AROUND) {
				Vec3d v = standAt(world, pos.add(o[0], dy, o[1]));

				if (v != null) {
					return v;
				}
			}
		}

		return standAt(world, pos.up());
	}

	@Nullable
	private static Vec3d standAt(World world, BlockPos feet) {
		BlockPos below = feet.down();
		IBlockState ground = world.getBlockState(below);
		AxisAlignedBB box = ground.getCollisionBoundingBox(world, below);

		if (box == null || box == Block.NULL_AABB || box.maxY < 0.5D || ground.getMaterial().isLiquid()
				|| ground.getBlock() == Blocks.MAGMA || !roomAt(world, feet)) {
			return null;
		}

		return new Vec3d((double) feet.getX() + 0.5D, (double) below.getY() + box.maxY, (double) feet.getZ() + 0.5D);
	}

	/** Room for a player: two blocks without collision, fire or lava. */
	private static boolean roomAt(World world, BlockPos feet) {
		for (int i = 0; i < 2; ++i) {
			BlockPos p = feet.up(i);
			IBlockState s = world.getBlockState(p);
			AxisAlignedBB box = s.getCollisionBoundingBox(world, p);

			if (box != null && box != Block.NULL_AABB || s.getMaterial().isLiquid() || s.getMaterial() == Material.FIRE
					|| s.getBlock() instanceof BlockFire) {
				return false;
			}
		}

		return true;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.SOLID;
	}
}
