package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Changes the fog at the edge of your render distance: less of it for a
 * clearer view, more of it for a moody look, or a custom start. It only
 * changes how far away the fog starts, not your render distance.
 */
public class CustomFogModule extends Module {

	private static CustomFogModule instance;

	private final ModeSetting mode = add(new ModeSetting("Fog", "How much fog there is.", "Light", "Light",
			"Heavy", "Custom"));
	private final NumberSetting start = add(new NumberSetting("Fog Start",
			"Where the fog starts, as a share of your render distance (Minecraft uses 75%).", 75, 0, 100, 5));

	public CustomFogModule() {
		super("Custom Fog", "Less fog for a clearer view, or more for a moody look.", Category.RENDER, 0);
		instance = this;
		this.start.visibleWhen(() -> this.mode.is("Custom"));
	}

	public static boolean isActive() {
		return instance != null && instance.isEnabled();
	}

	/** Where normal (open air) fog starts, as a share of the far distance. */
	public static float startShare(float normal) {
		if (!isActive()) {
			return normal;
		}
		if (instance.mode.is("Light")) {
			return 0.92F;
		}
		if (instance.mode.is("Heavy")) {
			return 0.3F;
		}
		return instance.start.get().floatValue() / 100.0F;
	}
}
