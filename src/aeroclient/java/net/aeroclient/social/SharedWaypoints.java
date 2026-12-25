package net.aeroclient.social;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.module.utility.WaypointsModule;
import net.aeroclient.toast.Toasts;

/**
 * Shared waypoints: send a waypoint you made to a friend or your party ("my base is here"). It goes as a normal chat
 * message that Aero Client recognizes ("[Waypoint] Base @ 120, 64, -340 (Overworld)"), so it also reads fine anywhere
 * else. A waypoint someone sends you waits in your Waypoints screen until you add it or ignore it. Only places people
 * choose to share, never where anyone is.
 */
public final class SharedWaypoints {

	/** A waypoint someone sent. */
	public static final class Shared {
		public final String from, name;
		public final int x, y, z, dimension;

		Shared(String from, String name, int x, int y, int z, int dimension) {
			this.from = from;
			this.name = name;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dimension = dimension;
		}
	}

	private static final Pattern FORMAT = Pattern.compile(
			"^\\[Waypoint\\] (.{1,32}) @ (-?\\d{1,8}), (-?\\d{1,4}), (-?\\d{1,8}) \\((Overworld|Nether|The End)\\)$");
	private static final List<Shared> pending = new ArrayList<>();

	private SharedWaypoints() {
	}

	public static String dimensionName(int dim) {
		return dim == -1 ? "Nether" : dim == 1 ? "The End" : "Overworld";
	}

	/** The chat message for a waypoint. */
	public static String format(WaypointsModule.Waypoint w) {
		String name = w.name.replace("@", "at").trim();
		if (name.length() > 32) {
			name = name.substring(0, 32);
		}
		return "[Waypoint] " + name + " @ " + w.x + ", " + w.y + ", " + w.z + " (" + dimensionName(w.dimension) + ")";
	}

	/** Sends a waypoint to a friend (a direct message). */
	public static void sendToFriend(String friend, WaypointsModule.Waypoint w) {
		Social.send(Social.dmKey(friend), format(w));
		Toasts.success("Waypoint shared", "\"" + w.name + "\" sent to " + friend + ".");
	}

	/** Sends a waypoint to everyone in your party (the party chat). */
	public static void sendToParty(WaypointsModule.Waypoint w) {
		Party.say(format(w), null);
		Toasts.success("Waypoint shared", "\"" + w.name + "\" sent to your party.");
	}

	/** True if a chat message is a shared waypoint (it's kept in the chat too). Called for friends' and party messages. */
	public static boolean seen(String from, String text) {
		if (from == null || text == null || from.isEmpty()) {
			return false;
		}
		Matcher m = FORMAT.matcher(text.trim());
		if (!m.matches()) {
			return false;
		}
		if (from.equalsIgnoreCase(AeroAccount.getUsername())) {
			return true; // your own
		}
		int dim = m.group(5).equals("Nether") ? -1 : m.group(5).equals("The End") ? 1 : 0;
		try {
			Shared s = new Shared(from, m.group(1).trim(), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)),
					Integer.parseInt(m.group(4)), dim);
			pending.removeIf(p -> p.from.equalsIgnoreCase(s.from) && p.name.equals(s.name) && p.x == s.x && p.z == s.z);
			pending.add(0, s);
			net.aeroclient.AeroClient.LOGGER.info("Shared waypoint from " + from + ": " + s.name);
			while (pending.size() > 10) {
				pending.remove(pending.size() - 1);
			}
			Toasts.show(Toasts.Kind.INFO, "sharedwaypoint", from + " shared a waypoint",
					"\"" + s.name + "\" (" + s.x + ", " + s.y + ", " + s.z + "). Open Waypoints (B) to add it.", 6000L);
		} catch (NumberFormatException e) {
			return false;
		}
		return true;
	}

	/** Waypoints people sent, newest first. */
	public static List<Shared> pending() {
		return pending;
	}

	/** Adds a sent waypoint to the world or server you're on. False if you're not in one. */
	public static boolean add(Shared s) {
		WaypointsModule m = WaypointsModule.get();
		if (m == null || m.worldKey() == null) {
			return false;
		}
		List<WaypointsModule.Waypoint> list = m.list();
		list.add(new WaypointsModule.Waypoint(s.name, s.x, s.y, s.z, s.dimension,
				WaypointsModule.COLORS[list.size() % WaypointsModule.COLORS.length]));
		m.store(list);
		pending.remove(s);
		return true;
	}

	public static void ignore(Shared s) {
		pending.remove(s);
	}
}
