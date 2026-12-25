package net.aeroclient.selftest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.aeroclient.AeroClient;
import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.module.setting.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AeroSelfTestAccess;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

/**
 * TEST ONLY (desktop, started with -Daero.selftest=1): checks every Aero screen's buttons fit on screens from
 * 320x240 up, opens every screen, then in a flat creative world turns every mod on and off and tries every
 * setting, and opens the in-game screens. Problems are logged as "SELFTEST PROBLEM ..." lines; "SELFTEST SHOW name"
 * lines tell a test script when to take a picture. Never part of the web game.
 */
public final class SelfTest {

	private static final int[][] SIZES = { { 320, 240 }, { 400, 240 }, { 427, 240 }, { 480, 270 }, { 583, 259 },
			{ 683, 325 }, { 683, 384 }, { 960, 540 } };
	private static final Minecraft mc = Minecraft.getMinecraft();
	private static final List<BooleanSupplier> steps = new ArrayList<>(); // each runs until it says it's done
	private static int at = 0, wait = 0, ticks = 0, problems = 0, stepTicks = 0;
	private static boolean planned = false;

	private SelfTest() {
	}

	public static void install() {
		AeroClient.EVENTS.subscribe(TickEvent.class, e -> tick());
		log("on");
	}

	static void log(String s) {
		System.out.println("SELFTEST " + s);
	}

	static void problem(String s) {
		problems++;
		System.out.println("SELFTEST PROBLEM " + s);
	}

	private static void tick() {
		ticks++;
		if (!planned) {
			if (ticks % 100 == 0) {
				log("waiting on " + (mc.currentScreen == null ? "no screen" : mc.currentScreen.getClass().getName()));
			}
			if (ticks >= 300 && ticks % 100 == 50 && !(mc.currentScreen instanceof GuiMainMenu) && mc.world == null) {
				net.aeroclient.onboarding.Onboarding.changelogSeen(); // as if "Done" was pressed on "what's new"
				mc.displayGuiScreen(new GuiMainMenu()); // past a "what's new" or welcome screen
			}
			if (ticks > 100 && mc.currentScreen instanceof GuiMainMenu) {
				planned = true;
				plan();
				log("planned " + steps.size() + " steps");
			}
			return;
		}
		if (wait > 0) {
			wait--;
			return;
		}
		if (at >= steps.size()) {
			return;
		}
		boolean done;
		try {
			done = steps.get(at).getAsBoolean();
		} catch (Throwable t) {
			problem("step " + at + " failed: " + t);
			t.printStackTrace(System.out);
			done = true;
		}
		stepTicks++;
		if (done) {
			at++;
			stepTicks = 0;
		}
	}

	private static void then(Runnable r) {
		steps.add(() -> {
			r.run();
			return true;
		});
	}

	private static void pause(int n) {
		steps.add(() -> {
			wait = n;
			return true;
		});
	}

	private static void until(String what, BooleanSupplier ok, int maxTicks) {
		steps.add(() -> {
			if (ok.getAsBoolean()) {
				return true;
			}
			if (stepTicks > maxTicks) {
				problem("waited too long for " + what);
				return true;
			}
			return false;
		});
	}

	// ---------------- what to test ----------------

