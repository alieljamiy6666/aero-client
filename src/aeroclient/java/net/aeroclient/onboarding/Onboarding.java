package net.aeroclient.onboarding;

import net.aeroclient.AeroClient;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.gui.AeroChangelogScreen;
import net.aeroclient.gui.AeroWelcomeScreen;
import net.minecraft.client.gui.GuiScreen;

/**
 * Remembers what a player has already seen: the welcome guide (shown once,
 * the first time Aero Client starts) and the changelog of the last version
 * they played (shown once after each update). Both are saved with the client
 * settings.
 */
public final class Onboarding {

	/** True once the welcome guide was finished or skipped. */
	public static boolean welcomeSeen = false;
	/** The Aero Client version whose changelog was last seen ("" = none yet). */
	public static String lastSeenVersion = "";

	private Onboarding() {
	}

	/**
	 * Called when the title screen opens. Returns the welcome guide for a new
	 * player, the changelog after an update, or null if there's nothing new.
	 */
	public static GuiScreen screenToShow(GuiScreen titleScreen) {
		if (!welcomeSeen) {
			return new AeroWelcomeScreen(titleScreen);
		}
		if (!AeroClient.VERSION.equals(lastSeenVersion)) {
			return new AeroChangelogScreen(titleScreen, true);
		}
		return null;
	}

	/** The welcome guide was finished or skipped. New players don't need the changelog too. */
	public static void welcomeDone() {
		welcomeSeen = true;
		lastSeenVersion = AeroClient.VERSION;
		ConfigManager.markDirty();
	}

	/** The changelog for this version was seen. */
	public static void changelogSeen() {
		lastSeenVersion = AeroClient.VERSION;
		ConfigManager.markDirty();
	}
}
