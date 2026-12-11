package net.aeroclient.module.cosmetics;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;

/** A hat on your own player: a top hat, crown, party hat, cap or halo. Only you see it. */
public class HatsModule extends Module {

	private static HatsModule instance;

	public static final String[] HATS = { "Top Hat", "Crown", "Party Hat", "Cap", "Halo" };

	private final ModeSetting hat = add(new ModeSetting("Hat", "Which hat you wear.", "Crown", HATS));

	public HatsModule() {
		super("Hats", "A hat on your player (third person and inventory). Only you see it.", Category.COSMETICS, 0);
		instance = this;
	}

	/** The hat to draw, or null for none. */
	public static String current() {
		return instance != null && instance.isEnabled() ? instance.hat.get() : null;
	}

	/** Wears a hat (or none, with null) and turns the module on or off to match. */
	public static void wear(String name) {
		if (instance == null) {
			return;
		}
		if (name != null) {
			instance.hat.set(name);
		}
		instance.setEnabled(name != null);
	}
}
