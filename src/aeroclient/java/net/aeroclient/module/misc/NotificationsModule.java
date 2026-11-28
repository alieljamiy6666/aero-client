package net.aeroclient.module.misc;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.toast.Toasts;

/**
 * Settings for Aero Client's pop-up notifications (toasts): which corner they
 * slide in from, whether turning a module on or off with its key shows one,
 * and whether they make a sound.
 *
 * Turning this module off hides every toast except errors.
 */
public class NotificationsModule extends Module {

	private static NotificationsModule instance;

	private final ModeSetting position = add(new ModeSetting("Position", "Which corner the pop-ups slide in from.",
			"Top Right", "Top Right", "Top Left", "Bottom Right", "Bottom Left"));
	private final BooleanSetting moduleToggles = add(new BooleanSetting("Module Toggles",
			"Show a pop-up when you turn a module on or off with its key.", true));
	private final BooleanSetting sound = add(
			new BooleanSetting("Sound", "Play a soft sound when a pop-up appears.", false));

	public NotificationsModule() {
		super("Notifications", "Small pop-ups for module keys, saved things and errors.", Category.MISC, 0);
		instance = this;
		enabledByDefault();
		this.position.onChange(v -> { // a sample in the new corner, only when the player changes it in the menu
			if (net.minecraft.client.Minecraft.getMinecraft().currentScreen instanceof net.aeroclient.gui.clickgui.ClickGuiScreen) {
				Toasts.info("Pop-ups moved", "They'll show up here from now on.");
			}
		});
	}

	/** Info, success and warning pop-ups show (errors always do). */
	public static boolean showsGeneral() {
		return instance == null || instance.isEnabled();
	}

	public static boolean showsModuleToggles() {
		return instance != null && instance.isEnabled() && instance.moduleToggles.isOn();
	}

	public static boolean playsSound() {
		return instance != null && instance.isEnabled() && instance.sound.isOn();
	}

	/** "Top Right", "Top Left", "Bottom Right" or "Bottom Left". */
	public static String corner() {
		return instance == null ? "Top Right" : instance.position.get();
	}
}
