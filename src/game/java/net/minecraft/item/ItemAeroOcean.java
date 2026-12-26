package net.minecraft.item;

import net.minecraft.block.AeroOceanBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAeroOcean;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the items of the ocean blocks that place in a
 * special way: coral fans (on a wall or on the floor) and sea pickles (one
 * more into a block that has fewer than 4).
 */
public final class ItemAeroOcean {
	private ItemAeroOcean() {
	}

	/** 1.20's StandingAndWallBlockItem for coral fans. */
	public static class CoralFan extends ItemBlock {
		private final Block wall;

		public CoralFan(Block floor, Block wall) {
			super(floor);
			this.wall = wall;
		}

		public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
				float hitX, float hitY, float hitZ) {
			IBlockState clicked = world.getBlockState(pos);
			BlockPos at = clicked.getBlock().isReplaceable(world, pos) ? pos : pos.offset(facing);
			ItemStack stack = player.getHeldItem(hand);

			if (facing.getAxis().isHorizontal() && !clicked.getBlock().isReplaceable(world, pos)) {
				IBlockState there = world.getBlockState(at);

				if (stack.func_190926_b() || !player.canPlayerEdit(at, facing, stack)
						|| !(there.getMaterial().isReplaceable() || there.getBlock().isReplaceable(world, at))) {
					return EnumActionResult.FAIL;
				}

				IBlockState wallState = this.wall.getDefaultState().withProperty(BlockAeroOcean.CoralWallFan.FACING, facing);

				if (!((BlockAeroOcean.CoralWallFan) this.wall).canStay(world, at, wallState)) {
					return EnumActionResult.FAIL;
				}

				if (world.setBlockState(at, wallState, 11)) {
					SoundType sound = this.wall.getSoundType();
					world.playSound(player, at, sound.getPlaceSound(), SoundCategory.BLOCKS,
							(sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
					stack.func_190918_g(1);
				}

				return EnumActionResult.SUCCESS;
			}

			return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
		}
	}

	/** Whether {@code s} could stay at {@code p} (1.20's canSurvive, for what bone meal grows under water). */
	private static boolean canSurvive(World world, BlockPos p, IBlockState s) {
		Block b = s.getBlock();

		if (b instanceof BlockAeroOcean.CoralWallFan) {
			return ((BlockAeroOcean.CoralWallFan) b).canStay(world, p, s);
		}

		if (b instanceof BlockAeroOcean.CoralPlant) {
			return ((BlockAeroOcean.CoralPlant) b).canStay(world, p, s);
		}

		return b.canPlaceBlockAt(world, p);
	}

	private static boolean isWaterSource(IBlockState s) {
		return s.getBlock() instanceof net.minecraft.block.BlockLiquid
				&& s.getMaterial() == net.minecraft.block.material.Material.WATER
				&& ((Integer) s.getValue(net.minecraft.block.BlockLiquid.LEVEL)).intValue() == 0;
	}

	/**
	 * 1.20's BoneMealItem.growWaterPlant: bone meal on the floor under water
	 * grows seagrass around (and coral and coral fans in warm oceans).
	 * {@code pos}: the water next to the face clicked.
	 */
	public static boolean growWaterPlant(ItemStack stack, World world, BlockPos pos, EnumFacing side) {
		if (!isWaterSource(world.getBlockState(pos))) {
			return false;
		}

		if (world.isRemote) {
			return true;
		}

		net.lax1dude.eaglercraft.EaglercraftRandom rand = world.rand;

		next: for (int i = 0; i < 128; ++i) {
			BlockPos p = pos;
			IBlockState state = AeroOceanBlocks.SEAGRASS.getDefaultState();

			for (int j = 0; j < i / 16; ++j) {
				p = p.add(rand.nextInt(3) - 1, (rand.nextInt(3) - 1) * rand.nextInt(3) / 2, rand.nextInt(3) - 1);
				IBlockState there = world.getBlockState(p);

				if (there.getCollisionBoundingBox(world, p) == Block.FULL_BLOCK_AABB) {
					continue next;
				}
			}

			if (world.getBiome(p) == net.minecraft.world.biome.AeroOceans.WARM_OCEAN) {
				if (i == 0 && side != null && side.getAxis().isHorizontal()) {
					state = AeroOceanBlocks.CORAL_WALL_FANS[rand.nextInt(5)].getDefaultState()
							.withProperty(BlockAeroOcean.CoralWallFan.FACING, side);
				} else if (rand.nextInt(4) == 0) {
					// (1.20's underwater_bonemeals: seagrass, coral, coral fans, wall fans)
					int k = rand.nextInt(16);
					state = k == 0 ? state
							: k <= 5 ? AeroOceanBlocks.CORALS[k - 1].getDefaultState()
									: k <= 10 ? AeroOceanBlocks.CORAL_FANS[k - 6].getDefaultState()
											: AeroOceanBlocks.CORAL_WALL_FANS[k - 11].getDefaultState();
				}
			}

			if (state.getBlock() instanceof BlockAeroOcean.CoralWallFan) {
				for (int k = 0; !canSurvive(world, p, state) && k < 4; ++k) {
					state = state.withProperty(BlockAeroOcean.CoralWallFan.FACING, EnumFacing.Plane.HORIZONTAL.random(rand));
				}
			}

			if (canSurvive(world, p, state)) {
				IBlockState there = world.getBlockState(p);

				if (isWaterSource(there)) {
					world.setBlockState(p, state, 3);
				} else if (there.getBlock() == AeroOceanBlocks.SEAGRASS && rand.nextInt(10) == 0) {
					AeroOceanBlocks.SEAGRASS.grow(world, rand, p, there);
				}
			}
		}

		stack.func_190918_g(1);
		return true;
	}

	/** Frogspawn: put on still water, like a lily pad (1.20's PlaceOnWaterBlockItem). */
	public static class Frogspawn extends ItemBlock {
		public Frogspawn(Block block) {
			super(block);
		}

		public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
				float hitX, float hitY, float hitZ) {
			return EnumActionResult.PASS;
		}

		public net.minecraft.util.ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
			ItemStack stack = player.getHeldItem(hand);
			net.minecraft.util.math.RayTraceResult hit = this.rayTrace(world, player, true);

			if (hit != null && hit.typeOfHit == net.minecraft.util.math.RayTraceResult.Type.BLOCK) {
				BlockPos water = hit.getBlockPos();
				BlockPos above = water.up();

				if (world.isBlockModifiable(player, water) && player.canPlayerEdit(above, hit.sideHit, stack)
						&& ((net.minecraft.block.BlockMangrove.Frogspawn) this.block).canPlaceBlockAt(world, above)) {
					world.setBlockState(above, this.block.getDefaultState(), 11);
					SoundType sound = this.block.getSoundType();
					world.playSound(player, above, sound.getPlaceSound(), SoundCategory.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F,
							sound.getPitch() * 0.8F);

					if (!player.capabilities.isCreativeMode) {
						stack.func_190918_g(1);
					}

					return new net.minecraft.util.ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
				}
			}

			return new net.minecraft.util.ActionResult<ItemStack>(EnumActionResult.FAIL, stack);
		}
	}

	/** Sea pickles: right-clicking pickles adds one (up to 4). */
	public static class SeaPickle extends ItemBlock {
		public SeaPickle(Block block) {
			super(block);
		}

		/** (1.20: sea pickles with fewer than 4 can be "replaced" by one more) */
		private static boolean addsTo(World world, BlockPos p) {
			IBlockState s = world.getBlockState(p);
			return s.getBlock() == AeroOceanBlocks.SEA_PICKLE
					&& ((Integer) s.getValue(BlockAeroOcean.SeaPickle.PICKLES)).intValue() < 4;
		}

		public boolean canPlaceBlockOnSide(World worldIn, BlockPos pos, EnumFacing side, EntityPlayer player,
				ItemStack stack) {
			return addsTo(worldIn, pos) || addsTo(worldIn, pos.offset(side))
					|| super.canPlaceBlockOnSide(worldIn, pos, side, player, stack);
		}

		public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
				float hitX, float hitY, float hitZ) {
			ItemStack stack = player.getHeldItem(hand);

			for (BlockPos p : new BlockPos[] { pos, pos.offset(facing) }) {
				IBlockState s = world.getBlockState(p);

				if (s.getBlock() == AeroOceanBlocks.SEA_PICKLE
						&& ((Integer) s.getValue(BlockAeroOcean.SeaPickle.PICKLES)).intValue() < 4
						&& player.canPlayerEdit(p, facing, stack)) {
					world.setBlockState(p, s.withProperty(BlockAeroOcean.SeaPickle.PICKLES,
							Integer.valueOf(((Integer) s.getValue(BlockAeroOcean.SeaPickle.PICKLES)).intValue() + 1)), 3);
					SoundType sound = SoundType.SLIME;
					world.playSound(player, p, sound.getPlaceSound(), SoundCategory.BLOCKS,
							(sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);

					stack.func_190918_g(1);
					return EnumActionResult.SUCCESS;
				}
			}

			return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
		}
	}

	/** Turtle eggs: right-clicking eggs (not sneaking) adds one (up to 4). */
	public static class TurtleEgg extends ItemBlock {
		public TurtleEgg(Block block) {
			super(block);
		}

		private static boolean addsTo(World world, BlockPos p, EntityPlayer player) {
			IBlockState s = world.getBlockState(p);
			return !player.isSneaking() && s.getBlock() == AeroOceanBlocks.TURTLE_EGG
					&& net.minecraft.block.BlockTurtleEgg.eggs(s) < 4;
		}

		public boolean canPlaceBlockOnSide(World worldIn, BlockPos pos, EnumFacing side, EntityPlayer player,
				ItemStack stack) {
			return addsTo(worldIn, pos, player) || addsTo(worldIn, pos.offset(side), player)
					|| super.canPlaceBlockOnSide(worldIn, pos, side, player, stack);
		}

		public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
				float hitX, float hitY, float hitZ) {
			ItemStack stack = player.getHeldItem(hand);

			for (BlockPos p : new BlockPos[] { pos, pos.offset(facing) }) {
				IBlockState s = world.getBlockState(p);

				if (addsTo(world, p, player) && player.canPlayerEdit(p, facing, stack)) {
					world.setBlockState(p, s.withProperty(net.minecraft.block.BlockTurtleEgg.EGGS,
							Integer.valueOf(net.minecraft.block.BlockTurtleEgg.eggs(s) + 1)), 3);
					SoundType sound = SoundType.METAL;
					world.playSound(player, p, sound.getPlaceSound(), SoundCategory.BLOCKS,
							(sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
					stack.func_190918_g(1);
					return EnumActionResult.SUCCESS;
				}
			}

			return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
		}
	}
}
