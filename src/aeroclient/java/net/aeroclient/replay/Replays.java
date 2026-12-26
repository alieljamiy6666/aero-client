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
		/** Who sent it ("" for your own). */
		public final String from;
		public final long recordedAt;

		Info(String name, JSONObject j, int size) {
			this.name = name;
			this.place = j.optString("place", "?");
			this.placeKey = j.optString("placeKey", "");
			this.dimension = j.optInt("dimension", 0);
			this.seconds = j.optInt("seconds", 0);
			this.recordedAt = j.optLong("at", 0L);
			this.size = size;
			this.from = j.optString("from", "");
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

	// ---------------- sending to a friend ----------------

	private static final byte[] PACK_MAGIC = { 'A', 'E', 'R', 'P', '1' };

	/**
	 * One replay (its recording, its info and its Replay Editor edits) as one file to send to a friend, or null.
	 * The file: "AERP1", 4 bytes for the size of the info, the info (JSON), then the recording.
	 */
	public static byte[] pack(String name) {
		try {
			byte[] data = new VFile2(FOLDER, name + ".areplay").getAllBytes();
			if (data == null) {
				return null;
			}
			JSONObject head = new JSONObject();
			VFile2 info = new VFile2(FOLDER, name + ".json");
			head.put("info", info.exists() ? new JSONObject(new String(info.getAllBytes(), StandardCharsets.UTF_8)) : new JSONObject());
			VFile2 edits = new VFile2(FOLDER, name + ".aedit");
			if (edits.exists()) {
				head.put("edits", new String(edits.getAllBytes(), StandardCharsets.UTF_8));
			}
			byte[] h = head.toString().getBytes(StandardCharsets.UTF_8);
			byte[] out = new byte[PACK_MAGIC.length + 4 + h.length + data.length];
			System.arraycopy(PACK_MAGIC, 0, out, 0, PACK_MAGIC.length);
			int p = PACK_MAGIC.length;
			out[p] = (byte) (h.length >>> 24);
			out[p + 1] = (byte) (h.length >>> 16);
			out[p + 2] = (byte) (h.length >>> 8);
			out[p + 3] = (byte) h.length;
			System.arraycopy(h, 0, out, p + 4, h.length);
			System.arraycopy(data, 0, out, p + 4 + h.length, data.length);
			return out;
		} catch (Throwable t) {
			AeroClient.LOGGER.error("Couldn't pack the replay: " + t);
			return null;
		}
	}

	/** The info inside a sent replay (place, seconds...), or null if it isn't one. */
	public static JSONObject packedInfo(byte[] packed) {
		try {
			if (packed == null || packed.length < PACK_MAGIC.length + 4) {
				return null;
			}
			for (int i = 0; i < PACK_MAGIC.length; i++) {
				if (packed[i] != PACK_MAGIC[i]) {
					return null;
				}
			}
			int p = PACK_MAGIC.length;
			int n = ((packed[p] & 255) << 24) | ((packed[p + 1] & 255) << 16) | ((packed[p + 2] & 255) << 8) | (packed[p + 3] & 255);
			if (n < 2 || p + 4 + n > packed.length) {
				return null;
			}
			return new JSONObject(new String(packed, p + 4, n, StandardCharsets.UTF_8));
		} catch (Throwable t) {
			return null;
		}
	}

	/** Saves a replay a friend sent; returns its name (or null if it isn't a working replay). */
	public static String saveReceived(byte[] packed, String from) {
		JSONObject head = packedInfo(packed);
		if (head == null) {
			return null;
		}
		try {
			int p = PACK_MAGIC.length;
			int n = ((packed[p] & 255) << 24) | ((packed[p + 1] & 255) << 16) | ((packed[p + 2] & 255) << 8) | (packed[p + 3] & 255);
			byte[] data = new byte[packed.length - p - 4 - n];
			System.arraycopy(packed, p + 4 + n, data, 0, data.length);
			if (Replay.read(data) == null) {
				return null; // (not a replay this version can open)
			}
			JSONObject info = head.optJSONObject("info");
			if (info == null) {
				info = new JSONObject();
			}
			info.put("from", from);
			String who = from.replaceAll("[^A-Za-z0-9_]", "");
			Calendar c = Calendar.getInstance();
			c.setTimeInMillis(System.currentTimeMillis());
			String base = "from-" + (who.isEmpty() ? "friend" : who) + "_" + c.get(Calendar.YEAR) + "-" + two(c.get(Calendar.MONTH) + 1) + "-"
					+ two(c.get(Calendar.DAY_OF_MONTH)) + "_" + two(c.get(Calendar.HOUR_OF_DAY)) + "-" + two(c.get(Calendar.MINUTE));
			String name = base;
			for (int i = 2; new VFile2(FOLDER, name + ".areplay").exists(); i++) {
				name = base + "_" + i;
			}
			new VFile2(FOLDER, name + ".areplay").setAllBytes(data);
			new VFile2(FOLDER, name + ".json").setAllBytes(info.toString().getBytes(StandardCharsets.UTF_8));
			String edits = head.optString("edits", "");
			if (!edits.isEmpty()) {
				new VFile2(FOLDER, name + ".aedit").setAllBytes(edits.getBytes(StandardCharsets.UTF_8));
			}
			return name;
		} catch (Throwable t) {
			AeroClient.LOGGER.error("Couldn't save a sent replay: " + t);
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
