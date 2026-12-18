package net.aeroclient.gui.clickgui;

import java.util.List;

import net.aeroclient.module.Favorites;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.client.gui.FontRenderer;

/**
 * One module's tile in the menu grid, like OneClient's: a picture for its
 * kind (HUD, PvP, Render...) and its name on a bar underneath that lights up
 * in the accent color while the module is on.
 *
 * Click the tile to turn the module on or off. Click the gear in its corner
 * (or right-click the tile) to open its settings. The star in the other
 * corner adds it to Favorites. Hovering shows the description.
 */
final class ModuleCard {

	static final float HEIGHT = 64.0F;
	static final float BAR_H = 17.0F;
	static final int STAR_GOLD = 0xFFFACC15;

	final Module module;
	float x, y, w; // y is the position before scrolling

	private final Animation.Fader hover = new Animation.Fader(140.0F);
	private final Animation.Fader on = new Animation.Fader(160.0F);
	private final Animation.Fader gearHover = new Animation.Fader(120.0F);
	private final Animation.Fader starHover = new Animation.Fader(120.0F);

	/** When the search matched one of its settings (not its name): that setting's name. */
	String matchedSetting;

	private int cachedKey = -1;
	private String cachedKeyName = null;

	ModuleCard(Module module) {
		this.module = module;
		this.on.snap(module.isEnabled());
	}

	/** The color of a kind of module (the tile's picture). */
	static int categoryColor(Category c) {
		switch (c) {
			case HUD:
				return 0xFF38BDF8;
			case PVP:
				return 0xFFF87171;
			case RENDER:
				return 0xFFA78BFA;
			case PERFORMANCE:
				return 0xFFFACC15;
			case CHAT:
				return 0xFF34D399;
			case UTILITY:
				return 0xFFFB923C;
			case COSMETICS:
				return 0xFFF472B6;
			default:
				return 0xFF94A3B8;
		}
	}

	/** A picture for the module: one for its kind, or a closer one for some well-known modules. */
	static PixelIcons.Icon icon(Module m) {
		String n = m.getName().toLowerCase();
		if (n.contains("fps") || n.contains("benchmark") || n.contains("render scale")) {
			return PixelIcons.GAUGE;
		}
		if (n.contains("key")) {
			return PixelIcons.KEYBOARD;
		}
		if (n.contains("zoom") || n.contains("search")) {
			return PixelIcons.SEARCH;
		}
		if (n.contains("cape") || n.contains("wings") || n.contains("hats") || n.contains("cosmetic")) {
			return PixelIcons.CAPE;
		}
		if (n.contains("coordinates") || n.contains("waypoint") || n.contains("compass")) {
			return PixelIcons.MOVE;
		}
		if (n.contains("color") || n.contains("sky") || n.contains("theme")) {
			return PixelIcons.PALETTE;
		}
		if (n.contains("music") || n.contains("sound")) {
			return PixelIcons.PLAY;
		}
		switch (m.getCategory()) {
			case HUD:
				return PixelIcons.HUD;
			case PVP:
				return PixelIcons.PVP;
			case RENDER:
				return PixelIcons.RENDER;
			case PERFORMANCE:
				return PixelIcons.PERFORMANCE;
			case CHAT:
				return PixelIcons.CHAT;
			case UTILITY:
				return PixelIcons.UTILITY;
			case COSMETICS:
				return PixelIcons.COSMETICS;
			default:
				return PixelIcons.MISC;
		}
	}

	private float gearX() {
		return this.x + this.w - 9.0F;
	}

	private float starX() {
		return this.x + 9.0F;
	}

	boolean isOver(float mx, float my, float scroll) {
		return Widgets.inside(mx, my, this.x, this.y - scroll, this.w, HEIGHT);
	}

	boolean isOverGear(float mx, float my, float scroll) {
		float dx = mx - gearX(), dy = my - (this.y - scroll + 9.0F);
		return dx * dx + dy * dy <= 8.0F * 8.0F;
	}

	boolean isOverStar(float mx, float my, float scroll) {
		float dx = mx - starX(), dy = my - (this.y - scroll + 9.0F);
		return dx * dx + dy * dy <= 8.0F * 8.0F;
	}

	/** Tiles don't show the description, so it's always a tooltip. */
	boolean isDescriptionCut() {
		return true;
	}

