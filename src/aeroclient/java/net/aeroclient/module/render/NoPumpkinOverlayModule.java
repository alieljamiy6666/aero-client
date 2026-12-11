package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;

/** Wear a carved pumpkin without the pumpkin picture covering your screen. */
public class NoPumpkinOverlayModule extends Module {

	private static NoPumpkinOverlayModule instance;

	public NoPumpkinOverlayModule() {
		super("No Pumpkin Overlay", "Wearing a pumpkin doesn't cover your screen.", Category.RENDER, 0);
		instance = this;
	}

	public static boolean hide() {
		return instance != null && instance.isEnabled();
	}
}
