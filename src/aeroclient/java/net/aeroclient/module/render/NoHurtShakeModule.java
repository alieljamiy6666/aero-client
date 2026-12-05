package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Stops (or softens) the camera shake when you get hurt, so you can keep
 * aiming and building steadily. You still see the red flash and hear the hit.
 */
public class NoHurtShakeModule extends Module {

	private static NoHurtShakeModule instance;

	private final NumberSetting amount = add(new NumberSetting("Shake Amount",
			"How much the camera still shakes, in percent (0 = not at all).", 0, 0, 100, 5));

	public NoHurtShakeModule() {
		super("No Hurt Shake", "Stops the camera shaking when you get hurt.", Category.RENDER, 0);
		instance = this;
	}

	/** The share of the normal hurt shake to use: 1 when off. */
	public static float shakeScale() {
		return instance == null || !instance.isEnabled() ? 1.0F : instance.amount.get().floatValue() / 100.0F;
	}
}
