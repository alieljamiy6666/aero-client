package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.then;

import com.mojang.authlib.GameProfile;

import net.aeroclient.AeroClient;
import net.aeroclient.input.AeroTouchLayoutScreen;
import net.aeroclient.input.TouchControls;
import net.aeroclient.input.TouchInput;
import net.aeroclient.module.Module;
import net.aeroclient.social.ProximityVoice;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;

/** TEST ONLY: 4.2.0, the touch button layout editor and proximity voice (-Daero.selftest=v42). */
final class V42Test {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static final int JUMP = 0, BOB_ID = -777777;
	private static float jumpR, startY;
	private static double startX, startZ;
	private static String saved;
	private static EntityOtherPlayerMP bob;

	private V42Test() {
	}

	private static void expect(String what, boolean ok) {
		log("v42 check: " + what + " = " + (ok ? "yes" : "NO"));
		if (!ok) {
			problem(what);
		}
	}

	private static void touch(int type, int id, float gx, float gy) {
		float k = mc.displayWidth / (float) mc.scaledResolution.getScaledWidth();
		AeroExtras.testTouch(type, id, Math.round(gx * k), Math.round(gy * k));
	}

	private static float sw() {
		return mc.scaledResolution.getScaledWidth();
	}

	private static float sh() {
		return mc.scaledResolution.getScaledHeight();
	}

	private static AeroTouchLayoutScreen editor() {
		return (AeroTouchLayoutScreen) mc.currentScreen;
	}

