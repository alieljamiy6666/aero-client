package net.aeroclient.gui;

import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.server.ServerStatus;
import net.aeroclient.server.YouthCenter;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;

/**
 * The big "Join Youth Center SMP" button on the title screen. It shows the
 * server's icon, how many players are on right now and its message of the
 * day. One click and you're connecting.
 *
 * The numbers come from {@link ServerStatus#FEATURED}; the screen that owns
 * this button calls its update() every tick.
 */
public class FeaturedServerButton extends GuiButton {

	public static final int HEIGHT = 36;
	private static final int YELLOW = 0xFFFACC15;

	private final Animation.Fader hover = new Animation.Fader(160.0F);
	private final Animation.Fader press = new Animation.Fader(70.0F);

	public FeaturedServerButton(int id, int x, int y, int width) {
		super(id, x, y, width, HEIGHT, "Join " + YouthCenter.NAME);
	}

	@Override
	public void func_191745_a(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
		if (!this.visible) {
			return;
		}
		this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition && mouseX < this.xPosition + this.width
				&& mouseY < this.yPosition + this.height;
		boolean active = this.hovered && this.enabled;
		float h = this.hover.update(active);
		float p = this.press.update(active && Mouse.isButtonDown(0));
		float x = this.xPosition, y = this.yPosition, w = this.width, ht = this.height, r = 10.0F;

		GlStateManager.pushMatrix();
		float scale = 1.0F + 0.03F * h - 0.04F * p; // grows a little while hovered, like the other buttons
		GlStateManager.translate(x + w / 2.0F, y + ht / 2.0F, 0.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		GlStateManager.translate(-(x + w / 2.0F), -(y + ht / 2.0F), 0.0F);

		RenderUtil.shadow(x, y + 1.0F, w, ht, r, 6.0F, Theme.withAlpha(0xFF000000, 0.5F));
		RenderUtil.glow(x, y, w, ht, r, 12.0F, Theme.withAlpha(Theme.accent, 0.18F + 0.6F * h));
		RenderUtil.roundedRectGradient(x, y, w, ht, r, Theme.mix(Theme.accentLight, 0xFFFFFFFF, 0.25F * h),
				Theme.mix(Theme.accent, Theme.accentLight, h));
		RenderUtil.roundedRectGradient(x + 1.0F, y + 1.0F, w - 2.0F, ht - 2.0F, r - 1.0F,
				Theme.mix(0xFF1A2940, 0xFF21375A, h), Theme.mix(0xFF0E1726, 0xFF13223A, h));
		RenderUtil.roundedRect(x + r, y + 1.5F, w - r * 2.0F, 1.0F, 0.5F, Theme.withAlpha(0xFFFFFFFF, 0.08F + 0.08F * h));

		// the server's icon
		mc.getTextureManager().bindTexture(YouthCenter.icon());
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.enableBlend();
		Gui.drawModalRectWithCustomSizedTexture((int) x + 4, (int) y + 4, 0.0F, 0.0F, 28, 28, 28.0F, 28.0F);
		GlStateManager.disableBlend();

		// the round play button on the right
		float pcx = x + w - 14.0F, pcy = y + ht / 2.0F;
		RenderUtil.circle(pcx, pcy, 9.0F, Theme.mix(Theme.accent, Theme.accentLight, h));
		PixelIcons.PLAY.drawCentered(pcx + 1.0F, pcy, 1.0F, 0xFF0E1116);

		// three lines: the name, how many are online, and the server's message of the day
		FontRenderer font = mc.fontRendererObj;
		int textX = (int) x + 37;
		int textW = (int) (pcx - 12.0F) - textX;
		TextUtil.drawTrimmed(font, this.displayString, textX, y + 4.0F, textW, 0xFFFFFFFF);
		drawStatus(font, textX, (int) y + 14, textW);
		TextUtil.drawTrimmed(font, motdText(), textX, y + 24.0F, textW, Theme.textFaded);

		GlStateManager.popMatrix();
	}

	/** "● 12/50 online", with the dot colored by how the server is doing. */
	private void drawStatus(FontRenderer font, int x, int y, int maxWidth) {
		ServerStatus status = ServerStatus.FEATURED;
		int dot;
		switch (status.state()) {
		case ONLINE:
			dot = Theme.success;
			break;
		case OFFLINE:
			dot = Theme.danger;
			break;
		case BUSY:
			dot = YELLOW;
			break;
		default: // pinging: the dot gently pulses
			float t = (float) (Minecraft.getSystemTime() % 1000L) / 1000.0F;
			dot = Theme.withAlpha(Theme.textFaded, 0.45F + 0.55F * Math.abs(1.0F - 2.0F * t));
			break;
		}
		RenderUtil.circle(x + 2.5F, y + 3.5F, 2.5F, dot);
		int color = status.state() == ServerStatus.State.ONLINE ? Theme.text : Theme.textFaded;
		TextUtil.drawTrimmed(font, status.summary(), x + 8, y, maxWidth - 8, color);
	}

	/** The message of the day's first line, or a friendly hint when there isn't one. */
	private static String motdText() {
		ServerStatus status = ServerStatus.FEATURED;
		switch (status.state()) {
		case ONLINE:
			String line = status.motdLine(0);
			if (line.isEmpty()) {
				line = status.motdLine(1);
			}
			return line.isEmpty() ? "Click to play!" : line;
		case OFFLINE:
			return "Can't reach it right now";
		case BUSY:
			return "Try again in a moment";
		default:
			return "Checking who's on...";
		}
	}
}
