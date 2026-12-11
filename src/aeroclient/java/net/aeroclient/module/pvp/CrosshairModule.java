package net.aeroclient.module.pvp;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.module.setting.ColorSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.Minecraft;

/**
 * Replaces the crosshair with one you design: cross, T, dot, circle or
 * square, with your own size, gap, thickness, color and an outline so it's
 * easy to see on any background. Or draw your own, pixel by pixel, in the
 * Crosshair Editor ("Pixel Art"). Purely visual: it doesn't change where you
 * aim or what you hit.
 *
 * The game calls {@link #drawCustom} where it would draw its own crosshair.
 */
public class CrosshairModule extends Module {

	private static CrosshairModule instance;

	/** The pixel art grid is this many pixels wide and high (the middle one is where you aim). */
	public static final int GRID = 15;

	private final ModeSetting shape = add(new ModeSetting("Shape", "The crosshair's shape. Pixel Art is the one you draw.",
			"Cross", "Cross", "T-Shape", "Dot", "Circle", "Square", "Pixel Art"));
	private final ButtonSetting editor = add(new ButtonSetting("Open Crosshair Editor",
			"Draw your own crosshair, pixel by pixel.", () -> this.mc.displayGuiScreen(
					new net.aeroclient.gui.AeroCrosshairEditorScreen(this.mc.currentScreen))));
	private final NumberSetting pixelSize = add(new NumberSetting("Pixel Size",
			"How big each pixel of your drawing is, in screen pixels.", 2, 1, 4, 1));
	private final NumberSetting size = add(new NumberSetting("Size", "How long the lines are (or how big the shape is).",
			5, 1, 15, 0.5));
	private final NumberSetting gap = add(new NumberSetting("Gap", "Empty space in the middle.", 2, 0, 8, 0.5));
	private final NumberSetting thickness = add(new NumberSetting("Thickness", "How thick the lines are.", 1, 0.5, 4,
			0.5));
	private final ColorSetting color = add(new ColorSetting("Color", "The crosshair's color.", 0xFFFFFFFF, true));
	private final BooleanSetting centerDot = add(new BooleanSetting("Center Dot", "Add a small dot in the middle.", false));
	private final BooleanSetting outline = add(
			new BooleanSetting("Outline", "A dark edge so it's easy to see on bright and dark backgrounds.", true));
	private final ColorSetting outlineColor = add(
			new ColorSetting("Outline Color", "The edge's color.", 0xCC000000, true));
	private final BooleanSetting thirdPerson = add(
			new BooleanSetting("Show in Third Person", "Also show it when the camera is behind or in front of you.",
					false));

	public CrosshairModule() {
		super("Custom Crosshair", "Your own crosshair: shape, size, gap, thickness, color and outline.", Category.PVP, 0);
		instance = this;
		this.outlineColor.visibleWhen(this.outline::isOn);
		this.gap.visibleWhen(() -> this.shape.is("Cross") || this.shape.is("T-Shape"));
		this.pixelSize.visibleWhen(() -> this.shape.is("Pixel Art"));
		this.size.visibleWhen(() -> !this.shape.is("Pixel Art"));
		this.thickness.visibleWhen(() -> !this.shape.is("Pixel Art") && !this.shape.is("Dot"));
		resetPixels();
	}

	// ---------------- pixel art ----------------

	private final boolean[] pixels = new boolean[GRID * GRID];

	/** A small plus, until you draw your own. */
	private void resetPixels() {
		java.util.Arrays.fill(this.pixels, false);
		int c = GRID / 2;
		for (int i = 2; i <= 4; i++) {
			this.pixels[c * GRID + c - i] = true;
			this.pixels[c * GRID + c + i] = true;
			this.pixels[(c - i) * GRID + c] = true;
			this.pixels[(c + i) * GRID + c] = true;
		}
	}

	public static CrosshairModule get() {
		return instance;
	}

	/** A copy of your drawing (GRID x GRID, row by row). */
	public boolean[] getPixels() {
		return this.pixels.clone();
	}

	public void setPixels(boolean[] drawing) {
		System.arraycopy(drawing, 0, this.pixels, 0, Math.min(drawing.length, this.pixels.length));
		net.aeroclient.config.ConfigManager.markDirty();
	}

	/** Switches to your drawing and turns the custom crosshair on. */
	public void usePixelArt() {
		this.shape.set("Pixel Art");
		setEnabled(true);
	}

	public int getColor() {
		return this.color.getColor();
	}

	public int getOutlineColor() {
		return this.outline.isOn() ? this.outlineColor.getColor() : 0;
	}

	public float getPixelSize() {
		return this.pixelSize.getFloat();
	}

	@Override
	public void saveExtra(org.json.JSONObject json) {
		StringBuilder b = new StringBuilder(GRID * GRID);
		for (boolean p : this.pixels) {
			b.append(p ? '#' : '.');
		}
		json.put("pixels", b.toString());
	}

	@Override
	public void loadExtra(org.json.JSONObject json) {
		String saved = json.optString("pixels", "");
		if (saved.length() == GRID * GRID) {
			for (int i = 0; i < saved.length(); i++) {
				this.pixels[i] = saved.charAt(i) == '#';
			}
		} else {
			resetPixels();
		}
	}

