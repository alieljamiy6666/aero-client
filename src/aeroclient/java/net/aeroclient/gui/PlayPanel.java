package net.aeroclient.gui;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.module.utility.RecentServersModule;
import net.aeroclient.server.ServerStatus;
import net.aeroclient.server.Servers;
import net.aeroclient.server.YouthCenter;
import net.aeroclient.social.Party;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.sp.gui.GuiScreenIntegratedServerStartup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.ResourceLocation;

/**
 * The play panel at the bottom right of the main menu (Step 39), like the
 * OneClient party photo: Singleplayer | Multiplayer tabs across the top, the
 * server with a big picture, its players online and ping, a big Play button,
 * and a Recent row with your recent servers and "All". When you lead a
 * Friends Party, Play takes the whole party to the server.
 */
public final class PlayPanel {

	private static boolean multiplayer = true; // the tab (kept while the game is open)
	private static String pickedAddress = null, pickedName = null;

	private final Minecraft mc = Minecraft.getMinecraft();
	private final GuiScreen screen;
	private ServerStatus status;
	private String statusFor = "";

	private final List<Object[]> hits = new ArrayList<>(); // x, y, w, h, Runnable, tooltip
	private String tip = null;
	private final List<String[]> recent = new ArrayList<>(); // name, address

	public PlayPanel(GuiScreen screen) {
		this.screen = screen;
		this.recent.add(new String[] { YouthCenter.NAME, YouthCenter.ADDRESS });
		RecentServersModule rs = RecentServersModule.get();
		if (rs != null) {
			for (RecentServersModule.Recent r : rs.list()) {
				if (r.address == null || YouthCenter.isAddress(r.address)) {
					continue;
				}
				this.recent.add(new String[] { r.name == null || r.name.isEmpty() ? r.address : r.name, r.address });
				if (this.recent.size() >= 8) {
					break;
				}
			}
		}
		if (pickedAddress == null) {
			// the server you played last, or the featured one
			String[] first = this.recent.size() > 1 ? this.recent.get(1) : this.recent.get(0);
			pickedName = first[0];
			pickedAddress = first[1];
		}
	}

	/** Picks a server for the panel (the party went there: Play follows them). */
	public static void pick(String name, String address) {
		pickedName = name == null || name.isEmpty() ? address : name;
		pickedAddress = address;
		multiplayer = true;
	}

	private FontRenderer font() {
		return this.mc.fontRendererObj;
	}

	private ServerStatus status() {
		if (YouthCenter.isAddress(pickedAddress)) {
			return ServerStatus.FEATURED;
		}
		if (this.status == null || !this.statusFor.equals(pickedAddress)) {
			if (this.status != null) {
				this.status.stop();
			}
			this.status = new ServerStatus(pickedAddress, "aeroPlayPanelIcon");
			this.statusFor = pickedAddress;
		}
		return this.status;
	}

	/** Every tick while the menu is open: keeps the player count and ping fresh. */
	public void update() {
		if (multiplayer && pickedAddress != null) {
			status().update();
		}
	}

	/** When the menu closes. */
	public void close() {
		if (this.status != null) {
			this.status.stop();
		}
	}

	// the old drop-down list is now the Recent row; these stay for the menu's Escape handling
	public boolean listOpen() {
		return false;
	}

	public void closeList() {
	}

	private void hit(float hx, float hy, float hw, float hh, Runnable r, String tooltip) {
		this.hits.add(new Object[] { hx, hy, hw, hh, r, tooltip });
	}

	private void small(String s, float x, float y, int color, float scale) {
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		font().drawStringWithShadow(s, 0, 0, color);
		GlStateManager.popMatrix();
	}

