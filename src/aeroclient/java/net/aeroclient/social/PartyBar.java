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
import net.aeroclient.util.TextUtil;
import net.aeroclient.world.HostWorld;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;

/**
 * The Friends Party at the bottom left of the main menu (Step 39), like the
 * OneClient party photo: a "Press P to open Social" box, and under it the
 * party bar: your card (face, name, "You", your microphone), your party's
 * faces (a green ring around whoever is talking), invite and leave. An invite
 * waiting for you shows in the bar with join and no buttons.
 */
public final class PartyBar {

	private static final int H = 22, HEAD = 14, HINT_H = 14, GAP = 3;

	private final Minecraft mc = Minecraft.getMinecraft();
	private final GuiScreen screen;

	private float x, y, w, hintY;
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

	private void small(String s, float sx, float sy, int color) {
		GlStateManager.pushMatrix();
		GlStateManager.translate(sx, sy, 0.0F);
		GlStateManager.scale(0.75F, 0.75F, 1.0F);
		font().drawStringWithShadow(s, 0, 0, color);
		GlStateManager.popMatrix();
	}

	/** A card: a face, a name, a small line under it (and room for one button at its right end). */
	private float cardWidth(String name, String sub, boolean button) {
		FontRenderer f = font();
		return 4 + HEAD + 4 + Math.max(f.getStringWidth(name), f.getStringWidth(sub) * 0.75F) + 5 + (button ? 16 : 0);
	}

	private void card(float cx, String name, String sub, float cw, boolean talking, boolean dim) {
		float cy = this.y + 2;
		RenderUtil.roundedRect(cx, cy, cw, H - 4, 5.0F, 0xFF1A2230);
		if (talking) {
			RenderUtil.roundedRect(cx + 2.5F, cy + 0.5F, HEAD + 3, HEAD + 3, 3.0F, 0xFF22C55E);
		}
		Social.drawHead(name, cx + 4, cy + 2, HEAD);
		if (dim) {
			RenderUtil.rect(cx + 4, cy + 2, cx + 4 + HEAD, cy + 2 + HEAD, 0x99000000);
		}
		font().drawStringWithShadow(name, cx + 4 + HEAD + 4, cy + 1.5F, 0xFFFFFFFF);
		small(sub, cx + 4 + HEAD + 4, cy + 10.5F, 0xFF8B95A5);
	}

	/** A square icon button inside the bar. */
	private void iconButton(float bx, PixelIcons.Icon icon, int bg, int fg, String tooltip, int mouseX, int mouseY, Runnable r) {
		float by = this.y + 3, s = H - 6;
		boolean hover = Widgets.inside(mouseX, mouseY, bx, by, s, s);
		if (bg != 0 || hover) {
			RenderUtil.roundedRect(bx, by, s, s, 4.0F, hover ? Theme.mix(bg == 0 ? 0xFF1A2230 : bg, 0xFFFFFFFF, 0.15F) : bg);
		}
		icon.drawCentered(bx + s / 2.0F, by + s / 2.0F, 1.0F, fg);
		hit(bx, by, s, s, r, tooltip);
	}

