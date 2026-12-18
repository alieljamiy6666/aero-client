package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Small changes to things drawn over the game: the dark edges of the screen
 * (the vignette), the wavy picture while underwater, and the item name that
 * pops up when you switch items.
 */
public class OverlayTweaksModule extends Module {

	private static OverlayTweaksModule instance;

	private final BooleanSetting vignette = add(new BooleanSetting("Hide Vignette",
			"No dark edges around the screen (also a little faster).", true));
	private final NumberSetting water = add(new NumberSetting("Underwater Overlay",
			"How strong the wavy picture is while underwater, in percent of normal.", 40, 0, 100, 5));
	private final BooleanSetting itemName = add(new BooleanSetting("Item Name Popup",
			"Show the item's name above the hotbar when you switch to it.", true));

	public OverlayTweaksModule() {
		super("Overlay Tweaks", "Hide the vignette, soften the underwater overlay and more.", Category.RENDER, 0);
		instance = this;
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	/** True to draw the vignette. */
	public static boolean vignette() {
		return !on() || !instance.vignette.isOn();
	}

	/** The underwater overlay's see-through amount (vanilla: 0.5). */
	public static float waterAlpha(float normal) {
		return on() ? normal * instance.water.get().floatValue() / 100.0F : normal;
	}

	/** True to show the item name when switching items. */
	public static boolean itemName() {
		return !on() || instance.itemName.isOn();
	}
}
