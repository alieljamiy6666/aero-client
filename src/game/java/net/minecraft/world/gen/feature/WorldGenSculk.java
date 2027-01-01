package net.minecraft.world.gen.feature;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.AeroBlocks;
import net.minecraft.block.AeroBlocks11b;
import net.minecraft.block.AeroBlocks11c;
import net.minecraft.block.AeroSculkSpreader;
import net.minecraft.block.AeroWaterlogging;
import net.minecraft.block.Block;
import net.minecraft.block.BlockGlowLichen;
import net.minecraft.block.BlockSculk;
import net.minecraft.block.BlockSculkShrieker;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.AeroCaveBiomes;
import net.minecraft.world.gen.structure.StructureBoundingBox;

/**
 * Aero Client (Minecraft 1.20): the Deep Dark's features, in the caves under
 * the Deep Dark areas (see {@link AeroCaveBiomes}):
 * <ul>
 * <li>sculk patches (1.20's sculk_patch_deep_dark): sculk spread by 1.20's
 * world generation spreader (10 charges of 32) from a spot by the cave wall,
 * with a sculk catalyst in the middle half of the time, and a rare sculk
 * sensor or shrieker (that can summon) grown on it;</li>
 * <li>sculk veins (1.20's sculk_vein): from a spot in the cave, the first
 * stone, deepslate, tuff... wall in a random direction gets a vein, and it
 * spreads once.</li>
 * </ul>
 * 1.12's caves are tunnels, not 1.20's great caverns, so the tries look for the
 * cave walls instead of landing at random.
 */
public final class WorldGenSculk {
	private WorldGenSculk() {
	}

	private static boolean airOrWater(IBlockState s) {
		return s.getMaterial() == Material.AIR || s.getBlock() == Blocks.WATER && AeroWaterlogging.isWaterSource(s);
	}

	private static boolean full(World w, BlockPos p) {
		IBlockState s = w.getBlockState(p);
		return s.isFullCube() && s.getMaterial().blocksMovement();
	}

	/** 1.20's sculk_vein can_be_placed_on. */
	private static boolean veinBase(IBlockState s) {
		Block b = s.getBlock();
		return b == Blocks.STONE || b == AeroBlocks.DEEPSLATE || b == AeroBlocks.TUFF || b == AeroBlocks.CALCITE
				|| b == AeroBlocks11b.DRIPSTONE_BLOCK;
	}

	public static void decorate(World w, EaglercraftRandom rand, int chunkX, int chunkZ) {
		int bx = chunkX * 16 + 8, bz = chunkZ * 16 + 8;

		if (!AeroCaveBiomes.deepDarkArea(w, bx + 8, bz + 8)) {
			return;
		}

		int ground = AeroCaveBiomes.groundHeight(w, bx + 8, bz + 8);
		int top = Math.min(AeroCaveBiomes.DEEP_DARK_TOP, ground - AeroCaveBiomes.DEPTH) - 1;

		if (top < 8) {
			return;
		}

		// (the blocks the generation may change: the 2x2 chunks being decorated)
		StructureBoundingBox area = new StructureBoundingBox(chunkX * 16, 1, chunkZ * 16, chunkX * 16 + 31, 255,
				chunkZ * 16 + 31);
		int patches = 6;

		for (int i = 0; i < patches; ++i) {
			BlockPos p = findCaveSpot(w, rand, bx + rand.nextInt(16), 5 + rand.nextInt(top - 4), bz + rand.nextInt(16), top);

			if (p != null && inDeepDark(w, p)) {
				patch(w, rand, p, area, 0);
			}
		}

		int veins = 40 + rand.nextInt(10);

		for (int i = 0; i < veins; ++i) {
			BlockPos p = new BlockPos(bx + rand.nextInt(16), 5 + rand.nextInt(top - 4), bz + rand.nextInt(16));

			if (airOrWater(w.getBlockState(p)) && inDeepDark(w, p)) {
				vein(w, rand, p);
			}
		}
	}

	private static boolean inDeepDark(World w, BlockPos p) {
		return AeroCaveBiomes.deepDarkArea(w, p.getX(), p.getZ()) && p.getY() < AeroCaveBiomes.DEEP_DARK_TOP
				&& p.getY() < AeroCaveBiomes.groundHeight(w, p.getX(), p.getZ()) - AeroCaveBiomes.DEPTH;
	}

