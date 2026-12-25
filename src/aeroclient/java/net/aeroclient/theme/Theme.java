package net.aeroclient.theme;

/**
 * One place for every Aero Client color, so all screens match.
 *
 * Colors are 0xAARRGGBB numbers: AA = see-through-ness (FF = solid), then
 * red, green and blue. The accent is not final, so a later step can let
 * players pick their own accent color.
 */
public final class Theme {

	/** Near-black page background. */
	public static int background = 0xFF0E1116;
	/** Panels and buttons. */
	public static int panel = 0xFF161B22;
	/** Panels and buttons under the mouse. */
	public static int panelHover = 0xFF1E2733;
	/** Thin borders around panels and buttons. */
	public static int border = 0xFF2B3646;
	/** Normal text. */
	public static int text = 0xFFE5E7EB;
	/** Less important text. */
	public static int textFaded = 0xFF8B949E;
	/** The one bright color that makes Aero Client feel like Aero Client. */
	public static int accent = 0xFF38BDF8;
	/** A lighter version of the accent, for highlights. */
	public static int accentLight = 0xFF7DD3FC;
	/** "It worked" green. */
	public static int success = 0xFF4ADE80;
	/** "Careful" red. */
	public static int danger = 0xFFF87171;

	/** Ready-made accent colors players can pick from. */
	public static final String[] ACCENT_NAMES = { "Sky", "Purple", "Mint", "Pink", "Orange", "Red" };
	public static final int[] ACCENT_COLORS = { 0xFF38BDF8, 0xFFA78BFA, 0xFF34D399, 0xFFF472B6, 0xFFFB923C,
			0xFFF87171 };

	// ---------------- Theme Maker: light mode and panel tints ----------------

	/** Light mode: Aero Client's menus turn light (the game and the HUD stay as they are). */
	public static boolean lightMode = false;
	/** Which panel tint is picked (0 = the normal slate blue-grey). */
	public static int tint = 0;
	/** Panel tints players can pick in the Theme Maker. */
	public static final String[] TINT_NAMES = { "Slate", "Midnight", "Grape", "Forest", "Ember", "Mono" };
	private static final float[] TINT_HUE = { -1.0F, 0.61F, 0.75F, 0.40F, 0.05F, 0.0F };
	private static final float[] TINT_SAT = { -1.0F, 0.50F, 0.40F, 0.32F, 0.34F, 0.0F };

	private static boolean remapping = false;
	private static int paused = 0;
	private static final int[] CACHE_IN = new int[512], CACHE_OUT = new int[512];

	private Theme() {
	}

	/**
	 * Called just before a screen is drawn. Aero Client's own menus get light
	 * mode and the panel tint; Minecraft's screens, the title screen's sky and
	 * the HUD editor (which shows the HUD as it looks in game) don't.
	 */
	public static void beginScreen(Object screen) {
		remapping = (lightMode || tint != 0 || net.aeroclient.access.AccessibilityModule.highContrast) && screen != null
				&& isThemedScreen(screen);
		paused = 0;
	}

	/** Called right after the screen is drawn. */
	public static void endScreen() {
		remapping = false;
		paused = 0;
	}

	private static boolean isThemedScreen(Object screen) {
		String name = screen.getClass().getName();
		return name.startsWith("net.aeroclient.") && !name.endsWith(".AeroMainMenu") && !name.endsWith(".HudEditorScreen")
				&& !name.endsWith(".AeroLoadingScreen");
	}

	/** Stop changing colors for a moment (around pictures that must keep their real colors). Pair with {@link #resume()}. */
	public static void pause() {
		paused++;
	}

	public static void resume() {
		if (paused > 0) {
			paused--;
		}
	}

	/** True while colors are being changed for light mode or a tint. */
	public static boolean isRemapping() {
		return remapping && paused == 0;
	}

	/** True while a light-mode menu is being drawn (text shadows are skipped there). */
	public static boolean isLightNow() {
		return lightMode && isRemapping();
	}

	/** Light mode or the tint changed: forget the colors worked out so far. */
	public static void themeChanged() {
		java.util.Arrays.fill(CACHE_IN, 0);
		java.util.Arrays.fill(CACHE_OUT, 0);
	}

	/**
	 * The color to really draw for a menu color. Normally it's the same color.
	 * In light mode, greys turn light and light text turns dark (bright colors
	 * like the accent stay, a little deeper so they're easy to read on white).
	 * With a tint, greys take the tint's color.
	 */
	public static int ui(int argb) {
		if (!remapping || paused != 0 || (argb >>> 24) == 0) {
			return argb;
		}
		int slot = ((argb * 0x9E3779B1) >>> 23) & 511;
		if (CACHE_IN[slot] == argb && CACHE_OUT[slot] != 0) {
			return CACHE_OUT[slot];
		}
		int out = remap(argb);
		CACHE_IN[slot] = argb;
		CACHE_OUT[slot] = out == 0 ? 1 : out;
		return out;
	}

