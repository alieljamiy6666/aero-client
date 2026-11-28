package net.aeroclient.gui;

import java.io.IOException;
import java.util.List;

import net.aeroclient.server.ServerStatus;
import net.aeroclient.server.YouthCenter;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;

/**
 * Everything about Youth Center SMP on one screen: its icon and address, a
 * live status (players online, ping, message of the day), the games you can
 * play there, and buttons to join or copy the address.
 *
 * Opened with the "i" button next to Join on the title screen.
 */
public class AeroServerInfoScreen extends GuiScreen {

	private static final int ID_JOIN = 0, ID_COPY = 1, ID_BACK = 2, ID_REFRESH = 3;
	private static final int YELLOW = 0xFFFACC15;
	private static final int CARD_H = 34, GAP = 5, HEADER_H = 36, MOTD_H = 26;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(260.0F);
	private final Animation.Fader[] cardHover = new Animation.Fader[YouthCenter.GAMES.size()];

	private float panelX, panelY, panelW, panelH;
	private int columns;
	private boolean showMotd;
	private GuiButton copyButton;
	private long copiedAt = 0L;

	public AeroServerInfoScreen(GuiScreen parent) {
		this.parent = parent;
		for (int i = 0; i < this.cardHover.length; i++) {
			this.cardHover[i] = new Animation.Fader(140.0F);
		}
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(440, this.width - 16);
		this.columns = this.panelW >= 330 ? 3 : 2;
		int rows = (YouthCenter.GAMES.size() + this.columns - 1) / this.columns;
		// padding, header, games label, cards, hint line, padding
		float needed = 10 + HEADER_H + 6 + 11 + rows * (CARD_H + GAP) - GAP + 7 + 10 + 8;
		float room = this.height - 36;
		this.showMotd = room >= needed + MOTD_H + 6; // the message box is the first thing to go on small screens
		if (this.showMotd) {
			needed += MOTD_H + 6;
		}
		this.panelH = Math.min(needed, room);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH - 28) / 2.0F);

		int cx = this.width / 2;
		int by = (int) (this.panelY + this.panelH) + 6;
		this.buttonList.add(new GuiButton(ID_JOIN, cx - 152, by, 100, 20, "Join Server"));
		this.copyButton = new GuiButton(ID_COPY, cx - 48, by, 96, 20, "Copy Address");
		this.buttonList.add(this.copyButton);
		this.buttonList.add(new GuiButton(ID_BACK, cx + 52, by, 100, 20, "Back"));
		this.buttonList.add(new GuiButton(ID_REFRESH, (int) (this.panelX + this.panelW) - 12 - 54, (int) this.panelY + 10,
				54, 16, "Refresh"));
	}

	@Override
	public void updateScreen() {
		ServerStatus.FEATURED.update();
		if (this.copiedAt != 0L && Minecraft.getSystemTime() - this.copiedAt > 1500L) {
			this.copiedAt = 0L;
			this.copyButton.displayString = "Copy Address";
		}
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		switch (button.id) {
		case ID_JOIN:
			YouthCenter.join(this.mc, this.parent);
			break;
		case ID_COPY:
			GuiScreen.setClipboardString(YouthCenter.DISPLAY_ADDRESS);
			this.copyButton.displayString = "Copied!";
			this.copiedAt = Minecraft.getSystemTime();
			break;
		case ID_REFRESH:
			ServerStatus.FEATURED.refresh();
			break;
		case ID_BACK:
			this.mc.displayGuiScreen(this.parent);
			break;
		default:
			break;
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) { // Escape goes back instead of closing everything
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float py = this.panelY + (1.0F - a) * 12.0F;
		RenderUtil.shadow(this.panelX, py + 2, this.panelW, this.panelH, 10, 12, Theme.withAlpha(0xFF000000, 0.5F * a));
		RenderUtil.roundedRect(this.panelX, py, this.panelW, this.panelH, 10, Theme.withAlpha(0xFF2B3646, a));
		RenderUtil.roundedRectGradient(this.panelX + 1, py + 1, this.panelW - 2, this.panelH - 2, 9,
				Theme.withAlpha(0xFF151B24, 0.97F * a), Theme.withAlpha(0xFF0E1218, 0.97F * a));

		float ix = this.panelX + 12, iw = this.panelW - 24;
		float y = py + 10;
		drawHeader(ix, y, iw);
		y += HEADER_H + 6;
		if (this.showMotd) {
			drawMotd(ix, y, iw);
			y += MOTD_H + 6;
		}
		this.fontRendererObj.drawStringWithShadow("GAMES", ix + 1, y, Theme.accentLight);
		y += 11;
		YouthCenter.Game hovered = drawGames(ix, y, iw, mouseX, mouseY);
		int rows = (YouthCenter.GAMES.size() + this.columns - 1) / this.columns;
		y += rows * (CARD_H + GAP) - GAP + 7;
		String hint = hovered != null ? hovered.description : YouthCenter.HOW_TO_PLAY;
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, hint, this.width / 2.0F, y, (int) iw,
				hovered != null ? Theme.text : Theme.textFaded);

		super.drawScreen(mouseX, mouseY, partialTicks); // the buttons
	}

	private void drawHeader(float x, float y, float w) {
		drawPicture(YouthCenter.icon(), x, y, HEADER_H);
		float tx = x + HEADER_H + 8;
		String name = YouthCenter.NAME;
		this.fontRendererObj.drawStringWithShadow(name, tx, y + 2, 0xFFFFFFFF);
		float tagX = tx + this.fontRendererObj.getStringWidth(name) + 5;
		int tagW = this.fontRendererObj.getStringWidth("FEATURED") + 8;
		RenderUtil.pill(tagX, y + 1, tagW, 10, Theme.accent);
		this.fontRendererObj.drawString("FEATURED", (int) tagX + 4, (int) y + 2, 0xFF0E1116);
		this.fontRendererObj.drawStringWithShadow(YouthCenter.DISPLAY_ADDRESS, tx, y + 13, Theme.textFaded);

		ServerStatus status = ServerStatus.FEATURED;
		int dot = statusColor(status.state());
		RenderUtil.circle(tx + 2.5F, y + 27.5F, 2.5F, dot);
		String line = status.summary();
		if (status.state() == ServerStatus.State.ONLINE && status.ping() >= 0) {
			line += "  ·  " + status.ping() + " ms";
		}
		this.fontRendererObj.drawStringWithShadow(line, tx + 8, y + 24,
				status.state() == ServerStatus.State.ONLINE ? Theme.text : Theme.textFaded);
	}

	private void drawMotd(float x, float y, float w) {
		RenderUtil.roundedRect(x, y, w, MOTD_H, 6, 0xFF232D3B);
		RenderUtil.roundedRect(x + 1, y + 1, w - 2, MOTD_H - 2, 5, 0xFF0B1018);
		ServerStatus status = ServerStatus.FEATURED;
		float cx = x + w / 2.0F;
		int maxW = (int) w - 12;
		String first = status.motdLine(0), second = status.motdLine(1);
		switch (status.state()) {
		case ONLINE:
			if (first.isEmpty() && second.isEmpty()) {
				TextUtil.drawCentered(this.fontRendererObj, "No message of the day right now.", cx, y + 9, Theme.textFaded);
			} else if (second.isEmpty()) {
				TextUtil.drawCenteredTrimmed(this.fontRendererObj, first, cx, y + 9, maxW, 0xFFAAAAAA);
			} else {
				TextUtil.drawCenteredTrimmed(this.fontRendererObj, first, cx, y + 4, maxW, 0xFFAAAAAA);
				TextUtil.drawCenteredTrimmed(this.fontRendererObj, second, cx, y + 14, maxW, 0xFFAAAAAA);
			}
			break;
		case OFFLINE:
			TextUtil.drawCenteredTrimmed(this.fontRendererObj,
					"Couldn't reach the server. It may be restarting, try again soon.", cx, y + 9, maxW, Theme.textFaded);
			break;
		case BUSY:
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, "The server is busy. Try again in a moment.", cx, y + 9,
					maxW, Theme.textFaded);
			break;
		default:
			TextUtil.drawCentered(this.fontRendererObj, "Asking the server...", cx, y + 9, Theme.textFaded);
			break;
		}
	}

	/** Draws the game cards and returns the one under the mouse, if any. */
	private YouthCenter.Game drawGames(float x, float y, float w, int mouseX, int mouseY) {
		List<YouthCenter.Game> games = YouthCenter.GAMES;
		float cw = (w - GAP * (this.columns - 1)) / this.columns;
		YouthCenter.Game hovered = null;
		for (int i = 0; i < games.size(); i++) {
			YouthCenter.Game game = games.get(i);
			float cx = x + (i % this.columns) * (cw + GAP);
			float cy = y + (i / this.columns) * (CARD_H + GAP);
			boolean over = mouseX >= cx && mouseX < cx + cw && mouseY >= cy && mouseY < cy + CARD_H;
			if (over) {
				hovered = game;
			}
			float h = this.cardHover[i].update(over);
			if (h > 0.01F) {
				RenderUtil.glow(cx, cy, cw, CARD_H, 7, 6, Theme.withAlpha(Theme.accent, 0.35F * h));
			}
			RenderUtil.roundedRect(cx, cy, cw, CARD_H, 7, Theme.mix(0xFF2B3646, Theme.accent, h));
			RenderUtil.roundedRectGradient(cx + 1, cy + 1, cw - 2, CARD_H - 2, 6, Theme.mix(0xFF1A2230, 0xFF1F2D42, h),
					0xFF121821);
			drawPicture(game.icon, cx + 5, cy + 5, 24);
			int textW = (int) cw - 38;
			TextUtil.drawTrimmed(this.fontRendererObj, game.name, cx + 34, cy + 7, textW, 0xFFFFFFFF);
			TextUtil.drawTrimmed(this.fontRendererObj, game.tag, cx + 34, cy + 18, textW,
					Theme.mix(Theme.textFaded, Theme.accentLight, h));
		}
		return hovered;
	}

	private void drawPicture(ResourceLocation picture, float x, float y, int size) {
		this.mc.getTextureManager().bindTexture(picture);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.enableBlend();
		Gui.drawModalRectWithCustomSizedTexture((int) x, (int) y, 0.0F, 0.0F, size, size, size, size);
		GlStateManager.disableBlend();
	}

	private static int statusColor(ServerStatus.State state) {
		switch (state) {
		case ONLINE:
			return Theme.success;
		case OFFLINE:
			return Theme.danger;
		case BUSY:
			return YELLOW;
		default:
			float t = (float) (Minecraft.getSystemTime() % 1000L) / 1000.0F;
			return Theme.withAlpha(Theme.textFaded, 0.45F + 0.55F * Math.abs(1.0F - 2.0F * t));
		}
	}
}
