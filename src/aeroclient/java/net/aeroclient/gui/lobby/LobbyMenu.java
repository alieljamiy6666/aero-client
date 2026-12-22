package net.aeroclient.gui.lobby;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroServer;
import net.aeroclient.gui.AeroBranding;
import net.aeroclient.gui.AeroSettingsScreen;
import net.aeroclient.gui.AeroWardrobeScreen;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.social.AeroSocialScreen;
import net.aeroclient.social.Emoji;
import net.aeroclient.social.Party;
import net.aeroclient.social.PartyBar;
import net.aeroclient.social.Social;
import net.aeroclient.social.SocialModule;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.profile.DefaultSkins;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.SkinModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/**
 * The party lobby main menu (Step 39), like the OneClient party photos and a
 * Fortnite lobby: the lobby with your party standing in it fills the screen;
 * a bar across the top (logo, Play / Mods / Cosmetics / Social / Settings /
 * Options, then your account and the corner buttons); on the left an FPS card,
 * a clock card and the party chat, with the party bar under them; and the play
 * card at the bottom right.
 *
 * AeroMainMenu uses this when the lobby is on (it's the default; the old menu
 * with the buttons in the middle is in Aero Settings).
 */
public final class LobbyMenu {

	public static final int TOP = 24; // the top bar's height

	private static final String[] NAV = { "Play", "Mods", "Cosmetics", "Social", "Settings", "Options" };
	private static final String[] QUICK_EMOJI = { "\uD83D\uDE00", "\uD83D\uDE02", "\u2764\uFE0F", "\uD83D\uDC4D", "\uD83D\uDD25",
			"\uD83C\uDF89", "\uD83D\uDE2E", "\uD83D\uDC4B" };

	private final Minecraft mc = Minecraft.getMinecraft();
	private final GuiScreen menu;
	private final PartyBar bar;
	private int width, height;
	private GuiTextField chatField;
	private boolean emojiOpen = false;
	private float emojiX, emojiY;
	private final List<Object[]> hits = new ArrayList<>(); // x, y, w, h, Runnable, tooltip
	private String tip = null;
	private float cardsX = 8, cardsW;
	/** The players standing in the lobby this frame. */
	private final List<LobbyScene.Spot> spots = new ArrayList<>();
	private final List<float[]> empty = new ArrayList<>();

	/** Where the buttons on the right of the top bar start (the menu says). */
	private float rightStart;

	public void setRightStart(float x) {
		this.rightStart = x;
	}

	public LobbyMenu(GuiScreen menu, PartyBar bar) {
		this.menu = menu;
		this.bar = bar;
	}

	private FontRenderer font() {
		return this.mc.fontRendererObj;
	}

	/** Lays things out for the screen size (from the menu's initGui). */
	public void init(int width, int height) {
		this.width = width;
		this.height = height;
		this.cardsW = Math.max(118, Math.min(150, width * 0.27F));
		String keep = this.chatField == null ? "" : this.chatField.getText();
		this.chatField = new GuiTextField(0, font(), 0, 0, (int) this.cardsW - 34, 12);
		this.chatField.setMaxStringLength(200);
		this.chatField.setEnableBackgroundDrawing(false);
		this.chatField.setText(keep);
	}

	/** The right side of the top bar that's free (for the account and the corner buttons). */
	public float navRight() {
		return this.width;
	}

	public boolean chatFocused() {
		return this.chatField != null && this.chatField.isFocused();
	}

	public void update() {
		if (this.chatField != null) {
			this.chatField.updateCursorCounter();
		}
	}

	private void hit(float x, float y, float w, float h, Runnable r, String tooltip) {
		this.hits.add(new Object[] { x, y, w, h, r, tooltip });
	}

	private void small(String s, float x, float y, int color, float k) {
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		GlStateManager.scale(k, k, 1.0F);
		font().drawStringWithShadow(s, 0, 0, color);
		GlStateManager.popMatrix();
	}

	// ---------------- the lobby itself ----------------

	/** Who stands in the lobby: you in the middle, your party around you. */
	private void collectSpots() {
		this.spots.clear();
		this.empty.clear();
		String me = AeroAccount.isLoggedIn() ? AeroAccount.getUsername() : EaglerProfile.getName();
		SkinModel model = EaglerProfile.getActiveSkinModel();
		LobbyScene.Spot you = new LobbyScene.Spot(me, EaglerProfile.getActiveSkinResourceLocation(), model == SkinModel.ALEX,
				EaglerProfile.getActiveCapeResourceLocation(), true);
		this.spots.add(you);
		for (Party.Member m : Party.members()) {
			if (m.name.equalsIgnoreCase(me)) {
				continue;
			}
			DefaultSkins skin = DefaultSkins.getSkinFromId(m.skin);
			this.spots.add(new LobbyScene.Spot(m.name, skin.location, skin.model == SkinModel.ALEX, null, false));
		}
		// empty spots next to you: "+ Invite" (only with an Aero account)
		int extra = AeroServer.isSetUp() && AeroAccount.isLoggedIn() ? Math.max(0, Math.min(2, 4 - this.spots.size())) : 0;
		LobbyScene.layout(this.spots, extra, this.empty);
	}

