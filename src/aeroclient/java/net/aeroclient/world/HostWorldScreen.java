package net.aeroclient.world;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.social.Social;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.GuiScreen;

/**
 * Host World settings: who can join (all friends or only ones you invite),
 * the game mode friends play in, difficulty and cheats, and your friends
 * list with Invite / Kick. "Start hosting" opens your world to them; while
 * hosting, changes apply right away.
 */
public class HostWorldScreen extends GuiScreen {

	/** The Game Modes button in the header (only while hosting): where it was drawn. */
	private float gamesX, gamesY, gamesW;


	private static final String[] WHO = { "All friends", "Only invited" };
	private static final String[] MODES = { "Survival", "Creative", "Adventure", "Spectator" };
	private static final String[] DIFFS = { "Peaceful", "Easy", "Normal", "Hard" };
	private static final int ROW = 22;

	private final GuiScreen parent;
	private final long opened = System.currentTimeMillis();
	private int who, mode, diff;
	private boolean cheats;
	private final float[] pill = { -1, -1, -1 }; // sliding highlight in each choice
	private float cheatsAnim;
	private float x, y, w, h, listX, listY, listW, listH, btnY;
	/** Wide: settings on the left, friends on the right. Narrow: one column. */
	private boolean wide;
	private float labelX, choiceX, choiceW, whoY, modeY, diffY, cheatsY, friendsY, sideX, sideW;
	private float scroll, scrollTo;
	private String error = "";
	private long errorAt;

	public HostWorldScreen(GuiScreen parent) {
		this.parent = parent;
		if (HostWorld.isHosting()) {
			this.who = HostWorld.who() == HostWorld.Who.FRIENDS ? 0 : 1;
			this.mode = HostWorld.gameMode;
			this.diff = HostWorld.difficulty;
			this.cheats = HostWorld.cheats;
		} else {
			// start from the world as it is now
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
			this.who = 0;
			try {
				this.mode = mc.playerController.getCurrentGameType().getID();
				this.diff = mc.world.getDifficulty().getDifficultyId();
			} catch (Throwable t) {
				this.mode = 0;
				this.diff = 2;
			}
			if (this.mode < 0 || this.mode > 3) {
				this.mode = 0;
			}
			this.cheats = false;
		}
		this.cheatsAnim = this.cheats ? 1 : 0;
	}

	@Override
	public void initGui() {
		this.wide = this.width >= 460;
		this.w = this.wide ? Math.min(this.width - 16, 520) : Math.min(this.width - 16, 340);
		this.h = this.wide ? Math.min(this.height - 16, 262) : Math.min(this.height - 16, 300);
		this.x = (this.width - this.w) / 2.0F;
		this.y = (this.height - this.h) / 2.0F;
		this.btnY = this.y + this.h - 28;
		float bottom = this.btnY - 24; // the privacy note goes under the content
		if (this.wide) {
			// left: settings, a label above each choice
			this.sideW = (this.w - 28) * 0.52F;
			this.labelX = this.x + 16;
			this.choiceX = this.x + 14;
			this.choiceW = this.sideW;
			this.whoY = this.y + 54;
			this.modeY = this.whoY + 36;
			this.diffY = this.modeY + 36;
			this.cheatsY = this.diffY + 30;
			// right: friends
			this.sideX = this.x + 14 + this.sideW + 12;
			this.friendsY = this.y + 56;
			this.listX = this.sideX;
			this.listW = this.x + this.w - 14 - this.sideX;
			this.listY = this.friendsY + 12;
		} else {
			// one column, label left of each choice
			this.labelX = this.x + 16;
			this.choiceX = this.x + 118;
			this.choiceW = this.w - 118 - 14;
			this.whoY = this.y + 52;
			this.modeY = this.y + 74;
			this.diffY = this.y + 96;
			this.cheatsY = this.y + 118;
			this.sideX = this.x + 14;
			this.friendsY = this.y + 148;
			this.listX = this.x + 12;
			this.listW = this.w - 24;
			this.listY = this.y + 162;
		}
		this.listH = Math.max(ROW + 2, bottom - this.listY);
	}

	private float shown() {
		float t = Math.min(1.0F, (System.currentTimeMillis() - this.opened) / 240.0F);
		return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
	}

	private List<Social.Friend> friends() {
		List<Social.Friend> in = new ArrayList<>(), on = new ArrayList<>(), off = new ArrayList<>();
		for (Social.Friend f : Social.friends) {
			(HostWorld.isJoined(f.name) ? in : f.online ? on : off).add(f);
		}
		in.addAll(on);
		in.addAll(off);
		return in;
	}

