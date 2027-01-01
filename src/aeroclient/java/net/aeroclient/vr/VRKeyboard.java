package net.aeroclient.vr;

import net.aeroclient.input.TouchInput;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.internal.PlatformOpenGL;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AeroScreenInput;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * The keyboard in VR: in the Quest app there's no browser window to type in, so a keyboard floats in front of you,
 * a little below the menu, like a desk. It comes up by itself when a text box is in use (chat, signing in, a server's
 * address) and there's a small "Keyboard" tab to open it any time. Point with the laser and pull the trigger to type.
 */
public final class VRKeyboard {

	// keys: a letter or sign types it; these do something else
	private static final String BACK = "\u0001", ENTER = "\u0002", SHIFT = "\u0003", SYMBOLS = "\u0004", SPACE = " ",
			LEFT = "\u0005", RIGHT = "\u0006", HIDE = "\u0007";
	private static final String[][] LETTERS = {
			{ "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", BACK },
			{ "q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "-" },
			{ "a", "s", "d", "f", "g", "h", "j", "k", "l", ENTER },
			{ SHIFT, "z", "x", "c", "v", "b", "n", "m", ",", "." },
			{ SYMBOLS, SPACE, LEFT, RIGHT, HIDE } };
	private static final String[][] SIGNS = {
			{ "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", BACK },
			{ "!", "@", "#", "$", "%", "^", "&", "*", "(", ")", "_" },
			{ "+", "=", "/", "\\", ":", ";", "'", "\"", "?", ENTER },
			{ "<", ">", "[", "]", "{", "}", "|", "~", "`", ",", "." },
			{ SYMBOLS, SPACE, LEFT, RIGHT, HIDE } };
	/** How wide each key is (in key widths); every row adds up to 11. */
	private static float weight(String k, int row) {
		if (k == BACK) {
			return 1.0F;
		}
		if (k == ENTER) {
			return 2.0F;
		}
		if (k == SHIFT) {
			return 2.0F;
		}
		if (k == SYMBOLS || k == HIDE) {
			return 2.0F;
		}
		if (k == SPACE) {
			return 5.0F;
		}
		return 1.0F;
	}

	// the picture (in menu units): the whole keyboard, or the small tab
	static final float UNITS_W = 330.0F, UNITS_H = 118.0F, TAB_W = 84.0F, TAB_H = 18.0F;
	private static final float KEY_H = 20.0F, GAP = 2.0F, PAD = 4.0F;
	// in the room: 60 cm wide, 80 cm in front of you and 48 cm below your eyes, tipped up toward you
	static final float WIDTH = 0.60F, AHEAD = 0.80F, BELOW = 0.48F;

	static final VRBuffer buffer = new VRBuffer();
	private static boolean open, shift, signs;
	private static GuiScreen hiddenOn, openedOn;
	/** This frame: shown at all (the tab or the keys), the keys, and where the laser points (keyboard units). */
	static boolean shown, full;
	private static boolean pointing;
	private static float px, py;
	private static double distance;
	private static String hoverKey;
	private static long heldSince;
	private static String heldKey;
	// where it is in the room
	static double cx, cy, cz;
	static float yaw, pitch;
	static double width, height;
	/** Self-test: what was typed last, and how many keys were pressed. */
	public static String lastTyped = "";
	public static int presses;

	private VRKeyboard() {
	}

	static void reset() {
		open = shift = signs = false;
		hiddenOn = openedOn = null;
		shown = full = pointing = false;
		heldKey = null;
	}

	/** Every VR frame, before the pointer: works out whether it shows and where. */
	static void frame(Minecraft mc) {
		GuiScreen s = mc.currentScreen;
		if (s == null || !VRPanels.menu) {
			shown = full = false;
			open = false;
			hiddenOn = openedOn = null;
			return;
		}
		if (openedOn != s) {
			open = false; // (opened by hand for one menu only)
		}
		if (hiddenOn != null && hiddenOn != s) {
			hiddenOn = null;
		}
		boolean wanted = TouchInput.typingWanted(mc) && hiddenOn != s;
		full = open || wanted;
		shown = true;
		// like a desk in front of you, below the menu, facing you
		yaw = VRPanels.placedYaw();
		double r = Math.toRadians(yaw);
		double hx = VRPanels.placedHeadX(), hy = VRPanels.placedHeadY(), hz = VRPanels.placedHeadZ();
		cx = hx - Math.sin(r) * AHEAD;
		cy = hy - BELOW;
		cz = hz + Math.cos(r) * AHEAD;
		pitch = (float) Math.toDegrees(Math.atan2(BELOW, AHEAD));
		float uw = full ? UNITS_W : TAB_W, uh = full ? UNITS_H : TAB_H;
		width = WIDTH * uw / UNITS_W;
		height = width * uh / uw;
		if (!full) { // (the tab sits where the keyboard's top edge would be)
			double up = WIDTH * UNITS_H / UNITS_W * 0.5D - height * 0.5D;
			double[] f = new double[3], rr = new double[3], u = new double[3];
			VRPanels.basisOf(yaw, pitch, f, rr, u);
			cx += u[0] * up;
			cy += u[1] * up;
			cz += u[2] * up;
		}
	}

	/** Where the laser hits it (or false). */
	static boolean hit(double[] origin, double[] dir) {
		pointing = false;
		hoverKey = null;
		if (!shown) {
			return false;
		}
		double[] out = new double[3];
		if (!VRPanels.hitOf(cx, cy, cz, yaw, pitch, width, height, origin, dir, out)) {
			return false;
		}
		pointing = true;
		px = (float) out[0] * (full ? UNITS_W : TAB_W);
		py = (float) out[1] * (full ? UNITS_H : TAB_H);
		distance = out[2];
		hoverKey = full ? keyAt(px, py) : HIDE;
		return true;
	}

	static boolean pointing() {
		return pointing;
	}

	static void notPointing() {
		pointing = false;
		hoverKey = null;
	}

	static double distance() {
		return distance;
	}

	/** The trigger went down while pointing at the keyboard. */
	static void press(Minecraft mc, GuiScreen s) {
		if (!full) {
			open = true; // (the tab: open the keyboard)
			openedOn = s;
			hiddenOn = null;
			return;
		}
		if (hoverKey == null) {
			return;
		}
		heldKey = hoverKey;
		heldSince = System.currentTimeMillis();
		type(s, hoverKey);
	}

	/** The trigger is held: Backspace and the arrows repeat. */
	static void held(GuiScreen s) {
		if (heldKey == null || heldKey != hoverKey || (heldKey != BACK && heldKey != LEFT && heldKey != RIGHT)) {
			return;
		}
		long t = System.currentTimeMillis() - heldSince;
		if (t > 450L) {
			type(s, heldKey);
			heldSince = System.currentTimeMillis() - 450L + 70L;
		}
	}

	static void released() {
		heldKey = null;
	}

	private static void type(GuiScreen s, String k) {
		presses++;
		if (k == SHIFT) {
			shift = !shift;
		} else if (k == SYMBOLS) {
			signs = !signs;
			shift = false;
		} else if (k == HIDE) {
			open = false;
			hiddenOn = s;
		} else if (k == BACK) {
			AeroScreenInput.key(s, (char) 8, 14);
		} else if (k == ENTER) {
			AeroScreenInput.key(s, (char) 13, 28);
		} else if (k == LEFT) {
			AeroScreenInput.key(s, (char) 0, 203);
		} else if (k == RIGHT) {
			AeroScreenInput.key(s, (char) 0, 205);
		} else {
			String c = shift ? upper(k) : k;
			shift = false;
			lastTyped = c;
			AeroScreenInput.key(s, c.charAt(0), 0);
		}
	}

	private static String upper(String k) {
		if (k.length() == 1 && Character.isLetter(k.charAt(0))) {
			return k.toUpperCase();
		}
		String from = "1234567890-,.", to = "!@#$%^&*()_<>";
		int i = from.indexOf(k);
		return i >= 0 ? String.valueOf(to.charAt(i)) : k;
	}

	private static String[][] rows() {
		return signs ? SIGNS : LETTERS;
	}

	/** The key at a spot (keyboard units), or null. */
	private static String keyAt(float x, float y) {
		String[][] rows = rows();
		for (int r = 0; r < rows.length; r++) {
			float y0 = PAD + r * (KEY_H + GAP);
			if (y < y0 || y >= y0 + KEY_H + GAP) {
				continue;
			}
			float unit = (UNITS_W - PAD * 2) / 11.0F, kx = PAD;
			for (String k : rows[r]) {
				float w = weight(k, r) * unit;
				if (x >= kx && x < kx + w) {
					return k;
				}
				kx += w;
			}
		}
		return null;
	}

	private static String label(String k) {
		if (k == BACK) {
			return "\u2190 Del";
		}
		if (k == ENTER) {
			return "Enter";
		}
		if (k == SHIFT) {
			return shift ? "SHIFT" : "Shift";
		}
		if (k == SYMBOLS) {
			return signs ? "ABC" : "?123";
		}
		if (k == SPACE) {
			return "Space";
		}
		if (k == LEFT) {
			return "<";
		}
		if (k == RIGHT) {
			return ">";
		}
		if (k == HIDE) {
			return "Hide";
		}
		return shift ? upper(k) : k;
	}

	// ---------------- drawing ----------------

	/** Draws the keyboard (or the tab) into its picture. */
	static void draw(Minecraft mc) {
		if (!shown) {
			return;
		}
		buffer.begin(mc.displayWidth, mc.displayHeight);
		PlatformOpenGL._wglSetDefaultFramebuffer(buffer.framebuffer);
		try {
			GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
			GlStateManager.colorMask(true, true, true, true);
			GlStateManager.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
			GlStateManager.clear(RealOpenGLEnums.GL_COLOR_BUFFER_BIT | RealOpenGLEnums.GL_DEPTH_BUFFER_BIT);
			GlStateManager.enableTexture2D();
			mc.entityRenderer.setupOverlayRendering();
			GlStateManager.enableBlend();
			GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
			GlStateManager.disableDepth();
			FontRenderer font = mc.fontRendererObj;
			int accent = Theme.accent;
			if (!full) {
				RenderUtil.roundedRect(0, 0, TAB_W, TAB_H, 6, 0xF0101826);
				RenderUtil.roundedOutline(0, 0, TAB_W, TAB_H, 6, 1.0F, pointing ? accent : 0xFF2B3A52);
				String t = "Keyboard";
				font.drawString(t, (int) ((TAB_W - font.getStringWidth(t)) / 2), 5, pointing ? 0xFFFFFFFF : 0xFFB8C6DA);
				return;
			}
			RenderUtil.roundedRect(0, 0, UNITS_W, UNITS_H, 8, 0xF00A0F19);
			RenderUtil.roundedOutline(0, 0, UNITS_W, UNITS_H, 8, 1.0F, 0xC038BDF8);
			String[][] rows = rows();
			float unit = (UNITS_W - PAD * 2) / 11.0F;
			for (int r = 0; r < rows.length; r++) {
				float y = PAD + r * (KEY_H + GAP), kx = PAD;
				for (String k : rows[r]) {
					float w = weight(k, r) * unit;
					boolean over = pointing && k == hoverKey, on = (k == SHIFT && shift) || (k == SYMBOLS && signs);
					boolean special = k.length() == 1 && k.charAt(0) < ' ' || k == SPACE;
					int bg = over ? accent : on ? 0xFF2B8FD0 : special ? 0xFF1B2636 : 0xFF151E2C;
					RenderUtil.roundedRect(kx + GAP / 2, y, w - GAP, KEY_H, 4, bg);
					String t = label(k);
					int tw = font.getStringWidth(t);
					font.drawString(t, (int) (kx + (w - tw) / 2), (int) (y + 6), over ? 0xFF07101C : 0xFFE5EEFB);
					kx += w;
				}
			}
		} finally {
			GlStateManager.enableDepth();
			PlatformOpenGL._wglSetDefaultFramebuffer(null);
		}
	}

	/** Puts the keyboard's picture in the room (in the eye's drawing, after the menu). */
	static void place(Minecraft mc) {
		if (!shown || buffer.framebuffer == null) {
			return;
		}
		double[] f = new double[3], r = new double[3], u = new double[3];
		VRPanels.basisOf(yaw, pitch, f, r, u);
		double hw = width * 0.5D, hh = height * 0.5D;
		int sw = mc.scaledResolution.getScaledWidth(), sh = mc.scaledResolution.getScaledHeight();
		float uw = full ? UNITS_W : TAB_W, uh = full ? UNITS_H : TAB_H;
		double u0 = 0.0D, u1 = uw / sw, v1 = 1.0D, v0 = 1.0D - uh / sh; // (the picture's top left corner)
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getWorldRenderer();
		GlStateManager.disableCull();
		GlStateManager.bindTexture(buffer.color);
		GlStateManager.blendFunc(RealOpenGLEnums.GL_ONE, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		w.begin(7, DefaultVertexFormats.POSITION_TEX);
		w.pos(cx - r[0] * hw + u[0] * hh, cy - r[1] * hw + u[1] * hh, cz - r[2] * hw + u[2] * hh).tex(u0, v1).endVertex();
		w.pos(cx - r[0] * hw - u[0] * hh, cy - r[1] * hw - u[1] * hh, cz - r[2] * hw - u[2] * hh).tex(u0, v0).endVertex();
		w.pos(cx + r[0] * hw - u[0] * hh, cy + r[1] * hw - u[1] * hh, cz + r[2] * hw - u[2] * hh).tex(u1, v0).endVertex();
		w.pos(cx + r[0] * hw + u[0] * hh, cy + r[1] * hw + u[1] * hh, cz + r[2] * hw + u[2] * hh).tex(u1, v1).endVertex();
		t.draw();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
	}

	// ---------------- self-test ----------------

	/** Self-test: the middle of a key ("BACK", "ENTER", "HIDE", "TAB" for the small tab, or a letter) in the world. */
	public static double[] testSpot(String key) {
		String k = key;
		if ("BACK".equals(key)) {
			k = BACK;
		} else if ("ENTER".equals(key)) {
			k = ENTER;
		} else if ("HIDE".equals(key)) {
			k = HIDE;
		} else if ("TAB".equals(key)) {
			return spot(TAB_W / 2, TAB_H / 2, TAB_W, TAB_H);
		}
		String[][] rows = rows();
		float unit = (UNITS_W - PAD * 2) / 11.0F;
		for (int r = 0; r < rows.length; r++) {
			float y = PAD + r * (KEY_H + GAP), kx = PAD;
			for (String s : rows[r]) {
				float w = weight(s, r) * unit;
				if (s.equals(k)) {
					return spot(kx + w / 2, y + KEY_H / 2, UNITS_W, UNITS_H);
				}
				kx += w;
			}
		}
		return null;
	}

	private static double[] spot(float x, float y, float uw, float uh) {
		double[] f = new double[3], r = new double[3], u = new double[3], feet = new double[3];
		VRPanels.basisOf(yaw, pitch, f, r, u);
		VR.feet(Minecraft.getMinecraft(), 1.0F, feet);
		double ax = (x / uw - 0.5D) * width, ay = (0.5D - y / uh) * height;
		return new double[] { feet[0] + cx + r[0] * ax + u[0] * ay, feet[1] + cy + r[1] * ax + u[1] * ay,
				feet[2] + cz + r[2] * ax + u[2] * ay };
	}

	/** Self-test: whether the keys (not just the tab) are up. */
	public static boolean testFull() {
		return shown && full;
	}

	public static boolean testShown() {
		return shown;
	}
}
