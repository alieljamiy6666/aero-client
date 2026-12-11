package net.aeroclient.module.cosmetics;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;

/** Flapping wings on your back: angel, dragon or fairy. They flap faster when you fly or jump. Only you see them. */
public class WingsModule extends Module {

	private static WingsModule instance;

	public static final String[] WINGS = { "Angel", "Dragon", "Fairy" };

	private final ModeSetting wings = add(new ModeSetting("Wings", "Which wings you have.", "Angel", WINGS));

	public WingsModule() {
		super("Wings", "Flapping wings on your back. Only you see them.", Category.COSMETICS, 0);
		instance = this;
	}

	public static String current() {
		return instance != null && instance.isEnabled() ? instance.wings.get() : null;
	}

	public static void wear(String name) {
		if (instance == null) {
			return;
		}
		if (name != null) {
			instance.wings.set(name);
		}
		instance.setEnabled(name != null);
	}
}
