package net.aeroclient.social;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.Render2DEvent;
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
 * with your Aero account, in menus and while you play. Press O to open it.
 *
 * This module holds its settings (the key, which pop-ups to show) and draws
 * the small call bar at the top of the screen while you're in a call.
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

	public SocialModule() {
		super("Aero Social", "Friends, chats, voice calls and screen sharing. Press P to open.", Category.CHAT, 0);
		instance = this;
		enabledByDefault();
		listen(KeyEvent.class, this::onKey);
		listen(Render2DEvent.class, e -> drawCallBar(e.getWidth()));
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
