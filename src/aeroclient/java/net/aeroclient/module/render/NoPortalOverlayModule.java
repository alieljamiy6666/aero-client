package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;

/**
 * Standing in a Nether portal doesn't fill your screen with purple swirls, so
 * you can still see around you. Nausea from potions still wobbles the screen.
 */
public class NoPortalOverlayModule extends Module {

	private static NoPortalOverlayModule instance;

	private final BooleanSetting warp = add(new BooleanSetting("No Screen Warp",
			"Also stop the screen stretching while you stand in a portal.", true));

	public NoPortalOverlayModule() {
		super("No Portal Overlay", "No purple swirls on your screen in a Nether portal.", Category.RENDER, 0);
		instance = this;
	}

	public static boolean hideOverlay() {
		return instance != null && instance.isEnabled();
	}

	/** True if the portal's screen warp should be skipped (never for Nausea). */
	public static boolean hideWarp(boolean nausea) {
		return !nausea && hideOverlay() && instance.warp.isOn();
	}
}
