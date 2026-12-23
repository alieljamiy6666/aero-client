package net.aeroclient.keybinds;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import net.aeroclient.AeroClient;
import net.aeroclient.gui.clickgui.ClickGuiScreen;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.module.setting.Setting;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;

/**
 * Every Aero Client key in one place: the menu key, each module's toggle key
 * and key settings like "Zoom Key". Finds clashes: two Aero keys on the same
 * key, or an Aero key that Minecraft also uses.
 */
public final class Keybinds {

	/** One Aero Client key. */
	public static final class Binding {
		/** What it does, like "Toggle Fullbright" or "Zoom Key". */
		public final String name;
		/** Where it lives: a module's name, or "Aero Client". */
		public final String group;
		/** The module or setting it belongs to (used to tell bindings apart). */
		public final Object owner;
		private final IntSupplier getter;
		private final IntConsumer setter;
		private final int defaultKey;

		Binding(String name, String group, Object owner, IntSupplier getter, IntConsumer setter, int defaultKey) {
			this.name = name;
			this.group = group;
			this.owner = owner;
			this.getter = getter;
			this.setter = setter;
			this.defaultKey = defaultKey;
		}

		public int key() {
			return this.getter.getAsInt();
		}

		/** False for keys that can't be changed (the menu key). */
		public boolean editable() {
			return this.setter != null;
		}

		public void set(int key) {
			if (this.setter != null) {
				this.setter.accept(key);
			}
		}

		public int defaultKey() {
			return this.defaultKey;
		}
	}

	private Keybinds() {
	}

	/** A key's name for menus, like "C" or "RSHIFT", or "None". */
	public static String keyName(int key) {
		if (key <= 0) {
			return "None";
		}
		String name = Keyboard.getKeyName(key);
		return name == null || name.isEmpty() ? "Key " + key : name;
	}

	/** Every Aero Client key, the menu key first, then each module's keys. */
	public static List<Binding> all() {
		List<Binding> list = new ArrayList<>();
		// the menu key can be changed too, but never to nothing or Escape (you'd lose the menu)
		list.add(new Binding("Open the Aero menu", "Aero Client", ClickGuiScreen.class, () -> ClickGuiScreen.MENU_KEY, k -> {
			if (k > 1 && k < 256) {
				ClickGuiScreen.MENU_KEY = k;
				net.aeroclient.config.ConfigManager.markDirty();
			}
		}, ClickGuiScreen.DEFAULT_MENU_KEY));
		for (final Module m : AeroClient.MODULES.getModules()) {
			list.add(new Binding("Toggle " + m.getName(), m.getName(), m, m::getKeybind, m::setKeybind,
					m.getDefaultKeybind()));
			for (Setting<?> s : m.getSettings()) {
				if (s instanceof KeybindSetting) {
					final KeybindSetting k = (KeybindSetting) s;
					list.add(new Binding(k.getName(), m.getName(), k, k::getKey, k::set, k.getDefault()));
				}
			}
		}
		return list;
	}

	/**
	 * Everything else that uses {@code key}: other Aero keys (by name) and
	 * Minecraft's own keys (with "(Minecraft)" after them). Empty if none.
	 */
	public static List<String> clashes(int key, Object owner, List<Binding> bindings) {
		List<String> result = new ArrayList<>();
		if (key <= 0) {
			return result;
		}
		for (Binding b : bindings) {
			if (b.owner != owner && b.key() == key) {
				result.add(b.name.startsWith("Toggle ") || b.group.equals("Aero Client") ? b.name
						: b.group + ": " + b.name);
			}
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.gameSettings != null && mc.gameSettings.keyBindings != null) {
			for (KeyBinding kb : mc.gameSettings.keyBindings) {
				if (kb != null && kb.getKeyCode() == key && !isCreativeToolbar(kb)) {
					result.add(I18n.format(kb.getKeyDescription()) + " (Minecraft)");
				}
			}
		}
		return result;
	}

	/**
	 * Minecraft's Creative toolbar keys on {@code key}. They only do something
	 * in Creative mode while a number key is pressed too, so sharing them is
	 * fine (Zoom is on C, like in most clients). Shown as a note, not a clash.
	 */
	public static List<String> minorOverlaps(int key) {
		List<String> result = new ArrayList<>();
		Minecraft mc = Minecraft.getMinecraft();
		if (key > 0 && mc.gameSettings != null && mc.gameSettings.keyBindings != null) {
			for (KeyBinding kb : mc.gameSettings.keyBindings) {
				if (kb != null && kb.getKeyCode() == key && isCreativeToolbar(kb)) {
					result.add(I18n.format(kb.getKeyDescription()));
				}
			}
		}
		return result;
	}

	private static boolean isCreativeToolbar(KeyBinding kb) {
		String d = kb.getKeyDescription();
		return "key.saveToolbarActivator".equals(d) || "key.loadToolbarActivator".equals(d);
	}

	/** How many Aero keys clash with something right now. */
	public static int clashCount() {
		List<Binding> bindings = all();
		int count = 0;
		for (Binding b : bindings) {
			if (!clashes(b.key(), b.owner, bindings).isEmpty()) {
				count++;
			}
		}
		return count;
	}

	/**
	 * A key was just set: if something else already uses it, a pop-up says
	 * so (the key still works; it's up to the player).
	 */
	public static void warnIfClash(int key, Object owner) {
		List<String> others = clashes(key, owner, all());
		if (!others.isEmpty()) {
			String names = others.size() == 1 ? others.get(0) : others.get(0) + " and " + (others.size() - 1) + " more";
			Toasts.warning(keyName(key) + " is already used", "Also used by " + names + ". Both will happen when you press it.");
		}
	}
}
