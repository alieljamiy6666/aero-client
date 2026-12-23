package net.minecraft.block;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): pointed dripstone. Stalactites hang from
 * ceilings, stalagmites stand on floors; a column's pieces get thinner towards
 * the tip, and two tips that meet merge. A stalactite that loses its support
 * falls and hurts what it lands on (more the longer it is); landing on a
 * stalagmite's tip hurts twice as much. Under water or lava above the
 * dripstone block it hangs from, it drips (filling a cauldron below with that
 * fluid) and slowly grows, with a stalagmite growing beneath it. A trident
 * breaks it. It can hold water.
 */
public class BlockPointedDripstone extends Block {
	public static final PropertyDirection VERTICAL_DIRECTION = PropertyDirection.create("vertical_direction",
			f -> f == EnumFacing.UP || f == EnumFacing.DOWN);
	public static final PropertyEnum<Thickness> THICKNESS = PropertyEnum.<Thickness>create("thickness",
			Thickness.class);
	public static final DamageSource FALLING_STALACTITE = new DamageSource("fallingStalactite") {
	};
	public static final DamageSource STALAGMITE = new DamageSource("stalagmite") {
	};
	private static final AxisAlignedBB TIP_MERGE = box(5, 0, 5, 11, 16, 11);
	private static final AxisAlignedBB TIP_UP = box(5, 0, 5, 11, 11, 11);
	private static final AxisAlignedBB TIP_DOWN = box(5, 5, 5, 11, 16, 11);
	private static final AxisAlignedBB FRUSTUM = box(4, 0, 4, 12, 16, 12);
	private static final AxisAlignedBB MIDDLE = box(3, 0, 3, 13, 16, 13);
	private static final AxisAlignedBB BASE = box(2, 0, 2, 14, 16, 14);
	/** Highest a stalactite grows (from the dripstone block), and how far below one a stalagmite grows. */
	private static final int MAX_GROWTH_LENGTH = 7, MAX_STALAGMITE_SEARCH = 10, MAX_SEARCH = 11;

	public static enum Thickness implements IStringSerializable {
		TIP_MERGE("tip_merge"), TIP("tip"), FRUSTUM("frustum"), MIDDLE("middle"), BASE("base");

		private final String name;

		private Thickness(String name) {
			this.name = name;
		}

		public String getName() {
			return this.name;
		}

		public String toString() {
			return this.name;
		}
	}

	private static AxisAlignedBB box(double x0, double y0, double z0, double x1, double y1, double z1) {
		return new AxisAlignedBB(x0 / 16.0D, y0 / 16.0D, z0 / 16.0D, x1 / 16.0D, y1 / 16.0D, z1 / 16.0D);
	}

	public BlockPointedDripstone() {
		super(Material.ROCK, MapColor.BROWN);
		this.setDefaultState(this.blockState.getBaseState().withProperty(VERTICAL_DIRECTION, EnumFacing.UP)
				.withProperty(THICKNESS, Thickness.TIP).withProperty(AeroWaterlogging.WATERLOGGED, Boolean.FALSE));
		this.setHardness(1.5F);
		this.setResistance(3.0F);
		this.setSoundType(AeroSounds.POINTED_DRIPSTONE);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setTickRandomly(true);
	}

