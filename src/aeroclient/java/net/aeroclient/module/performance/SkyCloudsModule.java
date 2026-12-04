package net.aeroclient.module.performance;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;

/**
 * Lets you switch off parts of the sky separately: clouds (the most work,
 * especially Fancy clouds), stars, the sun and moon, and the orange glow at
 * sunrise and sunset. Turning the module on starts with just the clouds off.
 */
public class SkyCloudsModule extends Module {

	private static SkyCloudsModule instance;

	private final BooleanSetting clouds = add(new BooleanSetting("Clouds", "Draw clouds.", false));
	private final BooleanSetting stars = add(new BooleanSetting("Stars", "Draw stars at night.", true));
	private final BooleanSetting sunMoon = add(new BooleanSetting("Sun & Moon", "Draw the sun and the moon.", true));
	private final BooleanSetting sunrise = add(new BooleanSetting("Sunrise Colors",
			"The orange glow at sunrise and sunset.", true));

	public SkyCloudsModule() {
		super("Sky & Clouds", "Turn off clouds, stars, the sun and moon or sunset colors.", Category.PERFORMANCE, 0);
		instance = this;
	}

	public static boolean hideClouds() {
		return instance != null && instance.isEnabled() && !instance.clouds.isOn();
	}

	public static boolean hideStars() {
		return instance != null && instance.isEnabled() && !instance.stars.isOn();
	}

	public static boolean hideSunMoon() {
		return instance != null && instance.isEnabled() && !instance.sunMoon.isOn();
	}

	public static boolean hideSunrise() {
		return instance != null && instance.isEnabled() && !instance.sunrise.isOn();
	}
}
