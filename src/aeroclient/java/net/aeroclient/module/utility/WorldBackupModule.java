package net.aeroclient.module.utility;

import net.aeroclient.AeroClient;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Backups of your singleplayer worlds as files in your downloads (browsers can clear their saved data, and the worlds
 * go with it). After you leave a world it reminds you to back it up, or backs it up by itself. A backup can also be
 * made any time with Edit, Download Backup in the world list. See net.aeroclient.world.WorldBackup.
 */
public class WorldBackupModule extends Module {

	private static WorldBackupModule instance;

	private final ModeSetting when = add(new ModeSetting("After Playing", "What happens when you leave a world you played in.",
			"Remind me", "Remind me", "Back up by itself"));
	private final NumberSetting remindDays = add(new NumberSetting("Remind Every",
			"Days between reminders for the same world.", 7, 1, 30, 1));
	private final NumberSetting minMinutes = add(new NumberSetting("Played At Least",
			"Minutes you need to have played before it reminds you (or backs up).", 5, 1, 60, 1));

	public WorldBackupModule() {
		super("World Backup", "Backs up your worlds as files, so cleared browser data can't take them.", Category.UTILITY, 0);
		enabledByDefault();
		instance = this;
	}

	public static WorldBackupModule get() {
		return instance != null ? instance : AeroClient.MODULES.getModule(WorldBackupModule.class);
	}

	public boolean automatic() {
		return this.when.is("Back up by itself");
	}

	public int remindDays() {
		return this.remindDays.getInt();
	}

	public int minMinutes() {
		return this.minMinutes.getInt();
	}
}
