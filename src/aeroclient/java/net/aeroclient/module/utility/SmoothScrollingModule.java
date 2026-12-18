package net.aeroclient.module.utility;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Makes the game's lists (worlds, servers, resource packs, languages) glide
 * when you scroll with the mouse wheel instead of jumping. Aero's own menus
 * already scroll smoothly.
 */
public class SmoothScrollingModule extends Module {

	private static SmoothScrollingModule instance;

	private final NumberSetting distance = add(new NumberSetting("Scroll Distance",
			"How far one wheel click scrolls, in list rows.", 1.0D, 0.5D, 3.0D, 0.25D));
	private final NumberSetting speed = add(new NumberSetting("Glide Speed",
			"How quickly it glides to where you scrolled.", 5, 1, 10, 1));

	public SmoothScrollingModule() {
		super("Smooth Scrolling", "Lists like worlds and servers glide when you scroll.", Category.UTILITY, 0);
		instance = this;
	}

	public static boolean on() {
		return instance != null && instance.isEnabled();
	}

	/** How many rows one wheel click scrolls. */
	public static float rows() {
		return instance == null ? 0.5F : instance.distance.get().floatValue();
	}

	/** How much of the way to glide this frame, after {@code ms} milliseconds. */
	public static float glide(long ms) {
		float s = 6.0F + 3.0F * (instance == null ? 5 : instance.speed.getInt());
		return 1.0F - (float) Math.exp(-s * Math.min(100L, Math.max(0L, ms)) / 1000.0F);
	}
}