	/** Draws the lobby (call first) and then the menu's own parts. */
	public void draw(int mouseX, int mouseY) {
		this.hits.clear();
		this.tip = null;
		collectSpots();
		float lookX = Math.max(-1.0F, Math.min(1.0F, (mouseX - this.width / 2.0F) / (this.width / 2.0F)));
		float lookY = Math.max(-1.0F, Math.min(1.0F, (mouseY - this.height * 0.45F) / (this.height / 2.0F)));
		LobbyScene scene = LobbyScene.get();
		scene.draw(this.width, this.height, this.spots, lookX, lookY);
		drawTags(scene, mouseX, mouseY);
		drawTopBar(mouseX, mouseY);
		drawCards(mouseX, mouseY);
		for (Object[] h : this.hits) {
			if (Widgets.inside(mouseX, mouseY, (Float) h[0], (Float) h[1], (Float) h[2], (Float) h[3])) {
				if (h[5] != null) {
					this.tip = (String) h[5];
				}
				Widgets.handCursor();
			}
		}
	}

	/** Name tags above the players (like the photo: "2sa  You"), and "+ Invite" on the empty spots. */
	private void drawTags(LobbyScene scene, int mouseX, int mouseY) {
		FontRenderer f = font();
		for (LobbyScene.Spot s : this.spots) {
			if (!s.visible) {
				continue;
			}
			Party.Member m = null;
			for (Party.Member mm : Party.members()) {
				if (mm.name.equalsIgnoreCase(s.name)) {
					m = mm;
				}
			}
			boolean leader = Party.inParty() && s.name.equalsIgnoreCase(Party.leader()) && Party.members().size() >= 2;
			boolean talking = Party.isTalking(s.name);
			boolean hoverPlayer = Widgets.inside(mouseX, mouseY, s.left, s.top, s.right - s.left, s.bottom - s.top);
			String badge = s.you ? "You" : null;
			float tk = 0.75F; // small tags, like the photo
			float nameW = f.getStringWidth(s.name) * tk, badgeW = badge == null ? 0 : f.getStringWidth(badge) * tk + 6;
			float iconW = leader ? 9 : 0;
			float w = 7 + iconW + nameW + (badge == null ? 0 : badgeW + 3) + 1;
			float h = 11, x = s.tagX - w / 2.0F, y = s.tagY - h - 3;
			int border = talking ? 0xFF22C55E : s.you ? Theme.withAlpha(Theme.accent, 0.9F) : hoverPlayer ? 0xCCFFFFFF : 0x55FFFFFF;
			RenderUtil.roundedRect(x, y, w, h, 4.0F, 0xD9101620);
			RenderUtil.roundedOutline(x, y, w, h, 4.0F, 1.0F, border);
			float tx = x + 4;
			if (leader) {
				PixelIcons.STAR.draw(tx, y + 2, 1.0F, 0xFFFACC15);
				tx += iconW;
			}
			small(s.name, tx, y + 2.5F, m != null && !m.online ? 0xFF94A3B8 : 0xFFFFFFFF, tk);
			if (badge != null) {
				float bx = tx + nameW + 3;
				RenderUtil.roundedRect(bx, y + 1.5F, badgeW, h - 3, 2.5F, Theme.mix(Theme.accent, 0xFF000000, 0.15F));
				small(badge, bx + 3, y + 2.5F, 0xFFFFFFFF, tk);
			}
			if (m != null && m.voice && m.muted) {
				RenderUtil.circle(x + w - 1, y + 1, 2.5F, 0xFFEF4444);
			}
			final LobbyScene.Spot spot = s;
			Runnable open = s.you ? () -> this.mc.displayGuiScreen(new AeroWardrobeScreen(this.menu))
					: () -> this.bar.openMemberAt(spot.name, spot.tagX, spot.tagY - 18);
			String t = s.you ? "You: click to change your look" : s.name + (leader ? " (party leader)" : "")
					+ (m != null && !m.online ? " - offline" : talking ? " - talking" : "");
			hit(s.left, s.top, s.right - s.left, s.bottom - s.top, open, t);
			hit(x, y, w, h, open, t);
		}
		for (float[] e : this.empty) {
			float[] p = scene.project(e[0], 1.1F, e[1]);
			if (p == null) {
				continue;
			}
			String label = "Invite";
			float w = f.getStringWidth(label) + 22, h = 16, x = p[0] - w / 2.0F, y = p[1] - h / 2.0F;
			boolean hover = Widgets.inside(mouseX, mouseY, x, y, w, h);
			RenderUtil.roundedRect(x, y, w, h, 8.0F, hover ? 0xCC1E293B : 0x99101620);
			RenderUtil.roundedOutline(x, y, w, h, 8.0F, 1.0F, hover ? Theme.accentLight : 0x66FFFFFF);
			PixelIcons.PLUS.draw(x + 6, y + 4.5F, 1.0F, 0xFFFFFFFF);
			f.drawStringWithShadow(label, x + 16, y + 4, 0xFFFFFFFF);
			hit(x, y, w, h, () -> this.bar.openInviteAt(p[0], y - 2), "Invite a friend to your party");
		}
	}

