package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.then;

import net.aeroclient.AeroClient;
import net.aeroclient.gui.AeroItemGuideScreen;
import net.aeroclient.module.utility.ItemListModule;
import net.aeroclient.sound.AmbienceModule;
import net.aeroclient.sound.SoundPhysicsModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AeroScreenInput;
import net.minecraft.client.gui.inventory.GuiInventory;

/** TEST ONLY: 4.4.0 (-Daero.selftest=v44): Sound Physics (echo and muffling), the Item List, and Ambience. */
final class V44Test {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static int allItems;
	private static double x, y, z;

	private V44Test() {
	}

	private static void expect(String what, boolean ok) {
		log("v44 check: " + what + " = " + (ok ? "yes" : "NO"));
		if (!ok) {
			problem(what);
		}
	}

	static void plan() {
		then(() -> {
			mc.player.sendChatMessage("/gamemode survival");
			mc.player.sendChatMessage("/time set 1000");
			mc.player.sendChatMessage("/weather clear");
			mc.player.sendChatMessage("/fill ~-12 ~ ~-12 ~12 ~12 ~12 air");
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
		});
		pause(30);

		// ---------------- Sound Physics ----------------
		then(() -> {
			x = mc.player.posX;
			y = mc.player.posY;
			z = mc.player.posZ;
			float open = SoundPhysicsModule.testRoom();
			float clear = SoundPhysicsModule.testOcclusion((float) x + 6, (float) y + 1.6F, (float) z);
			log("v44 outside: echo " + open + ", muffle " + clear);
			expect("no echo out in the open", open < 0.08F);
			expect("a sound in the open isn't muffled", clear < 0.05F);
			// a stone room around you, with a wall between you and a spot 6 blocks east
			int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
			mc.player.sendChatMessage("/fill " + (bx - 8) + " " + (by - 1) + " " + (bz - 8) + " " + (bx + 8) + " " + (by + 9) + " " + (bz + 8) + " stone 0 hollow");
			mc.player.sendChatMessage("/fill " + (bx + 3) + " " + by + " " + (bz - 7) + " " + (bx + 3) + " " + (by + 8) + " " + (bz + 7) + " stone");
		});
		pause(30);
		then(() -> {
			float room = SoundPhysicsModule.testRoom();
			float behind = SoundPhysicsModule.testOcclusion((float) x + 6, (float) y + 1.6F, (float) z);
			float sameRoom = SoundPhysicsModule.testOcclusion((float) x - 5, (float) y + 1.6F, (float) z);
			log("v44 in a stone room: echo " + room + ", behind a wall " + behind + ", same room " + sameRoom);
			expect("a closed room echoes", room > 0.1F);
			expect("a sound behind a wall is muffled", behind > 0.3F);
			expect("a sound in the same room isn't", sameRoom < 0.05F);
			mc.player.sendChatMessage("/fill ~-9 ~-1 ~-9 ~9 ~10 ~9 air");
			mc.player.sendChatMessage("/fill ~-9 ~-1 ~-9 ~9 ~-1 ~9 grass");
		});
		pause(30);

		// ---------------- Item List ----------------
		then(() -> mc.displayGuiScreen(new GuiInventory(mc.player)));
		pause(12);
		then(() -> {
			int[] c = ItemListModule.testCounts();
			allItems = c[0];
			log("v44 item list: " + c[0] + " items on " + c[1] + " pages, " + c[2] + " across");
			expect("the Item List shows beside the inventory", c[2] >= 2);
			expect("it lists every item", c[0] > 500 && c[1] > 1);
		});
		then(() -> log("SHOW Item List"));
		pause(16);
		then(() -> {
			// type "diamond" in the Inventory Search box: the list follows it
			int[] box = net.aeroclient.module.utility.InventorySearchModule.testBox();
			AeroScreenInput.press(mc.currentScreen, box[0], box[1], 0);
			for (char ch : "diamond".toCharArray()) {
				AeroScreenInput.key(mc.currentScreen, ch, 0);
			}
		});
		pause(6);
		then(() -> {
			int[] c = ItemListModule.testCounts();
			log("v44 item list for diamond: " + c[0] + " items");
			expect("searching narrows the list", c[0] > 3 && c[0] < 40 && c[0] < allItems);
		});
		then(() -> log("SHOW Item List searching diamond"));
		pause(16);
		then(() -> {
			// click the first item in the list: its guide opens
			int w = mc.currentScreen.width;
			int[] c = ItemListModule.testCounts();
			int x0 = w - 4 - c[2] * 18;
			AeroScreenInput.press(mc.currentScreen, x0 + 9, 22 + 9, 0);
		});
		pause(8);
		then(() -> expect("clicking an item opens its recipe", mc.currentScreen instanceof AeroItemGuideScreen));
		then(() -> log("SHOW Item List recipe"));
		pause(16);
		then(() -> mc.displayGuiScreen(null));
		pause(6);

		// ---------------- Ambience: the wind up high ----------------
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.capabilities.isFlying = true;
			mc.player.sendPlayerAbilities();
			mc.player.sendChatMessage("/tp @p ~ 200 ~");
		});
		pause(10);
		then(() -> {
			mc.player.capabilities.isFlying = true; // (stay up there)
			mc.player.sendPlayerAbilities();
		});
		pause(50);
		then(() -> {
			AmbienceModule a = AeroClient.MODULES.getModule(AmbienceModule.class);
			float wind = a == null ? 0 : a.testWind();
			log("v44 wind at y=200: " + wind);
			expect("the wind blows up high", wind > 0.1F);
			mc.player.sendChatMessage("/tp @p " + x + " " + (y + 1) + " " + z);
			mc.player.capabilities.isFlying = false;
			mc.player.sendPlayerAbilities();
		});
		pause(40);
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}
}
