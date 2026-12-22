package net.aeroclient.gui.lobby;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;

/**
 * The little world behind the party lobby on the main menu (like a Fortnite
 * lobby): a holiday plaza made of real blocks. It isn't a real world (nothing
 * runs in it); it only holds blocks so the game's own block drawing can draw
 * them, with their faces hidden where blocks touch and soft shadows.
 *
 * Players stand around (0, 0, 0), facing +z (the camera). The ground's top is
 * at y = 0.
 */
public final class LobbyWorld implements IBlockAccess {

	private final Map<Long, IBlockState> blocks = new HashMap<>();
	private int minX, minY, minZ, maxX, maxY, maxZ;
	private static final IBlockState AIR = Blocks.AIR.getDefaultState();

	private static long key(int x, int y, int z) {
		return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (z + 512);
	}

	@SuppressWarnings("deprecation")
	private static IBlockState s(Block b, int meta) {
		return b.getStateFromMeta(meta);
	}

	private void set(int x, int y, int z, IBlockState st) {
		this.blocks.put(key(x, y, z), st);
		this.minX = Math.min(this.minX, x);
		this.minY = Math.min(this.minY, y);
		this.minZ = Math.min(this.minZ, z);
		this.maxX = Math.max(this.maxX, x);
		this.maxY = Math.max(this.maxY, y);
		this.maxZ = Math.max(this.maxZ, z);
	}