	protected BlockStateContainer createBlockState() {
		return AeroWaterlogging.container(this, VERTICAL_DIRECTION, THICKNESS);
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(VERTICAL_DIRECTION, (meta & 8) != 0 ? EnumFacing.UP : EnumFacing.DOWN)
				.withProperty(THICKNESS, Thickness.values()[Math.min(4, meta & 7)]);
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(THICKNESS).ordinal() | (state.getValue(VERTICAL_DIRECTION) == EnumFacing.UP ? 8 : 0);
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	public net.minecraft.util.BlockRenderLayer getBlockLayer() {
		return net.minecraft.util.BlockRenderLayer.CUTOUT;
	}

	public Block.EnumOffsetType getOffsetType() {
		return Block.EnumOffsetType.XZ;
	}

	/** 1.20: offset like a flower, but at most 2 pixels. */
	public Vec3d func_190949_e(IBlockState state, IBlockAccess world, BlockPos pos) {
		long i = MathHelper.getCoordinateRandom(pos.getX(), 0, pos.getZ());
		double x = MathHelper.clamp(((double) ((float) (i >> 16 & 15L) / 15.0F) - 0.5D) * 0.5D, -0.125D, 0.125D);
		double z = MathHelper.clamp(((double) ((float) (i >> 24 & 15L) / 15.0F) - 0.5D) * 0.5D, -0.125D, 0.125D);
		return new Vec3d(x, 0.0D, z);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		AxisAlignedBB b;

		switch (state.getValue(THICKNESS)) {
		case TIP_MERGE:
			b = TIP_MERGE;
			break;
		case TIP:
			b = state.getValue(VERTICAL_DIRECTION) == EnumFacing.DOWN ? TIP_DOWN : TIP_UP;
			break;
		case FRUSTUM:
			b = FRUSTUM;
			break;
		case MIDDLE:
			b = MIDDLE;
			break;
		default:
			b = BASE;
		}

		Vec3d o = state.func_191059_e(source, pos);
		return b.offset(o.xCoord, o.yCoord, o.zCoord);
	}

	// ---------------------------------------------------------------- shape and support

	public static boolean isDripstone(IBlockState s, EnumFacing dir) {
		return s.getBlock() instanceof BlockPointedDripstone && s.getValue(VERTICAL_DIRECTION) == dir;
	}

	public static boolean isStalactite(IBlockState s) {
		return isDripstone(s, EnumFacing.DOWN);
	}

	public static boolean isStalagmite(IBlockState s) {
		return isDripstone(s, EnumFacing.UP);
	}

	/** 1.20's isValidPointedDripstonePlacement: what it hangs from / stands on holds it. */
	private static boolean supported(IBlockAccess world, BlockPos pos, EnumFacing tip) {
		BlockPos behind = pos.offset(tip.getOpposite());
		IBlockState s = world.getBlockState(behind);
		return s.func_193401_d(world, behind, tip) == BlockFaceShape.SOLID || isDripstone(s, tip);
	}

	public static boolean canSurvive(IBlockAccess world, BlockPos pos, IBlockState state) {
		return supported(world, pos, state.getValue(VERTICAL_DIRECTION));
	}

	/** 1.20's calculateDripstoneThickness. */
	public static Thickness thickness(IBlockAccess world, BlockPos pos, EnumFacing tip, boolean merge) {
		IBlockState next = world.getBlockState(pos.offset(tip));

		if (isDripstone(next, tip.getOpposite())) {
			return merge || next.getValue(THICKNESS) == Thickness.TIP_MERGE ? Thickness.TIP_MERGE : Thickness.TIP;
		} else if (!isDripstone(next, tip)) {
			return Thickness.TIP;
		}

		Thickness t = next.getValue(THICKNESS);

		if (t != Thickness.TIP && t != Thickness.TIP_MERGE) {
			IBlockState behind = world.getBlockState(pos.offset(tip.getOpposite()));
			return !isDripstone(behind, tip) ? Thickness.BASE : Thickness.MIDDLE;
		}

		return Thickness.FRUSTUM;
	}

	public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
		return super.canPlaceBlockAt(worldIn, pos)
				&& (supported(worldIn, pos, EnumFacing.UP) || supported(worldIn, pos, EnumFacing.DOWN));
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		// 1.20: points away from where you look (up or down); the other way if that can't hold
		EnumFacing tip = placer != null && placer.rotationPitch < 0.0F ? EnumFacing.DOWN : EnumFacing.UP;

		if (!supported(worldIn, pos, tip)) {
			tip = tip.getOpposite();
		}

		boolean merge = placer == null || !placer.isSneaking();
		return this.getDefaultState().withProperty(VERTICAL_DIRECTION, tip)
				.withProperty(THICKNESS, thickness(worldIn, pos, tip, merge));
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (worldIn.isRemote) {
			return;
		}

		EnumFacing tip = state.getValue(VERTICAL_DIRECTION);

		if (!canSurvive(worldIn, pos, state)) {
			// stalagmites break at once; stalactites fall a moment later
			worldIn.scheduleUpdate(pos, this, tip == EnumFacing.DOWN ? 2 : 1);
			return;
		}

		Thickness t = thickness(worldIn, pos, tip, state.getValue(THICKNESS) == Thickness.TIP_MERGE);

		if (t != state.getValue(THICKNESS)) {
			// (3: the change reaches the next piece too, like 1.20's updateShape)
			worldIn.setBlockState(pos, state.withProperty(THICKNESS, t), 3);
		}
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (canSurvive(worldIn, pos, state)) {
			return;
		}

		if (isStalagmite(state)) {
			worldIn.destroyBlock(pos, true);
		} else {
			spawnFallingStalactite(worldIn, pos);
		}
	}

