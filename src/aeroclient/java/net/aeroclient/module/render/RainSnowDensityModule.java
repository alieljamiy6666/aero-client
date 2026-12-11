package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Lighter rain and snow: fewer falling streaks and fewer splashes on the
 * ground. Easier to see through in a storm, and faster on slow computers. The
 * weather itself doesn't change.
 */
public class RainSnowDensityModule extends Module {

	private static RainSnowDensityModule instance;

	private final NumberSetting amount = add(new NumberSetting("Amount", "How much rain and snow is drawn (%).", 50, 0, 100, 5));
	private final NumberSetting splashes = add(new NumberSetting("Splashes", "How many splashes on the ground (%).", 50, 0, 100, 5));

	public RainSnowDensityModule() {
		super("Rain & Snow Density", "Lighter rain and snow that's easier to see through.", Category.RENDER, 0);
		instance = this;
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	/**
	 * True if the rain column at this block shouldn't be drawn. The same columns
	 * are skipped every frame, so the rain doesn't flicker.
	 */
	public static boolean skipColumn(int x, int z) {
		if (!on()) {
			return false;
		}
		int keep = instance.amount.getInt();
		if (keep >= 100) {
			return false;
		}
		int h = x * 0x2F0B3A49 ^ z * 0x6A5D39E9;
		h ^= h >>> 15;
		h *= 0x2C1B3C6D;
		h ^= h >>> 12;
		return (h & 0x7FFFFFFF) % 100 >= keep;
	}

	/** The number of splash particles to spawn this tick. */
	public static int splashes(int vanilla) {
		return on() ? vanilla * instance.splashes.getInt() / 100 : vanilla;
	}
}
