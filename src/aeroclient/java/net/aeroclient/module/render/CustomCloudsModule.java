package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ColorSetting;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Change how the clouds look: how high they float, how see-through they are,
 * how fast they move and their color. Works with Fast and Fancy clouds.
 */
public class CustomCloudsModule extends Module {

	private static CustomCloudsModule instance;

	private final NumberSetting height = add(new NumberSetting("Height", "Blocks above or below the normal cloud height.",
			0, -64, 128, 1));
	private final NumberSetting opacity = add(new NumberSetting("Opacity", "How solid the clouds look (%).", 80, 10, 100, 5));
	private final NumberSetting speed = add(new NumberSetting("Speed", "How fast the clouds move (1 is normal).", 1.0, 0.0, 5.0, 0.25));
	private final ColorSetting color = add(new ColorSetting("Color", "A tint for the clouds. White keeps them normal.",
			0xFFFFFFFF, false));

	private boolean restart = true;
	private double lastCounter;
	private double counter;

	public CustomCloudsModule() {
		super("Custom Clouds", "Cloud height, see-through amount, speed and color.", Category.RENDER, 0);
		instance = this;
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	@Override
	protected void onEnable() {
		this.restart = true;
	}

	/** Extra blocks of height for the clouds. */
	public static float heightOffset() {
		return on() ? instance.height.getFloat() : 0.0F;
	}

	/** The clouds' see-through amount (vanilla uses 0.8). */
	public static float alpha(float vanilla) {
		return on() ? instance.opacity.getFloat() / 100.0F : vanilla;
	}

	/** Multipliers for the cloud color. */
	public static float red() {
		return on() ? ((instance.color.getColor() >> 16) & 255) / 255.0F : 1.0F;
	}

	public static float green() {
		return on() ? ((instance.color.getColor() >> 8) & 255) / 255.0F : 1.0F;
	}

	public static float blue() {
		return on() ? (instance.color.getColor() & 255) / 255.0F : 1.0F;
	}

	/**
	 * How far the clouds have moved. Speed changes only change how fast they move
	 * from now on, so the clouds don't jump when you drag the slider.
	 */
	public static double counter(double vanilla) {
		if (!on()) {
			return vanilla;
		}
		CustomCloudsModule m = instance;
		if (m.restart) {
			m.restart = false;
			m.counter = vanilla;
		} else {
			double d = vanilla - m.lastCounter;
			if (d > 0.0D && d < 20.0D) {
				m.counter += d * m.speed.get();
			}
		}
		m.lastCounter = vanilla;
		return m.counter;
	}
}
