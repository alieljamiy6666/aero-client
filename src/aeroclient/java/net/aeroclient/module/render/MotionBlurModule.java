package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Blurs the world a little when you move or turn, by mixing each new frame
 * with the ones before it, for a smooth, cinematic feel. The HUD stays sharp.
 * It costs a little FPS (one extra pass over the picture), and the trail is
 * longer when your FPS is low.
 */
public class MotionBlurModule extends Module {

	private static MotionBlurModule instance;

	private final NumberSetting amount = add(new NumberSetting("Amount", "How strong the blur is, in percent.", 40, 10, 90, 5));

	public MotionBlurModule() {
		super("Motion Blur", "A smooth blur when you move or turn the camera.", Category.RENDER, 0);
		instance = this;
	}

	public static boolean isActive() {
		return instance != null && instance.isEnabled();
	}

	/** How much of the previous frames to keep (0 to about 0.85). */
	static float keep() {
		return instance.amount.get().floatValue() / 100.0F * 0.95F;
	}
}
