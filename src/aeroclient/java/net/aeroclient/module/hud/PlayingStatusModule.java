package net.aeroclient.module.hud;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.HudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.server.YouthCenter;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetHandlerPlayClient;

/**
 * A small Discord-style status card: "Playing on Youth Center SMP", how long
 * you've been on, and how many players are online.
 *
 * It's on by default but only shows up on Youth Center SMP. Turn on "All
 * Servers" to see it everywhere, or turn the module off to hide it.
 */
public class PlayingStatusModule extends HudModule {

	private static final float ICON = 20.0F, TEXT_X = 25.0F;

	private final BooleanSetting allServers = add(new BooleanSetting("All Servers",
			"Show it on every server, not just Youth Center SMP.", false));
	private final BooleanSetting showTime = add(
			new BooleanSetting("Show Time", "Show how long you've been playing.", true));
	private final BooleanSetting showPlayers = add(
			new BooleanSetting("Show Players", "Show how many players are online.", true));

	public PlayingStatusModule() {
		super("Playing Status", "A Discord-style card showing the server you're playing on and for how long.", 0,
				Anchor.BOTTOM_RIGHT, 0.008F, 0.09F);
		enabledByDefault();
	}

	// ---------------- what to show ----------------

	/** The server you're on, if the card should show for it; otherwise null. */
	private ServerData shownServer() {
		ServerData data = this.mc.getCurrentServerData();
		if (this.mc.world == null || data == null || this.mc.getConnection() == null) {
			return null;
		}
		return YouthCenter.isAddress(data.serverIP) || this.allServers.isOn() ? data : null;
	}

	/** True when it's showing example values (title screen, or the HUD editor somewhere it would be hidden). */
	private boolean example() {
		return isPreview() || shownServer() == null;
	}

	@Override
	protected boolean hasContent() {
		return shownServer() != null;
	}

	private boolean isYouthCenter() {
		ServerData data = example() ? null : shownServer();
		return data == null || YouthCenter.isAddress(data.serverIP);
	}

	private String serverName() {
		if (isYouthCenter()) {
			return YouthCenter.NAME;
		}
		ServerData data = shownServer();
		String name = data.serverName == null || data.serverName.isEmpty() ? data.serverIP : data.serverName;
		return name == null ? "a server" : name;
	}

	/** Seconds since you connected to this server (switching worlds inside it doesn't reset it). */
	private long secondsPlayed() {
		if (example()) {
			return 12 * 60 + 34;
		}
		NetHandlerPlayClient net = this.mc.getConnection();
		return net == null ? 0L : Math.max(0L, (System.currentTimeMillis() - net.aeroConnectedAt) / 1000L);
	}

	private int players() {
		if (example()) {
			return 8;
		}
		NetHandlerPlayClient net = this.mc.getConnection();
		return net == null ? 0 : net.getPlayerInfoMap().size();
	}

	private String detailLine() {
		StringBuilder sb = new StringBuilder();
		if (this.showTime.isOn()) {
			sb.append(formatTime(secondsPlayed())).append(" elapsed");
		}
		if (this.showPlayers.isOn()) {
			if (sb.length() > 0) {
				sb.append("  ·  ");
			}
			int n = players();
			sb.append(n).append(n == 1 ? " player" : " players");
		}
		return sb.toString();
	}

	/** 75 becomes "1:15"; 3725 becomes "1:02:05". */
	public static String formatTime(long seconds) {
		long h = seconds / 3600L, m = (seconds / 60L) % 60L, s = seconds % 60L;
		StringBuilder sb = new StringBuilder();
		if (h > 0) {
			sb.append(h).append(':');
			if (m < 10) {
				sb.append('0');
			}
		}
		sb.append(m).append(':');
		if (s < 10) {
			sb.append('0');
		}
		return sb.append(s).toString();
	}

	// ---------------- drawing ----------------

	private String titleLine() {
		return "Playing on " + serverName();
	}

	@Override
	protected float getContentWidth() {
		FontRenderer font = this.mc.fontRendererObj;
		float text = Math.max(font.getStringWidth(titleLine()), font.getStringWidth(detailLine()));
		return TEXT_X + Math.min(text, 220.0F);
	}

	@Override
	protected float getContentHeight() {
		return ICON;
	}

	@Override
	protected void drawBackground(float width, float height) {
		RenderUtil.roundedRect(0, 0, width, height, 6.0F, this.backgroundColor.getColor());
		RenderUtil.roundedRect(0.5F, 0.5F, width - 1.0F, height - 1.0F, 5.5F, 0x0AFFFFFF);
	}

	@Override
	protected void renderContent(boolean editing) {
		FontRenderer font = this.mc.fontRendererObj;
		boolean yc = isYouthCenter();

		// the server's icon (or its first letter), with a green "online" dot like Discord's
		if (yc) {
			this.mc.getTextureManager().bindTexture(YouthCenter.icon());
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			GlStateManager.enableBlend();
			Gui.drawModalRectWithCustomSizedTexture(0, 0, 0.0F, 0.0F, (int) ICON, (int) ICON, ICON, ICON);
			GlStateManager.disableBlend();
		} else {
			RenderUtil.roundedRect(0, 0, ICON, ICON, 5.0F, Theme.accent);
			String name = serverName();
			String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
			font.drawString(letter, (int) (ICON / 2.0F) - font.getStringWidth(letter) / 2, (int) ((ICON - 8.0F) / 2.0F) + 1,
					0xFF0E1116); // no shadow: dark text on the blue square
		}
		RenderUtil.circle(ICON - 1.5F, ICON - 1.5F, 3.5F, 0xFF111418);
		RenderUtil.circle(ICON - 1.5F, ICON - 1.5F, 2.5F, Theme.success);

		int maxW = 220;
		String detail = detailLine();
		float titleY = detail.isEmpty() ? (ICON - 8.0F) / 2.0F : 1.0F;
		String prefix = "Playing on ";
		int prefixW = font.getStringWidth(prefix);
		font.drawStringWithShadow(prefix, TEXT_X, titleY, Theme.textFaded);
		TextUtil.drawTrimmed(font, serverName(), TEXT_X + prefixW, titleY, maxW - prefixW, 0xFFFFFFFF);
		if (!detail.isEmpty()) {
			TextUtil.drawTrimmed(font, detail, TEXT_X, 11.0F, maxW, Theme.textFaded);
		}
	}
}
