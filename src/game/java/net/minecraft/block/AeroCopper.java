package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): copper weathering. Copper blocks, cut copper and
 * its stairs and slabs slowly turn Exposed, then Weathered, then Oxidized
 * (1.20's WeatheringCopper rules: a 5.7% chance per random tick, slowed down by
 * nearby copper that is less weathered). Right-click with an axe to scrape one
 * stage off. Honeycomb waxes copper (it stops weathering); an axe scrapes the
 * wax off again.
 */
public final class AeroCopper {
	/** 1.20's names for the four stages. */
	public static final String[] STAGES = { "", "exposed_", "weathered_", "oxidized_" };

	private AeroCopper() {
	}

	/** A block that weathers. */
	public interface Weathering {
		/** 0 = unaffected, 1 = exposed, 2 = weathered, 3 = oxidized. */
		int weatherLevel();

		/** The next stage (null for oxidized). */
		Block nextStage();

		/** The previous stage, what an axe scrapes it back to (null for unaffected). */
		Block previousStage();
	}

	/** A waxed copper block: never weathers. */
	public interface Waxed {
		/** The same block without wax. */
		Block unwaxed();
	}

	/** unwaxed copper block -> its waxed version. */
	static final java.util.Map<Block, Block> WAXED = new java.util.HashMap<Block, Block>();

	/** The waxed version of a copper block, or null. */
	public static Block waxedOf(Block block) {
		return WAXED.get(block);
	}

	/**
	 * Honeycomb on copper (1.20's HoneycombItem): wax it. Returns true if it was
	 * waxed (the caller uses up one honeycomb).
	 */
	public static boolean wax(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
		Block waxed = waxedOf(state.getBlock());

		if (waxed == null) {
			return false;
		}

		world.playSound(player, pos, AeroSounds.HONEYCOMB_WAX_ON, SoundCategory.BLOCKS, 1.0F, 1.0F);

		if (world.isRemote) {
			waxParticles(world, pos, 1.0D, 0.71D, 0.0D);
		} else {
			world.setBlockState(pos, convert(state.getBlock(), state, waxed), 11);
			net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "husbandry/wax_on"); // (1.20's advancement)
		}