	/** An air (or water) block next to a full block, near (x, y, z), or null. */
	private static BlockPos findCaveSpot(World w, EaglercraftRandom rand, int x, int y, int z, int top) {
		BlockPos p = new BlockPos(x, y, z);

		for (int dy = 0; dy < 12 && p.getY() <= top; ++dy) {
			if (airOrWater(w.getBlockState(p))) {
				// down to the floor
				while (p.getY() > 2 && airOrWater(w.getBlockState(p.down()))) {
					p = p.down();
				}

				return full(w, p.down()) ? p : null;
			}

			p = p.up();
		}

		return null;
	}

	/**
	 * 1.20's SculkPatchFeature at {@code origin}: 10 charges of 32 spread over
	 * the cave (within {@code area}), a catalyst half the time, and
	 * {@code shriekers} shriekers that can summon around it.
	 */
	public static void patch(World w, EaglercraftRandom rand, BlockPos origin, StructureBoundingBox area, int shriekers) {
		IBlockState o = w.getBlockState(origin);
		boolean ok = o.getBlock() instanceof BlockSculk.Vein || o.getBlock() == AeroBlocks11c.SCULK || airOrWater(o);

		if (!ok) {
			return;
		}

		boolean nextToFull = false;

		for (EnumFacing f : EnumFacing.values()) {
			nextToFull |= full(w, origin.offset(f));
		}

		if (!nextToFull) {
			return;
		}

		AeroSculkSpreader s = AeroSculkSpreader.worldGen(area.minX, area.minZ, area.maxX, area.maxZ);

		for (int k = 0; k < 10; ++k) {
			s.addCursors(origin, 32);
		}

		for (int l = 0; l < 64 && !s.isEmpty(); ++l) {
			s.update(w, origin, rand, true);
		}

		s.clear();

		if (rand.nextFloat() <= 0.5F && full(w, origin.down())) {
			w.setBlockState(origin, AeroBlocks11c.SCULK_CATALYST.getDefaultState(), 2);
		}

		for (int i = 0; i < shriekers; ++i) {
			BlockPos p = origin.add(rand.nextInt(5) - 2, 0, rand.nextInt(5) - 2);

			if (area.isVecInside(p) && w.getBlockState(p).getMaterial() == Material.AIR
					&& w.getBlockState(p.down()).func_193401_d(w, p.down(), EnumFacing.UP) == BlockFaceShape.SOLID) {
				w.setBlockState(p, AeroBlocks11c.SCULK_SHRIEKER.getDefaultState().withProperty(BlockSculkShrieker.CAN_SUMMON,
						Boolean.TRUE), 2);
			}
		}
	}

	/** 1.20's MultifaceGrowthFeature for sculk veins (search range 20, spreads once). */
	private static void vein(World w, EaglercraftRandom rand, BlockPos origin) {
		EnumFacing[] dirs = EnumFacing.values().clone();

		for (int i = dirs.length - 1; i > 0; i--) {
			int j = rand.nextInt(i + 1);
			EnumFacing t = dirs[i];
			dirs[i] = dirs[j];
			dirs[j] = t;
		}

		for (EnumFacing d : dirs) {
			BlockPos p = origin;

			for (int i = 0; i < 20; ++i) {
				BlockPos next = p.offset(d);
				IBlockState ns = w.getBlockState(next);

				if (!airOrWater(ns)) {
					if (veinBase(ns) && BlockGlowLichen.canAttach(w, p, d)) {
						IBlockState here = w.getBlockState(p);

						if (BlockSculk.Vein.VEINS[0].canAddFaceTo(w, here, p, d)) {
							w.setBlockState(p, BlockSculk.Vein.VEINS[0].addFaceTo(here, d), 2);
							spreadOnce(w, rand, p, d);
							return;
						}
					}

					break;
				}

				p = next;
			}
		}
	}

	/** One more face nearby (1.20's chance_of_spreading 1: spreadFromRandomFaceTowardRandomDirection). */
	private static void spreadOnce(World w, EaglercraftRandom rand, BlockPos pos, EnumFacing face) {
		EnumFacing dir = EnumFacing.random(rand);

		if (dir.getAxis() == face.getAxis()) {
			return;
		}

		BlockPos[] spots = { pos, pos.offset(dir), pos.offset(dir).offset(face) };
		EnumFacing[] faces = { dir, face, dir.getOpposite() };

		for (int i = 0; i < 3; ++i) {
			IBlockState there = w.getBlockState(spots[i]);

			if (BlockSculk.Vein.VEINS[0].canAddFaceTo(w, there, spots[i], faces[i])
					&& veinBase(w.getBlockState(spots[i].offset(faces[i])))) {
				w.setBlockState(spots[i], BlockSculk.Vein.VEINS[0].addFaceTo(there, faces[i]), 2);
				return;
			}
		}
	}
}
