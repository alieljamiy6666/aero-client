package net.aeroclient.module.utility;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Lighter screens while playing: less of the dark shade behind your inventory
 * and other menus (so you still see the game), and the inventory stays in the
 * middle instead of moving aside for potion effects.
 */
public class ScreenTweaksModule extends Module {

	private static ScreenTweaksModule instance;

	private final NumberSetting darkness = add(new NumberSetting("Background Darkness",
			"How dark the game gets behind your inventory and menus, in percent of normal.", 40, 0, 100, 5));
	private final BooleanSetting potions = add(new BooleanSetting("Keep Inventory Centered",
			"Don't push the inventory to the side when you have potion effects (they still show on the HUD).",
			true));

	public ScreenTweaksModule() {
		super("Screen Tweaks", "See more of the game behind your inventory and menus.", Category.UTILITY, 0);
		instance = this;
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	/** A shade color with its darkness changed by the setting. */
	public static int shade(int argb) {
		if (!on()) {
			return argb;
		}
		int alpha = (argb >>> 24) * instance.darkness.getInt() / 100;
		return (alpha << 24) | (argb & 0xFFFFFF);
	}

	/** True to keep the inventory centered (no room made for potion effects). */
	public static boolean hidePotions() {
		return on() && instance.potions.isOn();
	}
}