	/**
	 * Draws the hint box and the bar with the bar's bottom-left corner at
	 * (left, bottom), at most maxW wide. Pop-ups are drawn by {@link #drawPopup}.
	 */
	public void draw(int left, int bottom, int maxW, int mouseX, int mouseY) {
		this.hits.clear();
		this.tip = null;
		FontRenderer f = font();
		this.x = left;
		this.y = bottom - H;
		String me = AeroAccount.isLoggedIn() ? AeroAccount.getUsername() : net.lax1dude.eaglercraft.profile.EaglerProfile.getName();

		// work out what goes in the bar first, so the hint box can match its width
		List<Runnable> parts = new ArrayList<>();
		float bw;
		boolean worldInvite = AeroServer.isSetUp() && AeroAccount.isLoggedIn() && !HostWorld.invites().isEmpty() && this.popup == null;
		boolean invited = AeroServer.isSetUp() && AeroAccount.isLoggedIn() && (!Party.invites().isEmpty() || worldInvite)
				&& this.popup == null;
		if (!invited && !inCall()) {
			// on the normal main menu the bar only shows while you're in a call (or someone invites you to a party);
			// the "Press P to open Social" box takes its place
			bw = 0;
		} else if (!AeroServer.isSetUp() || !AeroAccount.isLoggedIn()) {
			String sub = AeroServer.isSetUp() ? "Log in for parties" : "Parties work in the browser";
			float cw = cardWidth(me, sub, false);
			bw = 2 + cw + 2;
			parts.add(() -> {
				card(this.x + 2, me, sub, cw, false, false);
				if (AeroServer.isSetUp()) {
					hit(this.x + 2, this.y + 2, cw, H - 4, () -> this.mc.displayGuiScreen(
							new net.aeroclient.gui.setup.AeroAccountScreen(this.screen)), "Your Aero account: friends, parties and chat");
				}
			});
		} else if (worldInvite) {
			// Host World: a friend invited you to their world
			HostWorld.Invite inv = HostWorld.invites().get(0);
			String sub = "invited you to \"" + TextUtil.trim(f, inv.world, 70) + "\"";
			float cw = cardWidth(inv.from, sub, false);
			bw = 2 + cw + 3 + 18 + 2 + 18 + 2;
			parts.add(() -> {
				card(this.x + 2, inv.from, sub, cw, false, false);
				float bx = this.x + 2 + cw + 3;
				iconButton(bx, PixelIcons.PLAY, 0xFF16A34A, 0xFFFFFFFF, "Join " + inv.from + "'s world", mouseX, mouseY,
						() -> HostWorld.join(inv));
				iconButton(bx + 18, PixelIcons.CLOSE, 0xFF2B3646, 0xFFFFFFFF, "Not now", mouseX, mouseY, () -> HostWorld.dismiss(inv));
			});
		} else if (!Party.invites().isEmpty() && this.popup == null) {
			Party.Invite inv = Party.invites().get(0);
			float cw = cardWidth(inv.from, "invited you to their party", false);
			bw = 2 + cw + 3 + 18 + 2 + 18 + 2;
			parts.add(() -> {
				card(this.x + 2, inv.from, "invited you to their party", cw, false, false);
				float bx = this.x + 2 + cw + 3;
				iconButton(bx, PixelIcons.CHECK, 0xFF16A34A, 0xFFFFFFFF, "Join " + inv.from + "'s party", mouseX, mouseY,
						() -> Party.accept(inv, (ok, msg, j) -> {
							if (!ok) {
								Toasts.warning("Couldn't join the party", msg);
							}
						}));
				iconButton(bx + 18, PixelIcons.CLOSE, 0xFF2B3646, 0xFFFFFFFF, "Not now", mouseX, mouseY, () -> Party.decline(inv));
			});
		} else {
			boolean inParty = Party.inParty();
			boolean voiceRoom = inParty && Party.members().size() >= 2;
			String sub = inParty && Party.isLeader() && voiceRoom ? "You \u00b7 leader" : "You";
			float cw = cardWidth(me, sub, true);
			List<Party.Member> others = new ArrayList<>();
			for (Party.Member m : Party.members()) {
				if (!m.name.equalsIgnoreCase(me)) {
					others.add(m);
				}
			}
			int room = (int) Math.max(0, (maxW - (2 + cw + 4 + 18 + 18 + 4)) / (HEAD + 3));
			int shown = Math.min(others.size(), room);
			bw = 2 + cw + 4 + shown * (HEAD + 3) + (others.size() > shown ? 12 : 0) + 18 + (inParty ? 18 : 0) + 2;
			parts.add(() -> {
				Party.Member mine = null;
				for (Party.Member m : Party.members()) {
					if (m.name.equalsIgnoreCase(me)) {
						mine = m;
					}
				}
				card(this.x + 2, me, sub, cw, Party.isTalking(me), false);
				hit(this.x + 2, this.y + 2, cw - 16, H - 4, () -> openMember(me), null);
				// your microphone, in your card (like the photo)
				boolean voice = Party.inVoice();
				int fg = !voiceRoom || !Party.voiceSupported() ? 0xFF64748B : !voice ? 0xFF94A3B8 : Party.muted() ? 0xFFEF4444
						: 0xFF4ADE80;
				String t = !inParty ? "Voice chat starts when a friend joins your party"
						: !voiceRoom ? "Voice chat starts when someone joins"
								: !Party.voiceSupported() ? "Voice chat works in the browser"
										: !voice ? "Join the voice chat" : Party.noMic() ? "No microphone: you can listen" : Party.muted() ? "Unmute" : "Mute";
				iconButton(this.x + 2 + cw - 17, voice && Party.muted() ? PixelIcons.SPEAKER_OFF : PixelIcons.SPEAKER, 0, fg, t, mouseX,
						mouseY, () -> {
							if (!voiceRoom || !Party.voiceSupported()) {
								return;
							}
							if (!Party.inVoice()) {
								Party.toggleVoice();
							} else {
								Party.setMuted(!Party.muted());
							}
						});
				float hx = this.x + 2 + cw + 4;
				for (int i = 0; i < shown; i++) {
					Party.Member m = others.get(i);
					float hy = this.y + (H - HEAD) / 2.0F;
					if (Party.isTalking(m.name)) {
						RenderUtil.roundedRect(hx - 1.5F, hy - 1.5F, HEAD + 3, HEAD + 3, 3.0F, 0xFF22C55E);
					}
					Social.drawHead(m.name, hx, hy, HEAD);
					if (!m.online) {
						RenderUtil.rect(hx, hy, hx + HEAD, hy + HEAD, 0x99000000);
					}
					if (m.name.equalsIgnoreCase(Party.leader())) {
						RenderUtil.rect(hx + 3, hy - 2.5F, hx + HEAD - 3, hy - 1, 0xFFFACC15); // the leader's line
					}
					if (m.voice && m.muted) {
						RenderUtil.circle(hx + HEAD - 1, hy + HEAD - 1, 2.5F, 0xFFEF4444);
					}
					final String who = m.name;
					hit(hx, hy, HEAD, HEAD, () -> openMember(who), m.name + (m.name.equalsIgnoreCase(Party.leader()) ? " (leader)" : "")
							+ (!m.online ? " - offline" : m.voice ? (m.muted ? " - muted" : " - in voice") : ""));
					hx += HEAD + 3;
				}
				if (others.size() > shown) {
					f.drawStringWithShadow("+" + (others.size() - shown), hx, this.y + 7, 0xFF94A3B8);
					hx += 12;
				}
				iconButton(hx, PixelIcons.USER_PLUS, 0, 0xFFD6DCE4, inParty ? "Invite friends" : "Start a party: invite friends", mouseX,
						mouseY, this::openInvite);
				hx += 18;
				if (inParty) {
					iconButton(hx, PixelIcons.EXIT, 0, 0xFFD6DCE4, "Leave the party", mouseX, mouseY, () -> Party.leave(null));
				}
			});
		}

		// the "Press P to open Social" box, like the photo
		String hint = net.aeroclient.input.TouchInput.touchMode() ? "Tap here to open Social" // (phones have no keys)
				: "Press " + SocialModule.keyName() + " to open Social";
		this.w = Math.min(maxW, Math.max(bw, f.getStringWidth(hint) + 24));
		this.hintY = parts.isEmpty() ? bottom - HINT_H : this.y - GAP - HINT_H;
		boolean hoverHint = Widgets.inside(mouseX, mouseY, this.x, this.hintY, this.w, HINT_H);
		RenderUtil.roundedRect(this.x, this.hintY, this.w, HINT_H, 5.0F, hoverHint ? 0xE0222B38 : 0xCC111823);
		PixelIcons.CHAT.draw(this.x + 6, this.hintY + 3, 1.0F, 0xFFB8C0CC);
		f.drawStringWithShadow(TextUtil.trim(f, hint, (int) this.w - 22), this.x + 18, this.hintY + 3, 0xFFD6DCE4);
		hit(this.x, this.hintY, this.w, HINT_H, () -> this.mc.displayGuiScreen(new AeroSocialScreen(this.screen)), null);

		// the bar
		if (!parts.isEmpty()) {
			RenderUtil.roundedRect(this.x, this.y, Math.max(this.w, bw), H, 6.0F, 0xCC111823);
		}
		for (Runnable r : parts) {
			r.run();
		}
		for (Object[] h : this.hits) {
			if (Widgets.inside(mouseX, mouseY, (Float) h[0], (Float) h[1], (Float) h[2], (Float) h[3])) {
				this.tip = (String) h[5];
				Widgets.handCursor();
			}
		}
	}

