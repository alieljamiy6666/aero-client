package net.aeroclient.gui.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.AeroClient;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.gui.AeroButtonStyle;
import net.aeroclient.gui.AeroMenuBackground;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.module.setting.Setting;
import net.aeroclient.onboarding.Onboarding;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;

/**
 * The first time the game starts: a short setup, one choice per page.
 * <ol>
 * <li><b>Look & Feel</b>: dark or light, the Aero Glass or Minecraft style,
 * and the GUI scale.</li>
 * <li><b>Mods</b>: a few favourite mods on or off.</li>
 * <li><b>Motion Blur</b>: off, light (performance) or full (quality), with
 * its strength.</li>
 * <li><b>All Done!</b></li>
 * </ol>
 * The account is made before this (in the Aero Launcher, or on the account
 * pages of {@link AeroSetupScreen}). Everything here can be changed later in
 * the Aero menu and Aero Settings.
 */
public class AeroConfigureScreen extends GuiScreen {

	private enum Page {
		LOOK("Let's configure the", "Look & Feel"), MODS("Continuing with", "Mods"),
		BLUR("One choice left", "Motion Blur"), DONE("", "All Done!");

		final String over, title;

		Page(String over, String title) {
			this.over = over;
			this.title = title;
		}
	}

	/** Mods on the Mods page: their name in the Aero menu, and what the row says. */
	private static final String[][] MODS = { { "AeroSprint", "AeroSprint (toggle sprint)" },
			{ "Keystrokes", "Keystrokes" }, { "AeroBlur", "AeroBlur (blur behind menus)" } };

	private static final String[] BLUR_NAMES = { "Disabled", "Performance", "Quality" };
	private static final String[] BLUR_TEXTS = { "No motion blur. The most FPS.", "A light blur that costs little.",
			"Full, smooth blur for fast computers." };
	private static final String[] BLUR_TAGS = { "Fastest", "Balanced", "Smoothest" };
	private static final int[] BLUR_TAG_COLORS = { 0xFF4ADE80, 0xFFFACC15, 0xFFFB923C };
	private static final int[] BLUR_AMOUNT = { 0, 30, 60 };

	private static final PixelIcons.Icon MOON = PixelIcons.Icon.of(
			"..####..",
			".###....",
			"###.....",
			"###.....",
			"###.....",
			"###.....",
			".###....",
			"..####..");
	private static final PixelIcons.Icon SUN = PixelIcons.Icon.of(
			"#..#..#.",
			".......#",
			"..###...",
			"#.###..#",
			"..###...",
			"#.......",
			"...#..#.",
			"........");
	private static final PixelIcons.Icon ON = PixelIcons.Icon.of(
			"...##...",
			"...##...",
			".#.##.#.",
			"#..##..#",
			"#......#",
			"#......#",
			".#....#.",
			"..####..");
	private static final PixelIcons.Icon OFF = PixelIcons.Icon.of(
			"#......#",
			".#....#.",
			"..#..#..",
			"...##...",
			"...##...",
			"..#..#..",
			".#....#.",
			"#......#");

	private final GuiScreen parent;
	private Page page = Page.LOOK;
	private long pageShownAt = SetupWidgets.now();
	private int direction = 1;
	private final Animation.Fader appear = new Animation.Fader(260.0F);

	private final List<SetupWidgets.Button> buttons = new ArrayList<>();
	private SetupWidgets.Button nextButton, backButton;

	private int blurChoice;
	private int dragging = -1; // 0 = GUI scale, 1 = blur strength
	private int pendingScale = -1;

