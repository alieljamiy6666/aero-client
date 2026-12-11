package net.aeroclient.module.utility;

import java.util.List;
import java.util.Locale;

import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.server.Servers;
import net.aeroclient.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.text.ITextComponent;

/**
 * When the connection to a server drops (it restarted, timed out, or your
 * internet blinked), Aero Client joins it again after a few seconds. It never
 * reconnects after a kick or a ban, and you can cancel it on the screen.
 */
public class AutoReconnectModule extends Module {

	private static AutoReconnectModule instance;

	/** The button id used on the disconnected screen. */
	public static final int BUTTON_ID = 7310;

	private final NumberSetting delay = add(new NumberSetting("Delay", "Seconds to wait before reconnecting.", 5, 3, 60, 1));
	private final NumberSetting attempts = add(new NumberSetting("Attempts", "How many times to try in a row.", 3, 1, 10, 1));

	private static ServerData target;
	private static long joinedAt;
	private static long reconnectAt;
	private static int tries;
	private static boolean cancelled;
	private static String skipReason;
	private static GuiButton cancelButton;

	public AutoReconnectModule() {
		super("Auto Reconnect", "Joins the server again if the connection drops.", Category.UTILITY, 0);
		instance = this;
		listen(ServerJoinEvent.class, e -> joinedAt = Minecraft.getSystemTime());
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	/** The "disconnected" screen opened (or was resized). */
	public static void init(List<GuiButton> buttons, int width, int buttonY, ITextComponent message, boolean firstTime) {
		if (!on()) {
			return;
		}
		if (firstTime) {
			if (joinedAt != 0L && Minecraft.getSystemTime() - joinedAt > 30000L) {
				tries = 0; // you were on for a while, so this is a new drop, not the same one again
			}
			cancelled = false;
			skipReason = null;
			target = Servers.last();
			String reason = message == null ? "" : message.getUnformattedText().toLowerCase(Locale.ROOT);
			if (target == null) {
				skipReason = "";
			} else if (reason.contains("kick") || reason.contains("ban") || reason.contains("whitelist")) {
				skipReason = "Not reconnecting: you were kicked or banned.";
			} else if (tries >= instance.attempts.getInt()) {
				skipReason = "Not reconnecting: tried " + tries + (tries == 1 ? " time." : " times.");
			} else {
				reconnectAt = Minecraft.getSystemTime() + instance.delay.getInt() * 1000L;
			}
		}
		if (skipReason == null && !cancelled) {
			cancelButton = new GuiButton(BUTTON_ID, width / 2 - 100, buttonY + 24, "Cancel Reconnect");
			buttons.add(cancelButton);
		}
	}

	/** A button on the disconnected screen was clicked. Returns true if it was ours. */
	public static boolean action(GuiButton button) {
		if (button.id != BUTTON_ID) {
			return false;
		}
		cancelled = true;
		button.visible = false;
		return true;
	}

	/** Called every tick on the disconnected screen. */
	public static void update(Minecraft mc) {
		if (!on() || cancelled || skipReason != null || target == null) {
			return;
		}
		if (Minecraft.getSystemTime() >= reconnectAt) {
			tries++;
			ServerData t = target;
			target = null;
			Servers.connect(mc, t);
		}
	}

	/** Draws the countdown (or why it won't reconnect) under the message. */
	public static void draw(FontRenderer font, int width, int y) {
		if (!on()) {
			return;
		}
		String text;
		int color = Theme.textFaded;
		if (skipReason != null) {
			text = skipReason;
		} else if (cancelled) {
			text = "Auto Reconnect cancelled.";
		} else {
			long left = Math.max(0L, reconnectAt - Minecraft.getSystemTime() + 999L) / 1000L;
			text = "Reconnecting in " + left + (left == 1 ? " second" : " seconds") + "... (try " + (tries + 1) + " of "
					+ instance.attempts.getInt() + ")";
			color = Theme.accentLight;
		}
		if (!text.isEmpty()) {
			font.drawStringWithShadow(text, width / 2.0F - font.getStringWidth(text) / 2.0F, y, color);
		}
	}
}
