package net.aeroclient.stats;

import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.Iterator;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.event.TickEvent;
import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.client.Minecraft;

/**
 * Keeps simple play statistics for the Aero Launcher's Stats page: how many
 * times the game was started, minutes played in a world (per day, per hour of
 * the day and per day of the week) and how many times you joined a server.
 *
 * Only this browser has them (storage "aerostats"); nothing is sent anywhere.
 * Days older than 120 days are dropped so it stays small.
 */
public final class PlayStats {

	public static final String STORAGE_KEY = "aerostats";
	private static final int KEEP_DAYS = 120;
	private static final int TICKS_PER_MINUTE = 1200;

	private static JSONObject data;
	private static int ticks = 0;

	private PlayStats() {
	}

	/** Counts this start of the game and starts counting playtime. */
	public static void install() {
		try {
			load();
			data.put("sessions", data.optInt("sessions", 0) + 1);
			data.put("lastSession", System.currentTimeMillis());
			save();
			AeroClient.EVENTS.subscribe(TickEvent.class, e -> tick());
			AeroClient.EVENTS.subscribe(ServerJoinEvent.class, e -> {
				if (!e.isSingleplayer()) {
					data.put("joins", data.optInt("joins", 0) + 1);
					save();
				}
			});
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Play stats are off: " + t);
		}
	}

	private static void load() {
		data = null;
		try {
			byte[] b = EagRuntime.getStorage(STORAGE_KEY);
			if (b != null) {
				data = new JSONObject(new String(b, StandardCharsets.UTF_8));
			}
		} catch (Throwable t) {
			data = null; // unreadable: start again
		}
		if (data == null || data.optInt("v", 0) != 1) {
			data = new JSONObject();
			data.put("v", 1);
		}
		if (data.optJSONObject("days") == null) {
			data.put("days", new JSONObject());
		}
		fix(data, "hours", 24);
		fix(data, "weekdays", 7);
	}

	private static void fix(JSONObject o, String key, int size) {
		JSONArray a = o.optJSONArray(key);
		if (a == null || a.length() != size) {
			a = new JSONArray();
			for (int i = 0; i < size; i++) {
				a.put(0);
			}
			o.put(key, a);
		}
	}

	private static void save() {
		try {
			EagRuntime.setStorage(STORAGE_KEY, data.toString().getBytes(StandardCharsets.UTF_8));
		} catch (Throwable t) {
		}
	}

	private static void tick() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			return; // only time in a world counts
		}
		if (++ticks < TICKS_PER_MINUTE) {
			return;
		}
		ticks = 0;
		Calendar now = Calendar.getInstance();
		String day = now.get(Calendar.YEAR) + "-" + two(now.get(Calendar.MONTH) + 1) + "-"
				+ two(now.get(Calendar.DAY_OF_MONTH));
		JSONObject days = data.getJSONObject("days");
		days.put(day, days.optInt(day, 0) + 1);
		add(data.getJSONArray("hours"), now.get(Calendar.HOUR_OF_DAY));
		add(data.getJSONArray("weekdays"), now.get(Calendar.DAY_OF_WEEK) - 1); // 0 = Sunday
		data.put("minutes", data.optInt("minutes", 0) + 1);
		if (days.length() > KEEP_DAYS) {
			dropOldDays(days);
		}
		save();
	}

	private static void add(JSONArray a, int i) {
		if (i >= 0 && i < a.length()) {
			a.put(i, a.optInt(i, 0) + 1);
		}
	}

	private static void dropOldDays(JSONObject days) {
		while (days.length() > KEEP_DAYS) {
			String oldest = null;
			for (Iterator<String> it = days.keys(); it.hasNext();) {
				String k = it.next();
				if (oldest == null || k.compareTo(oldest) < 0) {
					oldest = k;
				}
			}
			days.remove(oldest);
		}
	}

	private static String two(int n) {
		return n < 10 ? "0" + n : String.valueOf(n);
	}
}
