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
import net.lax1dude.eaglercraft.sp.gui.GuiScreenIntegratedServerStartup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.ResourceLocation;

/**
 * The play panel at the bottom right of the main menu (Step 39), like the
 * photo: Singleplayer | Multiplayer tabs, the server with its players online
 * and ping, a big Play button, and your recent servers. When you lead a
 * Friends Party, Play takes the whole party to the server.
 */
public final class PlayPanel {

	private static boolean multiplayer = true; // the tab (kept while the game is open)
	private static String pickedAddress = null, pickedName = null;

	private final Minecraft mc = Minecraft.getMinecraft();
	private final GuiScreen screen;
	private ServerStatus status;
	private String statusFor = "";

	private float x, y, w, h;
	private final List<Object[]> hits = new ArrayList<>();
	private String tip = null;
	private boolean recentOpen = false;
	private final List<String[]> recent = new ArrayList<>(); // name, address
	private float listX, listY, listW, listH;

	public PlayPanel(GuiScreen screen) {
		this.screen = screen;
		this.recent.clear();
		this.recent.add(new String[] { YouthCenter.NAME, YouthCenter.ADDRESS });
		RecentServersModule rs = RecentServersModule.get();
		if (rs != null) {
			for (RecentServersModule.Recent r : rs.list()) {
				if (r.address == null || YouthCenter.isAddress(r.address)) {
					continue;
				}
				this.recent.add(new String[] { r.name == null || r.name.isEmpty() ? r.address : r.name, r.address });
				if (this.recent.size() >= 6) {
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

	public boolean listOpen() {
		return this.recentOpen;
	}

	public void closeList() {
		this.recentOpen = false;
	}

	private void hit(float hx, float hy, float hw, float hh, Runnable r, String tooltip) {
		this.hits.add(new Object[] { hx, hy, hw, hh, r, tooltip });
	}

	/** Draws the panel in the box (px, py, pw, ph). */
	public void draw(float px, float py, float pw, float ph, int mouseX, int mouseY) {
		this.hits.clear();
		this.tip = null;
		this.x = px;
		this.y = py;
		this.w = pw;
		this.h = ph;
		FontRenderer f = font();
		RenderUtil.roundedRect(px, py, pw, ph, 7.0F, 0xCC111823);

		// the tabs
		float tx = px + 4, ty = py + 3;
		tx = tab(tx, ty, "Singleplayer", !multiplayer, mouseX, mouseY, () -> {
			multiplayer = false;
			this.recentOpen = false;
		});
		tab(tx + 2, ty, "Multiplayer", multiplayer, mouseX, mouseY, () -> multiplayer = true);
		if (multiplayer) {
			String rl = "Recent";
			float rw = f.getStringWidth(rl) + 14;
			float rx = px + pw - rw - 4;
			boolean hover = Widgets.inside(mouseX, mouseY, rx, ty, rw, 12);
			RenderUtil.roundedRect(rx, ty, rw, 12, 4.0F, this.recentOpen ? 0xFF2B3646 : hover ? 0xFF222B38 : 0x00000000);
			f.drawStringWithShadow(rl, rx + 4, ty + 2, 0xFFB8C0CC);
			PixelIcons.DOWN.draw(rx + rw - 8, ty + 4, 1.0F, 0xFFB8C0CC);
			hit(rx, ty, rw, 12, () -> this.recentOpen = !this.recentOpen, "Your recent servers");
		}

		// the big Play button
		float bh = Math.min(22, ph - 20), bw = Math.max(48, f.getStringWidth("Play") + 30);
		float bx = px + pw - bw - 5, by = py + ph - bh - 4;
		boolean party = Party.inParty() && Party.members().size() >= 2;
		boolean bring = multiplayer && party && Party.isLeader();
		boolean hoverPlay = Widgets.inside(mouseX, mouseY, bx, by, bw, bh);
		RenderUtil.roundedRect(bx, by, bw, bh, 5.0F, hoverPlay ? 0xFF22C55E : 0xFF16A34A);
		PixelIcons.PLAY.draw(bx + 8, by + bh / 2 - 4, 1.0F, 0xFFFFFFFF);
		f.drawStringWithShadow("Play", bx + 17, by + bh / 2 - 4, 0xFFFFFFFF);
		hit(bx, by, bw, bh, this::play, !multiplayer ? (party ? "Plays your worlds by yourself (playing a world together comes with Host World)"
				: "Your worlds, saved in this browser") : bring ? "Takes your whole party to " + pickedName
						: party ? "Only the party leader (" + Party.leader() + ") brings the party" : "Join " + pickedName);

		// what Play will do
		float ix = px + 6, iy = py + 17, textW = bx - ix - 26;
		if (multiplayer) {
			ServerStatus st = status();
			ResourceLocation icon = st.icon();
			if (icon != null) {
				this.mc.getTextureManager().bindTexture(icon);
				net.lax1dude.eaglercraft.opengl.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
				net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture((int) ix, (int) iy, 0, 0, 20, 20, 20, 20);
			} else {
				RenderUtil.roundedRect(ix, iy, 20, 20, 4.0F, 0xFF222B38);
				PixelIcons.UTILITY.drawCentered(ix + 10, iy + 10, 1.0F, 0xFF64748B);
			}
			String name = net.aeroclient.util.TextUtil.trim(f, pickedName, (int) textW);
			f.drawStringWithShadow(name, ix + 25, iy + 1, 0xFFFFFFFF);
			String line;
			int dot;
			switch (st.state()) {
				case ONLINE:
					line = st.online() + " online \u00b7 " + st.ping() + " ms";
					dot = 0xFF22C55E;
					break;
				case OFFLINE:
					line = "Can't reach it right now";
					dot = 0xFFEF4444;
					break;
				default:
					line = "Checking...";
					dot = 0xFF94A3B8;
					break;
			}
			if (bring) {
				line += " \u00b7 party of " + Party.members().size();
			}
			RenderUtil.circle(ix + 27.5F, iy + 14.5F, 2.0F, dot);
			f.drawStringWithShadow(net.aeroclient.util.TextUtil.trim(f, line, (int) textW - 6), ix + 32, iy + 11, 0xFF94A3B8);
		} else {
			RenderUtil.roundedRect(ix, iy, 20, 20, 4.0F, 0xFF1F3A2A);
			PixelIcons.PROFILE.drawCentered(ix + 10, iy + 10, 1.0F, 0xFF86EFAC);
			f.drawStringWithShadow("Your worlds", ix + 25, iy + 1, 0xFFFFFFFF);
			f.drawStringWithShadow(net.aeroclient.util.TextUtil.trim(f, "Saved in this browser", (int) textW), ix + 25, iy + 11,
					0xFF94A3B8);
		}
		for (Object[] hh : this.hits) {
			if (Widgets.inside(mouseX, mouseY, (Float) hh[0], (Float) hh[1], (Float) hh[2], (Float) hh[3])) {
				this.tip = (String) hh[5];
				Widgets.handCursor();
			}
		}
	}

	private float tab(float tx, float ty, String label, boolean on, int mouseX, int mouseY, Runnable r) {
		FontRenderer f = font();
		float tw = f.getStringWidth(label) + 10;
		boolean hover = Widgets.inside(mouseX, mouseY, tx, ty, tw, 12);
		if (on) {
			RenderUtil.roundedRect(tx, ty, tw, 12, 4.0F, Theme.withAlpha(Theme.accent, 0.85F));
		} else if (hover) {
			RenderUtil.roundedRect(tx, ty, tw, 12, 4.0F, 0xFF222B38);
		}
		f.drawStringWithShadow(label, tx + 5, ty + 2, on ? 0xFFFFFFFF : 0xFFB8C0CC);
		hit(tx, ty, tw, 12, r, null);
		return tx + tw;
	}

	/** The recent servers list (opens upward) and the tooltip: drawn after everything else. */
	public void drawOverlay(int mouseX, int mouseY, int screenW, int screenH) {
		if (this.recentOpen && multiplayer) {
			FontRenderer f = font();
			this.listW = Math.min(this.w, 170);
			this.listH = this.recent.size() * 14 + 22;
			this.listX = this.x + this.w - this.listW;
			this.listY = this.y - this.listH - 3;
			RenderUtil.shadow(this.listX, this.listY, this.listW, this.listH, 6.0F, 6.0F, 0x80000000);
			RenderUtil.roundedRect(this.listX, this.listY, this.listW, this.listH, 6.0F, 0xF5111823);
			float ry = this.listY + 3;
			f.drawStringWithShadow("RECENT SERVERS", this.listX + 7, ry + 3, 0xFF64748B);
			ry += 14;
			for (String[] r : this.recent) {
				boolean picked = r[1].equals(pickedAddress);
				boolean hover = Widgets.inside(mouseX, mouseY, this.listX + 2, ry, this.listW - 4, 14);
				if (hover || picked) {
					RenderUtil.roundedRect(this.listX + 2, ry, this.listW - 4, 14, 4.0F,
							Theme.withAlpha(Theme.accent, hover ? 0.4F : 0.2F));
				}
				f.drawStringWithShadow(net.aeroclient.util.TextUtil.trim(f, r[0], (int) this.listW - 16), this.listX + 7, ry + 3,
						0xFFFFFFFF);
				ry += 14;
			}
			boolean hover = Widgets.inside(mouseX, mouseY, this.listX + 2, ry, this.listW - 4, 14);
			if (hover) {
				RenderUtil.roundedRect(this.listX + 2, ry, this.listW - 4, 14, 4.0F, Theme.withAlpha(Theme.accent, 0.4F));
			}
			f.drawStringWithShadow("All servers...", this.listX + 7, ry + 3, 0xFFB8C0CC);
			this.listH = ry + 16 - this.listY;
		}
		if (this.tip != null && !this.recentOpen) {
			Widgets.tooltip(font(), this.tip, mouseX, mouseY, screenW, screenH, false, 1.0F);
		}
	}

	/** A click: true if the panel used it. */
	public boolean click(int mouseX, int mouseY) {
		if (this.recentOpen && multiplayer) {
			if (Widgets.inside(mouseX, mouseY, this.listX, this.listY, this.listW, this.listH)) {
				float ry = this.listY + 17;
				for (String[] r : this.recent) {
					if (Widgets.inside(mouseX, mouseY, this.listX + 2, ry, this.listW - 4, 14)) {
						pickedName = r[0];
						pickedAddress = r[1];
						this.recentOpen = false;
						Widgets.click(1.0F);
						return true;
					}
					ry += 14;
				}
				if (Widgets.inside(mouseX, mouseY, this.listX + 2, ry, this.listW - 4, 14)) {
					this.recentOpen = false;
					Widgets.click(1.0F);
					this.mc.displayGuiScreen(new GuiMultiplayer(this.screen));
				}
				return true;
			}
			this.recentOpen = false;
		}
		for (Object[] hh : this.hits) {
			if (Widgets.inside(mouseX, mouseY, (Float) hh[0], (Float) hh[1], (Float) hh[2], (Float) hh[3])) {
				Widgets.click(1.0F);
				((Runnable) hh[4]).run();
				return true;
			}
		}
		return false;
	}

	private void play() {
		if (!multiplayer) {
			this.mc.displayGuiScreen(new GuiScreenIntegratedServerStartup(this.screen));
			return;
		}
		String address = pickedAddress, name = pickedName;
		if (Party.inParty() && Party.members().size() >= 2 && Party.isLeader()) {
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
