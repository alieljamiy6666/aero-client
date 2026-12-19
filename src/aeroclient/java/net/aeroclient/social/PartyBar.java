package net.aeroclient.social;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroServer;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;

/**
 * The Friends Party bar at the bottom left of the main menu (Step 39), like
 * the photo: your party's faces (a ring around whoever is talking), then
 * invite, the microphone and leave, with "Press P to open Social" above it.
 * An invite waiting for you shows here with join and no buttons.
 */
public final class PartyBar {

	private static final int H = 18, HEAD = 12;

	private final Minecraft mc = Minecraft.getMinecraft();
	private final GuiScreen screen;

	private float x, y, w;
	private final List<Object[]> hits = new ArrayList<>(); // x, y, w, h, Runnable, tooltip
	private String tip = null;

	/** Open pop-up: null, "invite" (pick a friend) or a member's name (what to do with them). */
	private String popup = null;
	private float popX, popY, popW, popH;
	private final List<Object[]> popRows = new ArrayList<>(); // label, Runnable (null: a heading), name for a face

	public PartyBar(GuiScreen screen) {
		this.screen = screen;
	}

	private FontRenderer font() {
		return this.mc.fontRendererObj;
	}

	private void hit(float hx, float hy, float hw, float hh, Runnable r, String tooltip) {
		this.hits.add(new Object[] { hx, hy, hw, hh, r, tooltip });
	}

	/** True while a pop-up is open (Escape closes it first). */
	public boolean popupOpen() {
		return this.popup != null;
	}

	public void closePopup() {
		this.popup = null;
	}

	/**
	 * Draws the bar with its bottom-left corner at (left, bottom), at most maxW
	 * wide. Pop-ups are drawn by {@link #drawPopup}, after everything else.
	 */
	public void draw(int left, int bottom, int maxW, int mouseX, int mouseY) {
		this.hits.clear();
		this.tip = null;
		FontRenderer f = font();
		this.x = left;
		this.y = bottom - H;

		// the hint above the bar, like the photo
		String hint = "Press " + SocialModule.keyName() + " to open Social";
		f.drawStringWithShadow(hint, left + 2, this.y - 11, 0xFFB8C0CC);

		if (!AeroServer.isSetUp() || !AeroAccount.isLoggedIn()) {
			String s = AeroServer.isSetUp() ? "Log in to play with friends" : "Party: needs the Aero server";
			this.w = Math.min(maxW, f.getStringWidth(s) + 30);
			boolean hover = Widgets.inside(mouseX, mouseY, this.x, this.y, this.w, H);
			RenderUtil.roundedRect(this.x, this.y, this.w, H, 6.0F, hover ? 0xE0222B38 : 0xCC161D27);
			PixelIcons.USERS.draw(this.x + 6, this.y + 5, 1.0F, Theme.accentLight);
			f.drawStringWithShadow(s, this.x + 18, this.y + 5, 0xFFD6DCE4);
			if (AeroServer.isSetUp()) {
				hit(this.x, this.y, this.w, H, () -> this.mc.displayGuiScreen(new net.aeroclient.gui.setup.AeroAccountScreen(this.screen)),
						"Your Aero account: friends, parties and chat");
			}
			finish(mouseX, mouseY);
			return;
		}

		// an invite waiting: it takes the bar until it's answered
		if (!Party.invites().isEmpty() && this.popup == null) {
			Party.Invite inv = Party.invites().get(0);
			String s = inv.from + " invited you";
			this.w = Math.min(maxW, f.getStringWidth(s) + 18 + 4 + 40 + 6);
			RenderUtil.roundedRect(this.x, this.y, this.w, H, 6.0F, 0xE0182233);
			RenderUtil.roundedOutline(this.x, this.y, this.w, H, 6.0F, 1.0F, Theme.withAlpha(Theme.accent, 0.8F));
			Social.drawHead(inv.from, this.x + 3, this.y + 3, HEAD);
			f.drawStringWithShadow(s, this.x + 18, this.y + 5, 0xFFFFFFFF);
			float bx = this.x + this.w - 42;
			iconButton(bx, PixelIcons.CHECK, 0xFF16A34A, "Join " + inv.from + "'s party", mouseX, mouseY,
					() -> Party.accept(inv, (ok, msg, j) -> {
						if (!ok) {
							Toasts.warning("Couldn't join the party", msg);
						}
					}));
			iconButton(bx + 20, PixelIcons.CLOSE, 0xFF334155, "Not now", mouseX, mouseY, () -> Party.decline(inv));
			finish(mouseX, mouseY);
			return;
		}

		// your party: faces, then the buttons
		List<String> faces = new ArrayList<>();
		if (Party.inParty()) {
			for (Party.Member m : Party.members()) {
				faces.add(m.name);
			}
		} else {
			faces.add(AeroAccount.getUsername());
		}
		int buttons = Party.inParty() ? (Party.members().size() >= 2 ? 3 : 2) : 1;
		float facesW = faces.size() * (HEAD + 3) + 3;
		String label = Party.inParty() ? "" : "Party";
		float labelW = label.isEmpty() ? 0 : f.getStringWidth(label) + 6;
		this.w = Math.min(maxW, facesW + labelW + buttons * 18 + 6);
		RenderUtil.roundedRect(this.x, this.y, this.w, H, 6.0F, 0xCC161D27);
		float fx = this.x + 3;
		for (String name : faces) {
			Party.Member m = member(name);
			boolean off = m != null && !m.online;
			if (Party.isTalking(name)) {
				RenderUtil.roundedRect(fx - 1.5F, this.y + 1.5F, HEAD + 3, HEAD + 3, 3.0F, 0xFF22C55E);
			}
			Social.drawHead(name, fx, this.y + 3, HEAD);
			if (off) {
				RenderUtil.rect(fx, this.y + 3, fx + HEAD, this.y + 3 + HEAD, 0x99000000);
			}
			if (Party.inParty() && name.equalsIgnoreCase(Party.leader())) {
				RenderUtil.rect(fx + 3, this.y + 1, fx + HEAD - 3, this.y + 2.5F, 0xFFFACC15); // a little crown line
			}
			if (m != null && m.voice && m.muted) {
				RenderUtil.circle(fx + HEAD - 1, this.y + HEAD + 1, 2.5F, 0xFFEF4444);
			}
			final String who = name;
			String t = name + (Party.inParty() && name.equalsIgnoreCase(Party.leader()) ? " (leader)" : "")
					+ (off ? " - offline" : m != null && m.voice ? (m.muted ? " - muted" : " - in voice") : "");
			hit(fx, this.y + 3, HEAD, HEAD, () -> openMember(who), t);
			fx += HEAD + 3;
		}
		if (!label.isEmpty()) {
			f.drawStringWithShadow(label, fx + 1, this.y + 5, 0xFFB8C0CC);
			fx += labelW;
		}
		float bx = this.x + this.w - buttons * 18 - 2;
		iconButton(bx, PixelIcons.PLUS, 0xFF2563EB, "Invite friends", mouseX, mouseY, this::openInvite);
		bx += 18;
		if (Party.inParty() && Party.members().size() >= 2) {
			boolean voice = Party.inVoice();
			String t = !Party.voiceSupported() ? "Voice chat works in the browser" : !voice ? "Join the voice chat"
					: Party.noMic() ? "No microphone: you can listen" : Party.muted() ? "Unmute" : "Mute";
			iconButton(bx, PixelIcons.MIC, !voice ? 0xFF334155 : Party.muted() ? 0xFFDC2626 : 0xFF16A34A, t, mouseX, mouseY, () -> {
				if (!Party.voiceSupported()) {
					return;
				}
				if (!Party.inVoice()) {
					Party.toggleVoice();
				} else {
					Party.setMuted(!Party.muted());
				}
			});
			bx += 18;
		}
		if (Party.inParty()) {
			iconButton(bx, PixelIcons.BACK, 0xFF334155, "Leave the party", mouseX, mouseY, () -> Party.leave(null));
		}
		finish(mouseX, mouseY);
	}

