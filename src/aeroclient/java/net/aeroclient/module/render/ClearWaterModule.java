package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Makes the fog underwater thinner, so you can see further when swimming,
 * like OptiFine's "Clear Water". It changes water only (not lava).
 */
public class ClearWaterModule extends Module {

	private static ClearWaterModule instance;

	private final NumberSetting clearness = add(new NumberSetting("Clearness",
			"How much thinner the underwater fog gets, in percent.", 70, 10, 100, 5));

	public ClearWaterModule() {
		super("Clear Water", "See further underwater: thinner water fog.", Category.RENDER, 0);
		instance = this;
	}

	/** The underwater fog density to use instead of Minecraft's. */
	public static float waterFogDensity(float density) {
		if (instance == null || !instance.isEnabled()) {
			return density;
		}
		// never fully clear: at 100% it's still a light haze so the water reads as water
		return density * Math.max(0.08F, 1.0F - instance.clearness.get().floatValue() / 100.0F);
	}
}
