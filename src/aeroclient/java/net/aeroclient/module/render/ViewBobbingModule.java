package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Choose how much the screen and your hand bob while you walk. The default
 * keeps the hand bobbing but holds the camera steady, which many players find
 * easier to aim with and less dizzying. When it's on, it replaces the vanilla
 * View Bobbing setting.
 */
public class ViewBobbingModule extends Module {

	private static ViewBobbingModule instance;

	/** Set by the game while it draws your hand. */
	public static boolean handPass;

	private final NumberSetting camera = add(new NumberSetting("Camera", "How much the screen bobs (%).", 0, 0, 100, 5));
	private final NumberSetting hand = add(new NumberSetting("Hand", "How much your hand bobs (%).", 100, 0, 100, 5));

	public ViewBobbingModule() {
		super("View Bobbing", "Separate bobbing amounts for the camera and your hand.", Category.RENDER, 0);
		instance = this;
	}

	public static boolean isActive() {
		return instance != null && instance.isEnabled();
	}

	/** True if bobbing should be set up at all (vanilla setting, or this module). */
	public static boolean bob(boolean vanilla) {
		return isActive() || vanilla;
	}

	/** The bobbing size for what's being drawn now (1 is normal). */
	public static float scale() {
		if (!isActive()) {
			return 1.0F;
		}
		return (handPass ? instance.hand.getFloat() : instance.camera.getFloat()) / 100.0F;
	}
}