	private String blocked() {
		if (!Social.available()) {
			return "Log in to your Aero account to host a world.";
		}
		if (!HostWorld.supported()) {
			return "Host World works in the browser version of Aero Client.";
		}
		if (!HostWorld.inOwnWorld()) {
			return "Open one of your singleplayer worlds first.";
		}
		return null;
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		Theme.pause();
		float a = shown();
		RenderUtil.rect(0, 0, this.width, this.height, Theme.withAlpha(0xFF05070B, 0.45F * a));
		float s = 0.92F + 0.08F * a, cx = this.x + this.w / 2.0F, cy = this.y + this.h / 2.0F;
		GlStateManager.pushMatrix();
		GlStateManager.translate(cx, cy, 0);
		GlStateManager.scale(s, s, 1);
		GlStateManager.translate(-cx, -cy, 0);
		float mx = (mouseX - cx) / s + cx, my = (mouseY - cy) / s + cy;

		Widgets.panel(this.x, this.y, this.w, this.h, 12.0F, 0xFF2B3646, 0xF2182029, 0xF20E131A, 18.0F,
				Theme.withAlpha(Theme.accent, 0.18F), a);
		// a thin accent line at the top
		RenderUtil.gradientH(this.x + 20, this.y + 1, this.x + this.w - 20, this.y + 2, Theme.withAlpha(Theme.accent, 0),
				Theme.withAlpha(Theme.accent, 0.8F * a));

		// header: globe, title, world name
		float ix = this.x + 26, iy = this.y + 26;
		RenderUtil.glow(ix - 13, iy - 13, 26, 26, 13, 6, Theme.withAlpha(Theme.accent, 0.3F * a));
		RenderUtil.circle(ix, iy, 13, Theme.withAlpha(Theme.mix(Theme.accent, 0xFF0B1220, 0.55F), a));
		RenderUtil.roundedOutline(ix - 13, iy - 13, 26, 26, 13, 1.0F, Theme.withAlpha(Theme.accent, 0.8F * a));
		PixelIcons.HOME.drawCentered(ix, iy, 2.0F, Theme.withAlpha(0xFFFFFFFF, a));
		Widgets.text(this.fontRendererObj, "Host World", this.x + 46, this.y + 15, 0xFFFFFFFF, a);
		// Game Modes (while hosting), left of the Hosting light
		this.gamesW = 0;
		if (HostWorld.isHosting()) {
			String gl = HostGames.running() != null ? "Game on" : "Game Modes";
			float gw = this.fontRendererObj.getStringWidth(gl) + 16;
			float sw = this.fontRendererObj.getStringWidth("Hosting") + 22;
			this.gamesX = this.x + this.w - 14 - sw - 6 - gw;
			this.gamesY = this.y + 14;
			this.gamesW = gw;
			boolean over = Widgets.inside(mx, my, this.gamesX, this.gamesY, gw, 16);
			RenderUtil.roundedRect(this.gamesX, this.gamesY, gw, 16, 8, Theme.withAlpha(Theme.accent, (over ? 0.5F : 0.3F) * a));
			RenderUtil.roundedOutline(this.gamesX, this.gamesY, gw, 16, 8, 1.0F, Theme.withAlpha(Theme.accent, 0.8F * a));
			Widgets.text(this.fontRendererObj, gl, this.gamesX + 8, this.gamesY + 4, 0xFFFFFFFF, a);
			if (over) {
				Widgets.handCursor();
			}
		}
		Widgets.text(this.fontRendererObj, trim("\"" + HostWorld.worldName() + "\"", (int) (this.w - 160 - (this.gamesW > 0 ? this.gamesW + 6 : 0))),
				this.x + 46, this.y + 27, Theme.textFaded, a);
		status(this.x + this.w - 14, this.y + 18, a);

		RenderUtil.rect(this.x + 14, this.y + 46, this.x + this.w - 14, this.y + 47, Theme.withAlpha(0xFF2B3646, a));

		// settings
		setting("Who can join", 0, WHO, this.who, this.whoY, mx, my, a);
		setting("Friends play in", 1, MODES, this.mode, this.modeY, mx, my, a);
		setting("Difficulty", 2, DIFFS, this.diff, this.diffY, mx, my, a);
		label("Friends can use cheats", this.labelX, this.cheatsY + 5, a);
		this.cheatsAnim += ((this.cheats ? 1 : 0) - this.cheatsAnim) * 0.3F;
		float swX = switchX();
		boolean overSwitch = Widgets.inside(mx, my, swX - 4, this.cheatsY, Widgets.SWITCH_W + 8, 16);
		Widgets.drawSwitch(swX, this.cheatsY + 3, this.cheatsAnim, overSwitch ? 1 : 0, a);
		if (overSwitch) {
			Widgets.handCursor();
		}
		if (this.wide) {
			RenderUtil.rect(this.sideX - 7, this.y + 54, this.sideX - 6, this.btnY - 28, Theme.withAlpha(0xFF2B3646, a));
		} else {
			RenderUtil.rect(this.x + 14, this.y + 140, this.x + this.w - 14, this.y + 141, Theme.withAlpha(0xFF2B3646, a));
		}

		// friends
		List<Social.Friend> fr = friends();
		int inWorld = HostWorld.players().size();
		Widgets.text(this.fontRendererObj, "Friends", this.sideX + 2, this.friendsY, 0xFFFFFFFF, a);
		String count = inWorld > 0 ? inWorld + " in your world" : this.who == 0 ? "Online friends get an invite" : "Pick who to invite";
		GlStateManager.pushMatrix();
		float cw = this.fontRendererObj.getStringWidth(count) * 0.75F;
		GlStateManager.translate(this.listX + this.listW - 2 - cw, this.friendsY + 1.5F, 0);
		GlStateManager.scale(0.75F, 0.75F, 1);
		Widgets.text(this.fontRendererObj, count, 0, 0, Theme.textFaded, a);
		GlStateManager.popMatrix();
		drawList(fr, mx, my, a);

		// privacy note or what's in the way
		String why = blocked();
		float ny = this.btnY - 20;
		if (why != null) {
			PixelIcons.INFO.draw(this.x + 16, ny + 2, 1.0F, Theme.withAlpha(0xFFFBBF24, a));
			Widgets.text(this.fontRendererObj, trim(why, this.w - 46), this.x + 28, ny + 2, 0xFFFDE68A, a);
		} else if (!this.error.isEmpty() && System.currentTimeMillis() - this.errorAt < 8000L) {
			PixelIcons.INFO.draw(this.x + 16, ny + 2, 1.0F, Theme.withAlpha(0xFFF87171, a));
			Widgets.text(this.fontRendererObj, trim(this.error, this.w - 46), this.x + 28, ny + 2, 0xFFFCA5A5, a);
		} else {
			PixelIcons.LOCK.draw(this.x + 16, ny + 2, 1.0F, Theme.withAlpha(0xFF4ADE80, a));
			Widgets.text(this.fontRendererObj, "Only friends can join. Everyone's IP stays hidden.", this.x + 28, ny + 2,
					0xFF86EFAC, a);
		}

		// buttons
		float bw = (this.w - 28 - 8) / 2.0F;
		button(this.x + 14, bw, "Back", false, true, mx, my, a);
		String main = HostWorld.isStarting() ? "Starting..." : HostWorld.isHosting() ? "Stop hosting" : "Start hosting";
		button(this.x + 14 + bw + 8, bw, main, true, why == null && !HostWorld.isStarting(), mx, my, a);

		GlStateManager.popMatrix();
		Theme.resume();
	}

