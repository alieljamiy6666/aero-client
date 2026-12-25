package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.show;
import static net.aeroclient.selftest.SelfTest.then;

import net.aeroclient.AeroClient;
import net.aeroclient.input.Controller;
import net.aeroclient.module.Module;
import net.aeroclient.replay.AeroReplayScreen;
import net.aeroclient.replay.AeroReplaysScreen;
import net.aeroclient.replay.Replay;
import net.aeroclient.replay.ReplayRecorder;
import net.aeroclient.replay.ReplayViewer;
import net.aeroclient.replay.Replays;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;

/** TEST ONLY: Batch 6 (Replays) in the self-test world. */
final class ReplayTest {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static BlockPos pillar;
	private static int savedBefore;

	private ReplayTest() {
	}

	private static void expect(String what, boolean ok) {
		log("replay check: " + what + " = " + (ok ? "yes" : "NO"));
		if (!ok) {
			problem(what);
		}
	}

	private static void press(int id) {
		try {
			for (net.minecraft.client.gui.GuiButton b : net.minecraft.client.gui.AeroSelfTestAccess.buttons(mc.currentScreen)) {
				if (b.id == id) {
					java.lang.reflect.Method m = net.minecraft.client.gui.GuiScreen.class.getDeclaredMethod("actionPerformed",
							net.minecraft.client.gui.GuiButton.class);
					m.setAccessible(true);
					m.invoke(mc.currentScreen, b);
					return;
				}
			}
			problem("no button " + id);
		} catch (Exception e) {
			problem("pressing " + id + ": " + e);
		}
	}

	static void plan() {
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/fill ~-12 ~ ~-12 ~12 ~8 ~12 air");
			mc.player.sendChatMessage("/time set 1000");
			Module hb = AeroClient.MODULES.getModule("AeroHitbox");
			if (hb != null) {
				hb.setEnabled(false);
			}
		});
		pause(30);
		then(() -> {
			mc.player.sendChatMessage("/summon cow ~4 ~ ~6");
			mc.player.sendChatMessage("/summon zombie ~-4 ~ ~8 {NoAI:1b,PersistenceRequired:1b}");
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
			mc.player.rotationYaw = 0.0F;
			mc.player.rotationPitch = 10.0F;
			savedBefore = Replays.list().size();
			// walk forward and turn with a pretend controller, so there's something to watch
			Controller.testMode = true;
			Controller.testSticks(0.0F, -0.8F, 0.25F, 0.0F);
		});
		pause(70);
		then(() -> {
			Controller.testSticks(0, 0, 0, 0);
			pillar = new BlockPos(mc.player).add(0, 0, 3);
			mc.player.sendChatMessage("/fill " + pillar.getX() + " " + pillar.getY() + " " + pillar.getZ() + " " + pillar.getX() + " "
					+ (pillar.getY() + 2) + " " + pillar.getZ() + " gold_block");
		});
		pause(30);
		then(() -> {
			Controller.testSticks(0.0F, 0.6F, -0.3F, 0.0F); // walk back a little
		});
		pause(30);
		then(() -> {
			Controller.testSticks(0, 0, 0, 0);
			Controller.testMode = false;
			expect("gold pillar placed", mc.world.getBlockState(pillar).getBlock() == Blocks.GOLD_BLOCK);
			expect("instant replay has a few seconds", ReplayRecorder.instantSeconds() >= 5);
			Replay r = ReplayRecorder.instantReplay();
			log("instant replay: " + (r == null ? "none" : r.length() + " ticks, " + r.actors.size() + " in it, " + r.blocks.size()
					+ " block changes"));
			expect("the pillar's blocks were recorded", r != null && r.blocks.size() >= 3);
			expect("you and the mobs are in it", r != null && r.actors.size() >= 3);
			if (r != null && r.self() != null) {
				int have = 0;
				for (int t = 0; t < r.length(); t++) {
					if (r.stateOf(t, r.self().id) != null) {
						have++;
					}
				}
				log("self actor " + r.self().id + " (" + r.self().name + ") in " + have + " of " + r.length() + " ticks; first: "
						+ (r.stateOf(0, r.self().id) == null ? "missing" : r.stateOf(0, r.self().id).y));
				for (Replay.Actor a : r.actors) {
					log("actor " + a.id + " " + a.name + " self " + a.self);
				}
			}
			mc.displayGuiScreen(new AeroReplayScreen(null, r, true));
		});
		pause(6);
		then(() -> {
			expect("watching", ReplayViewer.active());
			ReplayViewer.setPlaying(false);
			ReplayViewer.seek(0);
			ReplayViewer.setCamera(ReplayViewer.CAM_AROUND);
		});
		pause(10);
		then(() -> expect("at the start the pillar isn't there yet", mc.world.getBlockState(pillar).getBlock() == Blocks.AIR));
		then(() -> log("camera: " + ReplayViewer.debug()));
		then(() -> log("SHOW Replay: the start, around you"));
		pause(16);
		then(() -> {
			ReplayViewer.seek(ReplayViewer.replay().length() * 0.45);
			ReplayViewer.setCamera(ReplayViewer.CAM_YOU);
		});
		pause(10);
		then(() -> log("camera: " + ReplayViewer.debug()));
		then(() -> log("SHOW Replay: as you saw it"));
		pause(16);
		then(() -> {
			ReplayViewer.seek(ReplayViewer.replay().length() - 1);
			ReplayViewer.setCamera(ReplayViewer.CAM_FREE);
			ReplayViewer.turnCamera(0.0F, 25.0F);
			for (int i = 0; i < 10; i++) {
				ReplayViewer.moveCamera(-0.5F, 0.0F, 0.35F); // back and up
			}
		});
		pause(10);
		then(() -> expect("at the end the pillar is back", mc.world.getBlockState(pillar).getBlock() == Blocks.GOLD_BLOCK));
		then(() -> log("SHOW Replay: free camera (your own world)"));
		pause(16);
		then(() -> press(6)); // Save Clip
		pause(10);
		then(() -> expect("the clip was saved", Replays.list().size() == savedBefore + 1));
		then(() -> press(8)); // Done
		pause(10);
		then(() -> {
			expect("stopped watching", !ReplayViewer.active() && mc.getRenderViewEntity() == mc.player && !mc.gameSettings.hideGUI);
			expect("the pillar is still there after", mc.world.getBlockState(pillar).getBlock() == Blocks.GOLD_BLOCK);
		});
		show("Replays list", () -> new AeroReplaysScreen(null));
		then(() -> {
			Replays.Info newest = Replays.list().get(0);
			Replay r = Replays.load(newest.name);
			expect("the saved clip opens", r != null && r.length() > 20 && newest.here());
			mc.displayGuiScreen(new AeroReplayScreen(null, r, false));
		});
		pause(10);
		then(() -> expect("watching the saved clip", ReplayViewer.active()));
		then(() -> mc.displayGuiScreen(null));
		pause(6);
		then(() -> {
			expect("stopped again", !ReplayViewer.active());
			ReplayRecorder.start();
		});
		pause(50);
		then(() -> {
			Replays.saveRecording(ReplayRecorder.stop());
			expect("a recording was saved", Replays.list().size() == savedBefore + 2);
		});
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}
}