	/** A letter tile for a server without its own picture (the colour comes from its address). */
	private void tile(String name, String address, float x, float y, float size) {
		int h = address == null ? 0 : address.toLowerCase().hashCode();
		int[] colors = { 0xFF2563EB, 0xFF7C3AED, 0xFF0EA5E9, 0xFF16A34A, 0xFFEA580C, 0xFFDB2777, 0xFF0D9488, 0xFFCA8A04 };
		RenderUtil.roundedRect(x, y, size, size, Math.max(2.0F, size / 6.0F), colors[Math.abs(h % colors.length)]);
		String letter = name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
		float k = size / 12.0F;
		GlStateManager.pushMatrix();
		GlStateManager.translate(x + size / 2.0F, y + size / 2.0F - 3.5F * k, 0.0F);
		GlStateManager.scale(k, k, 1.0F);
		font().drawStringWithShadow(letter, -font().getStringWidth(letter) / 2.0F, 0, 0xFFFFFFFF);
		GlStateManager.popMatrix();
	}

	/** Draws the panel in the box (x, y, w, h). */
	public void draw(float x, float y, float w, float h, int mouseX, int mouseY) {
		this.hits.clear();
		this.tip = null;
		FontRenderer f = font();
		RenderUtil.shadow(x, y, w, h, 8.0F, 6.0F, 0x60000000);
		RenderUtil.roundedRect(x, y, w, h, 8.0F, 0xE6101620);
		RenderUtil.roundedOutline(x, y, w, h, 8.0F, 1.0F, Theme.withAlpha(Theme.accent, 0.45F));
		float pad = 5, ix = x + pad, iw = w - pad * 2;

		// Singleplayer | Multiplayer, a segmented switch across the top
		float ty = y + pad, th = 13;
		RenderUtil.roundedRect(ix, ty, iw, th, 5.0F, 0xFF1A2230);
		float half = iw / 2.0F;
		segment(ix, ty, half, th, "Singleplayer", !multiplayer, mouseX, mouseY, () -> multiplayer = false);
		segment(ix + half, ty, half, th, "Multiplayer", multiplayer, mouseX, mouseY, () -> multiplayer = true);

		// the recent row at the bottom, the Play button above it, the server on top: share out the height
		float rowH = 13, playH = Math.max(16, Math.min(22, h * 0.19F));
		float rowY = y + h - pad - rowH;
		float playY = rowY - 5 - playH;
		float cardY = ty + th + 5, cardH = playY - 5 - cardY;
		float icon = Math.max(16, Math.min(32, cardH));
		float iy = cardY + (cardH - icon) / 2.0F;
		float textX = ix + icon + 5, textW = x + w - pad - textX;

		boolean party = Party.inParty() && Party.members().size() >= 2;
		if (multiplayer) {
			ServerStatus st = status();
			ResourceLocation pic = st.icon();
			if (pic != null) {
				this.mc.getTextureManager().bindTexture(pic);
				GlStateManager.enableBlend();
				GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
				GlStateManager.pushMatrix();
				GlStateManager.translate(ix, iy, 0.0F);
				GlStateManager.scale(icon / 64.0F, icon / 64.0F, 1.0F);
				Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, 64, 64, 64, 64);
				GlStateManager.popMatrix();
			} else {
				tile(pickedName, pickedAddress, ix, iy, icon);
			}
			f.drawStringWithShadow(TextUtil.trim(f, pickedName, (int) textW), textX, iy + icon / 2.0F - 9, 0xFFFFFFFF);
			String line;
			int dot;
			switch (st.state()) {
				case ONLINE:
					line = st.online() + " online  " + st.ping() + " ms";
					dot = 0xFF22C55E;
					break;
				case OFFLINE:
					line = "Can't reach it";
					dot = 0xFFEF4444;
					break;
				default:
					line = "Checking...";
					dot = 0xFF94A3B8;
					break;
			}
			RenderUtil.circle(textX + 2, iy + icon / 2.0F + 4.5F, 1.8F, dot);
			small(TextUtil.trim(f, line, (int) ((textW - 6) / 0.75F)), textX + 6, iy + icon / 2.0F + 2, 0xFF94A3B8, 0.75F);
		} else {
			RenderUtil.roundedRect(ix, iy, icon, icon, Math.max(2.0F, icon / 6.0F), 0xFF1F3A2A);
			PixelIcons.PROFILE.drawCentered(ix + icon / 2.0F, iy + icon / 2.0F, icon >= 28 ? 2.0F : 1.0F, 0xFF86EFAC);
			f.drawStringWithShadow(TextUtil.trim(f, "Your worlds", (int) textW), textX, iy + icon / 2.0F - 9, 0xFFFFFFFF);
			small(TextUtil.trim(f, "Saved in this browser", (int) (textW / 0.75F)), textX, iy + icon / 2.0F + 2, 0xFF94A3B8, 0.75F);
		}

