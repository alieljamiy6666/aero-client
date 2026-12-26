package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.then;

import net.aeroclient.AeroClient;
import net.aeroclient.input.TouchControls;
import net.aeroclient.input.TouchInput;
import net.aeroclient.module.Module;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.util.math.BlockPos;

/**
 * TEST ONLY (-Daero.selftest=phone, best with -Daero.phone=...): playing on a phone with touch only, everywhere:
 * every touch button, the inventory and chests (and closing them), chat with the phone keyboard, the pause menu,
 * options, the Aero menu, leaving the world, singleplayer and multiplayer menus. A picture of each.
 */
final class PhoneTest {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static int fingers = 20;
	private static BlockPos chest, table, furnace;
	private static double startY;
	private static float[] chips;
	private static int holdFinger, hitsBefore;
	private static float healthBefore;
	private static long holdStart;
	private static net.minecraft.util.math.BlockPos holdBlock;

	/** The test zombie's health (0 if there isn't one). */
	private static float zombieHealth() {
		for (net.minecraft.entity.Entity e : mc.world.loadedEntityList) {
			if (e instanceof net.minecraft.entity.monster.EntityZombie) {
				return ((net.minecraft.entity.monster.EntityZombie) e).getHealth();
			}
		}
		return 0.0F;
	}

	private PhoneTest() {
	}

	private static void expect(String what, boolean ok) {
		log("phone check: " + what + " = " + (ok ? "yes" : "NO"));
		if (!ok) {
			problem(what);
		}
	}

	private static float sw() {
		return mc.scaledResolution.getScaledWidth();
	}

	private static float sh() {
		return mc.scaledResolution.getScaledHeight();
	}

	private static void touch(int type, int id, float gx, float gy) {
		float k = mc.displayWidth / (float) mc.scaledResolution.getScaledWidth();
		AeroExtras.testTouch(type, id, Math.round(gx * k), Math.round(gy * k));
	}

	/** The touch button this box sits under, or null. */
	private static String underButton(float x, float y, float ww, float hh) {
		for (int b = 0; b < TouchControls.PARTS - 1; b++) {
			float[] p = TouchControls.part(b);
			float cx = Math.max(x, Math.min(p[0], x + ww)), cy = Math.max(y, Math.min(p[1], y + hh));
			if ((cx - p[0]) * (cx - p[0]) + (cy - p[1]) * (cy - p[1]) < p[2] * p[2] * 0.8F) {
				return TouchControls.partName(b);
			}
		}
		return null;
	}

	/** A quick tap (down and up in the same moment, like a fast finger). */
	private static void tap(float gx, float gy) {
		int id = fingers++;
		touch(0, id, gx, gy);
		touch(2, id, gx, gy);
	}

	private static void tapButton(String name) {
		float[] b = TouchControls.buttonAt(name);
		if (b == null) {
			problem("no touch button " + name);
			return;
		}
		tap(b[0], b[1]);
	}

	/** Taps a menu button by its id (on whatever screen is open). */
	private static void tapMenu(int id) {
		for (GuiButton b : net.minecraft.client.gui.AeroSelfTestAccess.buttons(mc.currentScreen)) {
			if (b.id == id && b.visible) {
				tap(b.xPosition + b.width / 2.0F, b.yPosition + 10);
				return;
			}
		}
		problem("no button " + id + " on " + (mc.currentScreen == null ? "no screen" : mc.currentScreen.getClass().getSimpleName()));
	}

	private static void tapClose() {
		float[] c = TouchControls.closeSpot();
		if (c[2] <= 0) {
			problem("no close X on " + (mc.currentScreen == null ? "no screen" : mc.currentScreen.getClass().getSimpleName()));
			return;
		}
		tap(c[0], c[1]);
	}

	private static void lookAt(BlockPos p) {
		double dx = p.getX() + 0.5 - mc.player.posX, dy = p.getY() + 0.5 - (mc.player.posY + mc.player.getEyeHeight()),
				dz = p.getZ() + 0.5 - mc.player.posZ;
		mc.player.rotationYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		mc.player.rotationPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
	}

	/** Opens a block's screen with the Use button, takes a picture, then closes it with the X. */
	private static void openAndClose(String what, java.util.function.Supplier<BlockPos> where) {
		then(() -> {
			lookAt(where.get());
		});
		pause(4);
		then(() -> tapButton("Use"));
		pause(12);
		then(() -> {
			expect(what + " opens with the Use button", mc.currentScreen instanceof GuiContainer);
			log("SHOW Phone: " + what);
		});
		pause(10);
		then(() -> tapClose());
		pause(8);
		then(() -> expect(what + " closes with the X", mc.currentScreen == null));
	}