	// ---------------- the top bar ----------------

	private void drawTopBar(int mouseX, int mouseY) {
		FontRenderer f = font();
		RenderUtil.gradientV(0, 0, this.width, TOP + 8, 0xB0080B12, 0x00080B12);
		// the logo, small, at the top left (the same pixel logo)
		GlStateManager.pushMatrix();
		GlStateManager.translate(8.0F, 4.0F, 0.0F);
		float k = 16.0F / AeroBranding.LOGO_H;
		GlStateManager.scale(k, k, 1.0F);
		AeroBranding.drawLogo(this.mc, 0, 0, 1, false);
		GlStateManager.popMatrix();
		GlStateManager.enableBlend();
		float logoRight = 8 + AeroBranding.LOGO_W * k;

		// the tabs, in the middle
		float total = 0;
		float gap = this.width < 520 ? 10 : 16;
		for (String n : NAV) {
			total += f.getStringWidth(n) + gap;
		}
		total -= gap;
		// the tabs go between the logo and the buttons on the right (your account, language, corner buttons)
		float left = logoRight + 12, right = this.rightStart - 10;
		float nk = Math.max(0.7F, Math.min(1.0F, (right - left) / total));
		float nx = Math.max(left, Math.min(this.width / 2.0F - total * nk / 2.0F, right - total * nk));
		for (int i = 0; i < NAV.length; i++) {
			String n = NAV[i];
			float w = f.getStringWidth(n) * nk;
			boolean on = i == 0;
			boolean hover = Widgets.inside(mouseX, mouseY, nx - 3, 4, w + 6, 16);
			small(n, nx, 8, on ? 0xFFFFFFFF : hover ? 0xFFE5E7EB : 0xFF9AA4B2, nk);
			if (on) {
				RenderUtil.roundedRect(nx + w / 2.0F - 5, 18.5F, 10, 1.5F, 0.75F, Theme.accentLight);
			}
			final int which = i;
			if (i == 3 && (Social.badgeCount() > 0 || !Party.invites().isEmpty())) {
				RenderUtil.circle(nx + w + 2, 7, 2.0F, 0xFFA855F7);
			}
			hit(nx - 3, 4, w + 6, 16, () -> nav(which), null);
			nx += w + gap * nk;
		}
	}

	private void nav(int i) {
		switch (i) {
		case 1:
			net.aeroclient.gui.clickgui.ClickGuiScreen.open(this.menu);
			break;
		case 2:
			this.mc.displayGuiScreen(new AeroWardrobeScreen(this.menu));
			break;
		case 3:
			this.mc.displayGuiScreen(new AeroSocialScreen(this.menu));
			break;
		case 4:
			this.mc.displayGuiScreen(new AeroSettingsScreen(this.menu));
			break;
		case 5:
			this.mc.displayGuiScreen(new GuiOptions(this.menu, this.mc.gameSettings));
			break;
		default:
			break;
		}
	}

	// ---------------- the cards on the left ----------------

