package net.aeroclient.hud;

import net.aeroclient.AeroClient;
import net.aeroclient.module.Module;
import net.lax1dude.eaglercraft.opengl.GlStateManager;

/**
 * VR: the HUD mods (FPS, CPS, TPS, ping, coordinates and the rest) on a watch on your pointing hand's wrist, instead
 * of scattered around the floating screen. They're drawn in a column (two or three when there are many), from the top
 * left of a picture that VR puts on your wrist. Each keeps its own look (colors, background, size).
 */
public final class HudWatch {

	/** True while the HUD mods are on your wrist (VR sets it every frame): they step off the screen in front of you. */
	public static boolean on;

	/** The space the last drawing used, in GUI units (from the top left). */
	public static float width, height;

	/** How many HUD mods the last drawing showed. */
	public static int count;

	private static final float GAP = 2.0F, MAX_COLUMN = 150.0F;
	private static final int MAX_COLUMNS = 3;

	private HudWatch() {
	}

	/** True if this HUD mod goes on the watch right now (not on the screen in front of you). */
	static boolean takes(HudModule m) {
		return on && m.onVrWatch();
	}

	/** Draws the HUD mods that are on and showing, in columns, starting at the top left. */
	public static void draw() {
		float x = 0.0F, y = 0.0F, column = 0.0F;
		int columns = 1;
		width = height = 0.0F;
		count = 0;
		// the game's own FPS, coordinates and TPS lines first
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		if (mc.ingameGUI != null) {
			int[] lines = mc.ingameGUI.aeroOverlayDebug().aeroWatchLines();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			if (lines[1] > 0) {
				width = lines[0];
				height = lines[1];
				column = lines[0];
				y = lines[1] + GAP;
				count++;
			}
		}
		for (Module mod : AeroClient.MODULES.getModules()) {
			if (!(mod instanceof HudModule) || !mod.isEnabled()) {
				continue;
			}
			HudModule m = (HudModule) mod;
			if (!m.onVrWatch() || !m.showsAnything() || !m.isShownNow()) {
				continue;
			}
			float w = m.getWidth(), h = m.getHeight();
			if (w <= 0.0F || h <= 0.0F) {
				continue;
			}
			if (y > 0.0F && y + h > MAX_COLUMN) { // the next column
				if (columns >= MAX_COLUMNS) {
					break; // (no room: the rest stay off the watch)
				}
				columns++;
				x += column + GAP * 2.0F;
				y = 0.0F;
				column = 0.0F;
			}
			m.renderAt(x, y);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			count++;
			column = Math.max(column, w);
			y += h + GAP;
			width = Math.max(width, x + w);
			height = Math.max(height, y - GAP);
		}
	}
}