	public AeroConfigureScreen(GuiScreen parent) {
		this.parent = parent;
		Module mb = AeroClient.MODULES.getModule("Motion Blur");
		if (mb == null || !mb.isEnabled()) {
			this.blurChoice = 0;
		} else {
			this.blurChoice = blurAmount() >= 45 ? 2 : 1;
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	// ---------------- layout ----------------

	@Override
	public void initGui() {
		this.buttons.clear();
		float fy = this.height - 28;
		this.backButton = new SetupWidgets.Button("Back", false, this::back).at(10, fy, 64);
		this.backButton.visible = this.page != Page.LOOK;
		this.nextButton = new SetupWidgets.Button(this.page == Page.DONE ? "Finish" : "Next", true, this::next)
				.at(this.width - 10 - 84, fy, 84);
		this.buttons.add(this.backButton);
		this.buttons.add(this.nextButton);
	}

	private float cx() {
		return this.width / 2.0F;
	}

	private float top() {
		return this.height >= 300 ? 70 : 56;
	}

	private float gap() {
		return this.height >= 300 ? 1.25F : 1.0F;
	}

	private void show(Page p, int dir) {
		this.page = p;
		this.direction = dir;
		this.pageShownAt = SetupWidgets.now();
		this.dragging = -1;
		initGui();
	}

	private void next() {
		switch (this.page) {
			case LOOK:
				show(Page.MODS, 1);
				break;
			case MODS:
				show(Page.BLUR, 1);
				break;
			case BLUR:
				show(Page.DONE, 1);
				break;
			default:
				finish();
				break;
		}
	}

	private void back() {
		switch (this.page) {
			case MODS:
				show(Page.LOOK, -1);
				break;
			case BLUR:
				show(Page.MODS, -1);
				break;
			case DONE:
				show(Page.BLUR, -1);
				break;
			default:
				break;
		}
	}

	private void finish() {
		ConfigManager.markDirty();
		Onboarding.setupDone();
		this.mc.displayGuiScreen(this.parent);
		Toasts.info("You're all set!", "Press " + net.aeroclient.gui.clickgui.ClickGuiScreen.menuKeyName() + " in game to open the Aero menu.");
	}

	// ---------------- the choices ----------------

	private static Module mod(String name) {
		return AeroClient.MODULES.getModule(name);
	}

	private static NumberSetting blurSetting() {
		Module mb = mod("Motion Blur");
		Setting<?> s = mb == null ? null : mb.getSetting("Amount");
		return s instanceof NumberSetting ? (NumberSetting) s : null;
	}

	private static int blurAmount() {
		NumberSetting s = blurSetting();
		return s == null ? 40 : s.getInt();
	}

	private void setBlur(int choice) {
		this.blurChoice = choice;
		Module mb = mod("Motion Blur");
		if (mb != null) {
			if (choice > 0) {
				NumberSetting s = blurSetting();
				if (s != null) {
					s.set((double) BLUR_AMOUNT[choice]);
				}
			}
			mb.setEnabled(choice > 0);
		}
		ConfigManager.markDirty();
	}

	private int guiScale() {
		return this.mc.gameSettings.guiScale;
	}

	private void applyScale(int scale) {
		if (scale == this.mc.gameSettings.guiScale) {
			return;
		}
		this.mc.gameSettings.guiScale = scale;
		this.mc.gameSettings.saveOptions();
		ScaledResolution sr = new ScaledResolution(this.mc);
		this.setWorldAndResolution(this.mc, sr.getScaledWidth(), sr.getScaledHeight());
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		Theme.pause(); // the sky keeps its real colors
		AeroMenuBackground.draw(this.mc, this.width, this.height, mouseX, mouseY);
		Theme.resume();
		RenderUtil.rect(0, 0, this.width, this.height, 0xB80B0F15); // (the light look turns these colors light)
		float a = this.appear.update(true);
		long since = SetupWidgets.now() - this.pageShownAt;
		float t = Animation.easeOut(Animation.clamp01(since / 240.0F));
		float ca = a * t;
		int textColor = 0xFFFFFFFF;
		int faded = 0xFF9AA6B6;

		GlStateManager.pushMatrix();
		GlStateManager.translate((1.0F - t) * 16.0F * this.direction, 0.0F, 0.0F);
		if (this.page != Page.DONE) {
			Widgets.textCentered(this.fontRendererObj, this.page.over, cx(), 12, faded, ca);
			GlStateManager.pushMatrix();
			GlStateManager.translate(cx(), 24, 0.0F);
			GlStateManager.scale(2.0F, 2.0F, 1.0F);
			TextUtil.drawCentered(this.fontRendererObj, this.page.title, 0, 0, Widgets.fade(textColor, ca));
			GlStateManager.popMatrix();
		}
		switch (this.page) {
			case LOOK:
				drawLook(mouseX, mouseY, ca, textColor, faded);
				break;
			case MODS:
				drawMods(mouseX, mouseY, ca, textColor);
				break;
			case BLUR:
				drawBlur(mouseX, mouseY, ca, textColor, faded);
				break;
			default:
				drawDone(ca, textColor, faded);
				break;
		}
		GlStateManager.popMatrix();

		// the dots, between Back and Next
		float dy = this.height - 18, dx = cx() - 3 * 9 / 2.0F;
		for (int i = 0; i < 4; i++) {
			boolean now = i == this.page.ordinal();
			RenderUtil.circle(dx + i * 9 + 1.5F, dy, now ? 3.0F : 2.5F,
					Widgets.fade(now ? textColor : 0xFF4A5567, a));
		}
		for (SetupWidgets.Button b : this.buttons) {
			b.draw(this.fontRendererObj, mouseX, mouseY, a);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	/** A choice button: rounded, with a little icon; the picked one is filled with the accent color. */
	private void choice(float x, float y, float w, float h, String label, PixelIcons.Icon icon, boolean on, int mx,
			int my, float a) {
		boolean over = Widgets.inside(mx, my, x, y, w, h);
		int border = on ? Theme.accent : over ? 0xFF5B6B80 : 0xFF3A4658;
		RenderUtil.roundedRect(x, y, w, h, 5.0F, Widgets.fade(border, a));
		RenderUtil.roundedRect(x + 1, y + 1, w - 2, h - 2, 4.0F,
				Widgets.fade(on ? Theme.mix(0xFF101722, Theme.accent, 0.45F) : 0xFF141B25, a));
		float tw = this.fontRendererObj.getStringWidth(label) + (icon != null ? 12 : 0);
		float tx = x + (w - tw) / 2.0F;
		if (icon != null) {
			icon.draw(tx, y + (h - 8) / 2.0F, 1.0F, Widgets.fade(on ? 0xFFFFFFFF : 0xFFB8C2D0, a));
			tx += 12;
		}
		Widgets.text(this.fontRendererObj, label, tx, y + (h - 8) / 2.0F + 1, on ? 0xFFFFFFFF : 0xFFB8C2D0, a);
	}

	private float lookColX() {
		return cx() - 99;
	}

	private void drawLook(int mx, int my, float a, int textColor, int faded) {
		float x = lookColX(), y = top(), g = gap();
		Widgets.text(this.fontRendererObj, "UI Colors", x, y, textColor, a);
		choice(x, y + 11 * g, 95, 17, "Dark", MOON, !Theme.lightMode, mx, my, a);
		choice(x + 103, y + 11 * g, 95, 17, "Light", SUN, Theme.lightMode, mx, my, a);

		float sy = y + 36 * g;
		Widgets.text(this.fontRendererObj, "UI Style", x, sy, textColor, a);
		for (int i = 0; i < 2; i++) {
			float bx = x + i * 103, by = sy + 11 * g;
			boolean on = (i == 0) == AeroButtonStyle.enabled, over = Widgets.inside(mx, my, bx, by, 95, 56);
			RenderUtil.roundedRect(bx, by, 95, 56, 6.0F, Widgets.fade(on ? Theme.accent : over ? 0xFF5B6B80 : 0xFF3A4658, a));
			RenderUtil.roundedRect(bx + 1, by + 1, 93, 54, 5.0F,
					Widgets.fade(on ? Theme.mix(0xFF101722, Theme.accent, 0.3F) : 0xFF141B25, a));
			// a tiny picture of the menus in that style
			int line = Widgets.fade(on ? Theme.accentLight : 0xFF7B8798, a);
			RenderUtil.rect(bx + 8, by + 8, bx + 18, by + 10, line);
			RenderUtil.rect(bx + 8, by + 13, bx + 18, by + 15, line);
			RenderUtil.rect(bx + 8, by + 18, bx + 18, by + 20, line);
			RenderUtil.rect(bx + 24, by + 8, bx + 50, by + 10, Widgets.fade(0xFFE5E7EB, a));
			for (int r = 0; r < 3; r++) {
				for (int c = 0; c < 3; c++) {
					float px = bx + 24 + c * 21, py = by + 15 + r * 8;
					if (i == 0) {
						RenderUtil.roundedRect(px, py, 18, 5, 2.5F, Widgets.fade(r == 0 && c == 0 ? Theme.accent : 0xFF3F4A5C, a));
					} else {
						Theme.pause(); // Minecraft's grey buttons look the same in both looks
						RenderUtil.rect(px, py, px + 18, py + 5, Widgets.fade(0xFF6B6B6B, a));
						RenderUtil.rect(px, py, px + 18, py + 1, Widgets.fade(0xFFA0A0A0, a));
						RenderUtil.rect(px, py + 4, px + 18, py + 5, Widgets.fade(0xFF2A2A2A, a));
						Theme.resume();
					}
				}
			}
			Widgets.textCentered(this.fontRendererObj, i == 0 ? "Aero Glass" : "Minecraft", bx + 47.5F, by + 44,
					on ? 0xFFFFFFFF : 0xFFB8C2D0, a);
		}

		float gy = scaleLabelY();
		Widgets.text(this.fontRendererObj, "GUI Scale", x, gy, textColor, a);
		int shown = this.dragging == 0 && this.pendingScale >= 0 ? this.pendingScale : guiScale();
		slider(x, scaleSliderY(), 150, shown / 4.0F, a);
		valueBox(x + 158, gy + 8 * g, 40, shown == 0 ? "Auto" : String.valueOf(shown), a);
	}

	private float scaleLabelY() {
		return top() + 110 * gap();
	}

	private float scaleSliderY() {
		return scaleLabelY() + 12 * gap();
	}

	private void slider(float x, float y, float w, float f, float a) {
		f = Math.max(0, Math.min(1, f));
		RenderUtil.roundedRect(x, y - 1.5F, w, 3, 1.5F, Widgets.fade(0xFF4A5567, a));
		RenderUtil.roundedRect(x, y - 1.5F, Math.max(3, w * f), 3, 1.5F, Widgets.fade(Theme.accent, a));
		RenderUtil.circle(x + w * f, y, 4.5F, Widgets.fade(Theme.accent, a));
		RenderUtil.circle(x + w * f, y, 2.5F, Widgets.fade(0xFFFFFFFF, a));
	}

	private void valueBox(float x, float y, float w, String text, float a) {
		RenderUtil.roundedRect(x, y, w, 14, 4.0F, Widgets.fade(0xFF3A4658, a));
		RenderUtil.roundedRect(x + 1, y + 1, w - 2, 12, 3.0F, Widgets.fade(0xFF141B25, a));
		Widgets.textCentered(this.fontRendererObj, text, x + w / 2.0F, y + 3, 0xFFE5E7EB, a);
	}

	private void drawMods(int mx, int my, float a, int textColor) {
		float x = lookColX(), y = top(), g = gap();
		for (int i = 0; i < MODS.length; i++) {
			Module m = mod(MODS[i][0]);
			float ry = y + i * 36 * g;
			Widgets.text(this.fontRendererObj, MODS[i][1], x, ry, textColor, a);
			boolean on = m != null && m.isEnabled();
			choice(x, ry + 11 * g, 95, 17, "Enabled", ON, on, mx, my, a);
			choice(x + 103, ry + 11 * g, 95, 17, "Disabled", OFF, !on, mx, my, a);
		}
	}

	private float blurCardW() {
		return Math.min(122, (this.width - 40 - 16) / 3.0F);
	}

	private float blurCardX(int i) {
		float w = blurCardW();
		return cx() - (w * 3 + 16) / 2.0F + i * (w + 8);
	}

	private void drawBlur(int mx, int my, float a, int textColor, int faded) {
		float y = top() - 4, w = blurCardW(), h = 64, g = gap();
		for (int i = 0; i < 3; i++) {
			float x = blurCardX(i);
			boolean on = this.blurChoice == i, over = Widgets.inside(mx, my, x, y, w, h);
			RenderUtil.roundedRect(x, y, w, h, 6.0F, Widgets.fade(on ? Theme.accent : over ? 0xFF5B6B80 : 0xFF3A4658, a));
			RenderUtil.roundedRect(x + 1, y + 1, w - 2, h - 2, 5.0F,
					Widgets.fade(on ? Theme.mix(0xFF101722, Theme.accent, 0.28F) : 0xFF141B25, a));
			(i == 0 ? OFF : i == 1 ? PixelIcons.PERFORMANCE : PixelIcons.STAR).draw(x + 7, y + 7, 1.0F,
					Widgets.fade(0xFFFFFFFF, a));
			Widgets.text(this.fontRendererObj, BLUR_NAMES[i], x + 19, y + 7, 0xFFFFFFFF, a);
			List<String> lines = this.fontRendererObj.listFormattedStringToWidth(BLUR_TEXTS[i], (int) w - 14);
			for (int l = 0; l < Math.min(2, lines.size()); l++) {
				Widgets.text(this.fontRendererObj, lines.get(l), x + 7, y + 21 + l * 10, 0xFF9AA6B6, a);
			}
			String tag = BLUR_TAGS[i];
			float tw = this.fontRendererObj.getStringWidth(tag) + 10;
			RenderUtil.roundedRect(x + (w - tw) / 2.0F, y + h - 15, tw, 11, 3.0F, Widgets.fade(0xFF0B0F15, a));
			Widgets.textCentered(this.fontRendererObj, tag, x + w / 2.0F, y + h - 13, BLUR_TAG_COLORS[i], a);
		}
		float sy = y + h + 10 * g, sx = blurCardX(0);
		Widgets.text(this.fontRendererObj, "Blur Strength", sx, sy, textColor, a);
		boolean off = this.blurChoice == 0;
		int amount = blurAmount();
		slider(sx, sy + 14 * g, 150, off ? 0 : (amount - 10) / 80.0F, off ? a * 0.4F : a);
		valueBox(sx + 158, sy + 7 * g, 40, off ? "Off" : amount + "%", a);
		// a little preview: blocks sliding past, with trails as long as the blur
		float pw = blurCardX(2) + blurCardW() - (sx + 206);
		float py = sy - 2, ph = 30 * g + 6;
		if (pw >= 70) {
			float px = sx + 206;
			RenderUtil.pushClip(px, py, px + pw, py + ph);
			Theme.pause();
			RenderUtil.rect(px, py, px + pw, py + ph, Widgets.fade(0xFF5DA0E6, a));
			RenderUtil.rect(px, py + ph * 0.62F, px + pw, py + ph, Widgets.fade(0xFF4B8A3C, a));
			long now = SetupWidgets.now();
			for (int b = 0; b < 3; b++) {
				float bx = px + ((now / 12.0F + b * pw / 3.0F) % (pw + 20)) - 10, by = py + ph * 0.62F - 10 - b % 2 * 3;
				int trails = off ? 0 : Math.round(amount / 15.0F);
				for (int k = trails; k >= 0; k--) {
					float alpha = k == 0 ? 1.0F : 0.45F * (1.0F - k / (float) (trails + 1));
					RenderUtil.rect(bx - k * 3, by, bx - k * 3 + 10, by + 10, Widgets.fade(b == 1 ? 0xFFE7C07A : 0xFF8B5A2B, a * alpha));
				}
			}
			Widgets.text(this.fontRendererObj, "Preview", px + 3, py + 3, 0xCCFFFFFF, a);
			Theme.resume();
			RenderUtil.popClip();
		}
	}

	private void drawDone(float a, int textColor, int faded) {
		float y = Math.max(30, this.height / 2.0F - 70);
		// a badge with a check mark
		RenderUtil.circle(cx(), y + 26, 24, Widgets.fade(textColor, a));
		RenderUtil.circle(cx(), y + 26, 21.5F, Widgets.fade(0xFF141B25, a));
		PixelIcons.CHECK.drawCentered(cx(), y + 26, 3.0F, Widgets.fade(Theme.accentLight, a));
		GlStateManager.pushMatrix();
		GlStateManager.translate(cx(), y + 62, 0.0F);
		GlStateManager.scale(2.0F, 2.0F, 1.0F);
		TextUtil.drawCentered(this.fontRendererObj, "All Done!", 0, 0, Widgets.fade(textColor, a));
		GlStateManager.popMatrix();
		String[] lines = { "That's all for now. Thanks for choosing Aero Client!",
				"Press Right Shift in a game to open the Aero menu and its 152 mods." };
		for (int i = 0; i < lines.length; i++) {
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, lines[i], cx(), y + 86 + i * 11, this.width - 20,
					Widgets.fade(faded, a));
		}
	}

	// ---------------- mouse and keys ----------------

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		if (button != 0) {
			return;
		}
		for (SetupWidgets.Button b : new ArrayList<>(this.buttons)) {
			if (b.click(mx, my)) {
				return;
			}
		}
		float x = lookColX(), y = top(), g = gap();
		switch (this.page) {
			case LOOK:
				for (int i = 0; i < 2; i++) {
					if (Widgets.inside(mx, my, x + i * 103, y + 11 * g, 95, 17)) {
						Theme.lightMode = i == 1;
						Theme.themeChanged();
						ConfigManager.markDirty();
						Widgets.click(1.0F);
						return;
					}
					if (Widgets.inside(mx, my, x + i * 103, y + 47 * g, 95, 56)) {
						AeroButtonStyle.enabled = i == 0;
						ConfigManager.markDirty();
						Widgets.click(1.0F);
						return;
					}
				}
				if (Widgets.inside(mx, my, x - 6, scaleSliderY() - 7, 162, 14)) {
					this.dragging = 0;
					dragTo(mx);
				}
				break;
			case MODS:
				for (int i = 0; i < MODS.length; i++) {
					float ry = y + i * 36 * g + 11 * g;
					for (int k = 0; k < 2; k++) {
						if (Widgets.inside(mx, my, x + k * 103, ry, 95, 17)) {
							Module m = mod(MODS[i][0]);
							if (m != null) {
								m.setEnabled(k == 0);
								ConfigManager.markDirty();
							}
							Widgets.click(k == 0 ? 1.1F : 0.9F);
							return;
						}
					}
				}
				break;
			case BLUR:
				float by = top() - 4;
				for (int i = 0; i < 3; i++) {
					if (Widgets.inside(mx, my, blurCardX(i), by, blurCardW(), 64)) {
						setBlur(i);
						Widgets.click(1.0F);
						return;
					}
				}
				float sy = by + 64 + 10 * g + 14 * g, sx = blurCardX(0);
				if (Widgets.inside(mx, my, sx - 6, sy - 7, 162, 14)) {
					if (this.blurChoice == 0) {
						setBlur(1);
					}
					this.dragging = 1;
					dragTo(mx);
				}
				break;
			default:
				break;
		}
	}

	private void dragTo(int mx) {
		float f;
		if (this.dragging == 0) {
			f = (mx - lookColX()) / 150.0F;
			this.pendingScale = Math.max(0, Math.min(4, Math.round(f * 4)));
		} else if (this.dragging == 1) {
			f = (mx - blurCardX(0)) / 150.0F;
			NumberSetting s = blurSetting();
			if (s != null) {
				s.setFraction(Math.max(0, Math.min(1, f)));
				this.blurChoice = s.getInt() >= 45 ? 2 : 1;
				ConfigManager.markDirty();
			}
		}
	}

	@Override
	protected void mouseClickMove(int mx, int my, int button, long timeSinceLastClick) {
		if (this.dragging >= 0) {
			dragTo(mx);
		}
	}

	@Override
	protected void mouseReleased(int mx, int my, int state) {
		if (this.dragging == 0 && this.pendingScale >= 0) {
			int s = this.pendingScale;
			this.dragging = -1;
			this.pendingScale = -1;
			applyScale(s); // the screen changes size, so only when you let go
			return;
		}
		this.dragging = -1;
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 28 || keyCode == 156) { // Enter
			next();
		} else if (keyCode == 1) { // Escape: one page back
			back();
		}
	}
}