	private void drawCards(int mouseX, int mouseY) {
		FontRenderer f = font();
		float x = this.cardsX, w = this.cardsW;
		float barTop = this.height - 24 - 22;
		// the party chat, above the bar
		float chatH = Math.max(46, Math.min(96, (barTop - 4) - (TOP + 60)));
		float chatY = barTop - 4 - chatH;
		float clockH = 30, clockY = chatY - 4 - clockH;
		float fpsH = 15, fpsY = clockY - 4 - fpsH;
		boolean roomForAll = fpsY >= TOP + 4;

		if (roomForAll) {
			// FPS
			RenderUtil.roundedRect(x, fpsY, w, fpsH, 5.0F, 0xCC111823);
			PixelIcons.GAUGE.draw(x + 5, fpsY + 4, 1.0F, 0xFFB8C0CC);
			int fps = Minecraft.getDebugFPS();
			f.drawStringWithShadow(fps + " FPS", x + 16, fpsY + 4, 0xFFFFFFFF);
			String ms = fps > 0 ? net.aeroclient.util.TextUtil.oneDecimal(1000.0F / fps) + " ms" : "";
			small(ms, x + w - 5 - f.getStringWidth(ms) * 0.75F, fpsY + 5, 0xFF8B95A5, 0.75F);
		}
		if (clockY >= TOP + 4) {
			// the clock
			RenderUtil.roundedRect(x, clockY, w, clockH, 5.0F, 0xCC111823);
			Date now = new Date();
			String time = new SimpleDateFormat("h:mm").format(now), ampm = new SimpleDateFormat("a").format(now);
			GlStateManager.pushMatrix();
			GlStateManager.translate(x + 6, clockY + 4, 0.0F);
			GlStateManager.scale(1.5F, 1.5F, 1.0F);
			f.drawStringWithShadow(time, 0, 0, 0xFFFFFFFF);
			GlStateManager.popMatrix();
			small(ampm, x + 8 + f.getStringWidth(time) * 1.5F, clockY + 4, 0xFFB8C0CC, 0.75F);
			small(new SimpleDateFormat("EEEE, MMM d").format(now), x + 6, clockY + 20, 0xFF8B95A5, 0.75F);
			// a little sky: the sun (or moon) between two clouds
			float sx = x + w - 30, sy = clockY + 11;
			int hour = Integer.parseInt(new SimpleDateFormat("H").format(now));
			boolean day = hour >= 6 && hour < 19;
			RenderUtil.circle(sx + 10, sy + 4, 3.0F, day ? 0xFFF59E0B : 0xFFE2E8F0);
			RenderUtil.roundedRect(sx, sy - 3, 9, 3, 1.5F, 0x99CBD5E1);
			RenderUtil.roundedRect(sx + 15, sy + 1, 10, 3, 1.5F, 0x99CBD5E1);
		}

		// the party chat
		RenderUtil.roundedRect(x, chatY, w, chatH, 6.0F, 0xCC111823);
		float px = x + 5, py = chatY + 5;
		String pill = "Party";
		float pw = f.getStringWidth(pill) + 10;
		RenderUtil.roundedRect(px, py, pw, 12, 4.0F, Theme.mix(Theme.accent, 0xFF000000, 0.2F));
		f.drawStringWithShadow(pill, px + 5, py + 2, 0xFFFFFFFF);
		String key = SocialModule.keyName() + ": Social";
		small(key, x + w - 5 - f.getStringWidth(key) * 0.75F, py + 3, 0xFF64748B, 0.75F);
		hit(x + w - 5 - f.getStringWidth(key) * 0.75F - 2, py, f.getStringWidth(key) * 0.75F + 4, 12,
				() -> this.mc.displayGuiScreen(new AeroSocialScreen(this.menu)), "Open Social");

		// the messages, newest at the bottom
		float inputY = chatY + chatH - 17;
		float listTop = py + 15, listBottom = inputY - 3;
		List<Party.ChatLine> lines = Party.chat();
		boolean canChat = Party.inParty() && Party.members().size() >= 2;
		if (lines.isEmpty()) {
			String none = !AeroServer.isSetUp() || !AeroAccount.isLoggedIn() ? "Log in to chat with friends"
					: canChat ? "No messages yet" : "Invite friends to chat here";
			small(none, x + 6, listBottom - 8, 0xFF8B95A5, 0.75F);
		} else {
			float ly = listBottom - 9;
			for (int i = lines.size() - 1; i >= 0 && ly >= listTop; i--) {
				Party.ChatLine l = lines.get(i);
				String who = l.from.isEmpty() ? "" : l.from + ": ";
				float ww = f.getStringWidth(who) * 0.75F;
				if (!who.isEmpty()) {
					small(who, x + 6, ly + 1, l.from.equalsIgnoreCase(Party.me()) ? Theme.accentLight : 0xFFFACC15, 0.75F);
				}
				GlStateManager.pushMatrix();
				GlStateManager.translate(x + 6 + ww, ly + 1, 0.0F);
				GlStateManager.scale(0.75F, 0.75F, 1.0F);
				Emoji.draw(f, Emoji.trim(f, l.text, (int) ((w - 12 - ww) / 0.75F)), 0, 0, l.from.isEmpty() ? 0xFFFCA5A5 : 0xFFE5E7EB);
				GlStateManager.popMatrix();
				ly -= 9;
			}
		}

		// the message box and the emoji button
		boolean hoverBox = Widgets.inside(mouseX, mouseY, x + 4, inputY, w - 8, 13);
		RenderUtil.roundedRect(x + 4, inputY, w - 8, 13, 4.0F, this.chatField.isFocused() ? 0xFF1E2836 : hoverBox ? 0xFF1A2230
				: 0xFF151C27);
		this.chatField.xPosition = (int) x + 8;
		this.chatField.yPosition = (int) inputY + 3;
		if (this.chatField.getText().isEmpty() && !this.chatField.isFocused()) {
			small(canChat ? "Message Party" : "Message Party (invite a friend)", x + 8, inputY + 4, 0xFF64748B, 0.75F);
		}
		this.chatField.setEnabled(canChat);
		this.chatField.drawTextBox();
		float ex = x + w - 17;
		boolean hoverEmoji = Widgets.inside(mouseX, mouseY, ex, inputY, 12, 13);
		PixelIcons.SMILE.drawCentered(ex + 6, inputY + 6.5F, 1.0F, hoverEmoji ? 0xFFFACC15 : 0xFFEAB308);
		hit(ex, inputY, 12, 13, () -> {
			this.emojiOpen = !this.emojiOpen;
			this.emojiX = ex;
			this.emojiY = inputY;
		}, "Emoji");
		if (this.emojiOpen) {
			float ew = QUICK_EMOJI.length * 13 + 4, eh = 17, epx = Math.min(this.width - ew - 4, this.emojiX - ew + 14), epy = this.emojiY - eh - 3;
			RenderUtil.roundedRect(epx, epy, ew, eh, 5.0F, 0xF5111823);
			for (int i = 0; i < QUICK_EMOJI.length; i++) {
				final String e = QUICK_EMOJI[i];
				float cx = epx + 2 + i * 13;
				if (Widgets.inside(mouseX, mouseY, cx, epy + 2, 13, 13)) {
					RenderUtil.roundedRect(cx, epy + 2, 13, 13, 3.0F, 0xFF2B3646);
				}
				Emoji.drawEmoji(e, cx + 2, epy + 4, 9, 1.0F);
				hit(cx, epy + 2, 13, 13, () -> {
					this.chatField.setFocused(true);
					this.chatField.writeText(e);
				}, null);
			}
		}

		// the party bar under the chat
		this.bar.drawLobby((int) x, this.height - 24, mouseX, mouseY);
	}

