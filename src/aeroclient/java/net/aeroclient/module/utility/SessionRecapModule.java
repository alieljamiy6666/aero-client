package net.aeroclient.module.utility;

import net.aeroclient.AeroClient;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/**
 * When you leave a world or server, a card with what you did: time played, distance walked, blocks mined and placed,
 * mobs defeated and deaths. See net.aeroclient.stats.SessionRecap.
 */
public class SessionRecapModule extends Module {

	private static SessionRecapModule instance;

	private final NumberSetting minMinutes = add(new NumberSetting("Played At Least",
			"Only show the card after playing this many minutes.", 3, 1, 60, 1));

	public SessionRecapModule() {
		super("Session Recap", "A card with what you did when you leave a world or server.", Category.UTILITY, 0);
		enabledByDefault();
		instance = this;
	}

	public static SessionRecapModule get() {
		return instance != null ? instance : AeroClient.MODULES.getModule(SessionRecapModule.class);
	}

	public int minMinutes() {
		return this.minMinutes.getInt();
	}
}
