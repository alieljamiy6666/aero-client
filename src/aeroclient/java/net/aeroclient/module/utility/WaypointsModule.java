package net.aeroclient.module.utility;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.Render3DEvent;
import net.aeroclient.gui.AeroWaypointsScreen;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.util.WorldMarker;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.math.MathHelper;

/**
 * Save places and find your way back: press B to open your waypoints, add one
 * where you're standing, and a beam of light with the distance shows where it
 * is. Waypoints are kept per world or server, and per dimension. They only
 * show places you saved yourself.
 */
public class WaypointsModule extends Module {

	private static WaypointsModule instance;

	/** Colors new waypoints take in turn. */
	public static final int[] COLORS = { 0xFF38BDF8, 0xFF4ADE80, 0xFFFACC15, 0xFFF87171, 0xFFC084FC, 0xFFFB923C,
			0xFFF472B6, 0xFFE5E7EB };

	/** One saved place. */
	public static final class Waypoint {
		public String name;
		public int x, y, z, dimension, color;
		public boolean visible = true;

		public Waypoint(String name, int x, int y, int z, int dimension, int color) {
			this.name = name;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dimension = dimension;
			this.color = color;
		}
	}

	private final KeybindSetting openKey = add(new KeybindSetting("Open Key", "Opens your waypoints.", 48)); // B
	private final net.aeroclient.module.setting.ButtonSetting openButton = add(new net.aeroclient.module.setting.ButtonSetting("Open Waypoints",
			"Opens it now.", () -> this.mc.displayGuiScreen(new AeroWaypointsScreen(this.mc.currentScreen))));
	private final BooleanSetting beams = add(new BooleanSetting("Beams", "A beam of light going up from each waypoint.", true));
	private final BooleanSetting labels = add(new BooleanSetting("Labels", "Each waypoint's name and distance.", true));
	private final NumberSetting maxDistance = add(new NumberSetting("Max Distance",
			"Hide waypoints farther than this many blocks (0 = show all).", 0, 0, 10000, 100));

	/** Waypoints for every world and server, by world key. */
	private final JSONObject all = new JSONObject();

	public WaypointsModule() {
		super("Waypoints", "Save places and see a beam to find your way back. Press B.", Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
		listen(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.openKey.getKey()
					&& this.mc.currentScreen == null && this.mc.player != null) {
				this.mc.displayGuiScreen(new AeroWaypointsScreen(null));
			}
		});
		listen(Render3DEvent.class, e -> draw());
	}

	public static WaypointsModule get() {
		return instance;
	}

	/** Which world or server you're on, or null in menus. */
	public String worldKey() {
		ServerData data = this.mc.getCurrentServerData();
		if (data != null && data.serverIP != null) {
			return "server:" + data.serverIP.toLowerCase();
		}
		return AeroClient.singleplayerWorld == null ? null : "world:" + AeroClient.singleplayerWorld;
	}

	/** The waypoints for the world or server you're on (all dimensions). */
	public List<Waypoint> list() {
		List<Waypoint> out = new ArrayList<>();
		String key = worldKey();
		JSONArray arr = key == null ? null : this.all.optJSONArray(key);
		if (arr == null) {
			return out;
		}
		for (int i = 0; i < arr.length(); i++) {
			JSONObject o = arr.optJSONObject(i);
			if (o == null) {
				continue;
			}
			Waypoint w = new Waypoint(o.optString("name", "Waypoint"), o.optInt("x"), o.optInt("y"), o.optInt("z"),
					o.optInt("dim"), o.optInt("color", COLORS[0]));
			w.visible = o.optBoolean("visible", true);
			out.add(w);
		}
		return out;
	}

	/** Saves the waypoints for the world or server you're on. */
	public void store(List<Waypoint> list) {
		String key = worldKey();
		if (key == null) {
			return;
		}
		JSONArray arr = new JSONArray();
		for (Waypoint w : list) {
			JSONObject o = new JSONObject();
			o.put("name", w.name);
			o.put("x", w.x);
			o.put("y", w.y);
			o.put("z", w.z);
			o.put("dim", w.dimension);
			o.put("color", w.color);
			o.put("visible", w.visible);
			arr.put(o);
		}
		if (arr.length() == 0) {
			this.all.remove(key);
		} else {
			this.all.put(key, arr);
		}
		this.cache = null;
		ConfigManager.markDirty();
	}

	/** Adds a waypoint where you're standing. */
	public Waypoint addHere(String name) {
		List<Waypoint> list = list();
		int x = MathHelper.floor(this.mc.player.posX), y = MathHelper.floor(this.mc.player.posY),
				z = MathHelper.floor(this.mc.player.posZ);
		if (name == null || name.trim().isEmpty()) {
			name = "Waypoint " + (list.size() + 1);
		}
		Waypoint w = new Waypoint(name.trim(), x, y, z, this.mc.player.dimension, COLORS[list.size() % COLORS.length]);
		list.add(w);
		store(list);
		return w;
	}

	private List<Waypoint> cache;
	private String cacheKey;

	private void draw() {
		if (this.mc.player == null || (!this.beams.isOn() && !this.labels.isOn())) {
			return;
		}
		String key = worldKey();
		if (key == null) {
			return;
		}
		if (this.cache == null || !key.equals(this.cacheKey)) {
			this.cache = list();
			this.cacheKey = key;
		}
		boolean any = false;
		int max = this.maxDistance.getInt();
		for (Waypoint w : this.cache) {
			if (!w.visible || w.dimension != this.mc.player.dimension) {
				continue;
			}
			double d = WorldMarker.distance(this.mc, w.x, w.y, w.z);
			if (max > 0 && d > max) {
				continue;
			}
			if (!any) {
				any = true;
				WorldMarker.begin();
			}
			WorldMarker.draw(this.mc, w.x, w.y, w.z, w.color, this.beams.isOn(),
					this.labels.isOn() ? w.name + "  " + WorldMarker.formatDistance(d) : null);
		}
		if (any) {
			WorldMarker.end();
		}
	}

	@Override
	public void saveExtra(JSONObject json) {
		super.saveExtra(json);
		json.put("waypoints", this.all);
	}

	@Override
	public void loadExtra(JSONObject json) {
		super.loadExtra(json);
		JSONObject w = json.optJSONObject("waypoints");
		for (String k : new ArrayList<>(this.all.keySet())) {
			this.all.remove(k);
		}
		if (w != null) {
			for (String k : w.keySet()) {
				JSONArray arr = w.optJSONArray(k);
				if (arr != null) {
					this.all.put(k, arr);
				}
			}
		}
		this.cache = null;
	}
}
