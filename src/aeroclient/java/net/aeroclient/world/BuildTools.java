package net.aeroclient.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.lax1dude.eaglercraft.sp.ipc.IPCPacket1DAeroCommand;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Mirror;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Creative build tools for your own worlds (singleplayer, or a world you're hosting): two corners make a box; fill
 * it, hollow it out, build walls, clear it or swap one block for another; copy and paste a build; mirror what you
 * place; and undo. They use the world's own commands, run by your world (never on servers), so they only work where
 * you could turn cheats on anyway.
 *
 * Undo remembers the blocks before each change (up to {@link #MAX} blocks a change, the last {@link #UNDO_STEPS}
 * changes). Chest contents aren't brought back.
 */
public final class BuildTools {

	/** The biggest box the tools change at once (like 64 x 16 x 64). */
	public static final int MAX = 65536;
	private static final int PIECE = 32768, UNDO_STEPS = 10, LINE_CHARS = 60000;

	public static final int FILL = 0, HOLLOW = 1, WALLS = 2, CLEAR = 3, REPLACE = 4;
	public static final String[] ACTIONS = { "Fill", "Hollow Box", "Walls", "Clear", "Replace" };

	public static BlockPos corner1, corner2;
	/** Mirror: 0 off, 1 across a line going north-south (x flips), 2 across a line going east-west (z flips). */
	public static int mirror;
	public static int mirrorCenter;
	private static BlockPos copyFrom1, copyFrom2;
	private static final Deque<Snapshot> undo = new ArrayDeque<>();
	private static final List<BlockPos> watch = new ArrayList<>();
	private static final List<IBlockState> watchWas = new ArrayList<>();
	private static int watchTicks, brokeTicks;
	private static final List<BlockPos> brokeAt = new ArrayList<>();

	private static final class Snapshot {
		final int x0, y0, z0, sx, sy, sz;
		final int[] states;
		final String what;

		Snapshot(int x0, int y0, int z0, int sx, int sy, int sz, int[] states, String what) {
			this.x0 = x0;
			this.y0 = y0;
			this.z0 = z0;
			this.sx = sx;
			this.sy = sy;
			this.sz = sz;
			this.states = states;
			this.what = what;
		}
	}

	private BuildTools() {
	}

	/** Why the tools can't be used right now, or null if they can. */
	public static String whyNot() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			return "Join a world first.";
		}
		if (!HostWorld.inOwnWorld()) {
			return "Build Tools only work in your own worlds.";
		}
		return null;
	}

	public static boolean hasBox() {
		return corner1 != null && corner2 != null;
	}

	public static int[] box() {
		return new int[] { Math.min(corner1.getX(), corner2.getX()), Math.min(corner1.getY(), corner2.getY()),
				Math.min(corner1.getZ(), corner2.getZ()), Math.max(corner1.getX(), corner2.getX()),
				Math.max(corner1.getY(), corner2.getY()), Math.max(corner1.getZ(), corner2.getZ()) };
	}

	public static long volume() {
		if (!hasBox()) {
			return 0;
		}
		int[] b = box();
		return (long) (b[3] - b[0] + 1) * (b[4] - b[1] + 1) * (b[5] - b[2] + 1);
	}

	public static String size() {
		if (!hasBox()) {
			return "";
		}
		int[] b = box();
		return (b[3] - b[0] + 1) + " x " + (b[4] - b[1] + 1) + " x " + (b[5] - b[2] + 1) + " = " + volume() + " blocks";
	}

	/** The block the player is holding as "name meta" for commands, or null. */
	public static String held() {
		ItemStack s = Minecraft.getMinecraft().player.getHeldItemMainhand();
		if (s.func_190926_b() || !(s.getItem() instanceof ItemBlock)) {
			return null;
		}
		Block b = ((ItemBlock) s.getItem()).getBlock();
		IBlockState st = b.getStateFromMeta(s.getItem().getMetadata(s.getMetadata()));
		return spec(st);
	}

	public static String heldName() {
		ItemStack s = Minecraft.getMinecraft().player.getHeldItemMainhand();
		return s.func_190926_b() || !(s.getItem() instanceof ItemBlock) ? null : s.getDisplayName();
	}

	private static String spec(IBlockState st) {
		Block b = st.getBlock();
		return Block.REGISTRY.getNameForObject(b) + " " + b.getMetaFromState(st);
	}

	// ------------------------------------------------------------------ changes

	/** Runs one of the box actions. Returns a message to show. */
	public static String run(int action, IBlockState replaceWhat) {
		String no = whyNot();
		if (no != null) {
			return no;
		}
		if (!hasBox()) {
			return "Set both corners first.";
		}
		if (volume() > MAX) {
			return "That box is too big (the most is " + MAX + " blocks).";
		}
		int[] b = box();
		if (b[1] < 0 || b[4] > 255) {
			return "The box has to be between the bottom and the top of the world.";
		}
		if (!loaded(b)) {
			return "Part of the box is too far away. Walk closer.";
		}
		String block = action == CLEAR ? "minecraft:air 0" : held();
		if (block == null) {
			return "Hold the block to build with.";
		}
		if (action == REPLACE && replaceWhat == null) {
			return "Look at the block to replace when you open Build Tools.";
		}
		remember(b, ACTIONS[action]);
		List<String> out = new ArrayList<>();
		int x0 = b[0], y0 = b[1], z0 = b[2], x1 = b[3], y1 = b[4], z1 = b[5];
		switch (action) {
		case FILL:
		case CLEAR:
			fillBox(out, x0, y0, z0, x1, y1, z1, block, "");
			break;
		case REPLACE:
			fillBox(out, x0, y0, z0, x1, y1, z1, block, " replace " + spec(replaceWhat));
			break;
		case HOLLOW:
			if (x1 - x0 >= 2 && y1 - y0 >= 2 && z1 - z0 >= 2) {
				fillBox(out, x0 + 1, y0 + 1, z0 + 1, x1 - 1, y1 - 1, z1 - 1, "minecraft:air 0", "");
			}
			fillBox(out, x0, y0, z0, x1, y0, z1, block, ""); // floor
			fillBox(out, x0, y1, z0, x1, y1, z1, block, ""); // roof
			walls(out, x0, y0, z0, x1, y1, z1, block);
			break;
		case WALLS:
			walls(out, x0, y0, z0, x1, y1, z1, block);
			break;
		default:
			return "";
		}
		send(out);
		return ACTIONS[action] + ": " + size();
	}

	private static void walls(List<String> out, int x0, int y0, int z0, int x1, int y1, int z1, String block) {
		fillBox(out, x0, y0, z0, x1, y1, z0, block, "");
		fillBox(out, x0, y0, z1, x1, y1, z1, block, "");
		fillBox(out, x0, y0, z0, x0, y1, z1, block, "");
		fillBox(out, x1, y0, z0, x1, y1, z1, block, "");
	}

	/** /fill commands for a box, cut into pieces the game allows (32768 blocks each). */
	private static void fillBox(List<String> out, int x0, int y0, int z0, int x1, int y1, int z1, String block, String extra) {
		int sx = x1 - x0 + 1, sz = z1 - z0 + 1;
		int layer = sx * sz;
		if (layer <= PIECE) {
			int per = Math.max(1, PIECE / layer);
			for (int y = y0; y <= y1; y += per) {
				out.add("fill " + x0 + " " + y + " " + z0 + " " + x1 + " " + Math.min(y1, y + per - 1) + " " + z1 + " " + block + extra);
			}
		} else {
			int strip = Math.max(1, PIECE / sz);
			for (int y = y0; y <= y1; y++) {
				for (int x = x0; x <= x1; x += strip) {
					out.add("fill " + x + " " + y + " " + z0 + " " + Math.min(x1, x + strip - 1) + " " + y + " " + z1 + " " + block + extra);
				}
			}
		}
	}

	public static String copy() {
		String no = whyNot();
		if (no != null) {
			return no;
		}
		if (!hasBox()) {
			return "Set both corners first.";
		}
		if (volume() > MAX) {
			return "That box is too big to copy (the most is " + MAX + " blocks).";
		}
		copyFrom1 = corner1;
		copyFrom2 = corner2;
		return "Copied " + size() + ". Stand where it should go and press Paste.";
	}

	public static boolean hasCopy() {
		return copyFrom1 != null;
	}

	/** Pastes the copy with its lowest corner at {@code at}. The original has to still be there. */
	public static String paste(BlockPos at) {
		String no = whyNot();
		if (no != null) {
			return no;
		}
		if (copyFrom1 == null) {
			return "Copy something first.";
		}
		int sx0 = Math.min(copyFrom1.getX(), copyFrom2.getX()), sy0 = Math.min(copyFrom1.getY(), copyFrom2.getY()),
				sz0 = Math.min(copyFrom1.getZ(), copyFrom2.getZ());
		int sx1 = Math.max(copyFrom1.getX(), copyFrom2.getX()), sy1 = Math.max(copyFrom1.getY(), copyFrom2.getY()),
				sz1 = Math.max(copyFrom1.getZ(), copyFrom2.getZ());
		int dx = at.getX() - sx0, dy = at.getY() - sy0, dz = at.getZ() - sz0;
		int[] dest = { sx0 + dx, sy0 + dy, sz0 + dz, sx1 + dx, sy1 + dy, sz1 + dz };
		if (dest[1] < 0 || dest[4] > 255) {
			return "It doesn't fit there (too high or too low).";
		}
		boolean overlap = dest[0] <= sx1 && dest[3] >= sx0 && dest[1] <= sy1 && dest[4] >= sy0 && dest[2] <= sz1 && dest[5] >= sz0;
		if (overlap) {
			return "Paste it somewhere that doesn't touch the original.";
		}
		if (!loaded(dest) || !loaded(new int[] { sx0, sy0, sz0, sx1, sy1, sz1 })) {
			return "The copy or the place to paste is too far away.";
		}
		remember(dest, "Paste");
		List<String> out = new ArrayList<>();
		int sx = sx1 - sx0 + 1, sz = sz1 - sz0 + 1, per = Math.max(1, PIECE / Math.max(1, sx * sz));
		for (int y = sy0; y <= sy1; y += per) {
			int ye = Math.min(sy1, y + per - 1);
			out.add("clone " + sx0 + " " + y + " " + sz0 + " " + sx1 + " " + ye + " " + sz1 + " " + dest[0] + " " + (y + dy) + " " + dest[2]);
		}
		send(out);
		return "Pasted.";
	}

	public static boolean canUndo() {
		return !undo.isEmpty();
	}

	public static String undoName() {
		return undo.isEmpty() ? null : undo.peek().what;
	}

	/** Puts the blocks back the way they were before the last change. */
	public static String undo() {
		String no = whyNot();
		if (no != null) {
			return no;
		}
		Snapshot s = undo.poll();
		if (s == null) {
			return "Nothing to undo.";
		}
		List<String> out = new ArrayList<>();
		for (int y = 0; y < s.sy; y++) {
			for (int z = 0; z < s.sz; z++) {
				int x = 0;
				while (x < s.sx) { // a row of the same block is one /fill
					int id = s.states[(y * s.sz + z) * s.sx + x], e = x;
					while (e + 1 < s.sx && s.states[(y * s.sz + z) * s.sx + e + 1] == id) {
						e++;
					}
					String b = spec(Block.getStateById(id));
					int wx = s.x0 + x, wy = s.y0 + y, wz = s.z0 + z;
					out.add(e == x ? "setblock " + wx + " " + wy + " " + wz + " " + b
							: "fill " + wx + " " + wy + " " + wz + " " + (s.x0 + e) + " " + wy + " " + wz + " " + b);
					x = e + 1;
				}
			}
		}
		send(out);
		return "Undid " + s.what + ".";
	}

	private static void remember(int[] b, String what) {
		World w = Minecraft.getMinecraft().world;
		int sx = b[3] - b[0] + 1, sy = b[4] - b[1] + 1, sz = b[5] - b[2] + 1;
		int[] states = new int[sx * sy * sz];
		for (int y = 0; y < sy; y++) {
			for (int z = 0; z < sz; z++) {
				for (int x = 0; x < sx; x++) {
					states[(y * sz + z) * sx + x] = Block.getStateId(w.getBlockState(new BlockPos(b[0] + x, b[1] + y, b[2] + z)));
				}
			}
		}
		undo.push(new Snapshot(b[0], b[1], b[2], sx, sy, sz, states, what));
		while (undo.size() > UNDO_STEPS) {
			undo.removeLast();
		}
	}

	private static boolean loaded(int[] b) {
		Minecraft mc = Minecraft.getMinecraft();
		for (int cx = b[0] >> 4; cx <= b[3] >> 4; cx++) {
			for (int cz = b[2] >> 4; cz <= b[5] >> 4; cz++) {
				if (mc.world.getChunkProvider().getLoadedChunk(cx, cz) == null) {
					return false;
				}
			}
		}
		return true;
	}

	/** Sends commands to your world in a few big messages; they run as you, in your dimension, without chat spam. */
	private static void send(List<String> cmds) {
		String head = "#as " + Minecraft.getMinecraft().player.getName();
		StringBuilder sb = new StringBuilder(head);
		for (String c : cmds) {
			if (sb.length() + c.length() + 1 > LINE_CHARS) {
				SingleplayerServerController.sendIPCPacket(new IPCPacket1DAeroCommand(sb.toString()));
				sb = new StringBuilder(head);
			}
			sb.append('\n').append(c);
		}
		if (sb.length() > head.length()) {
			SingleplayerServerController.sendIPCPacket(new IPCPacket1DAeroCommand(sb.toString()));
		}
	}

	// ------------------------------------------------------------------ mirror building

	/** The game calls this just before you place a block: the spots that might change are watched for a tick. */
	public static void beforePlace(World w, BlockPos hit, BlockPos side) {
		if (mirror == 0) {
			return;
		}
		watch.clear();
		watchWas.clear();
		watchTicks = 0;
		watch.add(hit);
		watchWas.add(w.getBlockState(hit));
		watch.add(side);
		watchWas.add(w.getBlockState(side));
	}

	/** The game calls this when you break a block. */
	public static void broke(BlockPos pos) {
		if (mirror == 0 || whyNot() != null) {
			return;
		}
		if (brokeAt.isEmpty()) {
			brokeTicks = 0;
		}
		brokeAt.add(pos); // checked in a few ticks, in case the world puts the block back
	}

	private static void tickBroken() {
		if (brokeAt.isEmpty() || ++brokeTicks < 5) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		List<String> out = new ArrayList<>();
		for (BlockPos pos : brokeAt) {
			BlockPos m = mirrored(pos);
			if (mc.world != null && m != null && !m.equals(pos) && mc.world.getBlockState(pos).getBlock() == Blocks.AIR) {
				out.add("setblock " + m.getX() + " " + m.getY() + " " + m.getZ() + " minecraft:air 0");
			}
		}
		brokeAt.clear();
		if (!out.isEmpty() && whyNot() == null) {
			send(out);
		}
	}

	/**
	 * Each tick: copies a just-placed block to the other side of the mirror line. It waits a few ticks first, so a
	 * block the world said no to (it disappears again) isn't copied.
	 */
	public static void tick() {
		tickBroken();
		if (watch.isEmpty() || ++watchTicks < 5) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		List<String> out = new ArrayList<>();
		for (int i = 0; i < watch.size() && mc.world != null; i++) {
			BlockPos p = watch.get(i);
			IBlockState now = mc.world.getBlockState(p);
			Block b = now.getBlock();
			if (now == watchWas.get(i) || b == Blocks.AIR || b instanceof BlockDoor || b instanceof BlockBed
					|| b instanceof BlockDoublePlant) {
				continue; // (two-block things like doors would come out broken)
			}
			BlockPos m = mirrored(p);
			if (m != null && !m.equals(p)) {
				IBlockState flipped = now.withMirror(mirror == 1 ? Mirror.FRONT_BACK : Mirror.LEFT_RIGHT);
				out.add("setblock " + m.getX() + " " + m.getY() + " " + m.getZ() + " " + spec(flipped));
			}
		}
		watch.clear();
		watchWas.clear();
		if (!out.isEmpty() && whyNot() == null) {
			send(out);
		}
	}

	private static BlockPos mirrored(BlockPos p) {
		if (mirror == 1) {
			return new BlockPos(2 * mirrorCenter - p.getX(), p.getY(), p.getZ());
		} else if (mirror == 2) {
			return new BlockPos(p.getX(), p.getY(), 2 * mirrorCenter - p.getZ());
		}
		return null;
	}

	/** Forget everything when you leave the world. */
	public static void reset() {
		corner1 = corner2 = copyFrom1 = copyFrom2 = null;
		mirror = 0;
		undo.clear();
		watch.clear();
		watchWas.clear();
		brokeAt.clear();
	}
}