	private void fill(int x0, int y0, int z0, int x1, int y1, int z1, IBlockState st) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					set(x, y, z, st);
				}
			}
		}
	}

	public int minX() {
		return this.minX;
	}

	public int minY() {
		return this.minY;
	}

	public int minZ() {
		return this.minZ;
	}

	public int maxX() {
		return this.maxX;
	}

	public int maxY() {
		return this.maxY;
	}

	public int maxZ() {
		return this.maxZ;
	}

	public boolean has(int x, int y, int z) {
		return this.blocks.containsKey(key(x, y, z));
	}

	/** Builds the plaza. Same every time (a fixed seed for the flowers). */
	public static LobbyWorld build() {
		LobbyWorld w = new LobbyWorld();
		IBlockState grass = s(Blocks.GRASS, 0), dirt = s(Blocks.DIRT, 0);
		IBlockState sand = s(Blocks.SANDSTONE, 2), stone = s(Blocks.STONEBRICK, 0), cobble = s(Blocks.COBBLESTONE, 0);
		IBlockState orange = s(Blocks.CONCRETE, 1), terracotta = s(Blocks.STAINED_HARDENED_CLAY, 1);
		long seed = 0x5EEDL;

		// the ground: grass where the party stands, a sandy plaza behind
		for (int x = -34; x <= 34; x++) {
			for (int z = -44; z <= 16; z++) {
				w.set(x, -1, z, grass);
				w.set(x, -2, z, dirt);
			}
		}
		int pcz = -18; // the plaza's middle
		for (int x = -26; x <= 26; x++) {
			for (int z = pcz - 22; z <= pcz + 15; z++) {
				double d = Math.sqrt(x * x + (z - pcz) * (z - pcz) * 1.0);
				if (d <= 15.5) {
					IBlockState top = sand;
					if (d <= 3.2) {
						top = orange; // the middle of the plaza
					} else if (d > 4.5 && d <= 5.6) {
						top = stone; // a stone ring
					} else if (d > 8.5 && d <= 9.5 && ((x * 7 + z * 3) & 3) != 0) {
						top = terracotta; // orange patches, like the photo
					}
					w.set(x, -1, z, top);
				}
				if (d > 15.5 && d <= 17.0) {
					w.set(x, -1, z, cobble); // the plaza's edge
					w.set(x, 0, z, stone);
				}
			}
		}
		// a path from the grass to the plaza
		for (int z = pcz + 15; z <= -2; z++) {
			for (int x = -1; x <= 1; x++) {
				w.set(x, -1, z, s(Blocks.GRASS_PATH, 0));
				w.set(x, 0, z, AIR);
			}
		}
		w.blocks.remove(key(-1, 0, pcz + 15));
		w.blocks.remove(key(0, 0, pcz + 15));
		w.blocks.remove(key(1, 0, pcz + 15));

		// flowers and grass on the meadow where the party stands
		int[] flowers = { 0, 1, 2, 3, 6, 7, 8 };
		for (int x = -12; x <= 12; x++) {
			for (int z = -4; z <= 4; z++) {
				seed = seed * 6364136223846793005L + 1442695040888963407L;
				int r = (int) ((seed >>> 33) % 100);
				if (Math.abs(x) <= 6 && z >= -2 && z <= 2) {
					continue; // keep the spot where the players stand clear
				}
				if (r < 9) {
					w.set(x, 0, z, r < 3 ? s(Blocks.YELLOW_FLOWER, 0) : s(Blocks.RED_FLOWER, flowers[r % flowers.length]));
				} else if (r < 22) {
					w.set(x, 0, z, s(Blocks.TALLGRASS, 1));
				}
			}
		}

		// a market stall with a pink and white striped roof (right, behind the party)
		stall(w, 6, -9, 0, 6, 1);
		// more stalls around the plaza (they fade into the distance)
		stall(w, -16, -12, 1, 5, 4);
		stall(w, 14, -26, 0, 5, 5);
		stall(w, -12, -30, 0, 4, 11);

		// a holiday calendar booth: a white roof over red and green boxes
		w.fill(-9, 0, -7, -5, 0, -7, s(Blocks.PLANKS, 5));
		for (int x = -9; x <= -5; x++) {
			for (int y = 1; y <= 2; y++) {
				w.set(x, y, -7, s(Blocks.WOOL, ((x + y) & 1) == 0 ? 14 : 13));
			}
		}
		w.fill(-9, 0, -8, -5, 2, -8, s(Blocks.PLANKS, 5));
		w.set(-10, 0, -7, s(Blocks.DARK_OAK_FENCE, 0));
		w.set(-10, 1, -7, s(Blocks.DARK_OAK_FENCE, 0));
		w.set(-10, 2, -7, s(Blocks.DARK_OAK_FENCE, 0));
		w.set(-4, 0, -7, s(Blocks.DARK_OAK_FENCE, 0));
		w.set(-4, 1, -7, s(Blocks.DARK_OAK_FENCE, 0));
		w.set(-4, 2, -7, s(Blocks.DARK_OAK_FENCE, 0));
		w.fill(-10, 3, -8, -4, 3, -6, s(Blocks.QUARTZ_BLOCK, 0));
		w.fill(-10, 4, -8, -4, 4, -6, s(Blocks.SNOW_LAYER, 1));
		for (int x = -10; x <= -4; x += 2) {
			w.set(x, 2, -6, s(Blocks.GLOWSTONE, 0)); // lights along the roof
		}

		// a small Christmas tree (left), with a gold star
		int tx = -7, tz = -5;
		w.fill(tx, 0, tz, tx, 1, tz, s(Blocks.LOG, 1));
		int[][] layers = { { 1, 1 }, { 2, 1 }, { 3, 1 }, { 4, 0 }, { 5, 0 } };
		for (int[] l : layers) {
			int y = l[0], r = l[1];
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (r == 1 && Math.abs(dx) == 1 && Math.abs(dz) == 1 && y == 3) {
						continue;
					}
					w.set(tx + dx, y, tz + dz, s(Blocks.LEAVES, 1 | 4));
				}
			}
		}
		w.set(tx + 1, 1, tz + 1, s(Blocks.WOOL, 14)); // ornaments
		w.set(tx - 1, 2, tz - 1, s(Blocks.WOOL, 4));
		w.set(tx + 1, 2, tz - 1, s(Blocks.WOOL, 11));
		w.set(tx - 1, 1, tz + 1, s(Blocks.WOOL, 4));
		w.set(tx, 6, tz, s(Blocks.GOLD_BLOCK, 0));
		w.set(tx + 1, 0, tz + 1, s(Blocks.SNOW_LAYER, 1));
		w.set(tx - 1, 0, tz, s(Blocks.SNOW_LAYER, 1));

		// gift boxes
		w.set(-5, 0, -3, s(Blocks.CONCRETE, 4)); // yellow
		w.set(-5, 1, -3, s(Blocks.CARPET, 14));
		w.set(-4, 0, -5, s(Blocks.CONCRETE, 14)); // red
		w.set(-3, 0, -5, s(Blocks.CONCRETE, 14));
		w.set(-4, 1, -5, s(Blocks.CARPET, 4));
		w.set(-3, 1, -5, s(Blocks.CARPET, 4));

		// trees at the far sides
		tree(w, 20, -8, 5);
		tree(w, -22, -6, 6);
		tree(w, 26, -20, 6);
		tree(w, -27, -24, 5);
		return w;
	}

	/** A market stall: posts, a counter with things on it, a striped roof. */
	private static void stall(LobbyWorld w, int x0, int z0, int stripe, int width, int salt) {
		int x1 = x0 + width - 1, z1 = z0 + 2;
		IBlockState post = s(Blocks.SPRUCE_FENCE, 0);
		for (int y = 0; y <= 2; y++) {
			w.set(x0, y, z0, post);
			w.set(x1, y, z0, post);
			w.set(x0, y, z1, post);
			w.set(x1, y, z1, post);
		}
		IBlockState[] goods = { s(Blocks.CRAFTING_TABLE, 0), s(Blocks.FURNACE, 3), s(Blocks.ANVIL, 0), s(Blocks.BOOKSHELF, 0),
				s(Blocks.HAY_BLOCK, 0), s(Blocks.PUMPKIN, 0) };
		for (int x = x0 + 1; x < x1; x++) {
			w.set(x, 0, z0 + 1, goods[Math.floorMod(x + salt, goods.length)]);
		}
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				w.set(x, 3, z, s(Blocks.WOOL, ((x + stripe) & 1) == 0 ? 6 : 0)); // pink and white stripes
			}
		}
	}

	private static void tree(LobbyWorld w, int x, int z, int h) {
		w.fill(x, 0, z, x, h - 1, z, s(Blocks.LOG, 0));
		for (int y = h - 2; y <= h + 1; y++) {
			int r = y >= h ? 1 : 2;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx == 0 && dz == 0 && y < h) {
						continue;
					}
					if (r == 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2) {
						continue;
					}
					w.set(x + dx, y, z + dz, s(Blocks.LEAVES, 4));
				}
			}
		}
	}

	// ---------------- IBlockAccess ----------------

	@Override
	public TileEntity getTileEntity(BlockPos pos) {
		return null;
	}

	@Override
	public int getCombinedLight(BlockPos pos, int lightValue) {
		return 15 << 20 | 15 << 4; // full daylight everywhere
	}

	@Override
	public IBlockState getBlockState(BlockPos pos) {
		IBlockState st = this.blocks.get(key(pos.getX(), pos.getY(), pos.getZ()));
		return st == null ? AIR : st;
	}

	@Override
	public boolean isAirBlock(BlockPos pos) {
		return getBlockState(pos).getMaterial() == Material.AIR;
	}

	@Override
	public Biome getBiome(BlockPos pos) {
		return Biomes.PLAINS;
	}

	@Override
	public int getStrongPower(BlockPos pos, EnumFacing direction) {
		return 0;
	}

	@Override
	public WorldType getWorldType() {
		return WorldType.DEFAULT;
	}

	@Override
	public int getLightFor(EnumSkyBlock type, BlockPos pos) {
		return 15;
	}
}