	void draw(FontRenderer font, float scroll, float mx, float my, boolean interactive, float alpha) {
		boolean over = interactive && isOver(mx, my, scroll);
		boolean overGear = over && isOverGear(mx, my, scroll);
		boolean overStar = over && !overGear && isOverStar(mx, my, scroll);
		float h = this.hover.update(over);
		float e = this.on.update(this.module.isEnabled());
		float g = this.gearHover.update(overGear);
		if (over) {
			Widgets.handCursor();
		}

		float cx = this.x, cy = this.y - scroll - h * 1.5F, cw = this.w, ch = HEIGHT;
		int kind = categoryColor(this.module.getCategory());

		// the tile, with a soft glow of the module's color behind its picture
		int edge = Theme.mix(Theme.mix(0xFF29323F, 0xFF3D4A5E, h), Theme.accent, 0.55F * e);
		Widgets.panel(cx, cy, cw, ch, 7.0F, edge, Theme.mix(0xFF1A222D, 0xFF202A37, h), 0xFF141A22, 4.0F,
				Widgets.fade(Theme.accent, 0.16F * e), alpha);
		float picH = ch - BAR_H;
		RenderUtil.roundedRect(cx + cw / 2.0F - 14, cy + picH / 2.0F - 13, 28, 26, 7.0F,
				Widgets.fade(Theme.mix(0xFF0E141C, kind, 0.25F + 0.2F * h), alpha));
		icon(this.module).drawCentered(cx + cw / 2.0F, cy + picH / 2.0F, 2.0F, Widgets.fade(Theme.mix(kind, 0xFFFFFFFF, 0.25F), alpha));

		// the name bar: the accent color while it's on
		RenderUtil.roundedRect(cx + 3, cy + ch - BAR_H - 2, cw - 6, BAR_H, 5.0F,
				Widgets.fade(Theme.mix(0xFF29323F, Theme.accent, e), alpha));
		Widgets.textCentered(font, TextUtil.trim(font, this.module.getName(), (int) cw - 14), cx + cw / 2.0F,
				cy + ch - BAR_H + 3, Theme.mix(0xFFB8C2D0, 0xFFFFFFFF, e), alpha);

		// found by one of its settings: say which, on the picture
		if (this.matchedSetting != null) {
			String t = TextUtil.trim(font, this.matchedSetting, (int) cw - 10);
			float tw = font.getStringWidth(t) + 6;
			RenderUtil.roundedRect(cx + (cw - tw) / 2.0F, cy + 4, tw, 10, 3.0F, Widgets.fade(0xE0101722, alpha));
			Widgets.textCentered(font, t, cx + cw / 2.0F, cy + 5, Theme.accentLight, alpha);
		}

		// its key, in the bottom right of the picture
		int key = this.module.getKeybind();
		if (key != this.cachedKey) {
			this.cachedKey = key;
			String name = key == 0 ? null : Keyboard.getKeyName(key);
			this.cachedKeyName = name == null || name.isEmpty() ? null : name;
		}
		if (this.cachedKeyName != null && this.matchedSetting == null) {
			float kw = font.getStringWidth(this.cachedKeyName) + 6;
			RenderUtil.roundedRect(cx + cw - kw - 4, cy + picH - 12, kw, 10, 3.0F, Widgets.fade(0x33FFFFFF, alpha));
			Widgets.text(font, this.cachedKeyName, cx + cw - kw - 1, cy + picH - 11, Theme.textFaded, alpha);
		}

		// the gear (settings) and the star (favorites) in the top corners
		float gy = cy + 9.0F;
		if (g > 0.01F) {
			RenderUtil.circle(gearX(), gy, 7.5F, Widgets.fade(0x30FFFFFF, g * alpha));
		}
		if (h > 0.01F || g > 0.01F) {
			PixelIcons.GEAR.drawCentered(gearX(), gy, 1.0F, Widgets.fade(Theme.mix(0xFF9AA6B6, 0xFFFFFFFF, g), Math.max(h, g) * alpha));
		}
		float st = this.starHover.update(overStar);
		boolean fav = Favorites.has(this.module);
		if (st > 0.01F) {
			RenderUtil.circle(starX(), gy, 7.0F, Widgets.fade(0x30FFFFFF, st * alpha));
		}
		if (fav) {
			PixelIcons.STAR.drawCentered(starX(), gy, 1.0F, Widgets.fade(STAR_GOLD, alpha));
		} else if (h > 0.01F) {
			PixelIcons.STAR_EMPTY.drawCentered(starX(), gy, 1.0F, Widgets.fade(Theme.mix(0xFF5B6575, 0xFFFFFFFF, st), h * alpha));
		}
	}
}
