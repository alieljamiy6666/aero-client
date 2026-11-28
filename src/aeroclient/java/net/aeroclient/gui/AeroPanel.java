package net.aeroclient.gui;

import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;

/** The rounded dark panel that Aero Client's menus sit on. */
public final class AeroPanel {

	private AeroPanel() {
	}

	/** Draws the panel; {@code alpha} fades it in. */
	public static void draw(float x, float y, float w, float h, float alpha) {
		RenderUtil.shadow(x, y + 2, w, h, 10, 12, Theme.withAlpha(0xFF000000, 0.5F * alpha));
		RenderUtil.roundedRect(x, y, w, h, 10, Theme.withAlpha(0xFF2B3646, alpha));
		RenderUtil.roundedRectGradient(x + 1, y + 1, w - 2, h - 2, 9, Theme.withAlpha(0xFF151B24, 0.97F * alpha),
				Theme.withAlpha(0xFF0E1218, 0.97F * alpha));
	}

	/** A darker rounded box inside a panel (for pictures and lists). */
	public static void inset(float x, float y, float w, float h, float radius, float alpha) {
		RenderUtil.roundedRect(x, y, w, h, radius, Theme.withAlpha(0xFF232D3B, alpha));
		RenderUtil.roundedRect(x + 1, y + 1, w - 2, h - 2, radius - 1, Theme.withAlpha(0xFF0B1018, alpha));
	}
}
