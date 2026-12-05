package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ColorSetting;

/**
 * Paints the sky and the horizon in your own colors. Night, sunsets, rain and
 * lightning still darken and light it up as usual, so it looks natural.
 */
public class CustomSkyModule extends Module {

	private static CustomSkyModule instance;

	private final ColorSetting sky = add(new ColorSetting("Sky Color", "The color of the sky overhead at noon.",
			0xFF3D7BFF, false));
	private final ColorSetting horizon = add(new ColorSetting("Horizon Color",
			"The color near the horizon (and of the fog) at noon.", 0xFFBDE7FF, false));

	public CustomSkyModule() {
		super("Custom Sky", "Pick your own colors for the sky and the horizon.", Category.RENDER, 0);
		instance = this;
	}

	/** The sky color (0xRRGGBB) to use instead of the biome's. */
	public static int skyColor(int biomeColor) {
		return instance == null || !instance.isEnabled() ? biomeColor : instance.sky.getColor() & 0xFFFFFF;
	}

	/** True when the horizon color is replaced; then use {@link #horizonRed} and so on. */
	public static boolean customHorizon() {
		return instance != null && instance.isEnabled();
	}

	public static float horizonRed() {
		return ((instance.horizon.getColor() >> 16) & 255) / 255.0F;
	}

	public static float horizonGreen() {
		return ((instance.horizon.getColor() >> 8) & 255) / 255.0F;
	}

	public static float horizonBlue() {
		return (instance.horizon.getColor() & 255) / 255.0F;
	}
}
