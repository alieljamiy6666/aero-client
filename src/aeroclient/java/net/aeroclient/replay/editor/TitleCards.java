package net.aeroclient.replay.editor;

import net.aeroclient.util.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.lax1dude.eaglercraft.opengl.GlStateManager;

/**
 * Draws the Replay Editor's titles over the game: big words like a server's name, captions at the bottom, fading in
 * and out. They're drawn on the game picture itself, so they're in the exported video too (our own look: a soft dark
 * band behind pixel text with a shadow).
 */
public final class TitleCards {

	private TitleCards() {
	}

	/** Draws the title showing at time t (ticks) inside the box x, y, w, h (the game's picture). */
	public static void draw(float x, float y, float w, float h, double t) {
		EditProject p = ReplayEditor.active() ? ReplayEditor.project() : null;
		if (p == null) {
			return;
		}
		EditProject.Key k = p.titleAt(t);
		if (k == null) {
			return;
		}
		float alpha = EditProject.titleAlpha(k, t);
		if (alpha <= 0.01F) {
			return;
		}
		drawTitle(Minecraft.getMinecraft().fontRendererObj, k.text.trim(), (int) Math.round(k.v[1]), (int) Math.round(k.v[2]),
				(int) Math.round(k.v[3]), alpha, x, y, w, h);
	}

	/** One title: size 0 small, 1 medium, 2 big; place 0 top, 1 middle, 2 bottom. */
	public static void drawTitle(FontRenderer font, String text, int size, int place, int color, float alpha, float x, float y,
			float w, float h) {
		size = Math.max(0, Math.min(2, size));
		place = Math.max(0, Math.min(2, place));
		int rgb = EditProject.TITLE_COLORS[Math.max(0, Math.min(EditProject.TITLE_COLORS.length - 1, color))] & 0xFFFFFF;
		// the scale grows with the picture, so a title looks the same in the editor's box and in the full-size video
		float scale = h / (size == 2 ? 70.0F : size == 1 ? 110.0F : 170.0F);
		java.util.List<String> lines = font.listFormattedStringToWidth(text, Math.max(20, (int) (w * 0.86F / scale)));
		if (lines.size() > 4) {
			lines = lines.subList(0, 4);
		}
		int widest = 0;
		for (String line : lines) {
			widest = Math.max(widest, font.getStringWidth(line));
		}
		float lineH = 10.0F * scale, blockH = lines.size() * lineH;
		float cx = x + w / 2.0F;
		float top = place == 0 ? y + h * 0.12F : place == 1 ? y + h / 2.0F - blockH / 2.0F : y + h * 0.86F - blockH;
		int a = Math.round(alpha * 255.0F);
		// a soft dark band behind the words
		float padX = 8.0F * scale, padY = 4.0F * scale;
		RenderUtil.roundedRect(cx - widest * scale / 2.0F - padX, top - padY, widest * scale + padX * 2.0F, blockH + padY * 1.6F,
				Math.min(10.0F, 3.0F * scale), (Math.round(alpha * 0x88) << 24));
		GlStateManager.enableBlend();
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i);
			GlStateManager.pushMatrix();
			GlStateManager.translate(cx - font.getStringWidth(line) * scale / 2.0F, top + i * lineH, 0.0F);
			GlStateManager.scale(scale, scale, 1.0F);
			font.drawString(line, 0.0F, 0.0F, (Math.max(5, a) << 24) | rgb, true);
			GlStateManager.popMatrix();
		}
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}
}
