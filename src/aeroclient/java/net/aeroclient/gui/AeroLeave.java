package net.aeroclient.gui;

import net.aeroclient.config.ConfigManager;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.internal.EnumPlatformType;
import net.minecraft.client.Minecraft;

/** Leaving the game from the main menu's corner button. */
public final class AeroLeave {

	private AeroLeave() {
	}

	/**
	 * Saves Aero Client's settings and goes back to the Aero Launcher. In the
	 * browser that's the launcher page; on the desktop test build there's no
	 * launcher, so the game just closes.
	 */
	public static void toLauncher(Minecraft mc) {
		try {
			ConfigManager.save();
			mc.gameSettings.saveOptions();
		} catch (Throwable t) {
			// leave anyway
		}
		if (EagRuntime.getPlatformType() == EnumPlatformType.DESKTOP) {
			mc.shutdown();
		} else if (net.aeroclient.vr.VR.appMode()) {
			AeroExtras.vrExit(); // the Quest app has no launcher to go back to: leaving VR closes the app
		} else {
			AeroExtras.backToLauncher();
		}
	}
}
