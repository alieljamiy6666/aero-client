package net.aeroclient.social;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.Render2DEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiChat;

/**
 * Aero Social: friends, chats, group chats, voice calls and screen sharing
 * with your Aero account, in menus and while you play. Press P to open it.
 *
 * This module holds its settings (the key, which pop-ups to show, the Friends
 * Party) and draws the small call bar at the top of the screen while you're in
 * a call, and who's talking in your party's voice chat.
 */
public class SocialModule extends Module {

	private static SocialModule instance;

	private final KeybindSetting openKey = add(new KeybindSetting("Open Key", "Opens Aero Social.", 25)); // P
	private final BooleanSetting messagePopups = add(new BooleanSetting("Message Pop-ups",
			"Show new messages in a pop-up while you play.", true));
	private final BooleanSetting onlinePopups = add(new BooleanSetting("Online Pop-ups",
			"Show a pop-up when a friend comes online.", false));
	private final BooleanSetting requestPopups = add(new BooleanSetting("Friend Request Pop-ups",
			"Show a pop-up when someone sends you a friend request.", true));
	private final BooleanSetting callBar = add(new BooleanSetting("Call Bar",
			"Show who you're in a call with at the top of the screen.", true));
	private final BooleanSetting calls = add(new BooleanSetting("Voice Calls",
			"Let friends call you, and call them. Off: your mic and screen are never used for calls.", true));
	private final BooleanSetting partyVoice = add(new BooleanSetting("Party Voice Chat",
			"Use the voice chat in your Friends Party (it asks before your mic turns on).", true));
	private final BooleanSetting partyMuted = add(new BooleanSetting("Start Muted",
			"Your microphone starts muted in the party's voice chat.", false));
	private final BooleanSetting proximity = add(new BooleanSetting("Proximity Voice",
			"In the same world, party friends sound quieter the farther away they are, and from their side.", true));
	private final net.aeroclient.module.setting.NumberSetting hearing = add(new net.aeroclient.module.setting.NumberSetting(
			"Hearing Distance", "How far away (in blocks) you can still hear party friends.", 32, 8, 96, 4));
	private final BooleanSetting elsewhere = add(new BooleanSetting("Hear Friends Elsewhere",
			"Hear party friends who aren't in your world (in a menu, or another server) at normal volume.", true));
	private final BooleanSetting stereo = add(new BooleanSetting("Left and Right Sound",
			"Hear which side party friends are on (best with headphones).", true));
	private final BooleanSetting followParty = add(new BooleanSetting("Follow The Party",
			"When the party leader picks a server from the menu, go there too.", true));
	private final BooleanSetting partyPopups = add(new BooleanSetting("Party Invite Pop-ups",
			"Show a pop-up when a friend invites you to their party.", true));
	private final BooleanSetting talkingList = add(new BooleanSetting("Who's Talking",
			"While you play, show who's talking in the party's voice chat.", true));

	/** Where the party leader went, waiting to follow (from the menus). */
	private static String followAddress = null, followName = null;
	private static long followAt = 0L;

	public SocialModule() {
		super("Aero Social", "Friends, chats, voice calls and screen sharing. Press P to open.", Category.CHAT, 0);
		instance = this;
		enabledByDefault();
		this.hearing.visibleWhen(this.proximity::isOn);
		this.elsewhere.visibleWhen(this.proximity::isOn);
		this.stereo.visibleWhen(this.proximity::isOn);
		listen(KeyEvent.class, this::onKey);
		listen(Render2DEvent.class, e -> {
			drawCallBar(e.getWidth());
			drawTalking(e.getHeight());
		});
		listen(TickEvent.class, e -> tickFollow());
	}

