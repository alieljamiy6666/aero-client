package net.aeroclient.module.cosmetics;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;

/** A hat on your own player: a top hat, crown, party hat, cap or halo. Only you see it. */
public class HatsModule extends Module {

	private static HatsModule instance;

	/** The last four are Seasonal Event rewards: they're worn only once unlocked. */
	public static final String[] HATS = { "Top Hat", "Crown", "Party Hat", "Cap", "Halo", "Santa Hat", "Pumpkin Head",
			"Flower Crown", "Sun Hat" };

	private final ModeSetting hat = add(new ModeSetting("Hat", "Which hat you wear.", "Crown", HATS));

	public HatsModule() {
		super("Hats", "A hat on your player (third person and inventory). Only you see it.", Category.COSMETICS, 0);
		instance = this;
	}

	/** The hat to draw, or null for none. */
	public static String current() {
		if (instance == null || !instance.isEnabled()) {
			return null;
		}
		String h = instance.hat.get();
		return available(h) ? h : null;
	}

	/** False for an event hat that isn't unlocked yet. */
	public static boolean available(String hat) {
		return !net.aeroclient.challenges.SeasonalEvent.isReward(hat) || net.aeroclient.challenges.Challenges.unlocked(hat);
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
