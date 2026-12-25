package net.aeroclient.world;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import org.json.JSONObject;

import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.world.storage.WorldSummary;

/**
 * The better world list's choices: favorite worlds (always at the top), folders, how the list is sorted, which folder
 * it shows and the search text. Saved in the browser like the rest of Aero's things.
 */
public final class WorldListPrefs {

	public static final String[] SORTS = { "Recent", "A-Z" };
	/** Folder filter values besides the folder names. */
	public static final String ALL = "", NO_FOLDER = "\u0000none";
	public static final int MAX_FOLDER = 20;

	private static final String STORAGE_KEY = "aeroWorldList";

	private static JSONObject data;
	/** Not saved: the search text and the folder shown, for as long as the game is open. */
	public static String search = "";
	public static String folderShown = ALL;

	private WorldListPrefs() {
	}

	private static JSONObject data() {
		if (data == null) {
			try {
				byte[] b = EagRuntime.getStorage(STORAGE_KEY);
				data = b == null ? null : new JSONObject(new String(b, StandardCharsets.UTF_8));
			} catch (Throwable t) {
				data = null;
			}
			if (data == null) {
				data = new JSONObject();
			}
			if (data.optJSONObject("fav") == null) {
				data.put("fav", new JSONObject());
			}
			if (data.optJSONObject("folder") == null) {
				data.put("folder", new JSONObject());
			}
		}
		return data;
	}

	private static void save() {
		try {
			EagRuntime.setStorage(STORAGE_KEY, data().toString().getBytes(StandardCharsets.UTF_8));
		} catch (Throwable t) {
		}
	}

	public static boolean isFavorite(String world) {
		return data().getJSONObject("fav").optBoolean(world, false);
	}

	public static void setFavorite(String world, boolean fav) {
		if (fav) {
			data().getJSONObject("fav").put(world, true);
		} else {
			data().getJSONObject("fav").remove(world);
		}
		save();
	}

	/** The world's folder, or "" if it isn't in one. */
	public static String folderOf(String world) {
		return data().getJSONObject("folder").optString(world, "");
	}

	public static void setFolder(String world, String folder) {
		folder = folder == null ? "" : folder.trim();
		if (folder.length() > MAX_FOLDER) {
			folder = folder.substring(0, MAX_FOLDER);
		}
		if (folder.isEmpty()) {
			data().getJSONObject("folder").remove(world);
		} else {
			data().getJSONObject("folder").put(world, folder);
		}
		save();
	}

	/** Every folder name in use, A to Z. */
	public static List<String> folders() {
		List<String> out = new ArrayList<>();
		JSONObject f = data().getJSONObject("folder");
		for (Iterator<String> it = f.keys(); it.hasNext();) {
			String name = f.optString(it.next(), "");
			if (!name.isEmpty() && !out.contains(name)) {
				out.add(name);
			}
		}
		Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	/** Forgets favorites and folders of worlds that are gone (deleted). */
	public static void forgetMissing(List<WorldSummary> all) {
		List<String> names = new ArrayList<>();
		for (WorldSummary w : all) {
			names.add(w.getFileName());
		}
		boolean changed = false;
		for (String key : new String[] { "fav", "folder" }) {
			JSONObject o = data().getJSONObject(key);
			for (String k : new ArrayList<>(o.keySet())) {
				if (!names.contains(k)) {
					o.remove(k);
					changed = true;
				}
			}
		}
		if (changed) {
			save();
		}
	}

	public static int sortIndex() {
		int i = data().optInt("sort", 0);
		return i >= 0 && i < SORTS.length ? i : 0;
	}

	public static void nextSort() {
		data().put("sort", (sortIndex() + 1) % SORTS.length);
		save();
	}

	/** The next folder to show: All, each folder, worlds in no folder, then All again. */
	public static void nextFolderShown() {
		List<String> f = folders();
		if (f.isEmpty()) {
			folderShown = ALL;
			return;
		}
		if (ALL.equals(folderShown)) {
			folderShown = f.get(0);
		} else if (NO_FOLDER.equals(folderShown)) {
			folderShown = ALL;
		} else {
			int i = f.indexOf(folderShown);
			folderShown = i >= 0 && i + 1 < f.size() ? f.get(i + 1) : NO_FOLDER;
		}
	}

	public static String folderLabel() {
		if (ALL.equals(folderShown)) {
			return "All worlds";
		}
		return NO_FOLDER.equals(folderShown) ? "No folder" : folderShown;
	}

	/** The worlds to show, in order: what matches the search and folder, favorites first, then by the sort. */
	public static List<WorldSummary> arrange(List<WorldSummary> all) {
		if (!ALL.equals(folderShown) && !NO_FOLDER.equals(folderShown) && !folders().contains(folderShown)) {
			folderShown = ALL; // its last world moved out
		}
		String q = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
		List<WorldSummary> out = new ArrayList<>();
		for (WorldSummary w : all) {
			String folder = folderOf(w.getFileName());
			if (NO_FOLDER.equals(folderShown) ? !folder.isEmpty() : !ALL.equals(folderShown) && !folderShown.equals(folder)) {
				continue;
			}
			if (!q.isEmpty()) {
				String name = (w.getDisplayName() + " " + w.getFileName() + " " + folder).toLowerCase(Locale.ROOT);
				if (!name.contains(q)) {
					continue;
				}
			}
			out.add(w);
		}
		final boolean byName = sortIndex() == 1;
		Collections.sort(out, new Comparator<WorldSummary>() {
			@Override
			public int compare(WorldSummary a, WorldSummary b) {
				boolean fa = isFavorite(a.getFileName()), fb = isFavorite(b.getFileName());
				if (fa != fb) {
					return fa ? -1 : 1;
				}
				if (byName) {
					return a.getDisplayName().compareToIgnoreCase(b.getDisplayName());
				}
				return Long.compare(b.getLastTimePlayed(), a.getLastTimePlayed());
			}
		});
		return out;
	}
}
