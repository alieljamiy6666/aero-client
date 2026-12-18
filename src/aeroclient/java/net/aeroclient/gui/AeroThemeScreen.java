package net.aeroclient.gui;

import java.io.IOException;

import net.aeroclient.config.ConfigManager;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * The Theme Maker: dark or light menus, the color of the panels, and an
 * accent color (a ready-made one, or any color from the rainbow bar). The
 * screen itself changes as you click, and a small preview shows a module
 * card and a button. Everything saves by itself.
 */
public class AeroThemeScreen extends GuiScreen {

	private static final int ID_DONE = 1, ID_RESET = 2;
	private static final int[] TINT_DOTS = { 0xFF64748B, 0xFF3B5BDB, 0xFF8B5CF6, 0xFF2F9E6E, 0xFFE8590C, 0xFF9CA3AF };

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private float panelX, panelY, panelW, panelH, ctrlX, ctrlW, previewX, previewW;
	private boolean draggingHue = false;
	private boolean previewOn = true;

	public AeroThemeScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(380, this.width - 16);
		this.panelH = Math.min(214, this.height - 40);
		this.panelX = Math.round(this.width / 2.0F - this.panelW / 2.0F);
		this.panelY = Math.max(4, Math.round((this.height - this.panelH - 26) / 2.0F));
		boolean preview = this.panelW >= 330;
		this.previewW = preview ? 128 : 0;
		this.ctrlX = this.panelX + 12;
		this.ctrlW = this.panelW - 24 - (preview ? this.previewW + 10 : 0);
		this.previewX = this.panelX + this.panelW - 12 - this.previewW;
		int by = (int) (this.panelY + this.panelH) + 6;
		this.buttonList.add(new GuiButton(ID_RESET, this.width / 2 - 100, by, 98, 20, "Reset"));
		this.buttonList.add(new GuiButton(ID_DONE, this.width / 2 + 2, by, 98, 20, "Done"));
	}

	// ---------------- layout ----------------

	private float modeY() {
		return this.panelY + 40;
	}

	private float modeW() {
		return Math.min(70, (this.ctrlW - 4) / 2.0F);
	}

	private float swatchY() {
		return this.panelY + 86;
	}

	private float swatchX(int i) {
		return this.ctrlX + 8 + i * Math.min(22.0F, (this.ctrlW - 16) / Theme.ACCENT_COLORS.length);
	}

	private float hueY() {
		return this.panelY + 101;
	}

	private float tintY(int i) {
		return this.panelY + 140 + (i / 3) * 20;
	}

	private float tintX(int i) {
		return this.ctrlX + (i % 3) * (this.ctrlW / 3.0F);
	}

	private float tintW() {
		return this.ctrlW / 3.0F - 4;
	}

	// ---------------- input ----------------

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) { // Escape goes back to where you came from (like Done), not out to the game
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		super.keyTyped(typedChar, keyCode);
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_RESET) {
			Theme.lightMode = false;
			Theme.tint = 0;
			Theme.setAccent(Theme.ACCENT_COLORS[0]);
			changed();
		}
	}

	private static void changed() {
		Theme.themeChanged();
		ConfigManager.markDirty();
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		if (mouseButton != 0) {
			return;
		}
		// dark / light
		float mw = modeW();
		for (int i = 0; i < 2; i++) {
			if (Widgets.inside(mouseX, mouseY, this.ctrlX + i * (mw + 4), modeY(), mw, 16)) {
				Theme.lightMode = i == 1;
				changed();
				Widgets.click(1.0F);
				return;
			}
		}
		// ready-made accents
		for (int i = 0; i < Theme.ACCENT_COLORS.length; i++) {
			float dx = mouseX - swatchX(i), dy = mouseY - swatchY();
			if (dx * dx + dy * dy <= 8 * 8) {
				Theme.setAccent(Theme.ACCENT_COLORS[i]);
				changed();
				Widgets.click(1.0F);
				return;
			}
		}
		// the rainbow bar
		if (Widgets.inside(mouseX, mouseY, this.ctrlX, hueY() - 2, this.ctrlW, 12)) {
			this.draggingHue = true;
			pickHue(mouseX);
			return;
		}
		// panel tints
		for (int i = 0; i < Theme.TINT_NAMES.length; i++) {
			if (Widgets.inside(mouseX, mouseY, tintX(i), tintY(i), tintW(), 16)) {
				Theme.tint = i;
				changed();
				Widgets.click(1.0F);
				return;
			}
		}
		// the preview's switch can be clicked too, just for fun
		if (this.previewW > 0 && Widgets.inside(mouseX, mouseY, this.previewX, this.panelY + 26, this.previewW, 60)) {
			this.previewOn = !this.previewOn;
			Widgets.click(this.previewOn ? 1.1F : 0.9F);
		}
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (this.draggingHue) {
			pickHue(mouseX);
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		super.mouseReleased(mouseX, mouseY, state);
		this.draggingHue = false;
	}

	private void pickHue(int mouseX) {
		float h = Animation.clamp01((mouseX - this.ctrlX) / this.ctrlW);
		Theme.setAccent(Theme.hsv(h, 0.72F, 0.97F));
		changed();
	}

	/** The accent's hue (0-1), for the knob on the rainbow bar. */
	private static float accentHue() {
		int c = Theme.accent;
		float r = ((c >> 16) & 255) / 255.0F, g = ((c >> 8) & 255) / 255.0F, b = (c & 255) / 255.0F;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
		if (d == 0) {
			return 0;
		}
		float h = max == r ? ((g - b) / d) % 6.0F : max == g ? (b - r) / d + 2.0F : (r - g) / d + 4.0F;
		h /= 6.0F;
		return h < 0 ? h + 1.0F : h;
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW, h = this.panelH;
		AeroPanel.draw(x, y, w, h, a);
		PixelIcons.PALETTE.draw(x + 12, y + 9, 1.0F, Theme.accentLight);
		this.fontRendererObj.drawStringWithShadow("Theme Maker", x + 24, y + 9, Theme.accentLight);
		TextUtil.drawTrimmed(this.fontRendererObj, "Changes show right away and save by themselves.", x + 94, y + 9,
				(int) w - 104, Theme.textFaded);

		// mode
		label("Menus", y + 28);
		float mw = modeW();
		String[] modes = { "Dark", "Light" };
		for (int i = 0; i < 2; i++) {
			float bx = this.ctrlX + i * (mw + 4);
			boolean on = (i == 1) == Theme.lightMode;
			boolean over = Widgets.inside(mouseX, mouseY, bx, modeY(), mw, 16);
			chip(bx, modeY(), mw, 16, on, over);
			TextUtil.drawCentered(this.fontRendererObj, modes[i], bx + mw / 2.0F, modeY() + 4, on ? 0xFFFFFFFF : Theme.text);
		}

		// accent
		label("Accent color", y + 68);
		for (int i = 0; i < Theme.ACCENT_COLORS.length; i++) {
			float sx = swatchX(i), sy = swatchY();
			boolean on = Theme.accent == Theme.ACCENT_COLORS[i];
			if (on) {
				RenderUtil.circle(sx, sy, 8.0F, 0xFFFFFFFF);
			}
			Theme.pause(); // swatches show the real colors
			RenderUtil.circle(sx, sy, on ? 6.5F : 6.0F, Theme.ACCENT_COLORS[i]);
			Theme.resume();
		}
		// the rainbow bar: any accent you like
		float hy = hueY();
		Theme.pause();
		int steps = 12;
		RenderUtil.beginBatch(false);
		for (int i = 0; i < steps; i++) {
			float x0 = this.ctrlX + this.ctrlW * i / steps, x1 = this.ctrlX + this.ctrlW * (i + 1) / steps;
			int c0 = Theme.hsv(i / (float) steps, 0.72F, 0.97F), c1 = Theme.hsv((i + 1) / (float) steps, 0.72F, 0.97F);
			RenderUtil.batchQuad(x0, hy, x1, hy + 8, c0, c1, c1, c0);
		}
		RenderUtil.endBatch();
		Theme.resume();
		float kx = this.ctrlX + this.ctrlW * accentHue();
		RenderUtil.circle(kx, hy + 4, 6.0F, 0xFFFFFFFF);
		Theme.pause();
		RenderUtil.circle(kx, hy + 4, 4.5F, Theme.accent);
		Theme.resume();
		boolean custom = Theme.accentPresetIndex() < 0;
		this.fontRendererObj.drawString(custom ? "Your own color" : "Or drag on the bar for any color", (int) this.ctrlX,
				(int) hy + 12, Theme.textFaded);

		// panel tint
		label("Panel color", y + 128);
		for (int i = 0; i < Theme.TINT_NAMES.length; i++) {
			float tx = tintX(i), ty = tintY(i), tw = tintW();
			boolean on = Theme.tint == i;
			boolean over = Widgets.inside(mouseX, mouseY, tx, ty, tw, 16);
			chip(tx, ty, tw, 16, on, over);
			Theme.pause();
			RenderUtil.circle(tx + 9, ty + 8, 3.5F, TINT_DOTS[i]);
			Theme.resume();
			TextUtil.drawTrimmed(this.fontRendererObj, Theme.TINT_NAMES[i], tx + 16, ty + 4, (int) tw - 18,
					on ? 0xFFFFFFFF : Theme.text);
		}

		if (this.previewW > 0) {
			drawPreview(a);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	private void label(String text, float y) {
		this.fontRendererObj.drawString(text, (int) this.ctrlX, (int) y, Theme.textFaded);
	}

	private static void chip(float x, float y, float w, float h, boolean on, boolean over) {
		RenderUtil.roundedRect(x, y, w, h, 6.0F, on ? Theme.accent : over ? 0xFF3A4658 : 0xFF2A3342);
		RenderUtil.roundedRect(x + 1, y + 1, w - 2, h - 2, 5.0F, on ? Theme.mix(0xFF111A26, Theme.accent, 0.35F)
				: over ? 0xFF1D2633 : 0xFF161C26);
	}

	/** A tiny Aero menu: a module card, a button and some text, in the colors you picked. */
	private void drawPreview(float a) {
		float px = this.previewX, py = this.panelY + 26, pw = this.previewW, ph = this.panelH - 34;
		AeroPanel.inset(px, py, pw, ph, 8.0F, a);
		this.fontRendererObj.drawString("Preview", (int) px + 8, (int) py + 7, Theme.textFaded);

		// a module card
		float cx = px + 8, cy = py + 20, cw = pw - 16, ch = 52;
		float on = this.previewOn ? 1.0F : 0.0F;
		int edge = Theme.mix(0xFF29323F, Theme.accent, 0.8F * on);
		Widgets.panel(cx, cy, cw, ch, 8.0F, edge, Theme.mix(0xFF19212C, Theme.accent, 0.07F * on), 0xFF131921, 5.0F,
				Widgets.fade(Theme.accent, 0.2F * on), a);
		Widgets.text(this.fontRendererObj, "Zoom", cx + 8, cy + 7, Theme.mix(0xFFFFFFFF, Theme.accentLight, on), a);
		Widgets.text(this.fontRendererObj, "Hold C to zoom in.", cx + 8, cy + 19, 0xFF8792A2, a);
		Widgets.drawSwitch(cx + 8, cy + ch - 18, on, 0.0F, a);
		Widgets.text(this.fontRendererObj, this.previewOn ? "ON" : "OFF", cx + 8 + Widgets.SWITCH_W + 5, cy + ch - 17,
				this.previewOn ? Theme.accentLight : 0xFF6B7585, a);
		PixelIcons.GEAR.drawCentered(cx + cw - 15, cy + ch - 13, 1.0F, 0xFF7D889A);

		// a button and a little text
		float by = cy + ch + 8;
		RenderUtil.roundedRect(cx, by, cw, 18, 6.0F, 0xFF2B3646);
		RenderUtil.roundedRect(cx + 1, by + 1, cw - 2, 16, 5.0F, 0xFF1A2230);
		TextUtil.drawCentered(this.fontRendererObj, "A button", cx + cw / 2.0F, by + 5, Theme.text);
		RenderUtil.pill(cx, by + 26, cw * 0.7F, 4, Theme.accent);
		RenderUtil.pill(cx, by + 34, cw * 0.45F, 4, 0xFF2B3646);
		this.fontRendererObj.drawString("Click the card", (int) cx, (int) by + 44, Theme.textFaded);
	}
}
