package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/** Makes the sun and the moon bigger or smaller. */
public class SunMoonSizeModule extends Module {

	private static SunMoonSizeModule instance;

	private final NumberSetting sun = add(new NumberSetting("Sun Size", "1 is the normal size.", 1.5, 0.25, 3.0, 0.25));
	private final NumberSetting moon = add(new NumberSetting("Moon Size", "1 is the normal size.", 1.5, 0.25, 3.0, 0.25));

	public SunMoonSizeModule() {
		super("Sun & Moon Size", "Makes the sun and moon bigger or smaller.", Category.RENDER, 0);
		instance = this;
	}

	public static float sun() {
		return instance != null && instance.isEnabled() ? instance.sun.getFloat() : 1.0F;
	}

	public static float moon() {
		return instance != null && instance.isEnabled() ? instance.moon.getFloat() : 1.0F;
	}
}
