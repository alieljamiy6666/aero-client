package net.aeroclient.module.utility;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.config.ConfigManager;
import net.aeroclient.event.KeyEvent;
import net.aeroclient.gui.AeroNotepadScreen;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.KeybindSetting;

/**
 * A notepad in the game: press N to write down coordinates, shopping lists or
 * plans. Your notes are saved with your settings, and kept between worlds.
 */
public class NotepadModule extends Module {

	private static NotepadModule instance;

	public static final int PAGES = 3, LINES = 12, LINE_LENGTH = 120;

	private final KeybindSetting openKey = add(new KeybindSetting("Open Key", "Opens the notepad.", 49)); // N
	private final net.aeroclient.module.setting.ButtonSetting openButton = add(new net.aeroclient.module.setting.ButtonSetting("Open Notepad",
			"Opens it now.", () -> this.mc.displayGuiScreen(new AeroNotepadScreen(this.mc.currentScreen))));

	private final String[][] notes = new String[PAGES][LINES];
	private int lastPage;

	public NotepadModule() {
		super("Notepad", "Write notes in the game, like coordinates or plans. Press N.", Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
		for (String[] page : this.notes) {
			java.util.Arrays.fill(page, "");
		}
		listen(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.openKey.getKey()
					&& this.mc.currentScreen == null) {
				this.mc.displayGuiScreen(new AeroNotepadScreen(null));
			}
		});
	}

	public static NotepadModule get() {
		return instance;
	}

	public String line(int page, int line) {
		return this.notes[page][line];
	}

	public void setLine(int page, int line, String text) {
		if (!text.equals(this.notes[page][line])) {
			this.notes[page][line] = text;
			ConfigManager.markDirty();
		}
	}

	public int lastPage() {
		return this.lastPage;
	}

	public void setLastPage(int page) {
		this.lastPage = page;
	}

	@Override
	public void saveExtra(JSONObject json) {
		super.saveExtra(json);
		JSONArray pages = new JSONArray();
		for (String[] page : this.notes) {
			JSONArray lines = new JSONArray();
			for (String l : page) {
				lines.put(l);
			}
			pages.put(lines);
		}
		json.put("notes", pages);
	}

	@Override
	public void loadExtra(JSONObject json) {
		super.loadExtra(json);
		JSONArray pages = json.optJSONArray("notes");
		for (int p = 0; p < PAGES; p++) {
			JSONArray lines = pages == null ? null : pages.optJSONArray(p);
			for (int l = 0; l < LINES; l++) {
				String s = lines == null ? "" : lines.optString(l, "");
				this.notes[p][l] = s.length() > LINE_LENGTH ? s.substring(0, LINE_LENGTH) : s;
			}
		}
	}
}