	private static int remap(int argb) {
		float r = ((argb >> 16) & 255) / 255.0F, g = ((argb >> 8) & 255) / 255.0F, b = (argb & 255) / 255.0F;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
		float l = (max + min) / 2.0F, chroma = max - min;
		float s = chroma == 0.0F ? 0.0F : chroma / (1.0F - Math.abs(2.0F * l - 1.0F));
		float h;
		if (chroma == 0.0F) {
			h = 0.0F;
		} else if (max == r) {
			h = (((g - b) / chroma) % 6.0F + 6.0F) % 6.0F / 6.0F;
		} else if (max == g) {
			h = ((b - r) / chroma + 2.0F) / 6.0F;
		} else {
			h = ((r - g) / chroma + 4.0F) / 6.0F;
		}
		boolean grey = chroma < 0.2F;
		if (net.aeroclient.access.AccessibilityModule.highContrast) { // Accessibility: High-Contrast Menus
			if (grey) {
				// panels black, lines and hover states a clear grey, text and light greys white
				return (argb & 0xFF000000) | (l < 0.17F ? 0x000000 : l < 0.42F ? 0x5A5A5A : 0xFFFFFF);
			}
			return (argb & 0xFF000000) | hsl(h, 1.0F, l < 0.35F ? 0.22F : 0.62F); // colors bright and strong
		}
		if (grey) {
			if (tint != 0 && tint < TINT_HUE.length) {
				h = TINT_HUE[tint];
				s = Math.min(1.0F, s / 0.28F) * TINT_SAT[tint];
			}
			if (lightMode) {
				l = 0.96F - 0.88F * l;
			}
		} else if (lightMode) {
			if (l < 0.4F) {
				l = 0.96F - 0.88F * l; // dark colored backgrounds (like a picked option) turn into light tints
			} else if (l > 0.55F) {
				l = l * 0.72F + 0.04F; // deeper, so bright colors still stand out on a light panel
			}
		}
		return (argb & 0xFF000000) | hsl(h, Math.max(0.0F, Math.min(1.0F, s)), Math.max(0.0F, Math.min(1.0F, l)));
	}

	private static int hsl(float h, float s, float l) {
		float c = (1.0F - Math.abs(2.0F * l - 1.0F)) * s;
		float hh = h * 6.0F;
		float x = c * (1.0F - Math.abs(hh % 2.0F - 1.0F));
		float r, g, b;
		if (hh < 1) { r = c; g = x; b = 0; }
		else if (hh < 2) { r = x; g = c; b = 0; }
		else if (hh < 3) { r = 0; g = c; b = x; }
		else if (hh < 4) { r = 0; g = x; b = c; }
		else if (hh < 5) { r = x; g = 0; b = c; }
		else { r = c; g = 0; b = x; }
		float m = l - c / 2.0F;
		return (channel(r + m) << 16) | (channel(g + m) << 8) | channel(b + m);
	}

	private static int channel(float v) {
		return Math.max(0, Math.min(255, Math.round(v * 255.0F)));
	}

	/** Changes the accent color everywhere (the light version is worked out automatically). */
	public static void setAccent(int color) {
		accent = color | 0xFF000000;
		accentLight = mix(accent, 0xFFFFFFFF, 0.38F);
	}

	/** Which preset the current accent is, or -1 if it's a custom color. */
	public static int accentPresetIndex() {
		for (int i = 0; i < ACCENT_COLORS.length; i++) {
			if (ACCENT_COLORS[i] == accent) {
				return i;
			}
		}
		return -1;
	}

	/** The same color with a new see-through-ness (0 = invisible, 1 = solid). */
	public static int withAlpha(int color, float alpha) {
		int a = Math.round(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
		return (a << 24) | (color & 0x00FFFFFF);
	}

	/** Mixes color {@code a} into color {@code b}: t = 0 gives a, t = 1 gives b. */
	public static int mix(int a, int b, float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		int aa = (a >>> 24) & 255, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
		int ba = (b >>> 24) & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
		return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
				| (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
	}

	/** A color from hue (0-1, wraps around), saturation and brightness (0-1), fully opaque. */
	public static int hsv(float h, float s, float v) {
		float hh = (h - (float) Math.floor(h)) * 6.0F;
		int i = (int) hh;
		float f = hh - i;
		float p = v * (1.0F - s), q = v * (1.0F - s * f), t = v * (1.0F - s * (1.0F - f));
		float r, g, b;
		switch (i) {
		case 0: r = v; g = t; b = p; break;
		case 1: r = q; g = v; b = p; break;
		case 2: r = p; g = v; b = t; break;
		case 3: r = p; g = q; b = v; break;
		case 4: r = t; g = p; b = v; break;
		default: r = v; g = p; b = q; break;
		}
		return 0xFF000000 | (Math.round(r * 255.0F) << 16) | (Math.round(g * 255.0F) << 8) | Math.round(b * 255.0F);
	}
}
