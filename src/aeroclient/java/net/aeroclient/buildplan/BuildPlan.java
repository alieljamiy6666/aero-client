package net.aeroclient.buildplan;

import java.nio.charset.StandardCharsets;

import net.lax1dude.eaglercraft.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A saved build: the blocks inside a box (air left out), to show as a see-through ghost you can build along with.
 * Blocks are kept as the game's own block numbers (the same for everyone on 1.12).
 */
public final class BuildPlan {

	/** The biggest box a plan can be, on each side. */
	public static final int MAX_SIDE = 48;

	public String name;
	public final int sx, sy, sz;
	/** Each spot's block number + 1 (0 = nothing to build there), x fastest, then z, then y. */
	final int[] cells;
	/** Where it was saved or placed by whoever made it (so a party sees it in the same spot), or null. */
	public int[] at;
	public int turn;

	BuildPlan(String name, int sx, int sy, int sz) {
		this.name = name;
		this.sx = sx;
		this.sy = sy;
		this.sz = sz;
		this.cells = new int[sx * sy * sz];
	}

	int index(int x, int y, int z) {
		return (y * this.sz + z) * this.sx + x;
	}

	/** The block that goes at (x, y, z) inside the plan, or null for nothing. */
	public IBlockState stateAt(int x, int y, int z) {
		int v = this.cells[index(x, y, z)];
		return v == 0 ? null : Block.getStateById(v - 1);
	}

	/** How many blocks the plan has. */
	public int blockCount() {
		int n = 0;
		for (int v : this.cells) {
			if (v != 0) {
				n++;
			}
		}
		return n;
	}

	/** Copies the blocks between two corners from the world (null if the box is too big or empty). */
	public static BuildPlan capture(World world, BlockPos a, BlockPos b, String name) {
		int x0 = Math.min(a.getX(), b.getX()), y0 = Math.min(a.getY(), b.getY()), z0 = Math.min(a.getZ(), b.getZ());
		int sx = Math.abs(a.getX() - b.getX()) + 1, sy = Math.abs(a.getY() - b.getY()) + 1, sz = Math.abs(a.getZ() - b.getZ()) + 1;
		if (sx > MAX_SIDE || sy > MAX_SIDE || sz > MAX_SIDE) {
			return null;
		}
		BuildPlan p = new BuildPlan(name, sx, sy, sz);
		BlockPos pos = new BlockPos(0, 0, 0); // (the same one, moved along: BlockPos can move here)
		for (int y = 0; y < sy; y++) {
			for (int z = 0; z < sz; z++) {
				for (int x = 0; x < sx; x++) {
					IBlockState s = world.getBlockState(pos.setPos(x0 + x, y0 + y, z0 + z));
					if (s.getBlock() != Blocks.AIR) {
						p.cells[p.index(x, y, z)] = Block.getStateId(s) + 1;
					}
				}
			}
		}
		if (p.blockCount() == 0) {
			return null;
		}
		p.at = new int[] { x0, y0, z0 };
		return p;
	}

	// ---------------- where each block goes in the world ----------------

	/** The world spot for plan spot (x, y, z), placed with its corner at origin and turned (0 to 3 quarter turns). */
	public static BlockPos worldPos(BuildPlan p, BlockPos origin, int turn, int x, int y, int z) {
		int rx, rz;
		switch (turn & 3) {
		case 1:
			rx = p.sz - 1 - z;
			rz = x;
			break;
		case 2:
			rx = p.sx - 1 - x;
			rz = p.sz - 1 - z;
			break;
		case 3:
			rx = z;
			rz = p.sx - 1 - x;
			break;
		default:
			rx = x;
			rz = z;
			break;
		}
		return origin.add(rx, y, rz);
	}

	/** The block turned the same way (stairs, doors...). */
	public static IBlockState turned(IBlockState s, int turn) {
		switch (turn & 3) {
		case 1:
			return s.withRotation(Rotation.CLOCKWISE_90);
		case 2:
			return s.withRotation(Rotation.CLOCKWISE_180);
		case 3:
			return s.withRotation(Rotation.COUNTERCLOCKWISE_90);
		default:
			return s;
		}
	}

	// ---------------- saving ----------------

	public byte[] toBytes() {
		JSONObject j = new JSONObject();
		j.put("v", 1);
		j.put("name", this.name);
		j.put("size", new JSONArray().put(this.sx).put(this.sy).put(this.sz));
		if (this.at != null) {
			j.put("at", new JSONArray().put(this.at[0]).put(this.at[1]).put(this.at[2]));
		}
		j.put("turn", this.turn);
		byte[] raw = new byte[this.cells.length * 2];
		for (int i = 0; i < this.cells.length; i++) {
			raw[i * 2] = (byte) (this.cells[i] >>> 8);
			raw[i * 2 + 1] = (byte) this.cells[i];
		}
		j.put("blocks", new String(Base64.encodeBase64(raw), StandardCharsets.UTF_8));
		return j.toString().getBytes(StandardCharsets.UTF_8);
	}

	/** Reads a plan (null if it isn't one). */
	public static BuildPlan fromBytes(byte[] data) {
		try {
			JSONObject j = new JSONObject(new String(data, StandardCharsets.UTF_8));
			JSONArray size = j.getJSONArray("size");
			int sx = size.getInt(0), sy = size.getInt(1), sz = size.getInt(2);
			if (sx < 1 || sy < 1 || sz < 1 || sx > MAX_SIDE || sy > MAX_SIDE || sz > MAX_SIDE) {
				return null;
			}
			BuildPlan p = new BuildPlan(j.optString("name", "Plan"), sx, sy, sz);
			byte[] raw = Base64.decodeBase64(j.getString("blocks"));
			if (raw.length != p.cells.length * 2) {
				return null;
			}
			for (int i = 0; i < p.cells.length; i++) {
				p.cells[i] = ((raw[i * 2] & 255) << 8) | (raw[i * 2 + 1] & 255);
			}
			JSONArray at = j.optJSONArray("at");
			if (at != null && at.length() == 3) {
				p.at = new int[] { at.getInt(0), at.getInt(1), at.getInt(2) };
			}
			p.turn = j.optInt("turn", 0) & 3;
			return p;
		} catch (Throwable t) {
			return null;
		}
	}
}
