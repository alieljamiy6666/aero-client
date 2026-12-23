package net.aeroclient.gui;

import java.io.IOException;
import java.util.List;

import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.onboarding.Onboarding;
import net.aeroclient.server.ServerStatus;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * The welcome guide new players see once, the first time Aero Client starts:
 * three short pages, each with a small moving picture.
 * <ol>
 * <li>Right Shift opens the Aero menu.</li>
 * <li>The HUD editor moves things around the screen.</li>
 * <li>The Join button gets you onto Youth Center SMP in one click.</li>
 * </ol>
 * It can be opened again from Aero Settings.
 */
public class AeroWelcomeScreen extends GuiScreen {

	private static final int ID_SKIP = 0, ID_BACK = 1, ID_NEXT = 2;
	private static final int PAGES = 3;
	private static final String[] TITLES = { "Press Right Shift", "Move your HUD", "Play in one click" };
	private static final String[] TEXTS = {
			"This opens the Aero menu. Click a module to turn it on or off, and click its gear to change its settings.",
			"In the Aero menu, press the move button at the top. Then drag things anywhere, and scroll to resize them.",
			"Press Join on the title screen to hop onto Youth Center SMP. Want another server? Multiplayer works too." };

	/** A small mouse pointer: 'o' is the dark outline, 'f' the white inside. */
	private static final String[] CURSOR = {
			"o......",
			"oo.....",
			"ofo....",
			"offo...",
			"offfo..",
			"offffo.",
			"offfffo",
			"offoooo",
			"oo.of..",
			"o...of.",
			".....o." };
	private static final PixelIcons.Icon CURSOR_OUTLINE = pick(CURSOR, 'o'), CURSOR_FILL = pick(CURSOR, 'f');

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(300.0F);
	private int page = 0;
	private int direction = 1;
	private long pageShownAt = Minecraft.getSystemTime();
	private float panelX, panelY, panelW, panelH, artX, artY, artW, artH;
	private GuiButton backButton, nextButton;
	private FeaturedServerButton joinPreview;

	public AeroWelcomeScreen(GuiScreen parent) {
		this.parent = parent;
	}

	private static PixelIcons.Icon pick(String[] picture, char c) {
		String[] rows = new String[picture.length];
		for (int i = 0; i < picture.length; i++) {
			rows[i] = picture[i].replace('#', '.').replace(c, '#').replaceAll("[^#]", ".");
		}
		return PixelIcons.Icon.of(rows);
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(340, this.width - 16);
		this.panelH = Math.min(226, this.height - 12);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = (this.height - this.panelH) / 2.0F;
		this.artX = this.panelX + 14;
		this.artY = this.panelY + 14;
		this.artW = this.panelW - 28;
		this.artH = Math.max(60, this.panelH - 14 - 98);
		int by = (int) (this.panelY + this.panelH) - 28;
		int right = (int) (this.panelX + this.panelW) - 12;
		this.buttonList.add(new GuiButton(ID_SKIP, (int) this.panelX + 12, by, 56, 20, "Skip"));
		this.nextButton = new GuiButton(ID_NEXT, right - 80, by, 80, 20, "");
		this.backButton = new GuiButton(ID_BACK, right - 80 - 4 - 56, by, 56, 20, "Back");
		this.buttonList.add(this.backButton);
		this.buttonList.add(this.nextButton);
		this.joinPreview = new FeaturedServerButton(-1, 0, 0, Math.min(200, (int) this.artW - 20));
		updateButtons();
	}

	private void updateButtons() {
		this.backButton.enabled = this.page > 0;
		this.nextButton.displayString = this.page == PAGES - 1 ? "Let's play!" : "Next";
	}

	private void goTo(int newPage) {
		if (newPage < 0 || newPage >= PAGES || newPage == this.page) {
			return;
		}
		this.direction = newPage > this.page ? 1 : -1;
		this.page = newPage;
		this.pageShownAt = Minecraft.getSystemTime();
		updateButtons();
	}