	/** 1.20: every piece from here down to the tip falls; the tip hurts what it lands on. */
	public static void spawnFallingStalactite(World world, BlockPos pos) {
		BlockPos p = pos;

		for (int i = 0; i < 64; i++) {
			IBlockState s = world.getBlockState(p);

			if (!isStalactite(s)) {
				break;
			}

			EntityFallingBlock fb = new EntityFallingBlock(world, p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D,
					AeroWaterlogging.dry(s));
			fb.fallTime = 1;
			world.setBlockState(p, AeroWaterlogging.isWaterlogged(s) ? Blocks.WATER.getDefaultState()
					: Blocks.AIR.getDefaultState(), 3);

			if (s.getValue(THICKNESS) == Thickness.TIP || s.getValue(THICKNESS) == Thickness.TIP_MERGE) {
				int length = Math.max(1 + pos.getY() - p.getY(), 6);
				fb.setHurtEntities(true);
				fb.aeroFallHurt((float) length, 40);
				world.spawnEntityInWorld(fb);
				break;
			}

			world.spawnEntityInWorld(fb);
			p = p.down();
		}
	}

	/** 1.20: landing on a stalagmite's tip: twice the fall damage, +2 blocks. */
	public void onFallenUpon(World worldIn, BlockPos pos, Entity entityIn, float fallDistance) {
		IBlockState s = worldIn.getBlockState(pos);

		if (isStalagmite(s) && s.getValue(THICKNESS) == Thickness.TIP && entityIn instanceof EntityLivingBase) {
			int damage = MathHelper.ceil((fallDistance + 2.0F - 3.0F) * 2.0F);

			if (damage > 0 && !worldIn.isRemote) {
				entityIn.attackEntityFrom(STALAGMITE, (float) damage);
			}

			entityIn.fallDistance = 0.0F;
		} else {
			super.onFallenUpon(worldIn, pos, entityIn, fallDistance);
		}
	}

	/** A trident (1.20) breaks it; called by the trident when it hits a block. */
	public static void onTridentHit(World world, BlockPos pos) {
		if (!world.isRemote && world.getBlockState(pos).getBlock() instanceof BlockPointedDripstone) {
			world.destroyBlock(pos, true);
		}
	}

	// ---------------------------------------------------------------- dripping and growing

	/** The dripstone block a stalactite hangs from (within 11 blocks up), or null. */
	@Nullable
	private static BlockPos root(IBlockAccess world, BlockPos pos) {
		BlockPos p = pos;

		for (int i = 0; i < MAX_SEARCH; i++) {
			p = p.up();
			IBlockState s = world.getBlockState(p);

			if (s.getBlock() == AeroBlocks11b.DRIPSTONE_BLOCK) {
				return p;
			}

			if (!isStalactite(s)) {
				return null;
			}
		}

		return null;
	}

	/** 0 nothing, 1 water, 2 lava: the source above the dripstone block a stalactite hangs from. */
	public static int fluidAbove(IBlockAccess world, BlockPos pos) {
		BlockPos r = root(world, pos);

		if (r == null) {
			return 0;
		}

		IBlockState s = world.getBlockState(r.up());

		if (AeroWaterlogging.isWaterSource(s) || s.getBlock() == AeroMangroveBlocks.MUD) {
			return 1;
		}

		if (s.getMaterial() == Material.LAVA && s.getBlock() instanceof BlockLiquid
				&& s.getValue(BlockLiquid.LEVEL).intValue() == 0) {
			return 2;
		}

		return 0;
	}

