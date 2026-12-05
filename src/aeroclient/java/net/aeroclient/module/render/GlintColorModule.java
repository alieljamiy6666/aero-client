package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ColorSetting;
import net.minecraft.client.Minecraft;

/**
 * Changes the color of the enchantment shine on items and armor, or makes it
 * cycle through the rainbow. Your own screen only.
 */
public class GlintColorModule extends Module {

	private static GlintColorModule instance;

	private final ColorSetting color = add(new ColorSetting("Glint Color", "The shine's color.", 0xFF4FA8FF, false));
	private final BooleanSetting rainbow = add(new BooleanSetting("Rainbow", "Cycle through every color.", false));

	public GlintColorModule() {
		super("Glint Color", "Change the color of the enchantment shine.", Category.RENDER, 0);
		instance = this;
	}

	private static int current() {
		if (instance.rainbow.isOn()) {
			float hue = (Minecraft.getSystemTime() % 6000L) / 6000.0F;
			return net.aeroclient.theme.Theme.hsv(hue, 0.8F, 1.0F) & 0xFFFFFF;
		}
		return instance.color.getColor() & 0xFFFFFF;
	}

	/** The glint color for items (ARGB), Minecraft's own when off. */
	public static int itemColor(int vanilla) {
		return instance == null || !instance.isEnabled() ? vanilla : 0xFF000000 | current();
	}

	/** True when armor glint should use {@link #armorRed} and so on. */
	public static boolean active() {
		return instance != null && instance.isEnabled();
	}

	// armor glint is drawn darker than items (Minecraft uses about 75% brightness there)
	public static float armorRed() {
		return ((current() >> 16) & 255) / 255.0F * 0.76F;
	}

	public static float armorGreen() {
		return ((current() >> 8) & 255) / 255.0F * 0.76F;
	}

	public static float armorBlue() {
		return (current() & 255) / 255.0F * 0.76F;
	}
}
