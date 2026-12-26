package net.aeroclient.buildplan;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

import net.aeroclient.AeroClient;
import net.aeroclient.event.Render3DEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.event.WorldLoadEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.toast.Toasts;
import net.aeroclient.world.HostWorld;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;

/**
 * Build Plans: save a build (mark two corners, Save), then place it anywhere as a see-through ghost and build along
 * with it. Blocks still to place glow in their color, wrong ones glow red, and it counts how much is done. Send a plan
 * to your party and they see it in the same spot. It never places a block for you, and it only works in your own
 * worlds and friends' hosted worlds (not on public servers), so it's fair.
 */
public class BuildPlansModule extends Module {

	private static final String FOLDER = "aeroclient/plans";
	private static BuildPlansModule instance;

	private final NumberSetting range = add(new NumberSetting("Show Within", "Show ghost blocks this many blocks around you.", 32, 8, 64, 4));
	private final NumberSetting opacity = add(new NumberSetting("Ghost Opacity", "How see-through the ghost blocks are (%).", 40, 10, 80, 5));
	private final KeybindSetting openKey = add(new KeybindSetting("Open Key", "Opens Build Plans.", 0));
	private final ButtonSetting openButton = add(new ButtonSetting("Open Build Plans", "Save, place and share builds.",
			() -> open()));

	/** The two corners being marked (null until marked). */
	public BlockPos corner1, corner2;
	/** The plan showing as a ghost, where, and turned how. */
	public BuildPlan placed;
	public BlockPos origin;
	public int turn;
	// what's left to build near you (worked out a few times a second, drawn every frame)
	private final List<long[]> todo = new ArrayList<>();
	private int done, total, wrong;
	private int ticks;

