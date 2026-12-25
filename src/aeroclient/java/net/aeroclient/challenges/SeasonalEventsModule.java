package net.aeroclient.challenges;

import net.aeroclient.AeroClient;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;

/** Seasonal Events: the event banner and challenges, and the seasonal look on the main menu. */
public class SeasonalEventsModule extends Module {

	private final BooleanSetting effects = add(new BooleanSetting("Menu Snow and Leaves",
			"Snow, leaves, petals or sunshine on the main menu during an event.", true));

	public SeasonalEventsModule() {
		super("Seasonal Events", "Events with free hats a few weeks each year, and a seasonal main menu.", Category.MISC, 0);
		enabledByDefault();
	}

	static boolean effects() {
		SeasonalEventsModule m = AeroClient.MODULES.getModule(SeasonalEventsModule.class);
		return m != null && m.effects.isOn();
	}
}
