package net.aeroclient.onboarding;

import net.aeroclient.AeroClient;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.gui.AeroChangelogScreen;
import net.aeroclient.gui.AeroWelcomeScreen;
import net.minecraft.client.gui.GuiScreen;

/**
 * Remembers what a player has already seen: the setup screen and the
 * welcome guide (shown once, the first time Aero Client starts) and the changelog of the last version
 * they played (shown once after each update). Both are saved with the client
 * settings.
 */
public final class Onboarding {

	/** True once the welcome guide was finished or skipped. */
	public static boolean welcomeSeen = false;
	/** True once the setup screen (account, what you play, look) was finished or skipped. */
	public static boolean setupSeen = false;
	/** The Aero Client version whose changelog was last seen ("" = none yet). */
	public static String lastSeenVersion = "";

	private Onboarding() {
	}

	/**
	 * Called when the title screen opens. Returns the welcome guide for a new
	 * player, the changelog after an update, or null if there's nothing new.
	 */
	public static GuiScreen screenToShow(GuiScreen titleScreen) {
		if (!setupSeen) {
			// the account first (unless the Aero Launcher already did it), then Look & Feel, Mods, Motion Blur
			boolean accountDone = net.aeroclient.account.AeroAccount.isLoggedIn() || net.aeroclient.account.AeroAccount.isGuest();
			return accountDone ? new net.aeroclient.gui.setup.AeroConfigureScreen(titleScreen)
					: new net.aeroclient.gui.setup.AeroSetupScreen(titleScreen, false);
		}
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

	/**
	 * The setup screen was finished or skipped. New players skip the old
	 * welcome guide and this version's changelog; players who had Aero Client
	 * before still get "What's new" after it.
	 */
	public static void setupDone() {
		setupSeen = true;
		if (!welcomeSeen) {
			welcomeSeen = true;
			lastSeenVersion = AeroClient.VERSION;
		}
		ConfigManager.markDirty();
	}

	/** The changelog for this version was seen. */
	public static void changelogSeen() {
		lastSeenVersion = AeroClient.VERSION;
		ConfigManager.markDirty();
	}
}
