package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.then;
import static net.aeroclient.selftest.SelfTest.until;

import net.aeroclient.vr.VR;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;

/**
 * TEST ONLY: VR in a normal world with hills, trees and caves (-Daero.selftest=vrworld), with villagers all
 * around. Near things must hide far things in VR (a gold wall in front of a diamond wall: you see gold), or caves
 * and mobs show through the ground (the x-ray look a Quest 3S showed in 4.4.0). Also: closing the pause menu in VR
 * doesn't open it again by itself. Pictures of the same views with and without the headset.
 */
final class VRWorldTest {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static final int[] YAWS = { 0, 90, 180, 270 };

	private VRWorldTest() {
	}

	private static String hex(int c) {
		return String.format("#%06x", c);
	}

	/** Gold-ish: a lot more red than blue. Diamond-ish: a lot more blue than red. */
	private static boolean gold(int c) {
		int r = c >> 16 & 255, b = c & 255;
		return r > b + 60;
	}

	static void plan() {
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/time set 6000");
			mc.player.sendChatMessage("/weather clear");
			mc.gameSettings.renderDistanceChunks = 6;
			mc.renderGlobal.loadRenderers();
			mc.player.rotationPitch = 0;
		});
		pause(40);
		then(() -> {
			double x = mc.player.posX, z = mc.player.posZ;
			for (int i = 0; i < 12; i++) { // villagers all around you
				double a = Math.PI * 2 * i / 12;
				mc.player.sendChatMessage(String.format(java.util.Locale.ROOT,
						"/summon villager %.1f ~ %.1f {NoAI:1b,PersistenceRequired:1b}", x + Math.sin(a) * 7, z + Math.cos(a) * 7));
			}
			mc.player.sendChatMessage("/tp @p ~ ~1 ~");
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
		});
		pause(400); // (the world around gets built)
		// ---------------- without the headset: each way ----------------
		for (int k = 0; k < 4; k++) {
			final int i = k;
			then(() -> {
				mc.player.rotationYaw = mc.player.prevRotationYaw = YAWS[i];
				mc.player.rotationPitch = mc.player.prevRotationPitch = 10.0F;
			});
			pause(30);
			then(() -> log("SHOW vrworld screen " + YAWS[i]));
			pause(16);
		}
		// ---------------- with the headset: the same views ----------------
		then(() -> {
			AeroExtras.testVR = true;
			AeroExtras.testHeadYaw = 0;
			AeroExtras.testHeadPitch = 0;
			AeroExtras.testHeadX = AeroExtras.testHeadZ = 0;
			AeroExtras.testHeadY = 1.6F;
			for (int h = 0; h < 2; h++) {
				AeroExtras.testHandY[h] = -0.6F; // (hands down by your sides: out of the pictures)
			}
			mc.player.rotationYaw = mc.player.prevRotationYaw = 0.0F;
			mc.player.rotationPitch = 0.0F;
			VR.askToEnter();
		});
		until("VR to start", VR::on, 200);
		pause(40);
		for (int k = 0; k < 4; k++) {
			final int i = k;
			then(() -> {
				AeroExtras.testHeadYaw = -YAWS[i]; // (the headset turns the other way round from the game)
				AeroExtras.testHeadPitch = -10.0F;
			});
			pause(40);
			then(() -> log("SHOW vrworld VR " + YAWS[i]));
			pause(16);
		}
		// ---------------- near things hide far things ----------------
		then(() -> {
			AeroExtras.testHeadYaw = 0;
			AeroExtras.testHeadPitch = 0;
			mc.player.sendChatMessage("/fill ~-3 ~-1 ~3 ~3 ~4 ~3 gold_block"); // (3 blocks ahead: south is +Z)
			mc.player.sendChatMessage("/fill ~-5 ~-1 ~7 ~5 ~6 ~7 diamond_block"); // (7 blocks ahead, bigger)
		});
		pause(40);
		then(() -> {
			int c0 = AeroExtras.testCenterColor[0], c1 = AeroExtras.testCenterColor[1];
			log("vrworld middle of the view: " + hex(c0) + " " + hex(c1));
			log("SHOW vrworld VR gold wall in front of diamond");
			if (gold(c0) && gold(c1)) {
				log("vrworld check: the near gold wall hides the far diamond wall = yes");
			} else {
				problem("VR shows the far wall through the near one (x-ray): " + hex(c0) + " " + hex(c1));
			}
		});
		pause(16);
		then(() -> {
			mc.player.sendChatMessage("/fill ~-3 ~-1 ~3 ~3 ~4 ~3 air");
			mc.player.sendChatMessage("/fill ~-5 ~-1 ~7 ~5 ~6 ~7 air");
		});
		pause(20);
		// ---------------- the pause menu stays closed ----------------
		then(() -> mc.displayInGameMenu());
		pause(10);
		then(() -> mc.displayGuiScreen(null));
		pause(80);
		then(() -> {
			if (mc.currentScreen != null) {
				problem("the pause menu opened again by itself (" + mc.currentScreen.getClass().getSimpleName() + ")");
			} else {
				log("vrworld check: the pause menu stays closed = yes");
			}
		});
		then(() -> AeroExtras.vrExit());
		until("VR to end", () -> !VR.on(), 60);
		then(() -> {
			AeroExtras.testVR = false;
			log("DONE: " + SelfTest.problems + " problems");
		});
		pause(20);
		then(() -> mc.shutdown());
	}
}