		return true;
	}

	/** 1.20's wax-on / wax-off / scrape particles, little flakes off every face. */
	static void waxParticles(World world, BlockPos pos, double r, double g, double b) {
		for (EnumFacing face : EnumFacing.values()) {
			for (int i = 0; i < 3; ++i) {
				double x = pos.getX() + 0.5D + face.getFrontOffsetX() * 0.55D
						+ (world.rand.nextDouble() - 0.5D) * (face.getFrontOffsetX() == 0 ? 1.0D : 0.0D);
				double y = pos.getY() + 0.5D + face.getFrontOffsetY() * 0.55D
						+ (world.rand.nextDouble() - 0.5D) * (face.getFrontOffsetY() == 0 ? 1.0D : 0.0D);
				double z = pos.getZ() + 0.5D + face.getFrontOffsetZ() * 0.55D
						+ (world.rand.nextDouble() - 0.5D) * (face.getFrontOffsetZ() == 0 ? 1.0D : 0.0D);
				world.spawnParticle(EnumParticleTypes.REDSTONE, x, y, z, r == 0.0D ? 0.0001D : r, g, b, new int[0]);
			}
		}
	}

	/** The same block shape one stage on, keeping facing, half and so on. */
	static IBlockState convert(Block from, IBlockState state, Block to) {
		return to.getStateFromMeta(from.getMetaFromState(state));
	}

	/** 1.20's ChangeOverTimeBlock.onRandomTick + applyChangeOverTime. */
	static void randomTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		Block block = state.getBlock();

		if (world.isRemote || !(block instanceof Weathering) || rand.nextFloat() >= 0.05688889F) {
			return;
		}

		Weathering self = (Weathering) block;

		if (self.nextStage() == null) {
			return;
		}

		int age = self.weatherLevel();
		int same = 0;
		int older = 0;

		for (int dx = -4; dx <= 4; ++dx) {
			for (int dy = -4; dy <= 4; ++dy) {
				for (int dz = -4; dz <= 4; ++dz) {
					int dist = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);

					if (dist == 0 || dist > 4) {
						continue;
					}

					BlockPos p = pos.add(dx, dy, dz);

					if (!world.isBlockLoaded(p)) {
						continue;
					}

					Block other = world.getBlockState(p).getBlock();

					if (other instanceof Weathering) {
						int otherAge = ((Weathering) other).weatherLevel();

						if (otherAge < age) {
							return;
						} else if (otherAge > age) {
							++older;
						} else {
							++same;
						}
					}
				}
			}
		}

		float f = (float) (older + 1) / (float) (older + same + 1);
		float chance = f * f * (age == 0 ? 0.75F : 1.0F);

		if (rand.nextFloat() < chance) {
			world.setBlockState(pos, convert(block, state, self.nextStage()));
		}
	}

	/** Right-click with an axe: scrape the wax off, or one stage of rust (1.20's AxeItem). */
	static boolean scrape(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand) {
		Block block = state.getBlock();
		ItemStack held = player.getHeldItem(hand);

		if (held.getItem() == net.minecraft.item.AeroItems.HONEYCOMB) {
			if (wax(world, pos, state, player)) {
				if (!player.capabilities.isCreativeMode) {
					held.func_190918_g(1);
				}

				return true;
			}

			return false;
		}

		if (block instanceof Waxed && held.getItem() instanceof ItemAxe) {
			if (world.isRemote && net.minecraft.init.AeroClientState.multiplayer) {
				return false;
			}

			world.playSound(player, pos, AeroSounds.AXE_WAX_OFF, SoundCategory.BLOCKS, 1.0F, 1.0F);

			if (world.isRemote) {
				waxParticles(world, pos, 1.0D, 1.0D, 1.0D);
			} else {
				world.setBlockState(pos, convert(block, state, ((Waxed) block).unwaxed()), 11);
				held.damageItem(1, player);
				net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "husbandry/wax_off"); // (1.20's advancement)
			}

			return true;
		}

		if (!(block instanceof Weathering) || !(held.getItem() instanceof ItemAxe)) {
			return false;
		}

		Block previous = ((Weathering) block).previousStage();

		if (previous == null) {
			return false;
		}

		if (world.isRemote && net.minecraft.init.AeroClientState.multiplayer) {
			return false;
		}

		world.playSound(player, pos, AeroSounds.AXE_SCRAPE, SoundCategory.BLOCKS, 1.0F, 1.0F);

		if (world.isRemote) {
			waxParticles(world, pos, 0.37D, 0.75D, 0.68D); // 1.20's scrape particles
		} else {
			world.setBlockState(pos, convert(block, state, previous), 11);
			held.damageItem(1, player);
		}

		return true;
	}

	// ---------------------------------------------------------------- blocks

	/** A full copper block or cut copper. */
	public static class Full extends Block implements Weathering {
		private final int level;
		Block next, previous;

		public Full(int level) {
			super(Material.IRON, color(level));
			this.level = level;
			this.setTickRandomly(level < 3);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		public int weatherLevel() {
			return this.level;
		}

		public Block nextStage() {
			return this.next;
		}

		public Block previousStage() {
			return this.previous;
		}

		public void randomTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom random) {
			AeroCopper.randomTick(worldIn, pos, state, random);
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		}

		public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
				EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
			return scrape(worldIn, pos, state, playerIn, hand);
		}
	}

	/** Cut copper stairs. */
	public static class Stairs extends BlockStairs implements Weathering {
		private final int level;
		Block next, previous;

		public Stairs(IBlockState model, int level) {
			super(model);
			this.level = level;
			this.useNeighborBrightness = true;
			this.setTickRandomly(level < 3);
		}

		public int weatherLevel() {
			return this.level;
		}

		public Block nextStage() {
			return this.next;
		}

		public Block previousStage() {
			return this.previous;
		}

		public void randomTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom random) {
			AeroCopper.randomTick(worldIn, pos, state, random);
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		}

		public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
				EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
			// not the model block's: that would turn the stairs into a full block
			return scrape(worldIn, pos, state, playerIn, hand);
		}
	}

	/** Cut copper slabs (half and double). */
	public abstract static class Slab extends BlockAeroSlab implements Weathering {
		private final int level;
		Block next, previous;

		public Slab(int level) {
			super(Material.IRON, color(level));
			this.level = level;
			this.setTickRandomly(level < 3);
		}

		public int weatherLevel() {
			return this.level;
		}

		public Block nextStage() {
			return this.next;
		}

		public Block previousStage() {
			return this.previous;
		}

		public void randomTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom random) {
			AeroCopper.randomTick(worldIn, pos, state, random);
		}

		public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		}

		public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
				EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
			return scrape(worldIn, pos, state, playerIn, hand);
		}
	}

	public static class HalfSlab extends Slab {
		public HalfSlab(int level) {
			super(level);
		}

		public boolean isDouble() {
			return false;
		}
	}

	public static class DoubleSlab extends Slab {
		public DoubleSlab(int level) {
			super(level);
		}

		public boolean isDouble() {
			return true;
		}
	}

	// ---------------------------------------------------------------- waxed blocks

	/** A waxed copper block or waxed cut copper. */
	public static class WaxedFull extends Block implements Waxed {
		final Block unwaxed;

		public WaxedFull(Full unwaxed) {
			super(Material.IRON, color(unwaxed.weatherLevel()));
			this.unwaxed = unwaxed;
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		public Block unwaxed() {
			return this.unwaxed;
		}

		public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
				EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
			return scrape(worldIn, pos, state, playerIn, hand);
		}
	}

	/** Waxed cut copper stairs. */
	public static class WaxedStairs extends BlockStairs implements Waxed {
		final Block unwaxed;

		public WaxedStairs(IBlockState model, Stairs unwaxed) {
			super(model);
			this.unwaxed = unwaxed;
			this.useNeighborBrightness = true;
		}

		public Block unwaxed() {
			return this.unwaxed;
		}

		public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
				EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
			return scrape(worldIn, pos, state, playerIn, hand);
		}
	}

	/** Waxed cut copper slabs (half and double). */
	public abstract static class WaxedSlab extends BlockAeroSlab implements Waxed {
		Block unwaxed;

		public WaxedSlab(int level) {
			super(Material.IRON, color(level));
		}

		public Block unwaxed() {
			return this.unwaxed;
		}

		public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
				EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
			return scrape(worldIn, pos, state, playerIn, hand);
		}
	}

	public static class WaxedHalfSlab extends WaxedSlab {
		public WaxedHalfSlab(int level) {
			super(level);
		}

		public boolean isDouble() {
			return false;
		}
	}

	public static class WaxedDoubleSlab extends WaxedSlab {
		public WaxedDoubleSlab(int level) {
			super(level);
		}

		public boolean isDouble() {
			return true;
		}
	}

	/**
	 * Lightning hit a lightning rod or copper: 1.20's clearCopperOnLightningStrike.
	 * The block it hit (or the block the rod stands on) loses all its rust, and
	 * a few random walks from there take one stage off the copper they pass.
	 */
	public static void clearOnLightning(World world, BlockPos struck) {
		IBlockState state = world.getBlockState(struck);
		BlockPos origin = struck;

		if (state.getBlock() instanceof BlockLightningRod) {
			origin = struck.offset(((EnumFacing) state.getValue(BlockLightningRod.FACING)).getOpposite());
			state = world.getBlockState(origin);
		}

		if (state.getBlock() instanceof Weathering) {
			Block unaffected = state.getBlock();

			while (unaffected instanceof Weathering && ((Weathering) unaffected).previousStage() != null) {
				unaffected = ((Weathering) unaffected).previousStage();
			}

			world.setBlockState(origin, convert(state.getBlock(), state, unaffected));
		}

		int walks = world.rand.nextInt(3) + 3;

		for (int w = 0; w < walks; ++w) {
			BlockPos at = origin;
			int steps = world.rand.nextInt(8) + 1;

			for (int i = 0; i < steps; ++i) {
				BlockPos next = null;

				for (int tries = 0; tries < 10 && next == null; ++tries) {
					BlockPos p = at.add(world.rand.nextInt(3) - 1, world.rand.nextInt(3) - 1, world.rand.nextInt(3) - 1);

					if (world.getBlockState(p).getBlock() instanceof Weathering) {
						next = p;
					}
				}

				if (next == null) {
					break;
				}

				IBlockState s = world.getBlockState(next);
				Block prev = ((Weathering) s.getBlock()).previousStage();

				if (prev != null) {
					world.setBlockState(next, convert(s.getBlock(), s, prev));
				}

				at = next;
			}
		}
	}

	/** 1.20's map colors: orange, terracotta light gray, warped stem, warped nylium (closest 1.12 ones). */
	static MapColor color(int level) {
		switch (level) {
		case 1:
			return MapColor.field_193569_U;
		case 2:
			return MapColor.CYAN;
		case 3:
			return MapColor.DIAMOND;
		default:
			return MapColor.ADOBE;
		}
	}
}
