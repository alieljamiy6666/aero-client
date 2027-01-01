package net.minecraft.world.gen.structure;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): nether fossils, the bone block skeletons of the
 * soul sand valleys. The 14 shapes come from 1.20.1's
 * data/minecraft/structures/nether_fossils/fossil_1..14.nbt (only their bone
 * blocks: 1.20 ignores the air), written as "xyz" + axis for each block. Like
 * 1.20's NetherFossilStructure, a fossil sits on (and one block into) the first
 * floor found going down from a random height between y 32 and y 125.
 */
public class NetherFossils {
	private static final String[] FOSSILS = { "000y 002y 004y 300y 302y 010y 012y 310y 020y 130x",
			"004x 102x 104x 200z 201z 202z 203z 204z 304x 404x",
			"000y 001y 010y 020y 130x 230x",
			"000y 200y 010y 210y 020y 130x",
			"000y 010y 020y 030y 140x",
			"002y 004y 200y 400y 602y 604y 012y 014y 410y 612y 614y 022y 024y 420y 622y 032y 034y 632y 142x 242x 342x",
			"002y 004y 100y 012y 014y 110y 022y 024y 120y 032y 034y 130y 044y 240x 340x 154x 254x 354x",
			"200y 210y 220y 230y 040x 140x",
			"000y 002y 004y 010y 012y 014y 020y 022y 124x 224x 030y 132x 232x 140x 240x",
			"200y 210y 220y 230y 240y 250y 060x 160x",
			"000y 003y 006y 400y 403y 406y 010y 013y 016y 410y 413y 416y 020y 023y 126x 326x 420y 423y 030y 133x 333x 430y 140x 340x",
			"000y 002y 300y 302y 010y 112x 212x 310y 020y 130x 230x",
			"000y 103y 205y 010y 113y 215y 020y 123y 225y 030y 133y 335x 140x 240x 243x 340x 343x",
			"000y 003y 105y 505y 600y 603y 010y 013y 115y 515y 610y 613y 020y 023y 623y 030y 033y 633y 040y 043y 543x 050y 153x 253x 160x 260x" };

	public static boolean place(World w, EaglercraftRandom rand, BlockPos column) {
		int y = 32 + rand.nextInt(94);
		int x = column.getX(), z = column.getZ();

		while (y > 32) {
			IBlockState above = w.getBlockState(new BlockPos(x, y, z));
			--y;
			IBlockState below = w.getBlockState(new BlockPos(x, y, z));

			if (above.getMaterial() == Material.AIR
					&& (below.getBlock() == Blocks.SOUL_SAND || below.func_193401_d(w, new BlockPos(x, y, z), EnumFacing.UP) == net.minecraft.block.state.BlockFaceShape.SOLID)) {
				break;
			}
		}

		if (y <= 32) {
			return false;
		}

		String[] blocks = FOSSILS[rand.nextInt(FOSSILS.length)].split(" ");
		int rot = rand.nextInt(4);

		for (String b : blocks) {
			int bx = b.charAt(0) - '0', by = b.charAt(1) - '0', bz = b.charAt(2) - '0';
			char axis = b.charAt(3);
			int rx = bx, rz = bz;

			for (int i = 0; i < rot; ++i) {
				int t = rx;
				rx = -rz;
				rz = t;
			}

			if ((rot & 1) == 1 && axis != 'y') {
				axis = axis == 'x' ? 'z' : 'x';
			}

			BlockPos p = new BlockPos(x + rx, y + by, z + rz);

			if (p.getY() >= 1 && p.getY() < 127 && w.getBlockState(p).getBlock() != Blocks.BEDROCK) {
				w.setBlockState(p, Blocks.BONE_BLOCK.getDefaultState().withProperty(BlockRotatedPillar.AXIS,
						axis == 'x' ? EnumFacing.Axis.X : axis == 'z' ? EnumFacing.Axis.Z : EnumFacing.Axis.Y), 2);
			}
		}

		return true;
	}
}
