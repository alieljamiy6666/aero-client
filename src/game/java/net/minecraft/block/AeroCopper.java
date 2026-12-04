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
 * stage off. (Waxing needs honeycomb, which 1.12 doesn't have.)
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

	/** Right-click with an axe: scrape one stage off (1.20's AxeItem). */
	static boolean scrape(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand) {
		Block block = state.getBlock();
		ItemStack held = player.getHeldItem(hand);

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
			// 1.20's scrape particles: little copper-colored flakes off every face
			for (EnumFacing face : EnumFacing.values()) {
				for (int i = 0; i < 3; ++i) {
					double x = pos.getX() + 0.5D + face.getFrontOffsetX() * 0.55D
							+ (world.rand.nextDouble() - 0.5D) * (face.getFrontOffsetX() == 0 ? 1.0D : 0.0D);
					double y = pos.getY() + 0.5D + face.getFrontOffsetY() * 0.55D
							+ (world.rand.nextDouble() - 0.5D) * (face.getFrontOffsetY() == 0 ? 1.0D : 0.0D);
					double z = pos.getZ() + 0.5D + face.getFrontOffsetZ() * 0.55D
							+ (world.rand.nextDouble() - 0.5D) * (face.getFrontOffsetZ() == 0 ? 1.0D : 0.0D);
					world.spawnParticle(EnumParticleTypes.REDSTONE, x, y, z, 0.37D, 0.75D, 0.68D, new int[0]);
				}
			}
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