	/** In a call: a voice call with a friend, or the party's voice chat. */
	private static boolean inCall() {
		return Calls.state() != Calls.State.IDLE || Party.inVoice();
	}

	// ---------------- the lobby's bar (the party lobby main menu) ----------------

	/**
	 * The party bar of the lobby main menu, like the photo: your party's faces,
	 * the microphone ("Join voice"), invite and a ... menu in one pill, then a
	 * second pill with Cosmetics, Screenshots and Sound. Bottom-left corner at
	 * (left, bottom).
	 */
	public void drawLobby(int left, int bottom, int mouseX, int mouseY) {
		this.hits.clear();
		this.tip = null;
		FontRenderer f = font();
		this.x = left;
		this.y = bottom - H;
		this.hintY = this.y; // pop-ups open just above the bar
		String me = AeroAccount.isLoggedIn() ? AeroAccount.getUsername() : net.lax1dude.eaglercraft.profile.EaglerProfile.getName();
		List<String> faces = new ArrayList<>();
		if (Party.inParty()) {
			for (Party.Member m : Party.members()) {
				faces.add(m.name);
			}
		} else {
			faces.add(me);
		}
		int shown = Math.min(faces.size(), 5);
		boolean loggedIn = AeroServer.isSetUp() && AeroAccount.isLoggedIn();
		float w1 = 4 + shown * (HEAD + 2) + (faces.size() > shown ? 12 : 0) + 4 + 3 * 18 + 2;
		RenderUtil.roundedRect(this.x, this.y, w1, H, 7.0F, 0xD9111823);
		float hx = this.x + 4;
		for (int i = 0; i < shown; i++) {
			String name = faces.get(i);
			Party.Member m = null;
			for (Party.Member mm : Party.members()) {
				if (mm.name.equalsIgnoreCase(name)) {
					m = mm;
				}
			}
			float hy = this.y + (H - HEAD) / 2.0F;
			if (Party.isTalking(name)) {
				RenderUtil.roundedRect(hx - 1.5F, hy - 1.5F, HEAD + 3, HEAD + 3, 3.0F, 0xFF22C55E);
			}
			Social.drawHead(name, hx, hy, HEAD);
			if (m != null && !m.online) {
				RenderUtil.rect(hx, hy, hx + HEAD, hy + HEAD, 0x99000000);
			}
			if (Party.inParty() && name.equalsIgnoreCase(Party.leader())) {
				RenderUtil.rect(hx + 3, hy - 2.5F, hx + HEAD - 3, hy - 1, 0xFFFACC15);
			}
			final String who = name;
			hit(hx, hy, HEAD, HEAD, () -> openMember(who), name + (name.equalsIgnoreCase(me) ? " (you)" : "")
					+ (Party.inParty() && name.equalsIgnoreCase(Party.leader()) ? " - leader" : ""));
			hx += HEAD + 2;
		}
		if (faces.size() > shown) {
			f.drawStringWithShadow("+" + (faces.size() - shown), hx, this.y + 7, 0xFF94A3B8);
			hx += 12;
		}
		hx += 2;
		boolean voiceRoom = Party.inParty() && Party.members().size() >= 2;
		boolean voice = Party.inVoice();
		int micColor = !voiceRoom || !Party.voiceSupported() ? 0xFF64748B : !voice ? 0xFFD6DCE4 : Party.muted() ? 0xFFEF4444
				: 0xFF4ADE80;
		String micTip = !loggedIn ? "Log in to talk with friends" : !voiceRoom ? "Join voice (when a friend is in your party)"
				: !Party.voiceSupported() ? "Voice chat works in the browser" : !voice ? "Join voice" : Party.muted() ? "Unmute" : "Mute";
		iconButton(hx, PixelIcons.MIC, voice ? 0xFF1A2230 : 0, micColor, micTip, mouseX, mouseY, () -> {
			if (!voiceRoom || !Party.voiceSupported()) {
				return;
			}
			if (!Party.inVoice()) {
				Party.toggleVoice();
			} else {
				Party.setMuted(!Party.muted());
			}
		});
		hx += 18;
		iconButton(hx, PixelIcons.USER_PLUS, 0, 0xFFD6DCE4, loggedIn ? "Invite friends" : "Log in to invite friends", mouseX, mouseY,
				() -> {
					if (loggedIn) {
						openInvite();
					} else {
						this.mc.displayGuiScreen(new net.aeroclient.gui.setup.AeroAccountScreen(this.screen));
					}
				});
		hx += 18;
		iconButton(hx, PixelIcons.DOTS, 0, 0xFFD6DCE4, "More", mouseX, mouseY, this::openMore);

		// the second pill: Cosmetics, Screenshots, Sound
		float x2 = this.x + w1 + 4, w2 = 3 * 18 + 6;
		RenderUtil.roundedRect(x2, this.y, w2, H, 7.0F, 0xD9111823);
		iconButton(x2 + 3, PixelIcons.STAR, 0, 0xFFD6DCE4, "Cosmetics", mouseX, mouseY,
				() -> this.mc.displayGuiScreen(new net.aeroclient.gui.AeroWardrobeScreen(this.screen)));
		iconButton(x2 + 21, PixelIcons.PICTURE, 0, 0xFFD6DCE4, "Screenshots", mouseX, mouseY,
				() -> this.mc.displayGuiScreen(new net.aeroclient.gui.AeroScreenshotsScreen(this.screen)));
		iconButton(x2 + 39, PixelIcons.SPEAKER, 0, 0xFFD6DCE4, "Music & Sounds", mouseX, mouseY,
				() -> this.mc.displayGuiScreen(new net.minecraft.client.gui.GuiScreenOptionsSounds(this.screen, this.mc.gameSettings)));
		this.w = w1 + 4 + w2;
		for (Object[] h : this.hits) {
			if (Widgets.inside(mouseX, mouseY, (Float) h[0], (Float) h[1], (Float) h[2], (Float) h[3])) {
				this.tip = (String) h[5];
				Widgets.handCursor();
			}
		}
	}