	private static Map<String, Supplier<GuiScreen>> menuScreens() {
		Map<String, Supplier<GuiScreen>> m = new LinkedHashMap<>();
		GuiScreen p = new GuiMainMenu();
		m.put("Aero Settings", () -> new net.aeroclient.gui.AeroSettingsScreen(p));
		m.put("Profiles", () -> new net.aeroclient.gui.AeroProfilesScreen(p));
		m.put("Keybinds", () -> new net.aeroclient.gui.AeroKeybindsScreen(p));
		m.put("Theme Maker", () -> new net.aeroclient.gui.AeroThemeScreen(p));
		m.put("Theme Test", () -> new net.aeroclient.gui.AeroThemeTestScreen(p));
		m.put("Screenshots", () -> new net.aeroclient.gui.AeroScreenshotsScreen(p));
		m.put("Welcome Guide", () -> new net.aeroclient.gui.AeroWelcomeScreen(p));
		m.put("Credits", () -> new net.aeroclient.gui.AeroCreditsScreen(p));
		m.put("Changelog", () -> new net.aeroclient.gui.AeroChangelogScreen(p, false));
		m.put("Changelog after update", () -> new net.aeroclient.gui.AeroChangelogScreen(p, true));
		m.put("Cosmetics", () -> new net.aeroclient.gui.AeroCosmeticsScreen(p));
		m.put("Wardrobe", () -> new net.aeroclient.gui.AeroWardrobeScreen(p));
		m.put("Friends", () -> new net.aeroclient.gui.AeroFriendsScreen(p));
		m.put("Recent Servers", () -> new net.aeroclient.gui.AeroRecentServersScreen(p));
		m.put("Server Notes", () -> new net.aeroclient.gui.AeroServerNotesScreen(p, "Test Server", "test.example.com"));
		m.put("Notepad", () -> new net.aeroclient.gui.AeroNotepadScreen(p));
		m.put("Waypoints", () -> new net.aeroclient.gui.AeroWaypointsScreen(p));
		m.put("Crosshair Editor", () -> new net.aeroclient.gui.AeroCrosshairEditorScreen(p));
		m.put("Benchmark", () -> new net.aeroclient.gui.AeroBenchmarkScreen(p, false));
		m.put("Server Info", () -> new net.aeroclient.gui.AeroServerInfoScreen(p));
		m.put("Mods menu", () -> new net.aeroclient.gui.clickgui.ClickGuiScreen(p));
		m.put("Setup", () -> new net.aeroclient.gui.setup.AeroSetupScreen(p, false));
		m.put("Setup (account only)", () -> new net.aeroclient.gui.setup.AeroSetupScreen(p, true));
		m.put("Account", () -> new net.aeroclient.gui.setup.AeroAccountScreen(p));
		m.put("Log in", () -> new net.aeroclient.gui.setup.AeroLoginScreen(p, false));
		m.put("Sign up", () -> new net.aeroclient.gui.setup.AeroLoginScreen(p, true));
		m.put("Configure", () -> new net.aeroclient.gui.setup.AeroConfigureScreen(p));
		m.put("Social", () -> new net.aeroclient.social.AeroSocialScreen(p));
		m.put("Report a Bug", () -> new net.aeroclient.gui.AeroBugReportScreen(p));
		m.put("Backup reminder", () -> new net.aeroclient.world.AeroBackupPromptScreen(p, "aeroselftest", "Aero Self Test"));
		m.put("Main menu", net.aeroclient.gui.AeroMainMenu::new);
		return m;
	}

	private static Map<String, Supplier<GuiScreen>> worldScreens() {
		Map<String, Supplier<GuiScreen>> m = new LinkedHashMap<>();
		m.put("Pause menu", GuiIngameMenu::new);
		m.put("Host World", () -> new net.aeroclient.world.HostWorldScreen(new GuiIngameMenu()));
		m.put("Creative inventory", () -> new GuiContainerCreative(mc.player));
		m.put("Survival inventory", () -> new GuiInventory(mc.player));
		m.put("Chat", GuiChat::new);
		m.put("Mods menu (in game)", () -> new net.aeroclient.gui.clickgui.ClickGuiScreen(null));
		m.put("HUD editor", () -> new net.aeroclient.gui.HudEditorScreen(null));
		m.put("Waypoints (in game)", () -> new net.aeroclient.gui.AeroWaypointsScreen(null));
		m.put("Social (in game)", () -> new net.aeroclient.social.AeroSocialScreen(null));
		m.put("Aero Settings (in game)", () -> new net.aeroclient.gui.AeroSettingsScreen(new GuiIngameMenu()));
		return m;
	}

	// ---------------- the plan ----------------

