package net.aeroclient.replay;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;

/**
 * Saved replays: kept in this browser (Aero Settings shows how much space they use in Storage). Each one has a small
 * info file next to it, so the list opens fast.
 */
public final class Replays {

	private static final String FOLDER = "aeroclient/replays";

	/** What the list shows about a saved replay. */
	public static final class Info {
		public final String name, place, placeKey;
		public final int dimension, seconds, size;
		public final long recordedAt;

		Info(String name, JSONObject j, int size) {
			this.name = name;
			this.place = j.optString("place", "?");
			this.placeKey = j.optString("placeKey", "");
			this.dimension = j.optInt("dimension", 0);
			this.seconds = j.optInt("seconds", 0);
			this.recordedAt = j.optLong("at", 0L);
			this.size = size;
		}

		/** True if it can be watched where you are now. */
		public boolean here() {
			return (this.placeKey + "/" + this.dimension).equals(ReplayRecorder.placeKeyNow());
		}
	}

	private Replays() {
	}

	private static String two(int n) {
		return n < 10 ? "0" + n : Integer.toString(n);
	}

	/** Saves a replay; returns its name, or null if it couldn't be saved. */
	public static String save(Replay r) {
		if (r == null || r.length() < 20) {
			return null;
		}
		Calendar c = Calendar.getInstance();
		c.setTimeInMillis(r.recordedAt > 0 ? r.recordedAt : System.currentTimeMillis());
		String base = c.get(Calendar.YEAR) + "-" + two(c.get(Calendar.MONTH) + 1) + "-" + two(c.get(Calendar.DAY_OF_MONTH)) + "_"
				+ two(c.get(Calendar.HOUR_OF_DAY)) + "-" + two(c.get(Calendar.MINUTE)) + "-" + two(c.get(Calendar.SECOND));
		String name = base;
		for (int i = 2; new VFile2(FOLDER, name + ".areplay").exists(); i++) {
			name = base + "_" + i;
		}
		try {
			byte[] data = r.write();
			new VFile2(FOLDER, name + ".areplay").setAllBytes(data);
			JSONObject j = new JSONObject();
			j.put("place", r.place);
			j.put("placeKey", r.placeKey);
			j.put("dimension", r.dimension);
			j.put("seconds", r.length() / 20);
			j.put("at", r.recordedAt);
			new VFile2(FOLDER, name + ".json").setAllBytes(j.toString().getBytes(StandardCharsets.UTF_8));
			r.savedName = name;
			saveEdits(r);
			AeroClient.LOGGER.info("Replay saved: " + name + " (" + r.length() / 20 + " s, " + data.length / 1024 + " KB)");
			return name;
		} catch (Throwable t) {
			AeroClient.LOGGER.error("Couldn't save the replay: " + t);
			return null;
		}
	}

	/** Saves a finished recording and says so. */
	public static void saveRecording(Replay r) {
		if (r == null || r.length() < 20) {
			Toasts.info("Recording stopped", "It was too short to keep.");
			return;
		}
		String n = save(r);
		if (n != null) {
			Toasts.success("Recording saved", (r.length() / 20) + " seconds. Watch it in Replays (pause menu).");
		} else {
			Toasts.info("Couldn't save the recording", "The browser may be out of space (Aero Settings, Storage).");
		}
	}

	/** Every saved replay, newest first. */
	public static List<Info> list() {
		List<Info> out = new ArrayList<>();
		try {
			for (String path : new VFile2(FOLDER).listFilenames(false)) {
				String file = VFile2.getNameFromPath(path);
				if (file.endsWith(".json")) {
					String name = file.substring(0, file.length() - 5);
					VFile2 info = new VFile2(FOLDER, file);
					VFile2 data = new VFile2(FOLDER, name + ".areplay");
					if (data.exists()) {
						out.add(new Info(name, new JSONObject(new String(info.getAllBytes(), StandardCharsets.UTF_8)), data.length()));
					}
				}
			}
		} catch (Throwable t) {
			AeroClient.LOGGER.error("Couldn't list replays: " + t);
		}
		Collections.sort(out, (a, b) -> b.name.compareTo(a.name));
		return out;
	}

	/** Replay Editor: keeps a saved replay's keyframes next to it (does nothing for replays that aren't saved). */
	public static void saveEdits(Replay r) {
		if (r == null || r.savedName == null) {
			return;
		}
		try {
			VFile2 f = new VFile2(FOLDER, r.savedName + ".aedit");
			if (r.edits == null) {
				f.delete();
			} else {
				f.setAllBytes(r.edits.getBytes(StandardCharsets.UTF_8));
			}
		} catch (Throwable t) {
			AeroClient.LOGGER.error("Couldn't save the replay's edits: " + t);
		}
	}

	public static Replay load(String name) {
		try {
			Replay r = Replay.read(new VFile2(FOLDER, name + ".areplay").getAllBytes());
			r.savedName = name;
			VFile2 edits = new VFile2(FOLDER, name + ".aedit");
			if (edits.exists()) {
				r.edits = new String(edits.getAllBytes(), StandardCharsets.UTF_8);
			}
			return r;
		} catch (Throwable t) {
			AeroClient.LOGGER.error("Couldn't open the replay " + name + ": " + t);
			return null;
		}
	}

	public static void delete(String name) {
		new VFile2(FOLDER, name + ".areplay").delete();
		new VFile2(FOLDER, name + ".json").delete();
		new VFile2(FOLDER, name + ".aedit").delete();
	}
}
