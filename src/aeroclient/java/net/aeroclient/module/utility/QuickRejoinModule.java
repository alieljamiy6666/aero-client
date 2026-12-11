package net.aeroclient.module.utility;

import java.util.List;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.server.Servers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;

/**
 * Leave and join the same server again in one click: a Rejoin button next to
 * Disconnect in the pause menu (and a key, if you set one). Handy when a
 * server glitches or you get stuck.
 */
public class QuickRejoinModule extends Module {

	private static QuickRejoinModule instance;

	/** The Rejoin button's id in the pause menu. */
	public static final int BUTTON_ID = 7320;

	private final KeybindSetting key = add(new KeybindSetting("Key", "Rejoin the server with this key.", 0));
	private long lastPress;

	public QuickRejoinModule() {
		super("Quick Rejoin", "A Rejoin button in the pause menu to quickly rejoin a server.", Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
		listen(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.key.getKey()
					&& this.mc.currentScreen == null) {
				long now = Minecraft.getSystemTime();
				if (now - this.lastPress > 3000L) { // not twice by accident
					this.lastPress = now;
					Servers.rejoin(this.mc);
				}
			}
		});
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	/** The pause menu opened: splits Disconnect in two and adds Rejoin, on servers. */
	public static void addButton(Minecraft mc, List<GuiButton> buttons, int width) {
		if (!on() || mc.isIntegratedServerRunning() || Servers.last() == null) {
			return;
		}
		for (GuiButton b : buttons) {
			if (b.id == 1) {
				b.width = 98;
				buttons.add(new GuiButton(BUTTON_ID, width / 2 + 2, b.yPosition, 98, 20, "Rejoin"));
				return;
			}
		}
	}

	/** A pause menu button was clicked. Returns true if it was Rejoin. */
	public static boolean action(Minecraft mc, GuiButton button) {
		if (button.id != BUTTON_ID) {
			return false;
		}
		button.enabled = false;
		Servers.rejoin(mc);
		return true;
	}
}