	private void onKey(KeyEvent e) {
		if (e.isPressed() && !e.isRepeat() && e.getKey() == this.openKey.get() && this.mc.currentScreen == null) {
			this.mc.displayGuiScreen(new AeroSocialScreen(null));
		}
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	public static int openKeyCode() {
		return instance == null ? 25 : instance.openKey.get();
	}

	/** The key that opens the Social screen (for hints like "press O"). */
	public static String keyName() {
		return instance == null ? "P" : instance.openKey.getKeyName();
	}

	// ---------------- pop-ups ----------------

	static void notifyMessage(String group, String from, String text) {
		if (on() && instance.messagePopups.isOn() && !(instance.mc.currentScreen instanceof AeroSocialScreen)) {
			Toasts.show(Toasts.Kind.INFO, "msg:" + (group != null ? group : from),
					group != null ? from + " in " + group : from, TextUtil.trim(instance.mc.fontRendererObj, text, 180),
					4000L);
		}
	}

	static void notifyRequest(String from) {
		if (on() && instance.requestPopups.isOn()) {
			Toasts.info("Friend request", from + " wants to be friends. Press " + keyName() + " to answer.");
		}
	}

	static void notifyAccepted(String name) {
		if (on()) {
			Toasts.success("New friend", name + " accepted your friend request.");
		}
	}

	static void notifyOnline(String name) {
		if (on() && instance.onlinePopups.isOn()) {
			Toasts.show(Toasts.Kind.INFO, "online:" + name, name + " is online", "", 2500L);
		}
	}

	static void notifyCall(String from, String kind) {
		Toasts.show(Toasts.Kind.INFO, "call", from + " is calling",
				("screen".equals(kind) ? "They want to share their screen. " : "") + "Press " + keyName() + " to answer.",
				8000L);
	}

	static void notifyMissed(String from) {
		Toasts.warning("Missed call", "You missed a call from " + from + ".");
	}

	static void notifyError(String message) {
		Toasts.error("Aero Social", message);
	}

	// ---------------- the Friends Party ----------------

	/** False when the player turned calls off: no calling, and calls to them aren't answered. */
	static boolean callsOn() {
		return instance == null || instance.calls.isOn();
	}

	static boolean proximityOn() {
		return instance == null || instance.proximity.isOn();
	}

	static float hearingDistance() {
		return instance == null ? 32.0F : instance.hearing.getFloat();
	}

	static boolean hearElsewhere() {
		return instance == null || instance.elsewhere.isOn();
	}

	static boolean stereoVoice() {
		return instance == null || instance.stereo.isOn();
	}

	static boolean partyVoiceOn() {
		return instance == null || instance.partyVoice.isOn();
	}

	static boolean partyStartMuted() {
		return instance != null && instance.partyMuted.isOn();
	}

	static void notifyPartyInvite(String from) {
		if (on() && instance.partyPopups.isOn()) {
			Toasts.show(Toasts.Kind.INFO, "partyinvite", from + " invited you to their party",
					"Join from the main menu, or press " + keyName() + ".", 8000L);
		}
	}

	/** A party chat line: a pop-up while you play (the main menu shows the chat itself). */
	static void notifyPartyChat(String from, String text) {
		if (on() && instance.messagePopups.isOn() && instance.mc.currentScreen == null) {
			Toasts.show(Toasts.Kind.INFO, "partychat", "Party: " + from, text, 4000L);
		}
	}

	/** The party leader pressed Play on a server. */
	static void followParty(String by, String address, String name) {
		if (instance == null || address.isEmpty()) {
			return;
		}
		boolean inWorld = instance.mc.world != null;
		if (!instance.followParty.isOn() || inWorld) {
			net.aeroclient.gui.PlayPanel.pick(name, address); // Play on the main menu takes you there
			Toasts.info(by + " is playing " + name, "Your party went there. Press Play on the main menu to follow them.");
			return;
		}
		followAddress = address;
		followName = name;
		followAt = System.currentTimeMillis() + 1500L; // a moment to see where you're going
		Toasts.show(Toasts.Kind.INFO, "partyplay", "Joining " + name + " with the party", by + " picked it.", 3000L);
	}

	private void tickFollow() {
		if (followAddress == null || System.currentTimeMillis() < followAt) {
			return;
		}
		String address = followAddress, name = followName;
		followAddress = null;
		if (this.mc.world != null || this.mc.currentScreen instanceof net.minecraft.client.multiplayer.GuiConnecting) {
			return; // already somewhere
		}
		if (net.aeroclient.server.YouthCenter.isAddress(address)) {
			net.aeroclient.server.YouthCenter.join(this.mc, this.mc.currentScreen);
		} else {
			net.aeroclient.server.Servers.connect(this.mc, new net.minecraft.client.multiplayer.ServerData(name, address, false));
		}
	}

	/** While playing: who's talking in the party's voice chat (left side, like a voice app's overlay). */
	private void drawTalking(int screenH) {
		if (!this.talkingList.isOn() || !Party.inVoice() || this.mc.gameSettings.hideGUI
				|| this.mc.currentScreen instanceof AeroSocialScreen) {
			return;
		}
		java.util.List<String> who = Party.talkingNow();
		if (who.isEmpty()) {
			return;
		}
		FontRenderer font = this.mc.fontRendererObj;
		float y = screenH / 2.0F - who.size() * 7;
		for (String name : who) {
			boolean far = !name.equalsIgnoreCase(Party.me()) && ProximityVoice.volumeOf(name) < 0.03F; // (too far away to hear)
			String label = far ? name + "  (far)" : name;
			float w = font.getStringWidth(label) + 22;
			RenderUtil.roundedRect(2, y, w, 13, 6.5F, 0xB00E1218);
			RenderUtil.roundedRect(3.5F, y + 1.5F, 10, 10, 2.5F, far ? 0xFF4B5563 : 0xFF22C55E);
			Social.drawHead(name, 4.5F, y + 2.5F, 8);
			font.drawString(label, 17, y + 3, far ? 0xFF8B949E : 0xFFE5E7EB, false);
			y += 15;
		}
	}

	// ---------------- the call bar ----------------

	private void drawCallBar(int screenW) {
		Calls.State s = Calls.state();
		if (s == Calls.State.IDLE || !this.callBar.isOn() || this.mc.currentScreen instanceof AeroSocialScreen
				|| this.mc.gameSettings.hideGUI) {
			return;
		}
		FontRenderer font = this.mc.fontRendererObj;
		String text;
		int dot;
		switch (s) {
		case RINGING_IN:
			text = Calls.peer() + " is calling - press " + keyName();
			dot = Theme.accent;
			break;
		case RINGING_OUT:
			text = "Calling " + Calls.peer() + "...";
			dot = Theme.accent;
			break;
		case CONNECTING:
			text = "Connecting to " + Calls.peer() + "...";
			dot = 0xFFFACC15;
			break;
		default:
			long t = Calls.seconds();
			text = Calls.peer() + "  " + (t / 60) + ":" + (t % 60 < 10 ? "0" : "") + (t % 60)
					+ (Calls.muted() ? "  (muted)" : "") + (Calls.sharing() ? "  - sharing your screen" : "");
			dot = Theme.success;
			break;
		}
		boolean chat = this.mc.currentScreen instanceof GuiChat;
		float w = font.getStringWidth(text) + 26, x = (screenW - w) / 2.0F, y = chat ? 4 : 2;
		RenderUtil.roundedRect(x, y, w, 14, 7.0F, 0xCC0E1218);
		float pulse = s == Calls.State.IN_CALL ? 1.0F
				: 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 180.0D);
		RenderUtil.circle(x + 8, y + 7, 3.0F, Widgets.fade(dot, 0.4F + 0.6F * pulse));
		PixelIcons.Icon icon = Calls.muted() ? PixelIcons.CLOSE : PixelIcons.PLAY;
		if (s == Calls.State.IN_CALL && Calls.muted()) {
			icon.drawCentered(x + w - 8, y + 7, 1.0F, 0xFFF87171);
		}
		font.drawString(text, x + 15, y + 3, 0xFFE5E7EB, false);
	}
}
