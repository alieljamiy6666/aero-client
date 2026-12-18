package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Changes how much your view zooms in and out by itself: when you sprint, get
 * Speed or Slowness, fly, or pull a bow. Set a part to 0% to keep the view
 * still (a "static FOV"), or 100% for the normal amount. Your FOV setting
 * itself stays the same.
 */
public class FovChangerModule extends Module {

	private static FovChangerModule instance;

	private final NumberSetting speed = add(new NumberSetting("Sprint & Speed",
			"How much the view widens when you sprint or have Speed (0% = not at all, 100% = normal).", 0, 0, 100, 5));
	private final NumberSetting flying = add(new NumberSetting("Flying",
			"How much the view widens while flying in creative.", 0, 0, 100, 5));
	private final NumberSetting bow = add(new NumberSetting("Bow Zoom",
			"How much the view zooms in while you pull a bow.", 100, 0, 100, 5));

	public FovChangerModule() {
		super("FOV Changer", "Stops (or softens) the view zooming when you sprint, fly or use a bow.", Category.RENDER, 0);
		instance = this;
	}

	private static float share(NumberSetting s) {
		return s.get().floatValue() / 100.0F;
	}

	/** The flying change (vanilla: 1.1). */
	public static float flying(float normal) {
		return instance == null || !instance.isEnabled() ? normal : 1.0F + (normal - 1.0F) * share(instance.flying);
	}

	/** The sprint/Speed change (vanilla: walk speed compared to normal). */
	public static float speed(float normal) {
		return instance == null || !instance.isEnabled() ? normal : 1.0F + (normal - 1.0F) * share(instance.speed);
	}

	/** The bow's zoom (vanilla: 0.15 at full pull). */
	public static float bow(float normal) {
		return instance == null || !instance.isEnabled() ? normal : normal * share(instance.bow);
	}
}
