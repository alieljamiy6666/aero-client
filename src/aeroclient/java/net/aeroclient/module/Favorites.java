package net.aeroclient.module;

import java.util.LinkedHashSet;
import java.util.Set;

import net.aeroclient.config.ConfigManager;

/**
 * The modules you starred in the Aero menu. They show up together under
 * "Favorites". Stars are the same in every profile.
 */
public final class Favorites {

	private static final Set<String> names = new LinkedHashSet<>();

	private Favorites() {
	}

	public static boolean has(Module m) {
		return m != null && names.contains(m.getName());
	}

	/** Stars or un-stars a module. Returns true if it's a favorite now. */
	public static boolean toggle(Module m) {
		if (m == null) {
			return false;
		}
		boolean now;
		if (names.remove(m.getName())) {
			now = false;
		} else {
			names.add(m.getName());
			now = true;
		}
		ConfigManager.markDirty();
		return now;
	}

	public static int count() {
		return names.size();
	}

	/** For saving: every starred module's name. */
	public static Set<String> names() {
		return names;
	}

	/** For loading: replaces the stars with these names. */
	public static void load(Iterable<String> saved) {
		names.clear();
		for (String n : saved) {
			if (n != null && !n.isEmpty()) {
				names.add(renamed(n));
			}
		}
	}

	/** A module's name now, for a name saved before the module was renamed. */
	private static String renamed(String saved) {
		for (Module m : net.aeroclient.AeroClient.MODULES.getModules()) {
			for (String old : m.getOldNames()) {
				if (old.equals(saved)) {
					return m.getName();
				}
			}
		}
		return saved;
	}
}