	private static void plan() {
		Map<String, Supplier<GuiScreen>> menu = menuScreens();
		// 1. do the buttons fit, at every size?
		then(() -> {
			for (Map.Entry<String, Supplier<GuiScreen>> e : menu.entrySet()) {
				layout(e.getKey(), e.getValue());
			}
			log("layout checked " + menu.size() + " screens at " + SIZES.length + " sizes");
		});
		// 2. open each one for real (a picture is taken of each)
		for (Map.Entry<String, Supplier<GuiScreen>> e : menu.entrySet()) {
			show(e.getKey(), e.getValue());
		}
		then(() -> mc.displayGuiScreen(new GuiMainMenu()));
		pause(20);
		if ("menus".equals(System.getProperty("aero.selftest"))) { // (-Daero.selftest=menus: only the menus)
			then(() -> log("DONE: " + problems + " problems"));
			pause(40);
			then(() -> mc.shutdown());
			return;
		}
		// 3. a flat creative world (no sea to drown in), after starting the world worker like the Singleplayer button
		then(() -> mc.displayGuiScreen(new net.lax1dude.eaglercraft.sp.gui.GuiScreenIntegratedServerStartup(new GuiMainMenu())));
		until("the world worker", () -> net.lax1dude.eaglercraft.sp.SingleplayerServerController.isIntegratedServerWorkerStarted()
				&& !(mc.currentScreen instanceof net.lax1dude.eaglercraft.sp.gui.GuiScreenIntegratedServerStartup), 1200);
		then(() -> {
			log("making the world");
			WorldSettings ws = new WorldSettings(4242L, GameType.CREATIVE, false, false, WorldType.FLAT);
			ws.enableCommands();
			mc.launchIntegratedServer("aeroselftest", "Aero Self Test", ws);
		});
		until("the world", () -> mc.player != null && mc.world != null && mc.currentScreen == null, 2400);
		pause(100);
		then(() -> {
			log("in the world");
			mc.player.sendChatMessage("/time set day");
			mc.player.sendChatMessage("/summon zombie ~3 ~ ~2 {NoAI:1b,PersistenceRequired:1b}");
			mc.player.sendChatMessage("/summon cow ~-3 ~ ~2 {NoAI:1b}");
			mc.player.sendChatMessage("/summon villager ~ ~ ~4 {NoAI:1b}");
			mc.player.sendChatMessage("/summon armor_stand ~2 ~ ~-2");
			mc.player.sendChatMessage("/summon item ~1 ~1 ~1 {Item:{id:diamond_sword,Count:1b}}");
			mc.player.sendChatMessage("/give @p diamond_sword");
			mc.player.sendChatMessage("/give @p bow");
			mc.player.sendChatMessage("/give @p arrow 64");
			mc.player.sendChatMessage("/give @p golden_apple 8");
			mc.player.sendChatMessage("/give @p diamond_chestplate");
		});
		pause(60);
		show("World, mods as they are", null);
		// 4. every mod on and off, and every one of its settings tried
		List<Module> mods = AeroClient.MODULES.getModules();
		for (Module mod : mods) {
			testModule(mod);
		}
		// 5. everything on at once, looking around
		final List<Module> wasOn = new ArrayList<>();
		then(() -> {
			log("all mods on");
			for (Module mod : mods) {
				if (mod.isEnabled()) {
					wasOn.add(mod);
				} else {
					mod.setEnabled(true);
				}
			}
		});
		steps.add(() -> {
			mc.player.rotationYaw += 4.5F;
			return stepTicks >= 200;
		});
		show("World, all mods on", null);
		then(() -> {
			for (Module mod : mods) {
				mod.setEnabled(wasOn.contains(mod));
			}
			log("mods back as they were");
		});
		pause(40);
		// 6. the in-game screens
		Map<String, Supplier<GuiScreen>> world = worldScreens();
		then(() -> {
			for (Map.Entry<String, Supplier<GuiScreen>> e : world.entrySet()) {
				layout(e.getKey(), e.getValue());
			}
		});
		for (Map.Entry<String, Supplier<GuiScreen>> e : world.entrySet()) {
			show(e.getKey(), e.getValue());
		}
		then(() -> mc.displayGuiScreen(null));
		pause(40);
		// 7. leave the world like Save and Quit: the backup reminder, then a real backup (export + download)
		then(() -> {
			log("leaving the world");
			mc.world.sendQuittingDisconnectingPacket();
			mc.loadWorld((net.minecraft.client.multiplayer.WorldClient) null);
			mc.shutdownIntegratedServer(net.aeroclient.world.WorldBackup.afterQuit(new GuiMainMenu()));
		});
		until("the backup reminder", () -> mc.currentScreen instanceof net.aeroclient.world.AeroBackupPromptScreen, 1200);
		pause(20);
		then(() -> log("SHOW Backup reminder after leaving"));
		pause(16);
		then(() -> net.aeroclient.world.WorldBackup.download(new GuiMainMenu(), "aeroselftest", "Aero Self Test"));
		until("the backup", () -> mc.currentScreen instanceof GuiMainMenu, 2400);
		pause(10);
		then(() -> {
			log("SHOW Backup done");
			if (net.aeroclient.world.WorldBackup.lastBackup("aeroselftest") <= 0L) {
				problem("the backup wasn't saved");
			}
		});
		pause(16);
		then(() -> {
			net.aeroclient.config.ConfigManager.markDirty();
			log("DONE: " + problems + " problems");
		});
		pause(60);
		then(() -> mc.shutdown());
	}

