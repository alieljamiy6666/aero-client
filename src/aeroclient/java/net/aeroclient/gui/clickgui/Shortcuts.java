package net.aeroclient.gui.clickgui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.aeroclient.gui.AeroBenchmarkScreen;
import net.aeroclient.gui.AeroChangelogScreen;
import net.aeroclient.gui.AeroCosmeticsScreen;
import net.aeroclient.gui.AeroCreditsScreen;
import net.aeroclient.gui.AeroCrosshairEditorScreen;
import net.aeroclient.gui.AeroFriendsScreen;
import net.aeroclient.gui.AeroKeybindsScreen;
import net.aeroclient.gui.AeroNotepadScreen;
import net.aeroclient.gui.AeroProfilesScreen;
import net.aeroclient.gui.AeroScreenshotsScreen;
import net.aeroclient.gui.AeroSettingsScreen;
import net.aeroclient.gui.AeroThemeScreen;
import net.aeroclient.gui.AeroWardrobeScreen;
import net.aeroclient.gui.AeroWaypointsScreen;
import net.aeroclient.gui.HudEditorScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiVideoSettings;

/**
 * "Search everything": besides modules and their settings, the search box
 * finds Aero Client's screens, like the Wardrobe or the Theme Maker, and
 * shows them as buttons above the results.
 */
final class Shortcuts {

	/** A screen the search can open. */
	static final class Shortcut {
		final String name;
		private final String[] words;
		private final Function<GuiScreen, GuiScreen> screen;

		Shortcut(String name, Function<GuiScreen, GuiScreen> screen, String... words) {
			this.name = name;
			this.screen = screen;
			this.words = words;
		}

		boolean matches(String q) {
			if (this.name.toLowerCase().contains(q)) {
				return true;
			}
			if (q.length() < 3) {
				return false; // short words only match names, so "a" doesn't list everything
			}
			for (String w : this.words) {
				if (w.startsWith(q) || (q.length() >= 4 && w.contains(q))) {
					return true;
				}
			}
			return false;
		}

		void open(GuiScreen parent) {
			Minecraft.getMinecraft().displayGuiScreen(this.screen.apply(parent));
		}
	}

	private static final Shortcut[] ALL = {
			new Shortcut("Theme Maker", AeroThemeScreen::new, "theme", "light", "dark", "colors", "colours", "accent",
					"tint", "mode"),
			new Shortcut("Crosshair Editor", AeroCrosshairEditorScreen::new, "crosshair", "pixel", "draw", "aim"),
			new Shortcut("Wardrobe", AeroWardrobeScreen::new, "cosmetics", "hats", "wings", "pets", "trails",
					"capes", "outfit"),
			new Shortcut("Cape Gallery", AeroCosmeticsScreen::new, "capes", "cloak"),
			new Shortcut("HUD Editor", p -> new HudEditorScreen(p), "hud", "move", "layout", "drag", "position"),
			new Shortcut("Profiles", AeroProfilesScreen::new, "profile", "auto", "import", "export", "share"),
			new Shortcut("Keybinds", AeroKeybindsScreen::new, "keys", "keybinds", "hotkeys", "clash"),
			new Shortcut("Client Settings", AeroSettingsScreen::new, "settings", "options", "rounded", "background",
					"low-end", "preset"),
			new Shortcut("FPS Benchmark", p -> new AeroBenchmarkScreen(p, false), "fps", "benchmark", "lag", "speed",
					"performance"),
			new Shortcut("Waypoints", AeroWaypointsScreen::new, "waypoint", "places", "home"),
			new Shortcut("Notepad", AeroNotepadScreen::new, "notes", "write"),
			new Shortcut("Aero Social", net.aeroclient.social.AeroSocialScreen::new, "social", "friends", "chat", "call",
					"message", "group", "voice", "screen share", "party"),
			new Shortcut("Name Tag Friends", AeroFriendsScreen::new, "friends", "buddies", "nametag"),
			new Shortcut("Screenshots", AeroScreenshotsScreen::new, "screenshot", "gallery", "pictures", "photos"),
			new Shortcut("What's New", p -> new AeroChangelogScreen(p, false), "changelog", "new", "update", "version"),
			new Shortcut("Credits", AeroCreditsScreen::new, "credits", "thanks", "peytonplayz"),
			new Shortcut("Video Settings", p -> new GuiVideoSettings(p, Minecraft.getMinecraft().gameSettings),
					"video", "graphics", "render distance", "gui scale", "brightness"),
			new Shortcut("Controls", p -> new GuiControls(p, Minecraft.getMinecraft().gameSettings), "controls",
					"mouse", "sensitivity") };

	private Shortcuts() {
	}

	/** The screens matching a search (lower case), best first. */
	static List<Shortcut> find(String q) {
		List<Shortcut> found = new ArrayList<>();
		for (Shortcut s : ALL) {
			if (s.name.toLowerCase().startsWith(q)) {
				found.add(s);
			}
		}
		for (Shortcut s : ALL) {
			if (!found.contains(s) && s.matches(q)) {
				found.add(s);
			}
		}
		return found;
	}
}
