package net.aeroclient.module;

/**
 * The groups modules are sorted into in the Right Shift menu.
 *
 * {@link #ALL}, {@link #FAVORITES} and {@link #PACKS} aren't real groups:
 * they're views (every module, the starred ones, and the module packs). No
 * module should use them as its own category.
 */
public enum Category {

	ALL("All"),
	FAVORITES("Favorites"),
	PACKS("Packs"),
	RENDER("Render"),
	HUD("HUD"),
	CHAT("Chat"),
	UTILITY("Utility"),
	COSMETICS("Cosmetics"),
	MISC("Misc"),
	PVP("PvP"),
	PERFORMANCE("Performance");

	private final String displayName;

	Category(String displayName) {
		this.displayName = displayName;
	}

	/** The name shown in menus, like "PvP". */
	public String getDisplayName() {
		return displayName;
	}

	/** True for the views (All, Favorites, Packs), which aren't groups themselves. */
	public boolean isView() {
		return this == ALL || this == FAVORITES || this == PACKS;
	}
}
