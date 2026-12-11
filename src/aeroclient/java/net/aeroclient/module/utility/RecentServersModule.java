package net.aeroclient.module.utility;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.config.ConfigManager;
import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.gui.AeroRecentServersScreen;
import net.aeroclient.gui.AeroServerNotesScreen;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Remembers the last servers you played on, even ones you joined with Direct
 * Connect, so you can jump back in from the Recent button in the server list.
 */
public class RecentServersModule extends Module {

	private static RecentServersModule instance;

	public static final int BUTTON_RECENT = 7330, BUTTON_NOTES = 7331;
	private static final int MAX = 10;

	/** One server you played on. */
	public static final class Recent {
		public final String name, address;
		public final long time;

		Recent(String name, String address, long time) {
			this.name = name;
			this.address = address;
			this.time = time;
		}
	}

	private final List<Recent> recent = new ArrayList<>();

	public RecentServersModule() {
		super("Recent Servers", "The last servers you played on, from the Recent button in the server list.",
				Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
		listen(ServerJoinEvent.class, e -> {
			ServerData d = this.mc.getCurrentServerData();
			if (e.isSingleplayer() || d == null || d.serverIP == null) {
				return;
			}
			String addr = d.serverIP.trim();
			for (int i = this.recent.size() - 1; i >= 0; i--) {
				if (this.recent.get(i).address.equalsIgnoreCase(addr)) {
					this.recent.remove(i);
				}
			}
			this.recent.add(0, new Recent(d.serverName == null || d.serverName.isEmpty() ? addr : d.serverName, addr,
					System.currentTimeMillis()));
			while (this.recent.size() > MAX) {
				this.recent.remove(this.recent.size() - 1);
			}
			ConfigManager.markDirty();
		});
	}

	public static RecentServersModule get() {
		return instance;
	}

	public List<Recent> list() {
		return new ArrayList<>(this.recent);
	}

	public void clear() {
		this.recent.clear();
		ConfigManager.markDirty();
	}

	/** Adds the Recent and Notes buttons to the top-left of the server list. */
	public static void addButtons(List<GuiButton> buttons) {
		if (instance != null && instance.isEnabled()) {
			buttons.add(new GuiButton(BUTTON_RECENT, 5, 5, 56, 20, "Recent"));
		}
		if (ServerNotesModule.get() != null && ServerNotesModule.get().isEnabled()) {
			GuiButton notes = new GuiButton(BUTTON_NOTES, instance != null && instance.isEnabled() ? 65 : 5, 5, 56, 20, "Notes");
			notes.enabled = false;
			buttons.add(notes);
		}
	}

	/** A server was selected (or none): the Notes button only works with one. */
	public static void onSelected(List<GuiButton> buttons, boolean canNote) {
		for (GuiButton b : buttons) {
			if (b.id == BUTTON_NOTES) {
				b.enabled = canNote;
			}
		}
	}

	/** A button in the server list was clicked. Returns true if it was ours. */
	public static boolean action(GuiScreen screen, GuiButton button, ServerData selected) {
		if (button.id == BUTTON_RECENT) {
			net.minecraft.client.Minecraft.getMinecraft().displayGuiScreen(new AeroRecentServersScreen(screen));
			return true;
		}
		if (button.id == BUTTON_NOTES) {
			if (selected != null) {
				net.minecraft.client.Minecraft.getMinecraft().displayGuiScreen(new AeroServerNotesScreen(screen, selected.serverName, selected.serverIP));
			}
			return true;
		}
		return false;
	}

	/** "just now", "5 minutes ago", "3 hours ago", "2 days ago". */
	public static String ago(long time) {
		long s = Math.max(0L, (System.currentTimeMillis() - time) / 1000L);
		if (s < 60L) {
			return "just now";
		}
		long m = s / 60L, h = m / 60L, d = h / 24L;
		if (d > 0L) {
			return d + (d == 1L ? " day ago" : " days ago");
		}
		if (h > 0L) {
			return h + (h == 1L ? " hour ago" : " hours ago");
		}
		return m + (m == 1L ? " minute ago" : " minutes ago");
	}

	@Override
	public void saveExtra(JSONObject json) {
		super.saveExtra(json);
		JSONArray arr = new JSONArray();
		for (Recent r : this.recent) {
			JSONObject o = new JSONObject();
			o.put("name", r.name);
			o.put("address", r.address);
			o.put("time", r.time);
			arr.put(o);
		}
		json.put("recent", arr);
	}

	@Override
	public void loadExtra(JSONObject json) {
		super.loadExtra(json);
		this.recent.clear();
		JSONArray arr = json.optJSONArray("recent");
		if (arr != null) {
			for (int i = 0; i < arr.length() && this.recent.size() < MAX; i++) {
				JSONObject o = arr.optJSONObject(i);
				if (o != null && !o.optString("address", "").isEmpty()) {
					this.recent.add(new Recent(o.optString("name", o.optString("address")), o.optString("address"),
							o.optLong("time", 0L)));
				}
			}
		}
	}
}
