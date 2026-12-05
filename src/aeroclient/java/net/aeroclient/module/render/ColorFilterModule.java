package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Changes the colors of the world (not the HUD or menus): more vivid, warm,
 * cool, black and white or old-photo sepia, or your own saturation,
 * brightness and contrast. It's one quick pass over the picture, so it costs
 * very little.
 */
public class ColorFilterModule extends Module {

	private static ColorFilterModule instance;

	private final ModeSetting filter = add(new ModeSetting("Filter", "The look.", "Vivid", "Vivid", "Warm", "Cool",
			"Black & White", "Sepia", "Custom"));
	private final NumberSetting saturation = add(new NumberSetting("Saturation", "How colorful, in percent.", 130, 0, 200, 5));
	private final NumberSetting brightness = add(new NumberSetting("Brightness", "How bright, in percent.", 100, 50, 150, 5));
	private final NumberSetting contrast = add(new NumberSetting("Contrast", "How strong the difference between dark and light is, in percent.", 105, 50, 150, 5));

	private final float[] matrix = new float[9];
	private float offR, offG, offB;

	public ColorFilterModule() {
		super("Color Filter", "Make the world more vivid, warm, cool, black and white or sepia.", Category.RENDER, 0);
		instance = this;
		this.saturation.visibleWhen(() -> this.filter.is("Custom"));
		this.brightness.visibleWhen(() -> this.filter.is("Custom"));
		this.contrast.visibleWhen(() -> this.filter.is("Custom"));
	}

	public static boolean isActive() {
		return instance != null && instance.isEnabled();
	}

	/** Works out the color matrix (rows) and offset for the chosen look; read with {@link #matrix()}. */
	static void update() {
		ColorFilterModule m = instance;
		float sat, bright, con, tr = 1.0F, tg = 1.0F, tb = 1.0F;
		if (m.filter.is("Vivid")) {
			sat = 1.35F; bright = 1.0F; con = 1.08F;
		} else if (m.filter.is("Warm")) {
			sat = 1.1F; bright = 1.02F; con = 1.03F; tr = 1.08F; tb = 0.86F;
		} else if (m.filter.is("Cool")) {
			sat = 1.05F; bright = 1.0F; con = 1.03F; tr = 0.9F; tg = 0.98F; tb = 1.12F;
		} else if (m.filter.is("Black & White")) {
			sat = 0.0F; bright = 1.0F; con = 1.1F;
		} else if (m.filter.is("Sepia")) {
			sat = 0.0F; bright = 1.0F; con = 1.0F; tr = 1.12F; tg = 0.98F; tb = 0.74F;
		} else {
			sat = m.saturation.get().floatValue() / 100.0F;
			bright = m.brightness.get().floatValue() / 100.0F;
			con = m.contrast.get().floatValue() / 100.0F;
		}
		// saturation around the brightness of each pixel (Rec. 709 weights)
		float lr = 0.2126F, lg = 0.7152F, lb = 0.0722F;
		float[] t = { tr, tg, tb };
		float k = bright * con;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				float luma = col == 0 ? lr : (col == 1 ? lg : lb);
				float v = (1.0F - sat) * luma + (row == col ? sat : 0.0F);
				m.matrix[row * 3 + col] = v * k * t[row];
			}
		}
		float off = 0.5F * (1.0F - con);
		m.offR = off * tr;
		m.offG = off * tg;
		m.offB = off * tb;
	}

	static float[] matrix() {
		return instance.matrix;
	}

	static float offR() {
		return instance.offR;
	}

	static float offG() {
		return instance.offG;
	}

	static float offB() {
		return instance.offB;
	}
}