		int play = Theme.mix(Theme.accent, 0xFF000000, 0.22F); // a bit deeper than the accent, so the white text stands out
		if (multiplayer && party) {
			// in a party, like the photo: "Play together" (the leader takes everyone) and "Play" (just you)
			float gap = 4, tw2 = (iw - gap) * 0.62F, pw2 = iw - gap - tw2;
			boolean lead = Party.isLeader();
			boolean hoverT = lead && Widgets.inside(mouseX, mouseY, ix, playY, tw2, playH);
			if (lead) {
				float pulse = 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 500.0D);
				RenderUtil.glow(ix, playY, tw2, playH, 6, 3 + 3 * pulse, Theme.withAlpha(Theme.accent, 0.35F));
			}
			RenderUtil.roundedRect(ix, playY, tw2, playH, 6.0F, !lead ? Theme.mix(play, 0xFF1A2230, 0.6F)
					: hoverT ? Theme.mix(play, 0xFFFFFFFF, 0.15F) : play);
			String together = "Play together";
			float k = Math.min(1.0F, (tw2 - 8) / Math.max(1, f.getStringWidth(together)));
			small(together, ix + (tw2 - f.getStringWidth(together) * k) / 2.0F, playY + playH / 2.0F - 4 * k,
					lead ? 0xFFFFFFFF : 0xFF94A3B8, k);
			hit(ix, playY, tw2, playH, lead ? () -> play(true) : () -> { }, lead ? "Takes your whole party to " + pickedName
					: "Only " + Party.leader() + " (the leader) can take the party");
			float px2 = ix + tw2 + gap;
			boolean hoverP = Widgets.inside(mouseX, mouseY, px2, playY, pw2, playH);
			RenderUtil.roundedRect(px2, playY, pw2, playH, 6.0F, hoverP ? 0xFF3A4658 : 0xFF2B3646);
			RenderUtil.roundedRect(px2 + 1, playY + 1, pw2 - 2, playH - 2, 5.0F, hoverP ? 0xFF1E2733 : 0xFF141B25);
			Widgets.textCentered(f, "Play", px2 + pw2 / 2.0F, playY + playH / 2.0F - 4, 0xFFE2E8F0, 1.0F);
			hit(px2, playY, pw2, playH, () -> play(false), "Join " + pickedName + " by yourself");
		} else {
			// the big Play button, full width
			boolean hoverPlay = Widgets.inside(mouseX, mouseY, ix, playY, iw, playH);
			RenderUtil.roundedRect(ix, playY, iw, playH, 6.0F, hoverPlay ? Theme.mix(play, 0xFFFFFFFF, 0.15F) : play);
			Widgets.textCentered(f, "Play", ix + iw / 2.0F, playY + playH / 2.0F - 4, 0xFFFFFFFF, 1.0F);
			hit(ix, playY, iw, playH, () -> play(false), !multiplayer
					? (party ? "Your worlds, just for you (playing a world with the party comes with Host World)" : "Your worlds")
					: "Join " + pickedName);
		}

		// Recent: your recent servers as little pictures, and All
		small("Recent", ix, rowY + 4, 0xFF8B95A5, 0.75F);
		float rx = ix + f.getStringWidth("Recent") * 0.75F + 5;
		String allLabel = multiplayer ? "All" : "Worlds";
		float allW = f.getStringWidth(allLabel) * 0.75F + 14;
		float allX = x + w - pad - allW;
		if (multiplayer) {
			for (String[] r : this.recent) {
				if (rx + rowH > allX - 3) {
					break;
				}
				boolean picked = r[1].equals(pickedAddress);
				if (picked) {
					RenderUtil.roundedOutline(rx - 1, rowY - 1, rowH + 2, rowH + 2, 3.5F, 1.0F, Theme.accentLight);
				}
				tile(r[0], r[1], rx, rowY, rowH);
				final String[] row = r;
				hit(rx, rowY, rowH, rowH, () -> pick(row[0], row[1]), r[0]);
				rx += rowH + 3;
			}
		}
		boolean hoverAll = Widgets.inside(mouseX, mouseY, allX, rowY, allW, rowH);
		RenderUtil.roundedRect(allX, rowY, allW, rowH, 4.0F, hoverAll ? 0xFF2B3646 : 0xFF1A2230);
		small(allLabel, allX + 4, rowY + 4, 0xFFD6DCE4, 0.75F);
		PixelIcons.FORWARD.draw(allX + allW - 7, rowY + 3, 0.75F, 0xFFD6DCE4);
		hit(allX, rowY, allW, rowH, () -> this.mc.displayGuiScreen(multiplayer ? new GuiMultiplayer(this.screen)
				: new GuiScreenIntegratedServerStartup(this.screen)), multiplayer ? "All your servers" : "All your worlds");

		for (Object[] hh : this.hits) {
			if (Widgets.inside(mouseX, mouseY, (Float) hh[0], (Float) hh[1], (Float) hh[2], (Float) hh[3])) {
				this.tip = (String) hh[5];
				Widgets.handCursor();
			}
		}
	}

	private void segment(float sx, float sy, float sw, float sh, String label, boolean on, int mouseX, int mouseY, Runnable r) {
		boolean hover = Widgets.inside(mouseX, mouseY, sx, sy, sw, sh);
		if (on) {
			RenderUtil.roundedRect(sx + 1, sy + 1, sw - 2, sh - 2, 4.0F, Theme.mix(Theme.accent, 0xFF000000, 0.22F));
		} else if (hover) {
			RenderUtil.roundedRect(sx + 1, sy + 1, sw - 2, sh - 2, 4.0F, 0xFF263142);
		}
		float k = Math.min(0.75F, (sw - 4) / Math.max(1, font().getStringWidth(label)));
		float tw = font().getStringWidth(label) * k;
		small(label, sx + (sw - tw) / 2.0F, sy + (sh - 8 * k) / 2.0F, on ? 0xFFFFFFFF : 0xFFB8C0CC, k);
		hit(sx, sy, sw, sh, r, null);
	}

	/** The tooltip: drawn after everything else. */
	public void drawOverlay(int mouseX, int mouseY, int screenW, int screenH) {
		if (this.tip != null) {
			Widgets.tooltip(font(), this.tip, mouseX, mouseY, screenW, screenH, false, 1.0F);
		}
	}

	/** A click: true if the panel used it. */
	public boolean click(int mouseX, int mouseY) {
		for (Object[] hh : this.hits) {
			if (Widgets.inside(mouseX, mouseY, (Float) hh[0], (Float) hh[1], (Float) hh[2], (Float) hh[3])) {
				Widgets.click(1.0F);
				((Runnable) hh[4]).run();
				return true;
			}
		}
		return false;
	}

	/** Plays the picked server (or opens your worlds). {@code together}: the leader takes the whole party along. */
	private void play(boolean together) {
		if (!multiplayer) {
			this.mc.displayGuiScreen(new GuiScreenIntegratedServerStartup(this.screen));
			return;
		}
		String address = pickedAddress, name = pickedName;
		if (together && Party.inParty() && Party.members().size() >= 2 && Party.isLeader()) {
			String full = address.contains("://") ? address : "wss://" + address;
			Party.play(full, name, (ok, msg, j) -> {
				if (!ok) {
					Toasts.warning("Couldn't bring the party", msg);
				}
			});
		}
		if (YouthCenter.isAddress(address)) {
			YouthCenter.join(this.mc, this.screen);
		} else {
			Servers.connect(this.mc, new ServerData(name, address, false));
		}
	}
}
