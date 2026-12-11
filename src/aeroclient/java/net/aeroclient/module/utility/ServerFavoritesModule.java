package net.aeroclient.module.utility;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.config.ConfigManager;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Star your favorite servers in the server list. A starred server moves up to
 * the top (under the featured server) and stays with your other favorites.
 */
public class ServerFavoritesModule extends Module {

	private static ServerFavoritesModule instance;

	private static final String[] STAR = { "...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", "##...##" };

	private final Set<String> favorites = new LinkedHashSet<>();

	public ServerFavoritesModule() {
		super("Server Favorites", "Star servers in the server list to keep them at the top.", Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	private static String key(ServerData data) {
		return data == null || data.serverIP == null ? "" : data.serverIP.trim().toLowerCase(Locale.ROOT);
	}

	public static boolean isFavorite(ServerData data) {
		return on() && instance.favorites.contains(key(data));
	}

	/** Stars or un-stars a server. Returns true if it's a favorite now. */
	public static boolean toggle(ServerData data) {
		String k = key(data);
		boolean now = !instance.favorites.remove(k);
		if (now) {
			instance.favorites.add(k);
		}
		ConfigManager.markDirty();
		return now;
	}

	/** Where the star goes (x, relative to the entry), or -1 for no star on this server. */
	public static int starX(ServerData data, int nameWidth, int featuredTagWidth) {
		if (!on() || data.aeroFeatured) {
			return -1;
		}
		return 35 + nameWidth + 5;
	}

	/** Draws the star: gold for favorites, grey on the entry under the mouse. */
	public static void drawStar(ServerData data, int x, int y, boolean hovered, boolean overStar) {
		boolean fav = isFavorite(data);
		if (!fav && !hovered) {
			return;
		}
		int color = fav ? 0xFFFACC15 : overStar ? 0xFFB8C2D0 : 0xFF5B6472;
		for (int r = 0; r < STAR.length; r++) {
			for (int c = 0; c < STAR[r].length(); c++) {
				if (STAR[r].charAt(c) == '#') {
					Gui.drawRect(x + c, y + r, x + c + 1, y + r + 1, color);
				}
			}
		}
	}

	/** True if a click (relative to the entry) is on the star. */
	public static boolean hitsStar(int starX, int relX, int relY) {
		return starX >= 0 && relX >= starX - 2 && relX <= starX + 9 && relY >= -1 && relY <= 9;
	}

	@Override
	public void saveExtra(JSONObject json) {
		super.saveExtra(json);
		json.put("favorites", new JSONArray(this.favorites));
	}

	@Override
	public void loadExtra(JSONObject json) {
		super.loadExtra(json);
		this.favorites.clear();
		JSONArray arr = json.optJSONArray("favorites");
		if (arr != null) {
			for (int i = 0; i < arr.length(); i++) {
				String s = arr.optString(i, "");
				if (!s.isEmpty()) {
					this.favorites.add(s);
				}
			}
		}
	}
}