	/** The tip of the stalactite this piece belongs to (within 11 blocks down), or null. */
	@Nullable
	public static BlockPos findTip(IBlockAccess world, BlockPos pos) {
		BlockPos p = pos;

		for (int i = 0; i < MAX_SEARCH; i++) {
			IBlockState s = world.getBlockState(p);

			if (!isStalactite(s)) {
				return null;
			}

			Thickness t = s.getValue(THICKNESS);

			if (t == Thickness.TIP || t == Thickness.TIP_MERGE) {
				return p;
			}

			p = p.down();
		}

		return null;
	}

	/** 1.20's isStalactiteStartPos: the top piece of a stalactite. */
	private static boolean isStart(World world, BlockPos pos, IBlockState state) {
		return isStalactite(state) && !(world.getBlockState(pos.up()).getBlock() instanceof BlockPointedDripstone);
	}

	public void randomTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom random) {
		this.maybeTransferFluid(worldIn, pos, state, random.nextFloat());

		if (random.nextFloat() < 0.011377778F && isStart(worldIn, pos, state)) {
			grow(worldIn, pos, state, random);
		}
	}

	/** 1.20: a stalactite under water drips into a cauldron below it (lava: less often). */
	private void maybeTransferFluid(World world, BlockPos pos, IBlockState state, float chance) {
		if (chance > 0.17578125F || !isStart(world, pos, state)) {
			return;
		}

		int fluid = fluidAbove(world, pos);

		if (fluid == 0 || chance >= (fluid == 1 ? 0.17578125F : 0.05859375F)) {
			return;
		}

		if (fluid == 1 && world.provider.doesWaterVaporize()) {
			return;
		}

		BlockPos tip = findTip(world, pos);

		if (tip == null) {
			return;
		}

		// 1.20: water through dripstone dries the mud above it into clay
		BlockPos r = root(world, pos);

		if (fluid == 1 && r != null && world.getBlockState(r.up()).getBlock() == AeroMangroveBlocks.MUD) {
			world.setBlockState(r.up(), Blocks.CLAY.getDefaultState(), 3);
			return;
		}

		BlockPos cauldron = findCauldron(world, tip, fluid);

		if (cauldron != null) {
			world.scheduleUpdate(cauldron, world.getBlockState(cauldron).getBlock(), 50 + tip.getY() - cauldron.getY());
		}
	}

	/** The cauldron below a tip (within 11 blocks, through air) that this fluid can go into. */
	@Nullable
	private static BlockPos findCauldron(World world, BlockPos tip, int fluid) {
		BlockPos p = tip;

		for (int i = 0; i < MAX_SEARCH; i++) {
			p = p.down();
			IBlockState s = world.getBlockState(p);

			if (AeroCauldrons.canReceiveDrip(s, fluid)) {
				return p;
			}

			if (!world.isAirBlock(p)) {
				return null;
			}
		}

		return null;
	}

	/** For a cauldron's scheduled tick: the fluid a stalactite tip above it (within 11 blocks) drips, 0 none. */
	public static int dripAboveCauldron(World world, BlockPos cauldron) {
		BlockPos p = cauldron;

		for (int i = 0; i < MAX_SEARCH; i++) {
			p = p.up();
			IBlockState s = world.getBlockState(p);

			if (isStalactite(s)) {
				Thickness t = s.getValue(THICKNESS);

				if (t != Thickness.TIP) {
					return 0;
				}

				BlockPos top = p;

				while (isStalactite(world.getBlockState(top.up()))) {
					top = top.up();
				}

				int f = fluidAbove(world, top);
				return f == 1 && world.provider.doesWaterVaporize() ? 0 : f;
			}

			if (!world.isAirBlock(p)) {
				return 0;
			}
		}

		return 0;
	}

	/** 1.20's growStalactiteOrStalagmiteIfPossible. */
	private static void grow(World world, BlockPos start, IBlockState state, EaglercraftRandom random) {
		IBlockState above = world.getBlockState(start.up(1));
		IBlockState above2 = world.getBlockState(start.up(2));

		if (above.getBlock() != AeroBlocks11b.DRIPSTONE_BLOCK || !AeroWaterlogging.isWaterSource(above2)) {
			return;
		}

		BlockPos tip = findTip(world, start);

		if (tip == null || start.getY() - tip.getY() + 1 >= MAX_GROWTH_LENGTH) {
			return;
		}

		IBlockState t = world.getBlockState(tip);

		if (t.getValue(THICKNESS) != Thickness.TIP || AeroWaterlogging.isWaterlogged(t)) {
			return;
		}

		BlockPos below = tip.down();

		if (random.nextBoolean() ? growStalagmiteBelow(world, tip) : false) {
			return;
		}

		if (world.isAirBlock(below)) {
			growTip(world, below, EnumFacing.DOWN);
		} else if (isStalagmite(world.getBlockState(below)) && world.getBlockState(below).getValue(THICKNESS) == Thickness.TIP) {
			// meet the stalagmite below: both become merged tips
			growTip(world, below, EnumFacing.DOWN);
		}
	}

	private static boolean growStalagmiteBelow(World world, BlockPos tip) {
		BlockPos p = tip;

		for (int i = 0; i < MAX_STALAGMITE_SEARCH; i++) {
			p = p.down();
			IBlockState s = world.getBlockState(p);

			if (s.getMaterial() == Material.WATER || s.getMaterial() == Material.LAVA) {
				return false;
			}

			if (isStalagmite(s) && s.getValue(THICKNESS) == Thickness.TIP) {
				if (world.isAirBlock(p.up())) {
					growTip(world, p.up(), EnumFacing.UP);
				}

				return true;
			}

			if (s.func_193401_d(world, p, EnumFacing.UP) == BlockFaceShape.SOLID) {
				if (world.isAirBlock(p.up())) {
					growTip(world, p.up(), EnumFacing.UP);
				}

				return true;
			}

			if (!world.isAirBlock(p)) {
				return false;
			}
		}

		return false;
	}

	private static void growTip(World world, BlockPos pos, EnumFacing dir) {
		IBlockState there = world.getBlockState(pos);

		if (isDripstone(there, dir.getOpposite())) {
			// two tips meet
			world.setBlockState(pos, there.withProperty(THICKNESS, Thickness.TIP_MERGE), 3);
			BlockPos other = pos.offset(dir.getOpposite());
			IBlockState o = world.getBlockState(other);

			if (o.getBlock() instanceof BlockPointedDripstone) {
				world.setBlockState(other, o.withProperty(THICKNESS, Thickness.TIP_MERGE), 3);
			}

			return;
		}

		IBlockState s = AeroBlocks11b.POINTED_DRIPSTONE.getDefaultState().withProperty(VERTICAL_DIRECTION, dir)
				.withProperty(THICKNESS, thickness(world, pos, dir, true));
		world.setBlockState(pos, s, 3);
		// the pieces behind it get thicker
		BlockPos p = pos.offset(dir.getOpposite());

		for (int i = 0; i < MAX_SEARCH; i++) {
			IBlockState b = world.getBlockState(p);

			if (!isDripstone(b, dir)) {
				break;
			}

			Thickness t = thickness(world, p, dir, b.getValue(THICKNESS) == Thickness.TIP_MERGE);

			if (t != b.getValue(THICKNESS)) {
				world.setBlockState(p, b.withProperty(THICKNESS, t), 2);
			}

			p = p.offset(dir.getOpposite());
		}
	}

	/** 1.20: drips from a stalactite's tip (water or lava from above; now and then water anyway). */
	public void randomDisplayTick(IBlockState state, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (!isStalactite(state) || state.getValue(THICKNESS) != Thickness.TIP || AeroWaterlogging.isWaterlogged(state)) {
			return;
		}

		float f = rand.nextFloat();

		if (f > 0.12F) {
			return;
		}

		BlockPos top = pos;

		while (isStalactite(worldIn.getBlockState(top.up()))) {
			top = top.up();
		}

		int fluid = fluidAbove(worldIn, top);

		if (fluid == 0 && f >= 0.02F) {
			return;
		}

		if (fluid == 0) {
			fluid = worldIn.provider.doesWaterVaporize() ? 2 : 1;
		}

		Vec3d o = state.func_191059_e(worldIn, pos);
		worldIn.spawnParticle(fluid == 2 ? EnumParticleTypes.DRIPPING_DRIPSTONE_LAVA
				: EnumParticleTypes.DRIPPING_DRIPSTONE_WATER, pos.getX() + 0.5D + o.xCoord,
				pos.getY() + 1.0D - 0.6875D - 0.0625D, pos.getZ() + 0.5D + o.zCoord, 0.0D, 0.0D, 0.0D);
	}
}