	private static void show(String name, Supplier<GuiScreen> make) {
		then(() -> {
			mc.displayGuiScreen(make == null ? null : make.get());
		});
		pause(14);
		then(() -> log("SHOW " + name));
		pause(16); // time for the picture
	}

	private static void testModule(Module mod) {
		final boolean[] was = new boolean[1];
		then(() -> {
			was[0] = mod.isEnabled();
			log("MOD " + mod.getName());
			mod.setEnabled(true);
		});
		pause(6);
		for (Setting<?> s : mod.getSettings()) {
			if (s instanceof BooleanSetting) {
				BooleanSetting b = (BooleanSetting) s;
				then(() -> b.set(!b.get()));
				pause(3);
				then(() -> b.set(!b.get()));
			} else if (s instanceof ModeSetting) {
				ModeSetting ms = (ModeSetting) s;
				final String[] old = new String[1];
				then(() -> old[0] = ms.get());
				for (String mode : ms.getModes()) {
					then(() -> ms.set(mode));
					pause(3);
				}
				then(() -> ms.set(old[0]));
			} else if (s instanceof NumberSetting) {
				NumberSetting ns = (NumberSetting) s;
				final Double[] old = new Double[1];
				then(() -> {
					old[0] = ns.get();
					ns.set(ns.getMin());
				});
				pause(3);
				then(() -> ns.set(ns.getMax()));
				pause(3);
				then(() -> ns.set(old[0]));
			}
		}
		pause(3);
		then(() -> mod.setEnabled(was[0]));
		pause(2);
	}

	/** Builds the screen at each size and checks its buttons are on the screen and don't cover each other. */
	private static void layout(String name, Supplier<GuiScreen> make) {
		for (int[] size : SIZES) {
			int w = size[0], h = size[1];
			GuiScreen s;
			try {
				s = make.get();
				s.setWorldAndResolution(mc, w, h);
			} catch (Throwable t) {
				problem(name + " at " + w + "x" + h + " failed to open: " + t);
				t.printStackTrace(System.out);
				continue;
			}
			List<GuiButton> bs = new ArrayList<>(AeroSelfTestAccess.buttons(s));
			for (GuiButton b : bs) {
				if (!b.visible) {
					continue;
				}
				int bh = AeroSelfTestAccess.height(b);
				if (b.xPosition < 0 || b.yPosition < 0 || b.xPosition + b.width > w || b.yPosition + bh > h) {
					problem(name + " at " + w + "x" + h + ": button \"" + b.displayString + "\" goes off the screen (x "
							+ b.xPosition + ", y " + b.yPosition + ", " + b.width + "x" + bh + ")");
				}
			}
			for (int i = 0; i < bs.size(); i++) {
				GuiButton a = bs.get(i);
				if (!a.visible) {
					continue;
				}
				for (int j = i + 1; j < bs.size(); j++) {
					GuiButton b = bs.get(j);
					if (!b.visible) {
						continue;
					}
					int ox = Math.min(a.xPosition + a.width, b.xPosition + b.width) - Math.max(a.xPosition, b.xPosition);
					int oy = Math.min(a.yPosition + AeroSelfTestAccess.height(a), b.yPosition + AeroSelfTestAccess.height(b))
							- Math.max(a.yPosition, b.yPosition);
					if (ox > 0 && oy > 0) {
						problem(name + " at " + w + "x" + h + ": buttons \"" + a.displayString + "\" and \"" + b.displayString
								+ "\" cover each other");
					}
				}
			}
			try {
				s.onGuiClosed();
			} catch (Throwable t) {
				// (closing a screen that was never shown)
			}
		}
	}
}
