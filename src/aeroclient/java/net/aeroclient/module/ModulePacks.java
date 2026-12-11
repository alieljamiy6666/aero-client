package net.aeroclient.module;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.AeroClient;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.module.performance.LowEndPreset;

/**
 * Module packs: a set of modules you turn on (or off) in one click, from the
 * "Packs" page of the Aero menu. Turning a pack off undoes turning it on:
 * modules that were already on stay on. (After a restart it doesn't know
 * which were on before, so it turns all of them off; the tooltip says which.)
 */
public final class ModulePacks {

	/** One pack. */
	public static final class Pack {
		public final String name, description;
		public final String[] modules;
		/** Extra work when the pack is turned on (the Low-end pack also changes game settings). */
		private final Runnable extra;
		/** The modules the last "Turn on" switched on, so "Turn off" can undo just those. Null = not known. */
		private List<Module> turnedOn;

		Pack(String name, String description, Runnable extra, String... modules) {
			this.name = name;
			this.description = description;
			this.extra = extra;
			this.modules = modules;
		}

		/** The pack's modules that exist (all of them, normally). */
		public List<Module> found() {
			List<Module> list = new ArrayList<>();
			for (String n : this.modules) {
				Module m = AeroClient.MODULES.getModule(n);
				if (m != null) {
					list.add(m);
				}
			}
			return list;
		}

		/** How many of its modules are on right now. */
		public int onCount() {
			int n = 0;
			for (Module m : found()) {
				if (m.isEnabled()) {
					n++;
				}
			}
			return n;
		}

		/** True when every module in the pack is on. */
		public boolean isOn() {
			List<Module> list = found();
			return !list.isEmpty() && onCount() == list.size();
		}

		/** Turns every module in the pack on. Returns how many were turned on. */
		public int turnOn() {
			int n = 0;
			if (this.extra != null) {
				this.extra.run();
			}
			List<Module> switched = new ArrayList<>();
			for (Module m : found()) {
				if (!m.isEnabled()) {
					m.setEnabled(true);
					switched.add(m);
					n++;
				}
			}
			this.turnedOn = switched;
			ConfigManager.markDirty();
			return n;
		}

		/** True when "Turn off" will only undo the last "Turn on" (not turn everything off). */
		public boolean canUndo() {
			return this.turnedOn != null;
		}

		/** Turns every module in the pack off. Returns how many were turned off. */
		public int turnOff() {
			int n = 0;
			List<Module> list = this.turnedOn != null ? this.turnedOn : found();
			this.turnedOn = null;
			for (Module m : list) {
				if (m.isEnabled()) {
					m.setEnabled(false);
					n++;
				}
			}
			ConfigManager.markDirty();
			return n;
		}
	}

	public static final Pack[] PACKS = {
			new Pack("PvP", "For fights: your keys and clicks, armor, combos, a clear crosshair and hit effects.",
					null, "Toggle Sprint", "Custom Crosshair", "Keystrokes", "CPS Counter", "Armor Status",
					"Potion Effects", "Combo Counter", "Hit Color", "Low Fire & Shield", "Attack Cooldown Style",
					"Bow Charge Indicator", "Hit Sounds", "Kill Counter", "Totem Pop Effect"),
			new Pack("Builder", "For building: where you are, light levels, chunk borders, block outlines and waypoints.",
					null, "Coordinates", "Biome Display", "Compass Bar", "Light Level", "Chunk Borders",
					"Block Outline", "Waypoints", "Zoom", "Item Counter", "Held Item Info", "Break Progress",
					"Clear Water"),
			new Pack("Low-end", "The most FPS on slow computers. Also lowers render distance, graphics and clouds.",
					LowEndPreset::apply, "Render Scale", "Entity Culling", "Entity Distance", "Block Entity Distance",
					"Fast Biome Colors", "Faster Chunk Loading", "Smart Chunk Updates", "Particle Limit",
					"Animated Textures", "Fast Text", "Dynamic FPS", "Background FPS Limit"),
			new Pack("Recording", "For videos and streams: hides passwords, and shows your keys, clicks and FPS to viewers.",
					null, "Password Hider", "Keystrokes", "CPS Counter", "FPS", "Session Timer",
					"Hide My Potion Particles", "No Pumpkin Overlay") };

	private ModulePacks() {
	}
}