	private Party.Member member(String name) {
		for (Party.Member m : Party.members()) {
			if (m.name.equalsIgnoreCase(name)) {
				return m;
			}
		}
		return null;
	}

	private void iconButton(float bx, PixelIcons.Icon icon, int color, String tooltip, int mouseX, int mouseY, Runnable r) {
		boolean hover = Widgets.inside(mouseX, mouseY, bx, this.y + 2, 16, 14);
		RenderUtil.roundedRect(bx, this.y + 2, 16, 14, 4.0F, hover ? Theme.mix(color, 0xFFFFFFFF, 0.15F) : color);
		icon.drawCentered(bx + 8, this.y + 9, 1.0F, 0xFFFFFFFF);
		hit(bx, this.y + 2, 16, 14, r, tooltip);
	}

	private void finish(int mouseX, int mouseY) {
		for (Object[] h : this.hits) {
			if (Widgets.inside(mouseX, mouseY, (Float) h[0], (Float) h[1], (Float) h[2], (Float) h[3])) {
				this.tip = (String) h[5];
				Widgets.handCursor();
			}
		}
	}

	// ---------------- pop-ups ----------------

	private void openInvite() {
		if (this.popup != null && this.popup.equals("invite")) {
			this.popup = null;
			return;
		}
		this.popup = "invite";
		this.popRows.clear();
		this.popRows.add(new Object[] { "Invite to your party", null, null });
		int n = 0;
		for (Social.Friend fr : Social.friends) {
			if (!fr.online || Party.isMember(fr.name)) {
				continue;
			}
			final String name = fr.name;
			this.popRows.add(new Object[] { name, (Runnable) () -> Party.invite(name, (ok, msg, j) -> {
				if (ok) {
					Toasts.show(Toasts.Kind.SUCCESS, "party", "Invited " + name, "They get a pop-up to join.", 3000L);
				} else {
					Toasts.warning("Couldn't invite " + name, msg);
				}
			}), name });
			if (++n >= 6) {
				break;
			}
		}
		if (n == 0) {
			this.popRows.add(new Object[] { Social.friends.isEmpty() ? "Add friends in Social first" : "No friends online right now",
					null, null });
		}
		this.popRows.add(new Object[] { "Open Social...", (Runnable) () -> this.mc.displayGuiScreen(new AeroSocialScreen(this.screen)),
				null });
	}

