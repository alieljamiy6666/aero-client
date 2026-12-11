package net.aeroclient.module.utility;

import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.config.ConfigManager;
import net.aeroclient.event.KeyEvent;
import net.aeroclient.gui.AeroServerNotesScreen;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Notes for each server: your password hint, the server's rules, where your
 * base is. Open them in game with a key, and see them by pointing at the
 * server's name in the server list.
 */
public class ServerNotesModule extends Module {

	private static ServerNotesModule instance;

	public static final int LINES = 8, LINE_LENGTH = 100;

	private final KeybindSetting openKey = add(new KeybindSetting("Open Key", "Opens the notes for the server you're on.", 0));
	private final ButtonSetting open = add(new ButtonSetting("Open This Server's Notes",
			"Opens the notes for the server you're on.", this::openCurrent));

	/** Notes by server address (lowercase). */
	private final JSONObject notes = new JSONObject();

	public ServerNotesModule() {
		super("Server Notes", "Notes for each server, shown in the server list.", Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
		listen(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.openKey.getKey()
					&& this.mc.currentScreen == null) {
				openCurrent();
			}
		});
	}

	public static ServerNotesModule get() {
		return instance;
	}

	private void openCurrent() {
		ServerData d = this.mc.getCurrentServerData();
		if (d == null || d.serverIP == null) {
			Toasts.info("Server Notes", "Join a server first. Notes are kept for each server.");
			return;
		}
		this.mc.displayGuiScreen(new AeroServerNotesScreen(this.mc.currentScreen, d.serverName, d.serverIP));
	}

	private static String key(String address) {
		return address == null ? "" : address.trim().toLowerCase(Locale.ROOT);
	}

	public String[] read(String address) {
		String[] out = new String[LINES];
		JSONArray arr = this.notes.optJSONArray(key(address));
		for (int i = 0; i < LINES; i++) {
			out[i] = arr == null ? "" : arr.optString(i, "");
		}
		return out;
	}

	public void write(String address, String[] lines) {
		JSONArray arr = new JSONArray();
		boolean any = false;
		for (String l : lines) {
			arr.put(l);
			any |= !l.trim().isEmpty();
		}
		if (any) {
			this.notes.put(key(address), arr);
		} else {
			this.notes.remove(key(address));
		}
		ConfigManager.markDirty();
	}

	/** The notes as one tooltip for the server list, or null if there are none. */
	public static String tooltip(ServerData data) {
		if (instance == null || !instance.isEnabled() || data == null) {
			return null;
		}
		JSONArray arr = instance.notes.optJSONArray(key(data.serverIP));
		if (arr == null) {
			return null;
		}
		StringBuilder sb = new StringBuilder("§bNotes");
		for (int i = 0; i < arr.length(); i++) {
			String l = arr.optString(i, "");
			if (!l.trim().isEmpty()) {
				sb.append('\n').append(l);
			}
		}
		return sb.toString();
	}

	@Override
	public void saveExtra(JSONObject json) {
		super.saveExtra(json);
		json.put("serverNotes", this.notes);
	}

	@Override
	public void loadExtra(JSONObject json) {
		super.loadExtra(json);
		for (String k : new java.util.ArrayList<>(this.notes.keySet())) {
			this.notes.remove(k);
		}
		JSONObject n = json.optJSONObject("serverNotes");
		if (n != null) {
			for (String k : n.keySet()) {
				JSONArray arr = n.optJSONArray(k);
				if (arr != null) {
					this.notes.put(k, arr);
				}
			}
		}
	}
}
