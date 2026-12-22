package net.aeroclient.social;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

/**
 * "Are you sure?" before Aero Client turns on your microphone or shares your
 * screen: a call, answering one, sharing your screen and joining the party's
 * voice chat all ask first. A green note (with a lock) can say what stays
 * private. It pops in over whatever was open and goes back to it after.
 */
public class AeroAskScreen extends GuiScreen {

	private final GuiScreen parent;
	private final PixelIcons.Icon icon;
	private final String title, body, yes, no;
	private final String warning;
	private final Runnable onYes;
	private final long opened = System.currentTimeMillis();
	private List<String> lines = new ArrayList<>(), warnLines = new ArrayList<>();
	private float cardX, cardY, cardW, cardH, yesX, noX, btnY, btnW;
	private boolean closing = false;

	private AeroAskScreen(GuiScreen parent, PixelIcons.Icon icon, String title, String body, String warning, String yes,
			String no, Runnable onYes) {
		this.parent = parent;
		this.icon = icon;
		this.title = title;
		this.body = body;
		this.warning = warning;
		this.yes = yes;
		this.no = no;
		this.onYes = onYes;
	}

	/** Asks over the screen that's open now. {@code warning} (a privacy note, may be null) shows in a green box. */
	public static void ask(PixelIcons.Icon icon, String title, String body, String warning, String yes, Runnable onYes) {
		Minecraft mc = Minecraft.getMinecraft();
		GuiScreen now = mc.currentScreen instanceof AeroAskScreen ? ((AeroAskScreen) mc.currentScreen).parent : mc.currentScreen;
		mc.displayGuiScreen(new AeroAskScreen(now, icon, title, body, warning, yes, "Cancel", onYes));
	}

	@Override
	public void initGui() {
		if (this.parent != null) {
			this.parent.setWorldAndResolution(this.mc, this.width, this.height);
		}
		this.cardW = Math.min(this.width - 20, 260);
		float inner = this.cardW - 28;
		this.lines = wrap(this.body, inner);
		this.warnLines = this.warning == null ? new ArrayList<>() : wrap(this.warning, inner - 16);
		this.cardH = 64 + this.lines.size() * 10 + (this.warnLines.isEmpty() ? 0 : this.warnLines.size() * 10 + 14) + 30;
		this.cardX = (this.width - this.cardW) / 2.0F;
		this.cardY = (this.height - this.cardH) / 2.0F;
		this.btnW = (this.cardW - 28 - 8) / 2.0F;
		this.noX = this.cardX + 14;
		this.yesX = this.noX + this.btnW + 8;
		this.btnY = this.cardY + this.cardH - 30;
	}

	private List<String> wrap(String text, float width) {
		List<String> out = new ArrayList<>();
		for (String para : text.split("\n")) {
			out.addAll(this.fontRendererObj.listFormattedStringToWidth(para, Math.max(40, (int) width)));
		}
		return out;
	}

	private float shown() {
		float t = Math.min(1.0F, (System.currentTimeMillis() - this.opened) / 220.0F);
		return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t); // eases out
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		if (this.parent != null) {
			try {
				this.parent.drawScreen(-1000, -1000, partialTicks);
			} catch (Throwable t) {
				this.drawDefaultBackground();
			}
		} else {
			this.drawDefaultBackground();
		}
		Theme.pause();
		float a = shown();
		RenderUtil.rect(0, 0, this.width, this.height, Theme.withAlpha(0xFF05070B, 0.62F * a));
		float scale = 0.9F + 0.1F * a;
		net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
		float cx = this.cardX + this.cardW / 2.0F, cy = this.cardY + this.cardH / 2.0F;
		net.lax1dude.eaglercraft.opengl.GlStateManager.translate(cx, cy, 0);
		net.lax1dude.eaglercraft.opengl.GlStateManager.scale(scale, scale, 1);
		net.lax1dude.eaglercraft.opengl.GlStateManager.translate(-cx, -cy, 0);
		float mx = (mouseX - cx) / scale + cx, my = (mouseY - cy) / scale + cy;