	private void openMember(String name) {
		if (this.popup != null && this.popup.equalsIgnoreCase(name)) {
			this.popup = null;
			return;
		}
		this.popup = name;
		this.popRows.clear();
		this.popRows.add(new Object[] { name, null, name });
		boolean me = name.equalsIgnoreCase(AeroAccount.getUsername());
		if (me) {
			if (Party.inParty()) {
				this.popRows.add(new Object[] { "Leave the party", (Runnable) () -> Party.leave(null), null });
			} else {
				this.popRows.add(new Object[] { "Invite friends...", (Runnable) this::openInvite, null });
			}
			return;
		}
		if (Social.friend(name) != null) {
			this.popRows.add(new Object[] { "Message", (Runnable) () -> {
				AeroSocialScreen s = new AeroSocialScreen(this.screen);
				this.mc.displayGuiScreen(s);
				s.openChatWith(name);
			}, null });
		}
		if (Party.isLeader()) {
			this.popRows.add(new Object[] { "Make leader", (Runnable) () -> Party.promote(name, null), null });
			this.popRows.add(new Object[] { "Remove from party", (Runnable) () -> Party.kick(name, null), null });
		}
	}

	/** Draws the open pop-up (above the bar) and the tooltip. Call after everything else on the screen. */
	public void drawPopup(int mouseX, int mouseY, int screenW, int screenH) {
		if (this.popup != null) {
			FontRenderer f = font();
			float rw = 0;
			for (Object[] r : this.popRows) {
				rw = Math.max(rw, f.getStringWidth((String) r[0]) + (r[2] != null ? 16 : 0));
			}
			this.popW = rw + 16;
			this.popH = this.popRows.size() * 14 + 6;
			this.popX = this.x;
			this.popY = this.y - 14 - this.popH;
			RenderUtil.shadow(this.popX, this.popY, this.popW, this.popH, 6.0F, 6.0F, 0x80000000);
			RenderUtil.roundedRect(this.popX, this.popY, this.popW, this.popH, 6.0F, 0xF5111823);
			float ry = this.popY + 3;
			for (Object[] r : this.popRows) {
				boolean heading = r[1] == null;
				boolean hover = !heading && Widgets.inside(mouseX, mouseY, this.popX + 2, ry, this.popW - 4, 14);
				if (hover) {
					RenderUtil.roundedRect(this.popX + 2, ry, this.popW - 4, 14, 4.0F, Theme.withAlpha(Theme.accent, 0.35F));
					Widgets.handCursor();
				}
				float tx = this.popX + 7;
				if (r[2] != null) {
					Social.drawHead((String) r[2], tx, ry + 3, 8);
					tx += 12;
				}
				f.drawStringWithShadow((String) r[0], tx, ry + 3, heading ? 0xFF94A3B8 : 0xFFFFFFFF);
				ry += 14;
			}
		}
		if (this.tip != null && this.popup == null) {
			Widgets.tooltip(font(), this.tip, mouseX, mouseY, screenW, screenH, false, 1.0F);
		}
	}

	/** A click: true if the bar (or its pop-up) used it. */
	public boolean click(int mouseX, int mouseY) {
		if (this.popup != null) {
			if (Widgets.inside(mouseX, mouseY, this.popX, this.popY, this.popW, this.popH)) {
				float ry = this.popY + 3;
				for (Object[] r : this.popRows) {
					if (r[1] != null && Widgets.inside(mouseX, mouseY, this.popX + 2, ry, this.popW - 4, 14)) {
						this.popup = null;
						Widgets.click(1.0F);
						((Runnable) r[1]).run();
						return true;
					}
					ry += 14;
				}
				return true;
			}
			this.popup = null; // a click anywhere else closes it
			for (Object[] h : this.hits) { // ...and still works on the bar
				if (Widgets.inside(mouseX, mouseY, (Float) h[0], (Float) h[1], (Float) h[2], (Float) h[3])) {
					Widgets.click(1.0F);
					((Runnable) h[4]).run();
					return true;
				}
			}
			return true;
		}
		for (Object[] h : this.hits) {
			if (Widgets.inside(mouseX, mouseY, (Float) h[0], (Float) h[1], (Float) h[2], (Float) h[3])) {
				Widgets.click(1.0F);
				((Runnable) h[4]).run();
				return true;
			}
		}
		return false;
	}
}