	/**
	 * Draws a pixel drawing centered on (cx, cy), each pixel {@code unit} GUI
	 * units big, with an outline {@code o} thick around it (0 = none).
	 */
	public static void drawPixels(boolean[] px, float cx, float cy, float unit, float o, int color, int outlineColor) {
		float half = GRID * unit / 2.0F;
		float x0 = cx - half, y0 = cy - half;
		for (int pass = o > 0.0F && (outlineColor >>> 24) != 0 ? 0 : 1; pass < 2; pass++) {
			float g = pass == 0 ? o : 0.0F;
			int c = pass == 0 ? outlineColor : color;
			RenderUtil.beginBatch(false);
			for (int y = 0; y < GRID; y++) {
				for (int x = 0; x < GRID; x++) {
					if (px[y * GRID + x]) {
						float ax = x0 + x * unit, ay = y0 + y * unit;
						RenderUtil.batchRect(ax - g, ay - g, ax + unit + g, ay + unit + g, c);
					}
				}
			}
			RenderUtil.endBatch();
		}
	}

	/** True if the custom crosshair should also be drawn in third person. */
	public static boolean showsInThirdPerson() {
		return instance != null && instance.isEnabled() && instance.thirdPerson.isOn();
	}

	/**
	 * Draws the custom crosshair in the middle of a screen this size, if the
	 * module is on. Returns false (drawing nothing) when it's off, so the game
	 * draws its normal one.
	 */
	public static boolean drawCustom(int screenW, int screenH) {
		if (instance == null || !instance.isEnabled()) {
			return false;
		}
		instance.draw(screenW, screenH);
		return true;
	}

	private void draw(int screenW, int screenH) {
		Minecraft mc = this.mc;
		float px = screenW / (float) Math.max(1, mc.displayWidth); // one screen pixel in GUI units
		// the exact middle, snapped to the pixel grid so thin lines stay sharp
		float cx = Math.round(mc.displayWidth / 2.0F) * px, cy = Math.round(mc.displayHeight / 2.0F) * px;
		float t = Math.max(px, Math.round(this.thickness.getFloat() / px) * px);
		if (Math.round(t / px) % 2 == 1) { // odd pixel widths: center on a pixel, not between two
			cx += px / 2.0F;
			cy += px / 2.0F;
		}
		float o = this.outline.isOn() ? Math.max(px, Math.round(0.5F / px) * px) : 0.0F;
		if (this.shape.is("Pixel Art")) {
			float unit = Math.max(1.0F, Math.round(this.pixelSize.getFloat())) * px;
			// the middle pixel sits right on the middle of the screen
			float mx = Math.round(mc.displayWidth / 2.0F) * px + px / 2.0F, my = Math.round(mc.displayHeight / 2.0F) * px
					+ px / 2.0F;
			drawPixels(this.pixels, mx, my, unit, o, this.color.getColor(), this.outlineColor.getColor());
			return;
		}
		if (o > 0.0F) {
			drawShape(cx, cy, t, o, this.outlineColor.getColor());
		}
		drawShape(cx, cy, t, 0.0F, this.color.getColor());
	}

	/** The shape, grown by {@code grow} on every side (used to draw the outline behind it). */
	private void drawShape(float cx, float cy, float t, float grow, int c) {
		float s = this.size.getFloat(), g = this.gap.getFloat(), h = t / 2.0F;
		String shape = this.shape.get();
		if (shape.equals("Cross") || shape.equals("T-Shape")) {
			RenderUtil.beginBatch(false);
			if (!shape.equals("T-Shape")) {
				RenderUtil.batchRect(cx - h - grow, cy - g - s - grow, cx + h + grow, cy - g + grow, c); // up
			}
			RenderUtil.batchRect(cx - h - grow, cy + g - grow, cx + h + grow, cy + g + s + grow, c); // down
			RenderUtil.batchRect(cx - g - s - grow, cy - h - grow, cx - g + grow, cy + h + grow, c); // left
			RenderUtil.batchRect(cx + g - grow, cy - h - grow, cx + g + s + grow, cy + h + grow, c); // right
			RenderUtil.endBatch();
		} else if (shape.equals("Dot")) {
			float r = Math.max(1.0F, s * 0.35F) + grow;
			RenderUtil.circle(cx, cy, r, c);
		} else if (shape.equals("Circle")) {
			float r = s + grow;
			RenderUtil.roundedOutline(cx - r, cy - r, r * 2.0F, r * 2.0F, r, t + grow * 2.0F, c);
		} else { // Square
			float r = s + grow;
			float w = t + grow * 2.0F;
			RenderUtil.beginBatch(false);
			RenderUtil.batchRect(cx - r, cy - r, cx + r, cy - r + w, c);
			RenderUtil.batchRect(cx - r, cy + r - w, cx + r, cy + r, c);
			RenderUtil.batchRect(cx - r, cy - r + w, cx - r + w, cy + r - w, c);
			RenderUtil.batchRect(cx + r - w, cy - r + w, cx + r, cy + r - w, c);
			RenderUtil.endBatch();
		}
		if (this.centerDot.isOn() && !shape.equals("Dot")) {
			float d = h + grow;
			RenderUtil.rect(cx - d, cy - d, cx + d, cy + d, c);
		}
	}
}