	private void finish() {
		Onboarding.welcomeDone();
		this.mc.displayGuiScreen(this.parent);
		Toasts.info("You're all set!", "Press " + net.aeroclient.gui.clickgui.ClickGuiScreen.menuKeyName() + " any time to open the Aero menu.");
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_SKIP) {
			finish();
		} else if (button.id == ID_BACK) {
			goTo(this.page - 1);
		} else if (button.id == ID_NEXT) {
			if (this.page == PAGES - 1) {
				finish();
			} else {
				goTo(this.page + 1);
			}
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) { // Escape: same as Skip
			finish();
		} else if (keyCode == 205 || keyCode == 28 || keyCode == 156) { // right arrow or Enter
			actionPerformed(this.nextButton);
		} else if (keyCode == 203) { // left arrow
			goTo(this.page - 1);
		}
	}

	@Override
	public void updateScreen() {
		ServerStatus.FEATURED.update(); // live numbers for the Join button picture
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float py = (1.0F - a) * 12.0F;
		AeroPanel.draw(this.panelX, this.panelY + py, this.panelW, this.panelH, a);

		long since = Minecraft.getSystemTime() - this.pageShownAt;
		float t = Animation.easeOut(Animation.clamp01(since / 260.0F));
		float slide = (1.0F - t) * 18.0F * this.direction;
		float contentAlpha = a * t;

		// the picture
		AeroPanel.inset(this.artX, this.artY + py, this.artW, this.artH, 8, a);
		RenderUtil.pushClip(this.artX + 1, this.artY + py + 1, this.artX + this.artW - 1, this.artY + py + this.artH - 1);
		GlStateManager.pushMatrix();
		GlStateManager.translate(slide, py, 0.0F);
		long anim = Minecraft.getSystemTime() - this.pageShownAt;
		if (contentAlpha > 0.05F) {
			if (this.page == 0) {
				drawMenuPicture(anim, contentAlpha);
			} else if (this.page == 1) {
				drawHudPicture(anim, contentAlpha);
			} else {
				drawJoinPicture(anim, contentAlpha);
			}
		}
		GlStateManager.popMatrix();
		RenderUtil.popClip();

		// the words
		float textY = this.artY + this.artH + py + 9;
		float cx = this.width / 2.0F + slide;
		TextUtil.drawCentered(this.fontRendererObj, TITLES[this.page], cx, textY, Theme.withAlpha(Theme.accentLight, contentAlpha));
		List<String> lines = this.fontRendererObj.listFormattedStringToWidth(TEXTS[this.page], (int) this.panelW - 36);
		for (int i = 0; i < lines.size() && i < 3; i++) {
			TextUtil.drawCentered(this.fontRendererObj, lines.get(i), cx, textY + 14 + i * 10,
					Theme.withAlpha(Theme.text, contentAlpha));
		}

		// page dots
		float dotsY = this.panelY + this.panelH - 18 + py;
		float dotsX = this.backButton.xPosition - 10 - (PAGES * 10);
		float skipEnd = this.panelX + 12 + 56;
		dotsX = Math.max(dotsX, skipEnd + 8);
		for (int i = 0; i < PAGES; i++) {
			boolean current = i == this.page;
			float x = dotsX + i * 10;
			RenderUtil.pill(x, dotsY - 2, current ? 8 : 4, 4, Theme.withAlpha(current ? Theme.accent : 0xFF3B4555, a));
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	/** Page 1: a Right Shift key that gets pressed, and the Aero menu popping open. */
	private void drawMenuPicture(long anim, float alpha) {
		FontRenderer font = this.fontRendererObj;
		float cx = this.artX + this.artW / 2.0F, cy = this.artY + this.artH / 2.0F;
		long cycle = anim % 2400L;
		boolean pressed = cycle > 300L && cycle < 520L;
		float open = cycle < 420L ? 0.0F : (cycle > 2100L ? 1.0F - Animation.clamp01((cycle - 2100L) / 250.0F)
				: Animation.easeOut(Animation.clamp01((cycle - 420L) / 220.0F)));

		// the key
		float kw = 82, kh = 28, kx = cx - kw - 34, ky = cy - kh / 2.0F;
		float press = pressed ? 2.0F : 0.0F;
		RenderUtil.roundedRect(kx, ky + 3, kw, kh, 7, Theme.withAlpha(0xFF070A0F, alpha));
		RenderUtil.roundedRect(kx, ky + press, kw, kh - 1, 7,
				Theme.withAlpha(pressed ? Theme.accent : 0xFF3B4B61, alpha));
		RenderUtil.roundedRectGradient(kx + 1, ky + press + 1, kw - 2, kh - 3, 6,
				Theme.withAlpha(pressed ? 0xFF22324A : 0xFF263142, alpha), Theme.withAlpha(0xFF161D28, alpha));
		TextUtil.drawCentered(font, "Right Shift", kx + kw / 2.0F, ky + press + 9, Theme.withAlpha(0xFFFFFFFF, alpha));
		if (pressed) {
			RenderUtil.glow(kx, ky + press, kw, kh - 1, 7, 8, Theme.withAlpha(Theme.accent, 0.5F * alpha));
		}

		// an arrow
		PixelIcons.PLAY.drawCentered(cx - 18, cy, 1.0F, Theme.withAlpha(Theme.textFaded, alpha * (0.4F + 0.6F * open)));

		// the menu
		if (open > 0.01F) {
			float mw = 120, mh = 78, mx = cx - 4, my = cy - mh / 2.0F;
			float s = 0.85F + 0.15F * open;
			GlStateManager.pushMatrix();
			GlStateManager.translate(mx, cy, 0.0F);
			GlStateManager.scale(s, s, 1.0F);
			GlStateManager.translate(-mx, -cy, 0.0F);
			float ma = alpha * open;
			RenderUtil.shadow(mx, my + 1, mw, mh, 7, 6, Theme.withAlpha(0xFF000000, 0.5F * ma));
			RenderUtil.roundedRect(mx, my, mw, mh, 7, Theme.withAlpha(0xFF2B3646, ma));
			RenderUtil.roundedRect(mx + 1, my + 1, mw - 2, mh - 2, 6, Theme.withAlpha(0xFF111720, ma));
			AeroBranding.drawEmblem(this.mc, (int) mx + 6, (int) my + 5, 10, ma);
			font.drawStringWithShadow("Aero Client", mx + 20, my + 6, Theme.withAlpha(Theme.accentLight, ma));
			String[] names = { "Fullbright", "Zoom", "Keystrokes" };
			boolean secondOn = cycle > 1150L;
			for (int i = 0; i < names.length; i++) {
				float ry = my + 20 + i * 18;
				RenderUtil.roundedRect(mx + 5, ry, mw - 10, 15, 5, Theme.withAlpha(0xFF1A2230, ma));
				font.drawStringWithShadow(names[i], mx + 10, ry + 4, Theme.withAlpha(Theme.text, ma));
				boolean on = i == 0 || (i == 1 && secondOn);
				float sx = mx + mw - 26, sy = ry + 4;
				RenderUtil.pill(sx, sy, 16, 7, Theme.withAlpha(on ? Theme.accent : 0xFF3B4555, ma));
				RenderUtil.circle(on ? sx + 12.5F : sx + 3.5F, sy + 3.5F, 2.5F, Theme.withAlpha(0xFFF8FAFC, ma));
			}
			if (cycle > 800L && cycle < 1500L) { // the pointer clicks the Zoom switch
				drawCursor(mx + mw - 17, my + 20 + 18 + 7, ma);
			}
			GlStateManager.popMatrix();
		}
	}

	/** Page 2: a little game screen where the pointer drags a HUD box around. */
	private void drawHudPicture(long anim, float alpha) {
		FontRenderer font = this.fontRendererObj;
		float sw = Math.min(210, this.artW - 24), sh = Math.min(96, this.artH - 16);
		float sx = this.artX + (this.artW - sw) / 2.0F, sy = this.artY + (this.artH - sh) / 2.0F;
		RenderUtil.roundedRect(sx - 1, sy - 1, sw + 2, sh + 2, 5, Theme.withAlpha(0xFF2E3A4B, alpha));
		RenderUtil.pushClip(sx, sy, sx + sw, sy + sh);
		RenderUtil.gradientV(sx, sy, sx + sw, sy + sh - 16, Theme.withAlpha(0xFF3A6EA5, alpha), Theme.withAlpha(0xFF9CCDEB, alpha));
		RenderUtil.rect(sx, sy + sh - 16, sx + sw, sy + sh - 12, Theme.withAlpha(0xFF5A9C3A, alpha));
		RenderUtil.rect(sx, sy + sh - 12, sx + sw, sy + sh, Theme.withAlpha(0xFF7A5230, alpha));

		// a box that stays put
		hudBox(font, "FPS: 60", sx + 4, sy + 4, 1.0F, false, alpha);

		// the box being dragged (and then resized with the scroll wheel)
		long cycle = anim % 3600L;
		float move;
		if (cycle < 400L) {
			move = 0.0F;
		} else if (cycle < 1400L) {
			move = Animation.easeInOut((cycle - 400L) / 1000.0F);
		} else if (cycle < 2600L) {
			move = 1.0F;
		} else if (cycle < 3400L) {
			move = 1.0F - Animation.easeInOut((cycle - 2600L) / 800.0F);
		} else {
			move = 0.0F;
		}
		float scale = 1.0F;
		if (cycle >= 1600L && cycle < 2400L) { // scroll: grows, then shrinks back
			float p = (cycle - 1600L) / 800.0F;
			scale = 1.0F + 0.35F * (float) Math.sin(p * Math.PI);
		}
		float bx = sx + 8 + (sw - 66) * move, by = sy + sh - 36 - (sh - 58) * move;
		boolean grabbed = cycle >= 400L && cycle < 2400L;
		hudBox(font, "CPS: 8", bx, by, scale, grabbed, alpha);
		if (grabbed && cycle < 1400L) { // a snap line in the middle
			float mid = sx + sw / 2.0F;
			if (Math.abs(bx + 24 - mid) < 14) {
				RenderUtil.rect(mid, sy, mid + 1, sy + sh, Theme.withAlpha(Theme.accentLight, 0.6F * alpha));
			}
		}
		RenderUtil.popClip();
		drawCursor(bx + 20, by + 8, alpha);
		if (cycle >= 1600L && cycle < 2400L) {
			TextUtil.drawCentered(font, "scroll", bx + 26, by - 12, Theme.withAlpha(0xFFFFFFFF, alpha));
		}
	}

	private void hudBox(FontRenderer font, String text, float x, float y, float scale, boolean selected, float alpha) {
		float w = font.getStringWidth(text) + 8, h = 15;
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		if (selected) {
			RenderUtil.roundedRect(-1, -1, w + 2, h + 2, 4, Theme.withAlpha(Theme.accent, alpha));
		}
		RenderUtil.roundedRect(0, 0, w, h, 3, Theme.withAlpha(0xFF101419, 0.8F * alpha));
		font.drawStringWithShadow(text, 4, 4, Theme.withAlpha(0xFFFFFFFF, alpha));
		GlStateManager.popMatrix();
	}

	/** Page 3: the real Join button (with live numbers), and the pointer clicking it. */
	private void drawJoinPicture(long anim, float alpha) {
		FeaturedServerButton b = this.joinPreview;
		b.xPosition = (int) (this.artX + (this.artW - b.width) / 2.0F);
		b.yPosition = (int) (this.artY + this.artH / 2.0F - FeaturedServerButton.HEIGHT / 2.0F - 4);
		long cycle = anim % 2800L;
		float targetX = b.xPosition + b.width - 14, targetY = b.yPosition + FeaturedServerButton.HEIGHT / 2.0F;
		float startX = this.artX + this.artW - 20, startY = this.artY + this.artH - 10;
		float p = Animation.easeInOut(Animation.clamp01((cycle - 200L) / 900.0F));
		float px = startX + (targetX - startX) * p, py = startY + (targetY - startY) * p;
		int fakeMouseX = p > 0.95F ? (int) px : -1000, fakeMouseY = p > 0.95F ? (int) py : -1000;
		if (alpha > 0.5F) { // drawn as if the mouse were where the pointer is
			b.func_191745_a(this.mc, fakeMouseX, fakeMouseY, 0.0F);
		}
		if (cycle > 1150L && cycle < 1650L) { // the click: a ring spreads out
			float r = (cycle - 1150L) / 500.0F;
			RenderUtil.roundedOutline(targetX - 4 - 10 * r, targetY - 4 - 10 * r, 8 + 20 * r, 8 + 20 * r, 4 + 10 * r, 1.5F,
					Theme.withAlpha(0xFFFFFFFF, (1.0F - r) * alpha));
		}
		drawCursor(px, py, alpha);
		TextUtil.drawCentered(this.fontRendererObj, "That's it, one click!", this.artX + this.artW / 2.0F,
				b.yPosition + FeaturedServerButton.HEIGHT + 8, Theme.withAlpha(Theme.textFaded, alpha));
	}

	private void drawCursor(float x, float y, float alpha) {
		CURSOR_OUTLINE.draw(Math.round(x), Math.round(y), 1.0F, Theme.withAlpha(0xFF0B0F15, alpha));
		CURSOR_FILL.draw(Math.round(x), Math.round(y), 1.0F, Theme.withAlpha(0xFFFFFFFF, alpha));
	}
}