	static void plan() {
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/time set 1000");
			mc.player.sendChatMessage("/fill ~-8 ~ ~-8 ~8 ~5 ~8 air");
			Module hb = AeroClient.MODULES.getModule("AeroHitbox");
			if (hb != null) {
				hb.setEnabled(false);
			}
			TouchInput.testStart();
			TouchControls.resetLayout();
		});
		pause(30);
		// ---------------- the layout editor ----------------
		then(() -> {
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
			jumpR = TouchControls.part(JUMP)[2];
			mc.displayGuiScreen(new AeroTouchLayoutScreen(null));
		});
		pause(10);
		then(() -> log("SHOW Edit Button Layout"));
		pause(10);
		then(() -> {
			editor().testDrag(JUMP, sw() * 0.62F, sh() * 0.62F); // jump to the middle-right...
			editor().testSize(JUMP, 1.5F); // ...and bigger
			editor().testDrag(TouchControls.STICK_PART, sw() * 0.8F, sh() * 0.72F); // the stick to the right side
		});
		pause(6);
		then(() -> {
			float[] j = TouchControls.part(JUMP);
			log("jump now at " + Math.round(j[0]) + ", " + Math.round(j[1]) + " size " + Math.round(j[2]) + " (was " + Math.round(jumpR) + ")");
			expect("a button moves where it's dragged", Math.abs(j[0] - sw() * 0.62F) < 2 && Math.abs(j[1] - sh() * 0.62F) < 2);
			expect("a button gets bigger", Math.abs(j[2] - jumpR * 1.5F) < 0.6F);
			log("SHOW Edit Button Layout: Jump moved and bigger, stick on the right");
		});
		pause(10);
		then(() -> {
			saved = TouchControls.layoutText();
			Module tc = AeroClient.MODULES.getModule("Touch Controls");
			String inSettings = tc == null ? null : String.valueOf(tc.getSetting("Touch Layout").get());
			log("saved layout: " + saved);
			expect("the layout is saved in Touch Controls", saved.length() > 0 && saved.equals(inSettings));
			TouchControls.resetLayout();
			TouchControls.setLayoutText(saved); // (read back, like after a restart)
			expect("the saved layout reads back the same", saved.equals(TouchControls.layoutText()));
			TouchControls.setLayoutText("3:2,0.5,1;x:1;9:0.5,0.5,9"); // (nonsense is skipped)
			expect("a broken layout is skipped", TouchControls.layoutText().isEmpty());
			TouchControls.setLayoutText(saved);
			mc.displayGuiScreen(null);
		});
		pause(10);
		// the moved Jump button works where it is now
		then(() -> {
			startY = (float) mc.player.posY;
			float[] j = TouchControls.part(JUMP);
			touch(0, 3, j[0], j[1]);
		});
		pause(3);
		then(() -> {
			expect("the moved Jump button jumps", mc.player.motionY > 0 || !mc.player.onGround);
			float[] j = TouchControls.part(JUMP);
			touch(2, 3, j[0], j[1]);
		});
		pause(20);
		// the stick works on the right side now
		then(() -> {
			mc.player.rotationYaw = 0.0F;
			mc.player.rotationPitch = 0.0F;
			startX = mc.player.posX;
			startZ = mc.player.posZ;
			touch(0, 1, sw() * 0.6F, sh() * 0.36F); // (a free spot on the right side)
			touch(1, 1, sw() * 0.6F, sh() * 0.36F - 40);
		});
		pause(24);
		then(() -> log("SHOW Touch controls: your own layout"));
		pause(6);
		then(() -> {
			touch(2, 1, sw() * 0.6F, sh() * 0.36F - 40);
			double moved = Math.sqrt(Math.pow(mc.player.posX - startX, 2) + Math.pow(mc.player.posZ - startZ, 2));
			log("walked " + Math.round(moved * 10) / 10.0 + " blocks with the stick on the right");
			expect("the stick works on the side it was moved to", moved > 1.0);
			TouchControls.resetLayout();
			Module tc = AeroClient.MODULES.getModule("Touch Controls");
			if (tc instanceof net.aeroclient.input.TouchControlsModule) {
				((net.aeroclient.input.TouchControlsModule) tc).saveLayout();
			}
			expect("Reset All puts every button back", TouchControls.layoutText().isEmpty()
					&& Math.abs(TouchControls.part(JUMP)[2] - jumpR) < 0.1F);
		});
		// ---------------- proximity voice ----------------
		then(() -> {
			float[] near = ProximityVoice.mix(2, 0, 0, 2, 32, true), mid = ProximityVoice.mix(18, 0, -18, 0, 32, true),
					farAway = ProximityVoice.mix(40, 0, 0, 40, 32, true);
			log("voice at 2 blocks " + near[0] + ", at 18 blocks to the west " + mid[0] + " pan " + mid[1] + ", at 40 blocks " + farAway[0]);
			expect("close friends are heard fully", near[0] > 0.99F);
			expect("voices get quieter farther away", mid[0] > 0.2F && mid[0] < 0.3F);
			expect("past the hearing distance they're silent", farAway[0] == 0.0F);
			expect("facing south, a friend to the west is on your right", mid[1] > 0.5F);
			String code = ProximityVoice.worldCode();
			log("world code: " + code);
			expect("the world gets a code (never an address)", !"-".equals(code) && code.matches("[0-9a-f]{1,8}"));
			// a party friend ("bobfriend") whose player is "Bob", 10 blocks away
			bob = new EntityOtherPlayerMP(mc.world, new GameProfile(net.lax1dude.eaglercraft.EaglercraftUUID.nameUUIDFromBytes(
					"OfflinePlayer:Bob".getBytes(java.nio.charset.StandardCharsets.UTF_8)), "Bob"));
			bob.setPositionAndRotation(mc.player.posX + 10, mc.player.posY, mc.player.posZ, 0, 0);
			mc.world.addEntityToWorld(BOB_ID, bob);
			expect("a voice line is kept out of the chat", ProximityVoice.testHandle("bobfriend", "[Game] voice Bob " + code));
		});
		pause(2);
		then(() -> {
			String code = ProximityVoice.worldCode();
			float v10 = ProximityVoice.volumeFor("bobfriend", true, code)[0];
			log("Bob 10 blocks away: volume " + v10);
			expect("a friend 10 blocks away is a bit quieter", v10 > 0.5F && v10 < 0.75F);
			expect("with Proximity Voice off, they're heard normally", ProximityVoice.volumeFor("bobfriend", false, code)[0] == 1.0F);
			ProximityVoice.testHandle("bobfriend", "[Game] voice Bob 0000beef");
			expect("a friend in another world is heard normally", ProximityVoice.volumeFor("bobfriend", true, code)[0] == 1.0F);
			ProximityVoice.testHandle("bobfriend", "[Game] voice Bob " + code);
			bob.setPositionAndRotation(mc.player.posX + 60, mc.player.posY, mc.player.posZ, 0, 0);
			expect("a friend 60 blocks away is silent", ProximityVoice.volumeFor("bobfriend", true, code)[0] == 0.0F);
			mc.world.removeEntityFromWorld(BOB_ID);
			expect("a friend in your world but out of sight is silent", ProximityVoice.volumeFor("bobfriend", true, code)[0] == 0.0F);
			expect("someone who never said where they are is heard normally",
					ProximityVoice.volumeFor("olderclient", true, code)[0] == 1.0F);
		});
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}
}