		Widgets.panel(this.cardX, this.cardY, this.cardW, this.cardH, 12.0F, 0xFF2B3646, 0xFF18202B, 0xFF0F141B, 18.0F, 0, a);
		// the icon in a glowing circle
		float ix = cx, iy = this.cardY + 22;
		RenderUtil.glow(ix - 13, iy - 13, 26, 26, 13, 6, Theme.withAlpha(Theme.accent, 0.35F * a));
		RenderUtil.circle(ix, iy, 13, Theme.withAlpha(Theme.mix(Theme.accent, 0xFF0B1220, 0.55F), a));
		RenderUtil.roundedOutline(ix - 13, iy - 13, 26, 26, 13, 1.0F, Theme.withAlpha(Theme.accent, 0.8F * a));
		if (this.icon != null) {
			this.icon.drawCentered(ix, iy, 2.0F, Theme.withAlpha(0xFFFFFFFF, a));
		}
		Widgets.textCentered(this.fontRendererObj, this.title, cx, this.cardY + 42, 0xFFFFFFFF, a);
		float y = this.cardY + 56;
		for (String l : this.lines) {
			Widgets.textCentered(this.fontRendererObj, l, cx, y, Theme.textFaded, a);
			y += 10;
		}
		if (!this.warnLines.isEmpty()) {
			y += 4;
			float wh = this.warnLines.size() * 10 + 8;
			RenderUtil.roundedRect(this.cardX + 14, y, this.cardW - 28, wh, 6, Theme.withAlpha(0xFF22C55E, 0.12F * a));
			RenderUtil.roundedOutline(this.cardX + 14, y, this.cardW - 28, wh, 6, 1.0F, Theme.withAlpha(0xFF22C55E, 0.5F * a));
			PixelIcons.LOCK.draw(this.cardX + 19, y + 5, 1.0F, Theme.withAlpha(0xFF4ADE80, a));
			float ty = y + 4;
			for (String l : this.warnLines) {
				Widgets.text(this.fontRendererObj, l, this.cardX + 30, ty, 0xFFBBF7D0, a);
				ty += 10;
			}
		}
		button(this.noX, this.no, false, mx, my, a);
		button(this.yesX, this.yes, true, mx, my, a);
		net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
		Theme.resume();
	}

	private void button(float x, String label, boolean main, float mx, float my, float a) {
		boolean hover = Widgets.inside(mx, my, x, this.btnY, this.btnW, 18);
		int fill = main ? (hover ? Theme.accentLight : Theme.accent) : (hover ? 0xFF263142 : 0xFF1C2532);
		if (main) {
			fill = Theme.mix(fill, 0xFF000000, 0.22F); // readable white text
		}
		RenderUtil.roundedRect(x, this.btnY, this.btnW, 18, 9, Theme.withAlpha(fill, a));
		if (!main) {
			RenderUtil.roundedOutline(x, this.btnY, this.btnW, 18, 9, 1.0F, Theme.withAlpha(0xFF2B3646, a));
		}
		Widgets.textCentered(this.fontRendererObj, label, x + this.btnW / 2.0F, this.btnY + 5, 0xFFFFFFFF, a);
		if (hover) {
			Widgets.handCursor();
		}
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) {
		if (button != 0 || this.closing) {
			return;
		}
		if (Widgets.inside(mouseX, mouseY, this.yesX, this.btnY, this.btnW, 18)) {
			Widgets.click(1.2F);
			this.closing = true;
			this.mc.displayGuiScreen(this.parent);
			this.onYes.run(); // right away, while the click still counts (the browser asks for the mic/screen)
		} else if (Widgets.inside(mouseX, mouseY, this.noX, this.btnY, this.btnW, 18)
				|| !Widgets.inside(mouseX, mouseY, this.cardX, this.cardY, this.cardW, this.cardH)) {
			Widgets.click(0.9F);
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) { // Esc: no
			this.mc.displayGuiScreen(this.parent);
		} else if ((key == 28 || key == 156) && !this.closing) { // Enter: yes
			this.closing = true;
			this.mc.displayGuiScreen(this.parent);
			this.onYes.run();
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return this.parent == null || this.parent.doesGuiPauseGame();
	}
}