	/** The bar's "..." menu. */
	private void openMore() {
		this.anchorX = -1;
		if ("more".equals(this.popup)) {
			this.popup = null;
			return;
		}
		this.popup = "more";
		this.popRows.clear();
		this.popRows.add(new Object[] { Party.inParty() ? "Party of " + Party.members().size() : "Party", null, null });
		this.popRows.add(new Object[] { "Open Social (" + SocialModule.keyName() + ")",
				(Runnable) () -> this.mc.displayGuiScreen(new AeroSocialScreen(this.screen)), null });
		if (Party.inParty()) {
			this.popRows.add(new Object[] { "Mini-games...", (Runnable) () -> this.mc.displayGuiScreen(new AeroMiniGameScreen(this.screen)),
					null });
			if (Party.inVoice()) {
				this.popRows.add(new Object[] { "Leave voice", (Runnable) Party::toggleVoice, null });
			}
			this.popRows.add(new Object[] { "Leave the party", (Runnable) () -> Party.leave(null), null });
		}
	}

	// ---------------- pop-ups ----------------

	/** Where a pop-up opened from the lobby goes (above this point), or -1 for above the bar. */
	private float anchorX = -1, anchorY = -1;

	/** Opens the invite list above a spot on the screen (an empty "+ Invite" spot in the lobby). */
	public void openInviteAt(float ax, float ay) {
		this.popup = null;
		openInvite();
		this.anchorX = ax;
		this.anchorY = ay;
	}

	/** Opens what you can do with someone, above their name tag in the lobby. */
	public void openMemberAt(String name, float ax, float ay) {
		this.popup = null;
		openMember(name);
		this.anchorX = ax;
		this.anchorY = ay;
	}

	private void openInvite() {
		this.anchorX = -1;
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
		this.anchorX = -1;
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
		if (Party.inParty()) { // mini-games while you wait
			this.popRows.add(new Object[] { "Play Tic-Tac-Toe", (Runnable) () -> MiniGames.challenge(name, MiniGames.TTT), null });
			this.popRows.add(new Object[] { "Play Connect Four", (Runnable) () -> MiniGames.challenge(name, MiniGames.C4), null });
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
			if (this.anchorX >= 0) { // opened from a player in the lobby: next to them
				this.popX = Math.max(4, Math.min(screenW - this.popW - 4, this.anchorX - this.popW / 2.0F));
				this.popY = Math.max(26, this.anchorY - this.popH - 4);
			} else {
				this.popX = this.x;
				this.popY = this.hintY - 3 - this.popH;
			}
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