	/** The tooltip (drawn last). */
	public void drawOverlay(int mouseX, int mouseY) {
		if (this.tip != null) {
			Widgets.tooltip(font(), this.tip, mouseX, mouseY, this.width, this.height, false, 1.0F);
		}
	}

	/** A click: true if the lobby used it. */
	public boolean click(int mouseX, int mouseY, int button) {
		if (button != 0) {
			return false;
		}
		boolean inBox = Widgets.inside(mouseX, mouseY, this.chatField.xPosition - 4, this.chatField.yPosition - 3,
				this.cardsW - 8, 13);
		this.chatField.setFocused(inBox && Party.inParty() && Party.members().size() >= 2);
		for (int i = this.hits.size() - 1; i >= 0; i--) {
			Object[] h = this.hits.get(i);
			if (Widgets.inside(mouseX, mouseY, (Float) h[0], (Float) h[1], (Float) h[2], (Float) h[3])) {
				Widgets.click(1.0F);
				((Runnable) h[4]).run();
				return true;
			}
		}
		if (this.emojiOpen) {
			this.emojiOpen = false;
			return true;
		}
		return inBox;
	}

	/** Typing: true if the chat box took it. */
	public boolean key(char c, int keyCode) {
		if (!this.chatField.isFocused()) {
			return false;
		}
		if (keyCode == 1) { // Escape: stop typing
			this.chatField.setFocused(false);
			this.emojiOpen = false;
			return true;
		}
		if (keyCode == 28 || keyCode == 156) { // Enter: send
			String text = this.chatField.getText();
			if (!text.trim().isEmpty()) {
				Party.say(text, (ok, msg, j) -> {
					if (!ok) {
						Toasts.warning("Couldn't send", msg);
					}
				});
				this.chatField.setText("");
			}
			return true;
		}
		this.chatField.textboxKeyTyped(c, keyCode);
		return true;
	}
}