	static void plan() {
		then(() -> {
			if (!TouchInput.touchMode()) {
				TouchInput.testStart();
			}
			mc.displayGuiScreen(null);
		});
		pause(10);
		then(() -> {
			mc.player.sendChatMessage("/gamemode survival");
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/time set 1000");
			mc.player.sendChatMessage("/weather clear");
			mc.player.sendChatMessage("/fill ~-6 ~ ~-6 ~6 ~5 ~6 air");
			mc.player.sendChatMessage("/effect @p instant_health 1 5");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.0 diamond_pickaxe");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.1 stone 32");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.2 bread 8");
			Module hb = AeroClient.MODULES.getModule("AeroHitbox");
			if (hb != null) {
				hb.setEnabled(false);
			}
			mc.player.rotationYaw = 0;
			mc.player.rotationPitch = 0;
			BlockPos me = new BlockPos(mc.player);
			chest = me.add(2, 0, 2);
			table = me.add(0, 0, 3);
			furnace = me.add(-2, 0, 2);
			mc.player.sendChatMessage("/setblock " + chest.getX() + " " + chest.getY() + " " + chest.getZ() + " chest");
			mc.player.sendChatMessage("/setblock " + table.getX() + " " + table.getY() + " " + table.getZ() + " crafting_table");
			mc.player.sendChatMessage("/setblock " + furnace.getX() + " " + furnace.getY() + " " + furnace.getZ() + " furnace");
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
		});
		pause(40);
		then(() -> {
			expect("touch mode is on", TouchInput.touchMode());
			expect("the touch buttons show", TouchControls.showing());
			log("SHOW Phone: playing");
		});
		pause(10);
		// a quick tap on Jump jumps (it didn't: the tap came and went before the game looked)
		then(() -> {
			startY = mc.player.posY;
			tapButton("Jump");
		});
		pause(4);
		then(() -> expect("a quick tap on Jump jumps", mc.player.posY > startY + 0.2 || mc.player.motionY > 0));
		pause(20);
		// the hotbar, sneak, the camera view
		then(() -> tap(sw() / 2 - 91 + 2 * 20 + 10, sh() - 10)); // slot 3
		pause(4);
		pause(10);
		then(() -> {
			expect("tapping the hotbar picks a slot", mc.player.inventory.currentItem == 2);
			// info panels (like Held Item Info, "Bread x8") slide out from under the buttons
			float w = mc.scaledResolution.getScaledWidth(), h = mc.scaledResolution.getScaledHeight();
			String under = "";
			for (net.aeroclient.module.Module m : net.aeroclient.AeroClient.MODULES.getModules()) {
				if (!(m instanceof net.aeroclient.hud.HudModule) || !m.isEnabled()) {
					continue;
				}
				net.aeroclient.hud.HudModule hm = (net.aeroclient.hud.HudModule) m;
				if (!hm.isAutoArranged() || hm.getWidth() < 2 || !hm.showsAnything()) {
					continue;
				}
				log("panel " + m.getName() + " at " + Math.round(hm.getX(w)) + "," + Math.round(hm.getY(h)) + " size " + Math.round(hm.getWidth()) + "x"
						+ Math.round(hm.getHeight()));
				String b = underButton(hm.getX(w), hm.getY(h), hm.getWidth(), hm.getHeight());
				if (b != null) {
					under += m.getName() + " under " + b + "; ";
				}
			}
			if (net.minecraft.client.gui.GuiOverlayDebug.statsShownRecently()) { // Eaglercraft's "TPS: 20/20" in the corner
				float[] a = net.minecraft.client.gui.GuiOverlayDebug.statsArea();
				String b = underButton(a[0], a[1], a[2], a[3]);
				log("TPS text at " + Math.round(a[0]) + "," + Math.round(a[1]) + " size " + Math.round(a[2]) + "x" + Math.round(a[3]));
				if (b != null) {
					under += "the TPS text under " + b + "; ";
				}
			}
			java.util.List<float[]> cov = new java.util.ArrayList<>();
			TouchControls.coveredAreas(w, h, cov);
			StringBuilder sb = new StringBuilder();
			for (float[] r : cov) {
				sb.append(Math.round(r[0])).append(',').append(Math.round(r[1])).append(' ').append(Math.round(r[2])).append('x').append(Math.round(r[3])).append("; ");
			}
			log("covered: " + sb);
			log("panels under buttons: " + (under.isEmpty() ? "none" : under));
			expect("no info panel sits under a touch button", under.isEmpty());
			tapButton("Sneak");
		});
		pause(4);
		then(() -> {
			expect("Sneak turns on", mc.player.isSneaking());
			tapButton("Sneak");
		});
		pause(4);
		then(() -> {
			expect("and off", !mc.player.isSneaking());
			tapButton("Camera");
		});
		pause(4);
		then(() -> {
			expect("View changes the camera", mc.gameSettings.thirdPersonView == 1);
			log("SHOW Phone: third person");
		});
		pause(8);
		then(() -> {
			tapButton("Camera");
			tapButton("Camera");
		});
		pause(4);
		// the inventory: open it with Items, close it with the X
		then(() -> tapButton("Inventory"));
		pause(10);
		then(() -> {
			expect("Items opens the inventory", mc.currentScreen instanceof GuiContainer);
			expect("the inventory has a close X", TouchControls.closeSpot()[2] > 0);
			expect("no stray item tooltip (the pretend mouse moved away)", net.lax1dude.eaglercraft.Mouse.getX() < 0);
			log("SHOW Phone: inventory");
		});
		pause(10);
		then(() -> { // the search box: a tap brings up the phone keyboard
			int[] box = net.aeroclient.module.utility.InventorySearchModule.testBox();
			tap(box[0], box[1]);
		});
		pause(12); // (the game draws slower than it ticks here: give it a few frames)
		then(() -> {
			log("inventory search: typing=" + net.aeroclient.module.utility.InventorySearchModule.typing(mc.currentScreen));
			expect("tapping the inventory search brings up the keyboard", TouchInput.keyboardWanted() || TouchInput.wantsKeyboardNow());
		});
		pause(4);
		then(() -> tapClose());
		pause(8);
		then(() -> expect("the X closes the inventory", mc.currentScreen == null));
		// chests, crafting tables and furnaces
		openAndClose("chest", () -> chest);
		openAndClose("crafting table", () -> table);
		openAndClose("furnace", () -> furnace);
		// creative inventory
		then(() -> mc.player.sendChatMessage("/gamemode creative"));
		pause(10);
		then(() -> tapButton("Inventory"));
		pause(10);
		then(() -> {
			expect("the creative inventory opens", mc.currentScreen instanceof GuiContainer);
			log("SHOW Phone: creative inventory");
		});
		pause(10);
		then(() -> tapClose());
		pause(8);
		then(() -> expect("the X closes the creative inventory", mc.currentScreen == null));
		// chat: type on the phone keyboard and send; and close it with the X
		then(() -> tapButton("Chat"));
		pause(8);
		then(() -> {
			expect("Chat opens", mc.currentScreen instanceof GuiChat);
			expect("the phone keyboard opens for chat", TouchInput.keyboardWanted());
			AeroExtras.testType("hello from my phone");
		});
		pause(6);
		then(() -> log("SHOW Phone: chat"));
		pause(8);
		then(() -> AeroExtras.testType("\n"));
		pause(10);
		then(() -> {
			expect("Enter sends the message and closes chat", mc.currentScreen == null);
			tapButton("Chat");
		});
		pause(8);
		then(() -> {
			expect("chat has no extra X (it has Exit Chat)", TouchControls.closeSpot()[2] == 0);
			tapMenu(69); // Exit Chat
		});
		pause(8);
		then(() -> expect("Exit Chat closes chat", mc.currentScreen == null));
		// the emote wheel
		then(() -> tapButton("Emote"));
		pause(10);
		then(() -> {
			expect("Emote opens the emote wheel", mc.currentScreen instanceof net.aeroclient.emote.AeroEmoteWheelScreen);
			log("SHOW Phone: emote wheel");
		});
		pause(8);
		then(() -> tap(sw() / 2, Math.max(4, sh() / 2 - Math.max(58, Math.min(100, Math.min(sw(), sh()) * 0.33F)) * 0.9F))); // Wave, at the top
		pause(8);
		then(() -> expect("tapping an emote plays it", mc.currentScreen == null && net.aeroclient.emote.Emotes.emoteOf(mc.player) == 1));
		pause(50);
		// the Aero menu (Mods) and back with the phone's back button
		then(() -> tapButton("Aero"));
		pause(12);
		then(() -> {
			expect("Mods opens the Aero menu", mc.currentScreen != null);
			log("SHOW Phone: Aero menu");
		});
		pause(6);
		then(() -> { // drag the category chips sideways: the row scrolls and no category gets picked
			net.aeroclient.gui.clickgui.ClickGuiScreen g = (net.aeroclient.gui.clickgui.ClickGuiScreen) mc.currentScreen;
			chips = g.testChips();
			int id = fingers++;
			touch(0, id, sw() * 0.7F, chips[0]);
		});
		pause(2);
		then(() -> touch(1, fingers - 1, sw() * 0.7F - 40, chips[0]));
		pause(2);
		then(() -> touch(1, fingers - 1, sw() * 0.7F - 110, chips[0]));
		pause(2);
		then(() -> touch(2, fingers - 1, sw() * 0.7F - 110, chips[0]));
		pause(10);
		then(() -> {
			float[] after = ((net.aeroclient.gui.clickgui.ClickGuiScreen) mc.currentScreen).testChips();
			log("chips scrolled " + Math.round(chips[1]) + " -> " + Math.round(after[1]) + ", category " + (int) chips[2] + " -> " + (int) after[2]);
			expect("dragging the category row scrolls it (and picks nothing)", after[1] > chips[1] + 20 && after[2] == chips[2]);
			log("SHOW Phone: Aero menu, categories dragged");
		});
		pause(6);
		pause(10);
		then(() -> AeroExtras.testType(String.valueOf((char) 27))); // the back button / gesture
		pause(10);
		then(() -> expect("Back closes the Aero menu", mc.currentScreen == null));
		// the pause menu, options and video settings
		then(() -> tapButton("Pause"));
		pause(10);
		then(() -> {
			expect("Pause opens the pause menu", mc.currentScreen instanceof GuiIngameMenu);
			log("SHOW Phone: pause menu");
		});
		pause(10);
		then(() -> tapMenu(0)); // Options
		pause(10);
		then(() -> log("SHOW Phone: options"));
		pause(10);
		then(() -> tapMenu(101)); // Video Settings
		pause(10);
		then(() -> log("SHOW Phone: video settings"));
		pause(10);
		then(() -> AeroExtras.testType(String.valueOf((char) 27)));
		pause(6);
		then(() -> AeroExtras.testType(String.valueOf((char) 27)));
		pause(6);
		then(() -> {
			if (!(mc.currentScreen instanceof GuiIngameMenu)) {
				log("after back twice: " + (mc.currentScreen == null ? "playing" : mc.currentScreen.getClass().getSimpleName()));
			}
			if (mc.currentScreen == null) {
				tapButton("Pause");
			}
		});
		pause(10);
		then(() -> tapMenu(4)); // Back to Game
		pause(8);
		then(() -> expect("Back to Game goes back to playing", mc.currentScreen == null));
		// holding Use and Attack: they keep going while held, like holding a mouse button
		then(() -> {
			mc.player.sendChatMessage("/gamemode survival");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.4 minecraft:bow");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.5 minecraft:arrow 16");
			mc.player.sendChatMessage("/kill @e[type=!player]");
		});
		pause(15);
		then(() -> {
			mc.player.inventory.currentItem = 4;
			mc.player.rotationYaw = -90.0F; // facing +x
			mc.player.rotationPitch = -30.0F; // (up at the sky: nothing to place against)
			float[] u = TouchControls.part(2);
			holdFinger = fingers++;
			touch(0, holdFinger, u[0], u[1]); // a finger on Use, and it stays there
		});
		pause(25);
		then(() -> {
			expect("holding Use keeps drawing the bow", mc.player.isHandActive() && mc.player.getItemInUseMaxCount() >= 15);
			float[] u = TouchControls.part(2);
			touch(2, holdFinger, u[0], u[1]);
		});
		pause(6);
		then(() -> {
			expect("letting go of Use shoots (the bow isn't held any more)", !mc.player.isHandActive());
			mc.player.inventory.currentItem = 6;
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.6 minecraft:air");
			mc.player.sendChatMessage("/setblock ~2 ~1 ~ minecraft:dirt");
			holdBlock = new net.minecraft.util.math.BlockPos(Math.floor(mc.player.posX) + 2, Math.floor(mc.player.posY) + 1, Math.floor(mc.player.posZ));
			mc.player.rotationPitch = 8.0F;
		});
		pause(15);
		then(() -> {
			expect("a dirt block to break", mc.world.getBlockState(holdBlock).getBlock() == net.minecraft.init.Blocks.DIRT);
			float[] a = TouchControls.part(3);
			holdFinger = fingers++;
			touch(0, holdFinger, a[0], a[1]); // a finger on Attack, held
		});
		pause(50);
		then(() -> {
			expect("holding Attack keeps breaking the block until it breaks",
					mc.world.getBlockState(holdBlock).getBlock() == net.minecraft.init.Blocks.AIR);
			float[] a = TouchControls.part(3);
			touch(2, holdFinger, a[0], a[1]);
			mc.player.sendChatMessage("/summon zombie ~2 ~ ~ {NoAI:1b,Silent:1b,Health:200.0f,Attributes:[{Name:\"generic.maxHealth\",Base:200.0d}]}");
			mc.player.rotationPitch = 12.0F;
		});
		pause(15);
		then(() -> {
			hitsBefore = TouchControls.heldHits();
			healthBefore = zombieHealth();
			holdStart = System.currentTimeMillis();
			float[] a = TouchControls.part(3);
			holdFinger = fingers++;
			touch(0, holdFinger, a[0], a[1]);
		});
		pause(60);
		then(() -> {
			float[] a = TouchControls.part(3);
			touch(2, holdFinger, a[0], a[1]);
			long held = System.currentTimeMillis() - holdStart;
			int hits = TouchControls.heldHits() - hitsBefore;
			float lost = healthBefore - zombieHealth();
			log("held Attack on a zombie for " + held + " ms: " + hits + " more hits, it lost " + lost + " health");
			expect("holding Attack on a mob keeps hitting it", hits >= 3 && lost >= 4);
			expect("...but at most twice a second (fair, not an auto-clicker)", hits <= held / 500L + 1);
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/gamemode creative");
		});
		pause(15);
		// Host World (playing together) opens and fits, and back goes back
		then(() -> tapButton("Pause"));
		pause(10);
		then(() -> tapMenu(7)); // Host World
		pause(10);
		then(() -> {
			expect("Host World opens", mc.currentScreen instanceof net.aeroclient.world.HostWorldScreen);
			log("SHOW Phone: Host World");
		});
		pause(6);
		then(() -> AeroExtras.testType(String.valueOf((char) 27)));
		pause(8);
		then(() -> {
			expect("back leaves Host World", !(mc.currentScreen instanceof net.aeroclient.world.HostWorldScreen));
			if (mc.currentScreen != null) {
				AeroExtras.testType(String.valueOf((char) 27));
			}
		});
		pause(8);
		// leave the world to the main menu, and the singleplayer and multiplayer menus
		then(() -> {
			if (mc.currentScreen == null) {
				tapButton("Pause");
			}
		});
		pause(10);
		then(() -> tapMenu(1)); // Save and Quit to Title
		pause(80);
		then(() -> {
			expect("leaving the world goes to the main menu", mc.world == null && mc.currentScreen != null);
			log("SHOW Phone: main menu");
		});
		pause(10);
		then(() -> mc.displayGuiScreen(new net.minecraft.client.gui.GuiWorldSelection(new GuiMainMenu())));
		pause(15);
		then(() -> log("SHOW Phone: singleplayer worlds"));
		pause(10);
		then(() -> mc.displayGuiScreen(new net.minecraft.client.gui.GuiCreateWorld(mc.currentScreen)));
		pause(12);
		then(() -> {
			log("SHOW Phone: create a world");
			log("create world: keyboard wanted = " + TouchInput.keyboardWanted());
		});
		pause(10);
		then(() -> mc.displayGuiScreen(new net.minecraft.client.gui.GuiMultiplayer(new GuiMainMenu())));
		pause(15);
		then(() -> log("SHOW Phone: multiplayer servers"));
		pause(10);
		then(() -> tapMenu(3)); // Add Server
		pause(10);
		then(() -> {
			GuiScreen s = mc.currentScreen;
			expect("Add Server opens", s != null && s.getClass().getSimpleName().contains("AddServer"));
			log("SHOW Phone: add a server");
		});
		pause(10);
		then(() -> AeroExtras.testType(String.valueOf((char) 27)));
		pause(10);
		then(() -> tapMenu(4)); // Direct Connect
		pause(10);
		then(() -> log("SHOW Phone: direct connect"));
		pause(10);
		then(() -> mc.displayGuiScreen(new GuiMainMenu()));
		pause(10);
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}
}