	public BuildPlansModule() {
		super("Build Plans", "Save a build and follow its see-through ghost (your own worlds).", Category.UTILITY, 0);
		instance = this;
		listen(TickEvent.class, e -> tick());
		listen(Render3DEvent.class, e -> draw(e.getPartialTicks()));
		listen(WorldLoadEvent.class, e -> {
			this.corner1 = this.corner2 = null;
			this.todo.clear();
		});
		listen(net.aeroclient.event.KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.openKey.getKey() && this.mc.currentScreen == null) {
				open();
			}
		});
	}

	public static BuildPlansModule get() {
		return instance;
	}

	private static void open() {
		Minecraft mc = Minecraft.getMinecraft();
		mc.displayGuiScreen(new AeroBuildPlansScreen(mc.currentScreen));
	}

	/** Build plans work in your own worlds and in friends' hosted worlds only (never on public servers). */
	public static boolean allowed() {
		return HostWorld.inOwnWorld() || HostWorld.inFriendsWorld();
	}

	public static String notAllowed() {
		return "Build Plans work in your own worlds and friends' hosted worlds.";
	}

	// ---------------- marking and saving ----------------

	/** The block you're looking at (or the one at your feet). */
	public BlockPos lookedAt() {
		RayTraceResult r = this.mc.objectMouseOver;
		if (r != null && r.typeOfHit == RayTraceResult.Type.BLOCK && r.getBlockPos() != null) {
			return r.getBlockPos();
		}
		return new BlockPos(this.mc.player.posX, this.mc.player.posY - 0.5D, this.mc.player.posZ);
	}

	public void markCorner(int which) {
		if (!allowed()) {
			Toasts.info("Build Plans", notAllowed());
			return;
		}
		if (!isEnabled()) {
			setEnabled(true);
		}
		BlockPos p = lookedAt();
		if (which == 1) {
			this.corner1 = p;
		} else {
			this.corner2 = p;
		}
		Toasts.info("Corner " + which + " marked", p.getX() + ", " + p.getY() + ", " + p.getZ());
	}

	/** Saves the marked box as a plan; returns its name or null. */
	public String saveMarked() {
		if (!allowed()) {
			Toasts.info("Build Plans", notAllowed());
			return null;
		}
		if (this.corner1 == null || this.corner2 == null) {
			Toasts.info("Mark both corners first", "Look at a corner of your build and tap Corner 1, then the opposite one for Corner 2.");
			return null;
		}
		String name = newName();
		BuildPlan p = BuildPlan.capture(this.mc.world, this.corner1, this.corner2, name);
		if (p == null) {
			Toasts.error("Couldn't save that", "The box is empty, or bigger than " + BuildPlan.MAX_SIDE + " blocks on a side.");
			return null;
		}
		if (!store(p)) {
			return null;
		}
		Toasts.success("Plan saved", name + " (" + p.blockCount() + " blocks)");
		return name;
	}

	private static String newName() {
		Calendar c = Calendar.getInstance();
		c.setTimeInMillis(System.currentTimeMillis());
		int m = c.get(Calendar.MINUTE);
		return "Build " + (c.get(Calendar.MONTH) + 1) + "-" + c.get(Calendar.DAY_OF_MONTH) + " " + c.get(Calendar.HOUR_OF_DAY) + "."
				+ (m < 10 ? "0" : "") + m;
	}

	private static String file(String name) {
		return name.replaceAll("[\\\\/:*?\"<>|]", "_") + ".plan";
	}

	/** Keeps a plan in the browser (a new name if one with that name exists). */
	public static boolean store(BuildPlan p) {
		try {
			String base = p.name;
			for (int i = 2; new VFile2(FOLDER, file(p.name)).exists(); i++) {
				p.name = base + " (" + i + ")";
			}
			new VFile2(FOLDER, file(p.name)).setAllBytes(p.toBytes());
			return true;
		} catch (Throwable t) {
			Toasts.error("Couldn't save the plan", "The browser's storage may be full.");
			return false;
		}
	}

	/** Your saved plans' names. */
	public static List<String> list() {
		List<String> out = new ArrayList<>();
		try {
			for (String path : new VFile2(FOLDER).listFilenames(false)) {
				String n = VFile2.getNameFromPath(path);
				if (n.endsWith(".plan")) {
					out.add(n.substring(0, n.length() - 5));
				}
			}
		} catch (Throwable t) {
			AeroClient.LOGGER.error("Couldn't list plans");
		}
		Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	public static BuildPlan load(String name) {
		try {
			byte[] b = new VFile2(FOLDER, file(name)).getAllBytes();
			return b == null ? null : BuildPlan.fromBytes(b);
		} catch (Throwable t) {
			return null;
		}
	}

	public static void delete(String name) {
		try {
			new VFile2(FOLDER, file(name)).delete();
		} catch (Throwable t) {
			// already gone
		}
		BuildPlansModule m = instance;
		if (m != null && m.placed != null && m.placed.name.equals(name)) {
			m.clearPlaced();
		}
	}

	// ---------------- placing ----------------

	/** Shows a plan as a ghost with its corner at a spot (at its saved spot when atSaved and it has one). */
	public void place(BuildPlan p, boolean atSaved) {
		if (!allowed()) {
			Toasts.info("Build Plans", notAllowed());
			return;
		}
		if (!isEnabled()) {
			setEnabled(true);
		}
		this.placed = p;
		if (atSaved && p.at != null) {
			this.origin = new BlockPos(p.at[0], p.at[1], p.at[2]);
			this.turn = p.turn;
		} else {
			this.origin = lookedAt().up();
			this.turn = 0;
		}
		this.ticks = 100; // (work out what's left now)
	}

	public void turn() {
		this.turn = (this.turn + 1) & 3;
		this.ticks = 100;
	}

	public void nudge(int dx, int dy, int dz) {
		if (this.origin != null) {
			this.origin = this.origin.add(dx, dy, dz);
			this.ticks = 100;
		}
	}

	public void clearPlaced() {
		this.placed = null;
		this.origin = null;
		this.todo.clear();
		this.done = this.total = this.wrong = 0;
	}

	/** {done, total, wrong} of the placed plan near you. */
	public int[] progress() {
		return new int[] { this.done, this.total, this.wrong };
	}

	/** The plan as placed (spot and turn included), to send to the party. */
	public BuildPlan placedForSending() {
		if (this.placed == null) {
			return null;
		}
		BuildPlan copy = BuildPlan.fromBytes(this.placed.toBytes());
		if (copy != null && this.origin != null) {
			copy.at = new int[] { this.origin.getX(), this.origin.getY(), this.origin.getZ() };
			copy.turn = this.turn;
		}
		return copy;
	}

	// ---------------- working out what's left, and drawing it ----------------

	private void tick() {
		if (this.mc.world == null || this.mc.player == null) {
			return;
		}
		if (this.placed == null || this.origin == null) {
			return;
		}
		if (!allowed()) {
			this.todo.clear(); // (left your world: nothing shows)
			return;
		}
		if (++this.ticks < 10) {
			return; // (twice a second is plenty, and easy on phones)
		}
		this.ticks = 0;
		this.todo.clear();
		int done = 0, total = 0, wrong = 0;
		double r = this.range.get(), r2 = r * r;
		double px = this.mc.player.posX, py = this.mc.player.posY, pz = this.mc.player.posZ;
		BuildPlan p = this.placed;
		for (int y = 0; y < p.sy; y++) {
			for (int z = 0; z < p.sz; z++) {
				for (int x = 0; x < p.sx; x++) {
					int v = p.cells[p.index(x, y, z)];
					if (v == 0) {
						continue;
					}
					total++;
					BlockPos w = BuildPlan.worldPos(p, this.origin, this.turn, x, y, z);
					IBlockState want = BuildPlan.turned(Block.getStateById(v - 1), this.turn);
					IBlockState have = this.mc.world.getBlockState(w);
					if (have.getBlock() == want.getBlock() && (have == want || Block.getStateId(have) == Block.getStateId(want)
							|| have.getBlock().getMetaFromState(have) == want.getBlock().getMetaFromState(want))) {
						done++;
						continue;
					}
					boolean bad = have.getBlock() != Blocks.AIR && !have.getMaterial().isReplaceable();
					if (bad) {
						wrong++;
					}
					double dx = w.getX() + 0.5D - px, dy = w.getY() + 0.5D - py, dz = w.getZ() + 0.5D - pz;
					if (dx * dx + dy * dy + dz * dz <= r2 && this.todo.size() < 6000) {
						int color = bad ? 0xFF4040 : want.getMapColor(this.mc.world, w).colorValue;
						this.todo.add(new long[] { w.toLong(), color, bad ? 1 : 0 });
					}
				}
			}
		}
		this.done = done;
		this.total = total;
		this.wrong = wrong;
	}

	private void draw(float pt) {
		boolean marking = this.corner1 != null || this.corner2 != null;
		if (this.mc.world == null || (!marking && this.todo.isEmpty()) || !allowed()) {
			return;
		}
		RenderManager rm = this.mc.getRenderManager();
		Tessellator t = Tessellator.getInstance();
		WorldRenderer wr = t.getBuffer();
		GlStateManager.disableLighting();
		GlStateManager.disableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.depthMask(false);
		if (!this.todo.isEmpty()) {
			float alpha = this.opacity.getInt() / 100.0F;
			wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
			for (long[] e : this.todo) {
				BlockPos b = BlockPos.fromLong(e[0]);
				int c = (int) e[1];
				float r = ((c >> 16) & 255) / 255.0F, g = ((c >> 8) & 255) / 255.0F, bl = (c & 255) / 255.0F;
				float a = e[2] == 1 ? Math.min(0.85F, alpha + 0.15F) : alpha;
				cube(wr, b.getX() - rm.viewerPosX + 0.04D, b.getY() - rm.viewerPosY + 0.04D, b.getZ() - rm.viewerPosZ + 0.04D, 0.92D, r, g, bl, a);
			}
			t.draw();
		}
		if (marking) { // the box being marked
			BlockPos a = this.corner1 != null ? this.corner1 : this.corner2, b = this.corner2 != null ? this.corner2 : a;
			double x0 = Math.min(a.getX(), b.getX()) - rm.viewerPosX, y0 = Math.min(a.getY(), b.getY()) - rm.viewerPosY,
					z0 = Math.min(a.getZ(), b.getZ()) - rm.viewerPosZ;
			double x1 = Math.max(a.getX(), b.getX()) + 1 - rm.viewerPosX, y1 = Math.max(a.getY(), b.getY()) + 1 - rm.viewerPosY,
					z1 = Math.max(a.getZ(), b.getZ()) + 1 - rm.viewerPosZ;
			net.lax1dude.eaglercraft.opengl.EaglercraftGPU.glLineWidth(2.0F);
			wr.begin(1, DefaultVertexFormats.POSITION_COLOR);
			double[][] edges = { { x0, y0, z0, x1, y0, z0 }, { x0, y0, z1, x1, y0, z1 }, { x0, y1, z0, x1, y1, z0 }, { x0, y1, z1, x1, y1, z1 },
					{ x0, y0, z0, x0, y1, z0 }, { x1, y0, z0, x1, y1, z0 }, { x0, y0, z1, x0, y1, z1 }, { x1, y0, z1, x1, y1, z1 },
					{ x0, y0, z0, x0, y0, z1 }, { x1, y0, z0, x1, y0, z1 }, { x0, y1, z0, x0, y1, z1 }, { x1, y1, z0, x1, y1, z1 } };
			for (double[] e : edges) {
				wr.pos(e[0], e[1], e[2]).color(0.22F, 0.74F, 0.97F, 1.0F).endVertex();
				wr.pos(e[3], e[4], e[5]).color(0.22F, 0.74F, 0.97F, 1.0F).endVertex();
			}
			t.draw();
		}
		GlStateManager.depthMask(true);
		GlStateManager.disableBlend();
		GlStateManager.enableTexture2D();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** A see-through block: six faces, the top brightest and the sides a little darker, like a real block. */
	private static void cube(WorldRenderer wr, double x, double y, double z, double s, float r, float g, float b, float a) {
		float[] shade = { 1.0F, 0.6F, 0.8F, 0.8F, 0.7F, 0.7F };
		double x1 = x + s, y1 = y + s, z1 = z + s;
		double[][] faces = { { x, y1, z, x, y1, z1, x1, y1, z1, x1, y1, z }, { x, y, z, x1, y, z, x1, y, z1, x, y, z1 },
				{ x, y, z, x, y1, z, x1, y1, z, x1, y, z }, { x, y, z1, x1, y, z1, x1, y1, z1, x, y1, z1 },
				{ x, y, z, x, y, z1, x, y1, z1, x, y1, z }, { x1, y, z, x1, y1, z, x1, y1, z1, x1, y, z1 } };
		for (int f = 0; f < 6; f++) {
			double[] q = faces[f];
			float k = shade[f];
			for (int i = 0; i < 4; i++) {
				wr.pos(q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).color(r * k, g * k, b * k, a).endVertex();
			}
		}
	}

	/** Self-test: how many ghost blocks are showing near you. */
	public int ghostCount() {
		return this.todo.size();
	}
}