	private void status(float right, float y, float a) {
		boolean on = HostWorld.isHosting();
		String s = on ? "Hosting" : HostWorld.isStarting() ? "Starting" : "Not hosting";
		float tw = this.fontRendererObj.getStringWidth(s), pw = tw + 22, px = right - pw;
		int col = on ? 0xFF22C55E : 0xFF64748B;
		RenderUtil.roundedRect(px, y - 4, pw, 16, 8, Theme.withAlpha(col, 0.16F * a));
		RenderUtil.roundedOutline(px, y - 4, pw, 16, 8, 1.0F, Theme.withAlpha(col, 0.55F * a));
		float pulse = on ? 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 260.0) : 0;
		if (on) {
			RenderUtil.circle(px + 9, y + 4, 3.0F + 2.0F * pulse, Theme.withAlpha(col, 0.25F * (1 - pulse) * a));
		}
		RenderUtil.circle(px + 9, y + 4, 3.0F, Theme.withAlpha(on ? 0xFF4ADE80 : col, a));
		Widgets.text(this.fontRendererObj, s, px + 16, y, on ? 0xFFBBF7D0 : 0xFFCBD5E1, a);
	}

	private float switchX() {
		return this.choiceX + this.choiceW - Widgets.SWITCH_W - 2;
	}

	/** A setting's label and its row of choices (label on top when wide, on the left when narrow). */
	private void setting(String name, int id, String[] labels, int sel, float rowY, float mx, float my, float a) {
		if (this.wide) {
			label(name, this.labelX, rowY, a);
			choice(id, labels, sel, this.choiceX, rowY + 11, this.choiceW, mx, my, a);
		} else {
			label(name, this.labelX, rowY + 5, a);
			choice(id, labels, sel, this.choiceX, rowY, this.choiceW, mx, my, a);
		}
	}

	private float choiceY(float rowY) {
		return this.wide ? rowY + 11 : rowY;
	}

	private void label(String s, float x, float y, float a) {
		Widgets.text(this.fontRendererObj, s, x, y, 0xFFCBD5E1, a);
	}

	/** A row of choices with a highlight that slides to the picked one. */
	private void choice(int id, String[] labels, int sel, float x, float y, float w, float mx, float my, float a) {
		float sw = w / labels.length;
		RenderUtil.roundedRect(x, y, w, 16, 8, Theme.withAlpha(0xFF0B1118, a));
		RenderUtil.roundedOutline(x, y, w, 16, 8, 1.0F, Theme.withAlpha(0xFF2B3646, a));
		if (this.pill[id] < 0) {
			this.pill[id] = sel;
		}
		this.pill[id] += (sel - this.pill[id]) * 0.3F;
		float px = x + this.pill[id] * sw;
		RenderUtil.roundedRect(px + 1, y + 1, sw - 2, 14, 7, Theme.withAlpha(Theme.mix(Theme.accent, 0xFF000000, 0.25F), a));
		RenderUtil.glow(px + 1, y + 1, sw - 2, 14, 7, 4, Theme.withAlpha(Theme.accent, 0.25F * a));
		for (int i = 0; i < labels.length; i++) {
			float bx = x + i * sw;
			boolean over = Widgets.inside(mx, my, bx, y, sw, 16);
			String l = labels[i];
			GlStateManager.pushMatrix();
			float tw = this.fontRendererObj.getStringWidth(l);
			float sc = tw > sw - 6 ? (sw - 6) / tw : 1.0F;
			GlStateManager.translate(bx + sw / 2.0F, y + 8 - 4 * sc, 0);
			GlStateManager.scale(sc, sc, 1);
			Widgets.textCentered(this.fontRendererObj, l, 0, 0, i == sel ? 0xFFFFFFFF : over ? 0xFFE2E8F0 : 0xFF94A3B8, a);
			GlStateManager.popMatrix();
			if (over && i != sel) {
				Widgets.handCursor();
			}
		}
	}

	private void drawList(List<Social.Friend> fr, float mx, float my, float a) {
		float lx = this.listX, lw = this.listW;
		RenderUtil.roundedRect(lx, this.listY, lw, this.listH, 8, Theme.withAlpha(0xFF0B1118, 0.8F * a));
		if (fr.isEmpty()) {
			PixelIcons.ADD_FRIEND.drawCentered(lx + lw / 2.0F, this.listY + this.listH / 2.0F - 8, 2.0F,
					Theme.withAlpha(0xFF475569, a));
			Widgets.textCentered(this.fontRendererObj, "Add friends in Social to play", lx + lw / 2.0F,
					this.listY + this.listH / 2.0F + 8, Theme.textFaded, a);
			return;
		}
		float max = Math.max(0, fr.size() * ROW - this.listH + 4);
		this.scrollTo = Math.max(0, Math.min(max, this.scrollTo));
		this.scroll += (this.scrollTo - this.scroll) * 0.35F;
		RenderUtil.pushClip(lx, this.listY, lx + lw, this.listY + this.listH);
		long now = System.currentTimeMillis();
		for (int i = 0; i < fr.size(); i++) {
			float ry = this.listY + 2 + i * ROW - this.scroll;
			if (ry + ROW < this.listY || ry > this.listY + this.listH) {
				continue;
			}
			float ra = a * Math.min(1.0F, Math.max(0, (now - this.opened - 120 - i * 40) / 200.0F));
			Social.Friend f = fr.get(i);
			boolean rowOver = Widgets.inside(mx, my, lx, Math.max(ry, this.listY), lw,
					Math.min(ry + ROW, this.listY + this.listH) - Math.max(ry, this.listY));
			if (rowOver) {
				RenderUtil.roundedRect(lx + 3, ry, lw - 6, ROW - 2, 6, Theme.withAlpha(0xFF1A2330, ra));
			}
			Social.drawHead(f.name, lx + 8, ry + 3, 14);
			RenderUtil.circle(lx + 21, ry + 16, 2.6F, Theme.withAlpha(0xFF0B1118, ra));
			RenderUtil.circle(lx + 21, ry + 16, 1.8F, Theme.withAlpha(f.online ? 0xFF22C55E : 0xFF64748B, ra));
			Widgets.text(this.fontRendererObj, f.name, lx + 28, ry + 3, 0xFFFFFFFF, ra);
			boolean joined = HostWorld.isJoined(f.name), invited = HostWorld.isInvited(f.name);
			String st = joined ? "In your world" : invited && HostWorld.isHosting() ? "Invited" : f.online ? "Online" : "Offline";
			int stc = joined ? 0xFF4ADE80 : invited && HostWorld.isHosting() ? Theme.accentLight : 0xFF64748B;
			GlStateManager.pushMatrix();
			GlStateManager.translate(lx + 28, ry + 12.5F, 0);
			GlStateManager.scale(0.75F, 0.75F, 1);
			Widgets.text(this.fontRendererObj, st, 0, 0, stc, ra);
			GlStateManager.popMatrix();
			// the button on the right
			String b;
			int col;
			if (joined) {
				b = "Kick";
				col = 0xFFEF4444;
			} else if (invited) {
				b = "Invited";
				col = 0xFF22C55E;
			} else {
				b = "Invite";
				col = Theme.accent;
			}
			float bw = 50, bx = lx + lw - bw - 6, by = ry + 3;
			boolean over = Widgets.inside(mx, my, bx, by, bw, 14) && rowOver;
			RenderUtil.roundedRect(bx, by, bw, 14, 7, Theme.withAlpha(col, (over ? 0.35F : 0.18F) * ra));
			RenderUtil.roundedOutline(bx, by, bw, 14, 7, 1.0F, Theme.withAlpha(col, 0.7F * ra));
			if (invited && !joined) {
				PixelIcons.CHECK.draw(bx + 7, by + 4, 0.8F, Theme.withAlpha(0xFFBBF7D0, ra));
				Widgets.text(this.fontRendererObj, b, bx + 15, by + 3, 0xFFBBF7D0, ra);
			} else {
				Widgets.textCentered(this.fontRendererObj, b, bx + bw / 2.0F, by + 3, 0xFFFFFFFF, ra);
			}
			if (over) {
				Widgets.handCursor();
			}
		}
		RenderUtil.popClip();
		if (max > 0) { // a thin scroll bar
			float th = Math.max(16, this.listH * this.listH / (this.listH + max));
			float ty = this.listY + (this.listH - th) * (this.scroll / max);
			RenderUtil.roundedRect(lx + lw - 3, ty + 2, 2, th - 4, 1, Theme.withAlpha(0xFF475569, a));
		}
	}

	private void button(float bx, float bw, String label, boolean main, boolean on, float mx, float my, float a) {
		boolean hover = on && Widgets.inside(mx, my, bx, this.btnY, bw, 18);
		boolean stop = main && HostWorld.isHosting();
		int fill;
		if (main) {
			int base = stop ? 0xFFEF4444 : Theme.accent;
			fill = Theme.mix(hover ? Theme.mix(base, 0xFFFFFFFF, 0.2F) : base, 0xFF000000, 0.22F);
			if (!on) {
				fill = 0xFF334155;
			}
		} else {
			fill = hover ? 0xFF263142 : 0xFF1C2532;
		}
		if (main && on && !stop) {
			RenderUtil.glow(bx, this.btnY, bw, 18, 9, 5, Theme.withAlpha(Theme.accent, (hover ? 0.4F : 0.22F) * a));
		}
		RenderUtil.roundedRect(bx, this.btnY, bw, 18, 9, Theme.withAlpha(fill, a));
		if (!main) {
			RenderUtil.roundedOutline(bx, this.btnY, bw, 18, 9, 1.0F, Theme.withAlpha(0xFF2B3646, a));
		}
		Widgets.textCentered(this.fontRendererObj, label, bx + bw / 2.0F, this.btnY + 5, on ? 0xFFFFFFFF : 0xFF94A3B8, a);
		if (hover) {
			Widgets.handCursor();
		}
	}

	private String trim(String s, float max) {
		if (this.fontRendererObj.getStringWidth(s) <= max) {
			return s;
		}
		return this.fontRendererObj.trimStringToWidth(s, (int) max - 8) + "...";
	}

	// ---------------- input ----------------

	private float[] unscale(int mouseX, int mouseY) {
		float s = 0.92F + 0.08F * shown(), cx = this.x + this.w / 2.0F, cy = this.y + this.h / 2.0F;
		return new float[] { (mouseX - cx) / s + cx, (mouseY - cy) / s + cy };
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) {
		if (button != 0) {
			return;
		}
		float[] m = unscale(mouseX, mouseY);
		float mx = m[0], my = m[1];
		if (this.gamesW > 0 && Widgets.inside(mx, my, this.gamesX, this.gamesY, this.gamesW, 16)) {
			Widgets.click(1.0F);
			this.mc.displayGuiScreen(new AeroHostGamesScreen(this));
			return;
		}
		int pick;
		if ((pick = pickIn(WHO.length, this.choiceX, choiceY(this.whoY), this.choiceW, mx, my)) >= 0 && pick != this.who) {
			this.who = pick;
			changed();
			return;
		}
		if ((pick = pickIn(MODES.length, this.choiceX, choiceY(this.modeY), this.choiceW, mx, my)) >= 0 && pick != this.mode) {
			this.mode = pick;
			changed();
			return;
		}
		if ((pick = pickIn(DIFFS.length, this.choiceX, choiceY(this.diffY), this.choiceW, mx, my)) >= 0 && pick != this.diff) {
			this.diff = pick;
			changed();
			return;
		}
		if (Widgets.inside(mx, my, switchX() - 4, this.cheatsY, Widgets.SWITCH_W + 8, 16)) {
			this.cheats = !this.cheats;
			changed();
			return;
		}
		// friends
		float lx = this.listX, lw = this.listW;
		if (Widgets.inside(mx, my, lx, this.listY, lw, this.listH)) {
			List<Social.Friend> fr = friends();
			int i = (int) ((my - this.listY - 2 + this.scroll) / ROW);
			if (i >= 0 && i < fr.size()) {
				float ry = this.listY + 2 + i * ROW - this.scroll, bx = lx + lw - 56;
				if (Widgets.inside(mx, my, bx, ry + 3, 50, 14)) {
					Social.Friend f = fr.get(i);
					Widgets.click(1.0F);
					if (HostWorld.isJoined(f.name)) {
						HostWorld.kick(f.name);
					} else if (HostWorld.isInvited(f.name)) {
						HostWorld.uninvite(f.name);
					} else {
						HostWorld.invite(f.name);
					}
				}
			}
			return;
		}
		float bw = (this.w - 28 - 8) / 2.0F;
		if (Widgets.inside(mx, my, this.x + 14, this.btnY, bw, 18)) {
			Widgets.click(0.9F);
			this.mc.displayGuiScreen(this.parent);
		} else if (Widgets.inside(mx, my, this.x + 14 + bw + 8, this.btnY, bw, 18) && blocked() == null
				&& !HostWorld.isStarting()) {
			Widgets.click(1.2F);
			if (HostWorld.isHosting()) {
				HostWorld.stop();
			} else {
				HostWorld.start(this.who == 0 ? HostWorld.Who.FRIENDS : HostWorld.Who.INVITED, this.mode, this.diff, this.cheats,
						(ok, msg) -> {
							if (ok) {
								net.aeroclient.toast.Toasts.info("You're hosting \"" + HostWorld.worldName() + "\"",
										this.who == 0 ? "Your online friends got an invite." : "Friends you invite can join.");
							} else {
								this.error = msg;
								this.errorAt = System.currentTimeMillis();
							}
						});
			}
		}
	}

	private int pickIn(int n, float x, float y, float w, float mx, float my) {
		if (!Widgets.inside(mx, my, x, y, w, 16)) {
			return -1;
		}
		return Math.min(n - 1, (int) ((mx - x) / (w / n)));
	}

	private void changed() {
		Widgets.click(1.1F);
		if (HostWorld.isHosting()) {
			HostWorld.update(this.who == 0 ? HostWorld.Who.FRIENDS : HostWorld.Who.INVITED, this.mode, this.diff, this.cheats);
		}
	}

	@Override
	public void handleMouseInput() throws java.io.IOException {
		super.handleMouseInput();
		int d = Mouse.getEventDWheel();
		if (d != 0) {
			this.scrollTo -= Math.signum(d) * ROW;
		}
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) {
			this.mc.displayGuiScreen(this.parent);
		}
	}
}
