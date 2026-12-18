package net.aeroclient.module.utility;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.StringSetting;
import net.lax1dude.eaglercraft.profile.EaglerProfile;

/**
 * Shows a different name instead of yours, everywhere on your own screen:
 * chat, the player list, the scoreboard and name tags. Handy for videos and
 * streams. Only you see it; everyone else still sees your real name.
 */
public class NickHiderModule extends Module {

	private static NickHiderModule instance;
	private static int suspended = 0;

	private final StringSetting nick = add(new StringSetting("Nickname",
			"The name shown instead of yours (only on your screen).", "You", 16));

	public NickHiderModule() {
		super("Nick Hider", "Show another name instead of yours on your screen, for videos.", Category.MISC, 0);
		instance = this;
	}

	/** Text boxes turn it off while they draw, so what you type shows as typed. */
	public static void suspend(boolean on) {
		suspended = Math.max(0, suspended + (on ? 1 : -1));
	}

	/** The text with your name swapped for the nickname (or unchanged when off). */
	public static String apply(String text) {
		NickHiderModule m = instance;
		if (m == null || suspended > 0 || !m.isEnabled() || text == null) {
			return text;
		}
		String real = EaglerProfile.getName();
		if (real == null || real.length() < 2 || text.indexOf(real) < 0) {
			return text;
		}
		String nick = m.nick.get();
		if (nick == null || nick.isEmpty() || nick.contains(real)) {
			return text;
		}
		return text.replace(real, nick);
	}
}
